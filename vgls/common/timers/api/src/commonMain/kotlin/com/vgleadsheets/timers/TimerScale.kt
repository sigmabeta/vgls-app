package com.vgleadsheets.timers

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Scales the app's real-time UI timers: delays that run on wall-clock dispatchers or coroutine
 * timers rather than the Compose test clock. Production binds [Identity] (1.0), so every delay runs
 * as written; the UI-spec harness binds a scaled one to shrink the window in which a slow machine
 * can race a test.
 */
fun interface TimerScale {
    /** Returns [millis] in scaled time. A positive delay is kept at least 1 ms. */
    fun scale(millis: Long): Long

    /** Returns [duration] in scaled time. */
    fun scale(duration: Duration): Duration = scale(duration.inWholeMilliseconds).milliseconds

    companion object {
        /** The production scale: every delay runs as written. */
        val Identity: TimerScale = TimerScale { millis -> millis }

        /** A scale of [factor] (positive and finite); 1.0 behaves as [Identity]. */
        fun of(factor: Double): TimerScale {
            require(factor.isFinite() && factor > 0.0) { "Timer scale must be a positive number, was $factor" }
            if (factor == 1.0) return Identity
            return TimerScale { millis ->
                if (millis <= 0L) {
                    millis
                } else {
                    (millis * factor).roundToLong().coerceAtLeast(1L)
                }
            }
        }
    }
}

/**
 * The [TimerScale] for composables deep in the tree (the Sheet resize debounce). Production leaves
 * the default [TimerScale.Identity]; the UI-spec harness provides its scaled instance at the root.
 */
val LocalTimerScale = staticCompositionLocalOf { TimerScale.Identity }
