package com.vgleadsheets.wakelocks

/**
 * Keeps the screen on while a screen shows content that should not sleep, such as a Sheet being read.
 *
 * Each caller passes its own small [owner] token, not itself. The latest [keepScreenOn] owns the lock;
 * [allowScreenOff] releases it only when called with that token, so a closing screen cannot switch off
 * the lock a screen opened after it took. Implementations drop the token on release.
 */
interface WakeLockManager {
    fun keepScreenOn(owner: Any)

    fun allowScreenOff(owner: Any)
}
