package com.vgleadsheets.strings

import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.assertStringTableCovers
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.SageComponentStringId
import net.sigmabeta.sage.ui.SageStringId

class VglsStringsTest {

    @Test
    fun `string table covers every vgls and sage component id`() = runTest {
        val ids: List<SageStringId> = VglsStringId.entries + SageComponentStringId.entries
        val provider = MapStringProvider(loadVglsStrings())

        assertStringTableCovers(provider, ids)
    }
}
