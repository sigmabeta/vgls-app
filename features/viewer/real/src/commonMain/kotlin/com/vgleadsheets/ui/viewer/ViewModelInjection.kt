package com.vgleadsheets.ui.viewer

import androidx.compose.runtime.Composable
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

@Composable
fun viewerViewModel(
    idArg: Long,
    pageArg: Long,
): ViewerViewModel = viewerViewModel(ViewerArgs.Sheet(idArg, pageArg))

/** The viewer reading the Setlist [setlistId] from its entry [entryId]. */
@Composable
fun setlistReaderViewModel(
    setlistId: Long,
    entryId: Long,
): ViewerViewModel = viewerViewModel(ViewerArgs.InSetlist(setlistId, entryId))

@Composable
private fun viewerViewModel(args: ViewerArgs): ViewerViewModel =
    assistedMetroViewModel<ViewerViewModel, ViewerViewModel.Factory> {
        create(args)
    }
