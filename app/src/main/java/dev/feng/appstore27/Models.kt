package dev.feng.appstore27

import dev.feng.catalog.AppItem

enum class Status { DOWNLOADING, PAUSED, VERIFYING, INSTALLING, FAILED }

data class DlInfo(
    val status: Status,
    val progress: Float = 0f,
    val bytes: Long = 0,
    val total: Long = 0,
    val error: String? = null,
)

data class Hist(
    val id: String,
    val name: String,
    val icon: String?,
    val version: String,
    val time: Long,
    val ok: Boolean,
    val msg: String,
)

sealed class Route {
    data class Detail(val app: AppItem) : Route()
    data class Category(val name: String) : Route()
    data class Shot(val urls: List<String>, val index: Int) : Route()
    object Account : Route()
    object EditProfile : Route()
    object Updates : Route()
    object Installed : Route()
    object Settings : Route()
    object History : Route()
    object Wishlist : Route()
}

val CATEGORIES = listOf(
    "Social" to "social network",
    "Entertainment" to "video streaming",
    "Photography" to "camera photo",
    "Productivity" to "notes todo",
    "Games" to "game",
    "Education" to "learn language",
    "Finance" to "finance budget",
    "Music" to "music player",
    "Utilities" to "file manager",
    "Personalization" to "launcher wallpaper",
)
