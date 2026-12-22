package ir.lajevard.vpn.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import ir.lajevard.vpn.R

val Ink = Color(0xFF0A2540)
val Ink2 = Color(0xFF344766)
val Muted = Color(0xFF7A8AA8)
val Line = Color(0xFFE6EEFB)
val Bg = Color(0xFFF7FAFF)
val Blue = Color(0xFF0057FF)
val BlueDark = Color(0xFF0040CC)
val BlueSoft = Color(0xFFEAF2FF)
val BlueSoft2 = Color(0xFFF2F7FF)
val Green = Color(0xFF10B981)
val GreenSoft = Color(0xFFECFDF5)
val Amber = Color(0xFFF59E0B)
val AmberSoft = Color(0xFFFEF3C7)
val Red = Color(0xFFEF4444)
val RedSoft = Color(0xFFFEE2E2)
val Tg = Color(0xFF0088CC)
val Tg2 = Color(0xFF229ED9)
val TgSoft = Color(0xFFE6F4FB)
val TileBg = Color(0xFFF3F7FD)
val Faint = Color(0xFF9FB0CC)

val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal), Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold), Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold),
)

@Composable
fun LajevardTheme(content: @Composable () -> Unit) {
    val base = TextStyle(fontFamily = Vazir, color = Ink)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = lightColorScheme(primary = Blue, background = Bg, surface = Color.White, onSurface = Ink, error = Red),
            typography = Typography(bodyLarge = base, bodyMedium = base, bodySmall = base, titleLarge = base,
                titleMedium = base, headlineSmall = base, labelLarge = base),
            content = content,
        )
    }
}
