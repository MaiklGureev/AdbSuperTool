package ru.gureev.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.ui.components.ActivityText
import ru.gureev.ui.components.Panel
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
        Row {
            Navigation(page, state.theme, { page = it }, model::theme)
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
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                PageTitle(page)
                                when (page) {
                                    Page.Devices -> DevicesPage(model, state, busy)
                                    Page.Apps -> AppsPage(model, state, controls)
                                    Page.Logs -> Unit
                                    Page.Screen -> ScreenPage(model, state, ready)
                                    Page.Files -> FilesPage(model, controls)
                                    Page.Diagnostics -> DiagnosticsPage(model, controls)
                                    Page.Console -> ConsolePage(model, state, busy)
                                    Page.Tools -> ToolsPage(model, state, busy) { page = Page.Console }
                                }
                                if (state.output.isNotBlank()) {
                                    Panel(message("output.panel")) {
                                        OutlinedButton({
                                            chooseFile(message("output.save"), true, "adb-output.txt")?.let {
                                                model.exportOutput(it)
                                            }
                                        }, enabled = !busy) { Text(message("output.save")) }
                                        SelectionContainer {
                                            Text(
                                                state.output, Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                                                fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { ActivityText(state.activity) }
                        if (busy) TextButton(model::stopTask) { Text(message("common.cancel")) }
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
        }
    }
}
