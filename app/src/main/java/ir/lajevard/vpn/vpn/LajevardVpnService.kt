package ir.lajevard.vpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import ir.lajevard.vpn.MainActivity
import ir.lajevard.vpn.R
import ir.lajevard.vpn.core.*
import ir.lajevard.vpn.data.LocalProxy
import ir.lajevard.vpn.data.Net
import ir.lajevard.vpn.data.Repo
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.update
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.net.ServerSocket
import java.util.UUID

class LajevardVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var tun: ParcelFileDescriptor? = null
    private var core: CoreController? = null
    private val networkChanged = Channel<Unit>(Channel.CONFLATED)
    private var network: Network? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) {
            // This app is excluded from the VPN, so its default network is the physical one.
            if (network != null && network != n) networkChanged.trySend(Unit)
            network = n
        }
    }

    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Vpn.initCore(this)
        core = Libv2ray.newCoreController(object : CoreCallbackHandler {
            override fun startup(): Long = 0
            override fun shutdown(): Long = 0
            override fun onEmitStatus(code: Long, message: String?): Long = 0
        })
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(networkCallback)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            disconnect()
            return START_NOT_STICKY
        }
        // Also reached when Android starts the service for Always-on VPN or after a restart.
        startForeground(NOTIFICATION_ID, notification("در حال اتصال…"))
        connect()
        return START_STICKY
    }

    override fun onRevoke() = disconnect()

    private fun connect() {
        val previous = job
        job = scope.launch(Dispatchers.IO) {
            previous?.cancel()
            runCatching { core?.stopLoop() }
            previous?.join()
            finishSession("تغییر سرور")
            run()
        }
    }

    private suspend fun run() {
        Vpn.state.value = VpnState(Status.CONNECTING, Repo.data.value.selected, blocking = false)
        var attempt = 0
        var everConnected = false
        while (true) {
            val failure: String = try {
                val server = chooseServer()
                Vpn.state.update { it.copy(server = server, since = null, down = null, up = null, ping = null) }
                val delay = start(server)
                attempt = 0
                everConnected = true
                connected(server, delay)
                monitor(server)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (e is IllegalStateException) e.message ?: "اتصال برقرار نشد" else "سرور پاسخ نداد"
            }
            currentCoroutineContext().ensureActive()
            runCatching { core?.stopLoop() }
            Net.proxy = null
            finishSession("قطع ناخواسته")
            val settings = Repo.data.value.settings
            if (settings.autoReconnect && attempt < if (everConnected) 20 else 3) {
                attempt++
                Vpn.state.update { it.copy(status = Status.RECONNECTING, error = failure, since = null, down = null, up = null, ping = null) }
                show("در حال اتصال مجدد…")
                withTimeoutOrNull(minOf(attempt * 3_000L, 30_000L)) { networkChanged.receive() }
            } else {
                fail(failure, settings.killSwitch && tun != null)
                return
            }
        }
    }

    private suspend fun chooseServer(): Server {
        val data = Repo.data.value
        check(data.servers.isNotEmpty()) { "ابتدا اشتراک خود را اضافه و به‌روزرسانی کنید" }
        if (data.settings.autoServer) return checkNotNull(Vpn.pickBest()) { "هیچ سروری در دسترس نیست" }
        return checkNotNull(data.selected) { "یک سرور انتخاب کنید" }
    }

    /** Starts the tunnel and returns the delay of a real request through it. */
    private suspend fun start(server: Server): Int {
        val settings = Repo.data.value.settings
        val fd = establish(settings)
        val port = ServerSocket(0).use { it.localPort }
        val proxy = LocalProxy(port, UUID.randomUUID().toString(), UUID.randomUUID().toString())
        val controller = checkNotNull(core)
        try {
            controller.startLoop(XrayConfig.tunnel(server, settings, port, proxy.user, proxy.password), fd)
        } catch (e: Exception) {
            error("موتور Xray با تنظیمات این سرور اجرا نشد")
        }
        currentCoroutineContext().ensureActive()
        val delay = controller.measureDelay(Vpn.TEST_URL).toInt()
        currentCoroutineContext().ensureActive()
        Net.proxy = proxy
        return delay
    }

    private fun establish(settings: Settings): Int {
        val builder = Builder().setSession("Lajevard VPN").setMtu(1500)
            .addAddress("10.10.14.1", 30).addRoute("0.0.0.0", 0)
            .addAddress("fd00:1:14::1", 126).addRoute("::", 0)
            .addDnsServer("1.1.1.1")
        // This app must stay outside the tunnel, otherwise Xray's own sockets would loop.
        var only = 0
        if (settings.split && settings.splitMode == SplitMode.ONLY) {
            settings.splitApps.filter { it != packageName }.forEach {
                runCatching { builder.addAllowedApplication(it); only++ }
            }
            check(only > 0) { "برای «فقط برنامه‌های انتخابی» حداقل یک برنامه انتخاب کنید" }
        } else {
            builder.addDisallowedApplication(packageName)
            if (settings.split) settings.splitApps.filter { it != packageName }
                .forEach { runCatching { builder.addDisallowedApplication(it) } }
        }
        if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false)
        val fresh = checkNotNull(builder.establish()) { "مجوز VPN داده نشده است" }
        tun?.let { runCatching { it.close() } }
        tun = fresh
        return fresh.fd
    }

    private fun connected(server: Server, delay: Int) {
        val now = System.currentTimeMillis()
        Vpn.state.value = VpnState(Status.CONNECTED, server, now, 0, 0, delay)
        Repo.update { it.copy(active = Session(now, now, server.name, server.country, 0, 0, "متصل")) }
        show("متصل به ${server.name}")
        Repo.notice("success", "اتصال برقرار شد", "به ${server.name} متصل شدید.")
    }

    /** Publishes real traffic counters; returns a reason when the tunnel has to be restarted. */
    private suspend fun monitor(server: Server): String {
        while (networkChanged.tryReceive().isSuccess) Unit
        var ticks = 0
        var failures = 0
        var last = System.nanoTime()
        while (true) {
            if (withTimeoutOrNull(1000) { networkChanged.receive() } != null) return "شبکه تغییر کرد"
            val now = System.nanoTime()
            val seconds = (now - last) / 1e9
            last = now
            var down = 0L
            var up = 0L
            core?.queryAllOutboundTrafficStats().orEmpty().split(';').forEach {
                val p = it.split(',')
                if (p.size == 3 && p[0] == "proxy") {
                    val value = p[2].toLongOrNull() ?: 0
                    if (p[1] == "downlink") down += value else up += value
                }
            }
            Vpn.state.update { it.copy(down = (down / seconds).toLong(), up = (up / seconds).toLong()) }
            Repo.update { d ->
                d.copy(active = d.active?.let { it.copy(end = System.currentTimeMillis(), down = it.down + down, up = it.up + up) })
            }
            if (Repo.data.value.settings.showSpeed) {
                show("متصل به ${server.name}", "↓ ${Format.speed((down / seconds).toLong())}  ↑ ${Format.speed((up / seconds).toLong())} MB/s")
            }
            if (++ticks % 30 == 0) {
                val delay = runCatching { core!!.measureDelay(Vpn.TEST_URL).toInt() }.getOrNull()
                failures = if (delay == null) failures + 1 else 0
                Vpn.state.update { it.copy(ping = delay) }
                if (failures >= 2) return "ارتباط با سرور قطع شد"
            }
        }
    }

    private fun finishSession(result: String) = Repo.update { d ->
        val session = d.active ?: return@update d
        d.copy(active = null, sessions = (listOf(session.copy(end = System.currentTimeMillis(), result = result)) + d.sessions).take(500))
    }

    private fun fail(message: String, block: Boolean) {
        val text = if (block) "$message — ترافیک تا زدن دکمه‌ی قطع مسدود است" else message
        Vpn.state.update { it.copy(status = Status.ERROR, error = text, since = null, down = null, up = null, ping = null, blocking = block) }
        Repo.notice("error", "خطا در اتصال", text)
        if (block) {
            show("Kill Switch فعال است", text)
        } else {
            runCatching { tun?.close() }
            tun = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun disconnect() {
        val running = job
        Vpn.state.update { it.copy(status = Status.DISCONNECTING) }
        job = scope.launch(Dispatchers.IO) {
            running?.cancel()
            runCatching { core?.stopLoop() }
            running?.join()
            runCatching { core?.stopLoop() }
            Net.proxy = null
            finishSession("قطع توسط کاربر")
            runCatching { tun?.close() }
            tun = null
            Vpn.state.value = VpnState()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
        scope.cancel()
        runCatching { core?.stopLoop() }
        Net.proxy = null
        finishSession("سرویس متوقف شد")
        runCatching { tun?.close() }
        tun = null
        if (Vpn.state.value.status != Status.ERROR) Vpn.state.value = VpnState()
        super.onDestroy()
    }

    private fun notification(title: String, text: String? = null): Notification {
        createChannels(this)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, LajevardVpnService::class.java).setAction(ACTION_DISCONNECT), PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_STATUS) else Notification.Builder(this)
        @Suppress("DEPRECATION")
        return builder.setSmallIcon(R.drawable.ic_shield).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(R.drawable.ic_shield, "قطع اتصال", stop).build())
            .build()
    }

    private fun show(title: String, text: String? = null) =
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(title, text))

    companion object {
        const val ACTION_CONNECT = "ir.lajevard.vpn.CONNECT"
        const val ACTION_DISCONNECT = "ir.lajevard.vpn.DISCONNECT"
        const val CHANNEL_STATUS = "status"
        const val CHANNEL_NEWS = "news"
        private const val NOTIFICATION_ID = 1

        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_STATUS, "وضعیت اتصال", NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel(CHANNEL_NEWS, "اعلان‌ها", NotificationManager.IMPORTANCE_DEFAULT))
        }

        fun start(context: Context, action: String) {
            val intent = Intent(context, LajevardVpnService::class.java).setAction(action)
            if (action == ACTION_CONNECT && Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
        }
    }
}
