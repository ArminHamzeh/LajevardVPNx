package ir.lajevard.vpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.lajevard.vpn.data.AppData
import ir.lajevard.vpn.data.Repo

const val TELEGRAM_URL = "https://t.me/lajevard_vpn"

@Composable
fun NotificationsScreen(data: AppData) {
    val uri = LocalUriHandler.current
    fun open(url: String) { runCatching { uri.openUri(url) } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
        item {
            PageTitle("اعلان‌ها", "آخرین اطلاع‌رسانی‌ها")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Tg, Tg2))).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    Tile(44.dp, 13.dp, Color.White.copy(alpha = 0.2f)) { Icon(Icons.Send, null, Modifier.size(22.dp), Color.White) }
                    Column {
                        Label("کانال تلگرام لاجورد", 14f, color = Color.White, weight = FontWeight.ExtraBold)
                        Label("\u2066@lajevard_vpn\u2069", 11.5f, color = Color.White.copy(alpha = 0.85f))
                    }
                }
                Label("اخبار، سرورهای جدید، و کدهای تخفیف را اول از همه در کانال تلگرام ما ببینید.", 11.5f, Modifier.padding(vertical = 10.dp), Color.White)
                Label("عضویت در کانال", 12.5f,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Color.White).clickable { open(TELEGRAM_URL) }.padding(11.dp),
                    Tg, FontWeight.Bold, TextAlign.Center)
            }
            if (data.notices.any { !it.read }) SmallButton("علامت‌گذاری همه به‌عنوان خوانده‌شده", Modifier.padding(top = 14.dp)) {
                Repo.update { d -> d.copy(notices = d.notices.map { it.copy(read = true) }) }
            }
        }
        if (data.notices.isEmpty()) item { Empty("اعلانی وجود ندارد.") }
        items(data.notices, key = { it.id }) { n ->
            val (tint, soft, icon) = when (n.type) {
                "success" -> Triple(Green, GreenSoft, Icons.Check)
                "warning" -> Triple(Amber, AmberSoft, Icons.Clock)
                "error" -> Triple(Red, RedSoft, Icons.Info)
                "promo" -> Triple(Tg, TgSoft, Icons.Send)
                else -> Triple(Blue, BlueSoft, Icons.Info)
            }
            Row(
                Modifier.fillMaxWidth().card(16.dp, if (n.read) Color.White else BlueSoft2).clickable {
                    Repo.update { d -> d.copy(notices = d.notices.map { if (it.id == n.id) it.copy(read = true) else it }) }
                    n.url?.let(::open)
                }.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Tile(36.dp, 11.dp, soft) { Icon(icon, null, Modifier.size(17.dp), tint) }
                Column(Modifier.weight(1f)) {
                    Label(n.title, 12.5f, weight = FontWeight.Bold)
                    Label(n.body, 11f, color = Muted)
                    Label("${jalali(n.time)} · ${clock(n.time)}", 10f, color = Faint)
                }
                if (!n.read) Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(Blue))
            }
        }
    }
}
