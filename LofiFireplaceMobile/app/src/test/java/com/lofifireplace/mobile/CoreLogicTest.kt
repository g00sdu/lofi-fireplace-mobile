package com.lofifireplace.mobile

import com.lofifireplace.mobile.data.AppLog
import com.lofifireplace.mobile.data.FavoriteRound
import com.lofifireplace.mobile.data.LibraryData
import com.lofifireplace.mobile.data.MediaLinks
import com.lofifireplace.mobile.data.SearchThemeStore
import com.lofifireplace.mobile.data.TimeFormat
import com.lofifireplace.mobile.model.AppSettings
import com.lofifireplace.mobile.model.FavoriteTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoreLogicTest {

    @Test
    fun mediaLinksValidatesAndExtractsShareUrl() {
        assertTrue(MediaLinks.isValid("https://youtu.be/dQw4w9WgXcQ"))
        assertTrue(MediaLinks.isValid("https://music.youtube.com/watch?v=abc123"))
        assertTrue(MediaLinks.isPlaylistUrl("https://www.youtube.com/playlist?list=PL123"))
        assertFalse(MediaLinks.isValid("https://youtube.com.evil.org/watch?v=1"))
        assertFalse(MediaLinks.isValid("file:///etc/passwd"))
        assertEquals(
            "https://youtu.be/abc123",
            MediaLinks.extractFirstUrl("Послушай этот камин: https://youtu.be/abc123."),
        )
    }

    @Test
    fun timeFormatAndSeekClamp() {
        assertEquals("0:00", TimeFormat.formatMs(0))
        assertEquals("1:05", TimeFormat.formatMs(65_000))
        assertEquals("1:02:03", TimeFormat.formatMs(3_723_000))
        assertEquals(0L, TimeFormat.clampSeekMs(-5000, 60_000))
        assertEquals(59_000L, TimeFormat.clampSeekMs(70_000, 60_000))
    }

    @Test
    fun favoriteRoundAvoidsConsecutiveRepeatsInQueueRandom() {
        val a = FavoriteTrack("A", "https://youtu.be/a")
        val b = FavoriteTrack("B", "https://youtu.be/b")
        val c = FavoriteTrack("C", "https://youtu.be/c")
        val trio = listOf(a, b, c)
        val round = FavoriteRound()
        val rng = Random(42)

        var prev = a
        round.markPlayed(a)
        repeat(30) {
            val next = round.take(trio, random = true, repeat = true, rng = rng, avoid = prev)
            assertNotNull(next)
            assertNotEquals("Must not repeat consecutive track", prev, next)
            prev = next!!
        }

        // 1-item queue still returns that item safely
        val solo = FavoriteRound()
        assertEquals(a, solo.take(listOf(a), random = true, repeat = true, rng = rng, avoid = a))
    }

    @Test
    fun favoriteRoundStopsWithoutRepeat() {
        val a = FavoriteTrack("A", "https://youtu.be/a")
        val b = FavoriteTrack("B", "https://youtu.be/b")
        val round = FavoriteRound()
        assertEquals(a, round.take(listOf(a, b), random = false, repeat = false))
        assertEquals(b, round.take(listOf(a, b), random = false, repeat = false))
        assertNull(round.take(listOf(a, b), random = false, repeat = false))
        assertEquals(a, round.take(listOf(a, b), random = false, repeat = true))
    }

    @Test
    fun searchThemeStoreCrudAndMigration() {
        val fresh = SearchThemeStore.normalize(AppSettings())
        assertEquals(1, fresh.searchThemes.size)
        assertTrue(SearchThemeStore.getCustomThemesForExport(fresh).isEmpty())

        val added = SearchThemeStore.add(fresh, "Дождь и джаз", "rain jazz, cozy rain, rain jazz", activate = true)
        assertEquals(2, added.searchThemes.size)
        assertEquals("Дождь и джаз", SearchThemeStore.getActive(added).name)
        assertEquals("rain jazz, cozy rain", added.searchQueries)
        assertEquals(1, SearchThemeStore.getCustomThemesForExport(added).size)

        val updated = SearchThemeStore.update(added, added.activeSearchThemeId, "Ночной джаз", "night jazz")
        assertEquals("Ночной джаз", SearchThemeStore.getActive(updated).name)

        val deleted = SearchThemeStore.delete(updated, updated.activeSearchThemeId)
        assertEquals(1, deleted.searchThemes.size)
        // Cannot delete last remaining theme
        assertEquals(1, SearchThemeStore.delete(deleted, deleted.activeSearchThemeId).searchThemes.size)
    }

    @Test
    fun localPlaylistAndDesktopCompatibleV2BackupRoundTrip() {
        val t1 = FavoriteTrack("Fireplace 1", "https://www.youtube.com/watch?v=1")
        val t2 = FavoriteTrack("Fireplace 2", "https://www.youtube.com/watch?v=2")
        var cfg = AppSettings(
            favoriteTracks = listOf(t1, t2),
            favoritePlaylists = listOf("https://www.youtube.com/playlist?list=PLXYZ"),
        )
        cfg = SearchThemeStore.add(cfg, "Снег", "snow lofi, winter fireplace", activate = false)

        val (withPl, created) = LibraryData.createLocalPlaylistFromFavorites(cfg, "  Вечерний камин  ")
        assertEquals("Вечерний камин", created.name)
        assertEquals(2, created.tracks.size)

        val exportedJson = LibraryData.exportJson(withPl)
        assertTrue(exportedJson.contains("\"Format\": \"LofiFireplace.Favorites\""))
        assertTrue(exportedJson.contains("\"Version\": 2"))
        assertTrue(exportedJson.contains("\"LocalPlaylists\""))

        // Import into clean profile
        val (restored, res1) = LibraryData.importJson(exportedJson, AppSettings())
        assertEquals(2, res1.addedTracks)
        assertEquals(1, res1.addedPlaylists)
        assertEquals(1, res1.addedLocalPlaylists)
        assertEquals(1, res1.addedThemes)
        assertEquals(1, restored.localPlaylists.size)
        assertEquals(2, restored.localPlaylists.first().tracks.size)

        // Repeated import is idempotent
        val (_, res2) = LibraryData.importJson(exportedJson, restored)
        assertEquals(0, res2.added)
        assertEquals(5, res2.skipped)

        // Legacy v1 desktop backup still imports cleanly
        val v1Json = """
            {
              "Format": "LofiFireplace.Favorites",
              "Version": 1,
              "Tracks": [{"Title": "Old Track", "Url": "https://youtu.be/legacy1"}],
              "Playlists": []
            }
        """.trimIndent()
        val (fromV1, resV1) = LibraryData.importJson(v1Json, AppSettings())
        assertEquals(1, resV1.addedTracks)
        assertEquals("Old Track", fromV1.favoriteTracks.first().title)
    }

    @Test
    fun appLogMasksGoogleVideoParams() {
        val masked = AppLog.sanitize(
            "Error opening https://rr2---sn.googlevideo.com/videoplayback?ip=1.2.3.4&sig=SECRET"
        )
        assertEquals("Error opening https://googlevideo.com/[параметры скрыты]", masked)
    }

    @Test
    fun youtubeChunkedDataSourceParsesClenAndBuildsRangeUrl() {
        val sample = "https://rr1---sn.googlevideo.com/videoplayback?expire=999&clen=12345678&itag=140&range=0-100&rn=9"
        assertTrue(com.lofifireplace.mobile.service.YoutubeChunkedDataSource.isYoutubeProgressiveAudio(sample))
        assertEquals(12345678L, com.lofifireplace.mobile.service.YoutubeChunkedDataSource.extractContentLength(sample))

        val chunkUrl = com.lofifireplace.mobile.service.YoutubeChunkedDataSource.buildRangeUrl(sample, 0L, 524287L, 0)
        assertTrue(chunkUrl.contains("range=0-524287"))
        assertTrue(chunkUrl.contains("rn=0"))
        assertFalse(chunkUrl.contains("range=0-100"))
        assertFalse(chunkUrl.contains("rn=9"))

        val hls = "https://manifest.googlevideo.com/api/manifest/hls_playlist/index.m3u8"
        assertFalse(com.lofifireplace.mobile.service.YoutubeChunkedDataSource.isYoutubeProgressiveAudio(hls))
    }
}
