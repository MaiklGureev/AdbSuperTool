package ru.gureev.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import ru.gureev.ui.components.AppControlHeight
import ru.gureev.ui.components.AppButton as Button
import ru.gureev.ui.components.AppFilterChip as FilterChip
import ru.gureev.ui.components.AppIconButton as IconButton
import ru.gureev.ui.components.AppOutlinedButton as OutlinedButton
import ru.gureev.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.gureev.model.DeviceFile
import ru.gureev.model.DeviceFileKind
import ru.gureev.shared.Messages.message
import ru.gureev.ui.components.Field
import ru.gureev.ui.components.Panel
import ru.gureev.ui.components.SupportingText
import ru.gureev.ui.components.chooseExportDirectory
import ru.gureev.ui.components.chooseFile
import ru.gureev.viewmodel.FileBrowserState
import ru.gureev.viewmodel.WorkbenchState
import ru.gureev.viewmodel.WorkbenchViewModel

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun FilesPage(
    model: WorkbenchViewModel,
    state: WorkbenchState,
    controls: Boolean,
    modifier: Modifier = Modifier,
) {
    val files = state.files
    val serial = state.device?.serial
    var requested by remember(serial) { mutableStateOf(false) }
    var pathInput by remember(files.path) { mutableStateOf(files.path) }
    var editPath by remember(serial) { mutableStateOf(false) }
    var filterInput by remember(files.path) { mutableStateOf("") }
    var showHidden by remember(serial) { mutableStateOf(false) }
    var create by remember(serial) { mutableStateOf(false) }
    var rename by remember(serial) { mutableStateOf<DeviceFile?>(null) }
    var delete by remember(serial) { mutableStateOf<List<DeviceFile>?>(null) }
    var contextMenuFor by remember(files.path) { mutableStateOf<DeviceFile?>(null) }
    val pageFocus = remember { FocusRequester() }
    val pathFocus = remember { FocusRequester() }
    val filterFocus = remember { FocusRequester() }
    val filteredEntries = remember(files.entries, showHidden, filterInput) {
        val query = filterInput.trim()
        files.entries.filter { file ->
            (showHidden || !file.name.startsWith('.')) && file.name.contains(query, ignoreCase = true)
        }
    }
    val selectedEntries = remember(files.entries, files.selectedNames) {
        files.entries.filter { it.name in files.selectedNames }
    }
    val selected = remember(selectedEntries) { selectedEntries.singleOrNull() }
    val download: (List<DeviceFile>) -> Unit = { selection ->
        if (selection.size == 1) {
            val file = selection.single()
            chooseFile(message("files.pull"), true, file.name)?.let { model.pullFile(file, it) }
        } else if (selection.isNotEmpty()) {
            chooseExportDirectory()?.let { model.pullFiles(selection, it) }
        }
    }

    LaunchedEffect(serial, controls) {
        if (controls && !requested && !files.loaded) {
            requested = true
            model.openDirectory(files.path)
        }
    }
    LaunchedEffect(Unit) { pageFocus.requestFocus() }
    LaunchedEffect(editPath) { if (editPath) pathFocus.requestFocus() }

    Column(
        modifier.fillMaxWidth().focusRequester(pageFocus).focusable().onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed) return@onPreviewKeyEvent false
            when (event.key) {
                Key.L -> {
                    pathInput = files.path
                    editPath = true
                    true
                }
                Key.F -> {
                    filterFocus.requestFocus()
                    true
                }
                else -> false
            }
        },
    ) {
        Panel(null, Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                NavigationButton("←", message("files.back"), controls && files.canGoBack, model::backDirectory)
                NavigationButton("→", message("files.forward"), controls && files.canGoForward, model::forwardDirectory)
                NavigationButton("↑", message("files.up"), controls && files.path != "/", model::parentDirectory)
                if (editPath) {
                    Field(
                        pathInput, { pathInput = it }, message("files.devicePath"),
                        Modifier.weight(1f).focusRequester(pathFocus), enabled = controls,
                        hint = message("files.devicePathHint"),
                        onSubmit = {
                            if (controls && pathInput.isNotBlank()) {
                                editPath = false
                                model.openDirectory(pathInput)
                            }
                        },
                    )
                } else {
                    Surface(
                        onClick = { editPath = true },
                        modifier = Modifier.weight(1f).height(AppControlHeight),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        FileBreadcrumbs(model, files, controls, Modifier.fillMaxSize())
                    }
                }
                NavigationButton("↻", message("common.refreshList"), controls, model::refreshFiles)
                OutlinedTextField(
                    value = filterInput,
                    onValueChange = { filterInput = it },
                    modifier = Modifier.width(240.dp).height(AppControlHeight).focusRequester(filterFocus)
                        .semantics { contentDescription = message("files.filter") },
                    enabled = files.entries.isNotEmpty(),
                    placeholder = {
                        Text(
                            "⌕ ${message("files.filter")}: ${message("files.filterHint")}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button({
                    chooseFile(message("files.push"), false)?.let(model::pushFile)
                }, enabled = controls) { Text("↑ ${message("files.push")}") }
                OutlinedButton({ create = true }, enabled = controls) { Text("+ ${message("files.createFolder")}") }
                OutlinedButton(
                    { download(selectedEntries) },
                    enabled = controls && selectedEntries.isNotEmpty(),
                ) { Text("↓ ${message("files.pull")}") }
                OutlinedButton(
                    { delete = selectedEntries },
                    enabled = controls && selectedEntries.isNotEmpty(),
                ) { Text("🗑 ${message("files.delete")}", color = MaterialTheme.colorScheme.error) }
                var actionsExpanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        { actionsExpanded = true },
                        enabled = controls && (selected != null || files.clipboard != null),
                    ) { Text("⋯ ${message("files.more")}") }
                    DropdownMenu(actionsExpanded, { actionsExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(message("files.copy")) },
                            onClick = { actionsExpanded = false; selected?.let(model::copyFile) },
                            enabled = selected != null,
                        )
                        DropdownMenuItem(
                            text = { Text(message("files.paste")) },
                            onClick = { actionsExpanded = false; model.pasteFile() },
                            enabled = files.clipboard != null,
                        )
                        DropdownMenuItem(
                            text = { Text(message("files.rename")) },
                            onClick = { actionsExpanded = false; rename = selected },
                            enabled = selected != null,
                        )
                    }
                }
                FilterChip(
                    showHidden,
                    { showHidden = !showHidden },
                    { Text("👁 ${message("files.hidden")}") },
                    modifier = Modifier.height(AppControlHeight),
                    enabled = files.entries.isNotEmpty(),
                )
            }
            QuickAccess(model, controls)
            if (files.clipboard != null) {
                SupportingText(message("files.clipboard", files.clipboard.name))
            }
            when {
                files.entries.isEmpty() -> SupportingText(message(if (files.loaded) "files.empty" else "files.notLoaded"))
                filteredEntries.isEmpty() -> SupportingText(message("common.noMatches"))
                else -> {
                    FileHeader(
                        entries = filteredEntries,
                        selectedNames = files.selectedNames,
                        enabled = controls,
                        onToggleAll = {
                            val visibleNames = filteredEntries.mapTo(HashSet()) { it.name }
                            val allSelected = visibleNames.all { it in files.selectedNames }
                            model.selectFiles(
                                if (allSelected) files.selectedNames - visibleNames
                                else files.selectedNames + visibleNames,
                            )
                        },
                    )
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        itemsIndexed(filteredEntries, key = { _, file -> file.name }) { index, file ->
                            Box {
                                val contextSelection = if (file.name in files.selectedNames) selectedEntries else listOf(file)
                                FileRow(
                                    file = file,
                                    selected = file.name in files.selectedNames,
                                    striped = index % 2 == 1,
                                    enabled = controls,
                                    onSelect = { contextMenuFor = null; model.selectFile(file) },
                                    onToggle = { contextMenuFor = null; model.toggleFileSelection(file) },
                                    onOpen = { contextMenuFor = null; model.openFile(file) },
                                    onContextMenu = { model.selectFileForContext(file); contextMenuFor = file },
                                )
                                DropdownMenu(contextMenuFor == file, { contextMenuFor = null }) {
                                    if (file.isDirectory) {
                                        DropdownMenuItem(
                                            text = { Text(message("files.open")) },
                                            onClick = { contextMenuFor = null; model.openFile(file) },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(message("files.copy")) },
                                        onClick = { contextMenuFor = null; model.copyFile(file) },
                                        enabled = contextSelection.size == 1,
                                    )
                                    if (files.clipboard != null) {
                                        DropdownMenuItem(
                                            text = { Text(message("files.paste")) },
                                            onClick = { contextMenuFor = null; model.pasteFile() },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(message("files.rename")) },
                                        onClick = { contextMenuFor = null; rename = file },
                                        enabled = contextSelection.size == 1,
                                    )
                                    DropdownMenuItem(
                                        text = { Text(message("files.pull")) },
                                        onClick = { contextMenuFor = null; download(contextSelection) },
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(message("files.delete"), color = MaterialTheme.colorScheme.error) },
                                        onClick = { contextMenuFor = null; delete = contextSelection },
                                    )
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SupportingText(message("files.objectsStatus", files.entries.size, selectedEntries.size))
                        files.availableSpace?.let { available ->
                            SupportingText(message("files.freeSpace", files.path, formatSize(available)))
                        }
                    }
                }
            }
        }

        if (create) {
            FileNameDialog(
                title = message("files.createFolder"),
                initial = "",
                confirm = message("files.createFolder"),
                hint = message("files.folderNameHint"),
                onDismiss = { create = false },
                onConfirm = { model.createDirectory(it); create = false },
            )
        }
        rename?.let { file ->
            FileNameDialog(
                title = message("files.rename"),
                initial = file.name,
                confirm = message("files.rename"),
                hint = message("files.fileNameHint"),
                onDismiss = { rename = null },
                onConfirm = { model.renameFile(file, it); rename = null },
            )
        }
        delete?.let { selection ->
            AlertDialog(
                onDismissRequest = { delete = null },
                title = { Text(message("files.delete")) },
                text = {
                    Text(
                        if (selection.size == 1) message("files.deleteConfirm", selection.single().name)
                        else message("files.deleteSelectedConfirm", selection.size),
                    )
                },
                confirmButton = {
                    TextButton({ model.deleteFiles(selection); delete = null }, danger = true) {
                        Text(message("files.delete"))
                    }
                },
                dismissButton = { TextButton({ delete = null }) { Text(message("common.cancel")) } },
            )
        }
    }
}

@Composable
private fun NavigationButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp).semantics { contentDescription = description },
    ) { Text(symbol, style = MaterialTheme.typography.titleLarge) }
}

@Composable
private fun FileBreadcrumbs(model: WorkbenchViewModel, files: FileBrowserState, controls: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Breadcrumb("/", "/", controls, model::openDirectory)
        var target = ""
        for (segment in files.path.split('/').filter(String::isNotEmpty)) {
            target += "/$segment"
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Breadcrumb(segment, target, controls, model::openDirectory)
        }
    }
}

@Composable
private fun Breadcrumb(label: String, path: String, enabled: Boolean, open: (String) -> Unit) {
    TextButton(
        onClick = { open(path) },
        enabled = enabled,
        modifier = Modifier.height(32.dp),
        contentPadding = PaddingValues(horizontal = 6.dp),
    ) { Text(label, maxLines = 1) }
}

@Composable
private fun QuickAccess(model: WorkbenchViewModel, controls: Boolean) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message("files.quickAccess"), style = MaterialTheme.typography.labelMedium)
        val locations = listOf(
            "/sdcard" to "/sdcard",
            "Download" to "/sdcard/Download",
            "DCIM" to "/sdcard/DCIM",
            "/data/local/tmp" to "/data/local/tmp",
            "/system" to "/system",
        )
        for ((label, path) in locations) {
            TextButton(
                onClick = { model.openDirectory(path) },
                enabled = controls,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
private fun FileHeader(
    entries: List<DeviceFile>,
    selectedNames: Set<String>,
    enabled: Boolean,
    onToggleAll: () -> Unit,
) {
    val selectedCount = entries.count { it.name in selectedNames }
    val selectionState = when {
        selectedCount == 0 -> ToggleableState.Off
        selectedCount == entries.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(
            state = selectionState,
            onClick = onToggleAll,
            enabled = enabled && entries.isNotEmpty(),
            modifier = Modifier.size(34.dp).semantics { contentDescription = message("files.selectAll") },
        )
        Spacer(Modifier.width(24.dp))
        Text(message("files.name"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text(message("files.size"), Modifier.width(82.dp), style = MaterialTheme.typography.labelMedium)
        Text(message("files.modified"), Modifier.width(128.dp), style = MaterialTheme.typography.labelMedium)
        Text(message("files.permissions"), Modifier.width(104.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun FileRow(
    file: DeviceFile,
    selected: Boolean,
    striped: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onContextMenu: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().graphicsLayer {
            alpha = if (file.name.startsWith('.')) 0.58f else 1f
        }.hoverable(interactionSource).pointerInput(enabled, onContextMenu) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (enabled && event.type == PointerEventType.Press && event.button == PointerButton.Secondary) {
                        event.changes.forEach { it.consume() }
                        onContextMenu()
                    }
                }
            }
        }.combinedClickable(
            enabled = enabled,
            onClick = onSelect,
            onDoubleClick = onOpen,
        ),
        color = when {
            selected -> colors.primaryContainer
            hovered -> colors.surfaceContainerHigh
            striped -> colors.surfaceContainer
            else -> colors.surface
        },
    ) {
        Row(
            Modifier.heightIn(min = 34.dp).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() },
                enabled = enabled,
                modifier = Modifier.size(34.dp).semantics { contentDescription = file.name },
            )
            Text(
                fileIcon(file),
                Modifier.width(24.dp),
                color = if (file.isDirectory) colors.primary else colors.onSurfaceVariant,
            )
            Text(
                if (file.linkTarget == null) file.name else "${file.name} → ${file.linkTarget}",
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(formatFileSize(file), Modifier.width(82.dp), style = MaterialTheme.typography.bodySmall)
            Text(file.modified, Modifier.width(128.dp), style = MaterialTheme.typography.bodySmall)
            Text(
                file.permissions,
                Modifier.width(104.dp),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

private fun fileIcon(file: DeviceFile): String = when (file.kind) {
    DeviceFileKind.Directory -> "📁"
    DeviceFileKind.Link -> "🔗"
    DeviceFileKind.Other -> "▣"
    DeviceFileKind.File -> when (file.name.substringAfterLast('.', "").lowercase()) {
        "apk", "apks", "xapk", "zip", "tar", "gz", "7z", "rar" -> "📦"
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> "🖼"
        "db", "sqlite", "sqlite3" -> "▤"
        else -> "📄"
    }
}

@Composable
private fun FileNameDialog(
    title: String,
    initial: String,
    confirm: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Field(name, { name = it }, message("files.name"), Modifier.fillMaxWidth(), hint = hint) },
        confirmButton = { TextButton({ onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text(message("common.cancel")) } },
    )
}

private fun formatFileSize(file: DeviceFile): String {
    if (file.isDirectory) return "—"
    return file.size?.let(::formatSize) ?: "—"
}

private fun formatSize(size: Long): String {
    if (size < 1024) return "$size Б"
    val units = listOf("КБ", "МБ", "ГБ", "ТБ")
    var value = size.toDouble()
    var unit = -1
    do {
        value /= 1024
        unit++
    } while (value >= 1024 && unit < units.lastIndex)
    return "%.1f %s".format(value, units[unit])
}
