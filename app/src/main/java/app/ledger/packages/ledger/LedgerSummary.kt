package app.ledger.packages.ledger

import app.ledger.packages.ledger.lib.LedgerCalculator
import app.ledger.packages.model.Transaction
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure Kotlin ledger entry point over the existing unified Transaction model.
 * Does not read/write storage or alter transaction metadata. Invalid amounts anywhere in
 * the supplied source fail explicitly (including records outside the selected filter).
 * Precision is decimal addition of each stored Double via BigDecimal.valueOf, not a
 * migration of stored money or a repair of precision already lost in a stored Double.
 */
object LedgerSummary {
    /** Newest timestamp first, then ID ascending; ties preserve input order. */
    fun summarize(
        transactions: List<Transaction>,
        filter: LedgerFilter = LedgerFilter()
    ): LedgerSnapshot = LedgerCalculator.summarize(transactions, filter)

    /** ALL returns null; other presets cover complete local calendar days. */
    fun dateRange(period: LedgerPeriod, today: LocalDate, zoneId: ZoneId): LedgerDateRange? =
        LedgerCalculator.dateRange(period, today, zoneId)

    /** Each endpoint is resolved independently at local start-of-day, including DST. */
    fun dateRange(
        startInclusive: LocalDate,
        endExclusive: LocalDate,
        zoneId: ZoneId
    ): LedgerDateRange = LedgerCalculator.dateRange(startInclusive, endExclusive, zoneId)
}
