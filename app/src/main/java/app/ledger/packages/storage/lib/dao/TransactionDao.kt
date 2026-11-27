package app.ledger.packages.storage.lib.dao

import androidx.room.*
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.CategoryTotal
import app.ledger.packages.model.MonthlySummary
import kotlinx.coroutines.flow.Flow

/**
 * 交易DAO - 管理交易数据的持久化操作
 */
@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id")
    fun getAllTransactions(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE raw_source = :rawSource LIMIT 1")
    suspend fun getTransactionByRawSource(rawSource: String): Transaction?

    @Query("SELECT COUNT(*) FROM transactions WHERE wallet_id = :walletId")
    suspend fun countByWallet(walletId: String): Long

    @Query("SELECT COUNT(*) FROM transactions WHERE category_id = :categoryId")
    suspend fun countByCategory(categoryId: String): Long

    @Query("SELECT * FROM transactions WHERE timestamp < :cutoffTimestamp")
    suspend fun getOldTransactions(cutoffTimestamp: Long): List<Transaction>
    
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentTransactions(limit: Int = 50): List<Transaction>
    
    @Query("SELECT * FROM transactions WHERE type = :type ORDER BY timestamp DESC")
    suspend fun getTransactionsByType(type: Transaction.TxType): List<Transaction>
    
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: String): Transaction?
    
    @Query("SELECT * FROM transactions WHERE category_id = :categoryId ORDER BY timestamp DESC")
    suspend fun getTransactionsByCategory(categoryId: String): List<Transaction>
    
    @Query("SELECT * FROM transactions WHERE wallet_id = :walletId ORDER BY timestamp DESC")
    suspend fun getTransactionsByWallet(walletId: String): List<Transaction>
    
    @Query("SELECT * FROM transactions WHERE timestamp >= :startTimestamp AND timestamp <= :endTimestamp")
    suspend fun getTransactionsByDateRange(startTimestamp: Long, endTimestamp: Long): List<Transaction>
    
    @Query("SELECT * FROM transactions WHERE is_verified = 0 ORDER BY timestamp DESC")
    suspend fun getUnverifiedTransactions(): List<Transaction>
    
    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countTransactions(): Long
    
    @Query("""
        SELECT category_id AS categoryId, SUM(amount) as totalAmount 
        FROM transactions 
        WHERE type = :type AND timestamp >= :startTimestamp AND timestamp <= :endTimestamp
        GROUP BY category_id
        ORDER BY totalAmount DESC
    """)
    suspend fun getCategoryTotals(type: Transaction.TxType, startTimestamp: Long, endTimestamp: Long): List<CategoryTotal>
    
    @Query("""
        SELECT strftime('%Y-%m', timestamp / 1000, 'unixepoch') as month,
               SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END) as income,
               SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END) as expense
        FROM transactions 
        GROUP BY month
        ORDER BY month DESC
        LIMIT 12
    """)
    suspend fun getMonthlySummary(): List<MonthlySummary>
    
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: Transaction): Long
    
    @Update
    suspend fun update(transaction: Transaction)
    
    @Delete
    suspend fun delete(transaction: Transaction)
    
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)
    
    @Query("DELETE FROM transactions WHERE timestamp < :cutoffTimestamp")
    suspend fun deleteOldTransactions(cutoffTimestamp: Long)
    
    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}