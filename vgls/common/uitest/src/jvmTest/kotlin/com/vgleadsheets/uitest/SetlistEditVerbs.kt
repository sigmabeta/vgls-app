@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput

/** Types [text] into the only inline text field on screen: the Setlist rename row. */
fun VglsUiTest.typeIntoRenameField(text: String) {
    scene.onNode(hasSetTextAction()).performTextInput(text)
    scene.waitForIdle()
}

/** Asserts that the inline rename field holds [text]. */
fun VglsUiTest.assertRenameFieldShows(text: String) {
    scene.onNode(hasSetTextAction()).assert(hasText(text))
}
