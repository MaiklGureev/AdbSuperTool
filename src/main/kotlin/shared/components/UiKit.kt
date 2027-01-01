package ru.gureev.shared.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
    secret: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    onSubmit: (() -> Unit)? = null,
) {
    val fieldTextStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = UiDimensions.inputLineHeight)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val colors = OutlinedTextFieldDefaults.colors()
    val textColor = fieldTextStyle.color.takeOrElse {
        when {
            !enabled -> colors.disabledTextColor
            focused -> colors.focusedTextColor
            else -> colors.unfocusedTextColor
        }
    }
    val visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None
    val labelPadding = if (label == null) {
        Modifier
    } else {
        Modifier.semantics(mergeDescendants = true) {}.padding(top = UiDimensions.inputLabelTopPadding)
    }
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.height(UiDimensions.fieldHeight).then(labelPadding),
            enabled = enabled,
            textStyle = fieldTextStyle.copy(color = textColor),
            cursorBrush = SolidColor(colors.cursorColor),
            keyboardOptions = KeyboardOptions(imeAction = if (onSubmit == null) ImeAction.Default else ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSubmit?.invoke() }),
            singleLine = true,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = value,
                    innerTextField = innerTextField,
                    enabled = enabled,
                    singleLine = true,
                    visualTransformation = visualTransformation,
                    interactionSource = interactionSource,
                    label = label?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
                    placeholder = hint?.let {
                        { Text(it, style = fieldTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    },
                    leadingIcon = leadingIcon,
                    colors = colors,
                    contentPadding = OutlinedTextFieldDefaults.contentPadding(
                        top = UiDimensions.inputVerticalPadding,
                        bottom = UiDimensions.inputVerticalPadding,
                    ),
                )
            },
        )
    }
}

@Composable
internal fun AppSearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true,
) {
    AppInput(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        hint = listOfNotNull(label, hint).joinToString(" · "),
        enabled = enabled,
        leadingIcon = { UiIcon(UiGlyph.Search) },
    )
}
