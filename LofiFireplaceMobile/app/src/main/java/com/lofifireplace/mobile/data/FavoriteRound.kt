package com.lofifireplace.mobile.data

import com.lofifireplace.mobile.model.FavoriteTrack
import kotlin.random.Random

/**
 * Раунд воспроизведения списка треков без повторений внутри одного круга.
 * Используется для Избранного и для случайного воспроизведения Очереди (queue_random).
 */
class FavoriteRound {
    private val played = mutableSetOf<FavoriteTrack>()

    fun reset() {
        played.clear()
    }

    fun markPlayed(track: FavoriteTrack?) {
        if (track != null) played.add(track)
    }

    fun hasUnplayed(items: List<FavoriteTrack>): Boolean =
        items.any { it !in played }

    /**
     * Выбирает следующий трек из [items].
     * При [avoid] != null в случайном режиме не выбирает этот же трек подряд,
     * если в списке есть хотя бы один другой трек.
     */
    fun take(
        items: List<FavoriteTrack>,
        random: Boolean,
        repeat: Boolean,
        rng: Random = Random.Default,
        avoid: FavoriteTrack? = null,
    ): FavoriteTrack? {
        if (items.isEmpty()) return null
        played.retainAll(items.toSet())

        var pool = items.filter { it !in played }
        if (pool.isEmpty()) {
            if (!repeat) return null
            played.clear()
            pool = items
        }

        val effectivePool = if (random && avoid != null && pool.size > 1) {
            val filtered = pool.filter { it != avoid }
            filtered.ifEmpty { pool }
        } else {
            pool
        }

        val pick = if (random) {
            effectivePool[rng.nextInt(effectivePool.size)]
        } else {
            effectivePool.first()
        }
        played.add(pick)
        return pick
    }
}
