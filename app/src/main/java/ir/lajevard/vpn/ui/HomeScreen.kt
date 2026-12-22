package ir.lajevard.vpn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.lajevard.vpn.MainViewModel
import ir.lajevard.vpn.core.Format
import ir.lajevard.vpn.data.AppData
import ir.lajevard.vpn.vpn.Status
import ir.lajevard.vpn.vpn.VpnState
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(model: MainViewModel, data: AppData, vpn: VpnState, connect: () -> Unit, openServers: () -> Unit) {
    val status = vpn.status
    val connected = status == Status.CONNECTED
    val busy = status == Status.CONNECTING || status == Status.RECONNECTING || status == Status.DISCONNECTING
    val (title, titleColor) = when (status) {
        Status.DISCONNECTED -> "قطع" to Ink
        Status.CONNECTING -> "در حال اتصال…" to Amber
        Status.CONNECTED -> "متصل" to Blue
        Status.RECONNECTING -> "در حال اتصال مجدد…" to Amber
        Status.DISCONNECTING -> "در حال قطع اتصال…" to Amber
        Status.ERROR -> "خطا" to Red
    }
    val animated by animateColorAsState(titleColor, label = "status")
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vpn.since) {
        while (vpn.since != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val server = if (status == Status.DISCONNECTED) data.selected else vpn.server ?: data.selected
    val ping = if (connected) vpn.ping else server?.ping?.takeIf { it >= 0 }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height).padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Label("وضعیت اتصال", 11f, color = Muted)
            Label(title, 24f, color = animated, weight = FontWeight.ExtraBold)
            if (vpn.error != null) Label(vpn.error, 11f, color = if (status == Status.ERROR) Red else Muted)
            PowerButton(connected, busy, status == Status.ERROR) {
                if (status == Status.DISCONNECTED || (status == Status.ERROR && !vpn.blocking)) connect()
                else if (status != Status.DISCONNECTING) model.disconnect()
            }
            Label(Format.duration(vpn.since?.let { (now - it).coerceAtLeast(0) } ?: 0), 15f, color = if (connected) Blue else Muted, weight = FontWeight.Medium)
            Row(
                Modifier.padding(top = 20.dp).fillMaxWidth().card(18.dp).clickable(onClick = openServers).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlagTile(Format.flag(server?.country), 42.dp)
                Column(Modifier.weight(1f)) {
                    Label(if (data.settings.autoServer && status == Status.DISCONNECTED) "انتخاب خودکار" else server?.name ?: "سروری انتخاب نشده", 13.5f, weight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (ping != null) Label("${Format.fa(ping)}ms", 11f, color = Green, weight = FontWeight.Bold)
                        Label(server?.let { "${Format.countryName(it.country)} · ${it.protocol.uppercase()}" } ?: "افزودن اشتراک از تنظیمات", 11f, color = Muted)
                    }
                }
                Icon(Icons.Chevron, null, Modifier.size(15.dp), Faint)
            }
            Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat(Format.speed(vpn.down), "دانلود MB/s")
                Stat(Format.speed(vpn.up), "آپلود MB/s")
                Stat(if (connected && vpn.ping != null) Format.fa(vpn.ping) else "—", "پینگ ms")
            }
        }
    }
}

@Composable
private fun RowScope.Stat(value: String, label: String) = Column(
    Modifier.weight(1f).card(14.dp).padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Label(value, 14f, weight = FontWeight.Bold)
    Label(label, 9.5f, color = Muted)
}

@Composable
private fun PowerButton(on: Boolean, busy: Boolean, error: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val wave by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(if (busy) 1200 else 2800, easing = LinearOutSlowInEasing)), label = "wave")
    val fill = if (on) Brush.linearGradient(listOf(Color(0xFF4D94FF), Blue, BlueDark))
    else Brush.radialGradient(listOf(Color.White, Color(0xFFF5F9FF)))
    val accent = if (error) Red else if (busy) Amber else Blue
    Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(220.dp), Alignment.Center) {
        if (on || busy) Box(Modifier.size(216.dp).scale(0.87f + 0.13f * wave).border(1.dp, accent.copy(alpha = 0.55f * (1 - wave)), CircleShape))
        Box(
            Modifier.size(188.dp)
                .shadow(if (on) 22.dp else 8.dp, CircleShape, ambientColor = Blue, spotColor = if (on) Blue else Ink)
                .clip(CircleShape).background(fill).border(1.dp, if (on) Color.Transparent else Line, CircleShape)
                .clickable(onClick = onClick),
            Alignment.Center,
        ) { Icon(Icons.Power, "اتصال یا قطع", Modifier.size(62.dp), if (on) Color.White else accent) }
    }
}
