package dev.feng.appstore27

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.feng.catalog.AppItem
import dev.feng.catalog.Catalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext

private val Context.fengDs by preferencesDataStore(name = "feng_store")

object Nav {
    val stack = mutableStateListOf<Route>()
    var pushing = true
    fun push(r: Route) { pushing = true; stack.add(r) }
    fun pop() { pushing = false; if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

object Store {
    lateinit var ctx: Context
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioOne = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val ioScope = CoroutineScope(SupervisorJob() + ioOne)

    // ---- Feng ID & profil (lokal, bukan akun Google) ----
    var fengId by mutableStateOf("")
    var accountName by mutableStateOf("Feng User")
    var accountPhoto by mutableStateOf<String?>(null)
    var theme by mutableStateOf(0)   // 0 sistem, 1 terang, 2 gelap
    var lang by mutableStateOf(0)    // 0 sistem, 1 English, 2 Indonesia

    val dl = mutableStateMapOf<String, DlInfo>()
    val history = mutableStateListOf<Hist>()
    val wishlist = mutableStateListOf<AppItem>()
    val searches = mutableStateListOf<String>()
    var installedTick by mutableStateOf(0)
    var toast by mutableStateOf<String?>(null)
    var catalogError by mutableStateOf("")

    private val meta = HashMap<String, String>()
    private val pending = HashMap<String, AppItem>()
    private val jobs = HashMap<String, Job>()
    private val qCache = HashMap<String, List<AppItem>>()
    private var pkgCacheTick = -1
    private val pkgCache = HashMap<String, PackageInfo?>()

    private object K {
        val id = stringPreferencesKey("feng_id")
        val name = stringPreferencesKey("name")
        val photo = stringPreferencesKey("photo")
        val theme = stringPreferencesKey("theme")
        val lang = stringPreferencesKey("lang")
        val history = stringPreferencesKey("history")
        val wishlist = stringPreferencesKey("wishlist")
        val searches = stringPreferencesKey("searches")
        val meta = stringPreferencesKey("meta")
    }

    private fun save(k: Preferences.Key<String>, v: String) {
        ioScope.launch { ctx.fengDs.edit { it[k] = v } }
    }

    private fun newFengId(): String {
        val h = UUID.randomUUID().toString().replace("-", "").uppercase().take(10)
        return "FNG-${h.substring(0, 5)}-${h.substring(5)}"
    }

    fun init(c: Context) {
        if (::ctx.isInitialized) return
        ctx = c.applicationContext
        dev.feng.catalog.PlaySource.codePath = c.packageCodePath
        val p = runBlocking(Dispatchers.IO) { ctx.fengDs.data.first() }
        val existing = p[K.id]
        fengId = existing ?: newFengId().also { save(K.id, it) }
        accountName = p[K.name] ?: "Feng User"
        accountPhoto = p[K.photo]?.ifBlank { null }
        theme = p[K.theme]?.toIntOrNull() ?: 0
        lang = p[K.lang]?.toIntOrNull() ?: 0
        parse(p[K.history]) { o ->
            history.add(Hist(o.optString("id"), o.optString("name"), o.optString("icon").ifBlank { null },
                o.optString("ver"), o.optLong("time"), o.optBoolean("ok"), o.optString("msg")))
        }
        parse(p[K.wishlist]) { o ->
            wishlist.add(AppItem(o.optString("id"), o.optString("name"), o.optString("summary"),
                o.optString("icon").ifBlank { null }, o.optString("source", "Google Play")))
        }
        try {
            val a = JSONArray(p[K.searches] ?: "[]")
            for (i in 0 until a.length()) searches.add(a.getString(i))
        } catch (_: Exception) { }
        try {
            val m = JSONObject(p[K.meta] ?: "{}")
            m.keys().forEach { meta[it] = m.getString(it) }
        } catch (_: Exception) { }
    }

    private fun parse(raw: String?, f: (JSONObject) -> Unit) {
        try {
            val a = JSONArray(raw ?: "[]")
            for (i in 0 until a.length()) f(a.getJSONObject(i))
        } catch (_: Exception) { }
    }

    private fun metaPut(k: String, v: String) { meta[k] = v; save(K.meta, JSONObject(meta as Map<*, *>).toString()) }

    fun say(msg: String) {
        toast = msg
        scope.launch { delay(2600); if (toast == msg) toast = null }
    }

    // ---------- profil & pengaturan ----------
    fun saveAccount(name: String, photo: String?) {
        accountName = name.ifBlank { "Feng User" }
        accountPhoto = photo
        save(K.name, accountName)
        save(K.photo, photo ?: "")
    }
    fun applyTheme(i: Int) { theme = i; save(K.theme, i.toString()) }
    fun applyLang(i: Int) { lang = i; save(K.lang, i.toString()) }

    fun langCode(): String = when (lang) {
        1 -> "en"
        2 -> "id"
        else -> if (Locale.getDefault().language in listOf("in", "id")) "id" else "en"
    }

    // ---------- search history ----------
    fun addSearch(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        searches.remove(t)
        searches.add(0, t)
        while (searches.size > 15) searches.removeAt(searches.lastIndex)
        save(K.searches, JSONArray(searches.toList()).toString())
    }
    fun clearSearches() { searches.clear(); save(K.searches, "[]") }

    // ---------- wishlist ----------
    fun inWishlist(a: AppItem) = wishlist.any { it.id == a.id }
    fun toggleWish(a: AppItem) {
        val i = wishlist.indexOfFirst { it.id == a.id }
        if (i >= 0) wishlist.removeAt(i) else wishlist.add(0, a)
        val arr = JSONArray()
        wishlist.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("summary", it.summary)
                .put("icon", it.iconUrl ?: "").put("source", it.source))
        }
        save(K.wishlist, arr.toString())
    }

    // ---------- data katalog ----------
    suspend fun query(q: String): List<AppItem> {
        qCache[q]?.let { return it }
        val r = try {
            Catalog.search(q)
        } catch (e: Exception) {
            catalogError = e.message ?: e.javaClass.simpleName
            return emptyList()
        }
        if (r.isEmpty()) { catalogError = "Google Play returned no results for \"$q\""; return r }
        catalogError = ""
        qCache[q] = r
        return r
    }

    fun recommendQuery(): String =
        history.firstOrNull { it.ok }?.name ?: wishlist.firstOrNull()?.name ?: "tools"

    // ---------- installed ----------
    fun pkgOf(a: AppItem): String? =
        if (a.id.startsWith("gh:")) meta["ghpkg:${a.id}"] else a.id

    fun installed(a: AppItem): PackageInfo? {
        val tick = installedTick
        if (tick != pkgCacheTick) { pkgCache.clear(); pkgCacheTick = tick }
        val p = pkgOf(a) ?: return null
        if (pkgCache.containsKey(p)) return pkgCache[p]
        val info = try { ctx.packageManager.getPackageInfo(p, 0) } catch (e: Exception) { null }
        pkgCache[p] = info
        return info
    }

    fun needsUpdate(a: AppItem): Boolean {
        val i = installed(a) ?: return false
        return if (a.id.startsWith("gh:")) {
            a.versionName.isNotBlank() && a.versionName != (meta["ghtag:${a.id}"] ?: "")
        } else a.versionCode > i.longVersionCode
    }

    fun openPkg(pkg: String) {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i) } else say("This app can't be opened")
    }

    fun open(a: AppItem) { pkgOf(a)?.let { openPkg(it) } }

    // ---------- serah-terima instalasi ke Aurora Store / Google Play ----------
    private fun hasPkg(p: String) = try { ctx.packageManager.getPackageInfo(p, 0); true } catch (e: Exception) { false }

    fun hasInstaller() = hasPkg("com.aurora.store") || hasPkg("com.android.vending")

    fun storeLabel(): String = when {
        hasPkg("com.aurora.store") -> "Aurora Store"
        hasPkg("com.android.vending") -> "Google Play"
        else -> "Google Play (web)"
    }

    /** Membuka halaman aplikasi di Aurora Store (jika ada), lalu Google Play, lalu browser. Unduhan dan instal dikerjakan app tersebut. */
    fun openInStore(a: AppItem) {
        val pkg = a.id
        val market = Uri.parse("market://details?id=$pkg")
        val web = Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
        val attempts = ArrayList<Intent>()
        for (store in listOf("com.aurora.store", "com.android.vending")) {
            if (hasPkg(store)) {
                attempts.add(Intent(Intent.ACTION_VIEW, market).setPackage(store))
                attempts.add(Intent(Intent.ACTION_VIEW, web).setPackage(store))
            }
        }
        attempts.add(Intent(Intent.ACTION_VIEW, web))
        for (i in attempts) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) { }
        }
        say("No store app available to install this")
    }

    fun managedIds(): List<String> = history.filter { it.ok }.map { it.id }.distinct()

    // ---------- download ----------
    fun start(app: AppItem) {
        jobs[app.id]?.cancel()
        pending[app.id] = app
        jobs[app.id] = scope.launch { run(app) }
    }

    fun pause(id: String) {
        jobs[id]?.cancel()
        dl[id] = (dl[id] ?: DlInfo(Status.PAUSED)).copy(status = Status.PAUSED)
    }

    fun resume(id: String) { pending[id]?.let { start(it) } }

    fun cancel(id: String) {
        jobs[id]?.cancel()
        jobs.remove(id)
        dl.remove(id)
        apkFile(id).delete()
    }

    private fun apkFile(id: String): File {
        val dir = File(ctx.cacheDir, "apks").apply { mkdirs() }
        return File(dir, id.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk")
    }

    private suspend fun run(app0: AppItem) {
        var app = app0
        dl[app.id] = DlInfo(Status.DOWNLOADING, 0f)
        try {
            if (app.apkUrl == null) app = Catalog.latest(app)
            val url = app.apkUrl ?: throw IOException("Download needs Google Play authentication (a Google account or dispenser), which is not available. No APK link.")
            pending[app.id] = app
            val f = apkFile(app.id)
            withContext(Dispatchers.IO) { download(app.id, url, f) }

            dl[app.id] = DlInfo(Status.VERIFYING, 1f)
            val pkg = withContext(Dispatchers.IO) { verify(app, f) }

            if (!ctx.packageManager.canRequestPackageInstalls()) {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                throw IOException("Allow installs from Feng App Store, then tap GET again")
            }
            if (app.id.startsWith("gh:")) {
                metaPut("ghpkg:${app.id}", pkg)
                metaPut("ghtag:${app.id}", app.versionName)
            }
            dl[app.id] = DlInfo(Status.INSTALLING, 1f)
            withContext(Dispatchers.IO) { install(app, f, pkg) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: "Download failed"
            dl[app.id] = DlInfo(Status.FAILED, error = msg)
            addHistory(app, false, msg)
            say(msg)
        }
    }

    private suspend fun download(id: String, url: String, f: File) {
        val have = if (f.exists()) f.length() else 0L
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", Net.UA)
        if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
        try {
            val code = c.responseCode
            if (code == 416) return
            if (code !in 200..299) throw IOException("Download failed (HTTP $code)")
            val append = code == 206
            val base = if (append) have else 0L
            val len = c.contentLengthLong
            val total = if (len > 0) base + len else 0L
            var done = base
            var last = 0L
            c.inputStream.use { inp ->
                FileOutputStream(f, append).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val now = System.nanoTime()
                        if (now - last > 120_000_000L) {
                            last = now
                            val d = done
                            val p = if (total > 0) d.toFloat() / total else 0f
                            withContext(Dispatchers.Main) { dl[id] = DlInfo(Status.DOWNLOADING, p, d, total) }
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
    }

    private fun sha(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun signers(info: PackageInfo): Set<String> {
        val si = info.signingInfo ?: return emptySet()
        val arr = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        return arr?.map { sha(it.toByteArray()) }?.toSet() ?: emptySet()
    }

    /** Verifikasi: APK utuh, bertanda tangan, nama paket cocok, kompatibel dengan Android perangkat, tanda tangan sama dengan versi terpasang. */
    private fun verify(app: AppItem, f: File): String {
        val pm = ctx.packageManager
        val info = pm.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: run { f.delete(); throw IOException("APK is corrupt") }
        val sig = signers(info)
        if (sig.isEmpty()) { f.delete(); throw IOException("APK signature is invalid") }
        if (!app.id.startsWith("gh:") && info.packageName != app.id) {
            f.delete(); throw IOException("Package name mismatch")
        }
        val min = info.applicationInfo?.minSdkVersion ?: 0
        if (min > Build.VERSION.SDK_INT) {
            f.delete(); throw IOException("Not compatible: requires Android API $min (this device: ${Build.VERSION.SDK_INT})")
        }
        val inst = try { pm.getPackageInfo(info.packageName, PackageManager.GET_SIGNING_CERTIFICATES) } catch (e: Exception) { null }
        if (inst != null) {
            val old = signers(inst)
            if (old.isNotEmpty() && old.intersect(sig).isEmpty()) {
                f.delete(); throw IOException("Signature differs from the installed app")
            }
        }
        metaPut("sig:${info.packageName}", sig.first())
        return info.packageName
    }

    fun signatureOf(a: AppItem): String? = pkgOf(a)?.let { meta["sig:$it"] }

    private fun install(app: AppItem, f: File, pkg: String) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(pkg)
        val sid = pi.createSession(params)
        pi.openSession(sid).use { s ->
            f.inputStream().use { i ->
                s.openWrite("base.apk", 0, f.length()).use { o -> i.copyTo(o); s.fsync(o) }
            }
            val intent = Intent(ctx, InstallReceiver::class.java).setAction("dev.feng.appstore27.INSTALL_RESULT")
                .putExtra("id", app.id)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(ctx, sid, intent, flags).intentSender)
        }
    }

    fun onInstalled(id: String) {
        pending[id]?.let { addHistory(it, true, "Installed") }
        dl.remove(id)
        apkFile(id).delete()
        installedTick++
    }

    fun onInstallFailed(id: String, msg: String?) {
        val m = msg ?: "Install failed"
        dl[id] = DlInfo(Status.FAILED, error = m)
        pending[id]?.let { addHistory(it, false, m) }
        say(m)
    }

    private fun addHistory(a: AppItem, ok: Boolean, msg: String) {
        history.add(0, Hist(a.id, a.name, a.iconUrl, a.versionName, System.currentTimeMillis(), ok, msg))
        while (history.size > 100) history.removeAt(history.lastIndex)
        persistHistory()
    }

    private fun persistHistory() {
        val arr = JSONArray()
        history.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("icon", it.icon ?: "")
                .put("ver", it.version).put("time", it.time).put("ok", it.ok).put("msg", it.msg))
        }
        save(K.history, arr.toString())
    }

    fun removeHistory(h: Hist) { history.remove(h); persistHistory() }
    fun clearHistory() { history.clear(); persistHistory() }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val ui = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                ui?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (ui != null) c.startActivity(ui)
            }
            PackageInstaller.STATUS_SUCCESS -> Store.onInstalled(id)
            else -> Store.onInstallFailed(id, i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        }
    }
}
