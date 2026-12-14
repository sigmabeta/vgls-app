package com.vgleadsheets.timers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class TimerScaleTest {
    @Test
    fun `identity leaves millisecond and duration delays unchanged`() {
        assertEquals(1_500L, TimerScale.Identity.scale(1_500L))
        assertEquals(5.seconds, TimerScale.Identity.scale(5.seconds))
    }

    @Test
    fun `a factor scales millisecond and duration delays`() {
        val scale = TimerScale.of(0.04)

        assertEquals(60L, scale.scale(1_500L))
        assertEquals(40L, scale.scale(1_000L))
        assertEquals(400L, scale.scale(10_000L))
        assertEquals(200.milliseconds, scale.scale(5.seconds))
    }

    @Test
    fun `a positive delay never scales to zero and zero stays zero`() {
        val scale = TimerScale.of(0.0001)

        assertEquals(1L, scale.scale(1_000L))
        assertEquals(0L, scale.scale(0L))
    }

    @Test
    fun `a non-positive or non-finite factor is rejected`() {
        assertFailsWith<IllegalArgumentException> { TimerScale.of(0.0) }
        assertFailsWith<IllegalArgumentException> { TimerScale.of(-1.0) }
        assertFailsWith<IllegalArgumentException> { TimerScale.of(Double.NaN) }
        assertFailsWith<IllegalArgumentException> { TimerScale.of(Double.POSITIVE_INFINITY) }
    }
}
