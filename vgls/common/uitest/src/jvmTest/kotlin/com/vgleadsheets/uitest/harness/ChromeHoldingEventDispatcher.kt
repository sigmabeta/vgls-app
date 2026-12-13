package com.vgleadsheets.uitest.harness

import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.SageEvent

/**
 * The app's event bus, which can hold off hiding the app bars while a spec reads them. The viewer
 * hides its bars a moment after showing them, timed in real time, so on a slow machine they can be
 * gone before the frames that show them have been drawn and read. A hide sent while held is passed
 * on at [release], as if it had been sent then; everything else goes straight through.
 */
class ChromeHoldingEventDispatcher(private val bus: EventDispatcher) : EventDispatcher by bus {
    private val lock = Any()
    private var holding = false
    private var hideHeld = false

    override val sendEvent: (SageEvent) -> Unit = { event ->
        val held = event == SageEvent.HideUiChrome && synchronized(lock) {
            if (holding) hideHeld = true
            holding
        }
        if (!held) bus.sendEvent(event)
    }

    /** Holds every hide of the app bars from now until [release]. */
    fun hold() = synchronized(lock) { holding = true }

    /** Stops holding, and passes on a hide that came while held. */
    fun release() {
        val hide = synchronized(lock) {
            holding = false
            hideHeld.also { hideHeld = false }
        }
        if (hide) bus.sendEvent(SageEvent.HideUiChrome)
    }
}
