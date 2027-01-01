package ru.gureev.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.Field
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.StatusLabel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.deviceStatus
import ru.gureev.feature.devices.DeviceState
import ru.gureev.workbench.WorkbenchState

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun DevicesPage(
    model: DevicesViewModel,
    state: WorkbenchState,
    busy: Boolean,
    onInstallAdb: () -> Unit,
) {
    var endpoint by remember { mutableStateOf("") }
    var pairEndpoint by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val adbReady = Tool.Adb in state.paths && !busy
    Panel(message("device.connectedList")) {
        when (val devices = state.devices) {
            DeviceState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            DeviceState.MissingAdb -> SupportingText(message("device.installPlatformTools"))
            is DeviceState.Failed -> Text(devices.message, color = MaterialTheme.colorScheme.error)
            is DeviceState.Available -> {
                if (devices.devices.isEmpty()) SupportingText(message("device.empty"))
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing6)) {
                    for (device in devices.devices) {
                        val selected = device == devices.selected
                        val colors = MaterialTheme.colorScheme
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
                                .selectable(selected, role = Role.RadioButton) { model.select(device) }.padding(UiDimensions.spacing12),
                            horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing12), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing2)) {
                                Text(device.model.ifBlank { device.serial }, style = MaterialTheme.typography.titleMedium)
                                if (device.model.isNotBlank()) {
                                    Text(device.serial, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                                }
                                if (device.state == "unauthorized") SupportingText(message("device.confirmUsb"))
                            }
                            StatusLabel(deviceStatus(device), device.ready)
                        }
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
            if (Tool.Adb !in state.paths) {
                Button({ onInstallAdb() }, enabled = !busy) { Text(message("device.downloadAdb")) }
            }
            OutlinedButton(model::refresh) { Text(message("common.refreshList")) }
            OutlinedButton(model::reconnect, enabled = adbReady) { Text(message("device.reconnect")) }
        }
    }
    Panel(message("device.wireless")) {
        Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing18), modifier = Modifier.height(IntrinsicSize.Min)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
                Text(message("navigation.connection"), style = MaterialTheme.typography.titleSmall)
                Field(
                    endpoint, { endpoint = it }, message("device.connectAddress"), Modifier.fillMaxWidth(),
                    hint = message("device.connectAddressHint"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing6)) {
                    Button({ model.connectWifi(endpoint) }, enabled = adbReady && endpoint.isNotBlank()) { Text(message("device.connect")) }
                    OutlinedButton({ model.disconnectWifi(endpoint) }, enabled = adbReady && endpoint.isNotBlank()) { Text(message("device.disconnect")) }
                }
            }
            VerticalDivider(Modifier.fillMaxHeight())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
                Text(message("device.pairAndroid"), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
                    Field(
                        pairEndpoint, { pairEndpoint = it }, message("device.pairAddress"), Modifier.weight(1f),
                        hint = message("device.pairAddressHint"),
                    )
                    Field(
                        code, { code = it.filter { char -> char in '0'..'9' }.take(6) }, message("device.pairCode"),
                        Modifier.width(UiDimensions.devicePairCodeWidth), secret = true, hint = message("device.pairCodeHint"),
                    )
                }
                OutlinedButton({
                    model.pair(pairEndpoint, code)
                    code = ""
                }, enabled = adbReady && pairEndpoint.isNotBlank() && code.length == 6) { Text(message("device.pair")) }
            }
        }
    }
}
