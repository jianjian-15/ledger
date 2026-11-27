package app.ledger.packages.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * 待确认交易实体 - 从外部源捕获但尚未经过用户确认的交易
 */
@Entity(tableName = "pending_transactions")
data class PendingTransaction(
    @PrimaryKey @JvmField val id: String = UUID.randomUUID().toString(),
    
    @ColumnInfo(name = "raw_data")
    val rawData: String,
    
    @ColumnInfo(name = "extracted_amount")
    val extractedAmount: String,
    
    @ColumnInfo(name = "extracted_date")
    val extractedDate: Long,
    
    @ColumnInfo(name = "extracted_description")
    val extractedDescription: String,
    
    @ColumnInfo(name = "suggested_category_id")
    val suggestedCategoryId: String,
    
    @ColumnInfo(name = "suggested_wallet_id")
    val suggestedWalletId: String,
    
    @ColumnInfo(name = "confidence_score")
    val confidenceScore: Float,
    
    @ColumnInfo(name = "captured_time")
    val capturedTime: Long = System.currentTimeMillis(),
    
    @ColumnInfo(name = "is_starred")
    val isStarred: Boolean = false,
    
    @ColumnInfo(name = "has_link")
    val hasLink: Boolean = false
)