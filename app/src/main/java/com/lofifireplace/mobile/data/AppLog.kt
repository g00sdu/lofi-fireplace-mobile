package com.lofifireplace.mobile.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Кольцевой журнал работы плеера с сохранением в файл filesDir/lofi.log
 * (переживает перезапуски и падения) и маскированием подписанных CDN-ссылок YouTube.
 */
object AppLog {
    private const val MAX_LINES = 300
    private val lines = ArrayDeque<String>(MAX_LINES)
    private val cdnRegex = Regex("""https?://[^\s/]*googlevideo\.com/[^\s]+""", RegexOption.IGNORE_CASE)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var logFile: File? = null

    @Synchronized
    fun init(context: Context) {
        val file = File(context.filesDir, "lofi.log")
        logFile = file
        if (file.exists()) {
            try {
                val existing = file.readLines(Charsets.UTF_8).takeLast(MAX_LINES)
                lines.clear()
                lines.addAll(existing)
            } catch (_: Throwable) {
                // ignore unreadable old log
            }
        }
    }

    @Synchronized
    fun log(msg: String) {
        val safe = sanitize(msg)
        val stamp = timeFmt.format(Date())
        val entry = "[$stamp] $safe"
        if (lines.size >= MAX_LINES) lines.removeFirst()
        lines.addLast(entry)
        persistLocked()
    }

    @Synchronized
    fun logError(where: String, err: Throwable) {
        val detail = "${err.javaClass.simpleName}: ${err.message ?: "без сообщения"}"
        log("ОШИБКА [$where] $detail")
        val frames = err.stackTrace.take(8).joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        if (frames.isNotEmpty()) {
            log("  trace: $frames")
        }
    }

    @Synchronized
    fun dump(): String = if (lines.isEmpty()) "Лог пуст." else lines.joinToString("\n")

    @Synchronized
    fun clear() {
        lines.clear()
        try {
            logFile?.writeText("", Charsets.UTF_8)
        } catch (_: Throwable) {
        }
    }

    private fun persistLocked() {
        val file = logFile ?: return
        try {
            file.writeText(lines.joinToString("\n"), Charsets.UTF_8)
        } catch (_: Throwable) {
        }
    }

    fun sanitize(text: String): String =
        cdnRegex.replace(text, "https://googlevideo.com/[параметры скрыты]")
}
