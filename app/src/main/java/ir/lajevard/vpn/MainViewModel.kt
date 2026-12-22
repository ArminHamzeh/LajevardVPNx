package ir.lajevard.vpn

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.lajevard.vpn.core.Server
import ir.lajevard.vpn.data.Repo
import ir.lajevard.vpn.vpn.LajevardVpnService
import ir.lajevard.vpn.vpn.Status
import ir.lajevard.vpn.vpn.Vpn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val data = Repo.data
    val vpn = Vpn.state
    var testing by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var autoConnectHandled = false

    init {
        viewModelScope.launch { Repo.fetchNotices(BuildConfig.NOTICES_URL) }
    }

    fun shouldAutoConnect(): Boolean {
        if (autoConnectHandled) return false
        autoConnectHandled = true
        return data.value.settings.autoConnect && data.value.servers.isNotEmpty() && vpn.value.status == Status.DISCONNECTED
    }

    fun connect() = LajevardVpnService.start(getApplication(), LajevardVpnService.ACTION_CONNECT)
    fun disconnect() = LajevardVpnService.start(getApplication(), LajevardVpnService.ACTION_DISCONNECT)
    private fun active() = vpn.value.status in listOf(Status.CONNECTED, Status.CONNECTING, Status.RECONNECTING)

    /** Changing the server or a routing setting while connected restarts the tunnel. */
    fun applyIfActive() {
        if (active()) connect()
    }

    fun select(server: Server) {
        Repo.update { it.copy(selectedId = server.id, settings = it.settings.copy(autoServer = false)) }
        applyIfActive()
    }

    fun selectAuto() {
        Repo.settings { it.copy(autoServer = true) }
        applyIfActive()
    }

    fun favorite(server: Server) =
        Repo.update { d -> d.copy(servers = d.servers.map { if (it.id == server.id) it.copy(favorite = !it.favorite) else it }) }

    fun test(servers: List<Server>) {
        if (testing) return
        testing = true
        viewModelScope.launch {
            try { Vpn.ping(servers) } finally { testing = false }
        }
    }

    fun refresh(ids: List<String> = data.value.subscriptions.map { it.id }) {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            try {
                ids.forEach { Repo.refresh(it) }
                Repo.fetchNotices(BuildConfig.NOTICES_URL)
            } finally { refreshing = false }
        }
    }
}
