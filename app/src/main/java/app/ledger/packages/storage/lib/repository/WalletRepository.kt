package app.ledger.packages.storage.lib.repository

import androidx.room.withTransaction
import app.ledger.packages.storage.lib.AutoBookingDatabase
import app.ledger.packages.model.Wallet
import app.ledger.packages.contracts.WalletRepository
import kotlinx.coroutines.flow.first

class WalletRepositoryImpl(private val database: AutoBookingDatabase) : WalletRepository {
    private val walletDao = database.walletDao()
    override fun getAllWallets() = walletDao.getAllWallets()
    override suspend fun getWalletById(id: String) = walletDao.getWalletById(id)
    override suspend fun getDefaultWallet() = walletDao.getDefaultWallet()
    override suspend fun getDefaultWalletId() = walletDao.getDefaultWallet()?.id
    override suspend fun insert(wallet: Wallet): Long = database.withTransaction {
        require(wallet.balance.isFinite() && wallet.initialBalance.isFinite()) { "无效余额" }
        require(walletDao.getWalletById(wallet.id) == null) { "账户已存在" }
        val selected = wallet.isDefault || walletDao.getDefaultWallet() == null
        val rowId = walletDao.insert(wallet.copy(isDefault = selected))
        if (selected) walletDao.setDefaultWallet(wallet.id)
        rowId
    }
    override suspend fun update(wallet: Wallet) = database.withTransaction {
        val original = requireNotNull(walletDao.getWalletById(wallet.id)) { "账户不存在" }
        require(wallet.balance.isFinite() && wallet.initialBalance.isFinite()) { "无效余额" }
        // Ignore stale form balance: only an explicit initial-balance delta changes the latest balance.
        val balance = java.math.BigDecimal.valueOf(original.balance)
            .add(java.math.BigDecimal.valueOf(wallet.initialBalance).subtract(java.math.BigDecimal.valueOf(original.initialBalance))).toDouble()
        require(balance.isFinite()) { "余额超出范围" }
        walletDao.update(wallet.copy(balance = balance, isDefault = wallet.isDefault || original.isDefault))
        if (wallet.isDefault) walletDao.setDefaultWallet(wallet.id)
    }
    override suspend fun delete(wallet: Wallet) = deleteById(wallet.id)
    override suspend fun deleteById(id: String) = database.withTransaction {
        require(database.transactionDao().countByWallet(id) == 0L) { "此账户已有交易，不能删除" }
        val original = walletDao.getWalletById(id)
        walletDao.deleteById(id)
        if (original?.isDefault == true) {
            walletDao.getAllWallets().first().firstOrNull()?.let { walletDao.setDefaultWallet(it.id) }
        }
    }
    override suspend fun setDefaultWallet(id: String) = database.withTransaction {
        requireNotNull(walletDao.getWalletById(id)) { "账户不存在" }
        walletDao.setDefaultWallet(id)
    }
    override suspend fun updateSortingOrder(id: String, order: Int) = walletDao.updateSortingOrder(id, order)
    override suspend fun updateBalance(id: String, balance: Double) = walletDao.updateBalance(id, balance)
}