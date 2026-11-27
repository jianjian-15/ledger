package app.ledger.packages.ui.tests

import app.ledger.packages.ledger.LedgerFilter
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSummary
import app.ledger.packages.model.Transaction
import app.ledger.packages.ui.LedgerChartData
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ChartDataTest {
    private val utc = ZoneId.of("UTC")
    private val day = LocalDate.of(2026, 11, 26)
    private fun tx(id: String, amount: Double, date: String, type: Transaction.TxType = Transaction.TxType.EXPENSE) = Transaction(
        id = id, amount = amount, type = type, categoryId = "same-category", walletId = "memory-only",
        description = "synthetic", timestamp = Instant.parse(date).toEpochMilli(), rawSource = "manual",
        confidenceScore = 1f, isAutoClassified = false, isVerified = true, createdAt = 0, updatedAt = 0
    )
    private fun money(expected: String, actual: BigDecimal) = assertEquals(0, BigDecimal(expected).compareTo(actual))

    @Test fun fullYearUsesCalendarBoundariesAndFourQuarters() {
        val records = listOf(tx("previous", 999.0, "2025-12-31T23:59:59Z"),
            tx("q1", 1.25, "2026-01-01T00:00:00Z"), tx("q4", 2.75, "2026-12-31T23:59:59Z"),
            tx("next", 999.0, "2027-01-01T00:00:00Z"))
        val range = LedgerSummary.dateRange(LedgerPeriod.THIS_YEAR, day, utc)!!
        assertEquals(Instant.parse("2026-01-01T00:00:00Z").toEpochMilli(), range.startInclusive)
        assertEquals(Instant.parse("2027-01-01T00:00:00Z").toEpochMilli(), range.endExclusive)
        val series = LedgerChartData.trend(LedgerSummary.summarize(records, LedgerFilter(dateRange = range)), LedgerPeriod.THIS_YEAR, utc)
        assertEquals(listOf("Q1", "Q2", "Q3", "Q4"), series.buckets.map { it.label })
        money("1.25", series.buckets[0].expense)
        money("0", series.buckets[1].expense)
        money("2.75", series.buckets[3].expense)
        money("4", series.buckets.fold(BigDecimal.ZERO) { sum, bucket -> sum.add(bucket.expense) })
    }

    @Test fun emptyAllHasNoInventedDatesOrValues() {
        val series = LedgerChartData.trend(LedgerSummary.summarize(emptyList()), LedgerPeriod.ALL, utc)
        assertEquals("全部时间", series.rangeLabel)
        assertTrue(series.buckets.isEmpty())
    }

    @Test fun sevenDaysIncludeTodayAndZeroDaysAndUseOnlyFilteredSnapshot() {
        val records = listOf(tx("outside", 100.0, "2026-11-19T23:59:59Z"),
            tx("start", .1, "2026-11-20T00:00:00Z"), tx("end", .2, "2026-11-26T23:59:59Z"),
            tx("income", 30.0, "2026-11-26T12:00:00Z", Transaction.TxType.INCOME),
            tx("tomorrow", 200.0, "2026-11-27T00:00:00Z"))
        val snapshot = LedgerSummary.summarize(records, LedgerFilter(dateRange = LedgerSummary.dateRange(LedgerPeriod.LAST_7_DAYS, day, utc)))
        val result = LedgerChartData.trend(snapshot, LedgerPeriod.LAST_7_DAYS, utc)
        assertEquals(7, result.buckets.size)
        money("0.1", result.buckets.first().expense)
        money("0.2", result.buckets.last().expense)
        money("30", result.buckets.last().income)
        assertTrue(result.buckets.subList(1, 6).all { it.income.signum() == 0 && it.expense.signum() == 0 })
        money("0.3", result.buckets.fold(BigDecimal.ZERO) { a, b -> a.add(b.expense) })
    }

    @Test fun monthUsesRealCalendarSevenDaySegments() {
        val record = tx("last", 9.12, "2024-02-29T23:59:59Z")
        val filter = LedgerFilter(dateRange = LedgerSummary.dateRange(LedgerPeriod.THIS_MONTH, LocalDate.of(2024, 2, 10), utc))
        val series = LedgerChartData.trend(LedgerSummary.summarize(listOf(record), filter), LedgerPeriod.THIS_MONTH, utc)
        assertEquals(listOf("1–7", "8–14", "15–21", "22–28", "29–29"), series.buckets.map { it.label })
        money("9.12", series.buckets.last().expense)
        assertTrue(series.rangeLabel.endsWith("2024-02-29"))
    }

    @Test fun emptyTodayHasSixZeroBucketsAndTypeFilterDoesNotInventExpense() {
        val filter = LedgerFilter(type = Transaction.TxType.INCOME, dateRange = LedgerSummary.dateRange(LedgerPeriod.TODAY, day, utc))
        val snapshot = LedgerSummary.summarize(listOf(tx("excluded", 15.0, "2026-11-26T10:00:00Z")), filter)
        val buckets = LedgerChartData.trend(snapshot, LedgerPeriod.TODAY, utc).buckets
        assertEquals(6, buckets.size)
        assertTrue(buckets.all { it.expense.signum() == 0 && it.income.signum() == 0 })
    }

    @Test fun dstRepeatedHourIsCountedOncePerTransactionInLocalHourBucket() {
        val zone = ZoneId.of("America/New_York")
        val records = listOf(tx("before", 1.0, "2026-11-01T05:30:00Z"), tx("after", 2.0, "2026-11-01T06:30:00Z"))
        val filter = LedgerFilter(dateRange = LedgerSummary.dateRange(LedgerPeriod.TODAY, LocalDate.of(2026, 11, 1), zone))
        val series = LedgerChartData.trend(LedgerSummary.summarize(records, filter), LedgerPeriod.TODAY, zone)
        money("3", series.buckets.first().expense)
        money("3", series.buckets.fold(BigDecimal.ZERO) { a, b -> a.add(b.expense) })
    }

    @Test fun allYearsBoundedAndHugeAmountsStayFiniteAfterNormalizing() {
        val old = tx("old", Double.MAX_VALUE, "1900-01-01T00:00:00Z")
        val recent = tx("recent", Double.MAX_VALUE, "2026-01-01T00:00:00Z")
        val snapshot = LedgerSummary.summarize(listOf(old, recent))
        val series = LedgerChartData.trend(snapshot, LedgerPeriod.ALL, utc)
        assertTrue(series.buckets.size <= 12)
        assertTrue(series.buckets.size > 1)
        assertEquals(1f, LedgerChartData.ratio(snapshot.expense, snapshot.expense), 0f)
        assertEquals("50.0%", LedgerChartData.percent(BigDecimal.valueOf(Double.MAX_VALUE), snapshot.expense))
        assertTrue(LedgerChartData.axisAmount(snapshot.expense).length < 16)
    }

    @Test fun allMonthsFillGapsAndRetainIncomeExpenseSeparately() {
        val records = listOf(tx("a", 1.0, "2026-01-01T00:00:00Z"),
            tx("b", 3.0, "2026-03-01T00:00:00Z", Transaction.TxType.INCOME))
        val series = LedgerChartData.trend(LedgerSummary.summarize(records), LedgerPeriod.ALL, utc)
        assertEquals(3, series.buckets.size)
        money("0", series.buckets[1].expense)
        money("0", series.buckets[1].income)
        money("1", series.buckets[0].expense)
        money("3", series.buckets[2].income)
    }
}
