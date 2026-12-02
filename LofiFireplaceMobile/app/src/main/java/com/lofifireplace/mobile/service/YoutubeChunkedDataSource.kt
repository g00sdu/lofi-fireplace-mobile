package com.lofifireplace.mobile.service

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import com.lofifireplace.mobile.data.AppLog
import java.io.IOException
import kotlin.math.min

/**
 * Анти-троттлинг DataSource для прогрессивных аудиопотоков YouTube (googlevideo.com с clen=):
 * вместо одного открытого GET-запроса на весь многочасовой файл (который YouTube CDN
 * искусственно душит до 20–50 КБ/с), режет чтение на короткие запросы по 512 КБ
 * через параметр `&range=start-end` — точно так же, как официальный плеер YouTube и NewPipe.
 *
 * Потоки без `clen=` (например, live HLS .m3u8) проходят напрямую без изменений.
 */
@OptIn(UnstableApi::class)
class YoutubeChunkedDataSource(
    private val upstream: DataSource,
    private val chunkSizeBytes: Long = DEFAULT_CHUNK_SIZE,
) : DataSource {

    private var baseUrl: String? = null
    private var chunkedMode = false
    private var currentUri: Uri? = null
    private var position = 0L
    private var bytesRemaining = 0L
    private var chunkOpen = false
    private var chunkBytesRead = 0L
    private var chunkStartElapsedMs = 0L
    private var chunkIndex = 0
    private var openedTrackLogged = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        closeQuietly()
        val rawUrl = dataSpec.uri.toString()
        currentUri = dataSpec.uri

        val clen = extractContentLength(rawUrl)
        if (clen == null || clen <= 0L || !isYoutubeProgressiveAudio(rawUrl)) {
            chunkedMode = false
            return upstream.open(dataSpec)
        }

        chunkedMode = true
        baseUrl = rawUrl
        position = dataSpec.position.coerceAtLeast(0L)
        val avail = (clen - position).coerceAtLeast(0L)
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            min(dataSpec.length, avail)
        } else {
            avail
        }
        chunkIndex = 0
        openedTrackLogged = false

        if (position == 0L) {
            val sizeMb = clen / (1024.0 * 1024.0)
            AppLog.log(
                String.format(
                    "[Чанки] Включён анти-троттлинг (по %.0f КБ, файл %.1f МБ)",
                    chunkSizeBytes / 1024.0,
                    sizeMb,
                )
            )
        }
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!chunkedMode) return upstream.read(buffer, offset, length)
        if (length == 0) return 0
        if (bytesRemaining <= 0L) return C.RESULT_END_OF_INPUT

        while (bytesRemaining > 0L) {
            if (!chunkOpen) {
                openNextChunk()
            }
            val toRead = min(length.toLong(), bytesRemaining).toInt()
            val n = try {
                upstream.read(buffer, offset, toRead)
            } catch (io: IOException) {
                AppLog.log("[Сеть] Обрыв чтения чанка #$chunkIndex на ${position / 1024} КБ: ${describeError(io)}")
                closeQuietly()
                // Пробуем один раз переоткрыть текущий кусок с точной позиции
                openNextChunk()
                upstream.read(buffer, offset, toRead)
            }

            if (n == C.RESULT_END_OF_INPUT) {
                finishChunkStats()
                closeQuietly()
                continue
            }

            position += n
            bytesRemaining -= n
            chunkBytesRead += n
            return n
        }
        return C.RESULT_END_OF_INPUT
    }

    private fun openNextChunk() {
        val url = baseUrl ?: throw IOException("ChunkedDataSource: отсутствует базовый URL")
        val end = min(position + chunkSizeBytes - 1L, position + bytesRemaining - 1L)
        val chunkUrl = buildRangeUrl(url, position, end, chunkIndex)
        val spec = DataSpec.Builder()
            .setUri(Uri.parse(chunkUrl))
            .build()

        var lastError: IOException? = null
        for (attempt in 1..MAX_CHUNK_RETRIES) {
            val startMs = SystemClock.elapsedRealtime()
            try {
                upstream.open(spec)
                chunkOpen = true
                chunkBytesRead = 0L
                chunkStartElapsedMs = startMs
                chunkIndex++
                val openMs = SystemClock.elapsedRealtime() - startMs
                if (!openedTrackLogged) {
                    openedTrackLogged = true
                    AppLog.log("[Сеть] Первый чанк (${(end - position + 1) / 1024} КБ) открыт за $openMs мс")
                } else if (openMs >= SLOW_OPEN_MS) {
                    AppLog.log("[Сеть] Долгое открытие чанка #$chunkIndex: $openMs мс (поз. ${position / 1024} КБ)")
                }
                return
            } catch (io: IOException) {
                lastError = io
                closeQuietly()
                AppLog.log(
                    "[Сеть] Ошибка чанка #${chunkIndex + 1} (попытка $attempt/$MAX_CHUNK_RETRIES): ${describeError(io)}"
                )
                if (attempt < MAX_CHUNK_RETRIES) {
                    try {
                        Thread.sleep(350L * attempt)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw io
                    }
                }
            }
        }
        throw lastError ?: IOException("Не удалось загрузить чанк аудио")
    }

    private fun finishChunkStats() {
        val elapsedMs = (SystemClock.elapsedRealtime() - chunkStartElapsedMs).coerceAtLeast(1L)
        if (chunkBytesRead <= 0L) return
        val kbPerSec = (chunkBytesRead * 1000.0 / 1024.0) / elapsedMs
        if (kbPerSec < SLOW_SPEED_KBS || elapsedMs >= SLOW_CHUNK_TOTAL_MS) {
            AppLog.log(
                String.format(
                    "[Сеть] Медленный чанк #%d: %d КБ за %.1fс (%.0f КБ/с) — просадка сети или YouTube CDN",
                    chunkIndex,
                    chunkBytesRead / 1024,
                    elapsedMs / 1000.0,
                    kbPerSec,
                )
            )
        }
    }

    private fun describeError(io: IOException): String {
        if (io is HttpDataSource.InvalidResponseCodeException) {
            return "HTTP ${io.responseCode} (${io.responseMessage ?: "error"})"
        }
        val cause = io.cause
        return if (cause != null && cause !== io) {
            "${io.javaClass.simpleName} -> ${cause.javaClass.simpleName}: ${cause.message ?: ""}"
        } else {
            "${io.javaClass.simpleName}: ${io.message ?: ""}"
        }
    }

    override fun getUri(): Uri? = currentUri ?: upstream.uri

    override fun close() {
        closeQuietly()
        baseUrl = null
        currentUri = null
        bytesRemaining = 0L
        chunkedMode = false
    }

    private fun closeQuietly() {
        if (chunkOpen || !chunkedMode) {
            try {
                upstream.close()
            } catch (_: IOException) {
            }
            chunkOpen = false
        }
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val chunkSizeBytes: Long = DEFAULT_CHUNK_SIZE,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            YoutubeChunkedDataSource(upstreamFactory.createDataSource(), chunkSizeBytes)
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE = 512L * 1024L // 512 КБ (~25–32 сек аудио на 128–160 кбит/с)
        private const val MAX_CHUNK_RETRIES = 3
        private const val SLOW_OPEN_MS = 2500L
        private const val SLOW_CHUNK_TOTAL_MS = 4000L
        private const val SLOW_SPEED_KBS = 45.0

        private val clenRegex = Regex("""[?&]clen=(\d+)""", RegexOption.IGNORE_CASE)
        private val rangeParamRegex = Regex("""([?&])range=[^&]*(&?)""", RegexOption.IGNORE_CASE)
        private val rnParamRegex = Regex("""([?&])rn=[^&]*(&?)""", RegexOption.IGNORE_CASE)

        fun isYoutubeProgressiveAudio(url: String): Boolean {
            val lower = url.lowercase()
            return lower.contains("googlevideo.com/") && !lower.contains(".m3u8")
        }

        fun extractContentLength(url: String): Long? =
            clenRegex.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()

        fun buildRangeUrl(rawUrl: String, start: Long, end: Long, requestNumber: Int): String {
            var cleaned = stripParam(rawUrl, rangeParamRegex)
            cleaned = stripParam(cleaned, rnParamRegex)
            val sep = if (cleaned.contains('?')) '&' else '?'
            return "${cleaned}${sep}range=${start}-${end}&rn=${requestNumber}"
        }

        private fun stripParam(url: String, regex: Regex): String {
            return regex.replace(url) { m ->
                val prefix = m.groupValues[1]
                val suffix = m.groupValues[2]
                when {
                    prefix == "?" && suffix == "&" -> "?"
                    prefix == "&" && suffix == "&" -> "&"
                    else -> ""
                }
            }
        }
    }
}
