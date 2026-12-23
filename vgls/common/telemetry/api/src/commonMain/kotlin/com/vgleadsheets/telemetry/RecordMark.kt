package com.vgleadsheets.telemetry

import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.telemetry.TelemetryDetail

/**
 * Records that a favorite or offline mark ([action]) on a [kind] became [now]. Nothing is recorded unless it was known
 * to be the other way before ([was]), so a second tap before the first has landed doesn't count.
 */
fun Telemetry.recordMark(action: VglsTelemetryAction, kind: CatalogKind, was: Boolean?, now: Boolean) {
    if (was == !now) recordAction(action, TelemetryDetail.of(kind, now))
}
