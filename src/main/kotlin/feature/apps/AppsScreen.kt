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
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.UiGlyph
import ru.gureev.shared.components.UiIcon
import ru.gureev.shared.components.ButtonIcon
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilledTonalButton as FilledTonalButton
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppIconButton as IconButton
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image as SkiaImage
import ru.gureev.model.AndroidApp
import ru.gureev.model.AndroidAppDetails
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.AppSearchInput
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.chooseApkPaths
import ru.gureev.shared.components.chooseExportDirectory
import ru.gureev.workbench.WorkbenchState

private enum class AppFilter { All, User, System, Disabled }
private enum class AppDockTab { Inspector, Android }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun AppsPage(
    model: AppsViewModel,
    state: WorkbenchState,
    controls: Boolean,
    modifier: Modifier = Modifier,
    dockWidth: Dp = UiDimensions.appsDockWidth,
    androidPanel: (@Composable (Modifier) -> Unit)? = null,
    androidResizeHandle: (@Composable () -> Unit)? = null,
    androidActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val serial = state.device?.serial
    var selected by remember(serial) { mutableStateOf("") }
    var checked by remember(serial) { mutableStateOf(emptySet<String>()) }
    var search by remember { mutableStateOf("") }
    var filter by remember(serial) { mutableStateOf(AppFilter.All) }
    var requested by remember(serial) { mutableStateOf(false) }
    var confirmation by remember(serial) { mutableStateOf<AppAction?>(null) }
    var inspectorOpen by remember(serial) { mutableStateOf(false) }
    var dockTab by remember(serial) { mutableStateOf(if (androidPanel == null) AppDockTab.Inspector else AppDockTab.Android) }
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
    LaunchedEffect(matches, selected) {
        if (selected.isNotEmpty() && matches.none { it.packageName == selected }) selected = ""
    }
    LaunchedEffect(selectedApp?.packageName, serial) {
        selectedApp?.let { model.loadAppDetails(it.packageName) }
    }
    LaunchedEffect(androidPanel != null) {
        dockTab = if (androidPanel == null) AppDockTab.Inspector else AppDockTab.Android
    }

    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val compact = maxWidth < UiDimensions.appsCompactBreakpoint
            val inlineInspector = androidPanel != null || (!compact && selectedApp != null)
            val visibleNames = remember(matches) { matches.mapTo(HashSet()) { it.packageName } }
            val selectedCount = visibleNames.count { it in checked }
            val selectionState = when {
                selectedCount == 0 -> ToggleableState.Off
                visibleNames.isNotEmpty() && selectedCount == visibleNames.size -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            val toggleVisible = {
                checked = if (selectionState == ToggleableState.On) checked - visibleNames else checked + visibleNames
            }
            val inspect: (AndroidApp) -> Unit = { app ->
                selected = app.packageName
                if (androidPanel != null) dockTab = AppDockTab.Inspector
                if (!inlineInspector) inspectorOpen = true
            }

            Row(Modifier.fillMaxSize()) {
                Panel(null, Modifier.weight(1f).fillMaxHeight()) {
                    if (compact) {
                        AppSearchInput(
                            value = search,
                            onValueChange = { search = it },
                            label = message("apps.search"),
                            hint = message("apps.searchHint"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
                            InstallButton(model, controls, Modifier.weight(1f))
                            RefreshButton(model, state, controls)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8), verticalAlignment = Alignment.CenterVertically) {
                            AppSearchInput(
                                value = search,
                                onValueChange = { search = it },
                                label = message("apps.search"),
                                hint = message("apps.searchHint"),
                                modifier = Modifier.weight(1f),
                            )
                            InstallButton(model, controls)
                            RefreshButton(model, state, controls)
                        }
                    }

                    if (exportable.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing6)) {
                            TriStateCheckbox(
                                state = selectionState,
                                onClick = toggleVisible,
                                enabled = controls && matches.isNotEmpty(),
                                modifier = Modifier.semantics { contentDescription = message("apps.selectAll") },
                            )
                            Text(
                                message("apps.selectedCount", exportable.size),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OutlinedButton({ checked = emptySet() }) { Text(message("apps.clearSelectionShort")) }
                            OutlinedButton({
                                chooseExportDirectory()?.let { model.exportApks(exportable, it) }
                            }, enabled = controls) {
                                ButtonIcon(UiGlyph.Export)
                                Text(message("apps.export", exportable.size))
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8),
                            ) {
                                AppFilterChip(message("apps.filterAll", state.apps.entries.size), filter == AppFilter.All) { filter = AppFilter.All }
                                AppFilterChip(message("apps.userGroup", groupCounts.first), filter == AppFilter.User) { filter = AppFilter.User }
                                AppFilterChip(message("apps.systemGroup", groupCounts.second), filter == AppFilter.System) { filter = AppFilter.System }
                                AppFilterChip(message("apps.filterDisabled", groupCounts.third), filter == AppFilter.Disabled) { filter = AppFilter.Disabled }
                            }
                            TriStateCheckbox(
                                state = selectionState,
                                onClick = toggleVisible,
                                enabled = controls && matches.isNotEmpty(),
                                modifier = Modifier.semantics { contentDescription = message("apps.selectAll") },
                            )
                            if (!compact) Text(message("apps.selectAllShort"), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Column(Modifier.fillMaxWidth().weight(1f)) {
                        if (state.apps.loading && state.apps.entries.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing10)) {
                                    CircularProgressIndicator()
                                    SupportingText(message("apps.listLoading"))
                                }
                            }
                        } else if (matches.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                SupportingText(if (search.isNotBlank() || filter != AppFilter.All) message("common.noMatches") else message("apps.selectDevice"))
                            }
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
                                        onInspect = { inspect(app) },
                                        onMark = { value ->
                                            checked = if (value) checked + app.packageName else checked - app.packageName
                                        },
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SupportingText(message("apps.listStatus", matches.size, state.apps.entries.size))
                            if (exportable.isNotEmpty()) SupportingText(message("apps.export", exportable.size))
                        }
                    }
                }

                if (inlineInspector) {
                    if (androidPanel != null && androidResizeHandle != null) androidResizeHandle()
                    Surface(
                        modifier = Modifier.width(if (androidPanel == null) UiDimensions.appsDockWidth else dockWidth).fillMaxHeight(),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(UiDimensions.borderWidth, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column {
                            if (androidPanel != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TabRow(
                                        selectedTabIndex = dockTab.ordinal,
                                        modifier = Modifier.weight(1f),
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Tab(
                                            selected = dockTab == AppDockTab.Inspector,
                                            onClick = { dockTab = AppDockTab.Inspector },
                                            text = { Text(message("apps.inspector")) },
                                        )
                                        Tab(
                                            selected = dockTab == AppDockTab.Android,
                                            onClick = { dockTab = AppDockTab.Android },
                                            text = { Text(message("screen.panel")) },
                                        )
                                    }
                                    if (dockTab == AppDockTab.Android) androidActions?.invoke(this)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            Box(Modifier.fillMaxWidth().weight(1f)) {
                                if (androidPanel != null && dockTab == AppDockTab.Android) {
                                    androidPanel(Modifier.fillMaxSize())
                                } else {
                                    AppInspector(
                                        app = selectedApp,
                                        icon = selectedApp?.let { state.apps.icons[it.packageName] },
                                        details = selectedApp?.let { state.apps.details[it.packageName] },
                                        detailsLoading = selectedApp != null && selectedApp.packageName in state.apps.detailsLoading,
                                        detailsError = selectedApp?.let { state.apps.detailsErrors[it.packageName] },
                                        controls = controls,
                                        onLoadDetails = { selectedApp?.let { model.loadAppDetails(it.packageName) } },
                                        onAction = { action -> selectedApp?.let { model.runAppAction(action, it.packageName) } },
                                        onExport = { app -> chooseExportDirectory()?.let { model.exportApks(setOf(app.packageName), it) } },
                                        onDanger = { confirmation = it },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!inlineInspector && inspectorOpen && selectedApp != null) {
                Dialog(
                    onDismissRequest = { inspectorOpen = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Surface(
                        Modifier.width(UiDimensions.appsDialogWidth).fillMaxHeight(0.85f),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = UiDimensions.dialogElevation,
                    ) {
                        AppInspector(
                            app = selectedApp,
                            icon = selectedApp?.let { state.apps.icons[it.packageName] },
                            details = selectedApp?.let { state.apps.details[it.packageName] },
                            detailsLoading = selectedApp.packageName in state.apps.detailsLoading,
                            detailsError = selectedApp?.let { state.apps.detailsErrors[it.packageName] },
                            controls = controls,
                            onLoadDetails = { selectedApp?.let { model.loadAppDetails(it.packageName) } },
                            onAction = { action -> selectedApp?.let { model.runAppAction(action, it.packageName) } },
                            onExport = { app -> chooseExportDirectory()?.let { model.exportApks(setOf(app.packageName), it) } },
                            onDanger = { confirmation = it },
                            onClose = { inspectorOpen = false },
                        )
                    }
                }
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
                OutlinedButton({
                    selectedApp?.let { model.runAppAction(action, it.packageName) }
                    confirmation = null
                }) { Text(message("common.confirm")) }
            },
            dismissButton = { OutlinedButton({ confirmation = null }) { Text(message("common.cancel")) } },
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun InstallButton(model: AppsViewModel, controls: Boolean, modifier: Modifier = Modifier) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(message("apps.importHelp")) } },
        state = rememberTooltipState(),
    ) {
        Button({
            val picks = chooseApkPaths()
            if (picks.isNotEmpty()) model.importApks(picks)
        }, enabled = controls, modifier = modifier.height(UiDimensions.fieldHeight)) {
            ButtonIcon(UiGlyph.Add)
            Text(message("apps.install"))
        }
    }
}

@Composable
private fun RefreshButton(model: AppsViewModel, state: WorkbenchState, controls: Boolean) {
    OutlinedButton(
        onClick = model::refreshApps,
        enabled = controls && !state.apps.loading,
        modifier = Modifier.height(UiDimensions.fieldHeight),
        contentPadding = PaddingValues(horizontal = UiDimensions.refreshButtonHorizontalPadding),
    ) {
        if (state.apps.loading) {
            CircularProgressIndicator(Modifier.size(UiDimensions.progressIndicatorSize), strokeWidth = UiDimensions.progressIndicatorStrokeWidth)
        } else {
            UiIcon(UiGlyph.Refresh)
        }
        Spacer(Modifier.width(UiDimensions.spacing6))
        Text(message("common.refresh"))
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
            Modifier.heightIn(min = UiDimensions.listRowHeight).padding(horizontal = UiDimensions.spacing8, vertical = UiDimensions.spacing4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = marked,
                onCheckedChange = onMark,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = message("apps.selectForExport", app.packageName) },
            )
            AppIcon(icon, Modifier.padding(end = UiDimensions.spacing10).size(UiDimensions.appListIconSize))
            Column(Modifier.weight(1f).padding(end = UiDimensions.spacing12)) {
                Text(
                    app.name ?: message("apps.unknownName"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium,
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
                Text("UID ${app.uid ?: "—"}", style = MaterialTheme.typography.labelSmall)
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
        modifier.size(UiDimensions.appIconSize),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("APK", style = MaterialTheme.typography.labelSmall) }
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
    onClose: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize()) {
        if (app == null) {
            Box(Modifier.fillMaxSize().padding(UiDimensions.spacing20), contentAlignment = Alignment.Center) {
                SupportingText(message("apps.selectApp"))
            }
            return@Box
        }
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(UiDimensions.spacing16),
            verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
                AppIcon(icon, Modifier.size(UiDimensions.appInspectorIconSize))
                Column(Modifier.weight(1f)) {
                    Text(app.name ?: message("apps.unknownName"), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        message(if (app.disabled) "apps.disabled" else "apps.enabled"),
                        color = if (app.disabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (onClose != null) IconButton(onClose) { UiIcon(UiGlyph.Close) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.packageName,
                    Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(
                    onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(AnnotatedString(app.packageName))) } },
                    modifier = Modifier.size(UiDimensions.appCopyButtonSize).semantics { contentDescription = message("apps.copyPackage") },
                ) { UiIcon(UiGlyph.Copy) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Button({ onAction(AppAction.Launch) }, enabled = controls, modifier = Modifier.fillMaxWidth()) {
                ButtonIcon(UiGlyph.Launch)
                Text(message("apps.launch"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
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
            Box(Modifier.fillMaxWidth()) {
                var moreExpanded by remember(app.packageName) { mutableStateOf(false) }
                OutlinedButton({ moreExpanded = true }, enabled = controls, modifier = Modifier.fillMaxWidth()) {
                    Text(message("apps.more"))
                }
                DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(message("apps.details")) },
                        onClick = { moreExpanded = false; onAction(AppAction.Details) },
                    )
                    DropdownMenuItem(
                        text = { Text(message("apps.settings")) },
                        onClick = { moreExpanded = false; onAction(AppAction.Settings) },
                    )
                    DropdownMenuItem(
                        text = { Text(message("apps.apkPath")) },
                        onClick = { moreExpanded = false; onAction(AppAction.ApkPaths) },
                    )
                    DropdownMenuItem(
                        text = { Text(message("apps.exportOne")) },
                        onClick = { moreExpanded = false; onExport(app) },
                    )
                }
            }
            var detailsExpanded by remember(app.packageName) { mutableStateOf(false) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OutlinedButton({ detailsExpanded = !detailsExpanded }, modifier = Modifier.fillMaxWidth()) {
                ButtonIcon(if (detailsExpanded) UiGlyph.ChevronDown else UiGlyph.ChevronRight)
                Text(message("apps.detailsTab"))
            }
            if (detailsExpanded) {
                AppTechnicalDetails(
                    app = app,
                    details = details,
                    loading = detailsLoading,
                    error = detailsError,
                    onLoadDetails = onLoadDetails,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                modifier = Modifier.size(UiDimensions.smallIconButtonSize).semantics { contentDescription = message("common.refreshList") },
            ) { UiIcon(UiGlyph.Refresh) }
        }
    }
    if (loading) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(UiDimensions.smallProgressIndicatorSize), strokeWidth = UiDimensions.progressIndicatorStrokeWidth)
            SupportingText(message("apps.detailsLoading"))
        }
    }
    if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
    AppInfoLine(message("apps.apkPath"), if (details.apkPaths.isEmpty()) "—" else details.apkPaths.joinToString("\n"), maxLines = 8)

    var permissionsExpanded by remember(app.packageName) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message("apps.permissions", details.permissions.size), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        if (details.permissions.size > 6) {
            OutlinedButton({ permissionsExpanded = !permissionsExpanded }) {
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
