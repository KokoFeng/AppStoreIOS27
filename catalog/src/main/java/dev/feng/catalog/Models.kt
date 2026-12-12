package dev.feng.catalog

/** Satu aplikasi di katalog. Semua field diisi dari sumber nyata; kosong = sumber tidak menyediakan. */
data class AppItem(
    val id: String,                 // package name, atau "gh:owner/repo"
    val name: String,
    val summary: String = "",
    val iconUrl: String? = null,
    val source: String = "F-Droid", // F-Droid | GitHub
    val developer: String = "",
    val versionName: String = "",
    val versionCode: Long = 0,
    val sizeBytes: Long = 0,
    val apkUrl: String? = null,
    val description: String = "",
    val whatsNew: String = "",
    val screenshots: List<String> = emptyList(),
    val rating: Double = 0.0,        // 0 = tidak ada rating (F-Droid/GitHub tidak punya)
    val ratingCount: String = "",    // untuk GitHub: jumlah bintang repo
    val isPaid: Boolean = false,
    val detailLoaded: Boolean = false,
)

data class Check(val name: String, val ok: Boolean, val ms: Long, val detail: String)
