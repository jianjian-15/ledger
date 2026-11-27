package app.ledger.packages.processing.tests

import app.ledger.packages.processing.TransactionTextParser
import app.ledger.packages.processing.RuleMatcher
import app.ledger.packages.model.ClassificationRule
import org.junit.Assert.*
import org.junit.Test

class RuleMatcherTest {
    private fun rule(pattern: String, type: ClassificationRule.RulePattern) = ClassificationRule(
        id = "rule", pattern = pattern, patternType = type,
        targetCategoryId = "category", targetWalletIds = "wallet", description = "test"
    )
    @Test fun supportsExistingNonSemanticModes() {
        assertTrue(RuleMatcher.evaluate(rule("咖啡", ClassificationRule.RulePattern.CONTAINS), "商店咖啡", 12.0) > 0)
        assertEquals(1.0, RuleMatcher.evaluate(rule("Cafe", ClassificationRule.RulePattern.EXACT), " cafe ", 12.0), 0.0)
        assertEquals(0.8, RuleMatcher.evaluate(rule("Cafe.*\\d+", ClassificationRule.RulePattern.REGEX), "Cafe 123", 12.0), 0.0)
        assertEquals(0.85, RuleMatcher.evaluate(rule("10.50-20.75", ClassificationRule.RulePattern.RANGE), "", 10.50), 0.0)
        assertTrue(RuleMatcher.evaluate(rule("cafe coffee", ClassificationRule.RulePattern.WEIGHTS), "Coffee", 12.0) > 0)
        assertEquals(0.0, RuleMatcher.evaluate(rule("abc", ClassificationRule.RulePattern.SEMANTIC), "abc", 12.0), 0.0)
    }
    @Test fun invalidRegexIsNoMatchNotCrash() {
        assertEquals(0.0, RuleMatcher.evaluate(rule("[", ClassificationRule.RulePattern.REGEX), "abc", 10.0), 0.0)
    }
    @Test fun weightsDoNotMatchAmountAlone() {
        assertEquals(0.0, RuleMatcher.evaluate(rule("coffee", ClassificationRule.RulePattern.WEIGHTS), "unrelated", 10000.0), 0.0)
    }
    @Test fun emptyDisabledAndMalformedRangeNeverMatch() {
        assertEquals(0.0, RuleMatcher.evaluate(rule("", ClassificationRule.RulePattern.CONTAINS), "abc", 10.0), 0.0)
        assertEquals(0.0, RuleMatcher.evaluate(rule("abc", ClassificationRule.RulePattern.EXACT).copy(enabled = false), "abc", 10.0), 0.0)
        assertEquals(0.0, RuleMatcher.evaluate(rule("20-10", ClassificationRule.RulePattern.RANGE), "", 15.0), 0.0)
    }
}
