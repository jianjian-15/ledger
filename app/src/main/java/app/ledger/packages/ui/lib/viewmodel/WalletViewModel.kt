package app.ledger.packages.ui.lib.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ledger.packages.model.Wallet
import app.ledger.packages.contracts.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val walletRepository: WalletRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(WalletViewModelState())
    val uiState: StateFlow<WalletViewModelState> = _uiState.asStateFlow()
    private var observationJob: Job? = null

    init {
        loadWallets()
    }

    fun loadWallets() {
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            walletRepository.getAllWallets().catch { error ->
                if (error is CancellationException) throw error
                _uiState.update { it.copy(loading = false, error = error) }
            }.collect { wallets ->
                _uiState.update {
                    it.copy(loading = false, wallets = wallets.sortedWith(
                        compareByDescending<Wallet> { wallet -> wallet.isDefault }
                            .thenBy { wallet -> wallet.sortingOrder }.thenBy { wallet -> wallet.name }
                    ))
                }
            }
        }
    }

    fun addWallet(wallet: Wallet, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        validate(wallet)
        val inserted = if (walletRepository.getDefaultWallet() == null) wallet.copy(isDefault = true) else wallet
        walletRepository.insert(inserted.copy(name = inserted.name.trim()))
    }

    fun updateWallet(wallet: Wallet, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        validate(wallet)
        walletRepository.update(wallet.copy(name = wallet.name.trim()))
    }

    fun deleteWallet(wallet: Wallet, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        walletRepository.delete(wallet)
    }

    fun setDefaultWallet(id: String, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        requireNotNull(walletRepository.getWalletById(id)) { "支付账户已不存在" }
        walletRepository.setDefaultWallet(id)
    }

    private fun validate(wallet: Wallet) {
        require(wallet.name.isNotBlank()) { "请输入账户名称" }
        require(wallet.balance.isFinite() && wallet.initialBalance.isFinite()) { "请输入有效余额" }
    }

    private fun performOperation(onSuccess: () -> Unit, block: suspend () -> Unit) {
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                block()
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error) }
            } finally {
                _uiState.update { it.copy(saving = false) }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}

data class WalletViewModelState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    val error: Throwable? = null
)
