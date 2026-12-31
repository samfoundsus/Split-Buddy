package com.samfoundsus.splitbuddy.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pay via UPI",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "${fromMember.name} → ${toMember.name}",
                style = MaterialTheme.typography.titleMedium,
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
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "${toMember.name} doesn't have a saved UPI ID yet.",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add their UPI ID in Members to generate a scannable payment QR code.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ExpressivePillButton(
                            label = "Add UPI ID",
                            onClick = {
                                onDismiss()
                                onEditReceiverUpi()
                            },
                            modifier = Modifier.testTag("add_upi_id_button")
                        )
                    }
                }
            } else if (confirmedInrMinor == null) {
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
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Original amount: ${CurrencyFormatter.formatMinor(amountMinor, baseCurrencyCode)}. Confirm the converted INR amount below before showing the QR code.",
                            style = MaterialTheme.typography.bodyMedium,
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

                ExpressivePillButton(
                    label = if (previewInr != null) {
                        "Confirm ${CurrencyFormatter.formatMinor(previewInr, "INR")} & show QR"
                    } else {
                        "Confirm INR amount & show QR"
                    },
                    enabled = previewInr != null && previewInr > 0L && !isFetchingRate,
                    onClick = {
                        if (previewInr != null && previewInr > 0L) {
                            confirmedInrMinor = previewInr
                        } else {
                            rateError = "Enter a valid INR rate greater than 0"
                        }
                    },
                    modifier = Modifier.testTag("confirm_upi_inr_button")
                )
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

                // White background with quiet zone is required so cameras scan reliably in dark mode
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
                            ExpressiveLoadingIndicator(size = 40.dp)
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = CurrencyFormatter.formatMinor(finalInrMinor, "INR"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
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
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Export summary",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Share a clean snapshot of $groupName including balances, settlements, and itemized expenses.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = isExporting) {
                ExpressiveWavyProgress()
            }

            Spacer(modifier = Modifier.height(4.dp))

            ExpressivePillButton(
                label = if (isExporting) "Preparing..." else "Export as PDF",
                icon = AppIcons.PictureAsPdf,
                enabled = !isExporting,
                onClick = onExportPdf,
                modifier = Modifier.testTag("export_pdf_button")
            )

            ExpressiveOutlinedPillButton(
                label = "Export as CSV",
                icon = AppIcons.Description,
                enabled = !isExporting,
                onClick = onExportCsv,
                modifier = Modifier.testTag("export_csv_button")
            )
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
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.94f))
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
