package ir.lajevard.vpn.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.security.MessageDigest

data class ParseResult(val servers: List<Server>, val skipped: Int, val reason: String? = null)

class UnsupportedLink(message: String) : Exception(message)

object LinkParser {
    private val schemes = listOf("vless://", "vmess://", "trojan://", "ss://")
    private val ssMethods = setOf(
        "aes-128-gcm", "aes-256-gcm", "chacha20-poly1305", "chacha20-ietf-poly1305", "xchacha20-poly1305",
        "xchacha20-ietf-poly1305", "2022-blake3-aes-128-gcm", "2022-blake3-aes-256-gcm", "2022-blake3-chacha20-poly1305",
    )

    fun decodeBase64(input: String): String? {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val clean = input.filterNot { it.isWhitespace() }.trimEnd('=').replace('-', '+').replace('_', '/')
        if (clean.isEmpty() || clean.length % 4 == 1) return null
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (c in clean) {
            val v = alphabet.indexOf(c)
            if (v < 0) return null
            buffer = ((buffer shl 6) or v) and 0xFFFFFF
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toString("UTF-8")
    }

    fun parseSubscription(body: String, subId: String): ParseResult {
        var text = body.trim().removePrefix("\uFEFF")
        if (schemes.none { text.contains(it) }) text = decodeBase64(text) ?: text
        val links = text.lines().map { it.trim() }.filter { it.contains("://") }
        val servers = LinkedHashMap<String, Server>()
        var skipped = 0
        var reason: String? = null
        for (link in links) {
            try {
                val server = parse(link, subId)
                if (server.id !in servers) servers[server.id] = server
            } catch (e: Exception) {
                if (e is UnsupportedLink) reason = e.message
                skipped++
            }
        }
        return ParseResult(servers.values.toList(), skipped, reason)
    }

    fun parse(link: String, subId: String): Server = when {
        link.startsWith("vmess://") -> vmess(link, subId)
        link.startsWith("vless://") -> standard(link, subId, "vless")
        link.startsWith("trojan://") -> standard(link, subId, "trojan")
        link.startsWith("ss://") -> shadowsocks(link, subId)
        else -> throw UnsupportedLink("پروتکل پشتیبانی نمی‌شود")
    }

    private fun dec(s: String): String = URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")

    private class Parts(val user: String, val host: String, val port: Int, val query: Map<String, String>, val name: String)

    private fun split(rest: String): Parts {
        val name = dec(rest.substringAfter('#', ""))
        val noName = rest.substringBefore('#')
        val query = noName.substringAfter('?', "").split('&').filter { '=' in it }
            .associate { it.substringBefore('=') to dec(it.substringAfter('=')) }
        val authority = noName.substringBefore('?').trimEnd('/')
        val at = authority.lastIndexOf('@')
        require(at > 0)
        val hostPort = authority.substring(at + 1)
        val host = hostPort.substringBeforeLast(':').removePrefix("[").removeSuffix("]")
        val port = hostPort.substringAfterLast(':').toInt()
        require(host.isNotEmpty() && port in 1..65535)
        return Parts(dec(authority.substring(0, at)), host, port, query, name)
    }

    private fun endpoint(host: String, port: Int) = JSONObject().put("address", host).put("port", port)

    private fun standard(link: String, subId: String, protocol: String): Server {
        val p = split(link.substringAfter("://"))
        var q = p.query
        val settings = endpoint(p.host, p.port)
        if (protocol == "vless") {
            settings.put("id", p.user).put("encryption", q["encryption"] ?: "none")
            q["flow"]?.takeIf { it.isNotEmpty() }?.let { settings.put("flow", it) }
        } else {
            settings.put("password", p.user)
        }
        if (protocol == "trojan" && q["security"] == null) q = q + ("security" to "tls")
        val plain = (q["security"] ?: "none") in listOf("none", "") && (protocol == "trojan" || (q["encryption"] ?: "none") == "none")
        if (plain) throw UnsupportedLink("اتصال بدون رمزنگاری (بدون TLS) توسط موتور Xray مجاز نیست")
        return server(subId, p.name, protocol, settings, stream(q, p.host), q["type"] ?: "tcp", p.host)
    }

    private fun vmess(link: String, subId: String): Server {
        val j = JSONObject(decodeBase64(link.substringAfter("://").substringBefore('#')) ?: throw UnsupportedLink("VMess نامعتبر"))
        if ((j.optString("aid", "0").toIntOrNull() ?: 0) > 0) throw UnsupportedLink("VMess قدیمی (alterId) پشتیبانی نمی‌شود")
        val host = j.getString("add")
        val port = j.getString("port").toInt()
        require(host.isNotEmpty() && port in 1..65535)
        val net = j.optString("net").ifEmpty { "tcp" }
        val q = HashMap<String, String>()
        q["type"] = net
        q["security"] = j.optString("tls").ifEmpty { "none" }
        for (k in listOf("sni", "alpn", "fp", "host", "path", "allowInsecure")) {
            val v = j.optString(k)
            if (v.isNotEmpty()) q[k] = v
        }
        val type = j.optString("type")
        if (net == "grpc") {
            q["serviceName"] = j.optString("path")
            q["mode"] = type
            val authority = j.optString("host")
            if (authority.isNotEmpty()) q["authority"] = authority
        } else if (type == "http") q["headerType"] = "http"
        val settings = endpoint(host, port).put("id", j.getString("id")).put("security", j.optString("scy").ifEmpty { "auto" })
        return server(subId, j.optString("ps"), "vmess", settings, stream(q, host), net, host)
    }

    private fun shadowsocks(link: String, subId: String): Server {
        var rest = link.substringAfter("://")
        val name = rest.substringAfter('#', "")
        rest = rest.substringBefore('#')
        if ('@' !in rest) rest = decodeBase64(rest.substringBefore('?')) ?: throw UnsupportedLink("Shadowsocks نامعتبر")
        val p = split(rest)
        if ("plugin" in p.query) throw UnsupportedLink("افزونه‌ی Shadowsocks پشتیبانی نمی‌شود")
        val userInfo = if (':' in p.user) p.user else decodeBase64(p.user) ?: ""
        val method = userInfo.substringBefore(':').lowercase()
        if (method !in ssMethods) throw UnsupportedLink("رمزنگاری Shadowsocks پشتیبانی نمی‌شود")
        val settings = endpoint(p.host, p.port).put("method", method).put("password", userInfo.substringAfter(':'))
        return server(subId, dec(name), "shadowsocks", settings, JSONObject().put("network", "raw"), "tcp", p.host)
    }

    private fun stream(q: Map<String, String>, address: String): JSONObject {
        if (q["allowInsecure"] == "1" || q["allowInsecure"] == "true") throw UnsupportedLink("غیرفعال‌کردن بررسی گواهی TLS مجاز نیست")
        fun value(key: String) = q[key]?.takeIf { it.isNotEmpty() }
        val out = JSONObject()
        val host = value("host")
        val path = value("path")
        when (val type = q["type"] ?: "tcp") {
            "tcp", "raw" -> {
                out.put("network", "raw")
                if (q["headerType"] == "http") {
                    val request = JSONObject().put("path", JSONArray((path ?: "/").split(',')))
                    if (host != null) request.put("headers", JSONObject().put("Host", JSONArray(host.split(','))))
                    out.put("rawSettings", JSONObject().put("header", JSONObject().put("type", "http").put("request", request)))
                }
            }
            "ws", "httpupgrade", "xhttp", "splithttp" -> {
                val network = if (type == "splithttp") "xhttp" else type
                val s = JSONObject().put("path", path ?: "/")
                if (host != null) s.put("host", host)
                if (network == "xhttp") {
                    value("mode")?.let { s.put("mode", it) }
                    value("extra")?.let { s.put("extra", JSONObject(it)) }
                }
                out.put("network", network).put("${network}Settings", s)
            }
            "grpc" -> {
                val s = JSONObject().put("serviceName", q["serviceName"] ?: "").put("multiMode", q["mode"] == "multi")
                value("authority")?.let { s.put("authority", it) }
                out.put("network", "grpc").put("grpcSettings", s)
            }
            else -> throw UnsupportedLink("Transport «$type» پشتیبانی نمی‌شود")
        }
        when (val security = value("security") ?: "none") {
            "none" -> out.put("security", "none")
            "tls", "reality" -> {
                val s = JSONObject().put("serverName", value("sni") ?: host?.substringBefore(',') ?: address)
                value("fp")?.let { s.put("fingerprint", it) }
                if (security == "tls") {
                    value("alpn")?.let { s.put("alpn", JSONArray(it.split(','))) }
                    value("pcs")?.let { s.put("pinnedPeerCertSha256", it) }
                    value("vcn")?.let { s.put("verifyPeerCertByName", it) }
                } else {
                    if (value("fp") == null) s.put("fingerprint", "chrome")
                    s.put("publicKey", value("pbk") ?: throw UnsupportedLink("کلید عمومی REALITY وجود ندارد"))
                    s.put("shortId", q["sid"] ?: "")
                    value("spx")?.let { s.put("spiderX", it) }
                    value("pqv")?.let { s.put("mldsa65Verify", it) }
                }
                out.put("security", security).put("${security}Settings", s)
            }
            else -> throw UnsupportedLink("امنیت «$security» پشتیبانی نمی‌شود")
        }
        return out
    }

    private fun server(subId: String, name: String, protocol: String, settings: JSONObject, stream: JSONObject, transport: String, host: String): Server {
        val outbound = JSONObject().put("tag", "proxy").put("protocol", protocol).put("settings", settings).put("streamSettings", stream).toString()
        val digest = MessageDigest.getInstance("SHA-256").digest("$subId|$name|$outbound".toByteArray())
        val id = digest.take(12).joinToString("") { "%02x".format(it) }
        val title = name.ifBlank { host }
        return Server(id, subId, title, protocol, if (transport == "raw") "tcp" else transport, outbound, Format.countryFromName(title))
    }
}
