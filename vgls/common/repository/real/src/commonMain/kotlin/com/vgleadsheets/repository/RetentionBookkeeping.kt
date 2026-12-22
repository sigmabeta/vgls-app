package com.vgleadsheets.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The background updates [RetainingSheetRetention.open] starts: which Sheets are updating, and which
 * failed less than [backoffMs] ago. Not thread-safe: the retention touches it only on its confined
 * dispatcher. Every claim and every failure first forgets the failures whose backoff is over, so it
 * holds the Sheets updating now and the Sheets that failed within [backoffMs] of its last claim or
 * failure; failures only arrive with claims, so that is never more than one backoff's worth.
 */
internal class UpdateClaims<K : Any>(private val backoffMs: Long) {
    /** Each Sheet updating now, with the update that claimed it. */
    private val updating = HashMap<K, Any>()

    /** When each Sheet's last update failed (epoch millis), for the last [backoffMs]. */
    private val failed = HashMap<K, Long>()

    val size get() = updating.size + failed.size

    /** Claims [key] for [owner] unless it is updating or backing off; true when it did. */
    fun claim(key: K, owner: Any, now: Long): Boolean {
        forgetExpired(now)
        if (key in failed || key in updating) return false
        updating[key] = owner
        return true
    }

    /** Whether [owner]'s update of [key] still has the claim. */
    fun holds(key: K, owner: Any): Boolean = updating[key] === owner

    /** [owner]'s update of [key] is over, however it ended; a claim it never got stays its claimer's. */
    fun finish(key: K, owner: Any) {
        if (holds(key, owner)) updating.remove(key)
    }

    fun succeeded(key: K) {
        failed.remove(key)
    }

    fun failed(key: K, now: Long) {
        forgetExpired(now)
        failed[key] = now
    }

    private fun forgetExpired(now: Long) {
        failed.entries.removeAll { now - it.value >= backoffMs }
    }
}

/**
 * The catalog refreshes between writing the catalog and [RetainingSheetRetention.catalogChanged]
 * returning. Only the retention's confined dispatcher changes it; [underWay] may be read anywhere.
 */
internal class CatalogRefreshes {
    private var begun = 0L
    private val active = MutableStateFlow(0)

    /** How many refreshes are under way now. */
    val underWay: StateFlow<Int> = active

    fun begin() {
        begun++
        active.value++
    }

    fun end() {
        active.value--
    }

    /**
     * Null while a refresh is under way; else how many have begun. The same number before and after
     * a check means no refresh wrote the catalog in between.
     */
    fun quiet(): Long? = begun.takeIf { active.value == 0 }
}
