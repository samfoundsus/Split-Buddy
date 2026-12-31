package com.samfoundsus.splitbuddy.ui.group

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.CompactEmptyState
import com.samfoundsus.splitbuddy.ui.components.ExpressiveIconButton
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.MemberAvatar
import com.samfoundsus.splitbuddy.ui.components.rememberGroupedItemShape

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MembersTab(
    state: GroupUiState.Success,
    selectedMemberIds: Set<Long>,
    onMemberClick: (MemberEntity) -> Unit,
    onMemberLongClick: (Long) -> Unit,
    onAddMemberClick: () -> Unit,
    onEditMemberClick: (MemberEntity) -> Unit,
    onDeleteMemberClick: (MemberEntity) -> Unit
) {
    if (state.members.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 20.dp, bottom = 32.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            CompactEmptyState(
                icon = AppIcons.Groups,
                message = stringResource(R.string.empty_members_body),
                actionLabel = "Add first member",
                actionIcon = AppIcons.PersonAdd,
                actionTestTag = "empty_members_add_button",
                onAction = onAddMemberClick
            )
        }
        return
    }

    val balanceById = state.balances.associateBy { it.member.id }
    val inSelectionMode = selectedMemberIds.isNotEmpty()
    val haptics = LocalHapticFeedback.current
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        itemsIndexed(
            items = state.members,
            key = { _, it -> it.id }
        ) { index, member ->
            val memberBalance = balanceById[member.id]
            val isSelected = selectedMemberIds.contains(member.id)
            val position = GroupedItemPosition.forIndex(index, state.members.size)
            val shape = rememberGroupedItemShape(position = position)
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

            Surface(
                shape = shape,
                color = containerColor,
                border = border,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = fadeSpec,
                        placementSpec = placementSpec
                    )
                    .clip(shape)
                    .combinedClickable(
                        indication = ripple(),
                        interactionSource = null,
                        onClick = { onMemberClick(member) },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMemberLongClick(member.id)
                        }
                    )
                    .testTag("member_card_${member.id}")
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        MemberAvatar(
                            name = member.name,
                            colorIndex = member.colorIndex,
                            size = 44.dp
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (memberBalance != null && (memberBalance.totalPaidMinor > 0 || memberBalance.totalShareMinor > 0)) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Paid ${
                                    CurrencyFormatter.formatMinor(
                                        memberBalance.totalPaidMinor,
                                        state.group.currencyCode
                                    )
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "No expenses yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (member.upiId.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "UPI: ${member.upiId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!inSelectionMode) {
                        ExpressiveIconButton(
                            onClick = { onEditMemberClick(member) },
                            icon = AppIcons.Edit,
                            contentDescription = "Edit ${member.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("edit_member_${member.id}")
                        )
                        ExpressiveIconButton(
                            onClick = { onDeleteMemberClick(member) },
                            icon = AppIcons.DeleteOutline,
                            contentDescription = "Remove ${member.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("delete_member_${member.id}")
                        )
                    } else {
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                }
            }
        }
    }
}
