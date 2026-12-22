package ir.lajevard.vpn.data

import android.content.Context
import ir.lajevard.vpn.core.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.util.UUID

object Repo {
    private val state = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = state
    private var started = false

    /** Set by the app so that new notices can raise a system notification. */
    var onNotice: (Notice) -> Unit = {}

    @Synchronized
    fun init(context: Context) {
        if (started) return
        started = true
        val store = SecureStore(File(context.filesDir, "store.bin"))
        store.read()?.let { text -> runCatching { decodeAppData(text) }.getOrNull()?.let { state.value = it } }
        // A session still marked active means the process was killed.
        state.value.active?.let { last -> update { it.copy(active = null, sessions = listOf(last.copy(result = "قطع غیرمنتظره")) + it.sessions) } }
        CoroutineScope(Dispatchers.IO).launch {
            state.drop(0).conflate().collect { runCatching { store.write(it.encode()) } }
        }
    }

    fun update(change: (AppData) -> AppData) = state.update(change)
    fun settings(change: (Settings) -> Settings) = update { it.copy(settings = change(it.settings)) }

    fun notice(type: String, title: String, body: String, url: String? = null, id: String = UUID.randomUUID().toString()) {
        if (state.value.notices.any { it.id == id }) return
        val n = Notice(id, type, title, body, System.currentTimeMillis(), url)
        update { it.copy(notices = (listOf(n) + it.notices).take(100)) }
        if (state.value.settings.notifications) onNotice(n)
    }

    /** Returns an error message, or null after saving. */
    fun saveSubscription(id: String?, name: String, url: String): String? {
        val clean = url.trim()
        val parsed = runCatching { URL(clean) }.getOrNull()
        if (parsed == null || parsed.protocol != "https" || parsed.host.isEmpty()) return "یک لینک معتبر با https وارد کنید"
        if (state.value.subscriptions.any { it.url == clean && it.id != id }) return "این لینک قبلاً اضافه شده است"
        val sid = id ?: UUID.randomUUID().toString()
        update { d ->
            val old = d.subscriptions.firstOrNull { it.id == sid }
            val title = name.trim().ifEmpty { parsed.host }
            val sub = old?.copy(name = title, url = clean, error = null) ?: Subscription(sid, title, clean)
            d.copy(subscriptions = if (old == null) d.subscriptions + sub else d.subscriptions.map { if (it.id == sid) sub else it })
        }
        return null
    }

    fun deleteSubscription(id: String) = update { d ->
        val servers = d.servers.filter { it.subId != id }
        d.copy(subscriptions = d.subscriptions.filter { it.id != id }, servers = servers,
            selectedId = d.selectedId.takeIf { sel -> servers.any { it.id == sel } })
    }

    /** On any failure the previously stored servers are kept. */
    suspend fun refresh(id: String) = withContext(Dispatchers.IO) {
        val sub = state.value.subscriptions.firstOrNull { it.id == id } ?: return@withContext
        try {
            val response = Net.get(sub.url)
            val result = LinkParser.parseSubscription(response.body, id)
            if (result.servers.isEmpty()) {
                error(result.reason ?: "هیچ سرور قابل‌استفاده‌ای در پاسخ نبود (فرمت‌های JSON و Clash پشتیبانی نمی‌شوند)")
            }
            val info = response.userInfo.orEmpty().split(';').mapNotNull {
                val parts = it.trim().split('=')
                if (parts.size == 2) parts[1].toLongOrNull()?.let { v -> parts[0] to v } else null
            }.toMap()
            var added = 0
            update { d ->
                val old = d.servers.filter { it.subId == id }.associateBy { it.id }
                added = result.servers.count { it.id !in old }
                val fresh = result.servers.map { s -> old[s.id]?.let { s.copy(ping = it.ping, favorite = it.favorite) } ?: s }
                val servers = d.servers.filter { it.subId != id } + fresh
                val updated = sub.copy(updatedAt = System.currentTimeMillis(), error = null, skipped = result.skipped,
                    used = if (info.isEmpty()) null else (info["upload"] ?: 0) + (info["download"] ?: 0),
                    total = info["total"], expire = info["expire"])
                d.copy(servers = servers, subscriptions = d.subscriptions.map { if (it.id == id) updated else it },
                    selectedId = d.selectedId.takeIf { sel -> servers.any { it.id == sel } } ?: servers.firstOrNull()?.id)
            }
            if (added > 0) notice("info", "سرور جدید اضافه شد", "${Format.fa(added)} سرور از «${sub.name}» دریافت شد.")
            val current = state.value.subscriptions.firstOrNull { it.id == id }
            val days = current?.expire?.takeIf { it > 0 }?.let { (it * 1000 - System.currentTimeMillis()) / 86_400_000 }
            if (current?.expired() == true) notice("error", "اشتراک منقضی شده", "اشتراک «${sub.name}» به پایان رسیده است.", id = "expired-$id-${current.expire}")
            else if (days != null && days <= 3) notice("warning", "اشتراک در حال انقضا", "کمتر از ${Format.fa((days + 1).toInt())} روز از «${sub.name}» باقی مانده.", id = "expiring-$id-${current.expire}")
        } catch (e: Exception) {
            // Exception messages can contain the private URL, so only fixed texts are stored.
            val message = when {
                e is IllegalStateException -> e.message
                e.message?.startsWith("HTTP ") == true -> "خطای سرور اشتراک (${e.message})"
                else -> "دریافت اشتراک ناموفق بود؛ اینترنت و لینک را بررسی کنید"
            }
            update { d -> d.copy(subscriptions = d.subscriptions.map { if (it.id == id) it.copy(error = message) else it }) }
        }
    }

    suspend fun fetchNotices(url: String) = withContext(Dispatchers.IO) {
        if (url.isEmpty()) return@withContext
        runCatching {
            val items = JSONObject(Net.get(url).body).getJSONArray("notices")
            for (i in minOf(items.length(), 20) - 1 downTo 0) {
                val o = items.getJSONObject(i)
                val link = o.optString("url").takeIf { it.startsWith("https://") }
                notice(o.optString("type", "info"), o.getString("title"), o.getString("body"), link, "remote-" + o.getString("id"))
            }
        }
    }
}
