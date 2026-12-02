package com.lofifireplace.mobile.data

import com.lofifireplace.mobile.model.AppSettings
import com.lofifireplace.mobile.model.BackupFile
import com.lofifireplace.mobile.model.FavoriteTrack
import com.lofifireplace.mobile.model.ImportResult
import com.lofifireplace.mobile.model.LocalPlaylist
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Единая логика экспорта/импорта JSON v2 и управления локальными плейлистами.
 * Полностью совместима с настольным Lofi Fireplace 4.3.1 (Windows).
 */
object LibraryData {
    private const val TAG = "LofiFireplace.Favorites"
    private const val CURRENT_VERSION = 2

    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun cleanLocalPlaylists(incoming: List<LocalPlaylist>?): List<LocalPlaylist> {
        if (incoming.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<LocalPlaylist>()
        val seenIds = mutableSetOf<String>()
        for (pl in incoming) {
            val name = pl.name.trim()
            val tracks = MediaLinks.cleanTracks(pl.tracks)
            if (name.isEmpty() || tracks.isEmpty()) continue
            var id = pl.id.trim().ifEmpty { newPlaylistId() }
            while (!seenIds.add(id.lowercase())) {
                id = newPlaylistId()
            }
            result.add(LocalPlaylist(id = id, name = name, tracks = tracks))
        }
        return result
    }

    /** Создаёт именованный локальный плейлист из снимка всех текущих избранных треков. */
    fun createLocalPlaylistFromFavorites(
        settings: AppSettings,
        name: String,
    ): Pair<AppSettings, LocalPlaylist> {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Введите название плейлиста." }
        val tracks = MediaLinks.cleanTracks(settings.favoriteTracks)
            .map { FavoriteTrack(title = it.title, url = it.url) }
        require(tracks.isNotEmpty()) { "В избранном нет треков для создания плейлиста." }

        val created = LocalPlaylist(
            id = newPlaylistId(),
            name = cleanName,
            tracks = tracks,
        )
        val updated = settings.copy(localPlaylists = settings.localPlaylists + created)
        return updated to created
    }

    /** Единый экспорт: избранные треки, URL-плейлисты, локальные плейлисты и кастомные темы. */
    fun exportJson(settings: AppSettings): String {
        val file = BackupFile(
            format = TAG,
            version = CURRENT_VERSION,
            tracks = settings.favoriteTracks,
            playlists = settings.favoritePlaylists,
            localPlaylists = settings.localPlaylists,
            searchThemes = SearchThemeStore.getCustomThemesForExport(settings),
        )
        return json.encodeToString(file)
    }

    /** Единый импорт (совместим с v1 и v2). Возвращает обновлённые настройки и статистику. */
    fun importJson(rawJson: String, settings: AppSettings): Pair<AppSettings, ImportResult> {
        val parsed = json.decodeFromString<BackupFile>(rawJson)
        require(parsed.format == TAG && (parsed.version == 1 || parsed.version == 2)) {
            "Неподдерживаемый формат файла резервной копии."
        }

        val favTracks = settings.favoriteTracks.toMutableList()
        val favTrackUrls = favTracks.map { it.url }.toMutableSet()
        var addedTracks = 0
        var skipped = 0

        for (t in parsed.tracks.orEmpty()) {
            val u = t.url.trim()
            if (MediaLinks.isValid(u) && favTrackUrls.add(u)) {
                favTracks.add(FavoriteTrack(title = t.title.trim().ifEmpty { u }, url = u))
                addedTracks++
            } else {
                skipped++
            }
        }

        val favPlaylists = settings.favoritePlaylists.toMutableList()
        val favPlaylistSet = favPlaylists.toMutableSet()
        var addedPlaylists = 0

        for (raw in parsed.playlists.orEmpty()) {
            val u = raw.trim()
            if (MediaLinks.isValid(u) && favPlaylistSet.add(u)) {
                favPlaylists.add(u)
                addedPlaylists++
            } else {
                skipped++
            }
        }

        val localPlaylists = settings.localPlaylists.toMutableList()
        val existingNames = localPlaylists.map { it.name.lowercase() }.toMutableSet()
        var addedLocalPlaylists = 0

        for (pl in cleanLocalPlaylists(parsed.localPlaylists)) {
            if (existingNames.add(pl.name.lowercase())) {
                var id = pl.id
                while (localPlaylists.any { it.id.equals(id, ignoreCase = true) }) {
                    id = newPlaylistId()
                }
                localPlaylists.add(pl.copy(id = id))
                addedLocalPlaylists++
            } else {
                skipped++
            }
        }

        val intermediate = settings.copy(
            favoriteTracks = favTracks,
            favoritePlaylists = favPlaylists,
            localPlaylists = localPlaylists,
        )
        val (finalSettings, addedThemes, skippedThemes) =
            SearchThemeStore.mergeImported(intermediate, parsed.searchThemes)

        val result = ImportResult(
            addedTracks = addedTracks,
            addedPlaylists = addedPlaylists,
            addedLocalPlaylists = addedLocalPlaylists,
            addedThemes = addedThemes,
            skipped = skipped + skippedThemes,
        )
        return finalSettings to result
    }

    fun formatImportSummary(r: ImportResult): String {
        val parts = mutableListOf<String>()
        if (r.addedTracks > 0) parts.add("треков: ${r.addedTracks}")
        if (r.addedPlaylists > 0) parts.add("URL-плейлистов: ${r.addedPlaylists}")
        if (r.addedLocalPlaylists > 0) parts.add("плейлистов: ${r.addedLocalPlaylists}")
        if (r.addedThemes > 0) parts.add("тем: ${r.addedThemes}")
        val addedText = if (parts.isEmpty()) "новых записей нет" else "добавлено — ${parts.joinToString(", ")}"
        return "Импорт: $addedText; пропущено: ${r.skipped}"
    }

    private fun newPlaylistId(): String = "pl-" + UUID.randomUUID().toString().replace("-", "").take(10)
}
