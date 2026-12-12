package dev.feng.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Mesin katalog Feng App Store. Satu-satunya sumber: Google Play via GPlayAPI ([PlaySource]).
 * Tidak ada F-Droid / GitHub / data contoh. Tidak tahu apa-apa tentang UI.
 */
object Catalog {
    suspend fun search(q: String): List<AppItem> = withContext(Dispatchers.IO) { PlaySource.search(q) }

    suspend fun detail(a: AppItem): AppItem = withContext(Dispatchers.IO) {
        try { PlaySource.detail(a) } catch (e: PlaySource.Unavailable) { a.copy(detailLoaded = true) }
    }

    /** Download butuh AuthData (akun/dispenser) - tidak tersedia, jadi tidak ada link APK. */
    suspend fun latest(a: AppItem): AppItem = a

    /** Tes nyata; hasil apa adanya (lulus/gagal + penyebab). */
    suspend fun diagnostics(): List<Check> = withContext(Dispatchers.IO) {
        val out = ArrayList<Check>()
        var first: AppItem? = null
        var t = System.currentTimeMillis()
        try {
            val l = PlaySource.search("firefox")
            first = l.firstOrNull()
            out.add(Check("Google Play: pencarian", l.isNotEmpty(), System.currentTimeMillis() - t, "${l.size} hasil" + (first?.let { " · ${it.name}" } ?: "")))
        } catch (e: Exception) {
            out.add(Check("Google Play: pencarian", false, System.currentTimeMillis() - t, e.message ?: e.javaClass.simpleName))
        }
        t = System.currentTimeMillis()
        try {
            val a = first ?: throw PlaySource.Unavailable("tidak ada hasil pencarian")
            val d = PlaySource.detail(a)
            out.add(Check("Google Play: detail", true, System.currentTimeMillis() - t, "${d.name} · rating ${d.rating} · ${d.screenshots.size} screenshot"))
        } catch (e: Exception) {
            out.add(Check("Google Play: detail", false, System.currentTimeMillis() - t, e.message ?: e.javaClass.simpleName))
        }
        out.add(Check("Google Play: download APK", false, 0, "Butuh AuthData (akun Google atau dispenser). Tidak tersedia di mode tanpa akun."))
        out
    }
}
