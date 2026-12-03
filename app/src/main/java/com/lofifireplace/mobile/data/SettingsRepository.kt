package com.lofifireplace.mobile.data

import android.content.Context
import com.lofifireplace.mobile.model.AppSettings
import kotlinx.serialization.encodeToString
import java.io.File

/** Атомарное хранение settings.json во внутреннем хранилище приложения. */
class SettingsRepository(context: Context) {
    private val settingsFile = File(context.filesDir, "settings.json")
    private val tempFile = File(context.filesDir, "settings.json.tmp")

    private val allowedModes = setOf(
        "search_random",
        "playlist_random",
        "playlist_sequential",
        "favorites_random",
        "favorites_sequential",
        "queue",
        "queue_random",
    )

    fun load(): AppSettings {
        if (!settingsFile.exists()) return normalize(AppSettings())
        return try {
            val raw = settingsFile.readText(Charsets.UTF_8)
            val parsed = LibraryData.json.decodeFromString<AppSettings>(raw)
            normalize(parsed)
        } catch (ex: Exception) {
            AppLog.log("Ошибка чтения settings.json, сброс к умолчанию: ${ex.message}")
            normalize(AppSettings())
        }
    }

    @Synchronized
    fun save(settings: AppSettings) {
        try {
            val norm = normalize(settings)
            val text = LibraryData.json.encodeToString(norm)
            tempFile.writeText(text, Charsets.UTF_8)
            if (!tempFile.renameTo(settingsFile)) {
                settingsFile.writeText(text, Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (ex: Exception) {
            AppLog.log("Ошибка сохранения settings.json: ${ex.message}")
        }
    }

    fun normalize(s: AppSettings): AppSettings {
        val withThemes = SearchThemeStore.normalize(s)
        val mode = if (withThemes.playbackMode in allowedModes) withThemes.playbackMode else "search_random"
        val quality = if (withThemes.audioQuality == "low") "low" else "best"
        return withThemes.copy(
            volume = withThemes.volume.coerceIn(0, 100),
            playbackMode = mode,
            audioQuality = quality,
            favoriteTracks = MediaLinks.cleanTracks(withThemes.favoriteTracks),
            favoritePlaylists = MediaLinks.cleanUrls(withThemes.favoritePlaylists),
            localPlaylists = LibraryData.cleanLocalPlaylists(withThemes.localPlaylists),
            queue = MediaLinks.cleanTracks(withThemes.queue),
        )
    }
}
