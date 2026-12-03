package com.lofifireplace.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object AppDefaults {
    const val VERSION = "1.0.2"
    const val DEFAULT_THEME_ID = "default"
    const val DEFAULT_THEME_NAME = "Камин и Lo-Fi"
    const val DEFAULT_QUERIES =
        "fireplace lofi music, lofi fireplace music, cozy fireplace lofi, fireplace jazz lofi, " +
            "rain fireplace lofi beats, камин lo-fi музыка, lofi hip hop fireplace"
}

@Serializable
data class FavoriteTrack(
    @SerialName("Title") val title: String = "",
    @SerialName("Url") val url: String = "",
)

/** Локальный плейлист с именем, созданный из избранных треков. */
@Serializable
data class LocalPlaylist(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Tracks") val tracks: List<FavoriteTrack> = emptyList(),
)

/** Пресет темы поиска: имя и запросы через запятую. */
@Serializable
data class SearchTheme(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Queries") val queries: String = "",
)

/** Всё состояние библиотеки и настроек в одном сериализуемом объекте settings.json. */
@Serializable
data class AppSettings(
    @SerialName("Volume") val volume: Int = 80,
    @SerialName("FavoriteViewPlaylists") val favoriteViewPlaylists: Boolean = false,
    @SerialName("RepeatQueue") val repeatQueue: Boolean = false,
    @SerialName("RepeatFavorites") val repeatFavorites: Boolean = false,
    @SerialName("LoopVideo") val loopVideo: Boolean = false,
    @SerialName("AudioQuality") val audioQuality: String = "best", // best | low
    @SerialName("PlaybackMode") val playbackMode: String = "search_random",
    @SerialName("SearchQueries") val searchQueries: String = AppDefaults.DEFAULT_QUERIES,
    @SerialName("SearchThemes") val searchThemes: List<SearchTheme> = emptyList(),
    @SerialName("ActiveSearchThemeId") val activeSearchThemeId: String = AppDefaults.DEFAULT_THEME_ID,
    @SerialName("FavoriteTracks") val favoriteTracks: List<FavoriteTrack> = emptyList(),
    @SerialName("FavoritePlaylists") val favoritePlaylists: List<String> = emptyList(),
    @SerialName("LocalPlaylists") val localPlaylists: List<LocalPlaylist> = emptyList(),
    @SerialName("Queue") val queue: List<FavoriteTrack> = emptyList(),
)

/**
 * Единый формат резервной копии JSON v2 — полностью совместим с настольной версией
 * Lofi Fireplace 4.3.1 (Windows) в обе стороны.
 */
@Serializable
data class BackupFile(
    @SerialName("Format") val format: String = "",
    @SerialName("Version") val version: Int = 2,
    @SerialName("Tracks") val tracks: List<FavoriteTrack>? = null,
    @SerialName("Playlists") val playlists: List<String>? = null,
    @SerialName("LocalPlaylists") val localPlaylists: List<LocalPlaylist>? = null,
    @SerialName("SearchThemes") val searchThemes: List<SearchTheme>? = null,
)

data class ImportResult(
    val addedTracks: Int,
    val addedPlaylists: Int,
    val addedLocalPlaylists: Int,
    val addedThemes: Int,
    val skipped: Int,
) {
    val added: Int get() = addedTracks + addedPlaylists + addedLocalPlaylists + addedThemes
}

data class VideoResult(
    val title: String,
    val url: String,
    val isLive: Boolean = false,
    val durationSeconds: Long = -1L,
)

data class ExtractedAudio(
    val title: String,
    val pageUrl: String,
    val streamUrl: String,
    val isLive: Boolean,
    val isHls: Boolean,
    val durationSeconds: Long,
    val bitrateKbps: Int,
)

/** Снимок состояния плеера для UI (реактивный StateFlow). */
data class PlayerUiState(
    val trackTitle: String = "Готов к запуску",
    val trackUrl: String = "",
    val statusText: String = "Готов к запуску",
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isLoading: Boolean = false,
    val isLive: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentQueueIndex: Int = -1,
    val activePlaylistLabel: String? = null,
    val sleepTimerRemainingMinutes: Int? = null,
    val settings: AppSettings = AppSettings(),
) {
    val isCurrentFavorite: Boolean
        get() = trackUrl.isNotBlank() && settings.favoriteTracks.any { it.url == trackUrl }
}
