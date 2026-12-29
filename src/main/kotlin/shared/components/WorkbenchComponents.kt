package ru.gureev.shared.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.gureev.model.Device
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.Activity

@Composable
internal fun StatusLabel(label: String, ready: Boolean, description: String? = null) {
    val colors = MaterialTheme.colorScheme
    val tint = if (ready) colors.primary else colors.onSurfaceVariant
    val text = if (description == null) label else "$label · $description"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
        Text(text, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun deviceStatus(device: Device): String = when (device.state) {
    "device" -> message("device.connected")
    "unauthorized" -> message("device.unauthorized")
    "offline" -> message("device.offline")
    "no permissions" -> message("device.usbDenied")
    else -> device.state
}

@Composable
internal fun Panel(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun SupportingText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ActivityText(activity: Activity) {
    when (activity) {
        Activity.Idle -> Unit
        is Activity.Running -> Text(activity.title, color = MaterialTheme.colorScheme.primary)
        is Activity.Done -> Text(message("common.done", activity.title))
        is Activity.Failed -> Text(activity.message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    enabled: Boolean = true,
    secret: Boolean = false,
    hint: String? = null,
    onSubmit: (() -> Unit)? = null,
) {
    val fieldTextStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp)
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.height(AppControlHeight),
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        placeholder = hint?.let {
            { Text(it, style = fieldTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        singleLine = true,
        textStyle = fieldTextStyle,
        keyboardOptions = KeyboardOptions(imeAction = if (onSubmit == null) ImeAction.Default else ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit?.invoke() }),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
internal fun <T> Choices(
    label: String, items: List<T>, title: (T) -> String, enabled: Boolean = true,
    modifier: Modifier = Modifier, maxWidth: Dp = 285.dp, fillWidth: Boolean = false, selected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(if (fillWidth) modifier.fillMaxWidth() else modifier) {
        AppOutlinedButton(
            { expanded = true },
            modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier).widthIn(max = maxWidth),
            enabled = enabled && items.isNotEmpty(),
        ) {
            Text(label, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (items.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text("▾")
            }
        }
        DropdownMenu(expanded, { expanded = false }) {
            for (item in items) DropdownMenuItem({ Text(title(item)) }, { expanded = false; selected(item) })
        }
    }
}
