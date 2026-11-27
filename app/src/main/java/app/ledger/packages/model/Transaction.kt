package app.ledger.packages.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * 交易实体 - 记录用户金钱收支的基本单元
 */
@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey @JvmField val id: String = UUID.randomUUID().toString(),
    
    @ColumnInfo(name = "amount")
    val amount: Double,
    
    @ColumnInfo(name = "type")
    val type: TxType,
    
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    
    @ColumnInfo(name = "wallet_id")
    val walletId: String,
    
    @ColumnInfo(name = "description")
    val description: String,
    
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
    
    @ColumnInfo(name = "raw_source")
    val rawSource: String,
    
    @ColumnInfo(name = "confidence_score")
    val confidenceScore: Float,
    
    @ColumnInfo(name = "is_auto_classified")
    val isAutoClassified: Boolean,
    
    @ColumnInfo(name = "is_verified")
    val isVerified: Boolean,
    
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
) {
    enum class TxType {
        INCOME,
        EXPENSE
    }
}