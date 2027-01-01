package ru.gureev.feature.console

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.Field
import ru.gureev.workbench.WorkbenchState

@Composable
internal fun ConsolePage(model: ConsoleViewModel, state: WorkbenchState, busy: Boolean) {
    var input by remember { mutableStateOf("") }
    var host by remember { mutableStateOf(false) }
    Field(input, { input = it }, message("console.arguments"), Modifier.fillMaxWidth(), hint = message("console.argumentsHint"))
    Text(message("console.examples"), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8), verticalAlignment = Alignment.CenterVertically) {
        Button(
            { model.console(input, host) },
            modifier = Modifier.height(UiDimensions.controlHeight),
            enabled = input.isNotBlank() && !busy && Tool.Adb in state.paths && (host || state.device?.ready == true),
        ) { Text(message("console.execute")) }
        FilterChip(host, { host = !host }, { Text(message("console.host")) }, Modifier.height(UiDimensions.controlHeight))
        OutlinedButton(
            model::showAdbHelp,
            modifier = Modifier.height(UiDimensions.controlHeight),
            enabled = Tool.Adb in state.paths && !busy,
        ) { Text(message("console.help")) }
    }
}
