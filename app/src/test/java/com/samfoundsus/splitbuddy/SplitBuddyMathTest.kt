package com.samfoundsus.splitbuddy

import com.samfoundsus.splitbuddy.data.BackupParseResult
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.BackupSerializer
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.ExpenseEntity
import com.samfoundsus.splitbuddy.data.ExpenseWithSplits
import com.samfoundsus.splitbuddy.data.GroupEntity
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.SettlementEntity
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import com.samfoundsus.splitbuddy.data.SplitCalculator
import com.samfoundsus.splitbuddy.data.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SplitBuddyMathTest {

    @Test
    fun equalSplitDistributesRemainderWithoutLosingCents() {
        val splits = SplitBuddyRepository.computeEqualSplits(
            expenseId = 1L,
            amountMinor = 10_000L,
            participantIds = listOf(10L, 20L, 30L)
        )
        assertEquals(3, splits.size)
        assertEquals(3_334L, splits[0].shareMinor)
        assertEquals(3_333L, splits[1].shareMinor)
        assertEquals(3_333L, splits[2].shareMinor)
        assertEquals(10_000L, splits.sumOf { it.shareMinor })
    }

    @Test
    fun exactSplitValidatesTotalStrictly() {
        val valid = SplitCalculator.computeSplits(
            expenseId = 1L,
            amountMinor = 10_000L,
            mode = SplitMode.EXACT,
            orderedParticipantIds = listOf(1L, 2L),
            rawInputs = mapOf(1L to BigDecimal("60.50"), 2L to BigDecimal("39.50")),
            currencyCode = "INR"
        )
        assertNull(valid.error)
        assertEquals(10_000L, valid.splits.sumOf { it.shareMinor })

        val under = SplitCalculator.computeSplits(
            expenseId = 1L,
            amountMinor = 10_000L,
            mode = SplitMode.EXACT,
            orderedParticipantIds = listOf(1L, 2L),
            rawInputs = mapOf(1L to BigDecimal("50"), 2L to BigDecimal("30")),
            currencyCode = "INR"
        )
        assertNotNull(under.error)
        assertTrue(under.error!!.contains("Missing"))
    }

    @Test
    fun percentageSplitValidatesHundredAndPreservesExactSum() {
        val result = SplitCalculator.computeSplits(
            expenseId = 1L,
            amountMinor = 10_001L,
            mode = SplitMode.PERCENTAGE,
            orderedParticipantIds = listOf(1L, 2L, 3L),
            rawInputs = mapOf(
                1L to BigDecimal("50"),
                2L to BigDecimal("25"),
                3L to BigDecimal("25")
            )
        )
        assertNull(result.error)
        assertEquals(10_001L, result.splits.sumOf { it.shareMinor })

        val invalid = SplitCalculator.computeSplits(
            expenseId = 1L,
            amountMinor = 10_000L,
            mode = SplitMode.PERCENTAGE,
            orderedParticipantIds = listOf(1L, 2L),
            rawInputs = mapOf(1L to BigDecimal("40"), 2L to BigDecimal("40"))
        )
        assertNotNull(invalid.error)
        assertTrue(invalid.error!!.contains("20%"))
    }

    @Test
    fun sharesSplitAllocatesProportionallyWithoutRoundingError() {
        val result = SplitCalculator.computeSplits(
            expenseId = 1L,
            amountMinor = 10_000L,
            mode = SplitMode.SHARES,
            orderedParticipantIds = listOf(1L, 2L, 3L),
            rawInputs = mapOf(
                1L to BigDecimal("1"),
                2L to BigDecimal("2"),
                3L to BigDecimal("3")
            )
        )
        assertNull(result.error)
        assertEquals(10_000L, result.splits.sumOf { it.shareMinor })
        assertTrue(result.splits[2].shareMinor > result.splits[1].shareMinor)
        assertTrue(result.splits[1].shareMinor > result.splits[0].shareMinor)
    }

    @Test
    fun balancesWithPartialSettlementSumToZeroAndSimplifyFewestPayments() {
        val a = MemberEntity(id = 1L, groupId = 1L, name = "A")
        val b = MemberEntity(id = 2L, groupId = 1L, name = "B")
        val c = MemberEntity(id = 3L, groupId = 1L, name = "C")

        val e1 = ExpenseEntity(id = 1L, groupId = 1L, title = "Hotel", amountMinor = 9_000L, paidByMemberId = 1L)
        val s1 = SplitBuddyRepository.computeEqualSplits(1L, 9_000L, listOf(1L, 2L, 3L))
        // B pays A 1000 partially (still owes 2000)
        val partial = SettlementEntity(id = 1L, groupId = 1L, fromMemberId = 2L, toMemberId = 1L, amountMinor = 1_000L)

        val balances = SplitBuddyRepository.calculateBalances(
            members = listOf(a, b, c),
            expensesWithSplits = listOf(ExpenseWithSplits(e1, s1)),
            settlements = listOf(partial)
        )
        assertEquals(0L, balances.sumOf { it.netBalanceMinor })
        assertEquals(5_000L, balances.first { it.member.id == 1L }.netBalanceMinor)
        assertEquals(-2_000L, balances.first { it.member.id == 2L }.netBalanceMinor)
        assertEquals(-3_000L, balances.first { it.member.id == 3L }.netBalanceMinor)

        val suggestions = SplitCalculator.suggestSettlements(balances)
        assertEquals(2, suggestions.size)
        assertEquals(5_000L, suggestions.sumOf { it.amountMinor })
    }

    @Test
    fun suggestSettlementsMatchesExactOppositesFirst() {
        val a = MemberEntity(id = 1L, groupId = 1L, name = "A")
        val b = MemberEntity(id = 2L, groupId = 1L, name = "B")
        val c = MemberEntity(id = 3L, groupId = 1L, name = "C")
        val d = MemberEntity(id = 4L, groupId = 1L, name = "D")

        val balances = listOf(
            com.samfoundsus.splitbuddy.data.MemberBalance(a, 0, 0, netBalanceMinor = 5_000L),
            com.samfoundsus.splitbuddy.data.MemberBalance(b, 0, 0, netBalanceMinor = -5_000L),
            com.samfoundsus.splitbuddy.data.MemberBalance(c, 0, 0, netBalanceMinor = 2_000L),
            com.samfoundsus.splitbuddy.data.MemberBalance(d, 0, 0, netBalanceMinor = -2_000L)
        )
        val suggestions = SplitCalculator.suggestSettlements(balances)
        assertEquals(2, suggestions.size)
    }

    @Test
    fun currencyParsingRespectsZeroDecimalCurrencies() {
        assertEquals(1500L, CurrencyFormatter.parseToMinor("1500", "JPY"))
        assertEquals("1500", CurrencyFormatter.minorToEditableString(1500L, "JPY"))
        assertEquals(12345L, CurrencyFormatter.parseToMinor("123.45", "USD"))
        assertEquals("123.45", CurrencyFormatter.minorToEditableString(12345L, "USD"))
    }

    @Test
    fun backupJsonRejectsInvalidPayload() {
        val invalid = BackupSerializer.parseJson("{\"hello\":\"world\"}")
        assertTrue(invalid is BackupParseResult.Error)
    }

    @Test
    fun backupPayloadRetainsStructure() {
        val payload = BackupPayload(
            groups = listOf(GroupEntity(1L, "Goa", "INR")),
            members = listOf(MemberEntity(1L, 1L, "Alex")),
            expenses = emptyList(),
            expenseSplits = emptyList(),
            settlements = emptyList()
        )
        assertTrue(payload.summaryText.contains("1 group"))
        assertTrue(payload.summaryText.contains("1 member"))
    }

    @Test
    fun crossCurrencyConversionHandlesZeroDecimalJpyAndPreservesSplitSum() {
        val inrPaise = CurrencyFormatter.convertMinor(1000L, "JPY", "INR", 0.56)
        assertEquals(56_000L, inrPaise)

        val jpySplits = SplitCalculator.computeSplits(1L, 1000L, SplitMode.EQUAL, listOf(1L, 2L, 3L)).splits
        assertEquals(1000L, jpySplits.sumOf { it.shareMinor })

        val convertedSplits = SplitCalculator.convertSplitsToBase(1L, jpySplits, 56_001L)
        assertEquals(56_001L, convertedSplits.sumOf { it.shareMinor })

        val jpy = CurrencyFormatter.convertMinor(1050L, "USD", "JPY", 150.0)
        assertEquals(1575L, jpy)
    }

    @Test
    fun expenseCategoryFallbackDefaultsToOther() {
        assertEquals(com.samfoundsus.splitbuddy.data.ExpenseCategory.FOOD, com.samfoundsus.splitbuddy.data.ExpenseCategory.fromKey("food"))
        assertEquals(com.samfoundsus.splitbuddy.data.ExpenseCategory.STAY, com.samfoundsus.splitbuddy.data.ExpenseCategory.fromKey("STAY"))
        assertEquals(com.samfoundsus.splitbuddy.data.ExpenseCategory.OTHER, com.samfoundsus.splitbuddy.data.ExpenseCategory.fromKey("unknown_key"))
        assertEquals(com.samfoundsus.splitbuddy.data.ExpenseCategory.OTHER, com.samfoundsus.splitbuddy.data.ExpenseCategory.fromKey(null))
    }

    @Test
    fun csvExportEscapesQuotesAndIncludesCategoryAndParticipants() {
        val group = GroupEntity(1L, "Goa", "INR")
        val alice = MemberEntity(1L, 1L, "Alice")
        val bob = MemberEntity(2L, 1L, "Bob")
        val expense = ExpenseEntity(
            id = 10L,
            groupId = 1L,
            title = "Lunch, \"Beach\" Cafe",
            amountMinor = 100_000L,
            paidByMemberId = 1L,
            originalAmountMinor = 100_000L,
            currencyCode = "INR",
            exchangeRate = 1.0,
            categoryKey = "food"
        )
        val splits = SplitBuddyRepository.computeEqualSplits(10L, 100_000L, listOf(1L, 2L))
        val csv = com.samfoundsus.splitbuddy.data.GroupExporter.buildCsvContent(
            group = group,
            members = listOf(alice, bob),
            expensesWithSplits = listOf(ExpenseWithSplits(expense, splits)),
            settlements = emptyList()
        )
        assertTrue(csv.contains("Type,Date,Title/Note,Category"))
        assertTrue(csv.contains("\"Lunch, \"\"Beach\"\" Cafe\""))
        assertTrue(csv.contains("\"Food\""))
        assertTrue(csv.contains("Alice:500"))
        assertTrue(csv.contains("Bob:500"))
    }
}
