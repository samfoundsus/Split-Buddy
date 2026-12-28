package com.samfoundsus.splitbuddy.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates clean shareable PDF and CSV group summary files via FileProvider.
 */
object GroupExporter {

    private const val EXPORTS_DIR = "exports"

    fun buildCsvContent(
        group: GroupEntity,
        members: List<MemberEntity>,
        expensesWithSplits: List<ExpenseWithSplits>,
        settlements: List<SettlementEntity>
    ): String {
        val memberById = members.associateBy { it.id }
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder()

        sb.appendLine("Type,Date,Title/Note,Category,Paid By/From,To,Original Amount,Original Currency,Rate,Base Amount,Base Currency,Split Mode,Participants")

        expensesWithSplits.sortedBy { it.expense.dateMillis }.forEach { entry ->
            val e = entry.expense
            val dateStr = dateFmt.format(Date(e.dateMillis))
            val catLabel = ExpenseCategory.fromKey(e.categoryKey).label
            val payerName = memberById[e.paidByMemberId]?.name ?: "Unknown"
            val entryCurrency = e.currencyCode.ifBlank { group.currencyCode }
            val origMinor = if (e.originalAmountMinor > 0L) e.originalAmountMinor else e.amountMinor
            val origStr = CurrencyFormatter.minorToEditableString(origMinor, entryCurrency)
            val baseStr = CurrencyFormatter.minorToEditableString(e.amountMinor, group.currencyCode)
            val participants = entry.splits.joinToString(" | ") { s ->
                val name = memberById[s.memberId]?.name ?: "Member"
                "$name:${CurrencyFormatter.minorToEditableString(s.shareMinor, group.currencyCode)}"
            }
            sb.appendLine(
                listOf(
                    "Expense",
                    dateStr,
                    e.title,
                    catLabel,
                    payerName,
                    "",
                    origStr,
                    entryCurrency,
                    CurrencyFormatter.formatRate(e.exchangeRate),
                    baseStr,
                    group.currencyCode,
                    e.splitMode,
                    participants
                ).joinToString(",") { csvEscape(it) }
            )
        }

        settlements.sortedBy { it.dateMillis }.forEach { s ->
            val dateStr = dateFmt.format(Date(s.dateMillis))
            val fromName = memberById[s.fromMemberId]?.name ?: "Member"
            val toName = memberById[s.toMemberId]?.name ?: "Member"
            val entryCurrency = s.currencyCode.ifBlank { group.currencyCode }
            val origMinor = if (s.originalAmountMinor > 0L) s.originalAmountMinor else s.amountMinor
            val origStr = CurrencyFormatter.minorToEditableString(origMinor, entryCurrency)
            val baseStr = CurrencyFormatter.minorToEditableString(s.amountMinor, group.currencyCode)
            sb.appendLine(
                listOf(
                    "Payment",
                    dateStr,
                    s.note.ifBlank { "Settlement" },
                    "",
                    fromName,
                    toName,
                    origStr,
                    entryCurrency,
                    CurrencyFormatter.formatRate(s.exchangeRate),
                    baseStr,
                    group.currencyCode,
                    "",
                    ""
                ).joinToString(",") { csvEscape(it) }
            )
        }

        return sb.toString()
    }

    suspend fun exportAndShareCsv(
        context: Context,
        snapshot: GroupSnapshot
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val content = buildCsvContent(
                snapshot.group,
                snapshot.members,
                snapshot.expensesWithSplits,
                snapshot.settlements
            )
            val file = File(exportDir(context), "${safeFileName(snapshot.group.name)}-summary.csv")
            file.writeText(content, Charsets.UTF_8)
            shareFile(context, file, "text/csv", "Share ${snapshot.group.name} CSV")
            true
        }.getOrDefault(false)
    }

    suspend fun exportAndSharePdf(
        context: Context,
        snapshot: GroupSnapshot
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 20f

            val titlePaint = Paint().apply {
                color = Color.parseColor("#00696B")
                textSize = 24f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val headingPaint = Paint().apply {
                color = Color.parseColor("#141D1D")
                textSize = 15f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#2E3737")
                textSize = 11f
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#6D7A7A")
                textSize = 10f
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#D8E5E4")
                strokeWidth = 1f
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 14f
                }
            }

            val group = snapshot.group
            val balances = SplitBuddyRepository.calculateBalances(
                snapshot.members,
                snapshot.expensesWithSplits,
                snapshot.settlements
            )
            val suggested = SplitCalculator.suggestSettlements(balances)
            val memberById = snapshot.members.associateBy { it.id }
            val totalSpend = snapshot.expensesWithSplits.sumOf { it.expense.amountMinor }
            val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

            // Header
            canvas.drawText(group.name, margin, y, titlePaint)
            y += 20f
            canvas.drawText(
                "Summary generated ${dateFmt.format(Date())} • Base currency: ${group.currencyCode} • Total spent: ${
                    CurrencyFormatter.formatMinor(totalSpend, group.currencyCode)
                }",
                margin,
                y,
                mutedPaint
            )
            y += 14f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 22f

            // Balances
            canvas.drawText("Member Balances", margin, y, headingPaint)
            y += 18f
            balances.forEach { b ->
                ensureSpace(18f)
                val netStr = CurrencyFormatter.formatMinor(b.netBalanceMinor, group.currencyCode, includePlusSign = true)
                val status = when {
                    b.netBalanceMinor > 0L -> "gets back"
                    b.netBalanceMinor < 0L -> "owes"
                    else -> "settled"
                }
                canvas.drawText(b.member.name, margin, y, bodyPaint)
                canvas.drawText("$netStr ($status)", pageWidth - margin - 140f, y, bodyPaint)
                y += 16f
            }
            y += 12f

            // Suggested settlements
            if (suggested.isNotEmpty()) {
                ensureSpace(36f)
                canvas.drawText("Suggested Settlements", margin, y, headingPaint)
                y += 18f
                suggested.forEach { s ->
                    ensureSpace(18f)
                    val amt = CurrencyFormatter.formatMinor(s.amountMinor, group.currencyCode)
                    canvas.drawText("${s.fromMember.name} → ${s.toMember.name}", margin, y, bodyPaint)
                    canvas.drawText(amt, pageWidth - margin - 140f, y, bodyPaint)
                    y += 16f
                }
                y += 12f
            }

            // Expenses
            ensureSpace(36f)
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 22f
            canvas.drawText("Expenses (${snapshot.expensesWithSplits.size})", margin, y, headingPaint)
            y += 18f
            snapshot.expensesWithSplits.sortedByDescending { it.expense.dateMillis }.forEach { entry ->
                ensureSpace(30f)
                val e = entry.expense
                val payer = memberById[e.paidByMemberId]?.name ?: "Member"
                val cat = ExpenseCategory.fromKey(e.categoryKey).label
                val amtStr = CurrencyFormatter.formatMinor(e.amountMinor, group.currencyCode)
                canvas.drawText(e.title.take(36), margin, y, bodyPaint)
                canvas.drawText(amtStr, pageWidth - margin - 90f, y, bodyPaint)
                y += 13f
                val entryCur = e.currencyCode.ifBlank { group.currencyCode }
                val foreignNote = if (!entryCur.equals(group.currencyCode, ignoreCase = true)) {
                    " • ${CurrencyFormatter.formatMinor(e.originalAmountMinor, entryCur)}"
                } else ""
                canvas.drawText(
                    "${dateFmt.format(Date(e.dateMillis))} • $cat • Paid by $payer$foreignNote",
                    margin,
                    y,
                    mutedPaint
                )
                y += 18f
            }

            pdf.finishPage(page)
            val file = File(exportDir(context), "${safeFileName(group.name)}-summary.pdf")
            file.outputStream().use { pdf.writeTo(it) }
            pdf.close()

            shareFile(context, file, "application/pdf", "Share ${group.name} PDF")
            true
        }.getOrDefault(false)
    }

    private fun exportDir(context: Context): File =
        File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }

    private fun safeFileName(name: String): String =
        name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "group" }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
