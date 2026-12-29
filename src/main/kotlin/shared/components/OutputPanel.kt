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
import androidx.compose.ui.unit.dp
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
    var expanded by remember { mutableStateOf(true) }
    var detached by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val lineCount = remember(output) { output.trimEnd('\r', '\n').lines().size }
    val copy = { clipboard.setText(AnnotatedString(output)) }

    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppTextButton(
                    { expanded = !expanded },
                    Modifier.height(AppCompactControlHeight),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(if (expanded) "▾" else "▸")
                    Spacer(Modifier.width(6.dp))
                    Text(message("output.panel"))
                }
                Text(
                    message("output.lineCount", lineCount),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.weight(1f))
                AppTextButton(copy, Modifier.height(AppCompactControlHeight)) { Text(message("output.copy")) }
                AppTextButton(onSave, Modifier.height(AppCompactControlHeight), enabled = !busy) { Text(message("output.saveShort")) }
                AppTextButton(onClear, Modifier.height(AppCompactControlHeight), enabled = !busy) { Text(message("output.clear")) }
                AppTextButton({ detached = true }, Modifier.height(AppCompactControlHeight)) { Text(message("output.open")) }
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutputText(
                    output = output,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 280.dp).padding(horizontal = 16.dp, vertical = 12.dp),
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
            tonalElevation = 6.dp,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(message("output.panel"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    AppTextButton(onCopy, Modifier.height(AppCompactControlHeight)) { Text(message("output.copy")) }
                    AppTextButton(onSave, Modifier.height(AppCompactControlHeight), enabled = !busy) { Text(message("output.saveShort")) }
                    AppTextButton(onClose, Modifier.height(AppCompactControlHeight)) { Text(message("output.close")) }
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
