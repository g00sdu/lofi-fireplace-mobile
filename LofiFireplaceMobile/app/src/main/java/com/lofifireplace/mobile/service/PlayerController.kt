package com.lofifireplace.mobile.service

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lofifireplace.mobile.R
import com.lofifireplace.mobile.data.AppLog
import com.lofifireplace.mobile.data.FavoriteRound
import com.lofifireplace.mobile.data.LibraryData
import com.lofifireplace.mobile.data.MediaLinks
import com.lofifireplace.mobile.data.SearchThemeStore
import com.lofifireplace.mobile.data.SettingsRepository
import com.lofifireplace.mobile.data.TimeFormat
import com.lofifireplace.mobile.data.YouTubeRepository
import com.lofifireplace.mobile.model.AppSettings
import com.lofifireplace.mobile.model.FavoriteTrack
import com.lofifireplace.mobile.model.LocalPlaylist
import com.lofifireplace.mobile.model.PlayerUiState
import com.lofifireplace.mobile.model.VideoResult
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlin.random.Random

/**
 * Центральный контроллер плеера: связывает Media3 MediaController, режимы воспроизведения,
 * очередь (последовательную и случайную), избранное, локальные плейлисты и таймер сна.
 */
class PlayerController(
    private val appContext: Context,
    private val settingsRepo: SettingsRepository,
    private val youtubeRepo: YouTubeRepository,
) {
    private val _uiState = MutableStateFlow(PlayerUiState(settings = settingsRepo.load()))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        AppLog.logError("PlayerController", throwable)
        _uiState.update {
            it.copy(
                isLoading = false,
                statusText = "Ошибка: ${throwable.message?.take(60) ?: throwable.javaClass.simpleName}",
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + exceptionHandler)
    private val playMutex = Mutex()

    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepJob: Job? = null

    private val history = mutableListOf<VideoResult>()
    private var historyIndex = -1
    private val favoritesRound = FavoriteRound()
    private val queueRound = FavoriteRound()

    // Текущий трек очереди и индекс следующего трека (для точного ▶ и Назад/Дальше)
    private var currentQueueTrack: FavoriteTrack? = null
    private var queueSeqIndex = 0

    // Активный плейлист (URL или локальный)
    private var activePlaylistTracks: List<FavoriteTrack> = emptyList()
    private var activePlaylistIndex = 0
    private var activePlaylistUrl: String? = null
    private var activeLocalPlaylistId: String? = null

    private var consecutiveErrors = 0
    private var suppressEnded = false

    private val artworkUri: Uri = Uri.parse(
        "android.resource://${appContext.packageName}/${R.drawable.ic_fireplace_art}"
    )

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val ctrl = mediaController
            _uiState.update { state ->
                val loading = ctrl?.playbackState == Player.STATE_BUFFERING
                val paused = !isPlaying && !loading && state.trackUrl.isNotBlank() &&
                    ctrl?.playbackState == Player.STATE_READY
                state.copy(
                    isPlaying = isPlaying,
                    isPaused = paused,
                    isLoading = loading,
                    statusText = when {
                        loading -> "Буферизация…"
                        isPlaying -> "Играет"
                        paused -> "Пауза"
                        else -> state.statusText
                    },
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = mediaController ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _uiState.update { it.copy(isLoading = true, statusText = "Буферизация…") }
                }
                Player.STATE_READY -> {
                    consecutiveErrors = 0
                    val dur = ctrl.duration.takeIf { it > 0L } ?: 0L
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            durationMs = if (it.isLive) 0L else dur,
                            statusText = if (ctrl.isPlaying) "Играет" else "Пауза",
                        )
                    }
                }
                Player.STATE_ENDED -> {
                    if (suppressEnded) return
                    val s = _uiState.value.settings
                    if (s.loopVideo) {
                        ctrl.seekTo(0L)
                        ctrl.play()
                    } else {
                        handleNaturalEnd()
                    }
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            AppLog.log("Ошибка ExoPlayer: ${error.errorCodeName} (${error.message})")
            consecutiveErrors++
            if (consecutiveErrors <= 2 && _uiState.value.trackUrl.isNotBlank()) {
                _uiState.update { it.copy(statusText = "Переподключение…", isLoading = true) }
                val current = VideoResult(_uiState.value.trackTitle, _uiState.value.trackUrl)
                scope.launch { startTrack(current, recordHistory = false) }
            } else if (consecutiveErrors <= 4) {
                _uiState.update { it.copy(statusText = "Ошибка потока — следующий трек…") }
                playNext()
            } else {
                consecutiveErrors = 0
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isPaused = false,
                        isLoading = false,
                        statusText = "Не удалось воспроизвести поток",
                    )
                }
            }
        }
    }

    init {
        startProgressTicker()
    }

    private suspend fun ensureController(): MediaController {
        mediaController?.let { if (it.isConnected) return it }
        AppLog.log("Подключение к PlaybackService…")
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val controller = withTimeout(12_000L) {
            MediaController.Builder(appContext, token).buildAsync().await()
        }
        controller.addListener(playerListener)
        controller.volume = (_uiState.value.settings.volume / 100f).coerceIn(0f, 1f)
        mediaController = controller
        AppLog.log("MediaController подключён")
        return controller
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null && ctrl.isConnected && _uiState.value.trackUrl.isNotBlank()) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                    _uiState.update { state ->
                        if (state.positionMs == pos && state.durationMs == dur) state
                        else state.copy(positionMs = pos, durationMs = if (state.isLive) 0L else dur)
                    }
                }
                delay(1000L)
            }
        }
    }

    // ---------- Управление воспроизведением ----------

    fun togglePlayPause() {
        scope.launch {
            try {
                if (_uiState.value.trackUrl.isBlank()) {
                    playNext()
                    return@launch
                }
                val ctrl = ensureController()
                if (ctrl.playbackState == Player.STATE_IDLE) {
                    playNext()
                } else if (ctrl.isPlaying) {
                    ctrl.pause()
                } else {
                    ctrl.play()
                }
            } catch (t: Throwable) {
                AppLog.logError("togglePlayPause", t)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusText = "Ошибка запуска: ${t.message?.take(55) ?: t.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    fun restartCurrent() {
        scope.launch {
            val ctrl = mediaController ?: return@launch
            if (_uiState.value.trackUrl.isBlank()) return@launch
            ctrl.seekTo(0L)
            ctrl.play()
        }
    }

    fun seekAbsolute(ms: Long) {
        scope.launch {
            val ctrl = mediaController ?: return@launch
            if (_uiState.value.isLive) return@launch
            val clamped = TimeFormat.clampSeekMs(ms, _uiState.value.durationMs)
            ctrl.seekTo(clamped)
            _uiState.update { it.copy(positionMs = clamped) }
        }
    }

    fun seekRelative(deltaSeconds: Int) {
        scope.launch {
            val ctrl = mediaController ?: return@launch
            if (_uiState.value.isLive) return@launch
            val target = ctrl.currentPosition + deltaSeconds * 1000L
            val clamped = TimeFormat.clampSeekMs(target, _uiState.value.durationMs)
            ctrl.seekTo(clamped)
            _uiState.update { it.copy(positionMs = clamped) }
        }
    }

    fun setVolume(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        updateSettings { it.copy(volume = clamped) }
        mediaController?.volume = clamped / 100f
    }

    fun setPlaybackMode(mode: String, autoStart: Boolean = true) {
        val prev = _uiState.value.settings.playbackMode
        if (prev == mode) return

        val wasQueue = prev == "queue" || prev == "queue_random"
        val nowQueue = mode == "queue" || mode == "queue_random"
        if (!wasQueue && nowQueue) {
            queueRound.reset()
            currentQueueTrack = null
            queueSeqIndex = 0
        }
        if (prev.startsWith("favorites") != mode.startsWith("favorites")) {
            favoritesRound.reset()
        }

        updateSettings { it.copy(playbackMode = mode) }
        if (autoStart) {
            playNext()
        }
    }

    fun playNext() {
        scope.launch {
            playMutex.withLock {
                playNextLocked()
            }
        }
    }

    fun playPrevious() {
        scope.launch {
            playMutex.withLock {
                try {
                    val s = _uiState.value.settings
                    when (s.playbackMode) {
                        "queue" -> {
                            if (s.queue.isEmpty()) {
                                setIdleStatus("Очередь пуста — добавьте ссылку")
                                return@withLock
                            }
                            val curIdx = currentQueueIndexOf(s.queue)
                            val prevIdx = when {
                                curIdx > 0 -> curIdx - 1
                                curIdx == 0 && s.repeatQueue -> s.queue.lastIndex
                                curIdx < 0 -> (queueSeqIndex - 2).coerceAtLeast(0)
                                else -> {
                                    _uiState.update { it.copy(statusText = "Это первый трек очереди") }
                                    return@withLock
                                }
                            }
                            val track = s.queue[prevIdx]
                            currentQueueTrack = track
                            queueSeqIndex = prevIdx + 1
                            queueRound.markPlayed(track)
                            startTrack(VideoResult(track.title, track.url), recordHistory = false)
                        }
                        "queue_random" -> {
                            val pick = queueRound.take(
                                items = s.queue,
                                random = true,
                                repeat = true,
                                avoid = currentQueueTrack,
                            )
                            if (pick == null) {
                                setIdleStatus("Очередь пуста — добавьте ссылку")
                                return@withLock
                            }
                            currentQueueTrack = pick
                            queueSeqIndex = s.queue.indexOf(pick) + 1
                            startTrack(VideoResult(pick.title, pick.url), recordHistory = false)
                        }
                        else -> {
                            if (historyIndex > 0) {
                                historyIndex--
                                startTrack(history[historyIndex], recordHistory = false)
                            } else {
                                _uiState.update { it.copy(statusText = "Нет предыдущего трека в истории") }
                            }
                        }
                    }
                } catch (t: Throwable) {
                    AppLog.logError("playPrevious", t)
                    _uiState.update { it.copy(isLoading = false, statusText = "Ошибка: ${t.message?.take(55)}") }
                }
            }
        }
    }

    private fun handleNaturalEnd() {
        scope.launch {
            playMutex.withLock {
                val s = _uiState.value.settings
                when (s.playbackMode) {
                    "queue" -> {
                        val cur = currentQueueIndexOf(s.queue)
                        val nextIdx = if (cur >= 0) cur + 1 else queueSeqIndex
                        if (nextIdx >= s.queue.size && !s.repeatQueue) {
                            setIdleStatus("Очередь закончилась")
                            return@withLock
                        }
                    }
                    "queue_random" -> {
                        if (!queueRound.hasUnplayed(s.queue) && !s.repeatQueue) {
                            setIdleStatus("Очередь закончилась")
                            return@withLock
                        }
                    }
                    "favorites_random", "favorites_sequential" -> {
                        if (!favoritesRound.hasUnplayed(s.favoriteTracks) && !s.repeatFavorites) {
                            setIdleStatus("Избранное закончилось")
                            return@withLock
                        }
                    }
                }
                playNextLocked()
            }
        }
    }

    private suspend fun playNextLocked() {
        val s = _uiState.value.settings
        try {
            val nextVideo: VideoResult = when (s.playbackMode) {
                "queue" -> {
                    if (s.queue.isEmpty()) {
                        setIdleStatus("Очередь пуста — добавьте ссылку")
                        return
                    }
                    val cur = currentQueueIndexOf(s.queue)
                    var nextIdx = if (cur >= 0) cur + 1 else queueSeqIndex
                    if (nextIdx >= s.queue.size) {
                        if (s.repeatQueue) nextIdx = 0
                        else {
                            setIdleStatus("Очередь закончилась")
                            return
                        }
                    }
                    val track = s.queue[nextIdx]
                    currentQueueTrack = track
                    queueSeqIndex = nextIdx + 1
                    queueRound.markPlayed(track)
                    VideoResult(track.title, track.url)
                }

                "queue_random" -> {
                    if (s.queue.isEmpty()) {
                        setIdleStatus("Очередь пуста — добавьте ссылку")
                        return
                    }
                    val pick = queueRound.take(
                        items = s.queue,
                        random = true,
                        repeat = s.repeatQueue,
                        avoid = currentQueueTrack,
                    )
                    if (pick == null) {
                        setIdleStatus("Очередь закончилась")
                        return
                    }
                    currentQueueTrack = pick
                    queueSeqIndex = s.queue.indexOf(pick) + 1
                    VideoResult(pick.title, pick.url)
                }

                "favorites_random", "favorites_sequential" -> {
                    if (s.favoriteTracks.isEmpty()) {
                        setIdleStatus("В избранном нет треков")
                        return
                    }
                    val pick = favoritesRound.take(
                        items = s.favoriteTracks,
                        random = s.playbackMode == "favorites_random",
                        repeat = s.repeatFavorites,
                        avoid = s.favoriteTracks.firstOrNull { it.url == _uiState.value.trackUrl },
                    )
                    if (pick == null) {
                        setIdleStatus("Избранное закончилось")
                        return
                    }
                    VideoResult(pick.title, pick.url)
                }

                "playlist_random", "playlist_sequential" -> {
                    val tracks = resolvePlaylistTracks(s)
                    if (tracks.isEmpty()) {
                        setIdleStatus("Нет сохранённых плейлистов")
                        return
                    }
                    val pick = if (s.playbackMode == "playlist_random") {
                        val avoidUrl = _uiState.value.trackUrl
                        val pool = if (tracks.size > 1) {
                            tracks.filter { it.url != avoidUrl }.ifEmpty { tracks }
                        } else tracks
                        pool[Random.nextInt(pool.size)]
                    } else {
                        if (activePlaylistIndex >= tracks.size) activePlaylistIndex = 0
                        tracks[activePlaylistIndex++]
                    }
                    VideoResult(pick.title, pick.url)
                }

                else -> {
                    _uiState.update { it.copy(isLoading = true, statusText = "Поиск трека по теме…") }
                    val theme = SearchThemeStore.getActive(s)
                    val queries = SearchThemeStore.getActiveQueries(s)
                    youtubeRepo.pickRandomByQueries(
                        cacheKey = "${theme.id}:${theme.queries}",
                        queries = queries,
                        avoidUrl = _uiState.value.trackUrl.ifBlank { null },
                    )
                }
            }

            startTrack(nextVideo, recordHistory = !s.playbackMode.startsWith("queue"))
        } catch (ex: Throwable) {
            AppLog.logError("playNextLocked", ex)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statusText = "Ошибка: ${ex.message?.take(60) ?: ex.javaClass.simpleName}",
                )
            }
        }
    }

    private suspend fun resolvePlaylistTracks(s: AppSettings): List<FavoriteTrack> {
        if (activePlaylistTracks.isNotEmpty()) return activePlaylistTracks

        val totalLocal = s.localPlaylists.size
        val totalUrl = s.favoritePlaylists.size
        if (totalLocal + totalUrl == 0) return emptyList()

        val pickIdx = Random.nextInt(totalLocal + totalUrl)
        return if (pickIdx < totalLocal) {
            val local = s.localPlaylists[pickIdx]
            activeLocalPlaylistId = local.id
            activePlaylistUrl = null
            activePlaylistTracks = local.tracks
            activePlaylistIndex = 0
            _uiState.update { it.copy(activePlaylistLabel = local.name) }
            local.tracks
        } else {
            val url = s.favoritePlaylists[pickIdx - totalLocal]
            _uiState.update { it.copy(isLoading = true, statusText = "Загрузка плейлиста…") }
            val loaded = youtubeRepo.loadPlaylist(url)
            activePlaylistUrl = url
            activeLocalPlaylistId = null
            activePlaylistTracks = loaded
            activePlaylistIndex = 0
            _uiState.update { it.copy(activePlaylistLabel = "YouTube-плейлист") }
            loaded
        }
    }

    private suspend fun startTrack(video: VideoResult, recordHistory: Boolean) {
        _uiState.update {
            it.copy(
                trackTitle = video.title,
                trackUrl = video.url,
                isLoading = true,
                statusText = "Загрузка аудиопотока…",
                positionMs = 0L,
                durationMs = 0L,
                currentQueueIndex = currentQueueIndexOf(it.settings.queue),
            )
        }

        val lowTraffic = _uiState.value.settings.audioQuality == "low"
        val extracted = try {
            youtubeRepo.extractAudio(video.url, lowTraffic)
        } catch (ex: Throwable) {
            AppLog.logError("extractAudio", ex)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statusText = "Не удалось получить аудио: ${ex.message?.take(50) ?: ex.javaClass.simpleName}",
                )
            }
            return
        }

        val resolvedVideo = VideoResult(
            title = extracted.title,
            url = extracted.pageUrl,
            isLive = extracted.isLive,
            durationSeconds = extracted.durationSeconds,
        )
        if (recordHistory) {
            if (historyIndex < history.lastIndex) {
                history.subList(historyIndex + 1, history.size).clear()
            }
            history.add(resolvedVideo)
            if (history.size > 80) history.removeAt(0)
            historyIndex = history.lastIndex
        }

        val ctrl = try {
            ensureController()
        } catch (t: Throwable) {
            AppLog.logError("ensureController", t)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statusText = "Не удалось подключить фоновый сервис",
                )
            }
            return
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(extracted.title)
            .setArtist(modeFriendlyName(_uiState.value.settings.playbackMode))
            .setArtworkUri(artworkUri)
            .build()

        val itemBuilder = MediaItem.Builder()
            .setUri(extracted.streamUrl)
            .setMediaMetadata(metadata)
        if (extracted.isHls) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        suppressEnded = true
        try {
            ctrl.setMediaItem(itemBuilder.build())
            ctrl.prepare()
            ctrl.volume = (_uiState.value.settings.volume / 100f).coerceIn(0f, 1f)
            ctrl.play()
        } finally {
            suppressEnded = false
        }

        _uiState.update {
            it.copy(
                trackTitle = extracted.title,
                trackUrl = extracted.pageUrl,
                isLive = extracted.isLive,
                durationMs = if (extracted.durationSeconds > 0) extracted.durationSeconds * 1000L else 0L,
                currentQueueIndex = currentQueueIndexOf(it.settings.queue),
            )
        }
        AppLog.log("Воспроизведение: ${extracted.title}")
    }

    private fun setIdleStatus(text: String) {
        mediaController?.pause()
        _uiState.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                isLoading = false,
                statusText = text,
            )
        }
    }

    private fun currentQueueIndexOf(queue: List<FavoriteTrack>): Int {
        val active = currentQueueTrack ?: return -1
        return queue.indexOfFirst { it === active || it == active }
    }

    // ---------- Прямой запуск треков, плейлистов и ссылок ----------

    fun playFavoriteTrack(track: FavoriteTrack) {
        scope.launch {
            playMutex.withLock {
                favoritesRound.markPlayed(track)
                startTrack(VideoResult(track.title, track.url), recordHistory = true)
            }
        }
    }

    fun playQueueAt(index: Int) {
        scope.launch {
            playMutex.withLock {
                val q = _uiState.value.settings.queue
                if (index !in q.indices) return@withLock
                val track = q[index]
                currentQueueTrack = track
                queueSeqIndex = index + 1
                queueRound.markPlayed(track)
                if (!_uiState.value.settings.playbackMode.startsWith("queue")) {
                    updateSettings { it.copy(playbackMode = "queue") }
                }
                startTrack(VideoResult(track.title, track.url), recordHistory = false)
            }
        }
    }

    fun playLocalPlaylist(playlist: LocalPlaylist) {
        if (playlist.tracks.isEmpty()) return
        scope.launch {
            playMutex.withLock {
                activeLocalPlaylistId = playlist.id
                activePlaylistUrl = null
                activePlaylistTracks = playlist.tracks
                activePlaylistIndex = 0
                _uiState.update { it.copy(activePlaylistLabel = playlist.name) }
                val mode = _uiState.value.settings.playbackMode
                if (!mode.startsWith("playlist")) {
                    updateSettings { it.copy(playbackMode = "playlist_sequential") }
                }
                playNextLocked()
            }
        }
    }

    fun playUrlPlaylist(url: String) {
        scope.launch {
            playMutex.withLock {
                _uiState.update { it.copy(isLoading = true, statusText = "Загрузка плейлиста…") }
                try {
                    val loaded = youtubeRepo.loadPlaylist(url, forceRefresh = true)
                    if (loaded.isEmpty()) {
                        setIdleStatus("Плейлист пуст или недоступен")
                        return@withLock
                    }
                    activePlaylistUrl = url
                    activeLocalPlaylistId = null
                    activePlaylistTracks = loaded
                    activePlaylistIndex = 0
                    _uiState.update { it.copy(activePlaylistLabel = "YouTube-плейлист") }
                    val mode = _uiState.value.settings.playbackMode
                    if (!mode.startsWith("playlist")) {
                        updateSettings { it.copy(playbackMode = "playlist_sequential") }
                    }
                    playNextLocked()
                } catch (ex: Throwable) {
                    AppLog.logError("playUrlPlaylist", ex)
                    setIdleStatus("Ошибка загрузки плейлиста")
                }
            }
        }
    }

    fun playFromLink(rawInput: String, onMessage: (String) -> Unit = {}) {
        val url = MediaLinks.extractFirstUrl(rawInput) ?: rawInput.trim()
        if (!MediaLinks.isValid(url)) {
            onMessage("Нужна ссылка на YouTube (youtube.com или youtu.be)")
            return
        }
        scope.launch {
            if (MediaLinks.isPlaylistUrl(url)) {
                _uiState.update { it.copy(isLoading = true, statusText = "Загрузка плейлиста в очередь…") }
                try {
                    val tracks = youtubeRepo.loadPlaylist(url)
                    if (tracks.isEmpty()) {
                        setIdleStatus("Плейлист пуст")
                        onMessage("Плейлист не содержит треков")
                        return@launch
                    }
                    val startIndex = _uiState.value.settings.queue.size
                    updateSettings { it.copy(queue = it.queue + tracks, playbackMode = "queue") }
                    onMessage("В очередь добавлено треков: ${tracks.size}")
                    playQueueAt(startIndex)
                } catch (ex: Throwable) {
                    AppLog.logError("playFromLink", ex)
                    setIdleStatus("Не удалось загрузить плейлист")
                    onMessage("Ошибка: ${ex.message}")
                }
            } else {
                playMutex.withLock {
                    startTrack(VideoResult(url, url), recordHistory = true)
                }
            }
        }
    }

    fun addLinkToLibrary(rawInput: String, toFavorites: Boolean, onMessage: (String) -> Unit) {
        val url = MediaLinks.extractFirstUrl(rawInput) ?: rawInput.trim()
        if (!MediaLinks.isValid(url)) {
            onMessage("Введите корректную ссылку YouTube")
            return
        }
        scope.launch {
            if (MediaLinks.isPlaylistUrl(url)) {
                if (toFavorites) {
                    var added = false
                    updateSettings { s ->
                        if (url in s.favoritePlaylists) s
                        else {
                            added = true
                            s.copy(favoritePlaylists = s.favoritePlaylists + url)
                        }
                    }
                    onMessage(if (added) "Плейлист добавлен в избранное" else "Этот плейлист уже в избранном")
                } else {
                    try {
                        val tracks = youtubeRepo.loadPlaylist(url)
                        if (tracks.isEmpty()) {
                            onMessage("Плейлист пуст")
                        } else {
                            updateSettings { it.copy(queue = it.queue + tracks) }
                            onMessage("Добавлено в очередь: ${tracks.size}")
                        }
                    } catch (ex: Throwable) {
                        AppLog.logError("addLinkToLibrary", ex)
                        onMessage("Ошибка загрузки плейлиста: ${ex.message}")
                    }
                }
            } else {
                val title = youtubeRepo.fetchTitle(url)
                val track = FavoriteTrack(title = title, url = url)
                if (toFavorites) {
                    var added = false
                    updateSettings { s ->
                        if (s.favoriteTracks.any { it.url == url }) s
                        else {
                            added = true
                            s.copy(favoriteTracks = s.favoriteTracks + track)
                        }
                    }
                    onMessage(if (added) "Трек добавлен в избранное" else "Уже в избранном")
                } else {
                    updateSettings { it.copy(queue = it.queue + track) }
                    onMessage("Трек добавлен в очередь")
                }
            }
        }
    }

    // ---------- Мутации очереди, избранного, плейлистов и тем ----------

    fun toggleCurrentFavorite(): String {
        val url = _uiState.value.trackUrl
        val title = _uiState.value.trackTitle
        if (url.isBlank()) return "Сейчас ничего не играет"
        val exists = _uiState.value.settings.favoriteTracks.any { it.url == url }
        updateSettings { s ->
            if (exists) s.copy(favoriteTracks = s.favoriteTracks.filterNot { it.url == url })
            else s.copy(favoriteTracks = s.favoriteTracks + FavoriteTrack(title = title, url = url))
        }
        return if (exists) "Удалено из избранного" else "Добавлено в избранное"
    }

    fun removeQueueAt(index: Int) {
        updateSettings { s ->
            if (index !in s.queue.indices) return@updateSettings s
            val removed = s.queue[index]
            if (removed === currentQueueTrack || removed == currentQueueTrack) {
                currentQueueTrack = null
            }
            val next = s.queue.toMutableList().also { it.removeAt(index) }
            if (queueSeqIndex > next.size) queueSeqIndex = next.size
            s.copy(queue = next)
        }
        _uiState.update { it.copy(currentQueueIndex = currentQueueIndexOf(it.settings.queue)) }
    }

    fun moveQueueItem(index: Int, delta: Int) {
        updateSettings { s ->
            val target = index + delta
            if (index !in s.queue.indices || target !in s.queue.indices) return@updateSettings s
            val list = s.queue.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            val newActiveIdx = currentQueueTrack?.let { act -> list.indexOfFirst { it === act || it == act } } ?: -1
            if (newActiveIdx >= 0) queueSeqIndex = newActiveIdx + 1
            s.copy(queue = list)
        }
        _uiState.update { it.copy(currentQueueIndex = currentQueueIndexOf(it.settings.queue)) }
    }

    fun clearQueue() {
        currentQueueTrack = null
        queueSeqIndex = 0
        queueRound.reset()
        updateSettings { it.copy(queue = emptyList()) }
        _uiState.update { it.copy(currentQueueIndex = -1) }
    }

    fun copyTrackToQueue(track: FavoriteTrack) {
        updateSettings { it.copy(queue = it.queue + FavoriteTrack(track.title, track.url)) }
    }

    fun copyTrackToFavorites(track: FavoriteTrack): Boolean {
        var added = false
        updateSettings { s ->
            if (s.favoriteTracks.any { it.url == track.url }) s
            else {
                added = true
                s.copy(favoriteTracks = s.favoriteTracks + FavoriteTrack(track.title, track.url))
            }
        }
        return added
    }

    fun removeFavoriteTrack(track: FavoriteTrack) {
        updateSettings { s -> s.copy(favoriteTracks = s.favoriteTracks.filterNot { it.url == track.url }) }
    }

    fun renameFavoriteTrack(track: FavoriteTrack, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        updateSettings { s ->
            s.copy(
                favoriteTracks = s.favoriteTracks.map {
                    if (it.url == track.url) it.copy(title = clean) else it
                }
            )
        }
    }

    fun removeFavoritePlaylistUrl(url: String) {
        if (activePlaylistUrl == url) {
            activePlaylistUrl = null
            activePlaylistTracks = emptyList()
        }
        updateSettings { s -> s.copy(favoritePlaylists = s.favoritePlaylists.filterNot { it == url }) }
    }

    fun createLocalPlaylistFromFavorites(name: String): Result<LocalPlaylist> = runCatching {
        val (updated, created) = LibraryData.createLocalPlaylistFromFavorites(_uiState.value.settings, name)
        saveSettings(updated)
        created
    }

    fun renameLocalPlaylist(playlist: LocalPlaylist, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        updateSettings { s ->
            s.copy(
                localPlaylists = s.localPlaylists.map {
                    if (it.id == playlist.id) it.copy(name = clean) else it
                }
            )
        }
        if (activeLocalPlaylistId == playlist.id) {
            _uiState.update { it.copy(activePlaylistLabel = clean) }
        }
    }

    fun deleteLocalPlaylist(playlist: LocalPlaylist) {
        if (activeLocalPlaylistId == playlist.id) {
            activeLocalPlaylistId = null
            activePlaylistTracks = emptyList()
        }
        updateSettings { s -> s.copy(localPlaylists = s.localPlaylists.filterNot { it.id == playlist.id }) }
    }

    fun appendLocalPlaylistToQueue(playlist: LocalPlaylist) {
        val copies = playlist.tracks.map { FavoriteTrack(it.title, it.url) }
        updateSettings { s -> s.copy(queue = s.queue + copies) }
    }

    // ---------- Пресеты тем поиска ----------

    fun selectSearchTheme(themeId: String) {
        val updated = SearchThemeStore.select(_uiState.value.settings, themeId)
        youtubeRepo.clearSearchCache()
        saveSettings(updated)
    }

    fun addSearchTheme(name: String, queries: String): Result<Unit> = runCatching {
        val updated = SearchThemeStore.add(_uiState.value.settings, name, queries, activate = true)
        youtubeRepo.clearSearchCache()
        saveSettings(updated)
    }

    fun updateSearchTheme(themeId: String, name: String, queries: String): Result<Unit> = runCatching {
        val updated = SearchThemeStore.update(_uiState.value.settings, themeId, name, queries)
        youtubeRepo.clearSearchCache()
        saveSettings(updated)
    }

    fun deleteSearchTheme(themeId: String) {
        val updated = SearchThemeStore.delete(_uiState.value.settings, themeId)
        youtubeRepo.clearSearchCache()
        saveSettings(updated)
    }

    // ---------- Переключатели настроек и таймер сна ----------

    fun setLoopVideo(enabled: Boolean) = updateSettings { it.copy(loopVideo = enabled) }
    fun setLowTraffic(enabled: Boolean) = updateSettings { it.copy(audioQuality = if (enabled) "low" else "best") }
    fun setRepeatQueue(enabled: Boolean) = updateSettings { it.copy(repeatQueue = enabled) }
    fun setRepeatFavorites(enabled: Boolean) = updateSettings { it.copy(repeatFavorites = enabled) }
    fun setFavoriteViewPlaylists(playlists: Boolean) = updateSettings { it.copy(favoriteViewPlaylists = playlists) }

    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMinutes = null) }
            AppLog.log("Таймер сна отключён")
            return
        }
        AppLog.log("Таймер сна установлен на $minutes мин")
        _uiState.update { it.copy(sleepTimerRemainingMinutes = minutes) }
        sleepJob = scope.launch {
            var left = minutes
            while (left > 0 && isActive) {
                delay(60_000L)
                left--
                _uiState.update { it.copy(sleepTimerRemainingMinutes = left.takeIf { m -> m > 0 }) }
            }
            if (isActive) {
                mediaController?.pause()
                _uiState.update {
                    it.copy(
                        sleepTimerRemainingMinutes = null,
                        statusText = "Остановлено по таймеру сна",
                    )
                }
                AppLog.log("Воспроизведение остановлено по таймеру сна")
            }
        }
    }

    // ---------- Единый Экспорт / Импорт JSON v2 ----------

    fun exportBackupJson(): String = LibraryData.exportJson(_uiState.value.settings)

    fun importBackupJson(rawJson: String): Result<String> = runCatching {
        val (updated, result) = LibraryData.importJson(rawJson, _uiState.value.settings)
        youtubeRepo.clearSearchCache()
        saveSettings(updated)
        val msg = LibraryData.formatImportSummary(result)
        AppLog.log(msg)
        msg
    }

    fun resetAllData() {
        mediaController?.stop()
        sleepJob?.cancel()
        history.clear()
        historyIndex = -1
        favoritesRound.reset()
        queueRound.reset()
        currentQueueTrack = null
        queueSeqIndex = 0
        activePlaylistTracks = emptyList()
        activePlaylistUrl = null
        activeLocalPlaylistId = null
        youtubeRepo.clearSearchCache()
        val fresh = settingsRepo.normalize(AppSettings())
        settingsRepo.save(fresh)
        _uiState.value = PlayerUiState(settings = fresh)
        AppLog.log("Все настройки и библиотека сброшены")
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = settingsRepo.normalize(transform(_uiState.value.settings))
        saveSettings(updated)
    }

    private fun saveSettings(updated: AppSettings) {
        settingsRepo.save(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    companion object {
        fun modeFriendlyName(mode: String): String = when (mode) {
            "search_random" -> "Поиск по теме"
            "playlist_random" -> "Плейлисты (случайно)"
            "playlist_sequential" -> "Плейлисты (по порядку)"
            "favorites_random" -> "Избранное (случайно)"
            "favorites_sequential" -> "Избранное (по порядку)"
            "queue" -> "Очередь (по порядку)"
            "queue_random" -> "Очередь (случайно)"
            else -> "Поиск по теме"
        }
    }
}
