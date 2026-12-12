package dev.feng.appstore27

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { Store.installedTick++ }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, pkgReceiver, f, ContextCompat.RECEIVER_EXPORTED)
        setContent { StoreApp() }
    }

    override fun onResume() { super.onResume(); Store.installedTick++ }

    override fun onDestroy() { unregisterReceiver(pkgReceiver); super.onDestroy() }
}

@Composable
fun StoreApp() {
    val p = pal()
    var tab by remember { mutableIntStateOf(0) }
    val top = Nav.stack.lastOrNull()
    val view = androidx.compose.ui.platform.LocalView.current
    val dark = when (Store.theme) { 1 -> false; 2 -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
    SideEffect {
        val w = (view.context as? android.app.Activity)?.window
        if (w != null) {
            val c = androidx.core.view.WindowCompat.getInsetsController(w, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }
    BackHandler(enabled = Nav.stack.isNotEmpty()) { Nav.pop() }
    BackHandler(enabled = Nav.stack.isEmpty() && tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        when (tab) {
            0 -> TodayScreen()
            1 -> GamesScreen()
            2 -> AppsScreen()
            3 -> ArcadeScreen()
            else -> SearchScreen()
        }
        GlassBar(tab, { tab = it }, Modifier.align(Alignment.BottomCenter))

        AnimatedContent(
            targetState = top,
            transitionSpec = {
                if (Nav.pushing) {
                    (slideInHorizontally(tween(320)) { it }) togetherWith (fadeOut(tween(250)) + slideOutHorizontally(tween(320)) { -it / 5 })
                } else {
                    (fadeIn(tween(250)) + slideInHorizontally(tween(320)) { -it / 5 }) togetherWith (slideOutHorizontally(tween(320)) { it })
                }
            },
            label = "route",
        ) { r ->
            if (r != null) Box(Modifier.fillMaxSize().background(pal().bg)) {
                when (r) {
                    is Route.Detail -> DetailScreen(r.app)
                    is Route.Category -> CategoryScreen(r.name)
                    is Route.Shot -> ShotViewer(r.urls, r.index)
                    Route.Account -> AccountScreen()
                    Route.EditProfile -> EditProfileScreen()
                    Route.Updates -> UpdatesScreen()
                    Route.Installed -> InstalledScreen()
                    Route.Settings -> SettingsScreen()
                    Route.History -> HistoryScreen()
                    Route.Wishlist -> WishlistScreen()
                }
            }
        }

        Store.toast?.let { msg ->
            Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 24.dp, end = 24.dp)
                .clip(CircleShape).background(p.glass).border(1.dp, Color(0x33FFFFFF), CircleShape).padding(horizontal = 18.dp, vertical = 10.dp)) {
                T(msg, 14f, FontWeight.Medium, p.label, maxLines = 2)
            }
        }
    }
}
