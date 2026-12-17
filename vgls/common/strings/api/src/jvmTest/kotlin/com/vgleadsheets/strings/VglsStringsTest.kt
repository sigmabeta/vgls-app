package com.vgleadsheets.strings

import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.assertStringTableCovers
import net.sigmabeta.sage.ui.MapStringProvider

class VglsStringsTest {

    @Test
    fun `string table covers every vgls and sage component id`() = runTest {
        val provider = MapStringProvider(loadVglsStrings())

        assertStringTableCovers(provider, vglsStringIds)
    }
}
