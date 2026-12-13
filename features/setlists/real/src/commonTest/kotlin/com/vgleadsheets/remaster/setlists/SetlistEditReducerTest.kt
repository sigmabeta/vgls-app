package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The edit reducer: which state each action leaves behind, and the persistence it asks for. The
 * reorder index mapping and the blank-name rule are pure logic, so they are pinned here; the
 * screens themselves are covered by the real-shell UI specs.
 */
class SetlistEditReducerTest {
    @Test
    fun submittingABlankNameClosesTheFieldWithoutRenaming() {
        val outcome = reduce(SetlistEditState(isEditing = true, isRenaming = true), "   ")

        assertNull(outcome.command)
        assertFalse(outcome.edit.isRenaming)
    }

    @Test
    fun submittingANameRenamesToItsTrimmedText() {
        val outcome = reduce(SetlistEditState(isEditing = true, isRenaming = true), "  Jazz Night ")

        assertEquals(SetlistEditCommand.Rename("Jazz Night"), outcome.command)
        assertFalse(outcome.edit.isRenaming)
    }

    @Test
    fun reorderIndicesCountTheEditHeaderRows() {
        val outcome = reduceSetlistEdit(
            action = SageAction.Reorder(
                fromIndex = 0 + SETLIST_EDIT_HEADER_ROWS,
                toIndex = 2 + SETLIST_EDIT_HEADER_ROWS,
            ),
            edit = SetlistEditState(isEditing = true),
            entryIds = listOf(10L, 11L, 12L),
        )

        assertEquals(SetlistEditCommand.Reorder(listOf(11L, 12L, 10L)), outcome.command)
    }

    @Test
    fun aDropOntoTheHeaderClampsToTheStartOfTheRunningOrder() {
        val outcome = reduceSetlistEdit(
            action = SageAction.Reorder(fromIndex = 2 + SETLIST_EDIT_HEADER_ROWS, toIndex = 0),
            edit = SetlistEditState(isEditing = true),
            entryIds = listOf(10L, 11L, 12L),
        )

        assertEquals(SetlistEditCommand.Reorder(listOf(12L, 10L, 11L)), outcome.command)
    }

    @Test
    fun renameAndTheDeleteConfirmationReplaceEachOther() {
        val renaming = reduceSetlistEdit(
            SetlistAction.DeleteClicked,
            SetlistEditState(isEditing = true, isRenaming = true),
            emptyList(),
        ).edit
        assertTrue(renaming.isConfirmingDelete)
        assertFalse(renaming.isRenaming)

        val confirming = reduceSetlistEdit(
            SetlistAction.RenameClicked,
            renaming,
            emptyList(),
        ).edit
        assertTrue(confirming.isRenaming)
        assertFalse(confirming.isConfirmingDelete)
    }

    @Test
    fun doneLeavesEditModeAndClosesBothPrompts() {
        val outcome = reduceSetlistEdit(
            SetlistAction.DoneClicked,
            SetlistEditState(isEditing = true, isRenaming = true, isConfirmingDelete = true),
            emptyList(),
        )

        assertEquals(SetlistEditState(), outcome.edit)
    }

    @Test
    fun onlyAConfirmationThatIsOpenAsksToDelete() {
        val open = reduceSetlistEdit(
            SageAction.ConfirmationConfirmed(DELETE_CONFIRM_ID),
            SetlistEditState(isEditing = true, isConfirmingDelete = true),
            emptyList(),
        )
        assertEquals(SetlistEditCommand.Delete, open.command)

        val closed = reduceSetlistEdit(
            SageAction.ConfirmationConfirmed(DELETE_CONFIRM_ID),
            SetlistEditState(isEditing = true),
            emptyList(),
        )
        assertNull(closed.command)
    }

    private fun reduce(edit: SetlistEditState, text: String) = reduceSetlistEdit(
        action = SageAction.EditTextSubmitted(RENAME_EDIT_TEXT_ID, text),
        edit = edit,
        entryIds = listOf(10L, 11L),
    )
}
