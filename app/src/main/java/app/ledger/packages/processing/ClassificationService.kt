package app.ledger.packages.processing

import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.model.ClassifiedTransaction
import app.ledger.packages.model.PendingTransaction

/**
 * 分类服务接口
 * 定义分类服务的核心能力
 */
interface ClassificationService {
    /**
     * 对挂起交易进行分类
     */
    suspend fun classify(pendingTransaction: PendingTransaction): ClassifiedTransaction
    
    /**
     * 获取所有可用规则
     */
    suspend fun getAllRules(): List<ClassificationRule>
    
    /**
     * 获取启用中的规则
     */
    suspend fun getActiveRules(): List<ClassificationRule>
    
    /**
     * 评估规则匹配强度
     */
    fun evaluateMatch(rule: ClassificationRule, text: String, amount: Double): Double
    
    /**
     * 检查两个字符串是否完全相同
     */
    fun isIdentical(text1: String, text2: String): Boolean
}