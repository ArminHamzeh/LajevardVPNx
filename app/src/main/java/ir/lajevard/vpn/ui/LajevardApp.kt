package ir.lajevard.vpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ir.lajevard.vpn.MainViewModel

private fun NavHostController.go(route: String) = navigate(route) {
    popUpTo("home") { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun LajevardApp(model: MainViewModel, connect: () -> Unit, askNotifications: () -> Unit) = LajevardTheme {
    val data by model.data.collectAsState()
    val vpn by model.vpn.collectAsState()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.White, Bg)))) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Label("لاجورد", 20f, weight = FontWeight.ExtraBold)
            Box(Modifier.size(36.dp).card(11.dp, TileBg).clickable { nav.go("notifications") }, Alignment.Center) {
                Icon(Icons.Bell, "اعلان‌ها", Modifier.size(17.dp), Ink2)
                if (data.notices.any { !it.read }) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(7.dp).clip(CircleShape).background(Red))
            }
        }
        NavHost(nav, "home", Modifier.weight(1f)) {
            composable("home") { HomeScreen(model, data, vpn, connect) { nav.go("servers") } }
            composable("servers") { ServersScreen(model, data) { nav.navigate("subscription") } }
            composable("history") { HistoryScreen(data) }
            composable("notifications") { NotificationsScreen(data) }
            composable("settings") {
                SettingsScreen(model, data, askNotifications, { nav.go("servers") }, { nav.navigate("subscription") }, { nav.navigate("apps") })
            }
            composable("subscription") { SubscriptionScreen(model, data) }
            composable("apps") { AppsScreen(model, data) }
        }
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
            listOf(Triple("home", "خانه", Icons.Home), Triple("servers", "سرورها", Icons.Globe),
                Triple("history", "تاریخچه", Icons.Clock), Triple("settings", "تنظیمات", Icons.Sliders)).forEach { (id, title, icon) ->
                val color = if (route == id) Blue else Muted
                Column(Modifier.weight(1f).clickable { nav.go(id) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, Modifier.size(20.dp), color)
                    Label(title, 10.5f, color = color, weight = FontWeight.Bold)
                }
            }
        }
    }
}
