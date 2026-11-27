package app.ledger.packages.contracts

import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.CategoryTotal
import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.MonthlySummary
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Wallet
import kotlinx.coroutines.flow.Flow

/**
 * 分类规则仓库接口
 * 定义分类规则的数据操作
 */
interface ClassificationRuleRepository {
    /**
     * 获取所有规则
     */
    suspend fun getAllRules(): List<ClassificationRule>
    
    /**
     * 获取启用的规则
     */
    suspend fun getEnabledRules(): List<ClassificationRule>
    
    /**
     * 获取单条规则
     */
    suspend fun getRuleById(id: String): ClassificationRule?
    
    /**
     * 获取匹配规则
     */
    suspend fun findMatchingRule(pattern: String): List<ClassificationRule>
    
    /**
     * 保存规则
     */
    suspend fun insert(rule: ClassificationRule): Long
    
    /**
     * 更新规则
     */
    suspend fun update(rule: ClassificationRule)
    
    /**
     * 删除规则
     */
    suspend fun delete(rule: ClassificationRule)
    
    /**
     * 删除规则
     */
    suspend fun deleteById(id: String)
    
    /**
     * 统计规则数量
     */
    suspend fun countRules(): Long
    suspend fun disableAllRules()
    suspend fun enableAllRules()
    suspend fun insertAll(vararg rules: ClassificationRule)
    suspend fun deleteAll()
}

/**
 * 待确认交易仓库接口
 * 定义待确认交易的数据操作
 */
interface PendingTransactionRepository {
    /**
     * 获取所有待确认交易
     */
    suspend fun getAllPendingTransactions(): List<PendingTransaction>
    
    /**
     * 获取最近的待确认交易
     */
    suspend fun getRecentPendingTransactions(limit: Int = 20): List<PendingTransaction>
    fun observePendingTransactions(): Flow<List<PendingTransaction>>

    /** Saves once for identical raw data, including concurrent/restarted capture. */
    suspend fun captureIfAbsent(pendingTransaction: PendingTransaction): PendingTransaction

    /** Inserts the transaction and updates its wallet before deleting pending, atomically.
     * false means already confirmed/missing; exceptions leave pending and balances unchanged.
     */
    suspend fun confirmPendingTransaction(pendingId: String, transaction: Transaction, expected: PendingTransaction? = null): Boolean

    /** Atomically remembers rejection and deletes pending; does not touch balances. */
    suspend fun rejectPendingTransaction(pendingId: String)
    suspend fun deleteOldPendingTransactions(cutoffTimestamp: Long)
    suspend fun countPendingTransactions(): Long
    
    /**
     * 获取单个待确认交易
     */
    suspend fun getPendingTransactionById(id: String): PendingTransaction?
    
    /**
     * 保存待确认交易
     */
    suspend fun insert(promptTransaction: PendingTransaction): Long
    
    /**
     * 更新待确认交易
     */
    suspend fun update(promptTransaction: PendingTransaction)
    
    /**
     * 删除待确认交易
     */
    suspend fun delete(promptTransaction: PendingTransaction)
    
    /**
     * 删除单个待确认交易
     */
    suspend fun deleteById(id: String)
    
    /**
     * 清空所有待确认交易
     */
    suspend fun deleteAll()
}

/**
 * 类别仓库接口
 * 定义类别的数据操作
 */
interface CategoryRepository {
    /**
     * 获取所有类别
     */
    fun getAllCategories(): Flow<List<Category>>
    fun getCategoriesByType(type: CategoryType): Flow<List<Category>>
    suspend fun getDefaultCategories(): List<Category>
    suspend fun updateSortingOrder(id: String, order: Int)
    
    /**
     * 获取顶级类别
     */
    fun getTopLevelCategories(): Flow<List<Category>>
    
    /**
     * 获取单个类别
     */
    suspend fun getCategoryById(id: String): app.ledger.packages.model.Category?
    
    /**
     * 获取子类别
     */
    suspend fun getChildCategories(parentId: String): List<app.ledger.packages.model.Category>
    
    /**
     * 保存类别
     */
    suspend fun insert(category: app.ledger.packages.model.Category): Long
    
    /**
     * 更新类别
     */
    suspend fun update(category: app.ledger.packages.model.Category)
    
    /**
     * 删除类别
     */
    suspend fun delete(category: app.ledger.packages.model.Category)
    
    /**
     * 删除类别
     */
    suspend fun deleteById(id: String)
}

/**
 * 钱包仓库接口
 * 定义钱包的数据操作
 */
interface WalletRepository {
    /**
     * 获取所有钱包
     */
    fun getAllWallets(): Flow<List<Wallet>>
    suspend fun getDefaultWalletId(): String?
    suspend fun setDefaultWallet(id: String)
    suspend fun updateSortingOrder(id: String, order: Int)
    suspend fun updateBalance(id: String, balance: Double)
    
    /**
     * 获取单个钱包
     */
    suspend fun getWalletById(id: String): app.ledger.packages.model.Wallet?
    
    /**
     * 保存钱包
     */
    suspend fun insert(wallet: app.ledger.packages.model.Wallet): Long
    
    /**
     * 更新钱包
     */
    suspend fun update(wallet: app.ledger.packages.model.Wallet)
    
    /**
     * 删除钱包
     */
    suspend fun delete(wallet: app.ledger.packages.model.Wallet)
    
    /**
     * 删除钱包
     */
    suspend fun deleteById(id: String)
    
    /**
     * 获取默认钱包
     */
    suspend fun getDefaultWallet(): app.ledger.packages.model.Wallet?
}

/** All writes keep Wallet.balance consistent in the same Room transaction. */
interface TransactionRepository {
    fun getAllTransactions(): Flow<List<Transaction>>
    suspend fun getRecentTransactions(limit: Int = 50): List<Transaction>
    suspend fun getTransactionById(id: String): Transaction?
    suspend fun getTransactionsByType(type: Transaction.TxType): List<Transaction>
    suspend fun getTransactionsByCategory(categoryId: String): List<Transaction>
    suspend fun getTransactionsByWallet(walletId: String): List<Transaction>
    suspend fun getTransactionsByDateRange(startTimestamp: Long, endTimestamp: Long): List<Transaction>
    suspend fun insert(transaction: Transaction): Long
    suspend fun update(transaction: Transaction)
    suspend fun delete(transaction: Transaction)
    suspend fun deleteById(id: String)
    suspend fun deleteOldTransactions(cutoffTimestamp: Long)
    suspend fun getUnverifiedTransactions(): List<Transaction>
    suspend fun countTransactions(): Long
    suspend fun getCategoryTotals(type: Transaction.TxType, startDate: Long, endDate: Long): List<CategoryTotal>
    suspend fun getMonthlySummary(): List<MonthlySummary>
}
