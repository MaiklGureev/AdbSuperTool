package ru.gureev.feature.apps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import ru.gureev.shared.components.AppControlHeight
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilledTonalButton as FilledTonalButton
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppIconButton as IconButton
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import ru.gureev.shared.components.AppTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image as SkiaImage
import ru.gureev.model.AndroidApp
import ru.gureev.model.AndroidAppDetails
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.chooseApkPaths
import ru.gureev.shared.components.chooseExportDirectory
import ru.gureev.feature.apps.AppAction
import ru.gureev.workbench.WorkbenchState

private enum class AppFilter { All, User, System, Disabled }
private enum class AppInspectorTab { Actions, Details }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun AppsPage(
    model: AppsViewModel,
    state: WorkbenchState,
    controls: Boolean,
    modifier: Modifier = Modifier,
) {
    val serial = state.device?.serial
    var selected by remember(serial) { mutableStateOf("") }
    var checked by remember(serial) { mutableStateOf(emptySet<String>()) }
    var search by remember { mutableStateOf("") }
    var filter by remember(serial) { mutableStateOf(AppFilter.All) }
    var requested by remember(serial) { mutableStateOf(false) }
    var confirmation by remember(serial) { mutableStateOf<AppAction?>(null) }
    val exportable = remember(checked, state.apps.entries) {
        checked.intersect(state.apps.entries.map(AndroidApp::packageName).toSet())
    }
    val matches = remember(state.apps.entries, filter, search) {
        val query = search.trim()
        state.apps.entries.filter { app ->
            val inGroup = when (filter) {
                AppFilter.All -> true
                AppFilter.User -> !app.system
                AppFilter.System -> app.system
                AppFilter.Disabled -> app.disabled
            }
            inGroup && app.displayName.contains(query, ignoreCase = true)
        }
    }
    val selectedApp = remember(matches, selected) { matches.firstOrNull { it.packageName == selected } }
    val groupCounts = remember(state.apps.entries) {
        Triple(
            state.apps.entries.count { !it.system },
            state.apps.entries.count { it.system },
            state.apps.entries.count { it.disabled },
        )
    }

    LaunchedEffect(controls, serial) {
        if (controls && !requested && state.apps.entries.isEmpty()) {
            requested = true
            model.refreshApps()
        }
    }
    LaunchedEffect(state.apps.entries, filter, search) {
        if (matches.isNotEmpty() && matches.none { it.packageName == selected }) {
            selected = matches.first().packageName
        }
    }
    LaunchedEffect(selectedApp?.packageName, serial) {
        selectedApp?.let { model.loadAppDetails(it.packageName) }
    }

    Column(modifier.fillMaxWidth()) {
        Panel(null, Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.weight(1f).height(AppControlHeight)
                        .semantics { contentDescription = message("apps.search") },
                    placeholder = {
                        Text(
                            "⌕ ${message("apps.search")} · ${message("apps.searchHint")}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                )
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(message("apps.importHelp")) } },
                    state = rememberTooltipState(),
                ) {
                    Button({
                        val picks = chooseApkPaths()
                        if (picks.isNotEmpty()) model.importApks(picks)
                    }, enabled = controls, modifier = Modifier.height(AppControlHeight)) { Text("+ ${message("apps.install")}") }
                }
                OutlinedButton({
                    chooseExportDirectory()?.let { model.exportApks(exportable, it) }
                }, enabled = controls && exportable.isNotEmpty(), modifier = Modifier.height(AppControlHeight)) {
                    Text("↓ ${message("apps.export", exportable.size)}")
                }
                OutlinedButton(
                    onClick = model::refreshApps,
                    enabled = controls && !state.apps.loading,
                    modifier = Modifier.height(AppControlHeight),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    if (state.apps.loading) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("↻", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(message("common.refresh"))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(
                        label = message("apps.filterAll", state.apps.entries.size),
                        selected = filter == AppFilter.All,
                        onClick = { filter = AppFilter.All },
                    )
                    AppFilterChip(
                        label = message("apps.userGroup", groupCounts.first),
                        selected = filter == AppFilter.User,
                        onClick = { filter = AppFilter.User },
                    )
                    AppFilterChip(
                        label = message("apps.systemGroup", groupCounts.second),
                        selected = filter == AppFilter.System,
                        onClick = { filter = AppFilter.System },
                    )
                    AppFilterChip(
                        label = message("apps.filterDisabled", groupCounts.third),
                        selected = filter == AppFilter.Disabled,
                        onClick = { filter = AppFilter.Disabled },
                    )
                }
                val visibleNames = remember(matches) { matches.mapTo(HashSet()) { it.packageName } }
                val selectedCount = visibleNames.count { it in checked }
                val selectionState = when {
                    selectedCount == 0 -> ToggleableState.Off
                    selectedCount == visibleNames.size -> ToggleableState.On
                    else -> ToggleableState.Indeterminate
                }
                TriStateCheckbox(
                    state = selectionState,
                    onClick = {
                        checked = if (selectionState == ToggleableState.On) checked - visibleNames else checked + visibleNames
                    },
                    enabled = controls && matches.isNotEmpty(),
                    modifier = Modifier.semantics { contentDescription = message("apps.selectAll") },
                )
                Text(message("apps.selectAllShort"), style = MaterialTheme.typography.labelMedium)
            }

            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (state.apps.loading && state.apps.entries.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator()
                                SupportingText(message("apps.listLoading"))
                            }
                        }
                    } else if (matches.isEmpty()) {
                        SupportingText(if (search.isNotBlank() || filter != AppFilter.All) message("common.noMatches") else message("apps.selectDevice"))
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.small)) {
                            itemsIndexed(matches, key = { _, app -> app.packageName }) { index, app ->
                                AppRow(
                                    app = app,
                                    icon = state.apps.icons[app.packageName],
                                    inspected = app.packageName == selected,
                                    marked = app.packageName in checked,
                                    striped = index % 2 == 1,
                                    enabled = controls,
                                    onInspect = { selected = app.packageName },
                                    onMark = { value ->
                                        checked = if (value) checked + app.packageName else checked - app.packageName
                                    },
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SupportingText(message("apps.listStatus", matches.size, state.apps.entries.size))
                        SupportingText(message("apps.export", exportable.size))
                    }
                }
                AppInspector(
                    app = selectedApp,
                    icon = selectedApp?.let { state.apps.icons[it.packageName] },
                    details = selectedApp?.let { state.apps.details[it.packageName] },
                    detailsLoading = selectedApp != null && selectedApp.packageName in state.apps.detailsLoading,
                    detailsError = selectedApp?.let { state.apps.detailsErrors[it.packageName] },
                    controls = controls,
                    onLoadDetails = { selectedApp?.let { model.loadAppDetails(it.packageName) } },
                    onAction = { action -> selectedApp?.let { model.runAppAction(action, it.packageName) } },
                    onExport = { app ->
                        chooseExportDirectory()?.let { model.exportApks(setOf(app.packageName), it) }
                    },
                    onDanger = { confirmation = it },
                )
            }
        }
    }

    confirmation?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(action.title) },
            text = {
                val appName = selectedApp?.displayName ?: selected
                Text(if (action == AppAction.Disable) message("apps.disableConfirm", appName) else appName)
            },
            confirmButton = {
                TextButton({
                    selectedApp?.let { model.runAppAction(action, it.packageName) }
                    confirmation = null
                }) { Text(message("common.confirm")) }
            },
            dismissButton = { TextButton({ confirmation = null }) { Text(message("common.cancel")) } },
        )
    }
}

@Composable
private fun AppFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun AppRow(
    app: AndroidApp,
    icon: ByteArray?,
    inspected: Boolean,
    marked: Boolean,
    striped: Boolean,
    enabled: Boolean,
    onInspect: () -> Unit,
    onMark: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onInspect,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        color = when {
            inspected -> colors.primaryContainer
            striped -> colors.surfaceContainer
            else -> colors.surface
        },
    ) {
        Row(
            Modifier.heightIn(min = 62.dp).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = marked,
                onCheckedChange = onMark,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = message("apps.selectForExport", app.packageName) },
            )
            AppIcon(icon, Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    app.name ?: message("apps.unknownName"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    app.packageName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("UID ${app.uid ?: "—"}", style = MaterialTheme.typography.labelMedium)
                if (app.disabled) Text(message("apps.disabled"), style = MaterialTheme.typography.labelSmall, color = colors.error)
            }
        }
    }
}

@Composable
private fun AppIcon(data: ByteArray?, modifier: Modifier = Modifier) {
    val bitmap = remember(data) {
        data?.let { bytes -> runCatching { SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull() }
    }
    Surface(
        modifier.size(40.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("📦") }
        }
    }
}

@Composable
private fun AppInspector(
    app: AndroidApp?,
    icon: ByteArray?,
    details: AndroidAppDetails?,
    detailsLoading: Boolean,
    detailsError: String?,
    controls: Boolean,
    onLoadDetails: () -> Unit,
    onAction: (AppAction) -> Unit,
    onExport: (AndroidApp) -> Unit,
    onDanger: (AppAction) -> Unit,
) {
    Surface(
        modifier = Modifier.width(350.dp).fillMaxHeight(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (app == null) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                SupportingText(message("apps.selectApp"))
            }
            return@Surface
        }
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(icon, Modifier.size(48.dp))
                Column {
                    Text(app.name ?: message("apps.unknownName"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        message(if (app.disabled) "apps.disabled" else "apps.enabled"),
                        color = if (app.disabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.packageName,
                        Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    IconButton(
                        onClick = {
                            scope.launch { clipboard.setClipEntry(ClipEntry(AnnotatedString(app.packageName))) }
                        },
                        modifier = Modifier.size(36.dp).semantics { contentDescription = message("apps.copyPackage") },
                    ) { Text("📋") }
                }
            }

            var tab by remember { mutableStateOf(AppInspectorTab.Actions) }
            TabRow(
                selectedTabIndex = tab.ordinal,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Tab(
                    selected = tab == AppInspectorTab.Actions,
                    onClick = { tab = AppInspectorTab.Actions },
                    text = { Text(message("apps.actions")) },
                )
                Tab(
                    selected = tab == AppInspectorTab.Details,
                    onClick = { tab = AppInspectorTab.Details },
                    text = { Text(message("apps.detailsTab")) },
                )
            }

            when (tab) {
                AppInspectorTab.Actions -> Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ onAction(AppAction.Launch) }, enabled = controls, modifier = Modifier.fillMaxWidth()) {
                            Text("▶ ${message("apps.launch")}")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ onAction(AppAction.Stop) }, enabled = controls, modifier = Modifier.weight(1f)) {
                                Text(message("apps.stop"))
                            }
                            FilledTonalButton(
                                onClick = { if (app.disabled) onAction(AppAction.Enable) else onDanger(AppAction.Disable) },
                                enabled = controls,
                                modifier = Modifier.weight(1f),
                                danger = !app.disabled,
                            ) { Text(message(if (app.disabled) "apps.enable" else "apps.disable")) }
                        }
                        OutlinedButton({ onAction(AppAction.Details) }, enabled = controls, modifier = Modifier.fillMaxWidth()) {
                            Text(message("apps.details"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ onAction(AppAction.Settings) }, enabled = controls, modifier = Modifier.weight(1f)) {
                                Text(message("apps.settings"))
                            }
                            OutlinedButton({ onAction(AppAction.ApkPaths) }, enabled = controls, modifier = Modifier.weight(1f)) {
                                Text(message("apps.apkPath"))
                            }
                        }
                        OutlinedButton({ onExport(app) }, enabled = controls, modifier = Modifier.fillMaxWidth()) {
                            Text(message("apps.exportOne"))
                        }
                        HorizontalDivider()
                        OutlinedButton(
                            { onDanger(AppAction.ClearData) },
                            enabled = controls,
                            modifier = Modifier.fillMaxWidth(),
                            danger = true,
                        ) { Text(message("apps.clearData")) }
                        OutlinedButton(
                            { onDanger(AppAction.Uninstall) },
                            enabled = controls,
                            modifier = Modifier.fillMaxWidth(),
                            danger = true,
                        ) { Text(message("apps.uninstall")) }
                    }
                }

                AppInspectorTab.Details -> Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTechnicalDetails(
                            app = app,
                            details = details,
                            loading = detailsLoading,
                            error = detailsError,
                            onLoadDetails = onLoadDetails,
                        )
                    }
                }
            }

        }
    }
}

@Composable
private fun AppTechnicalDetails(
    app: AndroidApp,
    details: AndroidAppDetails?,
    loading: Boolean,
    error: String?,
    onLoadDetails: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message("apps.technicalInfo"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (error != null) {
            IconButton(
                onClick = onLoadDetails,
                modifier = Modifier.size(32.dp).semantics { contentDescription = message("common.refreshList") },
            ) { Text("↻") }
        }
    }
    if (loading) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            SupportingText(message("apps.detailsLoading"))
        }
    }
    if (error != null) {
        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    if (details == null) {
        if (!loading && error == null) SupportingText(message("apps.detailsNotLoaded"))
        return
    }
    val version = listOfNotNull(details.versionName, details.versionCode?.let { "($it)" }).joinToString(" ").ifEmpty { "—" }
    AppInfoLine(message("apps.packageName"), app.packageName)
    AppInfoLine("UID", app.uid ?: "—")
    AppInfoLine(message("apps.category"), message(if (app.system) "apps.systemApp" else "apps.userApp"))
    AppInfoLine(message("apps.version"), version)
    AppInfoLine("Target SDK", details.targetSdk?.toString() ?: "—")
    AppInfoLine("Min SDK", details.minSdk?.toString() ?: "—")
    AppInfoLine(message("apps.installed"), details.firstInstalled ?: "—")
    AppInfoLine(message("apps.updated"), details.lastUpdated ?: "—")
    AppInfoLine(
        message("apps.apkPath"),
        if (details.apkPaths.isEmpty()) "—" else details.apkPaths.joinToString("\n"),
        maxLines = 8,
    )

    var permissionsExpanded by remember(app.packageName) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message("apps.permissions", details.permissions.size), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        if (details.permissions.size > 6) {
            TextButton({ permissionsExpanded = !permissionsExpanded }) {
                Text(message(if (permissionsExpanded) "apps.hide" else "apps.showAll"))
            }
        }
    }
    if (details.permissions.isEmpty()) {
        SupportingText("—")
    } else {
        val visible = if (permissionsExpanded) details.permissions else details.permissions.take(6)
        for (permission in visible) {
            Text(
                permission,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AppInfoLine(label: String, value: String, maxLines: Int = 2) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}
