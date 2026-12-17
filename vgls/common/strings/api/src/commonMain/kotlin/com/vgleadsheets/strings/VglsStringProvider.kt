package com.vgleadsheets.strings

import com.vgleadsheets.strings.generated.resources.Res
import com.vgleadsheets.strings.generated.resources.allStringResources
import net.sigmabeta.sage.ui.SageStringId
import net.sigmabeta.sage.ui.strings.loadStringTable

/**
 * Preload the text for every id in [vglsStringIds] from the Compose resources.
 * Call once at startup (it's `suspend`) and hand the result to `MapStringProvider`. Each id maps
 * to the resource whose name is the lowercased enum name (matching the `<string name=...>` keys
 * in the XML) through SAGE's [loadStringTable].
 */
suspend fun loadVglsStrings(): Map<SageStringId, String> =
    loadStringTable(vglsStringIds, Res.allStringResources)
