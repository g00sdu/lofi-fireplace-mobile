package com.lofifireplace.mobile.data

/** Форматирование времени воспроизведения и безопасное ограничение позиции перемотки. */
object TimeFormat {
    fun formatMs(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = ms / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    fun clampSeekMs(targetMs: Long, durationMs: Long): Long {
        if (targetMs <= 0L) return 0L
        if (durationMs <= 0L) return targetMs
        val maxPos = (durationMs - 1000L).coerceAtLeast(0L)
        return targetMs.coerceIn(0L, maxPos)
    }
}
