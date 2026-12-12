package dev.feng.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Mesin katalog Feng App Store. Tidak tahu apa-apa tentang UI.
 * Sumber: F-Droid dan GitHub Releases. Google Play: belum didukung.
 */
object Catalog {
    suspend fun fdroid(q: String): List<AppItem> = withContext(Dispatchers.IO) { FDroidSource.search(q) }
    suspend fun github(q: String): List<AppItem> = withContext(Dispatchers.IO) { GitHubSource.search(q) }
    suspend fun githubRecent(): List<AppItem> = withContext(Dispatchers.IO) { GitHubSource.recent() }

    suspend fun detail(a: AppItem): AppItem = withContext(Dispatchers.IO) {
        if (a.id.startsWith("gh:")) GitHubSource.detail(a) else FDroidSource.detail(a)
    }

    suspend fun latest(a: AppItem): AppItem = withContext(Dispatchers.IO) {
        if (a.id.startsWith("gh:")) GitHubSource.detail(a) else FDroidSource.latest(a)
    }

    /** Tes nyata ke server; hasilnya apa adanya (lulus/gagal + penyebab). */
    suspend fun diagnostics(): List<Check> = withContext(Dispatchers.IO) {
        val out = ArrayList<Check>()
        fun <T> step(name: String, block: () -> Pair<Boolean, String>) {
            val t = System.currentTimeMillis()
            val r = try { block() } catch (e: Exception) { false to (e.message ?: e.javaClass.simpleName) }
            out.add(Check(name, r.first, System.currentTimeMillis() - t, r.second))
        }
        var fd: AppItem? = null
        step<Unit>("F-Droid: pencarian") {
            val l = FDroidSource.search("vlc"); fd = l.firstOrNull()
            (l.isNotEmpty()) to "${l.size} hasil" + (fd?.let { " · ${it.name}" } ?: "")
        }
        step<Unit>("F-Droid: versi & APK") {
            val a = fd ?: return@step false to "tidak ada hasil pencarian"
            val r = FDroidSource.latest(a)
            (r.apkUrl != null && r.sizeBytes > 0) to "v${r.versionName} · ${r.sizeBytes / 1024} KB"
        }
        var gh: AppItem? = null
        step<Unit>("GitHub: pencarian") {
            val l = GitHubSource.search("newpipe"); gh = l.firstOrNull()
            (l.isNotEmpty()) to "${l.size} hasil" + (gh?.let { " · ${it.id}" } ?: "")
        }
        step<Unit>("GitHub: rilis APK") {
            val a = gh ?: return@step false to "tidak ada hasil pencarian"
            val r = GitHubSource.detail(a)
            (r.apkUrl != null) to (if (r.apkUrl != null) "${r.versionName} · ${r.sizeBytes / 1024} KB" else "repo ini tidak punya APK di rilis terbaru")
        }
        out
    }
}
