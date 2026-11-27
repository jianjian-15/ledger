package app.ledger.packages.storage.lib.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.ledger.packages.model.Wallet
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE is_default = 1")
    suspend fun getDefaultWallet(): Wallet?

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getWalletById(id: String): Wallet?

    @Query("SELECT * FROM wallets ORDER BY sorting_order IS NOT NULL, sorting_order, name")
    fun getAllWallets(): Flow<List<Wallet>>

    @Query("UPDATE wallets SET balance = balance + :delta WHERE id = :id")
    suspend fun adjustBalance(id: String, delta: Double): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: Wallet): Long

    @Update
    suspend fun update(wallet: Wallet)

    @Delete
    suspend fun delete(wallet: Wallet)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE wallets SET is_default = 0 WHERE id != :excludeId")
    suspend fun clearDefaultWallet(excludeId: String)

    @Query("UPDATE wallets SET sorting_order = :order WHERE id = :id")
    suspend fun updateSortingOrder(id: String, order: Int)

    @Query("UPDATE wallets SET balance = :balance WHERE id = :id")
    suspend fun updateBalance(id: String, balance: Double)

    @Query("UPDATE wallets SET is_default = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setDefaultWallet(id: String)
}