package app.ledger.packages.model

import app.ledger.packages.model.ClassificationRule

/**
 * 分类规则领域模型
 * 表示一个分类规则的完整信息，包括规则本身和匹配结果
 */
data class ClassificationRuleWithScore(
    val rule: ClassificationRule,
    val matchScore: Double,
    val matchedPattern: String?,
    val matchDetails: MatchDetails
)

/**
 * 匹配结果详情
 */
data class MatchDetails(
    val matchedText: String,
    val amountRangeMatch: Boolean,
    val timestampMatch: Boolean,
    val patternType: ClassificationRule.RulePattern,
    val matchedKeywords: List<String>
)

/**
 * 分类建议结果
 */
data class ClassifiedTransaction(
    val pendingTransactionId: String,
    val suggestedCategoryId: String,
    val suggestedWalletIds: List<String>,
    val confidenceScore: Double,
    val matchedRuleId: String?,
    val matchDetails: MatchDetails?
)
