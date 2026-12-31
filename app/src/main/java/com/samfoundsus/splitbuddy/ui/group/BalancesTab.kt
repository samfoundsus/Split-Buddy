package com.samfoundsus.splitbuddy.ui.group

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.MemberBalance
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.ResolvedRate
import com.samfoundsus.splitbuddy.data.SettlementUiItem
import com.samfoundsus.splitbuddy.data.SuggestedSettlement
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.CompactEmptyState
import com.samfoundsus.splitbuddy.ui.components.ExpressiveIconButton
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.MemberAvatar
import com.samfoundsus.splitbuddy.ui.components.RecordPaymentSheet
import com.samfoundsus.splitbuddy.ui.components.SectionHeader
import com.samfoundsus.splitbuddy.ui.components.SpendingBreakdownCard
import com.samfoundsus.splitbuddy.ui.components.UpiQrSheet
import com.samfoundsus.splitbuddy.ui.components.rememberGroupedItemShape
import com.samfoundsus.splitbuddy.ui.theme.LocalBalanceColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
                .padding(top = 20.dp, bottom = 32.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val needMembers = state.members.isEmpty()
            CompactEmptyState(
                icon = AppIcons.AccountBalanceWallet,
                message = stringResource(R.string.empty_balances_body),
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
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (allSettled) {
            item(key = "all_settled_banner") {
                val balanceColors = LocalBalanceColors.current
                Surface(
                    shape = RoundedCornerShape(26.dp),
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
                            style = MaterialTheme.typography.titleMedium,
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
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settle up",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${state.suggestedSettlements.size} ${
                            if (state.suggestedSettlements.size == 1) "payment" else "payments"
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            itemsIndexed(
                items = state.suggestedSettlements,
                key = { _, it -> "sug_${it.fromMember.id}_${it.toMember.id}_${it.amountMinor}" }
            ) { index, suggestion ->
                SuggestedSettlementCard(
                    suggestion = suggestion,
                    currencyCode = state.group.currencyCode,
                    position = GroupedItemPosition.forIndex(index, state.suggestedSettlements.size),
                    onQrClick = { activeQrSuggestion = suggestion },
                    onMarkPaidClick = { activeSuggestion = suggestion },
                    modifier = Modifier.animateItem(
                        fadeInSpec = fadeSpec,
                        placementSpec = placementSpec
                    )
                )
            }
        }

        if (state.expenses.isNotEmpty()) {
            item(key = "spending_breakdown_chart") {
                Spacer(modifier = Modifier.height(21.dp))
                SpendingBreakdownCard(
                    expenses = state.expenses,
                    balances = state.balances,
                    currencyCode = state.group.currencyCode,
                    totalSpendMinor = state.totalSpendMinor
                )
            }
        }

        item(key = "member_balances_header") {
            Spacer(modifier = Modifier.height(21.dp))
            SectionHeader(text = "Member balances")
        }

        itemsIndexed(
            items = state.balances,
            key = { _, it -> it.member.id }
        ) { index, balance ->
            BalanceCard(
                balance = balance,
                currencyCode = state.group.currencyCode,
                maxAbsBalance = maxAbsBalance,
                position = GroupedItemPosition.forIndex(index, state.balances.size),
                modifier = Modifier.animateItem(
                    fadeInSpec = fadeSpec,
                    placementSpec = placementSpec
                )
            )
        }

        if (state.settlementHistory.isNotEmpty()) {
            item(key = "payment_history_header") {
                Spacer(modifier = Modifier.height(21.dp))
                SectionHeader(text = "Payment history")
            }

            itemsIndexed(
                items = state.settlementHistory,
                key = { _, it -> "hist_${it.settlement.id}" }
            ) { index, item ->
                val isSelected = selectedSettlementIds.contains(item.settlement.id)
                SettlementHistoryCard(
                    item = item,
                    currencyCode = state.group.currencyCode,
                    position = GroupedItemPosition.forIndex(index, state.settlementHistory.size),
                    isSelected = isSelected,
                    inSelectionMode = selectedSettlementIds.isNotEmpty(),
                    onClick = { onSettlementClick(item.settlement.id) },
                    onLongClick = { onSettlementLongClick(item.settlement.id) },
                    onUndoClick = { onUndoPayment(item) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = fadeSpec,
                        placementSpec = placementSpec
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
    position: GroupedItemPosition,
    onQrClick: () -> Unit,
    onMarkPaidClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = rememberGroupedItemShape(position = position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settlement_suggestion_${suggestion.fromMember.id}_${suggestion.toMember.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = suggestion.fromMember.name,
                        style = MaterialTheme.typography.titleMedium,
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
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = CurrencyFormatter.formatMinor(suggestion.amountMinor, currencyCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            ExpressiveIconButton(
                onClick = onQrClick,
                icon = AppIcons.QrCode2,
                contentDescription = "Show UPI QR code",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("upi_qr_${suggestion.fromMember.id}_${suggestion.toMember.id}")
            )

            Spacer(modifier = Modifier.width(4.dp))

            FilledTonalButton(
                onClick = onMarkPaidClick,
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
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
    position: GroupedItemPosition,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onUndoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val dateLabel = remember(item.settlement.dateMillis) {
        dateFormatter.format(Date(item.settlement.dateMillis))
    }
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }
    val shape = rememberGroupedItemShape(position = position)

    Surface(
        shape = shape,
        color = containerColor,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                indication = ripple(),
                interactionSource = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .testTag("payment_history_${item.settlement.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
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
                    style = MaterialTheme.typography.titleMedium,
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
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = LocalBalanceColors.current.positive
            )

            if (!inSelectionMode) {
                ExpressiveIconButton(
                    onClick = onUndoClick,
                    icon = AppIcons.Undo,
                    contentDescription = "Undo payment",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("undo_payment_${item.settlement.id}")
                )
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BalanceCard(
    balance: MemberBalance,
    currencyCode: String,
    maxAbsBalance: Long,
    position: GroupedItemPosition,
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
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "balanceBarFraction"
    )
    val shape = rememberGroupedItemShape(position = position)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("balance_card_${balance.member.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemberAvatar(
                    name = balance.member.name,
                    colorIndex = balance.member.colorIndex,
                    size = 44.dp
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
                    Spacer(modifier = Modifier.height(2.dp))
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = CurrencyFormatter.formatMinor(
                                amountMinor = balance.netBalanceMinor,
                                currencyCode = currencyCode,
                                includePlusSign = true
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }
            }

            if (balance.netBalanceMinor != 0L) {
                Spacer(modifier = Modifier.height(10.dp))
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
