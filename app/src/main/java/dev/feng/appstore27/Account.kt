package dev.feng.appstore27

import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.feng.catalog.AppItem
import dev.feng.catalog.Catalog
import dev.feng.catalog.Check
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

// ---------- Account ----------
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
                        TX(Store.accountName, 19f, FontWeight.SemiBold, maxLines = 1)
                        TX(Store.fengId, 13f, color = p.secondary)
                        T("Local profile · stored on this device", 12f, color = p.secondary)
                    }
                    Ic("chevron", p.secondary, 18.dp)
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card)) {
                    NavRow("Installed Apps", null) { Nav.push(Route.Installed) }
                    NavRow("Updates", updates?.size?.takeIf { it > 0 }?.toString()) { Nav.push(Route.Updates) }
                    NavRow("Download History", null) { Nav.push(Route.History) }
                    NavRow("Wishlist", Store.wishlist.size.takeIf { it > 0 }?.toString()) { Nav.push(Route.Wishlist) }
                    NavRow("Settings", null, last = true) { Nav.push(Route.Settings) }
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
        if (badge != null) Box(Modifier.clip(CircleShape).background(Color(0xFFFF3B30)).padding(horizontal = 8.dp, vertical = 2.dp)) { TX(badge, 13f, FontWeight.Bold, Color.White) }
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
                try { Catalog.latest(a) } catch (e: Exception) { a }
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

// ---------- Installed Apps (semua app pengguna di perangkat) ----------
data class InstalledApp(val pkg: String, val name: String, val version: String)

private fun loadInstalled(): List<InstalledApp> {
    val pm = Store.ctx.packageManager
    return pm.getInstalledApplications(0)
        .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || (it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0 }
        .filter { it.packageName != Store.ctx.packageName }
        .map { ai ->
            val v = try { pm.getPackageInfo(ai.packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
            InstalledApp(ai.packageName, pm.getApplicationLabel(ai).toString(), v)
        }
        .sortedBy { it.name.lowercase() }
}

private val pkgIcons = HashMap<String, ImageBitmap?>()

@Composable
fun PkgIcon(pkg: String, size: Dp) {
    val shape = RoundedCornerShape(size * 0.2237f)
    val bmp by produceState<ImageBitmap?>(pkgIcons[pkg], pkg) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                try { Store.ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() } catch (e: Exception) { null }
            }.also { pkgIcons[pkg] = it }
        }
    }
    Box(Modifier.size(size).clip(shape).background(Color(0xFFE5E5EA))) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize()) }
    }
}

@Composable
fun InstalledScreen() {
    val p = pal()
    val list by produceState<List<InstalledApp>?>(null, Store.installedTick) { value = withContext(Dispatchers.IO) { loadInstalled() } }
    val viaFeng = Store.managedIds().toSet()
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Installed Apps")
        val l = list
        when {
            l == null -> Loading()
            l.isEmpty() -> Empty("No user-installed apps found")
            else -> LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item { T("Apps you installed on this device", 13f, color = p.secondary, modifier = Modifier.padding(bottom = 6.dp)) }
                items(l.size) { i ->
                    val a = l[i]
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PkgIcon(a.pkg, 54.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            TX(a.name, 16f, FontWeight.Medium, maxLines = 1)
                            TX(a.version.ifBlank { a.pkg } + if (a.pkg in viaFeng) " · Feng" else "", 12f, color = p.secondary, maxLines = 1)
                        }
                        Box(Modifier.height(30.dp).clip(CircleShape).background(p.fill).clickable { Store.openPkg(a.pkg) }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                            T("Open", 15f, FontWeight.Bold, p.blue)
                        }
                    }
                }
            }
        }
    }
}

// ---------- History / Wishlist ----------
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
                        TX(h.name, 16f, FontWeight.Medium, maxLines = 1)
                        TX(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(h.time)), 12f, color = p.secondary)
                        if (!h.ok && h.msg.isNotBlank()) TX(h.msg, 12f, color = Color(0xFFFF3B30), maxLines = 2)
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

// ---------- Edit profile ----------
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
                photo?.let { old -> if (old != Store.accountPhoto) File(old).delete() }
                photo = f.path
            } catch (_: Exception) { Store.say("Couldn't load that photo") }
        }
    }
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Edit Profile") {
            T("Done", 17f, FontWeight.SemiBold, p.blue, modifier = Modifier.clickable {
                val old = Store.accountPhoto
                Store.saveAccount(name.trim(), photo)
                if (old != null && old != photo) File(old).delete()
                Nav.pop()
            })
        }
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(110.dp).clip(CircleShape).background(Color(0xFFE5E5EA)).clickable { pick.launch("image/*") }, contentAlignment = Alignment.Center) {
                val ph = photo
                if (ph != null) RemoteImage(ph, Modifier.fillMaxSize()) else Ic("person", p.blue, 70.dp)
            }
            T("Choose Photo", 16f, color = p.blue, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp).clickable { pick.launch("image/*") })
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("Username", 15f, color = p.secondary, modifier = Modifier.width(110.dp))
                    BasicTextField(name, { name = it.take(24) }, singleLine = true, textStyle = TextStyle(color = p.label, fontSize = 17.sp), cursorBrush = SolidColor(p.blue),
                        modifier = Modifier.weight(1f))
                }
                Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(p.sep))
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("Feng ID", 15f, color = p.secondary, modifier = Modifier.width(110.dp))
                    TX(Store.fengId, 17f, color = p.label)
                }
            }
            T("Your Feng ID is created automatically and stays on this device. It is not a Google account.", 12f, color = p.secondary,
                modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp))
            if (photo != null) T("Remove Photo", 16f, color = Color(0xFFFF3B30), modifier = Modifier.padding(top = 20.dp).clickable { photo = null })
        }
    }
}

// ---------- Settings ----------
@Composable
fun Seg(opts: List<String>, sel: Int, onSel: (Int) -> Unit) {
    val p = pal()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.fill).padding(2.dp)) {
        opts.forEachIndexed { i, o ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (i == sel) p.card else Color.Transparent).clickable { onSel(i) }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                T(o, 13f, FontWeight.Medium)
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    val p = pal()
    var checks by remember { mutableStateOf<List<Check>?>(null) }
    var running by remember { mutableStateOf(false) }
    var probe by remember { mutableStateOf(listOf<String>()) }
    var probing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Account", "Settings")
        LazyColumn(contentPadding = PaddingValues(bottom = 60.dp)) {
            item { SectionTitle("Appearance") }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card).padding(14.dp)) {
                    T("Theme", 13f, FontWeight.SemiBold, p.secondary, modifier = Modifier.padding(bottom = 6.dp))
                    Seg(listOf("System", "Light", "Dark"), Store.theme) { Store.applyTheme(it) }
                    T("Language", 13f, FontWeight.SemiBold, p.secondary, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                    Seg(listOf("System", "English", "Indonesian"), Store.lang) { Store.applyLang(it) }
                }
            }
            item { SectionTitle("Catalog Sources") }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card)) {
                    InfoRow("F-Droid", "Open-source apps")
                    InfoRow("GitHub", "Developer releases")
                    InfoRow("Google Play", "Not supported yet")
                }
            }
            item { SectionTitle("Diagnostics") }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card).padding(14.dp)) {
                    TX("Android API ${Build.VERSION.SDK_INT} · ${Build.SUPPORTED_ABIS.firstOrNull() ?: "?"}", 13f, color = p.secondary)
                    checks?.forEach { c ->
                        Row(Modifier.padding(top = 10.dp)) {
                            TX(if (c.ok) "PASS" else "FAIL", 12f, FontWeight.Bold, if (c.ok) Color(0xFF34C759) else Color(0xFFFF3B30), modifier = Modifier.width(42.dp))
                            Column(Modifier.weight(1f)) {
                                TX(c.name, 14f, FontWeight.Medium)
                                TX("${c.detail} · ${c.ms} ms", 12f, color = p.secondary, maxLines = 3)
                            }
                        }
                    }
                    Box(Modifier.padding(top = 14.dp).clip(CircleShape).background(p.blue).clickable(enabled = !running) {
                        scope.launch { running = true; checks = Catalog.diagnostics(); running = false }
                    }.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        T(if (running) "Running…" else "Run Tests", 15f, FontWeight.Bold, Color.White)
                    }
                }
            }
            item { SectionTitle("Google Play (GPlayAPI)") }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card).padding(14.dp)) {
                    TX("Probe tanpa login Google, tanpa dispenser, dan tanpa server Aurora. Hasilnya menentukan bagian katalog Play yang bisa dipakai.", 13f, color = p.secondary)
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillBtn(if (probing) "Running…" else "Scan", !probing) { scope.launch { probing = true; probe = PlayProbe.scan(); probing = false } }
                        PillBtn("Test Web", !probing) { scope.launch { probing = true; probe = PlayProbe.webTest(); probing = false } }
                        PillBtn("Copy", probe.isNotEmpty()) {
                            val cm = Store.ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("probe", probe.joinToString("\n")))
                            Store.say("Copied")
                        }
                    }
                    if (probe.isNotEmpty()) {
                        Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(260.dp).clip(RoundedCornerShape(10.dp)).background(p.fill)
                            .verticalScroll(rememberScrollState()).padding(8.dp)) {
                            TX(probe.joinToString("\n"), 10f)
                        }
                    }
                }
            }
            item { SectionTitle("About") }
            item {
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card)) {
                    InfoRow("Version", "27.3.2")
                    InfoRow("Feng ID", Store.fengId)
                }
            }
        }
    }
}

@Composable
fun PillBtn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val p = pal()
    Box(Modifier.clip(CircleShape).background(if (enabled) p.blue else p.fill).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)) {
        TX(text, 14f, FontWeight.Bold, if (enabled) Color.White else p.secondary)
    }
}
