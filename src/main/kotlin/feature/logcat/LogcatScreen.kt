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
import ru.gureev.shared.components.AppControlHeight
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import ru.gureev.shared.components.AppTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val list = rememberLazyListState()
    LaunchedEffect(filtered, filters.follow) { if (filters.follow && filtered.isNotEmpty()) list.scrollToItem(filtered.lastIndex) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(message("logcat.panel")) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    model::startLogcat,
                    Modifier.height(AppControlHeight),
                    enabled = ready && !active,
                ) { Text(message("logcat.start")) }
                OutlinedButton(model::stopLogcat, Modifier.height(AppControlHeight), enabled = active) { Text(message("logcat.stop")) }
                Choices(
                    message("logcat.buffer", filters.buffer),
                    listOf("main", "system", "crash", "events", "radio", "all"),
                    { it },
                    enabled = !active,
                    modifier = Modifier.height(AppControlHeight),
                    selected = model::pickLogBuffer,
                )
                LogLevelMenu(filters.levels, model::toggleLogLevel, Modifier.height(AppControlHeight))
                Choices(
                    state.apps.entries.firstOrNull { it.packageName == filters.packageName }?.displayName
                        ?: filters.uid.takeIf(String::isNotEmpty)?.let { message("logcat.selectedUid", it) } ?: message("logcat.allApps"),
                    listOf<AndroidApp?>(null) + state.apps.entries.filter { it.uid != null },
                    { it?.displayName ?: message("logcat.allApps") }, enabled = !active,
                    modifier = Modifier.height(AppControlHeight), maxWidth = 260.dp,
                    selected = model::pickLogApp,
                )
                if (state.apps.entries.isEmpty() && ready && !active) {
                    TextButton(onRefreshApps, Modifier.height(AppControlHeight), enabled = !busy) { Text(message("logcat.loadApps")) }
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
                Modifier.fillMaxWidth().height(AppControlHeight),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        Surface(Modifier.weight(1f).fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, colors.outlineVariant)) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(colors.surfaceContainer).padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { ActivityText(state.logcat.activity) }
                    SupportingText(message("logcat.lineCount", filtered.size, state.logcat.entries.size, LogLine.BUFFER_CAPACITY))
                }
                HorizontalDivider()
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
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
                        LazyColumn(contentPadding = PaddingValues(12.dp), state = list) {
                            items(filtered) { line -> Text(line.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogLevelMenu(levels: String, onChange: (LogLevel) -> Unit, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val selected = LogLevel.entries.filter { it.code in levels }.joinToString(", ") { it.code.toString() }.ifEmpty { "—" }
    Box(modifier) {
        OutlinedButton({ expanded = true }) {
            Text(message("logcat.levels", selected))
        }
        DropdownMenu(expanded, { expanded = false }) {
            for (level in LogLevel.entries) {
                val checked = level.code in levels
                DropdownMenuItem(
                    text = { Text("${level.code} · ${level.title}") },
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
    val fieldTextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp)
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.width(104.dp).height(AppControlHeight).semantics { contentDescription = label },
        enabled = enabled,
        placeholder = {
            Text("$label · $hint", maxLines = 1, overflow = TextOverflow.Ellipsis, style = fieldTextStyle)
        },
        singleLine = true,
        textStyle = fieldTextStyle,
    )
}
