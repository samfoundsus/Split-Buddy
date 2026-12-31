package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.data.GroupCategory

/**
 * Tactile spring press scale that uses MaterialTheme.motionScheme (auto-respects reduced motion).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun Modifier.springPressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "springPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            while (true) {
                awaitPointerEventScope {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePressInteractionScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "interactionPressScale"
    )
    return scale
}

@Composable
fun MemberAvatar(
    name: String,
    colorIndex: Int,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    // User-chosen swatch palette for distinguishing members
    val palette = listOf(
        Pair(Color(0xFF0E5C3E), Color(0xFFC0EFD4)),
        Pair(Color(0xFF8E3B25), Color(0xFFFFDAD1)),
        Pair(Color(0xFF2B5B4A), Color(0xFFC9EEDB)),
        Pair(Color(0xFF4A4278), Color(0xFFE4DDFF)),
        Pair(Color(0xFF735017), Color(0xFFFFE5B8)),
        Pair(Color(0xFF1E5070), Color(0xFFCBE7F9)),
        Pair(Color(0xFF7A3454), Color(0xFFFFD8E8)),
        Pair(Color(0xFF3E554F), Color(0xFFCCE8E0))
    )
    val (bgAccent, containerTint) = palette[colorIndex.mod(palette.size)]
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerTint),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = bgAccent,
            maxLines = 1
        )
    }
}

fun groupCategoryIcon(categoryKey: String): ImageVector {
    return when (GroupCategory.fromKey(categoryKey)) {
        GroupCategory.TRIP -> AppIcons.FlightTakeoff
        GroupCategory.HOME -> AppIcons.Home
        GroupCategory.DINING -> AppIcons.Restaurant
        GroupCategory.EVENT -> AppIcons.Celebration
        GroupCategory.WEEKEND -> AppIcons.Explore
        GroupCategory.OTHER -> AppIcons.ReceiptLong
    }
}

@Composable
fun GroupCategoryBadge(
    categoryKey: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = when (GroupCategory.fromKey(categoryKey)) {
        GroupCategory.TRIP -> MaterialTheme.colorScheme.onPrimaryContainer to MaterialTheme.colorScheme.primaryContainer
        GroupCategory.HOME -> MaterialTheme.colorScheme.onSecondaryContainer to MaterialTheme.colorScheme.secondaryContainer
        GroupCategory.DINING -> MaterialTheme.colorScheme.onTertiaryContainer to MaterialTheme.colorScheme.tertiaryContainer
        GroupCategory.EVENT -> MaterialTheme.colorScheme.onPrimaryContainer to MaterialTheme.colorScheme.primaryContainer
        GroupCategory.WEEKEND -> MaterialTheme.colorScheme.onTertiaryContainer to MaterialTheme.colorScheme.tertiaryContainer
        GroupCategory.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = groupCategoryIcon(categoryKey),
            contentDescription = GroupCategory.fromKey(categoryKey).label,
            tint = fg,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
fun EmptyStateIllustrationCard(
    drawableRes: Int?,
    fallbackIcon: ImageVector? = null,
    title: String,
    body: String,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    actionTestTag: String = "empty_state_action",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val icon = fallbackIcon ?: AppIcons.ReceiptLong
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        if (body.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            ExpressivePillButton(
                label = actionLabel,
                icon = actionIcon,
                onClick = onAction,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag(actionTestTag)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpringClickableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    border: BorderStroke? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape? = null,
    position: GroupedItemPosition = GroupedItemPosition.SINGLE,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val scale = ExpressivePressInteractionScale(interactionSource, pressedScale = 0.985f)

    val resolvedShape: Shape = if (shape != null) {
        val corner by animateDpAsState(
            targetValue = if (pressed) 16.dp else 26.dp,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "cardCorner"
        )
        if (pressed) RoundedCornerShape(corner) else shape
    } else {
        rememberGroupedItemShape(position = position, pressed = pressed)
    }

    Surface(
        shape = resolvedShape,
        color = containerColor,
        border = border,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(resolvedShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick?.let { callback ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        callback()
                    }
                }
            )
    ) {
        content()
    }
}
