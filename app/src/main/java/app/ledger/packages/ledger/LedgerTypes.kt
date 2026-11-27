package app.ledger.packages.ledger

import app.ledger.packages.model.Transaction
import java.math.BigDecimal

/** Calendar presets in the supplied local time zone; last seven days includes today. */
enum class LedgerPeriod { ALL, TODAY, LAST_7_DAYS, THIS_MONTH, THIS_YEAR }

/** Epoch milliseconds, with an inclusive start and exclusive end. */
data class LedgerDateRange(val startInclusive: Long, val endExclusive: Long) {
    init {
        require(startInclusive < endExclusive) { "日期范围的开始必须早于结束" }
    }
}

data class LedgerFilter(
    val type: Transaction.TxType? = null,
    val dateRange: LedgerDateRange? = null
)

/** Income and expense categories remain separate even if their category IDs coincide. */
data class LedgerCategorySummary(
    val categoryId: String,
    val type: Transaction.TxType,
    val amount: BigDecimal,
    val transactionCount: Int
)

/** All totals and categories describe exactly [transactions], never a second query. */
data class LedgerSnapshot(
    val filter: LedgerFilter,
    val transactions: List<Transaction>,
    val income: BigDecimal,
    val expense: BigDecimal,
    /** Income minus expense of the selected records, NOT an account/wallet balance. */
    val net: BigDecimal,
    val transactionCount: Int,
    val categories: List<LedgerCategorySummary>
)
