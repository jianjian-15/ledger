package app.ledger.packages.model

import java.math.BigDecimal

/** Validation at the write boundary. No rounding hidden from the user. */
object Money {
    fun requireAmount(value: Double): BigDecimal {
        require(value.isFinite()) { "请输入有效金额" }
        return requireAmount(BigDecimal.valueOf(value))
    }

    fun requireAmount(value: String): BigDecimal {
        val decimal = value.trim().toBigDecimalOrNull()
            ?: throw IllegalArgumentException("请输入有效金额")
        return requireAmount(decimal)
    }

    private fun requireAmount(value: BigDecimal): BigDecimal {
        require(value.signum() > 0) { "金额必须大于零" }
        require(value.stripTrailingZeros().scale() <= 2) { "金额最多保留两位小数" }
        require(value.toDouble().isFinite()) { "金额超出范围" }
        return value
    }
}
