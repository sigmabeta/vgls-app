package com.vgleadsheets.telemetry

import net.sigmabeta.sage.telemetry.TelemetryDetail
import net.sigmabeta.sage.testing.FakeTelemetry
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which taps on a favorite or offline mark count. */
class RecordMarkTest {
    @Test
    fun onlyAMarkThatWasTheOtherWayIsRecorded() {
        val recorded = listOf(false to true, true to false, true to true, false to false, null to true, null to false)
            .filter { (was, now) ->
                val telemetry = FakeTelemetry()
                telemetry.recordMark(VglsTelemetryAction.OFFLINE_TOGGLED, CatalogKind.COMPOSER, was, now)
                telemetry.calls.isNotEmpty()
            }

        assertEquals(listOf<Pair<Boolean?, Boolean>>(false to true, true to false), recorded)
    }

    @Test
    fun theDetailSaysWhatKindAndNothingElse() {
        val telemetry = FakeTelemetry()

        telemetry.recordMark(VglsTelemetryAction.FAVORITE_TOGGLED, CatalogKind.GAME, was = true, now = false)

        val call = telemetry.calls.single() as FakeTelemetry.Call.Action
        assertEquals(VglsTelemetryAction.FAVORITE_TOGGLED, call.action)
        assertEquals(TelemetryDetail.of(CatalogKind.GAME, false), call.detail)
        assertEquals("game=off", call.detail?.wireValue)
    }
}
