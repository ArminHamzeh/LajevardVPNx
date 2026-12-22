package ir.lajevard.vpn.data

import ir.lajevard.vpn.core.*
import org.json.JSONArray
import org.json.JSONObject

data class AppData(
    val subscriptions: List<Subscription> = emptyList(), val servers: List<Server> = emptyList(),
    val settings: Settings = Settings(), val selectedId: String? = null,
    val sessions: List<Session> = emptyList(), val notices: List<Notice> = emptyList(),
    val active: Session? = null,
) {
    val selected: Server? get() = servers.firstOrNull { it.id == selectedId }
}

private fun <T> JSONObject.list(name: String, map: (JSONObject) -> T): List<T> {
    val a = optJSONArray(name) ?: return emptyList()
    return (0 until a.length()).map { map(a.getJSONObject(it)) }
}
private fun <T> array(items: Iterable<T>, map: (T) -> Any) = JSONArray().also { a -> items.forEach { a.put(map(it)) } }
private fun JSONObject.longOrNull(n: String) = if (has(n)) getLong(n) else null
private fun JSONObject.stringOrNull(n: String) = if (has(n)) getString(n) else null

private fun Session.json() = JSONObject().put("start", start).put("end", end).put("server", server)
    .putOpt("country", country).put("down", down).put("up", up).put("result", result)

private fun session(o: JSONObject) = Session(o.getLong("start"), o.getLong("end"), o.getString("server"),
    o.stringOrNull("country"), o.getLong("down"), o.getLong("up"), o.getString("result"))

fun AppData.encode(): String {
    val s = settings
    return JSONObject()
        .put("subs", array(subscriptions) {
            JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("updatedAt", it.updatedAt)
                .putOpt("used", it.used).putOpt("total", it.total).putOpt("expire", it.expire)
                .putOpt("error", it.error).put("skipped", it.skipped)
        })
        .put("servers", array(servers) {
            JSONObject().put("id", it.id).put("sub", it.subId).put("name", it.name).put("protocol", it.protocol)
                .put("transport", it.transport).put("outbound", it.outbound).putOpt("country", it.country)
                .putOpt("ping", it.ping).put("fav", it.favorite)
        })
        .put("settings", JSONObject().put("autoConnect", s.autoConnect).put("autoReconnect", s.autoReconnect)
            .put("autoServer", s.autoServer).put("killSwitch", s.killSwitch).put("dnsLeak", s.dnsLeak).put("dns", s.dns)
            .put("iranDirect", s.iranDirect).put("split", s.split).put("splitMode", s.splitMode.name)
            .put("splitApps", JSONArray(s.splitApps.toList())).put("notifications", s.notifications).put("showSpeed", s.showSpeed))
        .putOpt("selected", selectedId)
        .put("sessions", array(sessions) { it.json() })
        .put("notices", array(notices) {
            JSONObject().put("id", it.id).put("type", it.type).put("title", it.title).put("body", it.body)
                .put("time", it.time).putOpt("url", it.url).put("read", it.read)
        })
        .putOpt("active", active?.json())
        .toString()
}

fun decodeAppData(text: String): AppData {
    val root = JSONObject(text)
    val s = root.getJSONObject("settings")
    val apps = s.getJSONArray("splitApps")
    return AppData(
        subscriptions = root.list("subs") {
            Subscription(it.getString("id"), it.getString("name"), it.getString("url"), it.getLong("updatedAt"),
                it.longOrNull("used"), it.longOrNull("total"), it.longOrNull("expire"), it.stringOrNull("error"), it.optInt("skipped"))
        },
        servers = root.list("servers") {
            Server(it.getString("id"), it.getString("sub"), it.getString("name"), it.getString("protocol"),
                it.getString("transport"), it.getString("outbound"), it.stringOrNull("country"),
                if (it.has("ping")) it.getInt("ping") else null, it.optBoolean("fav"))
        },
        settings = Settings(s.getBoolean("autoConnect"), s.getBoolean("autoReconnect"), s.getBoolean("autoServer"),
            s.getBoolean("killSwitch"), s.getBoolean("dnsLeak"), s.getString("dns"), s.getBoolean("iranDirect"),
            s.getBoolean("split"), SplitMode.valueOf(s.getString("splitMode")),
            (0 until apps.length()).map { apps.getString(it) }.toSet(), s.getBoolean("notifications"), s.getBoolean("showSpeed")),
        selectedId = root.stringOrNull("selected"),
        sessions = root.list("sessions", ::session),
        notices = root.list("notices") {
            Notice(it.getString("id"), it.getString("type"), it.getString("title"), it.getString("body"),
                it.getLong("time"), it.stringOrNull("url"), it.getBoolean("read"))
        },
        active = root.optJSONObject("active")?.let(::session),
    )
}
