package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.samfoundsus.splitbuddy.data.GroupCategory

/**
 * Tactile spring press scale that feels snappy and alive without blocking taps.
 */
fun Modifier.springPressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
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

@Composable
fun ExpressivePressInteractionScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "interactionPressScale"
    )
    return scale
}

@Composable
fun MemberAvatar(
    name: String,
    colorIndex: Int,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        Pair(Color(0xFF00696B), Color(0xFFB4F0F2)),
        Pair(Color(0xFFB5543A), Color(0xFFFFDAD1)),
        Pair(Color(0xFF3E6A4E), Color(0xFFCFF0DA)),
        Pair(Color(0xFF5D538C), Color(0xFFE4DDFF)),
        Pair(Color(0xFF8C6320), Color(0xFFFFE5B8)),
        Pair(Color(0xFF286082), Color(0xFFCBE7F9)),
        Pair(Color(0xFF8E4162), Color(0xFFFFD8E8)),
        Pair(Color(0xFF4A6363), Color(0xFFCCE8E8))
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
            style = if (size >= 44.dp) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.labelSmall
            },
            fontWeight = FontWeight.Bold,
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
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val colorIndex = when (GroupCategory.fromKey(categoryKey)) {
        GroupCategory.TRIP -> 0
        GroupCategory.HOME -> 2
        GroupCategory.DINING -> 1
        GroupCategory.EVENT -> 3
        GroupCategory.WEEKEND -> 4
        GroupCategory.OTHER -> 5
    }
    val (fg, bg) = when (colorIndex) {
        0 -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        1 -> MaterialTheme.colorScheme.tertiary to MaterialTheme.colorScheme.tertiaryContainer
        2 -> Color(0xFF2E6B4F) to Color(0xFFCDEFD9)
        3 -> Color(0xFF5D538C) to Color(0xFFE4DDFF)
        4 -> Color(0xFF8C6320) to Color(0xFFFFE5B8)
        else -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.secondaryContainer
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(18.dp))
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (drawableRes != null) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(drawableRes)
            } else {
                null
            }
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFFE6F4F3),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(4f / 3f)
            ) {
                AsyncImage(
                    model = drawableRes,
                    contentDescription = title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (fallbackIcon != null) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(92.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            val interactionSource = remember { MutableInteractionSource() }
            val scale = ExpressivePressInteractionScale(interactionSource, pressedScale = 0.95f)
            Button(
                onClick = onAction,
                interactionSource = interactionSource,
                shape = RoundedCornerShape(24.dp),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier
                    .height(54.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .testTag(actionTestTag)
            ) {
                if (actionIcon != null) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpringClickableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    border: BorderStroke? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: RoundedCornerShape = RoundedCornerShape(26.dp),
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = ExpressivePressInteractionScale(interactionSource, pressedScale = 0.97f)
    Surface(
        shape = shape,
        color = containerColor,
        border = border,
        tonalElevation = 1.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        content()
    }
}
