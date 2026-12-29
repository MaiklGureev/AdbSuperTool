package ru.gureev.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import ru.gureev.ui.components.AppButton as Button
import ru.gureev.ui.components.AppFilterChip as FilterChip
import ru.gureev.ui.components.AppOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.ui.components.ActivityText
import ru.gureev.ui.components.Panel
import ru.gureev.ui.components.SupportingText
import ru.gureev.ui.components.chooseFile
import ru.gureev.viewmodel.Activity
import ru.gureev.viewmodel.WorkbenchState
import ru.gureev.viewmodel.WorkbenchViewModel

@Composable
internal fun ScreenPage(model: WorkbenchViewModel, state: WorkbenchState, ready: Boolean) {
    var viewOnly by remember { mutableStateOf(false) }
    var audio by remember { mutableStateOf(true) }
    val running = state.screen is Activity.Running
    val enabled = ready && Tool.Scrcpy in state.paths && !running
    Panel(message("screen.panel")) {
        SupportingText(message("screen.controlHelp"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(viewOnly, { viewOnly = !viewOnly }, { Text(message("screen.viewOnly")) }, enabled = !running)
            FilterChip(audio, { audio = !audio }, { Text(message("screen.audio")) }, enabled = !running)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.screenEmbeddingSupported) {
                    OutlinedButton(if (state.screenDetached) model::attachScreen else model::detachScreen) {
                        Text(message(if (state.screenDetached) "screen.attach" else "screen.detach"))
                    }
                }
                OutlinedButton(model::stopScreen) { Text(message("screen.stop")) }
            }
            SupportingText(message(if (state.screenDetached) "screen.detachedHelp" else "screen.embeddedHelp"))
        } else if (running) {
            SupportingText(message("screen.closeHelp"))
        }
        if (Tool.Scrcpy !in state.paths) {
            OutlinedButton({ model.install(Tool.Scrcpy) }, enabled = state.activity !is Activity.Running) { Text(message("screen.installScrcpy")) }
        }
        ActivityText(state.screen)
    }
    if (state.screenOutput.isNotBlank()) SelectionContainer { Text(state.screenOutput, fontFamily = FontFamily.Monospace) }
}
