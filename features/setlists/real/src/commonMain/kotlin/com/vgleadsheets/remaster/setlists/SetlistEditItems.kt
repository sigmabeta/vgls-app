package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.ConfirmationListModel
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.components.EditTextListModel
import net.sigmabeta.sage.components.EmptyStateListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.DismissibleListModel
import net.sigmabeta.sage.ui.composables.DraggableListModel

/**
 * View mode's rows: the Edit action, then the running order (or the empty state). Editing renames or
 * deletes even an empty Setlist, so the action is always there.
 */
internal fun SetlistState.viewItems(
    entries: List<SetlistEntry>,
    stringProvider: StringProvider,
): List<ListModel> = listOf(
    CtaListModel(
        icon = Icon.Edit,
        name = stringProvider.getString(VglsStringId.CTA_SETLIST_EDIT),
        clickAction = SetlistAction.EditClicked,
    )
) + entryRows(entries, stringProvider, editable = false)

/**
 * Edit mode's rows: exactly [SETLIST_EDIT_HEADER_ROWS] fixed rows (Done / Rename or its field /
 * Delete or its confirmation), then the running order with each entry draggable and swipe-removable.
 * The rename field and the delete confirmation replace their own action in place, so the header
 * count never changes and the reorder index mapping holds.
 */
internal fun SetlistState.editItems(
    entries: List<SetlistEntry>,
    stringProvider: StringProvider,
): List<ListModel> = editHeader(stringProvider) + entryRows(entries, stringProvider, editable = true)

internal fun SetlistState.notFoundItems(stringProvider: StringProvider): List<ListModel> = listOf(
    EmptyStateListModel(
        icon = Icon.QueueMusic,
        explanation = stringProvider.getString(VglsStringId.SETLIST_NOT_FOUND),
        showCrossOut = true,
    )
)

private fun SetlistState.editHeader(stringProvider: StringProvider): List<ListModel> = listOf(
    CtaListModel(
        icon = Icon.Save,
        name = stringProvider.getString(VglsStringId.CTA_SETLIST_DONE),
        clickAction = SetlistAction.DoneClicked,
    ),
    if (edit.isRenaming) {
        renameField(stringProvider)
    } else {
        CtaListModel(
            icon = Icon.Edit,
            name = stringProvider.getString(VglsStringId.CTA_SETLIST_RENAME),
            clickAction = SetlistAction.RenameClicked,
        )
    },
    if (edit.isConfirmingDelete) {
        deleteConfirmation(stringProvider)
    } else {
        CtaListModel(
            icon = Icon.Delete,
            name = stringProvider.getString(VglsStringId.CTA_SETLIST_DELETE),
            clickAction = SetlistAction.DeleteClicked,
        )
    },
)

private fun SetlistState.entryRows(
    entries: List<SetlistEntry>,
    stringProvider: StringProvider,
    editable: Boolean,
): List<ListModel> {
    if (entries.isEmpty()) {
        return listOf(
            EmptyStateListModel(
                icon = Icon.QueueMusic,
                explanation = stringProvider.getString(VglsStringId.CTA_SETLIST_EMPTY),
                showCrossOut = false,
            )
        )
    }
    return entries.map { entry ->
        val row = entryRow(entry, stringProvider, clickable = !editable)
        if (editable) {
            // Swipe outermost, drag handle within, exactly as SAGE renders it.
            DismissibleListModel(
                content = DraggableListModel(content = row),
                dismissAction = SetlistAction.EntryRemoved(entry.id),
            )
        } else {
            row
        }
    }
}

/**
 * The inline rename row: prefilled with the current name, or blank while it is still the untouched
 * auto-assigned default, so the hint shows and the musician names it fresh.
 */
private fun SetlistState.renameField(stringProvider: StringProvider): ListModel {
    val currentName = (setlist as? LCE.Content)?.data?.name.orEmpty()
    return EditTextListModel(
        id = RENAME_EDIT_TEXT_ID,
        header = stringProvider.getString(VglsStringId.CTA_SETLIST_RENAME),
        hint = stringProvider.getString(VglsStringId.SETLIST_RENAME_HINT),
        initialText = if (isDefaultSetlistName(currentName, stringProvider)) "" else currentName,
        submitLabel = stringProvider.getString(VglsStringId.SETLIST_RENAME_SUBMIT),
        cancelLabel = stringProvider.getString(VglsStringId.SETLIST_RENAME_CANCEL),
        allowEmpty = false,
        autoFocus = true,
    )
}

private fun SetlistState.deleteConfirmation(stringProvider: StringProvider): ListModel =
    ConfirmationListModel(
        id = DELETE_CONFIRM_ID,
        header = stringProvider.getString(VglsStringId.SETLIST_DELETE_HEADER),
        bodyText = stringProvider.getString(VglsStringId.SETLIST_DELETE_BODY),
        confirmLabel = stringProvider.getString(VglsStringId.SETLIST_DELETE_CONFIRM),
        cancelLabel = stringProvider.getString(VglsStringId.SETLIST_DELETE_CANCEL),
    )

/**
 * True when [name] is still an auto-assigned default: [VglsStringId.SETLIST_DEFAULT_NAME] applied to
 * some number. Derived from the string resource itself, so a translation that moves or reshapes the
 * number still matches.
 */
internal fun isDefaultSetlistName(name: String, stringProvider: StringProvider): Boolean {
    val sample = stringProvider.getStringOneInt(VglsStringId.SETLIST_DEFAULT_NAME, DEFAULT_NAME_SAMPLE)
    val marker = DEFAULT_NAME_SAMPLE.toString()
    val before = sample.substringBefore(marker)
    val after = sample.substringAfter(marker)
    return Regex(Regex.escape(before) + "[0-9]+" + Regex.escape(after)).matches(name)
}

private const val DEFAULT_NAME_SAMPLE = 987_654_321
