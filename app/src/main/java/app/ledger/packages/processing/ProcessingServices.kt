package app.ledger.packages.processing

import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.ClassificationRuleRepository
import app.ledger.packages.processing.lib.ClassificationServiceImpl
import app.ledger.packages.processing.lib.PendingTransactionProcessingServiceImpl

/** Small construction entry points, not re-exports of implementation classes. */
object ProcessingServices {
    fun classifier(rules: ClassificationRuleRepository, pending: PendingTransactionRepository,
        categories: CategoryRepository, wallets: WalletRepository): ClassificationService =
        ClassificationServiceImpl(rules, pending, categories, wallets)

    fun pending(rules: ClassificationRuleRepository, pending: PendingTransactionRepository,
        categories: CategoryRepository, wallets: WalletRepository): PendingTransactionProcessingService =
        PendingTransactionProcessingServiceImpl(rules, pending, categories, wallets)
}
