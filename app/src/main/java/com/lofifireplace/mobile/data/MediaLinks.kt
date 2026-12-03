package com.lofifireplace.mobile.data

import com.lofifireplace.mobile.model.FavoriteTrack
import java.net.URI

/** Проверка и нормализация ссылок YouTube (видео и плейлисты). */
object MediaLinks {
    private val allowedHosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be",
    )

    fun isValid(url: String?): Boolean {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return false
        return try {
            val uri = URI(raw)
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "http" && scheme != "https") return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase() ?: return false
            host in allowedHosts
        } catch (_: Exception) {
            false
        }
    }

    /** Извлекает первую корректную ссылку YouTube из текста (например, из системного меню «Поделиться»). */
    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val regex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
        return regex.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ')', ']') }
            .firstOrNull { isValid(it) }
    }

    fun isPlaylistUrl(url: String?): Boolean {
        if (!isValid(url)) return false
        val lower = url!!.lowercase()
        return lower.contains("list=") || lower.contains("/playlist")
    }

    fun cleanTracks(items: List<FavoriteTrack>?): List<FavoriteTrack> {
        if (items.isNullOrEmpty()) return emptyList()
        return items.mapNotNull { t ->
            val u = t.url.trim()
            if (!isValid(u)) null
            else FavoriteTrack(title = t.title.trim().ifEmpty { u }, url = u)
        }
    }

    fun cleanUrls(urls: List<String>?): List<String> {
        if (urls.isNullOrEmpty()) return emptyList()
        val seen = LinkedHashSet<String>()
        for (raw in urls) {
            val u = raw.trim()
            if (isValid(u)) seen.add(u)
        }
        return seen.toList()
    }
}
