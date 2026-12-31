package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.data.GroupCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditorSheet(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    initialCurrencyCode: String = "INR",
    initialCategoryKey: String = GroupCategory.TRIP.key,
    currencyChangeNote: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, currencyCode: String, categoryKey: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialName) }
    var currencyCode by remember { mutableStateOf(initialCurrencyCode) }
    var categoryKey by remember { mutableStateOf(initialCategoryKey) }
    var nameError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(40)
                    nameError = null
                },
                label = { Text("Group name") },
                placeholder = { Text("e.g. Lisbon Trip, Roommates") },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { Text(msg) } },
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_name_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(text = "Category")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GroupCategory.entries.forEach { category ->
                    ExpressiveChip(
                        label = category.label,
                        selected = categoryKey == category.key,
                        leadingIcon = groupCategoryIcon(category.key),
                        onClick = { categoryKey = category.key }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(text = "Base currency")
            if (currencyChangeNote != null) {
                Text(
                    text = currencyChangeNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            SearchableCurrencyDropdown(
                selectedCurrencyCode = currencyCode,
                onCurrencySelected = { currencyCode = it },
                testTag = "currency_dropdown_field"
            )

            Spacer(modifier = Modifier.height(24.dp))

            ExpressivePillButton(
                label = confirmLabel,
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = "Give your group a name"
                    } else {
                        onConfirm(name.trim(), currencyCode, categoryKey)
                    }
                },
                modifier = Modifier.testTag("confirm_group_button")
            )

            Spacer(modifier = Modifier.height(8.dp))

            ExpressiveOutlinedPillButton(
                label = "Cancel",
                onClick = onDismiss
            )
        }
    }
}

@Composable
fun MemberNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    initialUpiId: String = "",
    onDismiss: () -> Unit,
    onConfirm: (name: String, upiId: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var upiId by remember { mutableStateOf(initialUpiId) }
    var error by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(32)
                        error = null
                    },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Alex, Priya") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("member_name_input")
                )

                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.trim().take(64) },
                    label = { Text("UPI ID (optional)") },
                    placeholder = { Text("e.g. alex@okaxis") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (name.trim().isEmpty()) {
                                error = "Enter a name"
                            } else {
                                onConfirm(name.trim(), upiId.trim())
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_upi_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Enter a name"
                    } else {
                        onConfirm(name.trim(), upiId.trim())
                    }
                },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("confirm_member_button")
            ) {
                Text(confirmLabel)
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    body: String,
    confirmLabel: String = "Delete",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = AppIcons.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .testTag("confirm_delete_button")
            ) {
                Text(confirmLabel)
            }
        }
    )
}
