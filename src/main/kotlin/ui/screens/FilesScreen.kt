package ru.gureev.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.gureev.shared.Messages.message
import ru.gureev.ui.components.Field
import ru.gureev.ui.components.chooseFile
import ru.gureev.viewmodel.WorkbenchViewModel

@Composable
internal fun FilesPage(model: WorkbenchViewModel, controls: Boolean) {
    var remote by remember { mutableStateOf("/sdcard/Download/") }
    Field(remote, { remote = it }, message("files.devicePath"), Modifier.fillMaxWidth())
    val enabled = controls && remote.isNotBlank()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({
            model.listFiles(remote)
        }, enabled = enabled) { Text(message("files.browse")) }
        OutlinedButton({
            chooseFile(message("files.push"), false)?.let { model.pushFile(it, remote) }
        }, enabled = enabled) { Text(message("files.push")) }
        OutlinedButton({
            chooseFile(message("files.pull"), true, remote.trimEnd('/').substringAfterLast('/'))?.let {
                model.pull(remote, it)
            }
        }, enabled = enabled && !remote.endsWith('/')) { Text(message("files.pull")) }
    }
}
