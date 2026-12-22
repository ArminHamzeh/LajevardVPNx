package ir.lajevard.vpn.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Set while the tunnel is up, so downloads blocked on the direct path can be retried through it. */
data class LocalProxy(val port: Int, val user: String, val password: String)

class Response(val body: String, val userInfo: String?)

object Net {
    @Volatile var proxy: LocalProxy? = null

    fun get(url: String): Response = try {
        fetch(url, Proxy.NO_PROXY)
    } catch (direct: IOException) {
        val p = proxy ?: throw direct
        Authenticator.setDefault(object : Authenticator() {
            override fun getPasswordAuthentication() =
                if (requestingPort == p.port) PasswordAuthentication(p.user, p.password.toCharArray()) else null
        })
        fetch(url, Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", p.port)))
    }

    private fun fetch(url: String, via: Proxy): Response {
        val connection = URL(url).openConnection(via) as HttpsURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "v2rayNG/1.10 LajevardVPN/1.0")
        try {
            val code = connection.responseCode
            if (code != 200) throw IOException("HTTP $code")
            val out = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > 4_000_000) throw IOException("پاسخ بیش از حد بزرگ است")
                }
            }
            return Response(out.toString("UTF-8"), connection.getHeaderField("subscription-userinfo"))
        } finally {
            connection.disconnect()
        }
    }
}
