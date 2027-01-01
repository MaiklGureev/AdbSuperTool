package ru.gureev.feature.files

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.UiGlyph
import ru.gureev.shared.components.UiIcon
import ru.gureev.shared.components.ButtonIcon
import ru.gureev.shared.components.AppSearchInput
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppIconButton as IconButton
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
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
import ru.gureev.model.DeviceFile
import ru.gureev.model.DeviceFileKind
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Field
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.chooseExportDirectory
import ru.gureev.shared.components.chooseFile
import ru.gureev.feature.files.FileBrowserState
import ru.gureev.workbench.WorkbenchState

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun FilesPage(
    model: FilesViewModel,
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
            Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing6), verticalAlignment = Alignment.CenterVertically) {
                NavigationButton(UiGlyph.Back, message("files.back"), controls && files.canGoBack, model::backDirectory)
                NavigationButton(UiGlyph.Forward, message("files.forward"), controls && files.canGoForward, model::forwardDirectory)
                NavigationButton(UiGlyph.Up, message("files.up"), controls && files.path != "/", model::parentDirectory)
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
                        modifier = Modifier.weight(1f).height(UiDimensions.fieldHeight),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(UiDimensions.borderWidth, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        FileBreadcrumbs(model, files, controls, Modifier.fillMaxSize())
                    }
                }
                NavigationButton(UiGlyph.Refresh, message("common.refreshList"), controls, model::refreshFiles)
                AppSearchInput(
                    value = filterInput,
                    onValueChange = { filterInput = it },
                    label = message("files.filter"),
                    modifier = Modifier.width(UiDimensions.filesFilterWidth).focusRequester(filterFocus),
                    hint = message("files.filterHint"),
                    enabled = files.entries.isNotEmpty(),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing4)) {
                Button({
                    chooseFile(message("files.push"), false)?.let(model::pushFile)
                }, enabled = controls) {
                    ButtonIcon(UiGlyph.Import)
                    Text(message("files.push"))
                }
                OutlinedButton({ create = true }, enabled = controls) {
                    ButtonIcon(UiGlyph.Add)
                    Text(message("files.createFolder"))
                }
                OutlinedButton(
                    { download(selectedEntries) },
                    enabled = controls && selectedEntries.isNotEmpty(),
                ) {
                    ButtonIcon(UiGlyph.Export)
                    Text(message("files.pull"))
                }
                OutlinedButton(
                    { delete = selectedEntries },
                    enabled = controls && selectedEntries.isNotEmpty(),
                ) {
                    ButtonIcon(UiGlyph.Delete)
                    Text(message("files.delete"), color = MaterialTheme.colorScheme.error)
                }
                var actionsExpanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        { actionsExpanded = true },
                        enabled = controls && (selected != null || files.clipboard != null),
                    ) {
                        ButtonIcon(UiGlyph.More)
                        Text(message("files.more"))
                    }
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
                    {
                        ButtonIcon(UiGlyph.Visible)
                        Text(message("files.hidden"))
                    },
                    modifier = Modifier.height(UiDimensions.controlHeight),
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
                    OutlinedButton({ model.deleteFiles(selection); delete = null }, danger = true) {
                        Text(message("files.delete"))
                    }
                },
                dismissButton = { OutlinedButton({ delete = null }) { Text(message("common.cancel")) } },
            )
        }
    }
}

@Composable
private fun NavigationButton(glyph: UiGlyph, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(UiDimensions.filesNavigationButtonSize).semantics { contentDescription = description },
    ) { UiIcon(glyph) }
}

@Composable
private fun FileBreadcrumbs(model: FilesViewModel, files: FileBrowserState, controls: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(start = UiDimensions.spacing6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Breadcrumb("/", "/", controls, model::openDirectory)
        var target = ""
        for (segment in files.path.split('/').filter(String::isNotEmpty)) {
            target += "/$segment"
            UiIcon(UiGlyph.ChevronRight, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Breadcrumb(segment, target, controls, model::openDirectory)
        }
    }
}

@Composable
private fun Breadcrumb(label: String, path: String, enabled: Boolean, open: (String) -> Unit) {
    OutlinedButton(
        onClick = { open(path) },
        enabled = enabled,
        modifier = Modifier.height(UiDimensions.filesBreadcrumbHeight),
        contentPadding = PaddingValues(horizontal = UiDimensions.spacing6),
    ) { Text(label, maxLines = 1) }
}

@Composable
private fun QuickAccess(model: FilesViewModel, controls: Boolean) {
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
            OutlinedButton(
                onClick = { model.openDirectory(path) },
                enabled = controls,
                modifier = Modifier.height(UiDimensions.filesBreadcrumbHeight),
                contentPadding = PaddingValues(horizontal = UiDimensions.spacing8),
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
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = UiDimensions.spacing10),
        horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(
            state = selectionState,
            onClick = onToggleAll,
            enabled = enabled && entries.isNotEmpty(),
            modifier = Modifier.size(UiDimensions.filesCheckboxSize).semantics { contentDescription = message("files.selectAll") },
        )
        Spacer(Modifier.width(UiDimensions.spacing24))
        Text(message("files.name"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text(message("files.size"), Modifier.width(UiDimensions.filesSizeColumnWidth), style = MaterialTheme.typography.labelMedium)
        Text(message("files.modified"), Modifier.width(UiDimensions.filesModifiedColumnWidth), style = MaterialTheme.typography.labelMedium)
        Text(message("files.permissions"), Modifier.width(UiDimensions.filesPermissionsColumnWidth), style = MaterialTheme.typography.labelMedium)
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
            Modifier.heightIn(min = UiDimensions.filesRowMinimumHeight).padding(horizontal = UiDimensions.spacing10),
            horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() },
                enabled = enabled,
                modifier = Modifier.size(UiDimensions.filesCheckboxSize).semantics { contentDescription = file.name },
            )
            UiIcon(
                fileGlyph(file),
                Modifier.width(UiDimensions.filesIconColumnWidth),
                color = if (file.isDirectory) colors.primary else colors.onSurfaceVariant,
            )
            Text(
                if (file.linkTarget == null) file.name else "${file.name} → ${file.linkTarget}",
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(formatFileSize(file), Modifier.width(UiDimensions.filesSizeColumnWidth), style = MaterialTheme.typography.bodySmall)
            Text(file.modified, Modifier.width(UiDimensions.filesModifiedColumnWidth), style = MaterialTheme.typography.bodySmall)
            Text(
                file.permissions,
                Modifier.width(UiDimensions.filesPermissionsColumnWidth),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

private fun fileGlyph(file: DeviceFile): UiGlyph = when (file.kind) {
    DeviceFileKind.Directory -> UiGlyph.Folder
    DeviceFileKind.Link -> UiGlyph.Link
    DeviceFileKind.Other -> UiGlyph.File
    DeviceFileKind.File -> when (file.name.substringAfterLast('.', "").lowercase()) {
        "apk", "apks", "xapk", "zip", "tar", "gz", "7z", "rar" -> UiGlyph.Archive
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> UiGlyph.Image
        "db", "sqlite", "sqlite3" -> UiGlyph.Database
        else -> UiGlyph.File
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
        confirmButton = { OutlinedButton({ onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { OutlinedButton(onDismiss) { Text(message("common.cancel")) } },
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
