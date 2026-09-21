package com.rusty.sofa.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.data.model.Priority
import com.rusty.sofa.ui.theme.Dimens
import com.rusty.sofa.ui.theme.SofaColors

typealias ColumnScopeAlias = androidx.compose.foundation.layout.ColumnScope

/**
 * Shared "press down slightly" feedback used by every tappable surface in
 * this file - on a touch panel with no cursor/hover state, a little bit of
 * physical-feeling squash on press is most of what separates "a button"
 * from "a colored rectangle that happens to respond to taps".
 */
@Composable
fun rememberPressScale(pressedScale: Float = 0.96f): Pair<MutableInteractionSource, Float> {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(120),
        label = "pressScale",
    )
    return interactionSource to scale
}

@Composable
fun SofaCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(Dimens.gapMedium),
    outlined: Boolean = true,
    content: @Composable ColumnScopeAlias.() -> Unit,
) {
    val shape = RoundedCornerShape(Dimens.cardCorner)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .then(
                if (outlined) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                } else {
                    Modifier
                },
            )
            .padding(padding),
        content = content,
    )
}

/** A small colored circular badge behind an icon - the "designed" alternative to a bare tinted icon. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(containerColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun BigActionButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    onAccent: Color = MaterialTheme.colorScheme.onPrimary,
    /** Fill whatever height the parent gives instead of the fixed mode-button height (Home's resizable Modes card). */
    fillHeight: Boolean = false,
    /** Drop the icon badge when the button is too short to fit it and the label. */
    showIcon: Boolean = true,
    onClick: () -> Unit,
) {
    val (interactionSource, scale) = rememberPressScale()
    val shape = RoundedCornerShape(Dimens.cardCorner)
    Column(
        modifier = modifier
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.height(Dimens.bigModeButtonHeight))
            .scale(scale)
            // clip(), not just background(shape): Compose doesn't clip
            // children to a parent's bounds by default, so if icon+label
            // ever runs slightly taller than this fixed height (e.g. a
            // longer label at a narrower width), the overflow used to
            // silently bleed into whatever was laid out next instead of
            // just getting cropped - clipping makes that fail safely.
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = Dimens.gapMedium, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showIcon) {
            IconBadge(icon, containerColor = accent, contentColor = onAccent, size = 26.dp)
            Spacer(Modifier.height(2.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RemoteButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.remoteButtonSize,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val (interactionSource, scale) = rememberPressScale(0.9f)
    val bg = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .background(bg, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(size / 2.2f))
    }
}

@Composable
fun PillButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val (interactionSource, scale) = rememberPressScale(0.95f)
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .height(Dimens.minTouchTarget)
            .scale(scale)
            .background(bg, RoundedCornerShape(50))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        }
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ConnectionDot(state: ConnState, modifier: Modifier = Modifier) {
    val color = when (state) {
        ConnState.CONNECTED -> SofaColors.current.success
        ConnState.CONNECTING -> SofaColors.current.warn
        ConnState.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .size(9.dp)
            .background(color, CircleShape),
    )
}

@Composable
fun StatusRow(label: String, state: ConnState, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapSmall),
    ) {
        ConnectionDot(state)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier,
    )
}

/**
 * Shared top chrome for every non-Home screen: back button, title, and an
 * optional trailing slot (status badge, settings icon, ...). Pulling this
 * into one place is what keeps every screen's header pixel-identical
 * instead of five slightly-different hand-rolled Rows.
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (RowScopeAlias.() -> Unit)? = null,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke(this)
    }
}

typealias RowScopeAlias = androidx.compose.foundation.layout.RowScope

/** A centered icon + message for "nothing here yet" states - replaces bare gray Text everywhere. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = Dimens.gapLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
        )
        Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = SofaColors.current.faintText)
        }
    }
}

/** Color-coded priority marker used by assignments/tasks lists. */
@Composable
fun PriorityDot(priority: Priority, modifier: Modifier = Modifier) {
    val color = when (priority) {
        Priority.LOW -> MaterialTheme.colorScheme.tertiary
        Priority.MEDIUM -> SofaColors.current.warn
        Priority.HIGH -> SofaColors.current.danger
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .background(color, CircleShape),
    )
}

/** A hairline divider tuned to sit quietly against surfaceContainer, for separating rows within a card. */
@Composable
fun SofaDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}
