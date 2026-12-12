package dev.feng.appstore27

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun AccountScreen() {
    val p = pal()
    val updates by produceState<List<AppItem>?>(null, Store.installedTick) { value = findUpdates() }
    Column(Modifier.fillMaxSize().background(p.bg)) {
        Row(Modifier.fillMaxWidth().padding(top = topInset() + 12.dp, start = 20.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Account", 34f, FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(Modifier.size(34.dp).clip(CircleShape).background(p.card).clickable { Nav.pop() }, contentAlignment = Alignment.Center) { Ic("close", p.label, 20.dp) }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 60.dp)) {
            item {
                Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card).clickable { Nav.push(Route.EditProfile) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(60.dp).clip(CircleShape).background(Color(0xFFE5E5EA)), contentAlignment = Alignment.Center) {
                        val ph = Store.accountPhoto
                        if (ph != null) RemoteImage(ph, Modifier.fillMaxSize()) else Ic("person", p.blue, 40.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        T(Store.accountName.ifBlank { "Your Name" }, 19f, FontWeight.SemiBold)
                        T("Local account · stored on this device", 13f, color = p.secondary)
                    }
                    Ic("chevron", p.secondary, 18.dp)
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card)) {
                    NavRow("Purchased", null) { Nav.push(Route.MyApps) }
                    NavRow("Updates", updates?.size?.takeIf { it > 0 }?.toString()) { Nav.push(Route.Updates) }
                    NavRow("Download History", null) { Nav.push(Route.History) }
                    NavRow("Wishlist", Store.wishlist.size.takeIf { it > 0 }?.toString(), last = true) { Nav.push(Route.Wishlist) }
                }
            }
        }
    }
}

@Composable
fun NavRow(title: String, badge: String?, last: Boolean = false, onClick: () -> Unit) {
    val p = pal()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        T(title, 17f, modifier = Modifier.weight(1f))
        if (badge != null) Box(Modifier.clip(CircleShape).background(Color(0xFFFF3B30)).padding(horizontal = 8.dp, vertical = 2.dp)) { T(badge, 13f, FontWeight.Bold, Color.White) }
        Spacer(Modifier.width(8.dp))
        Ic("chevron", p.secondary, 18.dp)
    }
    if (!last) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(p.sep))
}

suspend fun findUpdates(): List<AppItem> {
    val ids = Store.managedIds().filter { id -> Store.history.firstOrNull { it.id == id }?.let { h -> Store.installed(AppItem(id, h.name)) != null } == true }
    return coroutineScope {
        ids.map { id ->
            async {
                val h = Store.history.first { it.id == id }
                val a = AppItem(id, h.name, iconUrl = h.icon, source = if (id.startsWith("gh:")) "GitHub" else "F-Droid")
                try { Sources.latest(a) } catch (e: Exception) { a }
            }
        }.map { it.await() }.filter { Store.needsUpdate(it) }
    }
}

@Composable
fun UpdatesScreen() {
    val p = pal()
    val list by produceState<List<AppItem>?>(null, Store.installedTick) { value = findUpdates() }
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Updates") {
            if (!list.isNullOrEmpty()) T("Update All", 16f, color = p.blue, modifier = Modifier.clickable { list!!.forEach { Store.start(it) } })
        }
        val l = list
        when {
            l == null -> Loading()
            l.isEmpty() -> Empty("All apps are up to date")
            else -> LazyColumn(contentPadding = PaddingValues(16.dp)) { items(l.size) { AppRow(l[it], it < l.size - 1) } }
        }
    }
}

@Composable
fun MyAppsScreen() {
    val p = pal()
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Purchased")
        val ids = Store.managedIds()
        val items = ids.map { id -> Store.history.first { it.id == id }.let { h -> AppItem(id, h.name, iconUrl = h.icon, summary = "v${h.version}", source = if (id.startsWith("gh:")) "GitHub" else "F-Droid") } }
        if (items.isEmpty()) Empty("Apps you get from App Store appear here")
        else LazyColumn(contentPadding = PaddingValues(16.dp)) { items(items.size) { AppRow(items[it], it < items.size - 1) } }
    }
}

@Composable
fun HistoryScreen() {
    val p = pal()
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Download History") {
            if (Store.history.isNotEmpty()) T("Clear", 16f, color = p.blue, modifier = Modifier.clickable { Store.clearHistory() })
        }
        if (Store.history.isEmpty()) Empty("No downloads yet")
        else LazyColumn(contentPadding = PaddingValues(16.dp)) {
            items(Store.history.size) { i ->
                val h = Store.history[i]
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(h.icon, 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        T(h.name, 16f, FontWeight.Medium, maxLines = 1)
                        T(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(h.time)), 12f, color = p.secondary)
                    }
                    T(if (h.ok) "Installed" else "Failed", 13f, FontWeight.SemiBold, if (h.ok) Color(0xFF34C759) else Color(0xFFFF3B30))
                }
            }
        }
    }
}

@Composable
fun WishlistScreen() {
    val p = pal()
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Wishlist")
        if (Store.wishlist.isEmpty()) Empty("Tap the heart on an app to save it here")
        else LazyColumn(contentPadding = PaddingValues(16.dp)) {
            items(Store.wishlist.size) { i -> AppRow(Store.wishlist[i], i < Store.wishlist.size - 1) }
        }
    }
}

@Composable
fun Empty(msg: String) {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { T(msg, 16f, color = pal().secondary) }
}

@Composable
fun EditProfileScreen() {
    val p = pal()
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(Store.accountName) }
    var photo by remember { mutableStateOf(Store.accountPhoto) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val f = File(ctx.filesDir, "avatar_${System.currentTimeMillis()}.jpg")
                ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                photo = f.path
            } catch (_: Exception) { Store.say("Couldn't load that photo") }
        }
    }
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Edit Profile") {
            T("Done", 17f, FontWeight.SemiBold, p.blue, modifier = Modifier.clickable { Store.saveAccount(name.trim(), photo); Nav.pop() })
        }
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(110.dp).clip(CircleShape).background(Color(0xFFE5E5EA)).clickable { pick.launch("image/*") }, contentAlignment = Alignment.Center) {
                val ph = photo
                if (ph != null) RemoteImage(ph, Modifier.fillMaxSize()) else Ic("person", p.blue, 70.dp)
            }
            T("Choose Photo", 16f, color = p.blue, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp).clickable { pick.launch("image/*") })
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card).padding(16.dp)) {
                BasicTextField(name, { name = it }, singleLine = true, textStyle = TextStyle(color = p.label, fontSize = 17.sp), cursorBrush = SolidColor(p.blue),
                    decorationBox = { inner -> Box { if (name.isEmpty()) T("Name", 17f, color = p.secondary); inner() } })
            }
            if (photo != null) T("Remove Photo", 16f, color = Color(0xFFFF3B30), modifier = Modifier.padding(top = 20.dp).clickable { photo = null })
        }
    }
}
