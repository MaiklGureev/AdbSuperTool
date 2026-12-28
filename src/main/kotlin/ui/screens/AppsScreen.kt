package ru.gureev.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.gureev.model.AndroidApp
import ru.gureev.shared.Messages.message
import ru.gureev.shared.PackageNames
import ru.gureev.ui.components.Field
import ru.gureev.ui.components.Panel
import ru.gureev.ui.components.SupportingText
import ru.gureev.ui.components.chooseApkPaths
import ru.gureev.ui.components.chooseExportDirectory
import ru.gureev.viewmodel.AppAction
import ru.gureev.viewmodel.WorkbenchState
import ru.gureev.viewmodel.WorkbenchViewModel

@Composable
internal fun AppsPage(model: WorkbenchViewModel, state: WorkbenchState, controls: Boolean) {
    val serial = state.device?.serial
    var selected by remember(serial) { mutableStateOf("") }
    var checked by remember(serial) { mutableStateOf(emptySet<String>()) }
    var search by remember { mutableStateOf("") }
    var requested by remember(serial) { mutableStateOf(false) }
    var confirmation by remember(serial) { mutableStateOf<AppAction?>(null) }
    val exportable = checked.intersect(state.apps.map(AndroidApp::packageName).toSet())
    val appSelected = controls && PackageNames.isValid(selected)
    val selectedApp = state.apps.firstOrNull { it.packageName == selected }
    LaunchedEffect(controls, serial) {
        if (controls && !requested && state.apps.isEmpty()) {
            requested = true
            model.refreshApps()
        }
    }
    val matches = state.apps.filter { it.displayName.contains(search.trim(), ignoreCase = true) }
    val groups = matches.groupBy(AndroidApp::system)
    Panel(message("apps.panel")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({
                val picks = chooseApkPaths()
                if (picks.isNotEmpty()) model.importApks(picks)
            }, enabled = controls) { Text(message("apps.import")) }
            OutlinedButton({
                chooseExportDirectory()?.let { model.exportApks(exportable, it) }
            }, enabled = controls && exportable.isNotEmpty()) { Text(message("apps.export", exportable.size)) }
            TextButton(model::refreshApps, enabled = controls) { Text(message("common.refreshList")) }
        }
        SupportingText(message("apps.importHelp"))
        Field(search, { search = it }, message("apps.search"), Modifier.fillMaxWidth())
        if (matches.isEmpty()) {
            SupportingText(if (search.isNotBlank()) message("common.noMatches") else message("apps.selectDevice"))
        } else {
            TextButton(
                { checked = if (matches.all { it.packageName in checked }) checked - matches.map(AndroidApp::packageName).toSet()
                    else checked + matches.map(AndroidApp::packageName) },
                enabled = controls,
            ) {
                Text(if (matches.all { it.packageName in checked }) message("apps.clearSelection") else message("apps.selectAll"))
            }
            LazyColumn(Modifier.fillMaxWidth().height(240.dp).clip(MaterialTheme.shapes.small)) {
                for (system in listOf(false, true)) {
                    val group = groups[system].orEmpty()
                    if (group.isEmpty()) continue
                    item(key = "group-$system") {
                        Text(
                            if (system) message("apps.systemGroup", group.size) else message("apps.userGroup", group.size),
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    items(group, key = AndroidApp::packageName) { app ->
                        Surface(
                            onClick = { selected = app.packageName },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (selected == app.packageName) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val marked = app.packageName in checked
                                Checkbox(marked, { value ->
                                    checked = if (value) checked + app.packageName else checked - app.packageName
                                }, enabled = controls, modifier = Modifier.semantics {
                                    contentDescription = message("apps.selectForExport", app.packageName)
                                })
                                Text(app.displayName, Modifier.weight(1f).padding(end = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
    Field(selected, { selected = it }, message("apps.packageName"), Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ model.runAppAction(AppAction.Launch, selected) }, enabled = appSelected) { Text(message("apps.launch")) }
        OutlinedButton({ model.runAppAction(AppAction.Stop, selected) }, enabled = appSelected) { Text(message("apps.stop")) }
        OutlinedButton({ model.runAppAction(AppAction.Details, selected) }, enabled = appSelected) { Text(message("apps.details")) }
        OutlinedButton({ model.runAppAction(AppAction.ApkPaths, selected) }, enabled = appSelected) { Text(message("apps.apkPath")) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ confirmation = AppAction.ClearData }, enabled = appSelected) { Text(message("apps.clearData")) }
        TextButton({ confirmation = AppAction.Uninstall }, enabled = appSelected) { Text(message("apps.uninstall")) }
    }
    confirmation?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(action.title) },
            text = { Text(selectedApp?.displayName ?: selected) },
            confirmButton = {
                TextButton({
                    model.runAppAction(action, selected)
                    confirmation = null
                }) { Text(message("common.confirm")) }
            },
            dismissButton = { TextButton({ confirmation = null }) { Text(message("common.cancel")) } },
        )
    }
}
