package app.ledger.packages.ui.lib.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ledger.packages.model.Category
import app.ledger.packages.contracts.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(CategoryViewModelState())
    val uiState: StateFlow<CategoryViewModelState> = _uiState.asStateFlow()
    private var observationJob: Job? = null

    init {
        loadCategories()
    }

    fun loadCategories() {
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            categoryRepository.getAllCategories().catch { error ->
                if (error is CancellationException) throw error
                _uiState.update { it.copy(loading = false, error = error) }
            }.collect { categories ->
                val sorted = categories.sortedWith(compareBy<Category> { it.sortingOrder }.thenBy { it.name })
                val ids = sorted.map { it.id }.toSet()
                _uiState.update {
                    it.copy(
                        loading = false,
                        allCategories = sorted,
                        topLevelCategories = sorted.filter { category ->
                            category.parentCategoryId == null || category.parentCategoryId !in ids
                        },
                        childCategories = sorted.filter { category -> category.parentCategoryId != null }
                            .groupBy { category -> category.parentCategoryId.orEmpty() }
                    )
                }
            }
        }
    }

    fun addCategory(category: Category, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        validate(category)
        categoryRepository.insert(category.copy(name = category.name.trim()))
    }

    fun updateCategory(category: Category, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        validate(category)
        categoryRepository.update(category.copy(name = category.name.trim()))
    }

    fun deleteCategory(category: Category, onSuccess: () -> Unit = {}) = performOperation(onSuccess) {
        require(!category.isDefault) { "默认分类不可删除" }
        require(_uiState.value.childCategories[category.id].isNullOrEmpty()) { "请先处理子分类，再删除此分类" }
        categoryRepository.delete(category)
    }

    private suspend fun validate(category: Category) {
        require(category.name.isNotBlank()) { "请输入分类名称" }
        category.parentCategoryId?.let { parentId ->
            require(parentId != category.id) { "分类不能作为自己的父分类" }
            val parent = categoryRepository.getCategoryById(parentId)
            requireNotNull(parent) { "父分类已不存在" }
            require(parent.type == category.type) { "子分类的收支类型必须与父分类一致" }
        }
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

data class CategoryViewModelState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val allCategories: List<Category> = emptyList(),
    val topLevelCategories: List<Category> = emptyList(),
    val childCategories: Map<String, List<Category>> = emptyMap(),
    val error: Throwable? = null
)
