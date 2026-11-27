package app.ledger.packages.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * 支付账户实体 - 存储和管理用户资金账户类型
 */
@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey @JvmField val id: String = UUID.randomUUID().toString(),
    
    @ColumnInfo(name = "name")
    val name: String,
    
    @ColumnInfo(name = "type")
    val type: WalletType,
    
    @ColumnInfo(name = "icon")
    val icon: String,
    
    @ColumnInfo(name = "color")
    val color: String,
    
    @ColumnInfo(name = "balance")
    val balance: Double = 0.0,
    
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    
    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean = true,
    
    @ColumnInfo(name = "sorting_order")
    val sortingOrder: Int = 0,
    
    @ColumnInfo(name = "initial_balance")
    val initialBalance: Double = 0.0
) {
    enum class WalletType {
        PAYMENT_WALLET,  // 支付钱包
        BANK_ACCOUNT,    // 银行账户
        CASH,           // 现金账户
        VIRTUAL         // 虚拟账户
    }
}