package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction

/** What a Setlist edit asks the ViewModel to persist (or do), once the edit state has changed. */
internal sealed interface SetlistEditCommand {
    data class Rename(val name: String) : SetlistEditCommand
    data class Reorder(val entryIdsInOrder: List<Long>) : SetlistEditCommand
    data class RemoveEntry(val entryId: Long) : SetlistEditCommand
    data object Delete : SetlistEditCommand
}

/** The edit state after an action, and the persistence it asks for, if any. */
internal data class SetlistEditOutcome(
    val edit: SetlistEditState,
    val command: SetlistEditCommand? = null,
)

/**
 * Applies [action] to the edit state. [entryIds] is the running order on screen, needed to turn a
 * drag's list indices into a new entry order; those indices count the
 * [SETLIST_EDIT_HEADER_ROWS] fixed rows above the entries, so a drop onto the header clamps.
 */
internal fun reduceSetlistEdit(
    action: SageAction,
    edit: SetlistEditState,
    entryIds: List<Long>,
): SetlistEditOutcome = when (action) {
    SetlistAction.EditClicked -> SetlistEditOutcome(SetlistEditState(isEditing = true))

    // Leaving edit mode closes any open rename or delete prompt.
    SetlistAction.DoneClicked -> SetlistEditOutcome(SetlistEditState())

    // The two inline prompts replace each other, never both at once.
    SetlistAction.RenameClicked -> SetlistEditOutcome(
        edit.copy(isRenaming = true, isConfirmingDelete = false)
    )

    SetlistAction.DeleteClicked -> SetlistEditOutcome(
        edit.copy(isConfirmingDelete = true, isRenaming = false)
    )

    is SetlistAction.EntryRemoved -> SetlistEditOutcome(
        edit = edit,
        command = SetlistEditCommand.RemoveEntry(action.entryId),
    )

    is SageAction.EditTextSubmitted -> renamed(edit, action.text)

    is SageAction.EditTextCancelled -> SetlistEditOutcome(edit.copy(isRenaming = false))

    is SageAction.ConfirmationConfirmed -> if (edit.isConfirmingDelete) {
        SetlistEditOutcome(edit.copy(isConfirmingDelete = false), SetlistEditCommand.Delete)
    } else {
        SetlistEditOutcome(edit)
    }

    is SageAction.ConfirmationCancelled -> SetlistEditOutcome(edit.copy(isConfirmingDelete = false))

    is SageAction.Reorder -> reordered(edit, entryIds, action)

    else -> SetlistEditOutcome(edit)
}

// A blank submission keeps the old name: it closes the field without asking to rename anything.
private fun renamed(edit: SetlistEditState, text: String) = SetlistEditOutcome(
    edit = edit.copy(isRenaming = false),
    command = text.trim().takeIf { it.isNotEmpty() }?.let(SetlistEditCommand::Rename),
)

// The drag's indices include the edit header rows; shift both into entry space and clamp, so a
// drop on or above the header lands at the start and one below the end lands at the last entry.
private fun reordered(
    edit: SetlistEditState,
    entryIds: List<Long>,
    action: SageAction.Reorder,
): SetlistEditOutcome {
    if (!edit.isEditing || entryIds.isEmpty()) return SetlistEditOutcome(edit)
    val from = (action.fromIndex - SETLIST_EDIT_HEADER_ROWS).coerceIn(entryIds.indices)
    val to = (action.toIndex - SETLIST_EDIT_HEADER_ROWS).coerceIn(entryIds.indices)
    return if (from == to) {
        SetlistEditOutcome(edit)
    } else {
        val reordered = entryIds.toMutableList().apply { add(to, removeAt(from)) }
        SetlistEditOutcome(edit, SetlistEditCommand.Reorder(reordered))
    }
}
