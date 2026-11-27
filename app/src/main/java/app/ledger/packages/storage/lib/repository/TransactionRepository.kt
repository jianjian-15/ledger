package app.ledger.packages.storage.lib.repository

import androidx.room.withTransaction
import app.ledger.packages.storage.lib.AutoBookingDatabase
import app.ledger.packages.model.CategoryTotal
import app.ledger.packages.model.MonthlySummary
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Transaction.TxType
import app.ledger.packages.contracts.TransactionRepository

class TransactionRepositoryImpl(private val database: AutoBookingDatabase) : TransactionRepository {
    private val transactionDao = database.transactionDao()
    private val writer = TransactionWriter(database)
    override fun getAllTransactions() = transactionDao.getAllTransactions()
    
    override suspend fun getRecentTransactions(limit: Int): List<Transaction> = 
        transactionDao.getRecentTransactions(limit)
    
    override suspend fun getTransactionById(id: String): Transaction? = transactionDao.getTransactionById(id)
    
    override suspend fun getTransactionsByType(type: TxType): List<Transaction> = 
        transactionDao.getTransactionsByType(type)
    
    override suspend fun getTransactionsByCategory(categoryId: String): List<Transaction> = 
        transactionDao.getTransactionsByCategory(categoryId)
    
    override suspend fun getTransactionsByWallet(walletId: String): List<Transaction> = 
        transactionDao.getTransactionsByWallet(walletId)
    
    override suspend fun getTransactionsByDateRange(startTimestamp: Long, endTimestamp: Long): List<Transaction> = 
        transactionDao.getTransactionsByDateRange(startTimestamp, endTimestamp)
    
    override suspend fun insert(transaction: Transaction): Long = database.withTransaction {
        writer.insert(transaction)
    }

    override suspend fun update(transaction: Transaction) = database.withTransaction {
        val original = requireNotNull(transactionDao.getTransactionById(transaction.id)) { "交易不存在" }
        writer.validate(transaction)
        writer.adjust(original, -1)
        transactionDao.update(transaction)
        writer.adjust(transaction, 1)
    }

    override suspend fun delete(transaction: Transaction) = deleteById(transaction.id)

    override suspend fun deleteById(id: String) = database.withTransaction {
        val original = transactionDao.getTransactionById(id)
        if (original != null) {
            writer.adjust(original, -1)
            transactionDao.deleteById(id)
        }
    }

    override suspend fun deleteOldTransactions(cutoffTimestamp: Long) = database.withTransaction {
        transactionDao.getOldTransactions(cutoffTimestamp).forEach { writer.adjust(it, -1) }
        transactionDao.deleteOldTransactions(cutoffTimestamp)
    }
    
    override suspend fun getUnverifiedTransactions(): List<Transaction> = 
        transactionDao.getUnverifiedTransactions()
    
    override suspend fun countTransactions(): Long = transactionDao.countTransactions()
    
    override suspend fun getCategoryTotals(
        type: TxType, 
        startDate: Long, 
        endDate: Long
    ): List<CategoryTotal> = 
        transactionDao.getCategoryTotals(type, startDate, endDate)
    
    override suspend fun getMonthlySummary(): List<MonthlySummary> = 
        transactionDao.getMonthlySummary()
}
