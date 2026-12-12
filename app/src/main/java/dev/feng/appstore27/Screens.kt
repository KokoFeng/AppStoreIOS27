package dev.feng.appstore27

import androidx.compose.foundation.background
import dev.feng.catalog.AppItem
import dev.feng.catalog.Catalog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- loading helpers ----------
@Composable
fun rememberQueries(qs: List<String>, key: Int = 0): State<List<AppItem>?> =
    produceState<List<AppItem>?>(null, qs.joinToString("|"), key) {
        value = null
        val r = coroutineScope { qs.map { q -> async { Store.query(q) } }.map { it.await() } }
        value = r.flatten().distinctBy { it.id }
    }

@Composable
fun Loading() {
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        T("Loading…", 15f, color = pal().secondary)
    }
}

@Composable
fun Offline(onRetry: () -> Unit) {
    val p = pal()
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T("Cannot Connect", 20f, FontWeight.Bold)
        T("Check your internet connection and try again.", 14f, color = p.secondary, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        Box(Modifier.clip(CircleShape).background(p.blue).clickable(onClick = onRetry).padding(horizontal = 22.dp, vertical = 8.dp)) { T("Retry", 15f, FontWeight.Bold, Color.White) }
    }
}

/** Satu bagian yang diisi dari query; menangani loading / kosong. */
@Composable
fun Section(qs: List<String>, retry: Int, onRetry: () -> Unit, content: @Composable (List<AppItem>) -> Unit) {
    val r by rememberQueries(qs, retry)
    when {
        r == null -> Loading()
        r!!.isEmpty() -> Offline(onRetry)
        else -> content(r!!)
    }
}

@Composable
fun Page(content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize().background(pal().bg), contentPadding = PaddingValues(bottom = 130.dp), content = content)
}

// ---------- Today ----------
@Composable
fun TodayScreen() {
    var retry by remember { mutableIntStateOf(0) }
    val date = remember { SimpleDateFormat("MMMM d", Locale.ENGLISH).format(Date()) }
    Page {
        item { BigHeader("Today", date) }
        item {
            Section(listOf("privacy"), retry, { retry++ }) { HeroCard(it.first(), "App of the day", 0) }
        }
        item {
            Section(listOf("browser", "messenger"), retry, { retry++ }) { ListCard("Essentials", "Popular Apps", it) }
        }
        item {
            Section(listOf("video player"), retry, { retry++ }) { HeroCard(it.first(), "Now available", 1) }
        }
        item {
            Section(listOf("photo gallery"), retry, { retry++ }) { ListCard("Our favourites", "Photo & Video", it) }
        }
        item {
            Section(listOf("game"), retry, { retry++ }) { HeroCard(it.first(), "Game of the day", 2) }
        }
    }
}

// ---------- Apps ----------
private val EDITORS = listOf("VLC", "NewPipe", "Organic Maps", "Aegis Authenticator", "Fossify Gallery", "AntennaPod")

@Composable
fun AppsScreen() {
    var retry by remember { mutableIntStateOf(0) }
    Page {
        item { BigHeader("Apps") }
        item { SectionTitle("Featured") }
        item { Section(listOf("open source"), retry, { retry++ }) { FeaturedRow(it.take(6)) } }
        item { SectionTitle("Recommended for You") }
        item { Section(listOf(Store.recommendQuery()), retry, { retry++ }) { ColumnsOfThree(it.take(9)) } }
        item { SectionTitle("Popular Apps") }
        item { Section(listOf("browser", "music", "notes"), retry, { retry++ }) { ColumnsOfThree(it.take(12)) } }
        item { SectionTitle("New Apps") }
        item {
            val r by produceState<List<AppItem>?>(null, retry) { value = Store.recent() }
            when {
                r == null -> Loading()
                r!!.isEmpty() -> Offline { retry++ }
                else -> ColumnsOfThree(r!!.take(9))
            }
        }
        item { SectionTitle("Editor's Choice") }
        item {
            val r by produceState<List<AppItem>?>(null, retry) {
                value = coroutineScope { EDITORS.map { n -> async { Store.query(n).firstOrNull() } }.map { it.await() } }.filterNotNull()
            }
            if (r == null) Loading() else ColumnsOfThree(r!!)
        }
        item { SectionTitle("Top Categories") }
        item { CategoryList() }
    }
}

@Composable
fun CategoryList() {
    val p = pal()
    Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card)) {
        CATEGORIES.forEachIndexed { i, (name, _) ->
            Row(Modifier.fillMaxWidth().clickable { Nav.push(Route.Category(name)) }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                T(name, 17f, modifier = Modifier.weight(1f))
                Ic("chevron", p.secondary, 18.dp)
            }
            if (i < CATEGORIES.size - 1) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(p.sep))
        }
    }
}

@Composable
fun CategoryScreen(name: String) {
    var retry by remember { mutableIntStateOf(0) }
    val q = CATEGORIES.firstOrNull { it.first == name }?.second ?: name
    Column(Modifier.fillMaxSize().background(pal().bg)) {
        NavBar("Back", name)
        Page {
            item {
                Section(listOf(q, "$q free"), retry, { retry++ }) { apps ->
                    Column(Modifier.padding(horizontal = 16.dp)) { apps.forEachIndexed { i, a -> AppRow(a, i < apps.size - 1) } }
                }
            }
        }
    }
}

// ---------- Games & Arcade ----------
@Composable
fun GamesScreen() {
    var retry by remember { mutableIntStateOf(0) }
    Page {
        item { BigHeader("Games") }
        item { SectionTitle("Featured Games") }
        item { Section(listOf("game", "puzzle"), retry, { retry++ }) { FeaturedRow(it.take(6)) } }
        item { SectionTitle("Puzzle & Board") }
        item { Section(listOf("puzzle game", "board game"), retry, { retry++ }) { ColumnsOfThree(it.take(9)) } }
        item { SectionTitle("Strategy & Simulation") }
        item { Section(listOf("strategy game", "simulation game"), retry, { retry++ }) { ColumnsOfThree(it.take(9)) } }
        item { SectionTitle("Racing & Action") }
        item { Section(listOf("racing game", "action game"), retry, { retry++ }) { ColumnsOfThree(it.take(9)) } }
    }
}

@Composable
fun ArcadeScreen() {
    var retry by remember { mutableIntStateOf(0) }
    Page {
        item { BigHeader("Arcade") }
        item {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF7B3FF2), Color(0xFFFF4D8D)))).padding(22.dp)) {
                Column {
                    T("OPEN-SOURCE GAMES", 13f, FontWeight.SemiBold, Color.White.copy(alpha = .8f))
                    T("Play anything. Pay nothing.", 28f, FontWeight.Bold, Color.White, modifier = Modifier.padding(top = 4.dp))
                    T("Classic and indie games from F-Droid and GitHub.", 14f, color = Color.White.copy(alpha = .85f), modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        item { SectionTitle("Retro & Arcade") }
        item { Section(listOf("arcade", "retro"), retry, { retry++ }) { FeaturedRow(it.take(6)) } }
        item { SectionTitle("Platformers") }
        item { Section(listOf("platformer"), retry, { retry++ }) { ColumnsOfThree(it.take(9)) } }
        item { SectionTitle("Emulators") }
        item { Section(listOf("emulator"), retry, { retry++ }) { ColumnsOfThree(it.take(9)) } }
    }
}

// ---------- Search ----------
private val TRENDING = listOf("browser", "video player", "notes", "authenticator", "file manager", "maps", "keyboard", "launcher")

@Composable
fun SearchScreen() {
    val p = pal()
    var text by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    var price by remember { mutableIntStateOf(0) } // 0 All, 1 Free, 2 Paid
    var retry by remember { mutableIntStateOf(0) }

    val sugg by produceState<List<AppItem>>(emptyList(), text) {
        value = emptyList()
        if (text.length >= 2 && submitted.isEmpty()) {
            kotlinx.coroutines.delay(300)
            value = Store.query(text).take(6)
        }
    }
    val results by produceState<List<AppItem>?>(null, submitted, cat, retry) {
        value = null
        if (submitted.isNotEmpty()) {
            val q = if (cat != null) "$submitted ${CATEGORIES.first { it.first == cat }.second}" else submitted
            var r = Store.query(q)
            if (r.isEmpty() && cat != null) r = Store.query(submitted)
            val gh = try { Catalog.github(submitted) } catch (e: Exception) { emptyList() }
            value = (r + gh).distinctBy { it.id }
        }
    }

    fun go(q: String) { text = q; submitted = q.trim(); Store.addSearch(q) }

    Column(Modifier.fillMaxSize().background(p.bg)) {
        Box(Modifier.padding(start = 20.dp, top = topInset() + 12.dp, bottom = 8.dp)) { T("Search", 34f, FontWeight.Bold) }
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(p.card).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic("search", p.secondary, 18.dp)
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = text, onValueChange = { text = it; if (submitted.isNotEmpty()) submitted = "" },
                    singleLine = true, textStyle = TextStyle(color = p.label, fontSize = 17.sp),
                    cursorBrush = SolidColor(p.blue),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { go(text) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner -> Box { if (text.isEmpty()) T("Games, Apps, Stories and More", 17f, color = p.secondary); inner() } },
                )
                if (text.isNotEmpty()) Box(Modifier.clickable { text = ""; submitted = "" }) { Ic("close", p.secondary, 20.dp) }
            }
        }

        if (submitted.isNotEmpty()) {
            // filters
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Free", "Paid").forEachIndexed { i, n -> Chip(n, price == i) { price = i } }
                Box(Modifier.width(8.dp))
                Chip("Any category", cat == null) { cat = null }
                CATEGORIES.forEach { (n, _) -> Chip(n, cat == n) { cat = n } }
            }
            val r = results
            val shown = r?.filter { if (price == 1) !it.isPaid else if (price == 2) it.isPaid else true }
            when {
                shown == null -> Loading()
                shown.isEmpty() -> Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    T("No Results", 20f, FontWeight.Bold)
                    T(if (price == 2) "All apps from these sources are free." else "Try a different search.", 14f, color = p.secondary, modifier = Modifier.padding(top = 4.dp))
                }
                else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp)) {
                    items(shown.size) { i -> AppRow(shown[i], i < shown.size - 1) }
                }
            }
        } else if (text.length >= 2) {
            LazyColumn(contentPadding = PaddingValues(bottom = 130.dp, top = 8.dp)) {
                val hs = Store.searches.filter { it.startsWith(text, true) && !it.equals(text, true) }.take(3)
                items(hs.size) { i -> SuggRow(hs[i]) { go(hs[i]) } }
                items(sugg.size) { i -> SuggRow(sugg[i].name) { go(sugg[i].name) } }
                item { SuggRow("Search “$text”") { go(text) } }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 130.dp)) {
                if (Store.searches.isNotEmpty()) {
                    item {
                        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            T("Recent Searches", 20f, FontWeight.Bold, modifier = Modifier.weight(1f))
                            T("Clear", 16f, color = p.blue, modifier = Modifier.clickable { Store.clearSearches() })
                        }
                    }
                    items(Store.searches.size) { i -> SuggRow(Store.searches[i]) { go(Store.searches[i]) } }
                }
                item { SectionTitle("Suggested") }
                items(TRENDING.size) { i -> SuggRow(TRENDING[i]) { go(TRENDING[i]) } }
                item { SectionTitle("Categories") }
                item { CategoryList() }
            }
        }
    }
}

@Composable
fun Chip(text: String, sel: Boolean, onClick: () -> Unit) {
    val p = pal()
    Box(Modifier.clip(CircleShape).background(if (sel) p.blue else p.card).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)) {
        T(text, 14f, FontWeight.Medium, if (sel) Color.White else p.label)
    }
}

@Composable
fun SuggRow(text: String, onClick: () -> Unit) {
    val p = pal()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic("search", p.secondary, 18.dp)
        Spacer(Modifier.width(12.dp))
        TX(text, 17f, maxLines = 1)
    }
}

// ---------- Detail ----------
@Composable
fun DetailScreen(app0: AppItem) {
    val p = pal()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val app by produceState(app0, app0.id) { value = try { Catalog.detail(app0) } catch (e: Exception) { app0 } }
    var expand by remember { mutableStateOf(false) }
    val st = Store.dl[app.id]
    Column(Modifier.fillMaxSize().background(p.bg)) {
        NavBar("Back", "")
        LazyColumn(contentPadding = PaddingValues(bottom = 60.dp)) {
            item {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AppIcon(app.iconUrl, 118.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f).height(118.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            TX(app.name, 22f, FontWeight.Bold, maxLines = 2)
                            TX(app.summary.ifBlank { app.developer }, 14f, color = p.secondary, maxLines = 2)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GetButton(app, big = true)
                            Spacer(Modifier.weight(1f))
                            Box(Modifier.clickable { Store.toggleWish(app) }.padding(8.dp)) {
                                Ic("heart", if (Store.inWishlist(app)) Color(0xFFFF3B30) else p.blue, 24.dp, filled = Store.inWishlist(app))
                            }
                            Box(Modifier.clickable {
                                val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(android.content.Intent.EXTRA_TEXT, app.name + " — " + (app.apkUrl ?: ""))
                                ctx.startActivity(android.content.Intent.createChooser(i, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                            }.padding(8.dp)) { Ic("share", p.blue, 24.dp) }
                        }
                    }
                }
            }
            if (st != null && st.status != Status.FAILED && st.status != Status.VERIFYING && st.status != Status.INSTALLING) {
                item {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(if (st.status == Status.PAUSED) "Paused" else "Downloading", 13f, color = p.secondary)
                        T(" · " + fmtSize(st.bytes) + (if (st.total > 0) " / " + fmtSize(st.total) else ""), 13f, color = p.secondary, modifier = Modifier.weight(1f))
                        T(if (st.status == Status.PAUSED) "Resume" else "Pause", 14f, color = p.blue, modifier = Modifier.clickable { if (st.status == Status.PAUSED) Store.resume(app.id) else Store.pause(app.id) })
                        Spacer(Modifier.width(18.dp))
                        T("Cancel", 14f, color = Color(0xFFFF3B30), modifier = Modifier.clickable { Store.cancel(app.id) })
                    }
                }
            }
            if (st?.status == Status.FAILED) item { T(st?.error ?: "Failed", 13f, color = Color(0xFFFF3B30), modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }

            item {
                Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                    if (app.rating > 0) Stat("%.1f".format(app.rating), "${app.ratingCount} RATINGS")
                    else if (app.source == "GitHub" && app.ratingCount.isNotBlank()) Stat(app.ratingCount, "STARS")
                    Stat(app.source, "SOURCE")
                    Stat(if (app.sizeBytes > 0) fmtSize(app.sizeBytes) else "—", "SIZE")
                    Stat(app.developer.ifBlank { "—" }.take(14), "DEVELOPER")
                }
            }
            if (app.screenshots.isNotEmpty()) {
                item {
                    LazyRow(Modifier.padding(top = 16.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(app.screenshots.size) { i ->
                            Box(Modifier.height(380.dp).width(214.dp).clip(RoundedCornerShape(18.dp)).background(p.card).clickable { Nav.push(Route.Shot(app.screenshots, i)) }) {
                                RemoteImage(app.screenshots[i], Modifier.fillMaxSize(), ContentScale.Crop)
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(20.dp)) {
                    TX(app.description.ifBlank { app.summary.ifBlank { "No description available." } }, 15f, maxLines = if (expand) Int.MAX_VALUE else 5)
                    if (!expand && app.description.length > 220) T("more", 15f, color = p.blue, modifier = Modifier.padding(top = 4.dp).clickable { expand = true })
                }
            }
            item {
                SectionTitle("What's New")
                Column(Modifier.padding(horizontal = 20.dp)) {
                    T(if (app.versionName.isNotBlank()) "Version ${app.versionName}" else "Version —", 14f, color = p.secondary)
                    TX(app.whatsNew.ifBlank { "No release notes provided by the developer." }, 15f, modifier = Modifier.padding(top = 4.dp))
                }
            }
            item {
                SectionTitle("Information")
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(p.card)) {
                    InfoRow("Source", app.source)
                    InfoRow("Package", Store.pkgOf(app) ?: app.id)
                    InfoRow("Size", if (app.sizeBytes > 0) fmtSize(app.sizeBytes) else "—")
                    InfoRow("Version", app.versionName.ifBlank { "—" })
                    InfoRow("Price", "Free")
                    InfoRow("Signature (SHA-256)", Store.signatureOf(app)?.take(16)?.plus("…") ?: "Checked on download")
                }
            }
        }
    }
}

@Composable
fun Stat(top: String, bottom: String) {
    val p = pal()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.widthIn(min = 92.dp).padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T(bottom, 11f, FontWeight.SemiBold, p.secondary, maxLines = 1)
            T(top, 20f, FontWeight.Bold, p.secondary, maxLines = 1, modifier = Modifier.padding(vertical = 2.dp))
        }
        Box(Modifier.width(0.5.dp).height(44.dp).background(p.sep))
    }
}

@Composable
fun InfoRow(k: String, v: String) {
    val p = pal()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        T(k, 15f, color = p.secondary, modifier = Modifier.width(130.dp))
        T(v, 15f, maxLines = 2, modifier = Modifier.weight(1f))
    }
    Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(p.sep))
}

fun fmtSize(b: Long): String = when {
    b <= 0 -> "0 KB"
    b < 1024 * 1024 -> "${b / 1024} KB"
    else -> "%.1f MB".format(b / 1048576.0)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ShotViewer(urls: List<String>, index: Int) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val state = androidx.compose.foundation.pager.rememberPagerState(index) { urls.size }
        androidx.compose.foundation.pager.HorizontalPager(state, Modifier.fillMaxSize()) { i ->
            Box(Modifier.fillMaxSize().padding(vertical = 60.dp)) { RemoteImage(urls[i], Modifier.fillMaxSize(), ContentScale.Fit) }
        }
        Box(Modifier.padding(top = topInset() + 10.dp, end = 16.dp).align(Alignment.TopEnd).size(36.dp).clip(CircleShape).background(Color(0x66FFFFFF)).clickable { Nav.pop() }, contentAlignment = Alignment.Center) {
            Ic("close", Color.White, 22.dp)
        }
    }
}
