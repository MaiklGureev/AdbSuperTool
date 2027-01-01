package ru.gureev.feature.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.AppIconButton
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.UiGlyph
import ru.gureev.shared.components.UiIcon
import java.awt.Canvas

@Composable
internal fun ScreenMirrorPanel(
    processId: Long,
    onDetach: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface) {
        Column {
            if (showHeader) {
                Row(
                    Modifier.fillMaxWidth().height(UiDimensions.mirrorHeaderHeight).padding(horizontal = UiDimensions.spacing16),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(message("screen.panel"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    AppIconButton(
                        onDetach,
                        Modifier.semantics { contentDescription = message("screen.detach") },
                    ) { UiIcon(UiGlyph.Detach) }
                    AppIconButton(
                        onStop,
                        Modifier.semantics { contentDescription = message("screen.stop") },
                    ) { UiIcon(UiGlyph.Close) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
                EmbeddedScrcpyWindow(processId, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun EmbeddedScrcpyWindow(processId: Long, modifier: Modifier) {
    val canvas = remember(processId) { Canvas().apply { background = java.awt.Color.BLACK } }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var attempt by remember(processId) { mutableStateOf(0) }

    LaunchedEffect(processId) {
        var retries = 0
        while (!ScrcpyEmbedding.isAttached(processId) && retries < 40) {
            delay(100)
            attempt++
            retries++
        }
    }
    SwingPanel(
        background = Color.Black,
        factory = { canvas },
        modifier = modifier.onSizeChanged { size = it },
        update = {
            if (attempt >= 0) ScrcpyEmbedding.attach(processId, canvas, size.width, size.height)
        },
    )
    DisposableEffect(processId, canvas) {
        onDispose { ScrcpyEmbedding.detach(processId) }
    }
}
