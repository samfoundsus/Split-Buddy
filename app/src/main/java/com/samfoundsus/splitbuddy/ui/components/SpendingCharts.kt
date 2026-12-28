package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.ExpenseCategory
import com.samfoundsus.splitbuddy.data.ExpenseUiItem
import com.samfoundsus.splitbuddy.data.MemberBalance
import com.samfoundsus.splitbuddy.data.SpendingChartSlice

fun expenseCategoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.FOOD -> AppIcons.Restaurant
    ExpenseCategory.TRAVEL -> AppIcons.DirectionsCar
    ExpenseCategory.STAY -> AppIcons.Hotel
    ExpenseCategory.SHOPPING -> AppIcons.ShoppingBag
    ExpenseCategory.ENTERTAINMENT -> AppIcons.ConfirmationNumber
    ExpenseCategory.UTILITIES -> AppIcons.ReceiptLong
    ExpenseCategory.HEALTH -> AppIcons.LocalHospital
    ExpenseCategory.OTHER -> AppIcons.Category
}

private enum class BreakdownMode(val label: String) {
    Category("By category"),
    Member("By member")
}

private val memberSlicePalette = listOf(
    0xFF00696B,
    0xFFD96B43,
    0xFF3A7B5C,
    0xFF5D538C,
    0xFFB07D2B,
    0xFF2B6FA1,
    0xFFC25B84,
    0xFF5B6D6D
)

@Composable
fun SpendingBreakdownCard(
    expenses: List<ExpenseUiItem>,
    balances: List<MemberBalance>,
    currencyCode: String,
    totalSpendMinor: Long,
    modifier: Modifier = Modifier
) {
    if (expenses.isEmpty() || totalSpendMinor <= 0L) return

    var mode by remember { mutableStateOf(BreakdownMode.Category) }

    val categorySlices = remember(expenses) {
        expenses.groupBy { it.category }
            .map { (cat, list) ->
                SpendingChartSlice(
                    label = cat.label,
                    amountMinor = list.sumOf { it.expense.amountMinor },
                    colorHex = cat.colorHex
                )
            }
            .filter { it.amountMinor > 0L }
            .sortedByDescending { it.amountMinor }
    }

    val memberSlices = remember(balances) {
        balances.filter { it.totalPaidMinor > 0L }
            .sortedByDescending { it.totalPaidMinor }
            .mapIndexed { idx, bal ->
                SpendingChartSlice(
                    label = bal.member.name,
                    amountMinor = bal.totalPaidMinor,
                    colorHex = memberSlicePalette[bal.member.colorIndex.mod(memberSlicePalette.size)]
                )
            }
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("spending_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spending breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Spring-sliding pill toggle
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    val slotWidth = maxWidth / 2
                    val offset by animateDpAsState(
                        targetValue = slotWidth * mode.ordinal,
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "breakdownModeOffset"
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = offset)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        BreakdownMode.entries.forEach { tab ->
                            val selected = tab == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { mode = tab }
                                    )
                                    .testTag("chart_toggle_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(spring(stiffness = Spring.StiffnessMedium)) togetherWith
                        fadeOut(spring(stiffness = Spring.StiffnessHigh))
                },
                label = "chartContent"
            ) { activeMode ->
                val slices = if (activeMode == BreakdownMode.Category) categorySlices else memberSlices
                val total = slices.sumOf { it.amountMinor }.coerceAtLeast(1L)

                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DonutChart(
                        slices = slices,
                        totalMinor = total,
                        currencyCode = currencyCode,
                        centerSubtitle = if (activeMode == BreakdownMode.Category) "Total spent" else "Total paid"
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        slices.forEach { slice ->
                            val fraction = slice.amountMinor.toFloat() / total.toFloat()
                            val pct = (fraction * 100f).toInt().coerceIn(0, 100)
                            val color = Color(slice.colorHex)

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatMinor(slice.amountMinor, currencyCode),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutChart(
    slices: List<SpendingChartSlice>,
    totalMinor: Long,
    currencyCode: String,
    centerSubtitle: String
) {
    var revealed by remember(slices) { mutableStateOf(false) }
    LaunchedEffect(slices) { revealed = true }

    val sweepProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessLow
        ),
        label = "donutSweepProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = Modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 22.dp.toPx()
            val inset = strokeWidth / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )

            val gapDegrees = if (slices.size > 1) 2.5f else 0f
            var startAngle = -90f
            val total = totalMinor.coerceAtLeast(1L).toFloat()

            slices.forEach { slice ->
                val fullSweep = (slice.amountMinor.toFloat() / total) * 360f
                val drawSweep = (fullSweep - gapDegrees).coerceAtLeast(1f) * sweepProgress
                drawArc(
                    color = Color(slice.colorHex),
                    startAngle = startAngle,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                startAngle += fullSweep
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = CurrencyFormatter.formatMinor(totalMinor, currencyCode),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ExpenseCategoryBadge(
    category: ExpenseCategory,
    modifier: Modifier = Modifier
) {
    val accent = Color(category.colorHex)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = modifier.size(46.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = expenseCategoryIcon(category),
                contentDescription = category.label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
