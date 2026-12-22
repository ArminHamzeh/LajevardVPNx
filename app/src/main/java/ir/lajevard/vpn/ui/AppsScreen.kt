package ir.lajevard.vpn.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.lajevard.vpn.MainViewModel
import ir.lajevard.vpn.core.SplitMode
import ir.lajevard.vpn.data.AppData
import ir.lajevard.vpn.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen(model: MainViewModel, data: AppData) {
    val context = LocalContext.current
    val apps by produceState(emptyList<Pair<String, String>>()) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.filter { it.first != context.packageName }.sortedBy { it.second.lowercase() }
        }
    }
    // Apply the new list once, when the user leaves this screen.
    val initial = remember { data.settings.splitMode to data.settings.splitApps }
    DisposableEffect(Unit) {
        onDispose {
            val s = Repo.data.value.settings
            if (s.split && initial != s.splitMode to s.splitApps) model.applyIfActive()
        }
    }
    val settings = data.settings
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
        item {
            PageTitle("برنامه‌ها", "در حالت «مسدودکردن بدون VPN» سیستم، برنامه‌های خارج از تونل اینترنت ندارند")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("انتخابی‌ها بدون VPN", settings.splitMode == SplitMode.EXCLUDE) { Repo.settings { it.copy(splitMode = SplitMode.EXCLUDE) } }
                Chip("فقط انتخابی‌ها با VPN", settings.splitMode == SplitMode.ONLY) { Repo.settings { it.copy(splitMode = SplitMode.ONLY) } }
            }
        }
        if (apps.isEmpty()) item { Empty("در حال خواندن برنامه‌ها…") }
        items(apps, key = { it.first }) { (pkg, label) ->
            Row(
                Modifier.fillMaxWidth().card().clickable {
                    Repo.settings { it.copy(splitApps = if (pkg in it.splitApps) it.splitApps - pkg else it.splitApps + pkg) }
                }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(label, 13f, Modifier.weight(1f), weight = FontWeight.Bold)
                Toggle(pkg in settings.splitApps)
            }
        }
    }
}
