package dev.feng.appstore27

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

object Nav {
    val stack = mutableStateListOf<Route>()
    var pushing = true
    fun push(r: Route) { pushing = true; stack.add(r) }
    fun pop() { pushing = false; if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

object Store {
    lateinit var ctx: Context
    private lateinit var sp: SharedPreferences
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val dl = mutableStateMapOf<String, DlInfo>()
    val history = mutableStateListOf<Hist>()
    val wishlist = mutableStateListOf<AppItem>()
    val searches = mutableStateListOf<String>()
    var accountName by mutableStateOf("")
    var accountPhoto by mutableStateOf<String?>(null)
    var installedTick by mutableStateOf(0)
    var toast by mutableStateOf<String?>(null)

    private val pending = HashMap<String, AppItem>()
    private val jobs = HashMap<String, Job>()
    private val qCache = HashMap<String, List<AppItem>>()
    private var pkgCacheTick = -1
    private val pkgCache = HashMap<String, PackageInfo?>()

    fun init(c: Context) {
        if (::ctx.isInitialized) return
        ctx = c.applicationContext
        sp = ctx.getSharedPreferences("store", 0)
        accountName = sp.getString("name", "") ?: ""
        accountPhoto = sp.getString("photo", null)
        loadArr("history").let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                history.add(Hist(o.optString("id"), o.optString("name"), o.optString("icon").ifBlank { null },
                    o.optString("ver"), o.optLong("time"), o.optBoolean("ok"), o.optString("msg")))
            }
        }
        loadArr("wishlist").let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                wishlist.add(AppItem(o.optString("id"), o.optString("name"), o.optString("summary"),
                    o.optString("icon").ifBlank { null }, o.optString("source", "F-Droid")))
            }
        }
        loadArr("searches").let { a -> for (i in 0 until a.length()) searches.add(a.getString(i)) }
    }

    private fun loadArr(k: String): JSONArray = try { JSONArray(sp.getString(k, "[]")) } catch (e: Exception) { JSONArray() }
    private fun saveArr(k: String, a: JSONArray) = sp.edit().putString(k, a.toString()).apply()

    fun say(msg: String) {
        toast = msg
        scope.launch { delay(2600); if (toast == msg) toast = null }
    }

    // ---------- account ----------
    fun saveAccount(name: String, photo: String?) {
        accountName = name
        accountPhoto = photo
        sp.edit().putString("name", name).putString("photo", photo).apply()
    }

    // ---------- search history ----------
    fun addSearch(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        searches.remove(t)
        searches.add(0, t)
        while (searches.size > 15) searches.removeAt(searches.lastIndex)
        saveArr("searches", JSONArray(searches.toList()))
    }
    fun clearSearches() { searches.clear(); saveArr("searches", JSONArray()) }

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
        saveArr("wishlist", arr)
    }

    // ---------- data ----------
    suspend fun query(q: String): List<AppItem> {
        qCache[q]?.let { return it }
        val r = try { Sources.fdroidSearch(q) } catch (e: Exception) { return emptyList() }
        qCache[q] = r
        return r
    }

    fun recommendQuery(): String =
        history.firstOrNull { it.ok }?.name ?: wishlist.firstOrNull()?.name ?: "tools"

    // ---------- installed ----------
    fun pkgOf(a: AppItem): String? =
        if (a.id.startsWith("gh:")) sp.getString("ghpkg:${a.id}", null) else a.id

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
            a.versionName.isNotBlank() && a.versionName != sp.getString("ghtag:${a.id}", "")
        } else a.versionCode > i.longVersionCode
    }

    fun open(a: AppItem) {
        val p = pkgOf(a) ?: return
        val i = ctx.packageManager.getLaunchIntentForPackage(p)
        if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i) } else say("This app can't be opened")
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
            if (app.apkUrl == null) app = Sources.latest(app)
            val url = app.apkUrl ?: throw IOException("No APK available from this source")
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
                throw IOException("Allow installs from App Store, then tap GET again")
            }
            if (app.id.startsWith("gh:")) {
                sp.edit().putString("ghpkg:${app.id}", pkg).putString("ghtag:${app.id}", app.versionName).apply()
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
            if (code == 416) return // sudah lengkap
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

    /** Verifikasi tanda tangan APK + nama paket + kecocokan dengan versi terpasang. */
    private fun verify(app: AppItem, f: File): String {
        val pm = ctx.packageManager
        val info = pm.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: run { f.delete(); throw IOException("APK is corrupt") }
        val sig = signers(info)
        if (sig.isEmpty()) { f.delete(); throw IOException("APK signature is invalid") }
        if (!app.id.startsWith("gh:") && info.packageName != app.id) {
            f.delete(); throw IOException("Package name mismatch")
        }
        val inst = try { pm.getPackageInfo(info.packageName, PackageManager.GET_SIGNING_CERTIFICATES) } catch (e: Exception) { null }
        if (inst != null) {
            val old = signers(inst)
            if (old.isNotEmpty() && old.intersect(sig).isEmpty()) {
                f.delete(); throw IOException("Signature differs from the installed app")
            }
        }
        sp.edit().putString("sig:${info.packageName}", sig.first()).apply()
        return info.packageName
    }

    fun signatureOf(a: AppItem): String? = pkgOf(a)?.let { sp.getString("sig:$it", null) }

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
        val arr = JSONArray()
        history.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("icon", it.icon ?: "")
                .put("ver", it.version).put("time", it.time).put("ok", it.ok).put("msg", it.msg))
        }
        saveArr("history", arr)
    }

    fun clearHistory() { history.clear(); saveArr("history", JSONArray()) }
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
