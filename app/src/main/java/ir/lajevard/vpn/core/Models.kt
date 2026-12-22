package ir.lajevard.vpn.core

data class Server(
    val id: String, val subId: String, val name: String, val protocol: String, val transport: String,
    val outbound: String, val country: String?, val ping: Int? = null, val favorite: Boolean = false,
)

data class Subscription(
    val id: String, val name: String, val url: String, val updatedAt: Long = 0, val used: Long? = null,
    val total: Long? = null, val expire: Long? = null, val error: String? = null, val skipped: Int = 0,
) {
    fun expired(now: Long = System.currentTimeMillis()) =
        (expire != null && expire > 0 && expire * 1000 < now) || (total != null && total > 0 && used != null && used >= total)
}

enum class SplitMode { EXCLUDE, ONLY }

data class Settings(
    val autoConnect: Boolean = false, val autoReconnect: Boolean = true, val autoServer: Boolean = false,
    val killSwitch: Boolean = false, val dnsLeak: Boolean = true, val dns: String = "https://1.1.1.1/dns-query",
    val iranDirect: Boolean = false, val split: Boolean = false, val splitMode: SplitMode = SplitMode.EXCLUDE,
    val splitApps: Set<String> = emptySet(), val notifications: Boolean = true, val showSpeed: Boolean = true,
)

data class Session(
    val start: Long, val end: Long, val server: String, val country: String?,
    val down: Long, val up: Long, val result: String,
)

data class Notice(
    val id: String, val type: String, val title: String, val body: String,
    val time: Long, val url: String? = null, val read: Boolean = false,
)
