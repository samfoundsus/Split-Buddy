package com.samfoundsus.splitbuddy

import com.samfoundsus.splitbuddy.data.BackupParseResult
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.BackupSerializer
import com.samfoundsus.splitbuddy.data.ExchangeRateEntity
import com.samfoundsus.splitbuddy.data.ExchangeRateService
import com.samfoundsus.splitbuddy.data.ExpenseEntity
import com.samfoundsus.splitbuddy.data.ExpenseSplitEntity
import com.samfoundsus.splitbuddy.data.GroupEntity
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupAndRateRobolectricTest {

    @Test
    fun frankfurterV2ParserAndCrossRatesWork() {
        val sampleJson = """
            [
              {"date":"2026-12-26","base":"EUR","quote":"USD","rate":1.10},
              {"date":"2026-12-26","base":"EUR","quote":"INR","rate":92.40},
              {"date":"2026-12-26","base":"EUR","quote":"JPY","rate":165.00}
            ]
        """.trimIndent()
        val rates = ExchangeRateService.parseFrankfurterV2Rates(sampleJson)
        assertEquals(3, rates.size)

        val eurToInr = ExchangeRateService.lookupCachedRate("EUR", "INR", rates)
        assertEquals(92.40, eurToInr!!.rate, 0.0001)
        assertEquals("2026-12-26", eurToInr.rateDate)

        val usdToEur = ExchangeRateService.lookupCachedRate("USD", "EUR", rates)
        assertEquals(1.0 / 1.10, usdToEur!!.rate, 0.0001)

        val usdToInr = ExchangeRateService.lookupCachedRate("USD", "INR", rates)
        assertEquals(92.40 / 1.10, usdToInr!!.rate, 0.0001)
    }

    @Test
    fun legacyBackupV2DefaultsToGroupBaseCurrencyAndRateOne() {
        val oldV2Json = """
            {
              "app": "split_buddy",
              "version": 2,
              "groups": [{"id":1,"name":"Tokyo","currencyCode":"JPY","categoryIcon":"trip"}],
              "members": [{"id":1,"groupId":1,"name":"Alex"}],
              "expenses": [{"id":10,"groupId":1,"title":"Ramen","amountMinor":1200,"paidByMemberId":1,"splitMode":"EQUAL"}],
              "expenseSplits": [{"expenseId":10,"memberId":1,"shareMinor":1200}],
              "settlements": []
            }
        """.trimIndent()
        val parsed = BackupSerializer.parseJson(oldV2Json)
        assertTrue(parsed is BackupParseResult.Success)
        val expense = (parsed as BackupParseResult.Success).payload.expenses.first()
        assertEquals("JPY", expense.currencyCode)
        assertEquals(1200L, expense.originalAmountMinor)
        assertEquals(1.0, expense.exchangeRate, 0.0001)
    }

    @Test
    fun backupV3RoundTripsForeignCurrencyAndRates() {
        val original = BackupPayload(
            groups = listOf(GroupEntity(1L, "Japan", "INR")),
            members = listOf(MemberEntity(1L, 1L, "Sam")),
            expenses = listOf(
                ExpenseEntity(
                    id = 5L,
                    groupId = 1L,
                    title = "Sushi",
                    amountMinor = 56_000L,
                    paidByMemberId = 1L,
                    splitMode = SplitMode.EQUAL.key,
                    originalAmountMinor = 1000L,
                    currencyCode = "JPY",
                    exchangeRate = 0.56
                )
            ),
            expenseSplits = listOf(ExpenseSplitEntity(5L, 1L, 56_000L, 0.0)),
            settlements = emptyList(),
            exchangeRates = listOf(ExchangeRateEntity("JPY", "INR", 0.56, "2026-12-26"))
        )
        val json = BackupSerializer.toJson(original)
        val restored = BackupSerializer.parseJson(json)
        assertTrue(restored is BackupParseResult.Success)
        val payload = (restored as BackupParseResult.Success).payload
        assertEquals("JPY", payload.expenses.first().currencyCode)
        assertEquals(1000L, payload.expenses.first().originalAmountMinor)
        assertEquals(0.56, payload.expenses.first().exchangeRate, 0.0001)
        assertEquals(1, payload.exchangeRates.size)
        assertEquals("2026-12-26", payload.exchangeRates.first().rateDate)
    }

    @Test
    fun upiUriFormatsInrAmountAndEncodesFields() {
        val uri = com.samfoundsus.splitbuddy.data.UpiQrGenerator.buildUpiUri(
            upiId = "priya@okaxis",
            payeeName = "Priya Sharma",
            amountInrMinor = 123_450L,
            note = "Split Buddy Goa"
        )
        assertTrue(uri.startsWith("upi://pay?"))
        assertTrue(uri.contains("pa=priya@okaxis"))
        assertTrue(uri.contains("am=1234.50"))
        assertTrue(uri.contains("cu=INR"))
        assertTrue(uri.contains("pn=Priya+Sharma"))
    }

    @Test
    fun backupV4RoundTripsCategoryUpiAndReceiptFilesAndLegacyV3Defaults() {
        val original = BackupPayload(
            groups = listOf(GroupEntity(1L, "Goa", "INR")),
            members = listOf(MemberEntity(1L, 1L, "Priya", upiId = "priya@okaxis")),
            expenses = listOf(
                ExpenseEntity(
                    id = 5L,
                    groupId = 1L,
                    title = "Dinner",
                    amountMinor = 25_000L,
                    paidByMemberId = 1L,
                    splitMode = SplitMode.EQUAL.key,
                    originalAmountMinor = 25_000L,
                    currencyCode = "INR",
                    exchangeRate = 1.0,
                    categoryKey = "food",
                    receiptPath = "receipt_abc.jpg"
                )
            ),
            expenseSplits = listOf(ExpenseSplitEntity(5L, 1L, 25_000L, 0.0)),
            settlements = emptyList(),
            receiptFiles = mapOf("receipt_abc.jpg" to "ZmFrZS1qcGVn")
        )
        val json = BackupSerializer.toJson(original)
        val parsed = BackupSerializer.parseJson(json)
        assertTrue(parsed is BackupParseResult.Success)
        val restored = (parsed as BackupParseResult.Success).payload
        assertEquals("priya@okaxis", restored.members.first().upiId)
        assertEquals("food", restored.expenses.first().categoryKey)
        assertEquals("receipt_abc.jpg", restored.expenses.first().receiptPath)
        assertEquals("ZmFrZS1qcGVn", restored.receiptFiles["receipt_abc.jpg"])

        val oldV3 = """
            {
              "app": "split_buddy",
              "version": 3,
              "groups": [{"id":1,"name":"Old","currencyCode":"INR","categoryIcon":"trip"}],
              "members": [{"id":1,"groupId":1,"name":"Alex"}],
              "expenses": [{"id":10,"groupId":1,"title":"Cab","amountMinor":5000,"paidByMemberId":1,"splitMode":"EQUAL","originalAmountMinor":5000,"currencyCode":"INR","exchangeRate":1.0}],
              "expenseSplits": [{"expenseId":10,"memberId":1,"shareMinor":5000}],
              "settlements": []
            }
        """.trimIndent()
        val legacyParsed = BackupSerializer.parseJson(oldV3)
        assertTrue(legacyParsed is BackupParseResult.Success)
        val legacyPayload = (legacyParsed as BackupParseResult.Success).payload
        assertEquals("", legacyPayload.members.first().upiId)
        assertEquals("other", legacyPayload.expenses.first().categoryKey)
        assertEquals(null, legacyPayload.expenses.first().receiptPath)
        assertTrue(legacyPayload.receiptFiles.isEmpty())
    }
}
