package app.ledger.packages.storage

import android.content.Context
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.contracts.TransactionRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.ClassificationRuleRepository
import app.ledger.packages.storage.lib.AutoBookingDatabase
import app.ledger.packages.storage.lib.repository.CategoryRepositoryImpl
import app.ledger.packages.storage.lib.repository.WalletRepositoryImpl
import app.ledger.packages.storage.lib.repository.TransactionRepositoryImpl
import app.ledger.packages.storage.lib.repository.PendingTransactionRepositoryImpl
import app.ledger.packages.storage.lib.repository.ClassificationRuleRepositoryImpl

/** The only production construction seam; DAOs and Room stay behind it. */
data class StorageRepositories(
    val categories: CategoryRepository,
    val wallets: WalletRepository,
    val transactions: TransactionRepository,
    val pending: PendingTransactionRepository,
    val rules: ClassificationRuleRepository
)

object Storage {
    fun open(context: Context): StorageRepositories = createRepositories(AutoBookingDatabase.getDatabase(context))
}

internal fun createRepositories(database: AutoBookingDatabase) = StorageRepositories(
    CategoryRepositoryImpl(database), WalletRepositoryImpl(database),
    TransactionRepositoryImpl(database), PendingTransactionRepositoryImpl(database),
    ClassificationRuleRepositoryImpl(database.classificationRuleDao())
)
