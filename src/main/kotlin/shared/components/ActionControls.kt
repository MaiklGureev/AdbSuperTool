package ru.gureev.shared.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.awt.Cursor

internal val AppControlHeight = 56.dp
internal val AppCompactControlHeight = 40.dp

@Composable
internal fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ActionContainer(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ActionStyle(
            container = colors.primary,
            content = colors.onPrimary,
            hoveredContainer = colors.primary.blend(colors.onPrimary, 0.12f),
            hoveredContent = colors.onPrimary,
        ),
        content = content,
    )
}

@Composable
internal fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = DefaultButtonPadding,
    danger: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ActionContainer(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ActionStyle(
            container = Color.Transparent,
            content = if (danger) colors.error else colors.primary,
            hoveredContainer = colors.hoverContainer(danger),
            hoveredContent = if (danger) colors.onErrorContainer else colors.onPrimaryContainer,
            border = if (danger) colors.error else colors.outlineVariant,
            hoveredBorder = if (danger) colors.error else colors.primary,
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
internal fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = DefaultTextPadding,
    danger: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ActionContainer(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ActionStyle(
            container = Color.Transparent,
            content = if (danger) colors.error else colors.primary,
            hoveredContainer = colors.hoverContainer(danger),
            hoveredContent = if (danger) colors.onErrorContainer else colors.onPrimaryContainer,
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
internal fun AppFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ActionContainer(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ActionStyle(
            container = if (danger) colors.errorContainer else colors.secondaryContainer,
            content = if (danger) colors.onErrorContainer else colors.onSecondaryContainer,
            hoveredContainer = if (danger) colors.error else colors.primary,
            hoveredContent = if (danger) colors.onError else colors.onPrimary,
        ),
        content = content,
    )
}

@Composable
internal fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ActionContainer(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ActionStyle(
            container = Color.Transparent,
            content = colors.onSurfaceVariant,
            hoveredContainer = colors.primaryContainer,
            hoveredContent = colors.onPrimaryContainer,
        ),
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        minWidth = AppCompactControlHeight,
        minHeight = AppCompactControlHeight,
    ) { content() }
}

@Composable
internal fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    ActionContainer(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = ActionStyle(
            container = if (selected) colors.secondaryContainer else Color.Transparent,
            content = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            hoveredContainer = colors.primaryContainer,
            hoveredContent = colors.onPrimaryContainer,
            border = if (selected) colors.primary.copy(alpha = 0.45f) else colors.outlineVariant,
            hoveredBorder = colors.primary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        minWidth = 0.dp,
        minHeight = AppControlHeight,
    ) { label() }
}

@Composable
private fun ActionContainer(
    onClick: () -> Unit,
    style: ActionStyle,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.small,
    contentPadding: PaddingValues = DefaultButtonPadding,
    minWidth: Dp = 64.dp,
    minHeight: Dp = AppControlHeight,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val active = hovered || pressed
    val targetContainer = when {
        pressed -> style.hoveredContainer.blend(style.hoveredContent, 0.08f)
        hovered -> style.hoveredContainer
        else -> style.container
    }
    val targetContent = if (active) style.hoveredContent else style.content
    val targetBorder = when {
        focused -> style.hoveredBorder ?: style.border
        hovered -> style.hoveredBorder ?: style.border
        else -> style.border
    }
    val container by controlColor(targetContainer)
    val foreground by controlColor(targetContent)
    val borderColor by controlColor(targetBorder ?: Color.Transparent)
    val actualContainer = if (enabled) container else style.container.copy(alpha = style.container.alpha * 0.25f)
    val actualContent = if (enabled) foreground else colors.onSurface.copy(alpha = 0.38f)
    val actualBorder = if (enabled) borderColor else style.border?.copy(alpha = 0.35f) ?: Color.Transparent

    CompositionLocalProvider(
        LocalContentColor provides actualContent,
        LocalTextStyle provides MaterialTheme.typography.labelLarge,
    ) {
        Box(
            modifier
                .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
                .actionCursor(enabled)
                .clip(shape)
                .background(actualContainer)
                .then(
                    if (style.border != null || focused) Modifier.border(1.dp, actualBorder, shape) else Modifier,
                )
                .clickable(
                    interactionSource = source,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

private data class ActionStyle(
    val container: Color,
    val content: Color,
    val hoveredContainer: Color,
    val hoveredContent: Color,
    val border: Color? = null,
    val hoveredBorder: Color? = null,
)

@Composable
private fun controlColor(target: Color) = animateColorAsState(target, animationSpec = tween(120))

private fun ColorScheme.hoverContainer(danger: Boolean) = if (danger) errorContainer else primaryContainer

private fun Modifier.actionCursor(enabled: Boolean): Modifier = if (enabled) {
    pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)))
} else {
    this
}

private fun Color.blend(other: Color, fraction: Float) = Color(
    red = red + (other.red - red) * fraction,
    green = green + (other.green - green) * fraction,
    blue = blue + (other.blue - blue) * fraction,
    alpha = alpha + (other.alpha - alpha) * fraction,
)

private val DefaultButtonPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
private val DefaultTextPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
