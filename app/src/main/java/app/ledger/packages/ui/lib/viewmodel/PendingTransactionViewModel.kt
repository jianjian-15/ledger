package app.ledger.packages.ui.lib.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ledger.packages.model.Category
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Wallet
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.processing.PendingTransactionProcessingService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class PendingTransactionViewModel @Inject constructor(
    private val pendingRepository: PendingTransactionRepository,
    private val processingService: PendingTransactionProcessingService,
    private val categoryRepository: CategoryRepository,
    private val walletRepository: WalletRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(PendingTransactionsState())
    val uiState: StateFlow<PendingTransactionsState> = _uiState.asStateFlow()
    private val operationMutex = Mutex()
    private var observationJob: Job? = null

    init {
        loadPendingTransactions()
    }

    fun loadPendingTransactions() {
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            combine(
                pendingRepository.observePendingTransactions(),
                categoryRepository.getAllCategories(),
                walletRepository.getAllWallets()
            ) { pending, categories, wallets ->
                PendingTransactionsState(
                    transactions = pending.sortedByDescending { it.capturedTime },
                    categoryMap = categories.associateBy { it.id },
                    walletList = wallets
                )
            }.catch { error ->
                if (error is CancellationException) throw error
                _uiState.update { it.copy(loading = false, error = error) }
            }.collect { state ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        transactions = state.transactions,
                        categoryMap = state.categoryMap,
                        walletList = state.walletList
                    )
                }
            }
        }
    }

    fun confirmPendingTransaction(
        pendingId: String,
        categoryId: String,
        walletId: String,
        amount: Double,
        description: String,
        onSuccess: () -> Unit = {}
    ) = performOperation(onSuccess) {
        validate(categoryId, walletId, amount, description)
        check(processingService.confirmPendingTransaction(
            pendingId = pendingId,
            categoryId = categoryId,
            walletId = walletId,
            amount = amount,
            description = description.trim()
        )) { "此待确认交易已处理，请刷新列表" }
    }

    fun updatePendingTransaction(
        pending: PendingTransaction,
        onSuccess: () -> Unit = {}
    ) = performOperation(onSuccess) {
        validate(
            pending.suggestedCategoryId,
            pending.suggestedWalletId,
            pending.extractedAmount.toDoubleOrNull() ?: Double.NaN,
            pending.extractedDescription
        )
        checkNotNull(pendingRepository.getPendingTransactionById(pending.id)) { "待确认交易已不存在" }
        pendingRepository.update(pending)
    }

    fun rejectPendingTransaction(pendingId: String, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        processingService.rejectPendingTransaction(pendingId)
    }

    private suspend fun validate(categoryId: String, walletId: String, amount: Double, description: String) {
        require(amount.isFinite() && amount > 0) { "请输入大于零的有效金额" }
        require(description.isNotBlank()) { "请填写交易描述" }
        require(categoryId.isNotBlank()) { "请选择分类" }
        require(walletId.isNotBlank()) { "请选择支付账户" }
        requireNotNull(categoryRepository.getCategoryById(categoryId)) { "所选分类已不存在" }
        requireNotNull(walletRepository.getWalletById(walletId)) { "所选账户已不存在" }
    }

    private fun performOperation(onSuccess: () -> Unit, block: suspend () -> Unit) {
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            operationMutex.withLock {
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
    }

    fun showError(error: Throwable) {
        _uiState.update { it.copy(error = error) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}

data class PendingTransactionsState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val transactions: List<PendingTransaction> = emptyList(),
    val walletList: List<Wallet> = emptyList(),
    val categoryMap: Map<String, Category> = emptyMap(),
    val error: Throwable? = null
)
