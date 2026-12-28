package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.SupportedCurrencies

/**
 * Reusable searchable Material 3 exposed dropdown for selecting any global currency
 * by symbol, ISO code, or name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchableCurrencyDropdown(
    selectedCurrencyCode: String,
    onCurrencySelected: (String) -> Unit,
    label: String? = null,
    testTag: String = "currency_dropdown_field",
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val selectedCurrency = remember(selectedCurrencyCode) {
        SupportedCurrencies.byCode(selectedCurrencyCode)
    }
    val displayText = "${selectedCurrency.symbol}  ${selectedCurrency.code} — ${selectedCurrency.name}"
    val filteredOptions = remember(searchQuery) {
        SupportedCurrencies.filter(searchQuery)
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { isOpening ->
            expanded = isOpening
            if (isOpening) searchQuery = ""
        },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = if (expanded) searchQuery else displayText,
            onValueChange = { value ->
                searchQuery = value
                if (!expanded) expanded = true
            },
            label = label?.let { { Text(it) } },
            placeholder = { Text("Search code, symbol, or name") },
            singleLine = true,
            leadingIcon = if (expanded) {
                {
                    Icon(
                        imageVector = AppIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                null
            },
            trailingIcon = {
                if (expanded && searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .testTag(testTag)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                searchQuery = ""
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.heightIn(max = 280.dp)
        ) {
            if (filteredOptions.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "No matching currencies",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = { expanded = false },
                    enabled = false
                )
            } else {
                filteredOptions.forEach { currency ->
                    val isSelected = currency.code.equals(selectedCurrencyCode, ignoreCase = true)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${currency.symbol}  ${currency.code} — ${currency.name}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = AppIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            onCurrencySelected(currency.code)
                            expanded = false
                            searchQuery = ""
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        modifier = Modifier.testTag("currency_option_${currency.code}")
                    )
                }
            }
        }
    }
}

/**
 * Displays editable exchange rate, live/cached date indicator, refresh button,
 * and live converted amount preview whenever entry currency != group base currency.
 */
@Composable
fun ExchangeRateConversionCard(
    fromCurrencyCode: String,
    toCurrencyCode: String,
    originalAmountMinor: Long?,
    rateInput: String,
    rateDate: String?,
    isCustomRate: Boolean,
    isLiveRate: Boolean,
    isFetching: Boolean,
    rateError: String?,
    onRateChanged: (String) -> Unit,
    onRefreshRate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val parsedRate = rateInput.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
    val convertedMinor = if (originalAmountMinor != null && parsedRate != null) {
        CurrencyFormatter.convertMinor(originalAmountMinor, fromCurrencyCode, toCurrencyCode, parsedRate)
    } else {
        null
    }

    val statusText = when {
        isFetching -> "Fetching latest rate..."
        isCustomRate -> "Custom rate"
        rateDate.isNullOrBlank() && parsedRate == null -> "No rate cached — enter one below"
        isLiveRate && !rateDate.isNullOrBlank() -> "Live rate • $rateDate"
        !rateDate.isNullOrBlank() -> "Cached rate • $rateDate"
        else -> "Enter exchange rate"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AppIcons.CurrencyExchange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Exchange rate",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rateError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (isFetching) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(20.dp)
                    )
                } else {
                    IconButton(
                        onClick = onRefreshRate,
                        modifier = Modifier.testTag("refresh_rate_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Refresh,
                            contentDescription = "Refresh exchange rate",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1 $fromCurrencyCode =",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = rateInput,
                    onValueChange = onRateChanged,
                    singleLine = true,
                    placeholder = { Text("Enter rate") },
                    isError = rateError != null,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exchange_rate_input")
                )

                Text(
                    text = toCurrencyCode,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (convertedMinor != null && originalAmountMinor != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Converted total",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "≈ ${CurrencyFormatter.formatMinor(convertedMinor, toCurrencyCode)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (rateError != null) {
                Text(
                    text = rateError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
