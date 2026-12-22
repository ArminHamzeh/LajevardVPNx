package ir.lajevard.vpn.core

import org.json.JSONArray
import org.json.JSONObject

object XrayConfig {
    private val privateRanges = listOf("10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8", "169.254.0.0/16",
        "172.16.0.0/12", "192.168.0.0/16", "224.0.0.0/4", "fc00::/7", "fe80::/10")

    private fun obj(vararg pairs: Pair<String, Any>) = JSONObject().apply { pairs.forEach { put(it.first, it.second) } }
    private fun arr(vararg items: Any) = JSONArray().apply { items.forEach { put(it) } }
    private fun rule(tag: String, key: String, value: Any) = obj("type" to "field", key to value, "outboundTag" to tag)

    /** Minimal config for a real delay test of one server. */
    fun probe(server: Server): String =
        obj("log" to obj("loglevel" to "none"), "outbounds" to arr(JSONObject(server.outbound))).toString()

    /** Full tunnel config. The socks inbound is an authenticated local proxy used only by this app's own downloads. */
    fun tunnel(server: Server, settings: Settings, socksPort: Int, socksUser: String, socksPass: String): String {
        val rules = JSONArray()
        rules.put(rule(if (settings.dnsLeak) "dns-out" else "direct", "inboundTag", arr("tun")).put("port", "53"))
        rules.put(rule("direct", "ip", JSONArray(privateRanges)))
        if (settings.iranDirect) rules.put(rule("direct", "domain", arr("domain:ir")))
        rules.put(rule("proxy", "network", "tcp,udp"))

        val tun = obj("tag" to "tun", "protocol" to "tun", "settings" to obj("name" to "xray0", "MTU" to 1500),
            "sniffing" to obj("enabled" to true, "destOverride" to arr("http", "tls", "quic"), "routeOnly" to true))
        val socks = obj("tag" to "local", "listen" to "127.0.0.1", "port" to socksPort, "protocol" to "socks",
            "settings" to obj("auth" to "password", "accounts" to arr(obj("user" to socksUser, "pass" to socksPass))))

        return obj(
            "log" to obj("loglevel" to "none", "access" to "none"),
            "stats" to JSONObject(),
            "policy" to obj("system" to obj("statsOutboundUplink" to true, "statsOutboundDownlink" to true)),
            "dns" to obj("servers" to arr(settings.dns), "queryStrategy" to "UseIPv4", "tag" to "dns-module"),
            "inbounds" to arr(tun, socks),
            "outbounds" to arr(JSONObject(server.outbound), obj("tag" to "direct", "protocol" to "freedom"),
                obj("tag" to "dns-out", "protocol" to "dns")),
            "routing" to obj("domainStrategy" to "AsIs", "rules" to rules),
        ).toString()
    }

    fun validDns(value: String): Boolean =
        Regex("^https://[A-Za-z0-9.\\-\\[\\]:]+(/\\S*)?$").matches(value) ||
            Regex("^((25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1?\\d?\\d)$").matches(value)
}
