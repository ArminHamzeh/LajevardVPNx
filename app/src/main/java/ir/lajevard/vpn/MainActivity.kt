package ir.lajevard.vpn

import android.Manifest
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import ir.lajevard.vpn.ui.LajevardApp

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    private val permission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) model.connect()
        else Toast.makeText(this, "برای اتصال، مجوز VPN لازم است", Toast.LENGTH_LONG).show()
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val light = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = light, navigationBarStyle = light)
        setContent { LajevardApp(model, ::requestConnect, ::askNotifications) }
        if (savedInstanceState == null) {
            askNotifications()
            if (model.shouldAutoConnect() && VpnService.prepare(this) == null) model.connect()
        }
    }

    private fun requestConnect() {
        val intent = VpnService.prepare(this)
        if (intent == null) model.connect() else permission.launch(intent)
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
