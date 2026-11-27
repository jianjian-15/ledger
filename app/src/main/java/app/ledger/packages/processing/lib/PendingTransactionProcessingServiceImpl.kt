package app.ledger.packages.processing.lib

import app.ledger.packages.processing.ClassificationService
import app.ledger.packages.processing.PendingTransactionProcessingService
import app.ledger.packages.processing.TransactionTextParser
import app.ledger.packages.processing.RawTransactionData
import app.ledger.packages.processing.RuleMatcher
import app.ledger.packages.model.Money
import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.ClassifiedTransaction
import app.ledger.packages.contracts.ClassificationRuleRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository
import java.util.UUID

/**
 * 待确认交易处理服务实现
 * 管理待确认交易从捕获到确认/转化的完整流程
 */
class PendingTransactionProcessingServiceImpl(
    private val ruleRepository: ClassificationRuleRepository,
    private val pendingTxRepository: PendingTransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val walletRepository: WalletRepository
) : PendingTransactionProcessingService {

    override suspend fun capturePendingTransaction(rawData: String): PendingTransaction {
        // 解析原始数据生成待确认交易
        val parsed = requireNotNull(TransactionTextParser.parse(rawData)) { "无法可靠识别唯一交易金额，请手动记账" }
        val amount = parsed.amount
        val date = parsed.date ?: System.currentTimeMillis()
        val description = parsed.description
        
        val pending = PendingTransaction(
            id = UUID.randomUUID().toString(),
            rawData = rawData,
            extractedAmount = amount,
            extractedDate = date,
            extractedDescription = description,
            suggestedCategoryId = "", // 等待分类
            suggestedWalletId = "",   // 等待分类
            confidenceScore = 0.0f
        )
        
        return pendingTxRepository.captureIfAbsent(pending)
    }

    override suspend fun classifyRawPendingTransactions(): List<PendingTransaction> {
        val classifier = ClassificationServiceImpl(ruleRepository, pendingTxRepository, categoryRepository, walletRepository)
        return pendingTxRepository.getAllPendingTransactions().map { pending ->
            val result = classifier.classify(pending)
            pending.copy(
                suggestedCategoryId = result.suggestedCategoryId,
                suggestedWalletId = result.suggestedWalletIds.firstOrNull().orEmpty(),
                confidenceScore = result.confidenceScore.toFloat()
            ).also { pendingTxRepository.update(it) }
        }
    }

    override suspend fun confirmPendingTransaction(
        pendingId: String,
        categoryId: String,
        walletId: String,
        amount: Double?,
        description: String?,
        expected: PendingTransaction?
    ): Boolean {
        val pending = pendingTxRepository.getPendingTransactionById(pendingId) ?: return false
        require(expected == null || expected == pending) { "账单已更新，请重新核对" }
        val category = requireNotNull(categoryRepository.getCategoryById(categoryId)) { "分类不存在" }
        val selectedType = if (category.type == app.ledger.packages.model.CategoryType.INCOME) Transaction.TxType.INCOME else Transaction.TxType.EXPENSE
        val detectedType = TransactionTextParser.inferType(pending.rawData)
        require(detectedType == null || detectedType == selectedType) { "账单收支类型与所选分类不一致" }
        val validAmount = if (amount == null) Money.requireAmount(pending.extractedAmount) else Money.requireAmount(amount)
        
        val transaction = Transaction(
            id = UUID.randomUUID().toString(),
            amount = validAmount.toDouble(),
            type = selectedType,
            categoryId = categoryId,
            walletId = walletId,
            description = description?.trim() ?: pending.extractedDescription,
            timestamp = pending.extractedDate,
            rawSource = pending.rawData,
            confidenceScore = pending.confidenceScore.coerceIn(0f, 1f),
            isAutoClassified = true,
            isVerified = true,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        
        return pendingTxRepository.confirmPendingTransaction(pendingId, transaction, expected ?: pending)
    }

    override suspend fun rejectPendingTransaction(pendingId: String) {
        pendingTxRepository.rejectPendingTransaction(pendingId)
    }

    override suspend fun getRecentPendingTransactions(limit: Int): List<PendingTransaction> {
        require(limit > 0) { "limit 必须大于零" }
        return pendingTxRepository.getRecentPendingTransactions(limit)
    }

    override suspend fun convertToTransaction(
        pendingId: String,
        categoryId: String,
        walletId: String
    ): Boolean {
        return confirmPendingTransaction(pendingId, categoryId, walletId)
    }

    override suspend fun batchImportPendingTransactions(rawData: List<RawTransactionData>): List<PendingTransaction> {
        return rawData.map { data ->
            val pending = PendingTransaction(
                id = UUID.randomUUID().toString(),
                rawData = data.rawData.ifBlank { "${data.timestamp}\n${data.description}\n金额 ${data.amount}" },
                extractedAmount = Money.requireAmount(data.amount).toPlainString(),
                extractedDate = data.timestamp,
                extractedDescription = data.description,
                suggestedCategoryId = "",
                suggestedWalletId = "",
                confidenceScore = 0.0f,
                isStarred = false,
                hasLink = false
            )
            pendingTxRepository.captureIfAbsent(pending)
        }
    }

    override suspend fun cleanupOldPendingTransactions(maxAgeDays: Int) {
        // User data is never silently removed by age. Explicit reject/delete remains available.
        require(maxAgeDays > 0) { "保留天数必须大于零" }
    }

}