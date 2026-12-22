package ir.lajevard.vpn.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.lajevard.vpn.MainViewModel
import ir.lajevard.vpn.core.Format
import ir.lajevard.vpn.core.Server
import ir.lajevard.vpn.data.AppData

@Composable
fun ServersScreen(model: MainViewModel, data: AppData, openSubscription: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var sort by rememberSaveable { mutableStateOf(false) }
    val list = data.servers.filter { s ->
        val matches = query.isBlank() || s.name.contains(query, true) || Format.countryName(s.country).contains(query)
        matches && when (filter) {
            "all" -> true
            "fav" -> s.favorite
            "europe" -> Format.isEurope(s.country)
            "asia" -> Format.isAsia(s.country)
            else -> s.country == filter
        }
    }.let { found -> if (sort) found.sortedBy { it.ping?.takeIf { p -> p >= 0 } ?: Int.MAX_VALUE } else found }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
        item {
            PageTitle("سرورها", "سرور مورد نظر را انتخاب کنید")
            Row(Modifier.fillMaxWidth().card(14.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Search, null, Modifier.size(16.dp), Muted)
                Box(Modifier.weight(1f).padding(start = 12.dp)) {
                    if (query.isEmpty()) Label("جستجوی کشور یا نام سرور...", 12.5f, color = Faint)
                    BasicTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = TextStyle(fontFamily = Vazir, fontSize = 12.5.sp, color = Ink))
                }
            }
            Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("همه", filter == "all") { filter = "all" }
                Chip("سریع‌ترین", sort) { sort = !sort }
                Chip("علاقه‌مندی‌ها", filter == "fav") { filter = "fav" }
                Chip("اروپا", filter == "europe") { filter = "europe" }
                Chip("آسیا", filter == "asia") { filter = "asia" }
                data.servers.mapNotNull { it.country }.distinct().forEach { code ->
                    Chip("${Format.flag(code)} ${Format.countryName(code)}", filter == code) { filter = code }
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton(if (model.testing) "در حال تست…" else "تست پینگ همه", icon = Icons.Zap) { model.test(data.servers) }
                SmallButton(if (model.refreshing) "در حال دریافت…" else "به‌روزرسانی", icon = Icons.Refresh) {
                    if (data.subscriptions.isEmpty()) openSubscription() else model.refresh()
                }
            }
        }
        if (data.servers.isEmpty()) item {
            Empty("هنوز سروری دریافت نشده است.")
            Box(Modifier.fillMaxWidth(), Alignment.Center) { SmallButton("افزودن اشتراک", icon = Icons.Link, onClick = openSubscription) }
        } else {
            item {
                ServerRow("⚡", "انتخاب خودکار", "کم‌ترین تأخیر در تست واقعی", data.settings.autoServer, onClick = model::selectAuto)
            }
            if (list.isEmpty()) item { Empty("سروری با این مشخصات پیدا نشد.") }
            items(list, key = { it.id }) { server ->
                ServerRow(
                    Format.flag(server.country), server.name,
                    "${Format.countryName(server.country)} · ${server.protocol.uppercase()} · ${server.transport}",
                    !data.settings.autoServer && data.selectedId == server.id, server,
                    { model.test(listOf(server)) }, { model.favorite(server) },
                ) { model.select(server) }
            }
        }
    }
}

@Composable
private fun ServerRow(
    flag: String, name: String, sub: String, selected: Boolean, server: Server? = null,
    onTest: () -> Unit = {}, onFavorite: () -> Unit = {}, onClick: () -> Unit,
) = Row(
    Modifier.fillMaxWidth().card(16.dp, if (selected) BlueSoft2 else Color.White, if (selected) Blue else Line)
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    FlagTile(flag)
    Column(Modifier.weight(1f)) {
        Label(name, 13f, weight = FontWeight.Bold)
        Label(sub, 11f, color = Muted)
    }
    if (server != null) {
        val ping = server.ping
        val text = when {
            ping == null -> "تست"
            ping < 0 -> "در دسترس نیست"
            else -> "${Format.fa(ping)}ms"
        }
        Label(text, 11f, Modifier.clickable(onClick = onTest).padding(6.dp),
            if (ping == null) Blue else if (ping < 0) Red else if (ping < 600) Green else Amber, FontWeight.Bold)
        Icon(Icons.Star, "علاقه‌مندی", Modifier.size(28.dp).clickable(onClick = onFavorite).padding(6.dp), if (server.favorite) Amber else Line.copy(red = 0.7f, green = 0.75f))
    }
    if (selected) Icon(Icons.Check, null, Modifier.size(16.dp), Blue)
}
