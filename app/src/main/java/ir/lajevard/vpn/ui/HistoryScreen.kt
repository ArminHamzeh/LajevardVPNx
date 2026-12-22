package ir.lajevard.vpn.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.lajevard.vpn.core.Format
import ir.lajevard.vpn.core.Session
import ir.lajevard.vpn.data.AppData
import ir.lajevard.vpn.data.Repo
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Jalali date from the platform ICU calendar (API 24+). */
fun jalali(time: Long): String =
    android.icu.text.SimpleDateFormat("d MMMM y", android.icu.util.ULocale("fa_IR@calendar=persian")).format(Date(time))

fun clock(time: Long): String = Format.fa(SimpleDateFormat("HH:mm", Locale.US).format(Date(time)))

private fun startOfDay(daysBack: Int) = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -daysBack)
}.timeInMillis

private fun total(sessions: List<Session>, from: Long) = sessions.sumOf { (it.end - maxOf(it.start, from)).coerceAtLeast(0) }

@Composable
fun HistoryScreen(data: AppData) {
    var confirm by remember { mutableStateOf(false) }
    val sessions = data.sessions
    val all = listOfNotNull(data.active) + sessions
    // The Iranian week starts on Saturday.
    val week = startOfDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK) % 7)
    if (confirm) Dialog("پاک‌کردن تاریخچه", "پاک کن", {
        Repo.update { it.copy(sessions = emptyList()) }
        confirm = false
    }, { confirm = false }) { Label("همه‌ی نشست‌های ثبت‌شده حذف شوند؟", 12.5f) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
        item {
            PageTitle("تاریخچه", "خلاصه‌ی اتصال‌های شما")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Summary("مدت کل اتصال", Format.duration(total(all, 0)))
                    Summary("تعداد نشست‌ها", Format.fa(all.size))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Summary("امروز", Format.duration(total(all, startOfDay(0))))
                    Summary("این هفته", Format.duration(total(all, week)))
                }
            }
            if (sessions.isNotEmpty()) SmallButton("پاک‌کردن تاریخچه", Modifier.padding(top = 12.dp), Icons.Trash) { confirm = true }
        }
        if (sessions.isEmpty()) item { Empty("هنوز نشست پایان‌یافته‌ای ثبت نشده است.") }
        items(sessions) { s ->
            Row(
                Modifier.fillMaxWidth().card().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlagTile(Format.flag(s.country))
                Column(Modifier.weight(1f)) {
                    Label(s.server, 13f, weight = FontWeight.Bold)
                    Label("${jalali(s.start)} · ${clock(s.start)} تا ${clock(s.end)}", 11f, color = Muted)
                    Label("↓ ${Format.size(s.down)} · ↑ ${Format.size(s.up)}", 11f, color = Muted)
                    Label(s.result, 10f, color = Faint)
                }
                Label(Format.duration(s.end - s.start), 12f, color = Blue, weight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RowScope.Summary(label: String, value: String) = Column(Modifier.weight(1f).card().padding(14.dp)) {
    Label(label, 10.5f, color = Muted, weight = FontWeight.Medium)
    Label(value, 20f, weight = FontWeight.ExtraBold)
}
