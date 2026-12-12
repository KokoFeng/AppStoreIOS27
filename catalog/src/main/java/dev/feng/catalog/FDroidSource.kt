package dev.feng.catalog

import org.json.JSONObject
import java.net.URLEncoder

object FDroidSource {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun search(q: String): List<AppItem> {
        val raw = Http.get("https://search.f-droid.org/api/search_apps?q=${enc(q)}&lang=en")
        val arr = JSONObject(raw).optJSONArray("apps") ?: return emptyList()
        val out = ArrayList<AppItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pkg = o.optString("url").trimEnd('/').substringAfterLast('/')
            if (pkg.isBlank() || pkg.contains(' ')) continue
            out.add(AppItem(pkg, o.optString("name").ifBlank { pkg }, o.optString("summary"), o.optString("icon").ifBlank { null }))
        }
        return out.distinctBy { it.id }
    }

    /** Versi + URL APK + ukuran (ringan). Dipakai juga untuk cek update. */
    fun latest(a: AppItem): AppItem {
        return try {
            val j = JSONObject(Http.get("https://f-droid.org/api/v1/packages/${a.id}"))
            val sug = j.optLong("suggestedVersionCode")
            var vn = ""
            j.optJSONArray("packages")?.let {
                for (i in 0 until it.length()) {
                    val o = it.getJSONObject(i)
                    if (o.optLong("versionCode") == sug) vn = o.optString("versionName")
                }
            }
            if (sug <= 0) return a
            val url = "https://f-droid.org/repo/${a.id}_$sug.apk"
            a.copy(versionCode = sug, versionName = vn, apkUrl = url, sizeBytes = Http.head(url))
        } catch (e: Exception) {
            a
        }
    }

    /** Detail: versi/APK dari API resmi + deskripsi & screenshot dari halaman paket F-Droid (best effort). */
    fun detail(a: AppItem): AppItem {
        var r = latest(a)
        try {
            val html = Http.get("https://f-droid.org/en/packages/${a.id}/")
            val desc = Regex("<meta property=\"og:description\" content=\"([^\"]*)\"").find(html)?.groupValues?.get(1)
            val shots = Regex("https://f-droid\\.org/repo/${Regex.escape(a.id)}/[^\"'\\s]*phoneScreenshots/[^\"'\\s]+\\.(?:png|jpg|jpeg|webp)")
                .findAll(html).map { it.value }.distinct().take(8).toList()
            r = r.copy(
                description = unescape(desc ?: "").ifBlank { r.summary },
                screenshots = shots,
            )
        } catch (_: Exception) {
        }
        return r.copy(detailLoaded = true)
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">")
}
