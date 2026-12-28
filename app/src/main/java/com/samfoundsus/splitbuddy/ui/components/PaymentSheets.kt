package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.ResolvedRate
import com.samfoundsus.splitbuddy.data.SupportedCurrencies
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentSheet(
    fromMember: MemberEntity,
    toMember: MemberEntity,
    suggestedAmountMinor: Long,
    baseCurrencyCode: String,
    onResolveRate: suspend (fromCode: String, toCode: String, preferLive: Boolean) -> ResolvedRate?,
    onDismiss: () -> Unit,
    onConfirm: (
        originalAmountMinor: Long,
        currencyCode: String,
        exchangeRate: Double,
        note: String,
        dateMillis: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var entryCurrencyCode by remember { mutableStateOf(baseCurrencyCode) }
    val currency = SupportedCurrencies.byCode(entryCurrencyCode)
    var amountInput by remember {
        mutableStateOf(CurrencyFormatter.minorToEditableString(suggestedAmountMinor, baseCurrencyCode))
    }
    var rateInput by remember { mutableStateOf("1") }
    var rateDate by remember { mutableStateOf<String?>(null) }
    var isLiveRate by remember { mutableStateOf(false) }
    var isCustomRate by remember { mutableStateOf(false) }
    var isFetchingRate by remember { mutableStateOf(false) }
    var rateError by remember { mutableStateOf<String?>(null) }

    var noteInput by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }

    val needsConversion = !entryCurrencyCode.equals(baseCurrencyCode, ignoreCase = true)

    fun triggerRateFetch(fromCode: String) {
        scope.launch {
            isFetchingRate = true
            rateError = null
            val resolved = onResolveRate(fromCode, baseCurrencyCode, true)
            if (resolved != null) {
                rateInput = CurrencyFormatter.formatRate(resolved.rate)
                rateDate = resolved.rateDate
                isLiveRate = resolved.isLive
                isCustomRate = false
                rateError = null
            } else {
                rateError = "No rate available offline. Enter one manually to continue."
            }
            isFetchingRate = false
        }
    }

    LaunchedEffect(entryCurrencyCode) {
        if (entryCurrencyCode.equals(baseCurrencyCode, ignoreCase = true)) {
            rateInput = "1"
            rateDate = null
            isLiveRate = false
            isCustomRate = false
            rateError = null
            isFetchingRate = false
        } else {
            rateInput = ""
            rateDate = null
            isLiveRate = false
            isCustomRate = false
            triggerRateFetch(entryCurrencyCode)
        }
    }

    val halfMinor = (suggestedAmountMinor / 2L).coerceAtLeast(1L)
    val parsedOriginalMinor = CurrencyFormatter.parseToMinor(amountInput, entryCurrencyCode)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Mark paid",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    MemberAvatar(name = fromMember.name, colorIndex = fromMember.colorIndex, size = 34.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = fromMember.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = AppIcons.ArrowForward,
                        contentDescription = "pays",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    MemberAvatar(name = toMember.name, colorIndex = toMember.colorIndex, size = 34.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = toMember.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SearchableCurrencyDropdown(
                selectedCurrencyCode = entryCurrencyCode,
                onCurrencySelected = { newCode ->
                    entryCurrencyCode = newCode.uppercase()
                },
                label = "Currency",
                testTag = "payment_currency_dropdown"
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = amountInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || (it == '.' && currency.decimals > 0) }
                    amountInput = filtered
                    amountError = null
                },
                label = { Text("Amount (${currency.code})") },
                prefix = {
                    Text(
                        text = "${currency.symbol} ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                isError = amountError != null,
                supportingText = amountError?.let { msg -> { Text(msg) } },
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (currency.decimals == 0) KeyboardType.Number else KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_amount_input")
            )

            if (!needsConversion) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            amountInput = CurrencyFormatter.minorToEditableString(suggestedAmountMinor, baseCurrencyCode)
                            amountError = null
                        },
                        label = {
                            Text("Full (${CurrencyFormatter.formatMinor(suggestedAmountMinor, baseCurrencyCode)})")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    )
                    if (suggestedAmountMinor >= 2L) {
                        AssistChip(
                            onClick = {
                                amountInput = CurrencyFormatter.minorToEditableString(halfMinor, baseCurrencyCode)
                                amountError = null
                            },
                            label = {
                                Text("Half (${CurrencyFormatter.formatMinor(halfMinor, baseCurrencyCode)})")
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                ExchangeRateConversionCard(
                    fromCurrencyCode = entryCurrencyCode,
                    toCurrencyCode = baseCurrencyCode,
                    originalAmountMinor = parsedOriginalMinor,
                    rateInput = rateInput,
                    rateDate = rateDate,
                    isCustomRate = isCustomRate,
                    isLiveRate = isLiveRate,
                    isFetching = isFetchingRate,
                    rateError = rateError,
                    onRateChanged = { raw ->
                        rateInput = raw.filter { it.isDigit() || it == '.' }
                        isCustomRate = true
                        isLiveRate = false
                        rateError = null
                    },
                    onRefreshRate = { triggerRateFetch(entryCurrencyCode) }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it.take(60) },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. UPI, cash, bank transfer") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_note_input")
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(50.dp)
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val minor = CurrencyFormatter.parseToMinor(amountInput, entryCurrencyCode)
                        val parsedRate = if (needsConversion) {
                            rateInput.trim().toDoubleOrNull()?.takeIf { it > 0.0 && !it.isNaN() }
                        } else {
                            1.0
                        }
                        if (minor == null || minor <= 0L) {
                            amountError = "Enter a valid payment amount"
                        } else if (needsConversion && parsedRate == null) {
                            rateError = "Enter a valid exchange rate greater than 0"
                        } else {
                            onConfirm(
                                minor,
                                entryCurrencyCode,
                                parsedRate ?: 1.0,
                                noteInput.trim(),
                                System.currentTimeMillis()
                            )
                        }
                    },
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("confirm_payment_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record payment")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreSheet(
    hasExistingData: Boolean,
    onDismiss: () -> Unit,
    onBackupClick: () -> Unit,
    onRestoreClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Backup & restore",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Save a copy of all your groups, expenses, and payments to a file, or restore them later.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onDismiss()
                    onBackupClick()
                },
                enabled = hasExistingData,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("backup_data_button")
            ) {
                Icon(
                    imageVector = AppIcons.Download,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Backup to file",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onRestoreClick()
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("restore_data_button")
            ) {
                Icon(
                    imageVector = AppIcons.Upload,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Restore from file",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
fun ConfirmRestoreDialog(
    payload: BackupPayload,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = AppIcons.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "Replace current data?",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Restoring this backup will replace all groups, members, expenses, and payments currently on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = "Backup contains ${payload.summaryText}.",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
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
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("confirm_restore_button")
            ) {
                Text("Replace & restore")
            }
        }
    )
}
