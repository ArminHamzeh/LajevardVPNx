package ir.lajevard.vpn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Label(text: String, size: Float, modifier: Modifier = Modifier, color: Color = Ink, weight: FontWeight = FontWeight.Normal, align: TextAlign? = null) =
    Text(text, modifier, color = color, fontSize = size.sp, lineHeight = (size * 1.5f).sp, fontWeight = weight, fontFamily = Vazir, textAlign = align)

fun Modifier.card(radius: Dp = 16.dp, fill: Color = Color.White, border: Color = Line): Modifier =
    clip(RoundedCornerShape(radius)).background(fill).border(1.dp, border, RoundedCornerShape(radius))

@Composable
fun Tile(size: Dp, radius: Dp = 12.dp, fill: Color = TileBg, content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(fill), Alignment.Center, content = content)

@Composable
fun FlagTile(flag: String, size: Dp = 40.dp) = Box(Modifier.size(size).card(12.dp, TileBg), Alignment.Center) { Label(flag, 19f) }

@Composable
fun PageTitle(title: String, subtitle: String) = Column(Modifier.padding(top = 4.dp, bottom = 14.dp)) {
    Label(title, 22f, weight = FontWeight.ExtraBold)
    Label(subtitle, 12f, color = Muted)
}

@Composable
fun Chip(text: String, active: Boolean = false, onClick: () -> Unit) = Box(
    Modifier.card(100.dp, if (active) Blue else Color.White, if (active) Blue else Line).clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 7.dp)
) { Label(text, 11.5f, color = if (active) Color.White else Ink2, weight = FontWeight.Bold) }

@Composable
fun Toggle(on: Boolean) {
    val color by animateColorAsState(if (on) Blue else Line, label = "track")
    val shift by animateDpAsState(if (on) 18.dp else 0.dp, label = "thumb")
    Box(Modifier.size(44.dp, 26.dp).clip(CircleShape).background(color).padding(3.dp)) {
        Box(Modifier.offset(x = shift).size(20.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun SettingRow(
    icon: ImageVector, title: String, sub: String, toggle: Boolean? = null, tint: Color = Blue, soft: Color = BlueSoft,
    onClick: (() -> Unit)? = null,
) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Tile(34.dp, 10.dp, soft) { Icon(icon, null, Modifier.size(16.dp), tint) }
    Column(Modifier.weight(1f)) {
        Label(title, 13f, weight = FontWeight.Bold)
        Label(sub, 11f, color = Muted)
    }
    if (toggle != null) Toggle(toggle) else if (onClick != null) Icon(Icons.Chevron, null, Modifier.size(15.dp), Faint)
}

@Composable
fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Label(title, 11.5f, Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 8.dp), Muted, FontWeight.Bold)
    Column(Modifier.fillMaxWidth().card(18.dp), content = content)
}

@Composable
fun Empty(text: String) = Label(text, 12.5f, Modifier.fillMaxWidth().padding(32.dp), Muted, align = TextAlign.Center)

@Composable
fun SmallButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) = Row(
    modifier.card(10.dp).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    if (icon != null) Icon(icon, null, Modifier.size(13.dp), Ink2)
    Label(text, 10.5f, color = Ink2, weight = FontWeight.Bold)
}

@Composable
fun Dialog(title: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, content: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, containerColor = Color.White,
    title = { Label(title, 16f, weight = FontWeight.Bold) },
    text = content,
    confirmButton = { TextButton(onConfirm) { Label(confirm, 12.5f, color = Blue, weight = FontWeight.Bold) } },
    dismissButton = { TextButton(onDismiss) { Label("انصراف", 12.5f, color = Muted) } },
)
