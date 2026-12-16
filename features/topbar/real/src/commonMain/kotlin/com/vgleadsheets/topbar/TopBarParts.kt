package com.vgleadsheets.topbar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.ui.composables.TopBarColors
import net.sigmabeta.sage.ui.composables.text

/** The app's top-bar colours: the background at rest, the primary container once scrolled. */
@Composable
fun vglsTopBarColors(): TopBarColors = TopBarColors(
    container = MaterialTheme.colorScheme.background,
    scrolledContainer = MaterialTheme.colorScheme.primaryContainer,
    title = MaterialTheme.colorScheme.onBackground,
)

/**
 * The top bar's centred title over its subtitle, for the screen's [model]. With no model, or no
 * title in it, it shows the app's name.
 */
@Composable
fun TopBarTitle(model: TitleBarModel?) {
    Column(
        modifier = Modifier.animateContentSize()
    ) {
        Crossfade(
            targetState = model?.title,
            label = "Title Animation",
        ) {
            Text(
                text = it ?: VglsStringId.APP_NAME.text(),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
            )
        }

        val subtitle = model?.subtitle
        if (subtitle != null) {
            AnimatedVisibility(
                visible = subtitle.isNotEmpty(),
                label = "Subtitle Animation",
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = TextUnit(SIZE_TEXT_SMALL, TextUnitType.Sp)
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                )
            }
        }
    }
}

/** The top bar's action: the selected part's id, which opens the part picker. */
@Composable
fun PartPickerAction(
    selectedPart: String?,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 4.dp)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Crossfade(
            targetState = selectedPart,
            label = "Title Animation",
        ) {
            Text(
                text = it ?: "",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = TextUnit(SIZE_TEXT_LARGE, TextUnitType.Sp)
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val SIZE_TEXT_SMALL = 12.0f
private const val SIZE_TEXT_LARGE = 16.0f
