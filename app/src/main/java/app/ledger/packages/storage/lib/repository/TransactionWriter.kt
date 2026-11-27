package app.ledger.packages.storage.lib.repository

import app.ledger.packages.storage.lib.AutoBookingDatabase
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Money

/** Internal operations: caller MUST hold database.withTransaction. */
internal class TransactionWriter(private val database: AutoBookingDatabase) {
    suspend fun insert(transaction: Transaction): Long {
        validate(transaction)
        val rowId = database.transactionDao().insert(transaction)
        adjust(transaction, 1)
        return rowId
    }

    suspend fun validate(transaction: Transaction) {
        Money.requireAmount(transaction.amount)
        require(transaction.confidenceScore.isFinite() && transaction.confidenceScore in 0f..1f) { "无效置信度" }
        val category = requireNotNull(database.categoryDao().getCategoryById(transaction.categoryId)) { "分类不存在，请重新选择" }
        val expectedType = if (category.type == CategoryType.INCOME) Transaction.TxType.INCOME else Transaction.TxType.EXPENSE
        require(transaction.type == expectedType) { "交易类型与分类不一致" }
        requireNotNull(database.walletDao().getWalletById(transaction.walletId)) { "账户不存在，请重新选择" }
    }

    suspend fun adjust(transaction: Transaction, direction: Int) {
        val wallet = requireNotNull(database.walletDao().getWalletById(transaction.walletId)) { "账户不存在" }
        require(wallet.balance.isFinite()) { "账户余额无效" }
        val sign = if (transaction.type == Transaction.TxType.INCOME) direction else -direction
        val updated = java.math.BigDecimal.valueOf(wallet.balance)
            .add(java.math.BigDecimal.valueOf(transaction.amount).multiply(java.math.BigDecimal.valueOf(sign.toLong())))
            .toDouble()
        require(updated.isFinite()) { "账户余额超出范围" }
        // The Room write transaction serializes read/modify/write, also across repository instances.
        database.walletDao().updateBalance(transaction.walletId, updated)
    }
}
