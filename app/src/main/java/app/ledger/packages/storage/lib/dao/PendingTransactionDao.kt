package app.ledger.packages.storage.lib.dao

import androidx.room.*
import app.ledger.packages.model.PendingTransaction
import kotlinx.coroutines.flow.Flow

/**
 * 待确认交易DAO - 管理待确认交易的持久化操作
 */
@Dao
interface PendingTransactionDao {
    
    @Query("SELECT * FROM pending_transactions ORDER BY captured_time DESC, id LIMIT :limit")
    suspend fun getRecentPendingTransactions(limit: Int = 20): List<PendingTransaction>

    @Query("SELECT * FROM pending_transactions ORDER BY captured_time DESC, id")
    suspend fun getAllPendingTransactions(): List<PendingTransaction>

    @Query("SELECT * FROM pending_transactions ORDER BY captured_time DESC, id")
    fun observePendingTransactions(): Flow<List<PendingTransaction>>

    @Query("SELECT * FROM pending_transactions WHERE raw_data = :rawData LIMIT 1")
    suspend fun getPendingTransactionByRawData(rawData: String): PendingTransaction?

    @Query("SELECT COUNT(*) FROM pending_transactions")
    suspend fun countPendingTransactions(): Long
    
    @Query("SELECT * FROM pending_transactions WHERE id = :id")
    suspend fun getPendingTransactionById(id: String): PendingTransaction?
    
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(pendingTransaction: PendingTransaction): Long
    
    @Update
    suspend fun update(pendingTransaction: PendingTransaction)
    
    @Delete
    suspend fun delete(pendingTransaction: PendingTransaction)
    
    @Query("DELETE FROM pending_transactions WHERE id = :id")
    suspend fun deleteById(id: String)
    
    @Query("DELETE FROM pending_transactions WHERE captured_time < :cutoffTimestamp")
    suspend fun deleteOldPendingTransactions(cutoffTimestamp: Long)
    
    @Query("DELETE FROM pending_transactions")
    suspend fun deleteAll()
}