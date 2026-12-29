package ru.gureev.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import ru.gureev.ui.components.AppButton as Button
import ru.gureev.ui.components.AppFilterChip as FilterChip
import ru.gureev.ui.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.ui.components.Field
import ru.gureev.viewmodel.WorkbenchState
import ru.gureev.viewmodel.WorkbenchViewModel

@Composable
internal fun ConsolePage(model: WorkbenchViewModel, state: WorkbenchState, busy: Boolean) {
    var input by remember { mutableStateOf("") }
    var host by remember { mutableStateOf(false) }
    Field(input, { input = it }, message("console.arguments"), Modifier.fillMaxWidth(), hint = message("console.argumentsHint"))
    Text(message("console.examples"), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            { model.console(input, host) },
            enabled = input.isNotBlank() && !busy && Tool.Adb in state.paths && (host || state.device?.ready == true),
        ) { Text(message("console.execute")) }
        FilterChip(host, { host = !host }, { Text(message("console.host")) })
        OutlinedButton(model::showAdbHelp, enabled = Tool.Adb in state.paths && !busy) { Text(message("console.help")) }
    }
}
