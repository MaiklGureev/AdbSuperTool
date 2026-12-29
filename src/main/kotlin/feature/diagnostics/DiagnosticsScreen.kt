package ru.gureev.feature.diagnostics

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.gureev.adb.Diagnostic
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.chooseFile

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun DiagnosticsPage(model: DiagnosticsViewModel, controls: Boolean) {
    var chosen by remember { mutableStateOf(Diagnostic.Properties) }
    Panel(message("diagnostics.sections")) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (section in Diagnostic.entries) {
                FilterChip(chosen == section, { chosen = section }, { Text(section.title) })
            }
        }
        Button({ model.diagnostics(listOf(chosen)) }, enabled = controls) { Text(message("diagnostics.collect")) }
    }
    Panel(message("diagnostics.reports")) {
        SupportingText(message("diagnostics.reportsHelp"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                chooseFile(message("diagnostics.saveAll"), true, "android-diagnostics.txt")?.let {
                    model.diagnostics(Diagnostic.entries, it)
                }
            }, enabled = controls) { Text(message("diagnostics.exportAll")) }
            OutlinedButton({
                chooseFile(message("diagnostics.saveBugreport"), true, "android-bugreport.zip")?.let(model::bugreport)
            }, enabled = controls) { Text(message("diagnostics.bugreport")) }
        }
    }
}
