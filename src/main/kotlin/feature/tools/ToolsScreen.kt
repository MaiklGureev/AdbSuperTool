package ru.gureev.feature.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ru.gureev.model.Tool
import ru.gureev.shared.AppInfo
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import ru.gureev.shared.components.StatusLabel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.UiDimensions
import ru.gureev.workbench.WorkbenchState
import java.awt.Desktop as SystemDesktop

@Composable
internal fun ToolsPage(
    model: ToolsViewModel,
    state: WorkbenchState,
    busy: Boolean,
    onShowAdbVersion: () -> Unit,
    openConsole: () -> Unit,
) {
    Panel(message("tools.panel")) {
        Tool.entries.forEachIndexed { index, tool ->
            if (index > 0) HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = UiDimensions.toolsRowMinimumHeight),
                horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing12), verticalAlignment = Alignment.CenterVertically,
            ) {
                val path = state.paths[tool]
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing4)) {
                    Text(
                        when (tool) {
                            Tool.Adb -> message("tools.adb")
                            Tool.Scrcpy -> message("tools.scrcpy")
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    SupportingText(path?.toString() ?: message("tools.notInstalled"))
                }
                StatusLabel(if (path == null) message("tools.notReady") else message("tools.ready"), path != null)
                if (path == null) Button({ model.install(tool) }, enabled = !busy) { Text(message("tools.download")) }
                else if (tool == Tool.Adb) OutlinedButton({
                    openConsole()
                    onShowAdbVersion()
                }, enabled = !busy) { Text(message("tools.version")) }
            }
        }
    }
    Panel(message("tools.journal")) {
        SelectionContainer { SupportingText(model.logDirectory.toString()) }
        OutlinedButton(model::openLogDirectory, enabled = !busy && SystemDesktop.isDesktopSupported()) { Text(message("tools.openJournal")) }
    }
    Panel(message("app.about")) {
        Text(message("app.name"), style = MaterialTheme.typography.titleSmall)
        SupportingText(message("app.version", AppInfo.version))
        OutlinedButton(
            onClick = model::openRepository,
            enabled = !busy && SystemDesktop.isDesktopSupported(),
            contentPadding = PaddingValues(UiDimensions.none),
        ) { Text(AppInfo.REPOSITORY) }
    }
}
