package app.ledger.packages.processing.tests

import app.ledger.packages.processing.TransactionTextParser
import app.ledger.packages.processing.RuleMatcher
import app.ledger.packages.model.Money
import app.ledger.packages.model.Transaction
import org.junit.Assert.*
import org.junit.Test

class TransactionTextParserTest {
    @Test fun parsesMultilineAmountWithoutDateOrOrderConcatenation() {
        val raw = "交易详情\n支付金额\n￥58.00\n交易时间\n2026-11-25 12:34:56\n订单号\n202611251234567890"
        val result = requireNotNull(TransactionTextParser.parse(raw))
        assertEquals("58", result.amount)
        assertNotNull(result.date)
        assertEquals(raw, result.description)
    }

    @Test fun ignoresBalanceAndShortOrderNumber() {
        val result = TransactionTextParser.parse("支付成功\n-58.00\n账户余额\n￥942.00\n订单号\n12345678")
        assertEquals("58", result?.amount)
        assertEquals(Transaction.TxType.EXPENSE, result?.type)
    }

    @Test fun rejectsMultipleAmounts() {
        assertNull(TransactionTextParser.parse("交易详情\n支付金额\n￥58.00\n付款金额\n￥68.00"))
    }

    @Test fun rejectsDatesAndIdentifiersWithoutAmount() {
        assertNull(TransactionTextParser.parse("交易详情\n2026-11-25 12:34:56\n订单号\n12345678"))
        assertNull(TransactionTextParser.parse("金额\n2026-11-25\n12345"))
    }

    @Test fun parsesThousandsAndIncome() {
        val parsed = TransactionTextParser.parse("收款成功\n收款金额\n1,234.56元")
        assertEquals("1234.56", parsed?.amount)
        assertEquals(Transaction.TxType.INCOME, parsed?.type)
    }

    @Test fun rejectsInvalidPrecisionAndZero() {
        assertNull(TransactionTextParser.parse("支付金额 1.234元"))
        assertNull(TransactionTextParser.parse("支付金额 0元"))
        assertNull(TransactionTextParser.parse("支付金额 NaN"))
    }

    @Test fun moneyWriteBoundaryRejectsNegativeNonFiniteAndExtraDecimals() {
        listOf(-1.0, 0.0, Double.NaN, Double.POSITIVE_INFINITY, 1.001).forEach { value ->
            try { Money.requireAmount(value); fail("must reject $value") }
            catch (_: IllegalArgumentException) { }
        }
        assertEquals("12.34", Money.requireAmount(12.34).toPlainString())
    }
}
