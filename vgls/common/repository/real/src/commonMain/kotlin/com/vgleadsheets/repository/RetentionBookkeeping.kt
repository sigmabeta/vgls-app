package com.vgleadsheets.repository

/**
 * The background updates [RetainingSheetRetention.open] starts: which Sheets are updating, and which
 * failed less than [backoffMs] ago. Not thread-safe: the retention touches it only on its confined
 * dispatcher. A failure is forgotten once its backoff is over, so it holds only the Sheets updating
 * now and those that failed within the last [backoffMs].
 */
internal class UpdateClaims<K : Any>(private val backoffMs: Long) {
    /** Each Sheet updating now, with the update that claimed it. */
    private val updating = HashMap<K, Any>()

    /** When each Sheet's last update failed (epoch millis), for the last [backoffMs]. */
    private val failed = HashMap<K, Long>()

    val size get() = updating.size + failed.size

    /** Claims [key] for [owner] unless it is updating or backing off; true when it did. */
    fun claim(key: K, owner: Any, now: Long): Boolean {
        failed.entries.removeAll { now - it.value >= backoffMs }
        if (key in failed || key in updating) return false
        updating[key] = owner
        return true
    }

    /** [owner]'s update of [key] is over, however it ended; a claim it never got stays its claimer's. */
    fun finish(key: K, owner: Any) {
        if (updating[key] === owner) updating.remove(key)
    }

    fun succeeded(key: K) {
        failed.remove(key)
    }

    fun failed(key: K, now: Long) {
        failed[key] = now
    }
}

/**
 * The catalog refreshes between writing the catalog and [RetainingSheetRetention.catalogChanged]
 * returning. Not thread-safe: the retention touches it only on its confined dispatcher.
 */
internal class CatalogRefreshes {
    private var begun = 0L
    private var active = 0

    fun begin() {
        begun++
        active++
    }

    fun end() {
        active--
    }

    /**
     * Null while a refresh is under way; else how many have begun. The same number before and after
     * a check means no refresh wrote the catalog in between.
     */
    fun quiet(): Long? = begun.takeIf { active == 0 }
}
