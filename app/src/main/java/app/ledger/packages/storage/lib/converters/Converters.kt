package app.ledger.packages.storage.lib.converters

import androidx.room.TypeConverter
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Wallet
import java.util.UUID

/**
 * Room 数据库类型转换器
 * 用于将特殊类型转换为 Room 可存储的格式
 */
class Converters {
    
    @TypeConverter
    fun fromUuid(uuid: UUID): String {
        return uuid.toString()
    }
    
    @TypeConverter
    fun toUuid(string: String): UUID {
        return UUID.fromString(string)
    }
    
    @TypeConverter
    fun fromListUuid(list: List<UUID>): String {
        return list.joinToString(",")
    }
    
    @TypeConverter
    fun toListUuid(string: String): List<UUID> {
        return if (string.isNotBlank()) {
            string.split(",").map { UUID.fromString(it) }
        } else {
            emptyList()
        }
    }
    
    @TypeConverter
    fun fromStringToTxType(value: String): Transaction.TxType {
        return Transaction.TxType.valueOf(value)
    }
    
    @TypeConverter
    fun fromTxTypeToValue(model: Transaction.TxType): String {
        return model.name
    }
    
    @TypeConverter
    fun fromStringToWalletType(value: String): Wallet.WalletType {
        return Wallet.WalletType.valueOf(value)
    }
    
    @TypeConverter
    fun fromWalletTypeToValue(model: Wallet.WalletType): String {
        return model.name
    }
    
    @TypeConverter
    fun fromStringToCategoryType(value: String): CategoryType {
        return CategoryType.valueOf(value)
    }
    
    @TypeConverter
    fun fromCategoryTypeToValue(model: CategoryType): String {
        return model.name
    }
    
    @TypeConverter
    fun fromStringToRulePattern(value: String): ClassificationRule.RulePattern {
        return ClassificationRule.RulePattern.valueOf(value)
    }
    
    @TypeConverter
    fun fromRulePatternToValue(model: ClassificationRule.RulePattern): String {
        return model.name
    }
}