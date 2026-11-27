package app.ledger.packages.ledger.lib

import app.ledger.packages.ledger.LedgerCategorySummary
import app.ledger.packages.ledger.LedgerDateRange
import app.ledger.packages.ledger.LedgerFilter
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSnapshot
import app.ledger.packages.model.Transaction
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

internal object LedgerCalculator {
    fun summarize(source: List<Transaction>, filter: LedgerFilter): LedgerSnapshot {
        // Reject corrupt legacy amounts explicitly instead of silently omitting them.
        source.forEach { transaction ->
            require(transaction.amount.isFinite() && transaction.amount > 0.0) {
                "交易 ${transaction.id} 金额无效：必须为大于零的有限数，无法汇总"
            }
        }
        val selected = source.filter { transaction ->
            (filter.type == null || transaction.type == filter.type) &&
                (filter.dateRange?.let { range ->
                    transaction.timestamp >= range.startInclusive &&
                        transaction.timestamp < range.endExclusive
                } ?: true)
        }.sortedWith(compareByDescending<Transaction> { it.timestamp }.thenBy { it.id })
        var income = BigDecimal.ZERO
        var expense = BigDecimal.ZERO
        val groups = linkedMapOf<Pair<String, Transaction.TxType>, LedgerCategorySummary>()
        selected.forEach { transaction ->
            val amount = BigDecimal.valueOf(transaction.amount)
            when (transaction.type) {
                Transaction.TxType.INCOME -> income = income.add(amount)
                Transaction.TxType.EXPENSE -> expense = expense.add(amount)
            }
            val key = transaction.categoryId to transaction.type
            val previous = groups[key]
            groups[key] = LedgerCategorySummary(
                categoryId = transaction.categoryId,
                type = transaction.type,
                amount = (previous?.amount ?: BigDecimal.ZERO).add(amount),
                transactionCount = (previous?.transactionCount ?: 0) + 1
            )
        }
        return LedgerSnapshot(
            filter = filter,
            transactions = selected,
            income = income,
            expense = expense,
            net = income.subtract(expense),
            transactionCount = selected.size,
            categories = groups.values.sortedWith(
                compareByDescending<LedgerCategorySummary> { it.amount }
                    .thenBy { it.type.name }.thenBy { it.categoryId }
            )
        )
    }

    fun dateRange(period: LedgerPeriod, today: LocalDate, zoneId: ZoneId): LedgerDateRange? =
        when (period) {
            LedgerPeriod.ALL -> null
            LedgerPeriod.TODAY -> dateRange(today, today.plusDays(1), zoneId)
            LedgerPeriod.LAST_7_DAYS -> dateRange(today.minusDays(6), today.plusDays(1), zoneId)
            LedgerPeriod.THIS_MONTH -> dateRange(
                today.withDayOfMonth(1), today.withDayOfMonth(1).plusMonths(1), zoneId
            )
            LedgerPeriod.THIS_YEAR -> dateRange(
                today.withDayOfYear(1), today.withDayOfYear(1).plusYears(1), zoneId
            )
        }

    fun dateRange(start: LocalDate, end: LocalDate, zoneId: ZoneId): LedgerDateRange {
        require(start < end) { "本地开始日期必须早于结束日期" }
        return LedgerDateRange(
            startInclusive = start.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            endExclusive = end.atStartOfDay(zoneId).toInstant().toEpochMilli()
        )
    }
}
