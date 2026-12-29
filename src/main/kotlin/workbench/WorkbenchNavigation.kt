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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ru.gureev.model.Device
import ru.gureev.shared.AppInfo
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Choices
import ru.gureev.shared.components.StatusLabel
import ru.gureev.shared.components.deviceStatus
import ru.gureev.feature.devices.DeviceState
import ru.gureev.workbench.Language
import ru.gureev.workbench.Theme
import ru.gureev.workbench.WorkbenchState

internal enum class Section(private val titleKey: String) {
    Connection("navigation.connection"), Device("navigation.device"), Debug("navigation.debug"), Setup("navigation.setup");

    val title: String get() = message(titleKey)
}

internal enum class Page(private val titleKey: String, val section: Section) {
    Devices("navigation.devices", Section.Connection),
    Apps("navigation.apps", Section.Device), Processes("navigation.processes", Section.Device),
    Screen("navigation.screen", Section.Device), Files("navigation.files", Section.Device),
    Logs("navigation.logcat", Section.Debug), Diagnostics("navigation.diagnostics", Section.Debug), Console("navigation.console", Section.Debug),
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
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface, modifier = Modifier.width(224.dp).fillMaxHeight()) {
        Column {
            Row(
                Modifier.height(72.dp).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = MaterialTheme.shapes.small, color = colors.primaryContainer) {
                    Canvas(Modifier.size(34.dp)) {
                        val ink = colors.onPrimaryContainer
                        val stroke = 1.8.dp.toPx()
                        drawLine(ink, Offset(size.width * .27f, size.height * .32f), Offset(size.width * .45f, size.height * .50f), stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .45f, size.height * .50f), Offset(size.width * .27f, size.height * .68f), stroke, StrokeCap.Round)
                        drawLine(ink, Offset(size.width * .53f, size.height * .68f), Offset(size.width * .74f, size.height * .68f), stroke, StrokeCap.Round)
                    }
                }
                Text(message("app.name"), style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (section in Section.entries) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            section.title, Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                        )
                        for (item in Page.entries.filter { it.section == section }) {
                            val selected = item == page
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 34.dp).clip(MaterialTheme.shapes.small)
                                    .background(if (selected) colors.primaryContainer else colors.surface)
                                    .selectable(selected, role = Role.Tab) { navigate(item) }.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (selected) {
                                    Box(Modifier.width(2.dp).height(14.dp).clip(CircleShape).background(colors.primary))
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    item.title,
                                    style = if (selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp)) {
                Choices(message("language.label", language.title), Language.entries, Language::title, fillWidth = true, selected = changeLanguage)
            }
            Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Choices(message("theme.label", theme.title), Theme.entries, Theme::title, fillWidth = true, selected = changeTheme)
            }
            Text(
                message("app.version", AppInfo.version),
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun DeviceBar(state: WorkbenchState, select: (Device) -> Unit) {
    val available = state.devices as? DeviceState.Available
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(message("device.active"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val selected = available?.selected
            Choices(
                selected?.let { it.model.ifBlank { it.serial } } ?: message("device.noneSelected"),
                available?.devices.orEmpty(),
                { "${it.model.ifBlank { it.serial }} · ${it.serial} · ${deviceStatus(it)}" },
                selected = select,
            )
            if (selected != null) StatusLabel(deviceStatus(selected), selected.ready)
        }
    }
    HorizontalDivider()
}

@Composable
internal fun PageTitle(page: Page) {
    Text(page.title, Modifier.padding(top = 22.dp, bottom = 2.dp), style = MaterialTheme.typography.headlineLarge)
}
