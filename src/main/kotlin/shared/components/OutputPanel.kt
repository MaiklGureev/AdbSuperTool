package ru.gureev.shared.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.gureev.shared.Messages.message

@Composable
internal fun OutputPanel(
    output: String,
    busy: Boolean,
    onSave: () -> Unit,
    onClear: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var detached by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val lineCount = remember(output) { output.trimEnd('\r', '\n').lines().size }
    val copy = { clipboard.setText(AnnotatedString(output)) }

    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(UiDimensions.outputHeaderHeight).padding(horizontal = UiDimensions.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UiDimensions.spacing4),
            ) {
                AppOutlinedButton(
                    { expanded = !expanded },
                    Modifier.height(UiDimensions.compactControlHeight),
                    contentPadding = PaddingValues(horizontal = UiDimensions.spacing8),
                ) {
                    ButtonIcon(if (expanded) UiGlyph.ChevronDown else UiGlyph.ChevronRight)
                    Text(message("output.panel"))
                }
                Text(
                    message("output.lineCount", lineCount),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.weight(1f))
                AppOutlinedButton(copy, Modifier.height(UiDimensions.compactControlHeight)) { Text(message("output.copy")) }
                AppOutlinedButton(onSave, Modifier.height(UiDimensions.compactControlHeight), enabled = !busy) { Text(message("output.saveShort")) }
                AppOutlinedButton(onClear, Modifier.height(UiDimensions.compactControlHeight), enabled = !busy) { Text(message("output.clear")) }
                AppOutlinedButton({ detached = true }, Modifier.height(UiDimensions.compactControlHeight)) { Text(message("output.open")) }
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutputText(
                    output = output,
                    modifier = Modifier.fillMaxWidth().heightIn(min = UiDimensions.outputMinimumHeight, max = UiDimensions.outputMaximumHeight)
                        .padding(horizontal = UiDimensions.spacing16, vertical = UiDimensions.spacing12),
                )
            }
        }
    }

    if (detached) {
        OutputDialog(
            output = output,
            busy = busy,
            onCopy = copy,
            onSave = onSave,
            onClose = { detached = false },
        )
    }
}

@Composable
private fun OutputDialog(
    output: String,
    busy: Boolean,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = UiDimensions.dialogElevation,
        ) {
            Column(Modifier.padding(UiDimensions.spacing20), verticalArrangement = Arrangement.spacedBy(UiDimensions.spacing12)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(message("output.panel"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    AppOutlinedButton(onCopy, Modifier.height(UiDimensions.compactControlHeight)) { Text(message("output.copy")) }
                    AppOutlinedButton(onSave, Modifier.height(UiDimensions.compactControlHeight), enabled = !busy) { Text(message("output.saveShort")) }
                    AppOutlinedButton(onClose, Modifier.height(UiDimensions.compactControlHeight)) { Text(message("output.close")) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutputText(output, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun OutputText(output: String, modifier: Modifier = Modifier) {
    SelectionContainer {
        Text(
            text = output,
            modifier = modifier.verticalScroll(rememberScrollState()),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
