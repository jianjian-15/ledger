package app.ledger.packages.model

/** Room query projections, not persisted tables. */
data class CategoryTotal(val categoryId: String, val totalAmount: Double)

data class MonthlySummary(val month: String, val income: Double, val expense: Double)
