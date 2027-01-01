package ru.gureev.workbench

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
import java.awt.Cursor
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.feature.apps.AppsPage
import ru.gureev.feature.console.ConsolePage
import ru.gureev.feature.devices.DevicesPage
import ru.gureev.feature.diagnostics.DiagnosticsPage
import ru.gureev.feature.files.FilesPage
import ru.gureev.feature.logcat.LogcatPage
import ru.gureev.feature.processes.ProcessesPage
import ru.gureev.feature.screen.ScreenMirrorPanel
import ru.gureev.feature.screen.ScreenPage
import ru.gureev.feature.tools.ToolsPage
import ru.gureev.shared.components.ActivityText
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.UiGlyph
import ru.gureev.shared.components.UiIcon
import ru.gureev.shared.components.AppIconButton
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import ru.gureev.shared.components.OutputPanel
import ru.gureev.shared.components.StatusLabel
import ru.gureev.shared.components.chooseFile

@Composable
internal fun WorkbenchScreen(model: WorkbenchViewModel, state: WorkbenchState) {
    var page by remember { mutableStateOf(Page.Devices) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val minimumMirrorWidth = UiDimensions.mirrorMinimumWidth
            val maximumMirrorWidth = (maxWidth * 0.75f).coerceAtLeast(minimumMirrorWidth)
            var mirrorWidth by remember { mutableStateOf(UiDimensions.mirrorDefaultWidth) }
            val currentMirrorWidth = mirrorWidth.coerceIn(minimumMirrorWidth, maximumMirrorWidth)
            val compact = maxWidth < UiDimensions.workbenchCompactBreakpoint
            val androidInApps = page == Page.Apps && state.screenEmbedded && state.screen.processId != null
            Row {
                Navigation(page, state.theme, state.language, { page = it }, model::theme, model::language, compact)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                DeviceBar(state, model.devices::select, compact)
                val busy = state.activity is Activity.Running
                val ready = state.device?.ready == true
                val controls = ready && !busy
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (compact) UiDimensions.contentCompactHorizontalPadding else UiDimensions.contentHorizontalPadding)) {
                    key(page) {
                        if (page == Page.Logs) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
                                PageTitle(page)
                                LogcatPage(
                                    model.logcat,
                                    state,
                                    ready,
                                    onRefreshApps = model.apps::refreshApps,
                                )
                            }
                        } else {
                            Column(
                                Modifier.fillMaxWidth()
                                    .then(
                                        if (page == Page.Files || page == Page.Apps || page == Page.Processes) Modifier.fillMaxHeight()
                                        else Modifier.verticalScroll(rememberScrollState()),
                                    )
                                    .padding(bottom = UiDimensions.contentBottomPadding),
                                verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing16),
                            ) {
                                PageTitle(page)
                                when (page) {
                                    Page.Devices -> DevicesPage(
                                        model.devices,
                                        state,
                                        busy,
                                        onInstallAdb = { model.tools.install(Tool.Adb) },
                                    )
                                    Page.Apps -> AppsPage(
                                        model = model.apps,
                                        state = state,
                                        controls = ready,
                                        modifier = Modifier.weight(1f),
                                        dockWidth = currentMirrorWidth,
                                        androidPanel = if (androidInApps) {
                                            { panelModifier ->
                                                ScreenMirrorPanel(
                                                    processId = state.screen.processId!!,
                                                    onDetach = model.screen::detachScreen,
                                                    onStop = model.screen::stopScreen,
                                                    showHeader = false,
                                                    modifier = panelModifier,
                                                )
                                            }
                                        } else null,
                                        androidResizeHandle = if (androidInApps) {
                                            {
                                                ScreenMirrorResizeHandle(
                                                    onResize = { delta ->
                                                        mirrorWidth = (currentMirrorWidth - delta).coerceIn(minimumMirrorWidth, maximumMirrorWidth)
                                                    },
                                                )
                                            }
                                        } else null,
                                        androidActions = if (androidInApps) {
                                            {
                                                AppIconButton(
                                                    model.screen::detachScreen,
                                                    Modifier.semantics { contentDescription = message("screen.detach") },
                                                ) { UiIcon(UiGlyph.Detach) }
                                                AppIconButton(
                                                    model.screen::stopScreen,
                                                    Modifier.semantics { contentDescription = message("screen.stop") },
                                                ) { UiIcon(UiGlyph.Close) }
                                            }
                                        } else null,
                                    )
                                    Page.Processes -> ProcessesPage(
                                        model = model.processes,
                                        state = state,
                                        controls = controls,
                                        onOpenLogs = { pid ->
                                            model.showProcessLogs(pid)
                                            page = Page.Logs
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Page.Logs -> Unit
                                    Page.Screen -> ScreenPage(
                                        model.screen,
                                        state,
                                        ready,
                                        onInstallScrcpy = { model.tools.install(Tool.Scrcpy) },
                                    )
                                    Page.Files -> FilesPage(model.files, state, ready, Modifier.weight(1f))
                                    Page.Diagnostics -> DiagnosticsPage(model.diagnostics, controls)
                                    Page.Console -> ConsolePage(model.console, state, busy)
                                    Page.Tools -> ToolsPage(
                                        model.tools,
                                        state,
                                        busy,
                                        onShowAdbVersion = model.console::showAdbVersion,
                                        openConsole = { page = Page.Console },
                                    )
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
                        Modifier.fillMaxWidth().heightIn(min = UiDimensions.activityBarMinHeight)
                            .padding(horizontal = UiDimensions.activityBarHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { ActivityText(state.activity) }
                        if (busy) OutlinedButton(model::stopTask, Modifier.height(UiDimensions.compactControlHeight)) { Text(message("common.cancel")) }
                    }
                }
            }
                if (!androidInApps && state.screenEmbedded && state.screen.processId != null) {
                    ScreenMirrorResizeHandle(
                        onResize = { delta ->
                            mirrorWidth = (currentMirrorWidth - delta).coerceIn(minimumMirrorWidth, maximumMirrorWidth)
                        },
                    )
                    ScreenMirrorPanel(
                        processId = state.screen.processId,
                        onDetach = model.screen::detachScreen,
                        onStop = model.screen::stopScreen,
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
            .width(UiDimensions.mirrorResizeHandleWidth)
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
            thickness = if (hovered) UiDimensions.activeDividerWidth else UiDimensions.borderWidth,
            color = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        )
    }
}
