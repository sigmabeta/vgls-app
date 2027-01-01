package com.vgleadsheets.strings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.assertStringTableCovers
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.SageComponentStringId
import net.sigmabeta.sage.ui.SageSettingsStringId

class VglsStringsTest {

    @Test
    fun `string table covers every vgls, sage component and sage settings id`() = runTest {
        val provider = MapStringProvider(loadVglsStrings())

        assertStringTableCovers(provider, vglsStringIds)
    }

    @Test
    fun `id list includes the shared sage component and settings strings`() {
        assertEquals(
            VglsStringId.entries.toSet() +
                SageComponentStringId.entries.toSet() +
                SageSettingsStringId.entries.toSet(),
            vglsStringIds.toSet(),
        )
    }

    @Test
    fun `the recent search remove button names the search`() = runTest {
        val provider = MapStringProvider(loadVglsStrings())

        assertEquals(
            "Remove “chrono” from recent searches",
            provider.getStringOneArg(VglsStringId.ACCY_CDESC_REMOVE_RECENT_SEARCH, "chrono"),
        )
    }
}
