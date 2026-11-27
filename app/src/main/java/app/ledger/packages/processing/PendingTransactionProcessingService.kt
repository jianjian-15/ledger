package app.ledger.packages.processing

import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.ClassifiedTransaction
import app.ledger.packages.model.ClassificationRuleWithScore
import app.ledger.packages.model.MatchDetails
import app.ledger.packages.contracts.ClassificationRuleRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository

/**
 * 待确认交易处理服务
 * 管理待确认交易从捕获到确认/转化的完整流程
 */
interface PendingTransactionProcessingService {
    
    /**
     * 捕获新的待确认交易
     */
    suspend fun capturePendingTransaction(rawData: String): PendingTransaction
    
    /**
     * 对最近的待确认交易进行分类
     */
    suspend fun classifyRawPendingTransactions(): List<PendingTransaction>
    
    /**
     * 确认待确认交易并提出式
     */
    suspend fun confirmPendingTransaction(
        pendingId: String,
        categoryId: String,
        walletId: String,
        amount: Double? = null,
        description: String? = null,
        expected: PendingTransaction? = null
    ): Boolean
    
    /**
     * 拒绝待确认交易
     */
    suspend fun rejectPendingTransaction(pendingId: String)
    
    /**
     * 获取待确认交易历史（用于模型训练）
     */
    suspend fun getRecentPendingTransactions(limit: Int = 20): List<PendingTransaction>
    
    /**
     * 从待确认交易转化为正式交易
     */
    suspend fun convertToTransaction(
        pendingId: String,
        categoryId: String,
        walletId: String
    ): Boolean
    
    /**
     * 批量导入待确认交易（用于无任务 4.02 整合）
     */
    suspend fun batchImportPendingTransactions(rawData: List<RawTransactionData>): List<PendingTransaction>
    
    /**
     * 清理过时的待确认交易
     */
    suspend fun cleanupOldPendingTransactions(maxAgeDays: Int = 1)
}

/**
 * 原始交易数据
 */
data class RawTransactionData(
    val amount: String,
    val timestamp: Long,
    val description: String,
    val rawData: String = ""
)