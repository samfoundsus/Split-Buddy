package com.samfoundsus.splitbuddy.ui.group

import com.samfoundsus.splitbuddy.ui.components.AppIcons

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import androidx.compose.foundation.shape.CircleShape
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.MemberBalance
import com.samfoundsus.splitbuddy.data.ResolvedRate
import com.samfoundsus.splitbuddy.data.SettlementUiItem
import com.samfoundsus.splitbuddy.data.SuggestedSettlement
import com.samfoundsus.splitbuddy.ui.components.EmptyStateIllustrationCard
import com.samfoundsus.splitbuddy.ui.components.MemberAvatar
import com.samfoundsus.splitbuddy.ui.components.RecordPaymentSheet
import com.samfoundsus.splitbuddy.ui.components.SpendingBreakdownCard
import com.samfoundsus.splitbuddy.ui.components.UpiQrSheet
import com.samfoundsus.splitbuddy.ui.theme.LocalBalanceColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun BalancesTab(
    state: GroupUiState.Success,
    selectedSettlementIds: Set<Long>,
    onSettlementClick: (Long) -> Unit,
    onSettlementLongClick: (Long) -> Unit,
    onEditMemberUpi: (MemberEntity) -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddMemberClick: () -> Unit,
    onResolveRate: suspend (fromCode: String, toCode: String, preferLive: Boolean) -> ResolvedRate?,
    onRecordPayment: (
        fromMemberId: Long,
        toMemberId: Long,
        originalAmountMinor: Long,
        currencyCode: String,
        exchangeRate: Double,
        note: String,
        dateMillis: Long
    ) -> Unit,
    onUndoPayment: (SettlementUiItem) -> Unit
) {
    var activeSuggestion by remember { mutableStateOf<SuggestedSettlement?>(null) }
    var activeQrSuggestion by remember { mutableStateOf<SuggestedSettlement?>(null) }

    if (state.members.isEmpty() || (state.expenses.isEmpty() && state.settlementHistory.isEmpty())) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp, bottom = 96.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val needMembers = state.members.isEmpty()
            EmptyStateIllustrationCard(
                drawableRes = null,
                fallbackIcon = AppIcons.AccountBalanceWallet,
                title = stringResource(R.string.empty_balances_title),
                body = stringResource(R.string.empty_balances_body),
                actionLabel = if (needMembers) "Add a member" else "Add an expense",
                actionIcon = if (needMembers) AppIcons.PersonAdd else AppIcons.Add,
                actionTestTag = "empty_balances_action_button",
                onAction = if (needMembers) onAddMemberClick else onAddExpenseClick
            )
        }
        return
    }

    val maxAbsBalance = state.balances
        .maxOfOrNull { abs(it.netBalanceMinor) }
        ?.coerceAtLeast(1L) ?: 1L

    val allSettled = state.suggestedSettlements.isEmpty() && state.expenses.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Suggested settlements (fewest payments)
        if (allSettled) {
            item(key = "all_settled_banner") {
                val balanceColors = LocalBalanceColors.current
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = balanceColors.positiveContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.CheckCircleOutline,
                            contentDescription = null,
                            tint = balanceColors.positive,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Everyone is all settled up",
                            style = MaterialTheme.typography.titleSmall,
                            color = balanceColors.positive
                        )
                    }
                }
            }
        } else if (state.suggestedSettlements.isNotEmpty()) {
            item(key = "suggested_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settle up",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.suggestedSettlements.size} ${
                            if (state.suggestedSettlements.size == 1) "payment" else "payments"
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(
                items = state.suggestedSettlements,
                key = { "sug_${it.fromMember.id}_${it.toMember.id}_${it.amountMinor}" }
            ) { suggestion ->
                SuggestedSettlementCard(
                    suggestion = suggestion,
                    currencyCode = state.group.currencyCode,
                    onQrClick = { activeQrSuggestion = suggestion },
                    onMarkPaidClick = { activeSuggestion = suggestion },
                    modifier = Modifier.animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                )
            }
        }

        // Spending breakdown chart (Category / Member toggle)
        if (state.expenses.isNotEmpty()) {
            item(key = "spending_breakdown_chart") {
                SpendingBreakdownCard(
                    expenses = state.expenses,
                    balances = state.balances,
                    currencyCode = state.group.currencyCode,
                    totalSpendMinor = state.totalSpendMinor,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // Member Balances section
        item(key = "member_balances_header") {
            Text(
                text = "Member balances",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
            )
        }

        items(
            items = state.balances,
            key = { it.member.id }
        ) { balance ->
            BalanceCard(
                balance = balance,
                currencyCode = state.group.currencyCode,
                maxAbsBalance = maxAbsBalance,
                modifier = Modifier.animateItem(
                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    placementSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            )
        }

        // Payment history section
        if (state.settlementHistory.isNotEmpty()) {
            item(key = "payment_history_header") {
                Text(
                    text = "Payment history",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                )
            }

            items(
                items = state.settlementHistory,
                key = { "hist_${it.settlement.id}" }
            ) { item ->
                val isSelected = selectedSettlementIds.contains(item.settlement.id)
                SettlementHistoryCard(
                    item = item,
                    currencyCode = state.group.currencyCode,
                    isSelected = isSelected,
                    inSelectionMode = selectedSettlementIds.isNotEmpty(),
                    onClick = { onSettlementClick(item.settlement.id) },
                    onLongClick = { onSettlementLongClick(item.settlement.id) },
                    onUndoClick = { onUndoPayment(item) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                )
            }
        }
    }

    activeSuggestion?.let { suggestion ->
        RecordPaymentSheet(
            fromMember = suggestion.fromMember,
            toMember = suggestion.toMember,
            suggestedAmountMinor = suggestion.amountMinor,
            baseCurrencyCode = state.group.currencyCode,
            onResolveRate = onResolveRate,
            onDismiss = { activeSuggestion = null },
            onConfirm = { originalAmountMinor, currencyCode, exchangeRate, note, dateMillis ->
                activeSuggestion = null
                onRecordPayment(
                    suggestion.fromMember.id,
                    suggestion.toMember.id,
                    originalAmountMinor,
                    currencyCode,
                    exchangeRate,
                    note,
                    dateMillis
                )
            }
        )
    }

    activeQrSuggestion?.let { suggestion ->
        UpiQrSheet(
            fromMember = suggestion.fromMember,
            toMember = suggestion.toMember,
            amountMinor = suggestion.amountMinor,
            baseCurrencyCode = state.group.currencyCode,
            onResolveRate = onResolveRate,
            onEditReceiverUpi = { onEditMemberUpi(suggestion.toMember) },
            onDismiss = { activeQrSuggestion = null }
        )
    }
}

@Composable
private fun SuggestedSettlementCard(
    suggestion: SuggestedSettlement,
    currencyCode: String,
    onQrClick: () -> Unit,
    onMarkPaidClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settlement_suggestion_${suggestion.fromMember.id}_${suggestion.toMember.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = suggestion.fromMember.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = AppIcons.ArrowForward,
                        contentDescription = "pays",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = suggestion.toMember.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = CurrencyFormatter.formatMinor(suggestion.amountMinor, currencyCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(
                onClick = onQrClick,
                modifier = Modifier.testTag("upi_qr_${suggestion.fromMember.id}_${suggestion.toMember.id}")
            ) {
                Icon(
                    imageVector = AppIcons.QrCode2,
                    contentDescription = "Show UPI QR code",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            FilledTonalButton(
                onClick = onMarkPaidClick,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("mark_paid_${suggestion.fromMember.id}_${suggestion.toMember.id}")
            ) {
                Text(
                    text = "Mark paid",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettlementHistoryCard(
    item: SettlementUiItem,
    currencyCode: String,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onUndoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val dateLabel = remember(item.settlement.dateMillis) {
        dateFormatter.format(Date(item.settlement.dateMillis))
    }
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = border,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("payment_history_${item.settlement.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                val fromName = item.fromMember?.name ?: "Member"
                val toName = item.toMember?.name ?: "Member"
                Text(
                    text = "$fromName paid $toName",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val entryCurrency = item.settlement.currencyCode.ifBlank { currencyCode }
                val isForeign = !entryCurrency.equals(currencyCode, ignoreCase = true)
                val metaParts = buildList {
                    add(dateLabel)
                    if (isForeign && item.settlement.originalAmountMinor > 0L) {
                        add(CurrencyFormatter.formatMinor(item.settlement.originalAmountMinor, entryCurrency))
                    }
                    if (item.settlement.note.isNotBlank()) add(item.settlement.note)
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = CurrencyFormatter.formatMinor(item.settlement.amountMinor, currencyCode),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = LocalBalanceColors.current.positive
            )

            if (!inSelectionMode) {
                IconButton(
                    onClick = onUndoClick,
                    modifier = Modifier.testTag("undo_payment_${item.settlement.id}")
                ) {
                    Icon(
                        imageVector = AppIcons.Undo,
                        contentDescription = "Undo payment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }
        }
    }
}

@Composable
private fun BalanceCard(
    balance: MemberBalance,
    currencyCode: String,
    maxAbsBalance: Long,
    modifier: Modifier = Modifier
) {
    val balanceColors = LocalBalanceColors.current
    val isPositive = balance.netBalanceMinor > 0L
    val isNegative = balance.netBalanceMinor < 0L

    val accentColor = when {
        isPositive -> balanceColors.positive
        isNegative -> balanceColors.negative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val pillContainer = when {
        isPositive -> balanceColors.positiveContainer
        isNegative -> balanceColors.negativeContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val statusLabel = when {
        isPositive -> "gets back"
        isNegative -> "owes"
        else -> "settled"
    }

    val targetFraction = (abs(balance.netBalanceMinor).toFloat() / maxAbsBalance.toFloat())
        .coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "balanceBarFraction"
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("balance_card_${balance.member.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemberAvatar(
                    name = balance.member.name,
                    colorIndex = balance.member.colorIndex,
                    size = 46.dp
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = balance.member.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val paidStr = CurrencyFormatter.formatMinor(balance.totalPaidMinor, currencyCode)
                    val shareStr = CurrencyFormatter.formatMinor(balance.totalShareMinor, currencyCode)
                    Text(
                        text = "Paid $paidStr • Share $shareStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = pillContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = CurrencyFormatter.formatMinor(
                                amountMinor = balance.netBalanceMinor,
                                currencyCode = currencyCode,
                                includePlusSign = true
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (balance.netBalanceMinor != 0L) {
                Spacer(modifier = Modifier.height(12.dp))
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
                            .fillMaxWidth(animatedFraction)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accentColor)
                    )
                }
            }
        }
    }
}
