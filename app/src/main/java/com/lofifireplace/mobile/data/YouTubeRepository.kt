package com.lofifireplace.mobile.data

import com.lofifireplace.mobile.model.ExtractedAudio
import com.lofifireplace.mobile.model.FavoriteTrack
import com.lofifireplace.mobile.model.VideoResult
import com.lofifireplace.mobile.service.YoutubeChunkedDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import kotlin.random.Random

/**
 * Работа с YouTube на устройстве через NewPipeExtractor:
 * поиск треков по темам, загрузка плейлистов и извлечение прямого аудиопотока.
 */
class YouTubeRepository {
    private val searchCache = mutableMapOf<String, MutableList<VideoResult>>()
    private val playlistCache = mutableMapOf<String, List<FavoriteTrack>>()

    @Synchronized
    fun clearSearchCache() {
        searchCache.clear()
    }

    /** Возвращает случайный трек по запросам активной темы с кэшированием выдачи. */
    suspend fun pickRandomByQueries(
        cacheKey: String,
        queries: List<String>,
        avoidUrl: String? = null,
    ): VideoResult = withContext(Dispatchers.IO) {
        val pool = synchronized(this@YouTubeRepository) { searchCache[cacheKey] }
        if (pool != null && pool.isNotEmpty()) {
            return@withContext pickFromPool(pool, avoidUrl)
        }

        val queryList = queries.shuffled()
        var lastError: Throwable? = null
        for (query in queryList.take(3)) {
            try {
                AppLog.log("Поиск YouTube: \"$query\"")
                val info = SearchInfo.getInfo(
                    ServiceList.YouTube,
                    ServiceList.YouTube.searchQHFactory.fromQuery(query),
                )
                val items = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filter { item ->
                        MediaLinks.isValid(item.url) &&
                            (item.streamType == StreamType.LIVE_STREAM ||
                                item.streamType == StreamType.AUDIO_LIVE_STREAM ||
                                item.duration < 0 ||
                                item.duration >= 90)
                    }
                    .map { item ->
                        VideoResult(
                            title = cleanTitle(item.name, item.url),
                            url = item.url,
                            isLive = item.streamType == StreamType.LIVE_STREAM ||
                                item.streamType == StreamType.AUDIO_LIVE_STREAM,
                            durationSeconds = item.duration,
                        )
                    }
                    .distinctBy { it.url }

                if (items.isNotEmpty()) {
                    val mutablePool = items.toMutableList()
                    synchronized(this@YouTubeRepository) {
                        searchCache[cacheKey] = mutablePool
                    }
                    AppLog.log("Найдено треков по теме: ${items.size}")
                    return@withContext pickFromPool(mutablePool, avoidUrl)
                }
            } catch (ex: Throwable) {
                lastError = ex
                AppLog.logError("YouTubeSearch($query)", ex)
            }
        }
        throw IllegalStateException(
            lastError?.message ?: "YouTube не вернул треки по этой теме.",
            lastError,
        )
    }

    private fun pickFromPool(pool: MutableList<VideoResult>, avoidUrl: String?): VideoResult {
        val candidates = if (avoidUrl != null && pool.size > 1) {
            pool.filter { it.url != avoidUrl }.ifEmpty { pool }
        } else {
            pool
        }
        val picked = candidates[Random.nextInt(candidates.size)]
        pool.remove(picked)
        return picked
    }

    /**
     * Извлекает прямой аудиопоток YouTube:
     * - в обычном режиме предпочитает аппаратно декодируемый M4A/AAC (>= 96 кбит/с), чтобы не нагружать CPU в фоне,
     *   либо самый качественный доступный аудиопоток;
     * - при экономии трафика выбирает минимальный поток >= 40 кбит/с.
     */
    suspend fun extractAudio(videoUrl: String, lowTraffic: Boolean): ExtractedAudio =
        withContext(Dispatchers.IO) {
            AppLog.log("Извлечение аудиопотока: $videoUrl (lowTraffic=$lowTraffic)")
            val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            val title = cleanTitle(info.name, videoUrl)
            val isLive = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM

            if (isLive) {
                val hls = info.hlsUrl.orEmpty()
                if (hls.isNotBlank()) {
                    AppLog.log("Выбран live HLS поток для: $title")
                    return@withContext ExtractedAudio(
                        title = title,
                        pageUrl = info.url ?: videoUrl,
                        streamUrl = hls,
                        isLive = true,
                        isHls = true,
                        durationSeconds = -1L,
                        bitrateKbps = 0,
                    )
                }
            }

            val audioStreams = info.audioStreams
                .filter { !it.content.isNullOrBlank() }

            val chosen: AudioStream? = if (audioStreams.isNotEmpty()) {
                if (lowTraffic) {
                    audioStreams
                        .sortedBy { if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE }
                        .firstOrNull { it.averageBitrate >= 40 }
                        ?: audioStreams.minByOrNull {
                            if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE
                        }
                } else {
                    // Предпочитаем M4A (AAC) >= 96 кбит/с: аппаратный декодер DSP на Android даёт минимум нагрузки в фоне
                    val bestM4a = audioStreams
                        .filter {
                            val suffix = it.format?.suffix?.lowercase().orEmpty()
                            suffix == "m4a" && it.averageBitrate >= 96
                        }
                        .maxByOrNull { it.averageBitrate }
                    bestM4a ?: audioStreams.maxByOrNull { it.averageBitrate }
                }
            } else null

            if (chosen != null) {
                val clen = YoutubeChunkedDataSource.extractContentLength(chosen.content)
                val clenText = if (clen != null) {
                    String.format(", %.1f МБ, чанки=да", clen / (1024.0 * 1024.0))
                } else ", чанки=нет"
                AppLog.log(
                    "Выбран аудиопоток ${chosen.format?.suffix ?: "audio"} ~${chosen.averageBitrate} kbps$clenText"
                )
                return@withContext ExtractedAudio(
                    title = title,
                    pageUrl = info.url ?: videoUrl,
                    streamUrl = chosen.content,
                    isLive = isLive,
                    isHls = false,
                    durationSeconds = info.duration,
                    bitrateKbps = chosen.averageBitrate,
                )
            }

            val hlsFallback = info.hlsUrl.orEmpty()
            if (hlsFallback.isNotBlank()) {
                return@withContext ExtractedAudio(
                    title = title,
                    pageUrl = info.url ?: videoUrl,
                    streamUrl = hlsFallback,
                    isLive = isLive,
                    isHls = true,
                    durationSeconds = info.duration,
                    bitrateKbps = 0,
                )
            }

            val progFallback = info.videoStreams.firstOrNull { !it.content.isNullOrBlank() }
                ?: throw IllegalStateException("Не удалось найти доступный аудиопоток для этого видео.")

            ExtractedAudio(
                title = title,
                pageUrl = info.url ?: videoUrl,
                streamUrl = progFallback.content,
                isLive = isLive,
                isHls = false,
                durationSeconds = info.duration,
                bitrateKbps = 0,
            )
        }

    /** Загружает треки из YouTube-плейлиста (с кэшированием в памяти и поддержкой пагинации). */
    suspend fun loadPlaylist(playlistUrl: String, forceRefresh: Boolean = false): List<FavoriteTrack> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                synchronized(this@YouTubeRepository) {
                    playlistCache[playlistUrl]?.let { return@withContext it }
                }
            }

            AppLog.log("Загрузка плейлиста: $playlistUrl")
            val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl)
            val tracks = mutableListOf<FavoriteTrack>()

            fun collect(items: List<StreamInfoItem>) {
                for (it in items) {
                    if (MediaLinks.isValid(it.url)) {
                        tracks.add(
                            FavoriteTrack(
                                title = cleanTitle(it.name, it.url),
                                url = it.url,
                            )
                        )
                    }
                }
            }

            collect(info.relatedItems)
            var nextPage = info.nextPage
            var pageCount = 0
            while (nextPage != null && tracks.size < 150 && pageCount < 3) {
                try {
                    val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, playlistUrl, nextPage)
                    collect(more.items)
                    nextPage = more.nextPage
                    pageCount++
                } catch (_: Throwable) {
                    break
                }
            }

            val unique = tracks.distinctBy { it.url }
            if (unique.isNotEmpty()) {
                synchronized(this@YouTubeRepository) {
                    playlistCache[playlistUrl] = unique
                }
            }
            AppLog.log("Загружено треков из плейлиста: ${unique.size}")
            unique
        }

    suspend fun fetchTitle(videoUrl: String): String = withContext(Dispatchers.IO) {
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            cleanTitle(info.name, videoUrl)
        } catch (_: Throwable) {
            videoUrl
        }
    }

    private fun cleanTitle(raw: String?, fallback: String): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        return trimmed
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
    }
}
