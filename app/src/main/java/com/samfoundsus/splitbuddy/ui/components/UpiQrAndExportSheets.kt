package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.ResolvedRate
import com.samfoundsus.splitbuddy.data.UpiQrGenerator
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiQrSheet(
    fromMember: MemberEntity,
    toMember: MemberEntity,
    amountMinor: Long,
    baseCurrencyCode: String,
    onResolveRate: suspend (fromCode: String, toCode: String, preferLive: Boolean) -> ResolvedRate?,
    onEditReceiverUpi: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val isInr = baseCurrencyCode.equals("INR", ignoreCase = true)

    var rateInput by remember { mutableStateOf(if (isInr) "1" else "") }
    var rateDate by remember { mutableStateOf<String?>(null) }
    var isLiveRate by remember { mutableStateOf(false) }
    var isCustomRate by remember { mutableStateOf(false) }
    var isFetchingRate by remember { mutableStateOf(false) }
    var rateError by remember { mutableStateOf<String?>(null) }
    var confirmedInrMinor by remember { mutableStateOf(if (isInr) amountMinor else null) }

    fun fetchInrRate() {
        scope.launch {
            isFetchingRate = true
            rateError = null
            val resolved = onResolveRate(baseCurrencyCode, "INR", true)
            if (resolved != null) {
                rateInput = CurrencyFormatter.formatRate(resolved.rate)
                rateDate = resolved.rateDate
                isLiveRate = resolved.isLive
                isCustomRate = false
            } else {
                rateError = "No rate available offline. Enter an INR rate to continue."
            }
            isFetchingRate = false
        }
    }

    LaunchedEffect(baseCurrencyCode, toMember.upiId) {
        if (!isInr && toMember.upiId.isNotBlank()) {
            fetchInrRate()
        }
    }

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
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pay via UPI",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "${fromMember.name} → ${toMember.name}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (toMember.upiId.isBlank()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "${toMember.name} doesn't have a saved UPI ID yet.",
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add their UPI ID in Members to generate a scannable payment QR code.",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onEditReceiverUpi()
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_upi_id_button")
                        ) {
                            Text("Add UPI ID")
                        }
                    }
                }
            } else if (confirmedInrMinor == null) {
                // Non-INR: require user confirmation of converted INR amount BEFORE showing QR
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "UPI only supports INR payments",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Original amount: ${CurrencyFormatter.formatMinor(amountMinor, baseCurrencyCode)}. Confirm the converted INR amount below before showing the QR code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ExchangeRateConversionCard(
                    fromCurrencyCode = baseCurrencyCode,
                    toCurrencyCode = "INR",
                    originalAmountMinor = amountMinor,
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
                    onRefreshRate = { fetchInrRate() }
                )

                val parsedRate = rateInput.trim().toDoubleOrNull()?.takeIf { it > 0.0 && !it.isNaN() }
                val previewInr = parsedRate?.let {
                    CurrencyFormatter.convertMinor(amountMinor, baseCurrencyCode, "INR", it)
                }

                Button(
                    onClick = {
                        if (previewInr != null && previewInr > 0L) {
                            confirmedInrMinor = previewInr
                        } else {
                            rateError = "Enter a valid INR rate greater than 0"
                        }
                    },
                    enabled = previewInr != null && previewInr > 0L && !isFetchingRate,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_upi_inr_button")
                ) {
                    Text(
                        text = if (previewInr != null) {
                            "Confirm ${CurrencyFormatter.formatMinor(previewInr, "INR")} & show QR"
                        } else {
                            "Confirm INR amount & show QR"
                        }
                    )
                }
            } else {
                val finalInrMinor = confirmedInrMinor!!
                val upiUri = remember(toMember.upiId, toMember.name, finalInrMinor, fromMember.name) {
                    UpiQrGenerator.buildUpiUri(
                        upiId = toMember.upiId,
                        payeeName = toMember.name,
                        amountInrMinor = finalInrMinor,
                        note = "Split Buddy from ${fromMember.name}"
                    )
                }
                val qrBitmap = remember(upiUri) {
                    UpiQrGenerator.generateQrBitmap(upiUri, sizePx = 680)
                }

                // Always use white background with generous quiet zone so cameras scan reliably in dark mode
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    tonalElevation = 0.dp,
                    modifier = Modifier.size(240.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "UPI QR code for ${toMember.name}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("upi_qr_image")
                            )
                        } else {
                            CircularProgressIndicator()
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = CurrencyFormatter.formatMinor(finalInrMinor, "INR"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!isInr) {
                        Text(
                            text = "Converted from ${CurrencyFormatter.formatMinor(amountMinor, baseCurrencyCode)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = toMember.upiId,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Scan with any UPI app to pay. After the transfer finishes, tap \"Mark paid\" to record it here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSummarySheet(
    groupName: String,
    isExporting: Boolean,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onDismiss: () -> Unit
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
                text = "Export summary",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Share a clean snapshot of $groupName including balances, settlements, and itemized expenses.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onExportPdf,
                enabled = !isExporting,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("export_pdf_button")
            ) {
                Icon(
                    imageVector = AppIcons.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isExporting) "Preparing..." else "Export as PDF",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            OutlinedButton(
                onClick = onExportCsv,
                enabled = !isExporting,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("export_csv_button")
            ) {
                Icon(
                    imageVector = AppIcons.Description,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Export as CSV",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
fun ReceiptViewerDialog(
    file: File,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
        ) {
            AsyncImage(
                model = file,
                contentDescription = "Receipt photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 64.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 36.dp, end = 16.dp)
                    .testTag("close_receipt_viewer")
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = "Close receipt viewer",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
