package app.ledger.packages.storage.lib.repository

import androidx.room.withTransaction
import app.ledger.packages.model.BillFingerprint
import app.ledger.packages.model.IgnoredBill
import app.ledger.packages.storage.lib.AutoBookingDatabase
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.contracts.PendingTransactionRepository

class PendingTransactionRepositoryImpl(private val database: AutoBookingDatabase) : PendingTransactionRepository {
    private val pendingTransactionDao = database.pendingTransactionDao()
    private val transactionDao = database.transactionDao()
    private val writer = TransactionWriter(database)
    private val ignoredBillDao = database.ignoredBillDao()

    override fun observePendingTransactions() = pendingTransactionDao.observePendingTransactions()

    override suspend fun captureIfAbsent(pendingTransaction: PendingTransaction): PendingTransaction = database.withTransaction {
        require(!ignoredBillDao.contains(BillFingerprint.of(pendingTransaction.rawData))) { "此账单已选择不记账" }
        val existing = pendingTransactionDao.getPendingTransactionByRawData(pendingTransaction.rawData)
        if (existing != null) return@withTransaction existing
        require(transactionDao.getTransactionByRawSource(pendingTransaction.rawData) == null) { "此账单已入账" }
        pendingTransactionDao.insert(pendingTransaction)
        pendingTransaction
    }

    override suspend fun confirmPendingTransaction(pendingId: String, transaction: Transaction, expected: PendingTransaction?): Boolean = database.withTransaction {
        val pending = pendingTransactionDao.getPendingTransactionById(pendingId)
            ?: return@withTransaction false
        require(expected == null || expected == pending) { "账单已更新，请重新核对" }
        // Never overwrite a formal transaction on duplicate primary key. ABORT rolls everything back.
        require(transaction.rawSource == pending.rawData) { "交易来源与待确认记录不一致" }
        require(transactionDao.getTransactionByRawSource(pending.rawData) == null) { "此账单已入账，请核对" }
        writer.insert(transaction)
        // Only reached after successful insert and balance update, still within the Room transaction.
        pendingTransactionDao.deleteById(pendingId)
        true
    }
    override suspend fun rejectPendingTransaction(pendingId: String) = database.withTransaction {
        val pending = pendingTransactionDao.getPendingTransactionById(pendingId) ?: return@withTransaction
        ignoredBillDao.insert(IgnoredBill(BillFingerprint.of(pending.rawData), System.currentTimeMillis()))
        pendingTransactionDao.deleteById(pendingId)
    }

    override suspend fun getAllPendingTransactions(): List<PendingTransaction> = 
        pendingTransactionDao.getAllPendingTransactions()
    
    override suspend fun getRecentPendingTransactions(limit: Int): List<PendingTransaction> = 
        pendingTransactionDao.getRecentPendingTransactions(limit)
    
    override suspend fun getPendingTransactionById(id: String): PendingTransaction? = 
        pendingTransactionDao.getPendingTransactionById(id)
    
    override suspend fun insert(pendingTransaction: PendingTransaction): Long = 
        pendingTransactionDao.insert(pendingTransaction)
    
    override suspend fun update(pendingTransaction: PendingTransaction) = 
        pendingTransactionDao.update(pendingTransaction)
    
    override suspend fun delete(pendingTransaction: PendingTransaction) = 
        pendingTransactionDao.delete(pendingTransaction)
    
    override suspend fun deleteById(id: String) = 
        pendingTransactionDao.deleteById(id)
    
    override suspend fun deleteAll() = 
        pendingTransactionDao.deleteAll()
    
    override suspend fun deleteOldPendingTransactions(cutoffTimestamp: Long) = 
        pendingTransactionDao.deleteOldPendingTransactions(cutoffTimestamp)
    
    override suspend fun countPendingTransactions(): Long = 
        pendingTransactionDao.countPendingTransactions()
}
