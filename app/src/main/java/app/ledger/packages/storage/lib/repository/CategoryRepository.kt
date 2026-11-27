package app.ledger.packages.storage.lib.repository

import androidx.room.withTransaction
import app.ledger.packages.storage.lib.AutoBookingDatabase
import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import app.ledger.packages.contracts.CategoryRepository

class CategoryRepositoryImpl(private val database: AutoBookingDatabase) : CategoryRepository {
    private val categoryDao = database.categoryDao()
    override fun getAllCategories() = categoryDao.getAllCategories()
    override fun getTopLevelCategories() = categoryDao.getTopLevelCategories()
    override fun getCategoriesByType(type: CategoryType) = categoryDao.getCategoriesByType(type)
    override suspend fun getCategoryById(id: String) = categoryDao.getCategoryById(id)
    override suspend fun getChildCategories(parentId: String) = categoryDao.getChildCategories(parentId)
    override suspend fun insert(category: Category): Long = database.withTransaction {
        require(categoryDao.getCategoryById(category.id) == null) { "分类已存在" }
        validateHierarchy(category)
        categoryDao.insert(category)
    }
    override suspend fun update(category: Category) = database.withTransaction {
        val old = requireNotNull(categoryDao.getCategoryById(category.id)) { "分类不存在" }
        require(old.type == category.type || database.transactionDao().countByCategory(category.id) == 0L) { "已有交易的分类不能更改收支类型" }
        require(!old.isDefault || category.isDefault) { "默认分类不能取消默认标记" }
        require(categoryDao.getChildCategories(category.id).all { it.type == category.type }) { "子分类收支类型必须与父分类相同" }
        validateHierarchy(category)
        categoryDao.update(category)
    }
    override suspend fun delete(category: Category) = deleteById(category.id)
    override suspend fun deleteById(id: String) = database.withTransaction {
        require(categoryDao.getCategoryById(id)?.isDefault != true) { "默认分类不能删除" }
        require(database.transactionDao().countByCategory(id) == 0L) { "此分类已有交易，不能删除" }
        require(categoryDao.getChildCategories(id).isEmpty()) { "请先处理子分类" }
        categoryDao.deleteById(id)
    }
    private suspend fun validateHierarchy(category: Category) {
        require(category.name.isNotBlank()) { "分类名称不能为空" }
        val visited = mutableSetOf(category.id)
        var parentId = category.parentCategoryId
        while (parentId != null) {
            require(visited.add(parentId)) { "分类不能自引用或形成循环" }
            val parent = requireNotNull(categoryDao.getCategoryById(parentId)) { "父分类不存在" }
            require(parent.type == category.type) { "父子分类收支类型必须相同" }
            parentId = parent.parentCategoryId
        }
    }
    override suspend fun getDefaultCategories() = categoryDao.getDefaultCategories()
    override suspend fun updateSortingOrder(id: String, order: Int) = categoryDao.updateSortingOrder(id, order)
}