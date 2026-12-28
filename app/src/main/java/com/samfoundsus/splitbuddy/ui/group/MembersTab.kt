package com.samfoundsus.splitbuddy.ui.group

import com.samfoundsus.splitbuddy.ui.components.AppIcons

import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.ui.components.EmptyStateIllustrationCard
import com.samfoundsus.splitbuddy.ui.components.MemberAvatar

@OptIn(ExperimentalFoundationApi::class)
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
                .padding(top = 28.dp, bottom = 96.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            EmptyStateIllustrationCard(
                drawableRes = null,
                fallbackIcon = AppIcons.Groups,
                title = stringResource(R.string.empty_members_title),
                body = stringResource(R.string.empty_members_body),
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = state.members,
            key = { it.id }
        ) { member ->
            val memberBalance = balanceById[member.id]
            val isSelected = selectedMemberIds.contains(member.id)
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
                shape = RoundedCornerShape(24.dp),
                color = containerColor,
                border = border,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .combinedClickable(
                        onClick = { onMemberClick(member) },
                        onLongClick = { onMemberLongClick(member.id) }
                    )
                    .testTag("member_card_${member.id}")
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
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else {
                        MemberAvatar(
                            name = member.name,
                            colorIndex = member.colorIndex,
                            size = 46.dp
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
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "No expenses yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                        if (member.upiId.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "UPI: ${member.upiId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!inSelectionMode) {
                        IconButton(
                            onClick = { onEditMemberClick(member) },
                            modifier = Modifier.testTag("edit_member_${member.id}")
                        ) {
                            Icon(
                                imageVector = AppIcons.Edit,
                                contentDescription = "Edit ${member.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { onDeleteMemberClick(member) },
                            modifier = Modifier.testTag("delete_member_${member.id}")
                        ) {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = "Remove ${member.name}",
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
    }
}
