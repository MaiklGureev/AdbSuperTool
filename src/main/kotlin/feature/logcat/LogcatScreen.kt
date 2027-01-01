package ru.gureev.feature.logcat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.AppInput
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import ru.gureev.model.AndroidApp
import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.ActivityText
import ru.gureev.shared.components.Choices
import ru.gureev.shared.components.Field
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.chooseFile
import ru.gureev.workbench.Activity
import ru.gureev.workbench.WorkbenchState

@Composable
internal fun LogcatPage(
    model: LogcatViewModel,
    state: WorkbenchState,
    ready: Boolean,
    onRefreshApps: () -> Unit,
) {
    val active = state.logcat.activity is Activity.Running
    val serial = state.device?.serial
    val busy = state.activity is Activity.Running
    val filters = state.logcat.filters
    var requested by remember(serial) { mutableStateOf(false) }
    LaunchedEffect(serial, ready, busy) {
        if (ready && !busy && !requested && state.apps.entries.isEmpty()) {
            requested = true
            onRefreshApps()
        }
    }
    val filtered = remember(filters, state.logcat.entries) { filters.applyTo(state.logcat.entries) }
    val matchCount = remember(filtered, filters.query) {
        if (filters.query.isEmpty()) 0 else filtered.sumOf { logMatchRanges(it.text, filters.query).size }
    }
    val list = rememberLazyListState()
    LaunchedEffect(filtered, filters.follow) { if (filters.follow && filtered.isNotEmpty()) list.scrollToItem(filtered.lastIndex) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(bottom = UiDimensions.spacing14),
        verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12),
    ) {
        Panel(message("logcat.panel")) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    model::startLogcat,
                    Modifier.height(UiDimensions.fieldHeight),
                    enabled = ready && !active,
                ) { Text(message("logcat.start")) }
                OutlinedButton(model::stopLogcat, Modifier.height(UiDimensions.fieldHeight), enabled = active) { Text(message("logcat.stop")) }
                Choices(
                    message("logcat.buffer", filters.buffer),
                    listOf("main", "system", "crash", "events", "radio", "all"),
                    { it },
                    enabled = !active,
                    modifier = Modifier.height(UiDimensions.fieldHeight),
                    selected = model::pickLogBuffer,
                )
                Choices(
                    label = message("logcat.bufferCapacity", state.logcat.bufferCapacity),
                    items = logBufferCapacities,
                    title = { message("logcat.bufferCapacity", it) },
                    modifier = Modifier.height(UiDimensions.fieldHeight),
                    selected = model::setLogBufferCapacity,
                )
                LogLevelMenu(filters.levels, model::toggleLogLevel, Modifier.height(UiDimensions.fieldHeight))
                Choices(
                    state.apps.entries.firstOrNull { it.packageName == filters.packageName }?.displayName
                        ?: filters.uid.takeIf(String::isNotEmpty)?.let { message("logcat.selectedUid", it) } ?: message("logcat.allApps"),
                    listOf<AndroidApp?>(null) + state.apps.entries.filter { it.uid != null },
                    { it?.displayName ?: message("logcat.allApps") }, enabled = !active,
                    modifier = Modifier.height(UiDimensions.fieldHeight), maxWidth = UiDimensions.logcatAppSelectorWidth,
                    selected = model::pickLogApp,
                )
                if (state.apps.entries.isEmpty() && ready && !active) {
                    OutlinedButton(onRefreshApps, Modifier.height(UiDimensions.fieldHeight), enabled = !busy) { Text(message("logcat.loadApps")) }
                }
                LogcatField(
                    value = filters.uid,
                    onChange = model::setLogUid,
                    label = message("logcat.uid"),
                    hint = message("logcat.uidHint"),
                    enabled = !active,
                )
                LogcatField(
                    value = filters.pid,
                    onChange = model::setLogPid,
                    label = message("logcat.pid"),
                    hint = message("logcat.pidHint"),
                    enabled = !active,
                )
            }
            SupportingText(message("logcat.filterHelp"))
            Row(
                Modifier.fillMaxWidth().height(UiDimensions.fieldHeight),
                horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Field(
                    filters.query, model::setLogQuery, message("logcat.search"), Modifier.weight(1f).fillMaxHeight(),
                    hint = message("logcat.searchHint"),
                )
                FilterChip(filters.follow, model::toggleLogFollow, { Text(message("logcat.follow")) }, Modifier.fillMaxHeight())
                OutlinedButton({
                    chooseFile(message("logcat.export"), true, "logcat.txt")?.let(model::exportLogcat)
                }, Modifier.fillMaxHeight(), enabled = filtered.isNotEmpty() && state.activity !is Activity.Running) { Text(message("logcat.exportTxt")) }
            }
        }
        Surface(Modifier.weight(1f).fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(UiDimensions.borderWidth, colors.outlineVariant)) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(colors.surfaceContainer).padding(
                        horizontal = UiDimensions.logcatHeaderHorizontalPadding,
                        vertical = UiDimensions.logcatHeaderVerticalPadding,
                    ),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { ActivityText(state.logcat.activity) }
                    if (filters.query.isNotEmpty()) {
                        SupportingText(message("logcat.matchCount", matchCount))
                        Spacer(Modifier.width(UiDimensions.spacing12))
                    }
                    SupportingText(message("logcat.lineCount", filtered.size, state.logcat.entries.size, state.logcat.bufferCapacity))
                }
                HorizontalDivider()
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(UiDimensions.spacing16), contentAlignment = Alignment.Center) {
                        SupportingText(
                            when {
                                filters.levels.isEmpty() -> message("logcat.selectLevels")
                                filters.query.isNotEmpty() -> message("common.noMatches")
                                active -> message("logcat.waiting")
                                else -> message("logcat.empty")
                            },
                        )
                    }
                } else {
                    SelectionContainer {
                        LazyColumn(contentPadding = PaddingValues(UiDimensions.spacing12), state = list) {
                            items(filtered) { line -> LogcatLine(line, filters.query) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogcatLine(line: LogLine, query: String) {
    val colors = MaterialTheme.colorScheme
    val text = remember(line.text, query, colors.primaryContainer, colors.onPrimaryContainer) {
        buildAnnotatedString {
            append(line.text)
            for (range in logMatchRanges(line.text, query)) {
                addStyle(
                    SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer),
                    range.first,
                    range.last + 1,
                )
            }
        }
    }
    Text(
        text,
        color = line.level?.color() ?: colors.onSurfaceVariant,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
    )
}

internal fun logMatchRanges(text: String, query: String): List<IntRange> {
    if (query.isEmpty()) return emptyList()
    return buildList {
        var start = text.indexOf(query, ignoreCase = true)
        while (start >= 0) {
            val end = start + query.length
            add(start until end)
            start = text.indexOf(query, startIndex = end, ignoreCase = true)
        }
    }
}

@Composable
private fun LogLevel.color(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    return when (this) {
        LogLevel.Verbose -> if (dark) Color(0xFFA7B2BC) else Color(0xFF5F6B76)
        LogLevel.Debug -> if (dark) Color(0xFF82B4FF) else Color(0xFF3467C6)
        LogLevel.Info -> if (dark) Color(0xFF80D8B0) else Color(0xFF147D64)
        LogLevel.Warn -> if (dark) Color(0xFFF4C66A) else Color(0xFF8A5A00)
        LogLevel.Error -> if (dark) Color(0xFFFF8A80) else Color(0xFFB3261E)
        LogLevel.Fatal -> if (dark) Color(0xFFE0A4F4) else Color(0xFF8D3BA3)
    }
}

@Composable
private fun LogLevelMenu(levels: String, onChange: (LogLevel) -> Unit, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val selected = LogLevel.entries.filter { it.code in levels }.joinToString(", ") { it.code.toString() }.ifEmpty { "—" }
    Box(modifier, propagateMinConstraints = true) {
        OutlinedButton({ expanded = true }) {
            Text(message("logcat.levels", selected))
        }
        DropdownMenu(expanded, { expanded = false }) {
            for (level in LogLevel.entries) {
                val checked = level.code in levels
                DropdownMenuItem(
                    text = { Text("${level.code} · ${level.title}", color = level.color()) },
                    onClick = { onChange(level) },
                    modifier = Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(checked) },
                    leadingIcon = { Checkbox(checked, onCheckedChange = null) },
                )
            }
        }
    }
}


@Composable
private fun LogcatField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    hint: String,
    enabled: Boolean,
) {
    AppInput(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.width(UiDimensions.logcatFieldWidth).semantics { contentDescription = label },
        enabled = enabled,
        hint = "$label · $hint",
    )
}
