package com.lofifireplace.mobile.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.lofifireplace.mobile.LofiApp
import com.lofifireplace.mobile.MainActivity
import com.lofifireplace.mobile.R
import com.lofifireplace.mobile.data.AppLog
import com.lofifireplace.mobile.data.OkHttpDownloader
import com.lofifireplace.mobile.data.TimeFormat
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Фоновый аудио-сервис Media3 (Foreground Service mediaPlayback):
 * - использует YoutubeChunkedDataSource (анти-троттлинг чанками 512 КБ) + увеличенный аудиобуфер 60–120 сек;
 * - работает при выключенном экране (WakeLock + WifiLock);
 * - ведёт подробную диагностику буферизации, кодека, сети, аудиофокуса и underrun-ов в AppLog.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    // Телеметрия подвисаний/дозагрузок
    private var rebufferStartMs: Long = 0L
    private var hasRenderedFirstReady = false
    private var stallCount = 0

    override fun onCreate() {
        super.onCreate()
        try {
            val app = application as LofiApp

            // Отдельный OkHttpClient для потокового аудио с быстрыми таймаутами и автопереподключением
            val streamClient = app.downloader.client.newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()

            val okHttpFactory = OkHttpDataSource.Factory(streamClient)
                .setUserAgent(OkHttpDownloader.USER_AGENT)
            val chunkedFactory = YoutubeChunkedDataSource.Factory(okHttpFactory)
            val mediaSourceFactory = DefaultMediaSourceFactory(this)
                .setDataSourceFactory(chunkedFactory)

            // Аудио-буфер: держим 60–120 сек вперёд (~1–2 МБ ОЗУ) и 15 сек назад (мгновенный -10с)
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 60_000,
                    /* maxBufferMs = */ 120_000,
                    /* bufferForPlaybackMs = */ 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ 2_500,
                )
                .setBackBuffer(15_000, /* retainBackBufferFromKeyframe = */ false)
                .build()

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()

            val playerBuilder = ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
                .setHandleAudioBecomingNoisy(true)
            try {
                playerBuilder.setWakeMode(C.WAKE_MODE_NETWORK)
            } catch (t: Throwable) {
                AppLog.logError("PlaybackService.wakeMode", t)
            }

            val player = playerBuilder.build()
            player.addAnalyticsListener(buildDiagnosticListener(player))
            exoPlayer = player

            val sessionPlayer = object : ForwardingPlayer(player) {
                override fun getAvailableCommands(): Player.Commands {
                    return super.getAvailableCommands().buildUpon()
                        .add(COMMAND_SEEK_TO_NEXT)
                        .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(COMMAND_SEEK_TO_PREVIOUS)
                        .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .build()
                }

                override fun isCommandAvailable(command: Int): Boolean {
                    return when (command) {
                        COMMAND_SEEK_TO_NEXT,
                        COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        COMMAND_SEEK_TO_PREVIOUS,
                        COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                        else -> super.isCommandAvailable(command)
                    }
                }

                override fun hasNextMediaItem(): Boolean = true
                override fun hasPreviousMediaItem(): Boolean = true

                override fun seekToNext() {
                    app.playerController.playNext()
                }

                override fun seekToNextMediaItem() {
                    app.playerController.playNext()
                }

                override fun seekToPrevious() {
                    app.playerController.playPrevious()
                }

                override fun seekToPreviousMediaItem() {
                    app.playerController.playPrevious()
                }
            }

            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val sessionActivity = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            mediaSession = MediaSession.Builder(this, sessionPlayer)
                .setSessionActivity(sessionActivity)
                .build()

            val notificationProvider = DefaultMediaNotificationProvider.Builder(this).build()
            notificationProvider.setSmallIcon(R.drawable.ic_stat_fireplace)
            setMediaNotificationProvider(notificationProvider)

            AppLog.log(
                "Фоновый PlaybackService создан (буфер 60–120с, сеть: ${networkLabel()}, фон: ${batteryLabel()})"
            )
        } catch (t: Throwable) {
            AppLog.logError("PlaybackService.onCreate", t)
            throw t
        }
    }

    /** Подробная диагностика: по логу сразу видно, виновата сеть, YouTube CDN, CPU/кодек или AudioFocus. */
    private fun buildDiagnosticListener(player: ExoPlayer): AnalyticsListener =
        object : AnalyticsListener {
            override fun onMediaItemTransition(
                eventTime: AnalyticsListener.EventTime,
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int,
            ) {
                hasRenderedFirstReady = false
                rebufferStartMs = 0L
                stallCount = 0
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                val fmt = player.audioFormat
                val info = if (fmt != null) {
                    "${fmt.sampleMimeType ?: "audio"}, ${fmt.sampleRate} Гц, ${fmt.channelCount} кан."
                } else ""
                AppLog.log("[Кодек] $decoderName ($info)")
            }

            override fun onPlaybackStateChanged(
                eventTime: AnalyticsListener.EventTime,
                state: Int,
            ) {
                val bufferedSec = (player.totalBufferedDuration.coerceAtLeast(0L)) / 1000.0
                when (state) {
                    Player.STATE_BUFFERING -> {
                        if (hasRenderedFirstReady) {
                            stallCount++
                            rebufferStartMs = SystemClock.elapsedRealtime()
                            AppLog.log(
                                String.format(
                                    "[Буфер] Подвисание #%d на %s (в буфере: %.1fс, сеть: %s, экран/фон: %s)",
                                    stallCount,
                                    TimeFormat.formatMs(player.currentPosition),
                                    bufferedSec,
                                    networkLabel(),
                                    batteryLabel(),
                                )
                            )
                        }
                    }
                    Player.STATE_READY -> {
                        if (!hasRenderedFirstReady) {
                            hasRenderedFirstReady = true
                            AppLog.log(
                                String.format(
                                    "[Буфер] Старт воспроизведения (в буфере: %.1fс, сеть: %s)",
                                    bufferedSec,
                                    networkLabel(),
                                )
                            )
                        } else if (rebufferStartMs > 0L) {
                            val durSec = (SystemClock.elapsedRealtime() - rebufferStartMs) / 1000.0
                            rebufferStartMs = 0L
                            AppLog.log(
                                String.format(
                                    "[Буфер] Восстановлено за %.1fс (в буфере: %.1fс)",
                                    durSec,
                                    bufferedSec,
                                )
                            )
                        }
                    }
                }
            }

            override fun onAudioUnderrun(
                eventTime: AnalyticsListener.EventTime,
                bufferSize: Int,
                bufferSizeMs: Long,
                elapsedSinceLastFeedMs: Long,
            ) {
                AppLog.log(
                    "[Аудио] Нехватка аудио-буфера (underrun ${elapsedSinceLastFeedMs} мс, буфер ${bufferSizeMs} мс) — нехватка CPU/энергосбережение"
                )
            }

            override fun onAudioSinkError(
                eventTime: AnalyticsListener.EventTime,
                audioSinkError: Exception,
            ) {
                AppLog.logError("AudioSink", audioSinkError)
            }

            override fun onAudioCodecError(
                eventTime: AnalyticsListener.EventTime,
                audioCodecError: Exception,
            ) {
                AppLog.logError("AudioCodec", audioCodecError)
            }

            override fun onLoadError(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData,
                error: IOException,
                wasCanceled: Boolean,
            ) {
                if (!wasCanceled) {
                    val cause = error.cause?.let { "${it.javaClass.simpleName}: ${it.message}" }
                        ?: "${error.javaClass.simpleName}: ${error.message}"
                    AppLog.log("[Загрузка] Сбой сети (${networkLabel()}): $cause")
                }
            }

            override fun onPlaybackSuppressionReasonChanged(
                eventTime: AnalyticsListener.EventTime,
                playbackSuppressionReason: Int,
            ) {
                if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                    val reasonText = when (playbackSuppressionReason) {
                        Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS ->
                            "временная потеря аудиофокуса"
                        else -> "код $playbackSuppressionReason"
                    }
                    AppLog.log("[Фокус] Приостановлено системой: $reasonText")
                }
            }
        }

    private fun networkLabel(): String {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "неизвестно"
            val net = cm.activeNetwork ?: return "нет сети"
            val caps = cm.getNetworkCapabilities(net) ?: return "нет сети"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Мобильная"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Другая"
            }
        } catch (_: Throwable) {
            "неизвестно"
        }
    }

    private fun batteryLabel(): String {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return "?"
            if (pm.isIgnoringBatteryOptimizations(packageName)) "без ограничений" else "ограничен"
        } catch (_: Throwable) {
            "?"
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.release()
        exoPlayer = null
        AppLog.log("Фоновый PlaybackService остановлен")
        super.onDestroy()
    }
}
