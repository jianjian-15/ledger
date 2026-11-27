package app.ledger.packages.ledger.tests

import app.ledger.packages.ledger.LedgerDateRange
import app.ledger.packages.ledger.LedgerFilter
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSummary
import app.ledger.packages.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LedgerSummaryTest {
    private val utc = ZoneId.of("UTC")
    private val ny = ZoneId.of("America/New_York")
    private fun tx(
        id: String = "id", amount: Double = 1.0,
        type: Transaction.TxType = Transaction.TxType.EXPENSE,
        timestamp: Long = 100, categoryId: String = "food", auto: Boolean = false
    ) = Transaction(
        id = id, amount = amount, type = type, categoryId = categoryId, walletId = "wallet",
        description = "original $id", timestamp = timestamp,
        rawSource = if (auto) "notification:original" else "manual",
        confidenceScore = if (auto) .93f else 1f, isAutoClassified = auto,
        isVerified = !auto, createdAt = 11, updatedAt = 22
    )
    private fun assertMoney(expected: String, actual: BigDecimal) {
        assertEquals("Expected $expected, was $actual", 0, BigDecimal(expected).compareTo(actual))
    }
    private fun millis(value: String) = Instant.parse(value).toEpochMilli()

    @Test fun emptyLedgerHasAllZeroTotalsAndNoCategories() {
        val result = LedgerSummary.summarize(emptyList())
        assertMoney("0", result.income)
        assertMoney("0", result.expense)
        assertMoney("0", result.net)
        assertEquals(0, result.transactionCount)
        assertTrue(result.transactions.isEmpty())
        assertTrue(result.categories.isEmpty())
    }

    @Test fun decimalPointOnePlusPointTwoIsExactlyPointThree() {
        val result = LedgerSummary.summarize(listOf(tx("a", .1), tx("b", .2)))
        assertMoney("0.3", result.expense)
        assertEquals("0.3", result.expense.toPlainString())
        assertMoney("0.3", result.categories.single().amount)
    }

    @Test fun incomeAndExpenseProduceSignedNet() {
        val result = LedgerSummary.summarize(listOf(tx("a", 20.1, Transaction.TxType.INCOME), tx("b", 30.2)))
        assertMoney("20.1", result.income)
        assertMoney("30.2", result.expense)
        assertMoney("-10.1", result.net)
        assertEquals(2, result.transactionCount)
    }

    @Test fun largeAmountsDoNotLoseSmallDecimalAddends() {
        val result = LedgerSummary.summarize(listOf(tx("a", 1.0E15), tx("b", .01)))
        assertMoney("1000000000000000.01", result.expense)
    }

    @Test fun repeatedDecimalAdditionsRemainExact() {
        assertMoney("10", LedgerSummary.summarize((1..100).map { tx(it.toString(), .1) }).expense)
    }

    @Test fun incomeFilterAppliesToBothRowsAndCategories() {
        val filter = LedgerFilter(type = Transaction.TxType.INCOME)
        val result = LedgerSummary.summarize(listOf(tx("expense", 3.0), tx("income", 5.0, Transaction.TxType.INCOME)), filter)
        assertSame(filter, result.filter)
        assertEquals(listOf("income"), result.transactions.map { it.id })
        assertMoney("5", result.income)
        assertMoney("0", result.expense)
        assertEquals(1, result.categories.single().transactionCount)
    }

    @Test fun expenseFilterDoesNotLeakIncome() {
        val result = LedgerSummary.summarize(listOf(tx("expense", .2), tx("income", 5.0, Transaction.TxType.INCOME)), LedgerFilter(type = Transaction.TxType.EXPENSE))
        assertEquals(listOf("expense"), result.transactions.map { it.id })
        assertMoney("0", result.income)
        assertMoney("-0.2", result.net)
    }

    @Test fun emptyTypeSelectionNeverFallsBackToAllRows() {
        val result = LedgerSummary.summarize(listOf(tx()), LedgerFilter(type = Transaction.TxType.INCOME))
        assertEquals(0, result.transactionCount)
        assertTrue(result.transactions.isEmpty())
        assertTrue(result.categories.isEmpty())
        assertMoney("0", result.net)
    }

    @Test fun dateStartIncludedAndEndExcludedDownToMillisecond() {
        val result = LedgerSummary.summarize(listOf(tx("before", timestamp = 99), tx("start", timestamp = 100), tx("last", timestamp = 199), tx("end", timestamp = 200)), LedgerFilter(dateRange = LedgerDateRange(100, 200)))
        assertEquals(listOf("last", "start"), result.transactions.map { it.id })
        assertMoney("2", result.expense)
    }

    @Test fun combinedTypeAndDateFiltersAreIntersection() {
        val result = LedgerSummary.summarize(listOf(tx("a", type = Transaction.TxType.INCOME, timestamp = 100), tx("b", timestamp = 150), tx("c", type = Transaction.TxType.INCOME, timestamp = 200)), LedgerFilter(Transaction.TxType.INCOME, LedgerDateRange(100, 200)))
        assertEquals(listOf("a"), result.transactions.map { it.id })
    }

    @Test fun emptyDateFilterHasZeroTotalsRatherThanAllRows() {
        val result = LedgerSummary.summarize(listOf(tx()), LedgerFilter(dateRange = LedgerDateRange(200, 300)))
        assertEquals(0, result.transactionCount)
        assertMoney("0", result.income)
        assertMoney("0", result.expense)
    }

    @Test fun newestTimestampThenIdAscendingOrderIsStable() {
        val a = tx("a", timestamp = 200)
        val duplicate = a.copy(description = "second same key")
        val source = listOf(tx("z", timestamp = 100), tx("b", timestamp = 200), a, duplicate)
        val result = LedgerSummary.summarize(source)
        assertEquals(listOf("a", "a", "b", "z"), result.transactions.map { it.id })
        assertSame(a, result.transactions[0])
        assertSame(duplicate, result.transactions[1])
        assertEquals("z", source.first().id)
    }

    @Test fun categoriesSeparateTypesEvenWithIdenticalCategoryId() {
        val result = LedgerSummary.summarize(listOf(tx("a", .1), tx("b", .2), tx("c", .4, Transaction.TxType.INCOME)))
        assertEquals(2, result.categories.size)
        val expense = result.categories.single { it.type == Transaction.TxType.EXPENSE }
        assertEquals("food", expense.categoryId)
        assertEquals(2, expense.transactionCount)
        assertMoney("0.3", expense.amount)
        assertMoney("0.4", result.categories.first().amount)
    }

    @Test fun categoryTiesHaveDeterministicTypeAndIdOrder() {
        val result = LedgerSummary.summarize(listOf(tx("a", categoryId = "z"), tx("b", categoryId = "a")))
        assertEquals(listOf("a", "z"), result.categories.map { it.categoryId })
    }

    @Test fun manualAndAutomaticRecordsAreBothIncluded() {
        val result = LedgerSummary.summarize(listOf(tx("manual", .1), tx("auto", .2, auto = true)))
        assertEquals(setOf("manual", "auto"), result.transactions.map { it.id }.toSet())
        assertMoney("0.3", result.expense)
        assertEquals(2, result.categories.single().transactionCount)
    }

    @Test fun transactionReferencesAndAllMetadataArePreserved() {
        val original = tx("auto", auto = true)
        val originalCopy = original.copy()
        val source = mutableListOf(original)
        val result = LedgerSummary.summarize(source)
        assertSame(original, result.transactions.single())
        assertEquals(originalCopy, original)
        assertEquals("notification:original", original.rawSource)
        assertEquals(11L, original.createdAt)
        assertEquals(22L, original.updatedAt)
        assertEquals(source, listOf(originalCopy))
        source.clear()
        assertEquals(1, result.transactionCount)
        assertEquals(1, result.transactions.size)
    }

    @Test fun allDatesPresetHasNoRange() {
        assertNull(LedgerSummary.dateRange(LedgerPeriod.ALL, LocalDate.of(2024, 2, 29), utc))
    }

    @Test fun todayCoversEntireLocalDayNotOnlyTimeOfSelection() {
        val range = LedgerSummary.dateRange(LedgerPeriod.TODAY, LocalDate.of(2024, 2, 29), ZoneId.of("Asia/Shanghai"))!!
        assertEquals(millis("2024-02-28T16:00:00Z"), range.startInclusive)
        assertEquals(millis("2024-02-29T16:00:00Z"), range.endExclusive)
        val result = LedgerSummary.summarize(listOf(tx("late", timestamp = range.endExclusive - 1), tx("next", timestamp = range.endExclusive)), LedgerFilter(dateRange = range))
        assertEquals(listOf("late"), result.transactions.map { it.id })
    }

    @Test fun lastSevenDaysIncludesTodayAndSixPreviousCalendarDays() {
        val range = LedgerSummary.dateRange(LedgerPeriod.LAST_7_DAYS, LocalDate.of(2024, 3, 2), utc)!!
        assertEquals(millis("2024-02-25T00:00:00Z"), range.startInclusive)
        assertEquals(millis("2024-03-03T00:00:00Z"), range.endExclusive)
    }

    @Test fun leapFebruaryMonthIncludesLeapDayAndExcludesMarch() {
        val range = LedgerSummary.dateRange(LedgerPeriod.THIS_MONTH, LocalDate.of(2024, 2, 3), utc)!!
        assertEquals(millis("2024-02-01T00:00:00Z"), range.startInclusive)
        assertEquals(millis("2024-03-01T00:00:00Z"), range.endExclusive)
        val result = LedgerSummary.summarize(listOf(tx("leap", timestamp = millis("2024-02-29T23:59:59.999Z")), tx("march", timestamp = range.endExclusive)), LedgerFilter(dateRange = range))
        assertEquals(listOf("leap"), result.transactions.map { it.id })
    }

    @Test fun nonLeapFebruaryAndThirtyOneDayMonthUseCalendarEnds() {
        val feb = LedgerSummary.dateRange(LedgerPeriod.THIS_MONTH, LocalDate.of(2023, 2, 10), utc)!!
        val jan = LedgerSummary.dateRange(LedgerPeriod.THIS_MONTH, LocalDate.of(2024, 1, 31), utc)!!
        assertEquals(28L * 24 * 3600000, feb.endExclusive - feb.startInclusive)
        assertEquals(31L * 24 * 3600000, jan.endExclusive - jan.startInclusive)
    }

    @Test fun decemberMonthEndsInNextYear() {
        val range = LedgerSummary.dateRange(LedgerPeriod.THIS_MONTH, LocalDate.of(2024, 12, 20), utc)!!
        assertEquals(millis("2025-01-01T00:00:00Z"), range.endExclusive)
    }

    @Test fun springDstLocalDayIsTwentyThreeHours() {
        val range = LedgerSummary.dateRange(LedgerPeriod.TODAY, LocalDate.of(2024, 3, 10), ny)!!
        assertEquals(millis("2024-03-10T05:00:00Z"), range.startInclusive)
        assertEquals(millis("2024-03-11T04:00:00Z"), range.endExclusive)
        assertEquals(23L * 3600000, range.endExclusive - range.startInclusive)
    }

    @Test fun autumnDstLocalDayIsTwentyFiveHoursAndKeepsBothRepeatedHours() {
        val range = LedgerSummary.dateRange(LedgerPeriod.TODAY, LocalDate.of(2024, 11, 3), ny)!!
        assertEquals(25L * 3600000, range.endExclusive - range.startInclusive)
        val result = LedgerSummary.summarize(listOf(tx("first", timestamp = millis("2024-11-03T05:30:00Z")), tx("second", timestamp = millis("2024-11-03T06:30:00Z"))), LedgerFilter(dateRange = range))
        assertEquals(2, result.transactionCount)
    }

    @Test fun sevenDaysAcrossDstAreNotFixed168Hours() {
        val range = LedgerSummary.dateRange(LedgerPeriod.LAST_7_DAYS, LocalDate.of(2024, 3, 12), ny)!!
        assertEquals(millis("2024-03-06T05:00:00Z"), range.startInclusive)
        assertEquals(millis("2024-03-13T04:00:00Z"), range.endExclusive)
        assertEquals(167L * 3600000, range.endExclusive - range.startInclusive)
    }

    @Test fun directLocalRangeResolvesMidnightGapInsteadOfAssuming24Hours() {
        val range = LedgerSummary.dateRange(LocalDate.of(2018, 11, 4), LocalDate.of(2018, 11, 5), ZoneId.of("America/Sao_Paulo"))
        assertEquals(23L * 3600000, range.endExclusive - range.startInclusive)
        assertNotNull(range)
    }

    @Test(expected = IllegalArgumentException::class)
    fun equalTimestampRangeIsRejected() { LedgerDateRange(10, 10) }

    @Test(expected = IllegalArgumentException::class)
    fun reversedTimestampRangeIsRejected() { LedgerDateRange(11, 10) }

    @Test(expected = IllegalArgumentException::class)
    fun reversedLocalDateRangeIsRejected() {
        LedgerSummary.dateRange(LocalDate.of(2024, 3, 2), LocalDate.of(2024, 3, 1), utc)
    }

    @Test(expected = IllegalArgumentException::class)
    fun equalLocalDateRangeIsRejected() {
        LedgerSummary.dateRange(LocalDate.of(2024, 3, 2), LocalDate.of(2024, 3, 2), utc)
    }

    @Test fun corruptAmountsAreExplicitErrorsWithRecordId() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1.0, 0.0).forEach { invalid ->
            try {
                LedgerSummary.summarize(listOf(tx("bad-record", invalid)))
                throw AssertionError("Expected rejection of $invalid")
            } catch (error: IllegalArgumentException) {
                assertTrue(error.message.orEmpty().contains("bad-record"))
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun corruptOutOfFilterRecordIsNotSilentlyHidden() {
        LedgerSummary.summarize(listOf(tx("bad", Double.NaN)), LedgerFilter(type = Transaction.TxType.INCOME))
    }
}
