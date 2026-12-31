package com.vgleadsheets.uitest.harness

import com.vgleadsheets.wakelocks.WakeLockFakeModule
import dev.zacsweers.metro.ContributesTo
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.wakelocks.ActivityScreenOnSwitch

/**
 * On a device the graph keeps the screen on for real, as the Android app's does (`WakeLockModule`),
 * in place of the desktop's no-op. The spec binds its Activity to [screenOnSwitch], as
 * `RemasteredActivity` does; until one is bound, nothing happens to the window.
 */
@ContributesTo(AppScope::class, replaces = [WakeLockFakeModule::class])
interface DeviceWakeLock {
    val screenOnSwitch: ActivityScreenOnSwitch
}
