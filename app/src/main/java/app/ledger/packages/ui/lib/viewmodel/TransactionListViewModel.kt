package app.ledger.packages.ui.lib.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Wallet
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.TransactionRepository
import app.ledger.packages.contracts.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class TransactionListViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val walletRepository: WalletRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(TransactionsState())
    val uiState: StateFlow<TransactionsState> = _uiState.asStateFlow()
    private val operationMutex = Mutex()
    private var observationJob: Job? = null

    init {
        loadTransactions()
    }

    fun loadTransactions() {
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            combine(
                transactionRepository.getAllTransactions(),
                categoryRepository.getAllCategories(),
                walletRepository.getAllWallets()
            ) { transactions, categories, wallets ->
                TransactionsState(
                    transactions = transactions.sortedByDescending { it.timestamp },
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

    fun addTransaction(transaction: Transaction, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        validate(transaction)
        transactionRepository.insert(transaction)
    }

    fun updateTransaction(transaction: Transaction, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        validate(transaction)
        transactionRepository.update(transaction.copy(updatedAt = System.currentTimeMillis()))
    }

    fun deleteTransaction(transaction: Transaction, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        transactionRepository.delete(transaction)
    }

    private suspend fun validate(transaction: Transaction) {
        require(transaction.amount.isFinite() && transaction.amount > 0) { "请输入大于零的有效金额" }
        require(transaction.description.isNotBlank()) { "请填写交易描述" }
        val category = categoryRepository.getCategoryById(transaction.categoryId)
        requireNotNull(category) { "请选择有效分类" }
        val expectedType = if (transaction.type == Transaction.TxType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        require(category.type == expectedType) { "分类与收支类型不一致" }
        requireNotNull(walletRepository.getWalletById(transaction.walletId)) { "请选择有效支付账户" }
    }

    private fun performOperation(onSuccess: () -> Unit, block: suspend () -> Unit) {
        // Publish busy synchronously: rapid taps must not queue a second insert.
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
                    _uiState.value = _uiState.value.copy(error = error)
                } finally {
                    _uiState.update { it.copy(saving = false) }
                }
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}

data class TransactionsState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val transactions: List<Transaction> = emptyList(),
    val walletList: List<Wallet> = emptyList(),
    val categoryMap: Map<String, Category> = emptyMap(),
    val error: Throwable? = null
)
