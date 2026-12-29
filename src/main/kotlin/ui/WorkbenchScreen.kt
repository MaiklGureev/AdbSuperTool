package ru.gureev.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.awt.Cursor
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.ui.components.ActivityText
import ru.gureev.ui.components.AppCompactControlHeight
import ru.gureev.ui.components.AppTextButton as TextButton
import ru.gureev.ui.components.OutputPanel
import ru.gureev.ui.components.ScreenMirrorPanel
import ru.gureev.ui.components.StatusLabel
import ru.gureev.ui.components.chooseFile
import ru.gureev.ui.screens.*
import ru.gureev.viewmodel.Activity
import ru.gureev.viewmodel.WorkbenchState
import ru.gureev.viewmodel.WorkbenchViewModel

@Composable
internal fun WorkbenchScreen(model: WorkbenchViewModel, state: WorkbenchState) {
    var page by remember { mutableStateOf(Page.Devices) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val minimumMirrorWidth = 280.dp
            val maximumMirrorWidth = (maxWidth * 0.75f).coerceAtLeast(minimumMirrorWidth)
            var mirrorWidth by remember { mutableStateOf(340.dp) }
            val currentMirrorWidth = mirrorWidth.coerceIn(minimumMirrorWidth, maximumMirrorWidth)
            Row {
                Navigation(page, state.theme, state.language, { page = it }, model::theme, model::language)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                DeviceBar(state, model::select)
                val busy = state.activity is Activity.Running
                val ready = state.device?.ready == true
                val controls = ready && !busy
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp)) {
                    key(page) {
                        if (page == Page.Logs) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                PageTitle(page)
                                LogcatPage(model, state, ready)
                            }
                        } else {
                            Column(
                                Modifier.fillMaxWidth()
                                    .then(
                                        if (page == Page.Files || page == Page.Apps) Modifier.fillMaxHeight()
                                        else Modifier.verticalScroll(rememberScrollState()),
                                    )
                                    .padding(bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                PageTitle(page)
                                when (page) {
                                    Page.Devices -> DevicesPage(model, state, busy)
                                    Page.Apps -> AppsPage(model, state, ready, Modifier.weight(1f))
                                    Page.Logs -> Unit
                                    Page.Screen -> ScreenPage(model, state, ready)
                                    Page.Files -> FilesPage(model, state, ready, Modifier.weight(1f))
                                    Page.Diagnostics -> DiagnosticsPage(model, controls)
                                    Page.Console -> ConsolePage(model, state, busy)
                                    Page.Tools -> ToolsPage(model, state, busy) { page = Page.Console }
                                }
                            }
                        }
                    }
                }
                if (state.output.isNotBlank()) {
                    HorizontalDivider()
                    OutputPanel(
                        output = state.output,
                        busy = busy,
                        onSave = {
                            chooseFile(message("output.save"), true, "adb-output.txt")?.let(model::exportOutput)
                        },
                        onClear = model::clearOutput,
                    )
                }
                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { ActivityText(state.activity) }
                        if (busy) TextButton(model::stopTask, Modifier.height(AppCompactControlHeight)) { Text(message("common.cancel")) }
                        for (tool in Tool.entries) {
                            StatusLabel(
                                label = tool.title,
                                ready = tool in state.paths,
                                description = if (tool in state.paths) message("common.readyStatus") else message("common.missingStatus"),
                            )
                        }
                    }
                }
            }
                if (state.screenEmbedded && state.screenProcessId != null) {
                    ScreenMirrorResizeHandle(
                        onResize = { delta ->
                            mirrorWidth = (currentMirrorWidth - delta).coerceIn(minimumMirrorWidth, maximumMirrorWidth)
                        },
                    )
                    ScreenMirrorPanel(
                        processId = state.screenProcessId,
                        onDetach = model::detachScreen,
                        onStop = model::stopScreen,
                        modifier = Modifier.width(currentMirrorWidth).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenMirrorResizeHandle(onResize: (Dp) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val density = LocalDensity.current
    val currentOnResize by rememberUpdatedState(onResize)
    Box(
        Modifier
            .width(12.dp)
            .fillMaxHeight()
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    currentOnResize(with(density) { dragAmount.x.toDp() })
                }
            }
            .semantics { contentDescription = message("screen.resize") },
    ) {
        VerticalDivider(
            modifier = Modifier.align(Alignment.Center),
            thickness = if (hovered) 3.dp else 1.dp,
            color = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        )
    }
}
