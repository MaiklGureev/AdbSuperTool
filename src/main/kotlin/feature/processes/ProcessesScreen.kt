package ru.gureev.feature.processes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import ru.gureev.model.AndroidProcess
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.UiGlyph
import ru.gureev.shared.components.UiIcon
import ru.gureev.shared.components.ButtonIcon
import ru.gureev.shared.components.AppSearchInput
import ru.gureev.shared.components.AppFilledTonalButton as FilledTonalButton
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import ru.gureev.shared.components.Choices
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.chooseFile
import ru.gureev.workbench.WorkbenchState
import java.text.DateFormat
import java.util.Date

private enum class ProcessFilter(val titleKey: String) {
    All("processes.filterAll"), Apps("processes.filterApps"), System("processes.filterSystem");

    val title: String get() = message(titleKey)
}

private enum class ProcessSort(val titleKey: String) {
    Name("processes.name"), Pid("processes.pid"), ParentPid("processes.parentPid"),
    User("processes.user"), Rss("processes.rss"), State("processes.state"), CpuTime("processes.cpuTime");

    val title: String get() = message(titleKey)
}

private data class ProcessConfirmation(val process: AndroidProcess, val force: Boolean)

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
internal fun ProcessesPage(
    model: ProcessesViewModel,
    state: WorkbenchState,
    controls: Boolean,
    onOpenLogs: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val processState = state.processes
    val serial = state.device?.serial
    val ready = state.device?.ready == true
    var selectedPid by remember(serial) { mutableStateOf<Int?>(null) }
    var search by remember { mutableStateOf("") }
    var filter by remember(serial) { mutableStateOf(ProcessFilter.All) }
    var sort by remember { mutableStateOf(ProcessSort.Pid) }
    var ascending by remember { mutableStateOf(true) }
    var contextProcess by remember(serial) { mutableStateOf<AndroidProcess?>(null) }
    var confirmation by remember(serial) { mutableStateOf<ProcessConfirmation?>(null) }
    var priorityProcess by remember(serial) { mutableStateOf<AndroidProcess?>(null) }

    val visible = remember(processState.entries, search, filter, sort, ascending) {
        val query = search.trim()
        val filtered = processState.entries.filter { process ->
            val groupMatches = when (filter) {
                ProcessFilter.All -> true
                ProcessFilter.Apps -> process.isApp
                ProcessFilter.System -> !process.isApp
            }
            val searchMatches = query.isEmpty() || listOf(
                process.name,
                process.user,
                process.pid.toString(),
                process.parentPid?.toString().orEmpty(),
            ).any { it.contains(query, ignoreCase = true) }
            groupMatches && searchMatches
        }
        val comparator = when (sort) {
            ProcessSort.Name -> compareBy<AndroidProcess> { it.name.lowercase() }
            ProcessSort.Pid -> compareBy { it.pid }
            ProcessSort.ParentPid -> compareBy { it.parentPid ?: -1 }
            ProcessSort.User -> compareBy<AndroidProcess> { it.user.lowercase() }.thenBy { it.pid }
            ProcessSort.Rss -> compareBy { it.residentSizeKb ?: -1 }
            ProcessSort.State -> compareBy<AndroidProcess> { it.state.orEmpty() }.thenBy { it.pid }
            ProcessSort.CpuTime -> compareBy<AndroidProcess> { it.cpuTime.orEmpty() }.thenBy { it.pid }
        }
        filtered.sortedWith(if (ascending) comparator else comparator.reversed())
    }
    val selected = remember(visible, selectedPid) { visible.firstOrNull { it.pid == selectedPid } }
    val appCount = remember(processState.entries) { processState.entries.count(AndroidProcess::isApp) }

    LaunchedEffect(serial, ready) {
        if (ready) model.startProcessUpdates()
    }
    DisposableEffect(serial) {
        onDispose(model::stopProcessUpdates)
    }
    LaunchedEffect(visible, selectedPid) {
        if (selectedPid == null || visible.none { it.pid == selectedPid }) {
            selectedPid = visible.firstOrNull()?.pid
        }
    }

    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copyPid: (AndroidProcess) -> Unit = { process ->
        scope.launch { clipboard.setClipEntry(ClipEntry(AnnotatedString(process.pid.toString()))) }
    }
    val openLogs: (AndroidProcess) -> Unit = { process ->
        onOpenLogs(process.pid)
    }
    val changeSort: (ProcessSort) -> Unit = { column ->
        if (sort == column) ascending = !ascending else {
            sort = column
            ascending = true
        }
    }

    Column(modifier.fillMaxWidth()) {
        Panel(null, Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8), verticalAlignment = Alignment.CenterVertically) {
                AppSearchInput(
                    value = search,
                    onValueChange = { search = it },
                    label = message("processes.search"),
                    modifier = Modifier.weight(1f),
                    hint = message("processes.searchHint"),
                    enabled = processState.entries.isNotEmpty(),
                )
                OutlinedButton({
                    chooseFile(message("processes.export"), true, "android-processes.csv")?.let {
                        model.exportProcesses(visible, it)
                    }
                }, enabled = controls && visible.isNotEmpty(), modifier = Modifier.height(UiDimensions.fieldHeight)) {
                    ButtonIcon(UiGlyph.Export)
                    Text(message("processes.export"))
                }
                OutlinedButton(
                    onClick = model::refreshProcesses,
                    enabled = controls && !processState.loading,
                    modifier = Modifier.height(UiDimensions.fieldHeight),
                    contentPadding = PaddingValues(horizontal = UiDimensions.refreshButtonHorizontalPadding),
                ) {
                    if (processState.loading) {
                        CircularProgressIndicator(Modifier.size(UiDimensions.progressIndicatorSize), strokeWidth = UiDimensions.progressIndicatorStrokeWidth)
                    } else {
                        UiIcon(UiGlyph.Refresh)
                    }
                    Spacer(Modifier.width(UiDimensions.spacing6))
                    Text(message("common.refresh"))
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing4)) {
                ProcessFilter.entries.forEach { item ->
                    val count = when (item) {
                        ProcessFilter.All -> processState.entries.size
                        ProcessFilter.Apps -> appCount
                        ProcessFilter.System -> processState.entries.size - appCount
                    }
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text("${item.title} ($count)") },
                        enabled = processState.entries.isNotEmpty(),
                    )
                }
                FilterChip(
                    selected = processState.autoRefresh,
                    onClick = { model.setProcessAutoRefresh(!processState.autoRefresh) },
                    label = { Text(message("processes.autoRefresh")) },
                )
                Choices(
                    label = message("processes.refreshInterval", processState.refreshIntervalSeconds),
                    items = listOf(2, 5, 10, 30),
                    title = { message("processes.refreshInterval", it) },
                    enabled = processState.autoRefresh,
                    modifier = Modifier.height(UiDimensions.compactControlHeight),
                    selected = model::setProcessRefreshInterval,
                )
            }

            processState.error?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing16)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        processState.loading && processState.entries.isEmpty() -> {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing10)) {
                                    CircularProgressIndicator()
                                    SupportingText(message("processes.loading"))
                                }
                            }
                        }
                        visible.isEmpty() -> {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                SupportingText(
                                    when {
                                        !processState.loaded -> message("processes.notLoaded")
                                        processState.entries.isNotEmpty() -> message("common.noMatches")
                                        else -> message("processes.empty")
                                    },
                                )
                            }
                        }
                        else -> {
                            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                                val tableWidth = maxWidth.coerceAtLeast(UiDimensions.processTableMinimumWidth)
                                val horizontal = rememberScrollState()
                                val vertical = rememberLazyListState()
                                Row(Modifier.fillMaxSize().horizontalScroll(horizontal)) {
                                    Column(
                                        Modifier.width(tableWidth).fillMaxHeight().padding(end = UiDimensions.spacing10, bottom = UiDimensions.spacing12),
                                    ) {
                                        ProcessHeader(sort, ascending, changeSort)
                                        LazyColumn(
                                            state = vertical,
                                            modifier = Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.small),
                                        ) {
                                            itemsIndexed(visible, key = { _, process -> process.pid }) { index, process ->
                                                Box {
                                                    ProcessRow(
                                                        process = process,
                                                        selected = process.pid == selectedPid,
                                                        striped = index % 2 == 1,
                                                        onSelect = { selectedPid = process.pid },
                                                        onContextMenu = {
                                                            selectedPid = process.pid
                                                            contextProcess = process
                                                        },
                                                    )
                                                    DropdownMenu(
                                                        expanded = contextProcess?.pid == process.pid,
                                                        onDismissRequest = { contextProcess = null },
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = { Text(message("processes.openLogs")) },
                                                            onClick = { contextProcess = null; openLogs(process) },
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text(message("processes.priority")) },
                                                            onClick = { contextProcess = null; priorityProcess = process },
                                                            enabled = controls,
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text(message("processes.copyPid")) },
                                                            onClick = { contextProcess = null; copyPid(process) },
                                                        )
                                                        HorizontalDivider()
                                                        DropdownMenuItem(
                                                            text = { Text(processStopTitle(process, false)) },
                                                            onClick = {
                                                                contextProcess = null
                                                                confirmation = ProcessConfirmation(process, false)
                                                            },
                                                            enabled = controls,
                                                        )
                                                        if (process.packageName == null) {
                                                            DropdownMenuItem(
                                                                text = {
                                                                    Text(message("processes.forceStop"), color = MaterialTheme.colorScheme.error)
                                                                },
                                                                onClick = {
                                                                    contextProcess = null
                                                                    confirmation = ProcessConfirmation(process, true)
                                                                },
                                                                enabled = controls,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                VerticalScrollbar(
                                    adapter = rememberScrollbarAdapter(vertical),
                                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                                        .padding(top = UiDimensions.processHeaderHeight, bottom = UiDimensions.spacing12),
                                )
                                HorizontalScrollbar(
                                    adapter = rememberScrollbarAdapter(horizontal),
                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SupportingText(message("processes.listStatus", visible.size, processState.entries.size))
                        processState.updatedAt?.let { updated ->
                            SupportingText(
                                message(
                                    "processes.updated",
                                    DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(updated)),
                                ),
                            )
                        }
                    }
                }
                ProcessInspector(
                    process = selected,
                    controls = controls,
                    onOpenLogs = openLogs,
                    onCopyPid = copyPid,
                    onPriority = { priorityProcess = it },
                    onTerminate = { process, force -> confirmation = ProcessConfirmation(process, force) },
                )
            }
        }
    }

    confirmation?.let { action ->
        val process = action.process
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(processStopTitle(process, action.force)) },
            text = {
                Text(
                    message(
                        when {
                            process.packageName != null -> "processes.stopAppConfirm"
                            action.force -> "processes.forceStopConfirm"
                            else -> "processes.stopConfirm"
                        },
                        process.name,
                        process.pid,
                    ),
                )
            },
            confirmButton = {
                OutlinedButton({
                    model.terminateProcess(process, action.force)
                    confirmation = null
                }, danger = true) { Text(processStopTitle(process, action.force)) }
            },
            dismissButton = { OutlinedButton({ confirmation = null }) { Text(message("common.cancel")) } },
        )
    }

    priorityProcess?.let { process ->
        ProcessPriorityDialog(
            process = process,
            onDismiss = { priorityProcess = null },
            onConfirm = { priority ->
                model.setProcessPriority(process, priority)
                priorityProcess = null
            },
        )
    }
}

@Composable
private fun ProcessHeader(sort: ProcessSort, ascending: Boolean, onSort: (ProcessSort) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(UiDimensions.processHeaderHeight).background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = UiDimensions.spacing8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProcessHeaderCell(ProcessSort.Name, sort, ascending, onSort, Modifier.weight(1f))
        ProcessHeaderCell(ProcessSort.Pid, sort, ascending, onSort, Modifier.width(UiDimensions.processPidColumnWidth))
        ProcessHeaderCell(ProcessSort.ParentPid, sort, ascending, onSort, Modifier.width(UiDimensions.processPidColumnWidth))
        ProcessHeaderCell(ProcessSort.User, sort, ascending, onSort, Modifier.width(UiDimensions.processUserColumnWidth))
        ProcessHeaderCell(ProcessSort.Rss, sort, ascending, onSort, Modifier.width(UiDimensions.processRssColumnWidth))
        ProcessHeaderCell(ProcessSort.State, sort, ascending, onSort, Modifier.width(UiDimensions.processStateColumnWidth))
        ProcessHeaderCell(ProcessSort.CpuTime, sort, ascending, onSort, Modifier.width(UiDimensions.processCpuTimeColumnWidth))
    }
}

@Composable
private fun ProcessHeaderCell(
    column: ProcessSort,
    selected: ProcessSort,
    ascending: Boolean,
    onSort: (ProcessSort) -> Unit,
    modifier: Modifier,
) {
    OutlinedButton(
        onClick = { onSort(column) },
        modifier = modifier.height(UiDimensions.compactControlHeight),
        contentPadding = PaddingValues(horizontal = UiDimensions.spacing6),
    ) {
        Text(
            column.title,
            Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
        )
        if (selected == column) {
            Spacer(Modifier.width(UiDimensions.spacing2))
            UiIcon(if (ascending) UiGlyph.ChevronUp else UiGlyph.ChevronDown)
        }
    }
}

@Composable
@OptIn(ExperimentalComposeUiApi::class)
private fun ProcessRow(
    process: AndroidProcess,
    selected: Boolean,
    striped: Boolean,
    onSelect: () -> Unit,
    onContextMenu: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth().pointerInput(process.pid, onContextMenu) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Press && event.button == PointerButton.Secondary) {
                        event.changes.forEach { it.consume() }
                        onContextMenu()
                    }
                }
            }
        },
        color = when {
            selected -> colors.primaryContainer
            striped -> colors.surfaceContainer
            else -> colors.surface
        },
    ) {
        Row(
            Modifier.fillMaxWidth().height(UiDimensions.processRowHeight).padding(horizontal = UiDimensions.spacing14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                process.name,
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                style = MaterialTheme.typography.bodySmall,
            )
            ProcessCell(process.pid.toString(), Modifier.width(UiDimensions.processPidColumnWidth))
            ProcessCell(process.parentPid?.toString() ?: "—", Modifier.width(UiDimensions.processPidColumnWidth))
            ProcessCell(process.user, Modifier.width(UiDimensions.processUserColumnWidth))
            ProcessCell(formatMemory(process.residentSizeKb), Modifier.width(UiDimensions.processRssColumnWidth))
            ProcessCell(process.state ?: "—", Modifier.width(UiDimensions.processStateColumnWidth))
            ProcessCell(process.cpuTime ?: "—", Modifier.width(UiDimensions.processCpuTimeColumnWidth))
        }
    }
}

@Composable
private fun ProcessCell(value: String, modifier: Modifier) {
    Text(
        value,
        modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ProcessInspector(
    process: AndroidProcess?,
    controls: Boolean,
    onOpenLogs: (AndroidProcess) -> Unit,
    onCopyPid: (AndroidProcess) -> Unit,
    onPriority: (AndroidProcess) -> Unit,
    onTerminate: (AndroidProcess, Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.width(UiDimensions.processInspectorWidth).fillMaxHeight(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(UiDimensions.borderWidth, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (process == null) {
            Box(Modifier.fillMaxSize().padding(UiDimensions.spacing20), contentAlignment = Alignment.Center) {
                SupportingText(message("processes.selectProcess"))
            }
            return@Surface
        }
        Box(Modifier.fillMaxSize()) {
            val inspectorScroll = rememberScrollState()
            Column(
                Modifier.fillMaxSize().verticalScroll(inspectorScroll).padding(
                    start = UiDimensions.spacing16,
                    top = UiDimensions.spacing16,
                    end = UiDimensions.spacing22,
                    bottom = UiDimensions.spacing16,
                ),
                verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing5)) {
                    Text(
                        process.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        message(if (process.isApp) "processes.appProcess" else "processes.systemProcess"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxWidth().padding(UiDimensions.spacing12), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing10)) {
                        ProcessInfoLine(message("processes.pid"), process.pid.toString())
                        ProcessInfoLine(message("processes.parentPid"), process.parentPid?.toString() ?: "—")
                        ProcessInfoLine(message("processes.user"), process.user)
                        ProcessInfoLine(message("processes.state"), process.state ?: "—")
                        ProcessInfoLine(message("processes.rss"), formatMemory(process.residentSizeKb))
                        ProcessInfoLine(message("processes.vsz"), formatMemory(process.virtualSizeKb))
                        ProcessInfoLine(message("processes.cpuTime"), process.cpuTime ?: "—")
                        ProcessInfoLine(message("processes.terminal"), process.terminal ?: "—")
                    }
                }
                OutlinedButton({ onOpenLogs(process) }, modifier = Modifier.fillMaxWidth()) {
                    ButtonIcon(UiGlyph.Logs)
                    Text(message("processes.openLogs"))
                }
                OutlinedButton({ onPriority(process) }, enabled = controls, modifier = Modifier.fillMaxWidth()) {
                    Text(message("processes.priority"))
                }
                OutlinedButton({ onCopyPid(process) }, modifier = Modifier.fillMaxWidth()) {
                    Text(message("processes.copyPid"))
                }
                HorizontalDivider()
                FilledTonalButton(
                    onClick = { onTerminate(process, false) },
                    enabled = controls,
                    danger = true,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(processStopTitle(process, false)) }
                if (process.packageName == null) {
                    OutlinedButton(
                        onClick = { onTerminate(process, true) },
                        enabled = controls,
                        danger = true,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(message("processes.forceStop")) }
                }
                SupportingText(message("processes.actionsHelp"))
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(inspectorScroll),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun ProcessInfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
        Text(
            label,
            Modifier.width(UiDimensions.processInfoLabelWidth),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProcessPriorityDialog(process: AndroidProcess, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var priority by remember(process.pid) { mutableFloatStateOf(0f) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(message("processes.priority")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
                Text("${process.name} · PID ${process.pid}")
                Text(message("processes.priorityValue", priority.toInt()), style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = priority,
                    onValueChange = { priority = it },
                    valueRange = -20f..19f,
                    steps = 38,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SupportingText(message("processes.priorityHigh"))
                    SupportingText(message("processes.priorityLow"))
                }
                SupportingText(message("processes.priorityHelp"))
            }
        },
        confirmButton = {
            OutlinedButton({ onConfirm(priority.toInt()) }) { Text(message("common.confirm")) }
        },
        dismissButton = { OutlinedButton(onDismiss) { Text(message("common.cancel")) } },
    )
}

private fun processStopTitle(process: AndroidProcess, force: Boolean): String = message(
    when {
        process.packageName != null -> "processes.stopApp"
        force -> "processes.forceStop"
        else -> "processes.stop"
    },
)

private fun formatMemory(kilobytes: Long?): String {
    if (kilobytes == null) return "—"
    if (kilobytes < 1024) return "$kilobytes KiB"
    val mebibytes = kilobytes / 1024.0
    if (mebibytes < 1024) return "%.1f MiB".format(mebibytes)
    return "%.2f GiB".format(mebibytes / 1024.0)
}
