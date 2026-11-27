package app.ledger.packages.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * 分类规则实体 - 用于自动匹配和分类交易的规则引擎
 */
@Entity(tableName = "classification_rules")
data class ClassificationRule(
    @PrimaryKey @JvmField val id: String = UUID.randomUUID().toString(),
    
    @ColumnInfo(name = "pattern")
    val pattern: String,
    
    @ColumnInfo(name = "pattern_type")
    val patternType: RulePattern,
    
    @ColumnInfo(name = "target_category_id")
    val targetCategoryId: String,
    
    @ColumnInfo(name = "target_wallet_ids")
    val targetWalletIds: String,  // 存储为逗号分隔的UUID列表
    
    @ColumnInfo(name = "priority")
    val priority: Int = 0,
    
    @ColumnInfo(name = "enabled")
    val enabled: Boolean = true,
    
    @ColumnInfo(name = "description")
    val description: String,
    
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    
    @ColumnInfo(name = "last_updated")
    val lastUpdated: Long = System.currentTimeMillis(),
    
    @ColumnInfo(name = "match_count")
    val matchCount: Int = 0,
    
    @ColumnInfo(name = "accuracy")
    val accuracy: Float = 0.0f
) {
    enum class RulePattern {
        CONTAINS,    // 包含关键词
        EXACT,       // 精确匹配
        REGEX,       // 正则表达式
        RANGE,       // 金额范围
        WEIGHTS,     // 权重加权
        SEMANTIC     // 语义分析 (预留)
    }
}