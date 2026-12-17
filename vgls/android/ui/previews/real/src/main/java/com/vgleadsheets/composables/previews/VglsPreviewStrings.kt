package com.vgleadsheets.composables.previews

import androidx.compose.runtime.Composable
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.strings.generated.resources.Res
import com.vgleadsheets.strings.generated.resources.allStringResources
import net.sigmabeta.sage.testing.screenshot.rememberPreviewStringProvider
import net.sigmabeta.sage.ui.SageComponentStringId
import net.sigmabeta.sage.ui.SageStringId
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.stringResourceKey
import org.jetbrains.compose.resources.stringResource

/**
 * Compose-side `StringProvider` for `@Preview` / Paparazzi (Android only). Reads each string
 * through the `@Composable` `stringResource` API — the same Compose-resource source the apps use —
 * so previews resolve real text without a `suspend`/`runBlocking` preload.
 *
 * SAGE's [rememberPreviewStringProvider] supplies the classpath `LocalResourceReader` that
 * `stringResource` needs under Paparazzi and probes the classpath once, falling back to each id's
 * name when the resources aren't reachable (Android Studio's Layoutlib previews). The running apps
 * never reach here; they preload via [com.vgleadsheets.strings.loadVglsStrings].
 */
@Composable
fun rememberVglsStringProvider(): StringProvider {
    val ids: List<SageStringId> = VglsStringId.entries + SageComponentStringId.entries
    return rememberPreviewStringProvider(
        probePath = SENTINEL_RESOURCE_PATH,
        ids = ids,
    ) { id ->
        stringResource(Res.allStringResources.getValue(id.stringResourceKey()))
    }
}

/** Single .cvr we probe before composition decides which provider to install. */
private const val SENTINEL_RESOURCE_PATH =
    "composeResources/com.vgleadsheets.strings.generated.resources/values/strings.commonMain.cvr"
