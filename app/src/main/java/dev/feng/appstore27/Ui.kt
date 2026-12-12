package dev.feng.appstore27

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import dev.feng.catalog.AppItem
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

class Pal(
    val bg: Color, val card: Color, val label: Color, val secondary: Color,
    val sep: Color, val fill: Color, val glass: Color, val blue: Color,
)

private val LightPal = Pal(Color(0xFFF2F2F7), Color.White, Color.Black, Color(0xFF8E8E93),
    Color(0xFFE5E5EA), Color(0xFFF2F2F7), Color(0xCCFFFFFF), Color(0xFF007AFF))
private val DarkPal = Pal(Color.Black, Color(0xFF1C1C1E), Color.White, Color(0xFF98989F),
    Color(0xFF38383A), Color(0xFF2C2C2E), Color(0xB31C1C1E), Color(0xFF0A84FF))

@Composable
fun pal(): Pal {
    val dark = when (Store.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    return if (dark) DarkPal else LightPal
}

@Composable
fun T(
    s: String, size: Float = 15f, w: FontWeight = FontWeight.Normal, color: Color = pal().label,
    maxLines: Int = Int.MAX_VALUE, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Unspecified,
    translate: Boolean = true,
) {
    BasicText(
        if (translate) tr(s) else s, modifier,
        style = TextStyle(color = color, fontSize = size.sp, fontWeight = w, textAlign = align, lineHeight = (size * 1.28f).sp),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

/** Teks konten (nama app, deskripsi, input pengguna) - tidak diterjemahkan. */
@Composable
fun TX(
    s: String, size: Float = 15f, w: FontWeight = FontWeight.Normal, color: Color = pal().label,
    maxLines: Int = Int.MAX_VALUE, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Unspecified,
) = T(s, size, w, color, maxLines, modifier, align, translate = false)

@Composable
fun topInset(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun AppIcon(url: String?, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.2237f)
    Box(modifier.size(size).clip(shape).background(Color(0xFFE5E5EA)).border(0.5.dp, Color(0x1F000000), shape)) {
        if (url != null) RemoteImage(url, Modifier.fillMaxSize())
    }
}

@Composable
fun Ic(kind: String, color: Color, size: Dp = 24.dp, filled: Boolean = false, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val sw = w * 0.085f
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val ds: DrawStyle = if (filled) Fill else st
        fun p(x: Float, y: Float) = Offset(w * x, w * y)
        when (kind) {
            "today" -> {
                drawRoundRect(color, p(.2f, .1f), Size(w * .6f, w * .8f), CornerRadius(w * .12f), style = ds)
                val c = if (filled) Color.White else color
                drawLine(c, p(.33f, .34f), p(.67f, .34f), sw, StrokeCap.Round)
                drawLine(c, p(.33f, .5f), p(.67f, .5f), sw, StrokeCap.Round)
                drawLine(c, p(.33f, .66f), p(.52f, .66f), sw, StrokeCap.Round)
            }
            "games" -> {
                val b = Path().apply {
                    moveTo(w * .5f, w * .06f)
                    cubicTo(w * .78f, w * .24f, w * .78f, w * .6f, w * .66f, w * .76f)
                    lineTo(w * .34f, w * .76f)
                    cubicTo(w * .22f, w * .6f, w * .22f, w * .24f, w * .5f, w * .06f); close()
                }
                drawPath(b, color, style = ds)
                val l = Path().apply { moveTo(w * .3f, w * .52f); lineTo(w * .13f, w * .78f); lineTo(w * .36f, w * .72f); close() }
                val r = Path().apply { moveTo(w * .7f, w * .52f); lineTo(w * .87f, w * .78f); lineTo(w * .64f, w * .72f); close() }
                drawPath(l, color, style = ds); drawPath(r, color, style = ds)
                drawLine(color, p(.5f, .84f), p(.5f, .94f), sw, StrokeCap.Round)
                if (filled) drawCircle(Color.White, w * .075f, p(.5f, .36f)) else drawCircle(color, w * .06f, p(.5f, .36f), style = st)
            }
            "apps" -> {
                val top = Path().apply { moveTo(w * .5f, w * .1f); lineTo(w * .88f, w * .28f); lineTo(w * .5f, w * .46f); lineTo(w * .12f, w * .28f); close() }
                drawPath(top, color, style = ds)
                val m = Path().apply { moveTo(w * .12f, w * .5f); lineTo(w * .5f, w * .68f); lineTo(w * .88f, w * .5f) }
                val bt = Path().apply { moveTo(w * .12f, w * .7f); lineTo(w * .5f, w * .88f); lineTo(w * .88f, w * .7f) }
                drawPath(m, color, style = st); drawPath(bt, color, style = st)
            }
            "arcade" -> {
                drawRoundRect(color, p(.16f, .66f), Size(w * .68f, w * .22f), CornerRadius(w * .08f), style = ds)
                drawLine(color, p(.5f, .66f), p(.5f, .4f), sw * 1.2f, StrokeCap.Round)
                drawCircle(color, w * .14f, p(.5f, .28f), style = ds)
            }
            "search" -> {
                drawCircle(color, w * .27f, p(.43f, .43f), style = Stroke(width = sw * 1.15f))
                drawLine(color, p(.64f, .64f), p(.86f, .86f), sw * 1.15f, StrokeCap.Round)
            }
            "back" -> drawPath(Path().apply { moveTo(w * .62f, w * .16f); lineTo(w * .3f, w * .5f); lineTo(w * .62f, w * .84f) }, color, style = Stroke(width = sw * 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            "chevron" -> drawPath(Path().apply { moveTo(w * .38f, w * .2f); lineTo(w * .68f, w * .5f); lineTo(w * .38f, w * .8f) }, color, style = Stroke(width = sw * 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            "person" -> {
                drawCircle(color, w * .17f, p(.5f, .32f), style = Fill)
                drawPath(Path().apply { moveTo(w * .16f, w * .88f); cubicTo(w * .16f, w * .55f, w * .84f, w * .55f, w * .84f, w * .88f); close() }, color, style = Fill)
            }
            "share" -> {
                drawLine(color, p(.5f, .08f), p(.5f, .62f), sw, StrokeCap.Round)
                drawPath(Path().apply { moveTo(w * .32f, w * .26f); lineTo(w * .5f, w * .08f); lineTo(w * .68f, w * .26f) }, color, style = st)
                drawPath(Path().apply { moveTo(w * .3f, w * .42f); lineTo(w * .2f, w * .42f); lineTo(w * .2f, w * .92f); lineTo(w * .8f, w * .92f); lineTo(w * .8f, w * .42f); lineTo(w * .7f, w * .42f) }, color, style = st)
            }
            "star" -> {
                val path = Path()
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) w * .46f else w * .2f
                    val a = Math.PI / 5 * i - Math.PI / 2
                    val x = (w * .5f + rad * cos(a)).toFloat(); val y = (w * .54f + rad * sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); drawPath(path, color)
            }
            "heart" -> {
                val hp = Path().apply {
                    moveTo(w * .5f, w * .86f)
                    cubicTo(w * .02f, w * .52f, w * .18f, w * .1f, w * .5f, w * .32f)
                    cubicTo(w * .82f, w * .1f, w * .98f, w * .52f, w * .5f, w * .86f); close()
                }
                drawPath(hp, color, style = ds)
            }
            "close" -> {
                drawLine(color, p(.25f, .25f), p(.75f, .75f), sw * 1.2f, StrokeCap.Round)
                drawLine(color, p(.75f, .25f), p(.25f, .75f), sw * 1.2f, StrokeCap.Round)
            }
            "pause" -> {
                drawRoundRect(color, p(.3f, .24f), Size(w * .14f, w * .52f), CornerRadius(w * .03f))
                drawRoundRect(color, p(.56f, .24f), Size(w * .14f, w * .52f), CornerRadius(w * .03f))
            }
            "play" -> drawPath(Path().apply { moveTo(w * .34f, w * .22f); lineTo(w * .78f, w * .5f); lineTo(w * .34f, w * .78f); close() }, color)
        }
    }
}

// ---------- buttons ----------
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GetButton(app: AppItem, big: Boolean = false) {
    val p = pal()
    val st = Store.dl[app.id]
    val inst = Store.installed(app)
    val upd = Store.needsUpdate(app)
    val h = if (big) 32.dp else 30.dp
    val active = st != null && st.status != Status.FAILED

    if (active && (st!!.status == Status.DOWNLOADING || st.status == Status.PAUSED)) {
        val paused = st.status == Status.PAUSED
        Box(
            Modifier.size(h + 2.dp).combinedClickable(
                onClick = { if (paused) Store.resume(app.id) else Store.pause(app.id) },
                onLongClick = { Store.cancel(app.id) },
            ),
            contentAlignment = Alignment.Center,
        ) {
            val track = p.sep
            val blue = p.blue
            val indeterminate = st.total <= 0
            val spin = rememberInfiniteTransition(label = "spin").animateFloat(
                0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "r"
            )
            Canvas(Modifier.fillMaxSize()) {
                val sw = 2.6.dp.toPx()
                val inset = sw / 2
                val sz = Size(size.width - sw, size.height - sw)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(sw))
                val sweep = if (indeterminate) 90f else 360f * st.progress.coerceIn(0.02f, 1f)
                drawArc(blue, if (indeterminate) spin.value else -90f, sweep, false, Offset(inset, inset), sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
            Ic(if (paused) "play" else "pause", p.blue, 22.dp)
        }
        return
    }
    if (active) { // verifying / installing
        Box(Modifier.height(h).clip(CircleShape).background(p.fill).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            T(if (st!!.status == Status.VERIFYING) "Verifying…" else "Installing…", 13f, FontWeight.SemiBold, p.blue)
        }
        return
    }
    val label = when {
        inst != null && upd -> "UPDATE"
        inst != null -> "OPEN"
        else -> "GET"
    }
    val bg = if (big) p.blue else p.fill
    val fg = if (big) Color.White else p.blue
    Box(
        Modifier.height(h).widthIn(min = if (big) 76.dp else 0.dp).clip(CircleShape).background(bg)
            .clickable {
                when (label) {
                    "OPEN" -> Store.open(app)
                    else -> Store.openInStore(app)
                }
            }.padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        val t = if (big) label else label.lowercase().replaceFirstChar { it.uppercase() }
        T(t, 15f, FontWeight.Bold, fg)
    }
}

// ---------- rows & cards ----------
@Composable
fun AppRow(app: AppItem, showSep: Boolean = false, onClick: () -> Unit = { Nav.push(Route.Detail(app)) }) {
    val p = pal()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.iconUrl, 62.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            TX(app.name, 16f, FontWeight.Medium, maxLines = 1)
            TX(app.summary.ifBlank { app.source }, 13f, color = p.secondary, maxLines = 2)
        }
        GetButton(app)
    }
    if (showSep) Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(0.5.dp).background(p.sep))
}

@Composable
fun SectionTitle(title: String, onSeeAll: (() -> Unit)? = null) {
    val p = pal()
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(title, 22f, FontWeight.Bold, modifier = Modifier.weight(1f))
        if (onSeeAll != null) T("See All", 16f, color = p.blue, modifier = Modifier.clickable(onClick = onSeeAll))
    }
}

@Composable
fun ListCard(label: String, title: String, apps: List<AppItem>) {
    val p = pal()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).shadow(6.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
        .clip(RoundedCornerShape(22.dp)).background(p.card).padding(18.dp)) {
        T(label.uppercase(), 13f, FontWeight.SemiBold, p.secondary)
        T(title, 26f, FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        apps.take(4).forEachIndexed { i, a -> AppRow(a, showSep = i < apps.take(4).size - 1) }
    }
}

private val heroGradients = listOf(
    listOf(Color(0xFF52D4C8), Color(0xFF2E6FE8)),
    listOf(Color(0xFFFFA24B), Color(0xFFC4561A)),
    listOf(Color(0xFF9B6BFF), Color(0xFF3A2A9E)),
    listOf(Color(0xFF42D392), Color(0xFF0E7A55)),
)

@Composable
fun HeroCard(app: AppItem, label: String, idx: Int) {
    val p = pal()
    val g = heroGradients[idx % heroGradients.size]
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x30000000), spotColor = Color(0x30000000))
            .clip(RoundedCornerShape(22.dp)).background(p.card).clickable { Nav.push(Route.Detail(app)) }
    ) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.linearGradient(g)), contentAlignment = Alignment.Center) {
            AppIcon(app.iconUrl, 168.dp)
        }
        Column(Modifier.padding(18.dp)) {
            T(label.uppercase(), 13f, FontWeight.SemiBold, p.secondary)
            TX(app.name, 28f, FontWeight.Bold, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
            TX(app.summary, 14f, color = p.secondary, maxLines = 2, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.iconUrl, 40.dp)
                Spacer(Modifier.width(10.dp))
                T(app.source, 13f, color = p.secondary, modifier = Modifier.weight(1f))
                GetButton(app)
            }
        }
    }
}

@Composable
fun FeaturedRow(apps: List<AppItem>) {
    val p = pal()
    androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(apps.size) { i ->
            val a = apps[i]
            val g = heroGradients[i % heroGradients.size]
            Column(Modifier.width(300.dp).clip(RoundedCornerShape(18.dp)).background(p.card).clickable { Nav.push(Route.Detail(a)) }) {
                Box(Modifier.fillMaxWidth().height(170.dp).background(Brush.linearGradient(g)), contentAlignment = Alignment.Center) { AppIcon(a.iconUrl, 96.dp) }
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        TX(a.name, 16f, FontWeight.SemiBold, maxLines = 1)
                        TX(a.summary, 12f, color = p.secondary, maxLines = 1)
                    }
                    GetButton(a)
                }
            }
        }
    }
}

@Composable
fun ColumnsOfThree(apps: List<AppItem>) {
    val pages = apps.chunked(3)
    androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(pages.size) { i ->
            Column(Modifier.width(320.dp)) { pages[i].forEachIndexed { j, a -> AppRow(a, showSep = j < pages[i].size - 1) } }
        }
    }
}

// ---------- bars ----------
@Composable
fun NavBar(back: String, title: String = "", trailing: @Composable () -> Unit = {}) {
    val p = pal()
    Row(Modifier.fillMaxWidth().background(p.bg).padding(top = topInset()).height(48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(CircleShape).clickable { Nav.pop() }.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic("back", p.blue, 22.dp)
            T(back, 17f, color = p.blue)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { T(title, 17f, FontWeight.SemiBold, maxLines = 1) }
        Box(Modifier.widthIn(min = 60.dp), contentAlignment = Alignment.CenterEnd) { trailing() }
    }
}

@Composable
fun GlassBar(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = pal()
    val names = listOf("Today", "Games", "Apps", "Arcade")
    val icons = listOf("today", "games", "apps", "arcade")
    val edge = Brush.verticalGradient(listOf(Color.White.copy(alpha = .85f), Color.White.copy(alpha = .15f)))
    Row(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1f).height(64.dp).shadow(14.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                .clip(CircleShape).background(p.glass).border(1.dp, edge, CircleShape).padding(5.dp)
        ) {
            for (i in 0..3) {
                val sel = tab == i
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (sel) Color(0x1A808080) else Color.Transparent).clickable { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Ic(icons[i], if (sel) p.blue else p.label.copy(alpha = .75f), 24.dp, filled = sel)
                    T(names[i], 11f, FontWeight.Medium, if (sel) p.blue else p.label.copy(alpha = .75f))
                }
            }
        }
        Box(
            Modifier.size(64.dp).shadow(14.dp, CircleShape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
                .clip(CircleShape).background(p.glass).border(1.dp, edge, CircleShape).clickable { onTab(4) },
            contentAlignment = Alignment.Center,
        ) { Ic("search", if (tab == 4) p.blue else p.label, 26.dp) }
    }
}

@Composable
fun ProfileButton() {
    val p = pal()
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFE5E5EA)).clickable { Nav.push(Route.Account) }, contentAlignment = Alignment.Center) {
        val ph = Store.accountPhoto
        if (ph != null) RemoteImage(ph, Modifier.fillMaxSize()) else Ic("person", p.blue, 26.dp)
    }
}

@Composable
fun BigHeader(title: String, sub: String? = null) {
    val p = pal()
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = topInset() + 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            T(title, 34f, FontWeight.Bold)
            if (sub != null) { Spacer(Modifier.width(8.dp)); T(sub, 22f, FontWeight.Bold, p.secondary, modifier = Modifier.padding(bottom = 2.dp)) }
        }
        ProfileButton()
    }
}
