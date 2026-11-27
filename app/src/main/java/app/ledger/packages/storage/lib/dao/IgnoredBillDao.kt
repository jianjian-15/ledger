package app.ledger.packages.storage.lib.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.ledger.packages.model.IgnoredBill

@Dao
interface IgnoredBillDao {
    @Query("SELECT EXISTS(SELECT 1 FROM ignored_bills WHERE fingerprint = :fingerprint)")
    suspend fun contains(fingerprint: String): Boolean
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(bill: IgnoredBill)
}
