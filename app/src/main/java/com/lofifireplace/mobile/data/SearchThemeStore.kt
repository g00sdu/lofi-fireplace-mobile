package com.lofifireplace.mobile.data

import com.lofifireplace.mobile.model.AppDefaults
import com.lofifireplace.mobile.model.AppSettings
import com.lofifireplace.mobile.model.SearchTheme
import java.util.UUID

/** Управление пресетами тем поиска и синхронизация с полем SearchQueries. */
object SearchThemeStore {

    fun createDefault(): SearchTheme = SearchTheme(
        id = AppDefaults.DEFAULT_THEME_ID,
        name = AppDefaults.DEFAULT_THEME_NAME,
        queries = AppDefaults.DEFAULT_QUERIES,
    )

    fun parseQueries(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        for (part in raw.split(',', ';', '\n', '\r')) {
            val q = part.trim()
            if (q.isNotEmpty() && seen.none { it.equals(q, ignoreCase = true) }) {
                seen.add(q)
            }
        }
        return seen.toList()
    }

    fun normalizeQueryString(raw: String?): String = parseQueries(raw).joinToString(", ")

    fun normalize(settings: AppSettings): AppSettings {
        val cleaned = mutableListOf<SearchTheme>()
        val seenIds = mutableSetOf<String>()

        for (t in settings.searchThemes) {
            val name = t.name.trim()
            val queries = normalizeQueryString(t.queries)
            if (name.isEmpty() || queries.isEmpty()) continue
            var id = t.id.trim().ifEmpty { generateId() }
            while (!seenIds.add(id.lowercase())) {
                id = generateId()
            }
            cleaned.add(SearchTheme(id = id, name = name, queries = queries))
        }

        if (cleaned.isEmpty()) {
            cleaned.add(createDefault())
            val legacy = normalizeQueryString(settings.searchQueries)
            val defaultNorm = normalizeQueryString(AppDefaults.DEFAULT_QUERIES)
            if (legacy.isNotEmpty() && !legacy.equals(defaultNorm, ignoreCase = true)) {
                val custom = SearchTheme(
                    id = generateId(),
                    name = "Мои запросы",
                    queries = legacy,
                )
                cleaned.add(custom)
                return settings.copy(
                    searchThemes = cleaned,
                    activeSearchThemeId = custom.id,
                    searchQueries = custom.queries,
                )
            }
        }

        val active = cleaned.firstOrNull {
            it.id.equals(settings.activeSearchThemeId, ignoreCase = true)
        } ?: cleaned.first()

        return settings.copy(
            searchThemes = cleaned,
            activeSearchThemeId = active.id,
            searchQueries = active.queries,
        )
    }

    fun getActive(settings: AppSettings): SearchTheme {
        val norm = normalize(settings)
        return norm.searchThemes.firstOrNull {
            it.id.equals(norm.activeSearchThemeId, ignoreCase = true)
        } ?: norm.searchThemes.first()
    }

    fun getActiveQueries(settings: AppSettings): List<String> {
        val active = getActive(settings)
        val parsed = parseQueries(active.queries)
        return parsed.ifEmpty { parseQueries(AppDefaults.DEFAULT_QUERIES) }
    }

    fun select(settings: AppSettings, themeId: String): AppSettings {
        val norm = normalize(settings)
        val found = norm.searchThemes.firstOrNull { it.id.equals(themeId, ignoreCase = true) }
            ?: return norm
        return norm.copy(activeSearchThemeId = found.id, searchQueries = found.queries)
    }

    fun add(settings: AppSettings, name: String, queries: String, activate: Boolean = true): AppSettings {
        val norm = normalize(settings)
        val cleanName = name.trim()
        val cleanQueries = normalizeQueryString(queries)
        require(cleanName.isNotEmpty()) { "Введите название темы." }
        require(cleanQueries.isNotEmpty()) { "Введите хотя бы один поисковый запрос." }

        val created = SearchTheme(id = generateId(), name = cleanName, queries = cleanQueries)
        val updated = norm.searchThemes + created
        return if (activate) {
            norm.copy(
                searchThemes = updated,
                activeSearchThemeId = created.id,
                searchQueries = created.queries,
            )
        } else {
            norm.copy(searchThemes = updated)
        }
    }

    fun update(settings: AppSettings, themeId: String, name: String, queries: String): AppSettings {
        val norm = normalize(settings)
        val cleanName = name.trim()
        val cleanQueries = normalizeQueryString(queries)
        require(cleanName.isNotEmpty()) { "Введите название темы." }
        require(cleanQueries.isNotEmpty()) { "Введите хотя бы один поисковый запрос." }

        val updatedList = norm.searchThemes.map { t ->
            if (t.id.equals(themeId, ignoreCase = true)) {
                t.copy(name = cleanName, queries = cleanQueries)
            } else t
        }
        val active = updatedList.firstOrNull { it.id.equals(norm.activeSearchThemeId, ignoreCase = true) }
            ?: updatedList.first()
        return norm.copy(
            searchThemes = updatedList,
            activeSearchThemeId = active.id,
            searchQueries = active.queries,
        )
    }

    fun delete(settings: AppSettings, themeId: String): AppSettings {
        val norm = normalize(settings)
        if (norm.searchThemes.size <= 1) return norm
        val remaining = norm.searchThemes.filterNot { it.id.equals(themeId, ignoreCase = true) }
        if (remaining.isEmpty()) return norm
        val active = remaining.firstOrNull { it.id.equals(norm.activeSearchThemeId, ignoreCase = true) }
            ?: remaining.first()
        return norm.copy(
            searchThemes = remaining,
            activeSearchThemeId = active.id,
            searchQueries = active.queries,
        )
    }

    fun getCustomThemesForExport(settings: AppSettings): List<SearchTheme> {
        val norm = normalize(settings)
        val defaultQueries = normalizeQueryString(AppDefaults.DEFAULT_QUERIES)
        return norm.searchThemes.filterNot {
            it.id.equals(AppDefaults.DEFAULT_THEME_ID, ignoreCase = true) &&
                it.name.equals(AppDefaults.DEFAULT_THEME_NAME, ignoreCase = true) &&
                normalizeQueryString(it.queries).equals(defaultQueries, ignoreCase = true)
        }
    }

    fun mergeImported(
        settings: AppSettings,
        incoming: List<SearchTheme>?,
    ): Triple<AppSettings, Int, Int> {
        val norm = normalize(settings)
        if (incoming.isNullOrEmpty()) return Triple(norm, 0, 0)

        val current = norm.searchThemes.toMutableList()
        var added = 0
        var skipped = 0

        for (raw in incoming) {
            val name = raw.name.trim()
            val queries = normalizeQueryString(raw.queries)
            if (name.isEmpty() || queries.isEmpty()) {
                skipped++
                continue
            }
            val duplicate = current.any {
                it.name.equals(name, ignoreCase = true) &&
                    normalizeQueryString(it.queries).equals(queries, ignoreCase = true)
            }
            if (duplicate) {
                skipped++
                continue
            }
            var id = raw.id.trim().ifEmpty { generateId() }
            if (id.equals(AppDefaults.DEFAULT_THEME_ID, ignoreCase = true) ||
                current.any { it.id.equals(id, ignoreCase = true) }
            ) {
                id = generateId()
            }
            current.add(SearchTheme(id = id, name = name, queries = queries))
            added++
        }

        return Triple(norm.copy(searchThemes = current), added, skipped)
    }

    private fun generateId(): String = "theme-" + UUID.randomUUID().toString().replace("-", "").take(10)
}
