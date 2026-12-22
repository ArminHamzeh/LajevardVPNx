package ir.lajevard.vpn.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import ir.lajevard.vpn.MainViewModel
import ir.lajevard.vpn.core.Format
import ir.lajevard.vpn.core.Subscription
import ir.lajevard.vpn.data.AppData
import ir.lajevard.vpn.data.Repo

@Composable
fun SubscriptionScreen(model: MainViewModel, data: AppData) {
    var editing by remember { mutableStateOf<Subscription?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Subscription?>(null) }

    if (adding || editing != null) {
        val current = editing
        var name by remember { mutableStateOf(current?.name ?: "") }
        var url by remember { mutableStateOf(current?.url ?: "") }
        var error by remember { mutableStateOf<String?>(null) }
        val close = { adding = false; editing = null }
        Dialog(if (current == null) "افزودن اشتراک" else "ویرایش اشتراک", "ذخیره و دریافت", {
            error = Repo.saveSubscription(current?.id, name, url)
            if (error == null) {
                close()
                Repo.data.value.subscriptions.firstOrNull { it.url == url.trim() }?.let { model.refresh(listOf(it.id)) }
            }
        }, close) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Label("نام (اختیاری)", 12f) }, singleLine = true)
                // Hidden on screen because the link is a credential.
                OutlinedTextField(url, { url = it }, label = { Label("لینک اشتراک", 12f) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false))
                error?.let { Label(it, 11.5f, color = Red) }
            }
        }
    }
    deleting?.let { sub ->
        Dialog("حذف اشتراک", "حذف", {
            Repo.deleteSubscription(sub.id)
            deleting = null
        }, { deleting = null }) { Label("«${sub.name}» و سرورهای آن حذف شوند؟", 12.5f) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PageTitle("اشتراک‌ها", "لینک‌ها رمزنگاری‌شده روی همین گوشی می‌مانند")
        SmallButton("افزودن اشتراک", icon = Icons.Link) { adding = true }
        if (data.subscriptions.isEmpty()) Empty("هنوز اشتراکی اضافه نشده است.")
        data.subscriptions.forEach { sub ->
            Column(Modifier.fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Label(sub.name, 13.5f, weight = FontWeight.Bold)
                Label("${Format.fa(data.servers.count { it.subId == sub.id })} سرور" +
                    if (sub.skipped > 0) " · ${Format.fa(sub.skipped)} مورد پشتیبانی‌نشده" else "", 11f, color = Muted)
                Label(if (sub.updatedAt == 0L) "هنوز به‌روزرسانی نشده" else "آخرین به‌روزرسانی: ${jalali(sub.updatedAt)} · ${clock(sub.updatedAt)}", 11f, color = Muted)
                if (sub.used != null && sub.total != null && sub.total > 0) Label("مصرف: ${Format.size(sub.used)} از ${Format.size(sub.total)}", 11f, color = Muted)
                if (sub.expire != null && sub.expire > 0) Label("انقضا: ${jalali(sub.expire * 1000)}", 11f, color = Muted)
                if (sub.expired()) Label("این اشتراک منقضی شده است", 11.5f, color = Red, weight = FontWeight.Bold)
                sub.error?.let { Label(it, 11.5f, color = Red) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton(if (model.refreshing) "در حال دریافت…" else "به‌روزرسانی", icon = Icons.Refresh) { model.refresh(listOf(sub.id)) }
                    SmallButton("ویرایش", icon = Icons.Edit) { editing = sub }
                    SmallButton("حذف", icon = Icons.Trash) { deleting = sub }
                }
            }
        }
    }
}
