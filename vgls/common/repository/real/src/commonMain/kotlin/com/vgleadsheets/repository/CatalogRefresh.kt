package com.vgleadsheets.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine

/**
 * Re-emits this flow's latest value whenever [catalogChanges] emits, so a list that resolves catalog
 * ids against its rows picks them up again after a catalog update.
 *
 * A failure thrown by this flow travels through combine's coroutine and comes back as coroutines'
 * stack-trace-recovered copy, whose cause is the original exception of the same class; rethrowing
 * that cause keeps the collector's original failure.
 */
internal fun <T> Flow<T>.onCatalogChange(catalogChanges: Flow<*>): Flow<T> = combine(
    catalogChanges,
) { value, _ -> value }
    .catch { error ->
        val cause = error.cause
        throw if (cause != null && cause::class == error::class) cause else error
    }
