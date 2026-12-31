package com.relaxify.app.data

data class Track(
    val videoId: String,
    val title: String,
    val channel: String,
    val thumbnail: String,
    val duration: String = ""
)

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = ""
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val songCount: Int = 0,
    val cover: String = "",
    val songs: List<Track> = emptyList()
)

data class LyricLine(
    val timeSec: Double,
    val text: String
)

data class AppVersionInfo(
    val minApkVersionCode: Int = 1,
    val latestApkVersion: String = "1.3.21",
    val message: String = "",
    val apkUrl: String = ""
)

data class HomeSection(
    val id: String,
    val title: String,
    val items: List<Track>
)
