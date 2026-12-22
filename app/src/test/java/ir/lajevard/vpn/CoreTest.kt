package ir.lajevard.vpn

import ir.lajevard.vpn.core.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class CoreTest {
    private val uuid = "11111111-2222-3333-4444-555555555555"
    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
    private val vless = "vless://$uuid@example.com:443?security=tls&type=ws&path=%2Fws#%F0%9F%87%A9%F0%9F%87%AA%20A"

    @Test fun base64SubscriptionWithDuplicates() {
        val result = LinkParser.parseSubscription(b64("$vless\n$vless\nfoo://x"), "s")
        assertEquals(1, result.servers.size)
        assertEquals(1, result.skipped)
        assertEquals("DE", result.servers[0].country)
        val outbound = JSONObject(result.servers[0].outbound)
        assertEquals("example.com", outbound.getJSONObject("settings").getString("address"))
        assertEquals("/ws", outbound.getJSONObject("streamSettings").getJSONObject("wsSettings").getString("path"))
    }

    @Test fun otherProtocols() {
        val vmess = "vmess://" + b64("""{"ps":"m","add":"a.com","port":"443","id":"$uuid","aid":"0","net":"tcp","tls":"tls"}""")
        assertEquals("vmess", LinkParser.parse(vmess, "s").protocol)
        assertEquals("trojan", LinkParser.parse("trojan://pw@a.com:443#t", "s").protocol)
        assertEquals("shadowsocks", LinkParser.parse("ss://" + b64("aes-256-gcm:pw") + "@a.com:80#s", "s").protocol)
    }

    @Test fun insecureLinksAreRejected() {
        assertThrows(UnsupportedLink::class.java) { LinkParser.parse("$vless".replace("security=tls", "security=tls&allowInsecure=1"), "s") }
        assertThrows(UnsupportedLink::class.java) { LinkParser.parse("vless://$uuid@a.com:80#plain", "s") }
    }

    @Test fun unknownCountryIsNotGuessed() {
        assertNull(Format.countryFromName("Germany fast"))
        assertEquals("—", Format.speed(null))
    }

    @Test fun dnsValidation() {
        assertTrue(XrayConfig.validDns("8.8.8.8"))
        assertTrue(XrayConfig.validDns("https://1.1.1.1/dns-query"))
        assertFalse(XrayConfig.validDns("http://x"))
    }
}
