package com.vgleadsheets.remaster.home

import net.sigmabeta.sage.home.HomeModule

/**
 * Where a Home section goes among the others, first to last. A module's [HomeModule.priority] is the
 * ordinal, so neighbours here are 1 apart: while a section loads, [State] shows its own priority and
 * the next one, and hides the rest.
 */
enum class Priority {
    HIGHEST,
    HIGH,
    MID,
    LOW,
    LOWEST,
}
