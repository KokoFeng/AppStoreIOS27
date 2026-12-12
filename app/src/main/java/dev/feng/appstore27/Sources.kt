package dev.feng.appstore27

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Sumber data:
 *  - F-Droid  : search.f-droid.org + f-droid.org/api/v1/packages (APK open-source)
 *  - GitHub   : api.github.com releases (APK dari developer)
 *  - Google Play : hanya metadata publik (rating, screenshot, deskripsi) bila tersedia.
 *    Google Play tidak punya API publik resmi & APK-nya tidak bisa diunduh lewat sini.
 */
object Sources {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun fdroidSearch(q: String): List<AppItem> = withContext(Dispatchers.IO) {
        val raw = Net.get("https://search.f-droid.org/api/search_apps?q=${enc(q)}&lang=en")
        val arr = JSONObject(raw).optJSONArray("apps") ?: return@withContext emptyList()
        val out = ArrayList<AppItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pkg = o.optString("url").trimEnd('/').substringAfterLast('/')
            if (pkg.isBlank() || pkg.contains(' ')) continue
            val icon = o.optString("icon").ifBlank { null }
            out.add(AppItem(id = pkg, name = o.optString("name").ifBlank { pkg }, summary = o.optString("summary"), iconUrl = icon))
        }
        out.distinctBy { it.id }
    }

    suspend fun githubSearch(q: String): List<AppItem> = withContext(Dispatchers.IO) {
        val raw = Net.get(
            "https://api.github.com/search/repositories?q=${enc("$q topic:android")}&sort=stars&per_page=8",
            "application/vnd.github+json"
        )
        val arr = JSONObject(raw).optJSONArray("items") ?: return@withContext emptyList()
        val out = ArrayList<AppItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val owner = o.optJSONObject("owner")
            out.add(
                AppItem(
                    id = "gh:" + o.optString("full_name"),
                    name = o.optString("name"),
                    summary = o.optString("description").takeIf { it != "null" } ?: "",
                    iconUrl = owner?.optString("avatar_url"),
                    source = "GitHub",
                    developer = owner?.optString("login") ?: "",
                    ratingCount = o.optInt("stargazers_count").toString(),
                )
            )
        }
        out
    }

    /** Versi terbaru saja (ringan) - dipakai untuk cek update. */
    suspend fun latest(a: AppItem): AppItem = withContext(Dispatchers.IO) {
        if (a.id.startsWith("gh:")) ghDetail(a) else fdVersion(a)
    }

    suspend fun detail(a: AppItem): AppItem = withContext(Dispatchers.IO) {
        if (a.id.startsWith("gh:")) ghDetail(a) else play(fdVersion(a)).copy(detailLoaded = true)
    }

    private fun fdVersion(a: AppItem): AppItem {
        return try {
            val j = JSONObject(Net.get("https://f-droid.org/api/v1/packages/${a.id}"))
            val sug = j.optLong("suggestedVersionCode")
            var vn = ""
            j.optJSONArray("packages")?.let {
                for (i in 0 until it.length()) {
                    val o = it.getJSONObject(i)
                    if (o.optLong("versionCode") == sug) vn = o.optString("versionName")
                }
            }
            val url = "https://f-droid.org/repo/${a.id}_$sug.apk"
            a.copy(versionCode = sug, versionName = vn, apkUrl = url, sizeBytes = Net.head(url))
        } catch (e: Exception) {
            a
        }
    }

    private fun ghDetail(a: AppItem): AppItem {
        val repo = a.id.removePrefix("gh:")
        var r = a
        try {
            val info = JSONObject(Net.get("https://api.github.com/repos/$repo", "application/vnd.github+json"))
            r = r.copy(
                description = info.optString("description").takeIf { it != "null" } ?: "",
                developer = info.optJSONObject("owner")?.optString("login") ?: r.developer,
                ratingCount = info.optInt("stargazers_count").toString(),
            )
        } catch (_: Exception) {
        }
        try {
            val rel = JSONObject(Net.get("https://api.github.com/repos/$repo/releases/latest", "application/vnd.github+json"))
            val assets = rel.optJSONArray("assets")
            var best: JSONObject? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val o = assets.getJSONObject(i)
                    val n = o.optString("name").lowercase()
                    if (!n.endsWith(".apk")) continue
                    if (best == null) best = o
                    if (n.contains("universal") || n.contains("arm64")) { best = o; break }
                }
            }
            if (best != null) {
                r = r.copy(
                    versionName = rel.optString("tag_name"),
                    apkUrl = best.optString("browser_download_url"),
                    sizeBytes = best.optLong("size"),
                    whatsNew = rel.optString("body").take(1500),
                )
            }
        } catch (_: Exception) {
        }
        return r.copy(detailLoaded = true)
    }

    /** Metadata publik Google Play (best effort, bisa kosong). */
    private fun play(a: AppItem): AppItem {
        return try {
            val html = Net.get("https://play.google.com/store/apps/details?id=${a.id}&hl=en&gl=US")
            val ld = Regex("<script type=\"application/ld\\+json\"[^>]*>(.*?)</script>", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.get(1) ?: return a
            val j = JSONObject(ld)
            val ag = j.optJSONObject("aggregateRating")
            val icon = j.optString("image")
            val iconBase = icon.substringBefore('=')
            val shots = Regex("https://play-lh\\.googleusercontent\\.com/[A-Za-z0-9_\\-]+")
                .findAll(html).map { it.value }.distinct()
                .filter { it != iconBase }.take(8).map { "$it=w540-h960" }.toList()
            val cr = j.optString("contentRating")
            a.copy(
                developer = j.optJSONObject("author")?.optString("name") ?: a.developer,
                description = j.optString("description").ifBlank { a.summary },
                rating = ag?.optString("ratingValue")?.toDoubleOrNull() ?: 0.0,
                ratingCount = ag?.optString("ratingCount") ?: "",
                screenshots = shots,
                ageRating = when {
                    cr.contains("Mature", true) -> "17+"
                    cr.contains("Teen", true) -> "12+"
                    cr.contains("10", true) -> "9+"
                    else -> "4+"
                },
                category = j.optString("applicationCategory").replace('_', ' ').lowercase()
                    .replaceFirstChar { it.uppercase() },
            )
        } catch (e: Exception) {
            a
        }
    }
}
