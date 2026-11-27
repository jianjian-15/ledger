package app.ledger.packages.storage.lib.dao

import androidx.room.*
import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import kotlinx.coroutines.flow.Flow

/**
 * 类别DAO - 管理类别数据的持久化操作
 */
@Dao
interface CategoryDao {
    
    @Query("SELECT * FROM categories WHERE parent_category_id IS NULL ORDER BY sorting_order, name")
    fun getTopLevelCategories(): Flow<List<Category>>
    
    @Query("SELECT * FROM categories WHERE is_default = 1 ORDER BY sorting_order")
    suspend fun getDefaultCategories(): List<Category>
    
    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: String): Category?
    
    @Query("SELECT * FROM categories WHERE parent_category_id = :parentId ORDER BY sorting_order, name")
    suspend fun getChildCategories(parentId: String): List<Category>
    
    @Query("SELECT * FROM categories ORDER BY sorting_order, name")
    fun getAllCategories(): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY sorting_order, name")
    fun getCategoriesByType(type: CategoryType): Flow<List<Category>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: Category): Long
    
    @Update
    suspend fun update(category: Category)
    
    @Delete
    suspend fun delete(category: Category)
    
    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
    
    @Query("UPDATE categories SET sorting_order = :order WHERE id = :id")
    suspend fun updateSortingOrder(id: String, order: Int)
}