package app.ledger.packages.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * 类别实体 - 交易分类的层级结构
 */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey @JvmField val id: String = UUID.randomUUID().toString(),
    
    @ColumnInfo(name = "name")
    val name: String,
    
    @ColumnInfo(name = "type")
    val type: CategoryType,
    
    @ColumnInfo(name = "parent_category_id")
    val parentCategoryId: String?,
    
    @ColumnInfo(name = "icon")
    val icon: String,
    
    @ColumnInfo(name = "color")
    val color: String,
    
    @ColumnInfo(name = "sorting_order")
    val sortingOrder: Int = 0,
    
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    
    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean = true
)

/**
 * 类别类型 - 区分收入和支出类别
 */
enum class CategoryType {
    INCOME,
    EXPENSE
}