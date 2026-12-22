package ir.lajevard.vpn

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import ir.lajevard.vpn.data.Repo
import ir.lajevard.vpn.vpn.LajevardVpnService
import ir.lajevard.vpn.vpn.Vpn

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Vpn.initCore(this)
        LajevardVpnService.createChannels(this)
        Repo.onNotice = notify@{ notice ->
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return@notify
            val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            @Suppress("DEPRECATION")
            val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(this, LajevardVpnService.CHANNEL_NEWS)
            else android.app.Notification.Builder(this)
            val built = builder.setSmallIcon(R.drawable.ic_shield).setContentTitle(notice.title).setContentText(notice.body)
                .setContentIntent(open).setAutoCancel(true).build()
            getSystemService(NotificationManager::class.java).notify(notice.id.hashCode(), built)
        }
    }
}
