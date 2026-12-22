package ir.lajevard.vpn.vpn

import android.content.Context
import ir.lajevard.vpn.core.Server
import ir.lajevard.vpn.core.XrayConfig
import ir.lajevard.vpn.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import libv2ray.Libv2ray

enum class Status { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, DISCONNECTING, ERROR }

data class VpnState(
    val status: Status = Status.DISCONNECTED, val server: Server? = null, val since: Long? = null,
    val down: Long? = null, val up: Long? = null, val ping: Int? = null, val error: String? = null,
    val blocking: Boolean = false,
)

object Vpn {
    val state = MutableStateFlow(VpnState())
    const val TEST_URL = "https://www.gstatic.com/generate_204"
    private var ready = false

    @Synchronized
    fun initCore(context: Context) {
        if (ready) return
        go.Seq.setContext(context.applicationContext)
        Libv2ray.initCoreEnv(context.filesDir.absolutePath, "")
        ready = true
    }

    /** Real HTTP round trip through each server; -1 means unreachable. */
    suspend fun ping(servers: List<Server>) = coroutineScope {
        val gate = Semaphore(4)
        servers.map { server ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    val ms = runCatching { Libv2ray.measureOutboundDelay(XrayConfig.probe(server), TEST_URL).toInt() }.getOrDefault(-1)
                    Repo.update { d -> d.copy(servers = d.servers.map { if (it.id == server.id) it.copy(ping = ms) else it }) }
                }
            }
        }.awaitAll()
        Unit
    }

    suspend fun pickBest(): Server? = withContext(Dispatchers.IO) {
        ping(Repo.data.value.servers)
        val best = Repo.data.value.servers.filter { (it.ping ?: -1) >= 0 }.minByOrNull { it.ping!! }
        if (best != null) Repo.update { it.copy(selectedId = best.id) }
        best
    }
}
