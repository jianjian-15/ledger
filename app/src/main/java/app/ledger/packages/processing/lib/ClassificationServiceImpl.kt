package app.ledger.packages.processing.lib

import app.ledger.packages.processing.ClassificationService
import app.ledger.packages.processing.PendingTransactionProcessingService
import app.ledger.packages.processing.TransactionTextParser
import app.ledger.packages.processing.RuleMatcher
import app.ledger.packages.model.Money
import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.CategoryType
import kotlinx.coroutines.flow.first
import app.ledger.packages.model.ClassifiedTransaction
import app.ledger.packages.model.ClassificationRuleWithScore
import app.ledger.packages.model.MatchDetails
import app.ledger.packages.contracts.ClassificationRuleRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.model.PendingTransaction

/**
 * 智能分类服务实现
 * 实现交易分类的核心业务逻辑
 */
class ClassificationServiceImpl(
    private val ruleRepository: ClassificationRuleRepository,
    private val pendingTxRepository: PendingTransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val walletRepository: WalletRepository
) : ClassificationService {
    
    override suspend fun classify(pendingTransaction: PendingTransaction): ClassifiedTransaction {
        // 1. 获取所有启用的规则
        val activeRules = ruleRepository.getEnabledRules()
        
        // 2. 按优先级排序规则
        val sortedRules = activeRules.sortedBy { it.priority }
        
        // 3. 评估每个规则
        var bestMatch: ClassificationRuleWithScore? = null
        
        for (rule in sortedRules) {
            val matchScore = evaluateMatch(rule, pendingTransaction.extractedDescription, 
                parseAmount(pendingTransaction.extractedAmount))
            
            val targetCategory = categoryRepository.getCategoryById(rule.targetCategoryId)
            val detectedType = TransactionTextParser.inferType(pendingTransaction.rawData)
            val compatible = targetCategory != null && (detectedType == null || targetCategory.type.name == detectedType.name)
            if (matchScore > 0 && compatible) {
                val matchDetails = createMatchDetails(rule, pendingTransaction.extractedDescription,
                    matchScore)
                
                bestMatch = ClassificationRuleWithScore(
                    rule = rule,
                    matchScore = matchScore,
                    matchedPattern = rule.pattern,
                    matchDetails = matchDetails
                )
                
                // Lower numeric priority wins; later weaker rules must not overwrite it.
                break
            }
        }
        
        // 4. 返回结果
        if (bestMatch != null) {
            // 检查是否需要转换类别
            val categoryId = bestMatch.rule.targetCategoryId
            
            // 获取建议的钱包
            val suggestedWalletIds = parseWalletIds(bestMatch.rule.targetWalletIds).filter {
                walletRepository.getWalletById(it) != null
            }
            
            return ClassifiedTransaction(
                pendingTransactionId = pendingTransaction.id,
                suggestedCategoryId = categoryId,
                suggestedWalletIds = suggestedWalletIds,
                confidenceScore = bestMatch.matchScore,
                matchedRuleId = bestMatch.rule.id,
                matchDetails = bestMatch.matchDetails
            )
        }
        
        // 没有匹配到规则，返回兜底结论
        return ClassifiedTransaction(
            pendingTransactionId = pendingTransaction.id,
            suggestedCategoryId = fallbackCategory(pendingTransaction),
            suggestedWalletIds = walletRepository.getDefaultWallet()?.let { listOf(it.id) } ?: emptyList(),
            confidenceScore = 0.0,
            matchedRuleId = null,
            matchDetails = null
        )
    }

    override suspend fun getAllRules(): List<ClassificationRule> {
        return ruleRepository.getAllRules()
    }

    override suspend fun getActiveRules(): List<ClassificationRule> {
        return ruleRepository.getEnabledRules()
    }

    override fun evaluateMatch(rule: ClassificationRule, text: String, amount: Double): Double {
        return RuleMatcher.evaluate(rule, text, amount)
    }

    override fun isIdentical(text1: String, text2: String): Boolean {
        return text1.trim() == text2.trim()
    }

    // 信息提取和辅助函数
    private fun parseAmount(text: String): Double =
        text.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: Double.NaN

    private fun createMatchDetails(rule: ClassificationRule, text: String, score: Double): MatchDetails {
        return MatchDetails(
            matchedText = rule.pattern,
            amountRangeMatch = rule.patternType == ClassificationRule.RulePattern.RANGE,
            timestampMatch = false, // 暂未实现
            patternType = rule.patternType,
            matchedKeywords = rule.pattern.split("\\s+".toRegex()).filter { it.isNotEmpty() }
        )
    }

    // 钱包ID解析和类别ID查找
    private fun parseWalletIds(walletIdsStr: String): List<String> {
        return if (walletIdsStr.isNotBlank()) {
            walletIdsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        } else emptyList()
    }

    private suspend fun fallbackCategory(pending: PendingTransaction): String {
        val detected = TransactionTextParser.inferType(pending.rawData)
        return categoryRepository.getDefaultCategories().firstOrNull {
            detected == null || it.type.name == detected.name
        }?.id.orEmpty()
    }
}