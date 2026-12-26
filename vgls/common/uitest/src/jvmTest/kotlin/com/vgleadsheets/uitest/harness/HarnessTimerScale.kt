package com.vgleadsheets.uitest.harness

import com.vgleadsheets.timers.TimerScale

/**
 * The harness switch that scales the app's real-time UI timers. When the property is unset, the
 * Gradle build passes 0.04 to device runs; desktop runs and a run started directly with
 * `am instrument` get 1.0.
 */
const val TIMER_SCALE_ARGUMENT = "vgls.uitest.timerScale"

/**
 * Reads the timer scale the run was given, on the desktop JVM (a system property) or on a device (an
 * instrumentation argument, falling back to a system property). An absent or unreadable value keeps
 * timers at production speed.
 */
fun harnessTimerScale(): TimerScale {
    val factor = platformTestArgument(TIMER_SCALE_ARGUMENT)
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?.toDoubleOrNull()
        ?.takeIf { it.isFinite() && it > 0.0 }
        ?: return TimerScale.Identity
    return TimerScale.of(factor)
}

private fun platformTestArgument(key: String): String? {
    System.getProperty(key)?.let { return it }
    // On a device the arguments arrive through AndroidX Test's instrumentation registry, which the
    // desktop tree does not have on its classpath; load it by name so the shared spec tree compiles.
    return runCatching {
        val registry = Class.forName("androidx.test.platform.app.InstrumentationRegistry")
        val arguments = registry.getMethod("getArguments").invoke(null)
        arguments?.javaClass?.getMethod("getString", String::class.java)?.invoke(arguments, key) as? String
    }.getOrNull()
}
