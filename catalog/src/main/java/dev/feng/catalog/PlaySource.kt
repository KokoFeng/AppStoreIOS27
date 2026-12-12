package dev.feng.catalog

import dalvik.system.DexFile
import java.lang.reflect.InvocationTargetException
import java.util.Collections

/**
 * Sumber katalog: Google Play lewat GPlayAPI (library open source Aurora), mode Web tanpa login.
 * Tidak memakai akun Google, dispenser, atau server Aurora, dan tidak memalsukan identitas klien.
 * Bila helper Web tidak tersedia / butuh autentikasi, melempar [Unavailable] dengan alasan yang jelas.
 * Download APK butuh AuthData (akun) - TIDAK tersedia di mode ini.
 */
object PlaySource {
    class Unavailable(msg: String) : Exception(msg)

    /** Diisi oleh app (Context.packageCodePath) agar helper GPlayAPI bisa ditemukan. */
    var codePath: String = ""

    private val classCache: List<String> by lazy {
        @Suppress("DEPRECATION")
        val df = DexFile(codePath)
        Collections.list(df.entries()).filter { it.startsWith("com.aurora.gplayapi") && !it.contains('$') }
    }

    private fun webClass(vararg keys: String): Class<*>? =
        classCache.filter { it.contains(".helpers.web") }
            .firstOrNull { n -> keys.any { n.substringAfterLast('.').contains(it, true) } }
            ?.let { try { Class.forName(it) } catch (_: Throwable) { null } }

    private fun instance(c: Class<*>): Any? {
        try { return c.getField("INSTANCE").get(null) } catch (_: Throwable) { }
        return try {
            val k = c.declaredConstructors.firstOrNull { it.parameterCount == 0 } ?: return null
            k.isAccessible = true
            k.newInstance()
        } catch (_: Throwable) { null }
    }

    private fun call(h: Any, names: List<String>, vararg args: String): Any? {
        val m = h.javaClass.methods.firstOrNull {
            it.name in names && it.parameterCount == args.size && it.parameterTypes.all { t -> t == String::class.java }
        } ?: throw Unavailable("Metode ${names.first()}(${args.size} String) tidak ada di versi GPlayAPI ini")
        return try { m.invoke(h, *args) } catch (e: InvocationTargetException) {
            val c = e.cause ?: e
            throw Unavailable("${m.name} gagal: ${c.javaClass.simpleName}: ${c.message ?: "-"}")
        }
    }

    private fun toItem(o: Any): AppItem? {
        val pkg = Refl.str(o, "packageName")
        if (pkg.isBlank()) return null
        val rating = Refl.double(Refl.get(o, "rating"), "average")
        return AppItem(
            id = pkg,
            name = Refl.str(o, "displayName", "name").ifBlank { pkg },
            summary = Refl.str(o, "shortDescription"),
            iconUrl = Refl.str(Refl.get(o, "iconArtwork"), "url").ifBlank { null },
            source = "Google Play",
            developer = Refl.str(o, "developerName"),
            versionName = Refl.str(o, "versionName"),
            versionCode = Refl.long(o, "versionCode"),
            sizeBytes = Refl.long(o, "size"),
            description = Refl.str(o, "description"),
            whatsNew = Refl.str(o, "changes"),
            screenshots = Refl.list(Refl.get(o, "screenshots")).map { Refl.str(it, "url") }.filter { it.isNotBlank() },
            rating = rating,
            isPaid = (Refl.get(o, "isFree") as? Boolean) == false,
        )
    }

    fun search(q: String): List<AppItem> {
        if (codePath.isBlank()) throw Unavailable("GPlayAPI belum diinisialisasi")
        val c = webClass("Search") ?: throw Unavailable("GPlayAPI versi ini tidak punya helper pencarian Web")
        val h = instance(c) ?: throw Unavailable("Helper pencarian Web butuh autentikasi (AuthData); tidak tersedia tanpa akun")
        val res = call(h, listOf("searchResults"), q, "")
        val raw = Refl.list(Refl.get(res, "appList", "apps", "list")).ifEmpty { Refl.list(res) }
        return raw.mapNotNull { toItem(it) }.distinctBy { it.id }
    }

    fun detail(a: AppItem): AppItem {
        if (codePath.isBlank()) throw Unavailable("GPlayAPI belum diinisialisasi")
        val c = webClass("Detail", "AppDetails") ?: throw Unavailable("GPlayAPI versi ini tidak punya helper detail Web")
        val h = instance(c) ?: throw Unavailable("Helper detail Web butuh autentikasi (AuthData)")
        val res = call(h, listOf("getAppByPackageName"), a.id)
        val item = res?.let { toItem(it) } ?: throw Unavailable("Detail kosong dari GPlayAPI")
        return item.copy(iconUrl = item.iconUrl ?: a.iconUrl, detailLoaded = true)
    }
}
