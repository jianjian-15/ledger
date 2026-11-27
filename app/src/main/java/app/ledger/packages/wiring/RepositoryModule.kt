package app.ledger.packages.wiring

import android.content.Context
import app.ledger.packages.storage.Storage
import app.ledger.packages.storage.StorageRepositories
import app.ledger.packages.processing.ProcessingServices
import app.ledger.packages.processing.ClassificationService
import app.ledger.packages.processing.PendingTransactionProcessingService
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.contracts.TransactionRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.ClassificationRuleRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StorageRepositories =
        Storage.open(context)

    @Provides
    @Singleton
    fun provideCategoryRepository(database: StorageRepositories): CategoryRepository = database.categories

    @Provides
    @Singleton
    fun provideWalletRepository(database: StorageRepositories): WalletRepository = database.wallets

    @Provides
    @Singleton
    fun provideTransactionRepository(database: StorageRepositories): TransactionRepository = database.transactions

    @Provides
    @Singleton
    fun providePendingTransactionRepository(database: StorageRepositories): PendingTransactionRepository =
        database.pending

    @Provides
    @Singleton
    fun provideClassificationRuleRepository(database: StorageRepositories): ClassificationRuleRepository = database.rules

    @Provides
    @Singleton
    fun provideClassificationService(
        rules: ClassificationRuleRepository,
        pending: PendingTransactionRepository,
        categories: CategoryRepository,
        wallets: WalletRepository
    ): ClassificationService = ProcessingServices.classifier(rules, pending, categories, wallets)

    @Provides
    @Singleton
    fun providePendingTransactionProcessingService(
        rules: ClassificationRuleRepository,
        pending: PendingTransactionRepository,
        categories: CategoryRepository,
        wallets: WalletRepository
    ): PendingTransactionProcessingService = ProcessingServices.pending(rules, pending, categories, wallets)
}