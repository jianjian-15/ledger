package app.ledger.packages.processing

import app.ledger.packages.model.ClassificationRule

/** Shared by capture/classification; user-entered invalid patterns never escape. */
object RuleMatcher {
    fun evaluate(rule: ClassificationRule, text: String, amount: Double): Double {
        if (!rule.enabled || rule.pattern.isBlank()) return 0.0
        val pattern = rule.pattern.trim()
        return when (rule.patternType) {
            ClassificationRule.RulePattern.CONTAINS -> if (text.contains(pattern, ignoreCase = true)) {
                0.6 + (pattern.split(Regex("\\s+")).size * 0.1).coerceAtMost(0.3)
            } else 0.0
            ClassificationRule.RulePattern.EXACT -> if (text.trim().equals(pattern, ignoreCase = true)) 1.0 else 0.0
            ClassificationRule.RulePattern.REGEX -> try {
                if (Regex(pattern).containsMatchIn(text)) 0.8 else 0.0
            } catch (_: IllegalArgumentException) { 0.0 }
            ClassificationRule.RulePattern.RANGE -> {
                val bounds = Regex("^([0-9]+(?:\\.[0-9]+)?)\\s*-\\s*([0-9]+(?:\\.[0-9]+)?)$").matchEntire(pattern)
                val min = bounds?.groupValues?.get(1)?.toDoubleOrNull()
                val max = bounds?.groupValues?.get(2)?.toDoubleOrNull()
                if (min != null && max != null && min.isFinite() && max.isFinite() && amount.isFinite() && min <= max && amount in min..max) 0.85 else 0.0
            }
            ClassificationRule.RulePattern.WEIGHTS -> {
                val matched = pattern.split(Regex("\\s+")).distinct().count { text.contains(it, ignoreCase = true) }
                if (matched == 0) 0.0 else {
                    val bonus = when { amount > 1000 -> 0.1; amount > 100 -> 0.05; else -> 0.0 }
                    (0.4 + (matched * 0.15).coerceAtMost(0.4) + bonus).coerceIn(0.0, 1.0)
                }
            }
            ClassificationRule.RulePattern.SEMANTIC -> 0.0 // reserved, no fake semantic match
        }
    }
}
