package dev.feng.catalog

import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate

object GitHubSource {
    private const val ACCEPT = "application/vnd.github+json"
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun parse(raw: String): List<AppItem> {
        val arr = JSONObject(raw).optJSONArray("items") ?: return emptyList()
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
        return out
    }

    fun search(q: String): List<AppItem> =
        parse(Http.get("https://api.github.com/search/repositories?q=${enc("$q topic:android")}&sort=stars&per_page=8", ACCEPT))

    /** Repo Android yang dibuat dalam 90 hari terakhir (data nyata dari GitHub, bukan jaminan ada APK). */
    fun recent(): List<AppItem> {
        val since = LocalDate.now().minusDays(90)
        return parse(Http.get("https://api.github.com/search/repositories?q=${enc("topic:android-app created:>$since")}&sort=stars&per_page=9", ACCEPT))
    }

    /** Detail + rilis terbaru. Hanya aset .apk dari rilis yang dipublikasikan developer. */
    fun detail(a: AppItem): AppItem {
        val repo = a.id.removePrefix("gh:")
        var r = a
        try {
            val info = JSONObject(Http.get("https://api.github.com/repos/$repo", ACCEPT))
            r = r.copy(
                description = info.optString("description").takeIf { it != "null" } ?: "",
                developer = info.optJSONObject("owner")?.optString("login") ?: r.developer,
                ratingCount = info.optInt("stargazers_count").toString(),
            )
        } catch (_: Exception) {
        }
        try {
            val rel = JSONObject(Http.get("https://api.github.com/repos/$repo/releases/latest", ACCEPT))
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
}
