package ru.gureev.feature.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import ru.gureev.shared.components.AppButton as Button
import ru.gureev.shared.components.AppFilterChip as FilterChip
import ru.gureev.shared.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.shared.components.ActivityText
import ru.gureev.shared.components.Panel
import ru.gureev.shared.components.SupportingText
import ru.gureev.shared.components.UiDimensions
import ru.gureev.shared.components.chooseFile
import ru.gureev.workbench.Activity
import ru.gureev.workbench.WorkbenchState

@Composable
internal fun ScreenPage(
    model: ScreenViewModel,
    state: WorkbenchState,
    ready: Boolean,
    onInstallScrcpy: () -> Unit,
) {
    var viewOnly by remember { mutableStateOf(false) }
    var audio by remember { mutableStateOf(true) }
    val running = state.screen.activity is Activity.Running
    val enabled = ready && Tool.Scrcpy in state.paths && !running
    Panel(message("screen.panel")) {
        SupportingText(message("screen.controlHelp"))
        Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
            FilterChip(viewOnly, { viewOnly = !viewOnly }, { Text(message("screen.viewOnly")) }, enabled = !running)
            FilterChip(audio, { audio = !audio }, { Text(message("screen.audio")) }, enabled = !running)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
            Button({ model.startScreen(control = !viewOnly, audio = audio) }, enabled = enabled) {
                Text(if (viewOnly) message("screen.openViewer") else message("screen.openControl"))
            }
            OutlinedButton({
                chooseFile(message("screen.recordDialog"), true, "android-screen.mkv")?.let {
                    model.startScreen(control = !viewOnly, audio = audio, recording = it)
                }
            }, enabled = enabled) { Text(message("screen.record")) }
            OutlinedButton({
                chooseFile(message("screen.saveScreenshot"), true, "android-screen.png")?.let(model::screenshot)
            }, enabled = ready && state.activity !is Activity.Running) { Text(message("screen.screenshot")) }
        }
        if (state.screenActive) {
            Row(horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing8)) {
                if (state.screen.embeddingSupported) {
                    OutlinedButton(if (state.screen.detached) model::attachScreen else model::detachScreen) {
                        Text(message(if (state.screen.detached) "screen.attach" else "screen.detach"))
                    }
                }
                OutlinedButton(model::stopScreen) { Text(message("screen.stop")) }
            }
            SupportingText(message(if (state.screen.detached) "screen.detachedHelp" else "screen.embeddedHelp"))
        } else if (running) {
            SupportingText(message("screen.closeHelp"))
        }
        if (Tool.Scrcpy !in state.paths) {
            OutlinedButton({ onInstallScrcpy() }, enabled = state.activity !is Activity.Running) { Text(message("screen.installScrcpy")) }
        }
        ActivityText(state.screen.activity)
    }
    if (state.screen.output.isNotBlank()) SelectionContainer { Text(state.screen.output, fontFamily = FontFamily.Monospace) }
}
