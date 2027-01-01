package ru.gureev.workbench

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ru.gureev.model.Device
import ru.gureev.model.Tool
import ru.gureev.shared.AppInfo
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Choices
import ru.gureev.shared.components.StatusLabel
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.UiGlyph
import ru.gureev.shared.components.UiIcon
import ru.gureev.shared.components.deviceStatus
import ru.gureev.feature.devices.DeviceState

internal enum class Section(private val titleKey: String) {
    Connection("navigation.connection"), Device("navigation.device"), Debug("navigation.debug"), Setup("navigation.setup");

    val title: String get() = message(titleKey)
}

internal enum class Page(private val titleKey: String, val section: Section) {
    Devices("navigation.devices", Section.Connection),
    Apps("navigation.apps", Section.Device),
    Processes("navigation.processes", Section.Device),
    Screen("navigation.screen", Section.Device),
    Files("navigation.files", Section.Device),
    Logs("navigation.logcat", Section.Debug),
    Diagnostics("navigation.diagnostics", Section.Debug),
    Console("navigation.console", Section.Debug),
    Tools("navigation.tools", Section.Setup);

    val title: String get() = message(titleKey)
}

@Composable
internal fun Navigation(
    page: Page,
    theme: Theme,
    language: Language,
    navigate: (Page) -> Unit,
    changeTheme: (Theme) -> Unit,
    changeLanguage: (Language) -> Unit,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surface,
        modifier = Modifier.width(if (compact) UiDimensions.navigationCompactWidth else UiDimensions.navigationWidth).fillMaxHeight(),
    ) {
        Column {
            Row(
                Modifier.height(UiDimensions.navigationBrandHeight)
                    .padding(horizontal = if (compact) UiDimensions.navigationCompactBrandPadding else UiDimensions.navigationBrandPadding),
                horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing10),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = MaterialTheme.shapes.small, color = colors.primaryContainer) {
                    Canvas(Modifier.size(UiDimensions.navigationLogoSize)) {
                        val ink = colors.onPrimaryContainer
                        val stroke = UiDimensions.navigationLogoStrokeWidth.toPx()
                        drawLine(ink, Offset(size.width * .27f, size.height * .32f), Offset(size.width * .45f, size.height * .50f), stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .45f, size.height * .50f), Offset(size.width * .27f, size.height * .68f), stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .53f, size.height * .68f), Offset(size.width * .74f, size.height * .68f), stroke, StrokeCap.Round)
                    }
                }
                if (!compact) {
                    Text(message("app.name"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).selectableGroup()
                    .padding(horizontal = if (compact) UiDimensions.spacing8 else UiDimensions.spacing12, vertical = UiDimensions.spacing10),
                verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing10),
            ) {
                for (section in Section.entries) {
                    Column(verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing2)) {
                        if (!compact) {
                            Text(
                                section.title,
                                Modifier.padding(horizontal = UiDimensions.spacing10, vertical = UiDimensions.spacing3),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        for (item in Page.entries.filter { it.section == section }) {
                            NavigationItem(item, item == page, compact) { navigate(item) }
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Box(
                Modifier.padding(horizontal = if (compact) UiDimensions.spacing8 else UiDimensions.spacing14, vertical = UiDimensions.spacing6)
                    .semantics { contentDescription = message("language.label", language.title) },
            ) {
                Choices(
                    if (compact) "" else message("language.label", language.title),
                    Language.entries,
                    Language::title,
                    fillWidth = true,
                    contentPadding = PaddingValues(horizontal = if (compact) UiDimensions.spacing4 else UiDimensions.spacing12, vertical = UiDimensions.spacing6),
                    leadingIcon = if (compact) ({ LanguageIcon() }) else null,
                    selected = changeLanguage,
                )
            }
            Box(
                Modifier.padding(horizontal = if (compact) UiDimensions.spacing8 else UiDimensions.spacing14, vertical = UiDimensions.spacing6)
                    .semantics { contentDescription = message("theme.label", theme.title) },
            ) {
                Choices(
                    if (compact) "" else message("theme.label", theme.title),
                    Theme.entries,
                    Theme::title,
                    fillWidth = true,
                    contentPadding = PaddingValues(horizontal = if (compact) UiDimensions.spacing4 else UiDimensions.spacing12, vertical = UiDimensions.spacing6),
                    leadingIcon = if (compact) ({ ThemeIcon() }) else null,
                    selected = changeTheme,
                )
            }
            if (!compact) {
                Text(
                    message("app.version", AppInfo.version),
                    Modifier.padding(start = UiDimensions.spacing14, end = UiDimensions.spacing14, bottom = UiDimensions.spacing12),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PageIcon(page: Page, color: Color) {
    val glyph = when (page) {
        Page.Devices -> UiGlyph.Devices
        Page.Apps -> UiGlyph.Apps
        Page.Processes -> UiGlyph.Processes
        Page.Screen -> UiGlyph.Screen
        Page.Files -> UiGlyph.Files
        Page.Logs -> UiGlyph.Logcat
        Page.Diagnostics -> UiGlyph.Diagnostics
        Page.Console -> UiGlyph.Console
        Page.Tools -> UiGlyph.Tools
    }
    UiIcon(glyph, color = color)
}

@Composable
private fun LanguageIcon() {
    UiIcon(UiGlyph.Language)
}

@Composable
private fun ThemeIcon() {
    UiIcon(UiGlyph.Theme)
}

@Composable
private fun NavigationItem(item: Page, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(UiDimensions.navigationItemHeight).clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.primaryContainer else colors.surface)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (compact) UiDimensions.none else UiDimensions.spacing10)
            .semantics { contentDescription = item.title },
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected && !compact) {
            Box(
                Modifier.width(UiDimensions.navigationSelectionWidth).height(UiDimensions.navigationSelectionHeight)
                    .clip(CircleShape).background(colors.primary),
            )
            Spacer(Modifier.width(UiDimensions.spacing8))
        }
        PageIcon(
            page = item,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
        if (!compact) {
            Spacer(Modifier.width(UiDimensions.spacing10))
            Text(
                item.title,
                style = if (selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun DeviceBar(state: WorkbenchState, select: (Device) -> Unit, compact: Boolean = false) {
    val available = state.devices as? DeviceState.Available
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().height(UiDimensions.deviceBarHeight)
                .padding(horizontal = if (compact) UiDimensions.contentCompactHorizontalPadding else UiDimensions.contentHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compact) {
                Text(message("device.active"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val selected = available?.selected
            Choices(
                selected?.let { it.model.ifBlank { it.serial } } ?: message("device.noneSelected"),
                available?.devices.orEmpty(),
                { "${it.model.ifBlank { it.serial }} · ${it.serial} · ${deviceStatus(it)}" },
                maxWidth = if (compact) UiDimensions.compactChoiceMaxWidth else UiDimensions.choiceMaxWidth,
                selected = select,
            )
            if (selected != null) StatusLabel(deviceStatus(selected), selected.ready)
            Spacer(Modifier.weight(1f))
            if (!compact) {
                for (tool in Tool.entries) {
                    StatusLabel(
                        label = tool.title,
                        ready = tool in state.paths,
                        description = if (tool in state.paths) message("common.readyStatus") else message("common.missingStatus"),
                    )
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun PageTitle(page: Page) {
    Text(
        page.title,
        Modifier.padding(top = UiDimensions.pageTitleTopPadding, bottom = UiDimensions.spacing2),
        style = MaterialTheme.typography.headlineLarge,
    )
}
