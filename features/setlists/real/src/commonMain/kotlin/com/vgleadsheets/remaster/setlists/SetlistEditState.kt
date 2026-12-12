package com.vgleadsheets.remaster.setlists

/**
 * Edit mode on one Setlist. The Edit action swaps the view row for the fixed Done / Rename / Delete
 * header, and each entry becomes draggable and swipe-removable. Renaming and the delete confirmation
 * replace their own action in place and are mutually exclusive; Done closes whichever is open.
 */
data class SetlistEditState(
    val isEditing: Boolean = false,
    val isRenaming: Boolean = false,
    val isConfirmingDelete: Boolean = false,
)

/**
 * The number of fixed rows edit mode shows above the entries (Done / Rename / Delete). The reducer
 * subtracts it when turning a reorder's list indices into entry positions.
 */
const val SETLIST_EDIT_HEADER_ROWS = 3

/** The inline rename row's dataId: a sentinel that cannot collide with an entry id (positive). */
internal const val RENAME_EDIT_TEXT_ID = Long.MIN_VALUE

/** The inline delete confirmation row's dataId, distinct from the rename row's. */
internal const val DELETE_CONFIRM_ID = Long.MIN_VALUE + 1
