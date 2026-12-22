package ir.lajevard.vpn.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import ir.lajevard.vpn.BuildConfig
import ir.lajevard.vpn.MainViewModel
import ir.lajevard.vpn.core.Format
import ir.lajevard.vpn.core.XrayConfig
import ir.lajevard.vpn.data.AppData
import ir.lajevard.vpn.data.Repo

@Composable
fun SettingsScreen(
    model: MainViewModel, data: AppData, askNotifications: () -> Unit,
    openServers: () -> Unit, openSubscription: () -> Unit, openApps: () -> Unit,
) {
    val s = data.settings
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var killDialog by remember { mutableStateOf(false) }
    var dnsDialog by remember { mutableStateOf(false) }
    val systemVpn = { runCatching { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }; Unit }

    fun routing(change: (ir.lajevard.vpn.core.Settings) -> ir.lajevard.vpn.core.Settings) {
        Repo.settings(change)
        model.applyIfActive()
    }

    if (killDialog) Dialog("Kill Switch", "تنظیمات سیستم", { killDialog = false; systemVpn() }, { killDialog = false }) {
        Label("این گزینه فقط وقتی اتصال با خطا قطع شود، تونل را باز نگه می‌دارد تا ترافیک نشت نکند. برای محافظت کامل (حتی پس از بسته‌شدن برنامه یا ری‌استارت گوشی)، در تنظیمات VPN سیستم، «VPN همیشه روشن» و «مسدودکردن اتصال بدون VPN» را برای لاجورد فعال کنید.", 12.5f)
    }
    if (dnsDialog) {
        var value by remember { mutableStateOf(s.dns) }
        Dialog("تنظیمات DNS", "ذخیره", {
            if (XrayConfig.validDns(value.trim())) {
                routing { it.copy(dns = value.trim()) }
                dnsDialog = false
            }
        }, { dnsDialog = false }) {
            Column {
                OutlinedTextField(value, { value = it }, singleLine = true, isError = !XrayConfig.validDns(value.trim()))
                Label("یک آدرس IPv4 یا آدرس DoH با https", 11f, color = Muted)
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 8.dp, bottom = 16.dp)) {
        PageTitle("تنظیمات", "پیکربندی اپلیکیشن")
        Group("اتصال") {
            SettingRow(Icons.Zap, "اتصال خودکار", "اتصال به محض باز کردن برنامه", s.autoConnect) { Repo.settings { it.copy(autoConnect = !it.autoConnect) } }
            SettingRow(Icons.Refresh, "اتصال مجدد خودکار", "پس از قطع ناخواسته", s.autoReconnect) { Repo.settings { it.copy(autoReconnect = !it.autoReconnect) } }
            SettingRow(Icons.Globe, "سرور پیش‌فرض", if (s.autoServer) "انتخاب خودکار" else data.selected?.name ?: "انتخاب نشده", onClick = openServers)
            SettingRow(Icons.Link, "مدیریت اشتراک", "${Format.fa(data.subscriptions.size)} اشتراک · ${Format.fa(data.servers.size)} سرور", onClick = openSubscription)
            SettingRow(Icons.Shield, "پروتکل", data.selected?.protocol?.uppercase() ?: "نامشخص")
            SettingRow(Icons.Sliders, "تنظیمات DNS", "\u2066${s.dns}\u2069") { dnsDialog = true }
            SettingRow(Icons.Globe, "دامنه‌های ir. مستقیم", "مسیریابی بدون VPN برای سایت‌های ‎.ir", s.iranDirect) { routing { it.copy(iranDirect = !it.iranDirect) } }
        }
        Group("حریم خصوصی") {
            SettingRow(Icons.Lock, "Kill Switch", "مسدودکردن اینترنت در صورت افت اتصال", s.killSwitch) {
                Repo.settings { it.copy(killSwitch = !it.killSwitch) }
                if (!s.killSwitch) killDialog = true
            }
            SettingRow(Icons.Shield, "VPN همیشه روشن", "تنظیمات سیستم اندروید", onClick = systemVpn)
            SettingRow(Icons.Shield, "جلوگیری از نشت DNS", "ارسال درخواست‌های DNS از تونل", s.dnsLeak) { routing { it.copy(dnsLeak = !it.dnsLeak) } }
            SettingRow(Icons.Apps, "Split Tunneling", "انتخاب برنامه‌های عبوری از تونل", s.split) { routing { it.copy(split = !it.split) } }
            SettingRow(Icons.Apps, "مدیریت برنامه‌ها", "${Format.fa(s.splitApps.size)} برنامه انتخاب شده", onClick = openApps)
        }
        Group("پشتیبانی و ارتباط") {
            SettingRow(Icons.Send, "کانال تلگرام", "\u2066@lajevard_vpn\u2069", tint = Tg, soft = TgSoft) { runCatching { uri.openUri(TELEGRAM_URL) } }
        }
        Group("برنامه") {
            SettingRow(Icons.Bell, "اعلان‌ها", "اطلاع‌رسانی وضعیت اتصال", s.notifications) {
                Repo.settings { it.copy(notifications = !it.notifications) }
                if (!s.notifications) askNotifications()
            }
            SettingRow(Icons.Zap, "سرعت در نوار اعلان", "نمایش دانلود و آپلود لحظه‌ای", s.showSpeed) { Repo.settings { it.copy(showSpeed = !it.showSpeed) } }
            SettingRow(Icons.Globe, "زبان", "فارسی")
            SettingRow(Icons.Info, "درباره", "نسخه ${Format.fa(BuildConfig.VERSION_NAME)} · موتور Xray")
        }
    }
}
