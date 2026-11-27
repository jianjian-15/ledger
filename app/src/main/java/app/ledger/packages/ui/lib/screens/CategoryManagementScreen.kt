package app.ledger.packages.ui.lib.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import app.ledger.packages.ui.lib.viewmodel.CategoryViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementScreen(
    viewModel: CategoryViewModel = hiltViewModel(),
    navigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var expandedCategories by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var showEditor by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var parentCategory by remember { mutableStateOf<Category?>(null) }
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }
    val addCategory: (Category?) -> Unit = { parent ->
        editingCategory = null
        parentCategory = parent
        showEditor = true
    }
    val editCategory: (Category) -> Unit = { category ->
        editingCategory = category
        parentCategory = uiState.allCategories.firstOrNull { it.id == category.parentCategoryId }
        showEditor = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("分类管理") },
            navigationIcon = {
                IconButton(onClick = navigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "返回") }
            },
            colors = ledgerTopAppBarColors(),
            actions = {
                IconButton(onClick = viewModel::loadCategories) { Icon(Icons.Default.Refresh, "刷新") }
                IconButton(onClick = { addCategory(null) }, enabled = !uiState.saving) {
                    Icon(Icons.Default.Add, contentDescription = "新建分类")
                }
            }
        )
        when {
            uiState.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            uiState.topLevelCategories.isEmpty() -> EmptyCategoryScreen(onAddClick = { addCategory(null) })
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.topLevelCategories, key = { it.id }) { category ->
                    CategoryItem(
                        category = category,
                        expanded = expandedCategories[category.id] ?: false,
                        onExpandChange = { expanded ->
                            expandedCategories = expandedCategories + (category.id to expanded)
                        },
                        onEdit = editCategory,
                        onDelete = { categoryToDelete = it },
                        onAddChild = { addCategory(it) }
                    )
                    AnimatedVisibility(
                        visible = expandedCategories[category.id] ?: false,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        // 不嵌套同方向 LazyColumn，避免无限高度约束导致运行时崩溃。
                        Column(Modifier.padding(start = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            (uiState.childCategories[category.id] ?: emptyList()).forEach { child ->
                                key(child.id) {
                                    SubCategoryItem(child, editCategory, { categoryToDelete = it })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showEditor) {
        CategoryEditorDialog(
            category = editingCategory,
            parent = parentCategory,
            saving = uiState.saving,
            onDismiss = { if (!uiState.saving) showEditor = false },
            onSave = { category ->
                if (editingCategory == null) viewModel.addCategory(category) { showEditor = false }
                else viewModel.updateCategory(category) { showEditor = false }
            }
        )
    }
    categoryToDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { if (!uiState.saving) categoryToDelete = null },
            title = { Text("确认删除") },
            text = { Text("确定删除分类“${category.name}”吗？有关联账目或子分类时无法删除。") },
            confirmButton = {
                TextButton(enabled = !uiState.saving, onClick = {
                    viewModel.deleteCategory(category) { categoryToDelete = null }
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { categoryToDelete = null }) { Text("取消") } }
        )
    }
    OperationErrorDialog(uiState.error, viewModel::clearError, viewModel::loadCategories)
}


@Composable
fun CategoryItem(
    category: Category,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onEdit: (Category) -> Unit,
    onDelete: (Category) -> Unit,
    onAddChild: (Category) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val categoryColor = storedColor(category.color, MaterialTheme.colorScheme.primary)
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (expanded) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
            .clickable { onExpandChange(!expanded) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 分类图标
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(categoryColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Label,
                        contentDescription = null,
                        tint = categoryColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                
                Spacer(modifier = Modifier.size(12.dp))
                
                Column {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    Text(
                        text = "${if (category.type == CategoryType.INCOME) "收入" else "支出"} · 排序 ${category.sortingOrder}",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.Gray)
                    )
                }
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 展开/收起按钮
                IconButton(
                    onClick = { onExpandChange(!expanded) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                // 菜单按钮
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "菜单",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    
    // 下拉菜单
    if (showMenu) {
        DropdownMenu(
            expanded = true,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("编辑") },
                onClick = {
                    showMenu = false
                    onEdit(category)
                },
                leadingIcon = {
                    Icon(Icons.Default.Edit, contentDescription = null)
                }
            )
            
            DropdownMenuItem(
                text = { Text("添加子分类") },
                onClick = {
                    showMenu = false
                    onAddChild(category)
                },
                leadingIcon = {
                    Icon(Icons.Default.AddCircle, contentDescription = null)
                }
            )
            
            if (!category.isDefault) {
                Divider()
                DropdownMenuItem(
                    text = { Text("删除分类") },
                    onClick = {
                        showMenu = false
                        onDelete(category)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                )
            }
        }
    }
}

@Composable
fun SubCategoryItem(
    category: Category,
    onEdit: (Category) -> Unit,
    onDelete: (Category) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val categoryColor = storedColor(category.color, MaterialTheme.colorScheme.primary)
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(8.dp)
            )
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(categoryColor.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                .padding(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Label,
                contentDescription = null,
                tint = categoryColor,
                modifier = Modifier.fillMaxSize()
            )
        }
        
        Spacer(modifier = Modifier.size(12.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Text(
                text = "排序: ${category.sortingOrder}",
                style = MaterialTheme.typography.bodySmall.copy(color = Color.Gray)
            )
        }
        
        // 菜单按钮
        IconButton(
            onClick = { showMenu = true },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "菜单",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    
    // 下拉菜单
    if (showMenu) {
        DropdownMenu(
            expanded = true,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("编辑") },
                onClick = {
                    showMenu = false
                    onEdit(category)
                },
                leadingIcon = {
                    Icon(Icons.Default.Edit, contentDescription = null)
                }
            )
            
            if (!category.isDefault) {
                Divider()
                DropdownMenuItem(
                    text = { Text("删除") },
                    onClick = {
                        showMenu = false
                        onDelete(category)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                )
            }
        }
    }
}

@Composable
fun EmptyCategoryScreen(
    onAddClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.LabelImportant,
            contentDescription = "无分类",
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(modifier = Modifier.size(16.dp))
        
        Text(
            text = "暂无消费分类",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(modifier = Modifier.size(8.dp))
        
        Text(
            text = "添加消费分类以更好地管理记账",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        
        Spacer(modifier = Modifier.size(24.dp))
        
        Button(
            onClick = onAddClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("添加分类")
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    category: Category?,
    parent: Category?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    var name by remember(category?.id, parent?.id) { mutableStateOf(category?.name.orEmpty()) }
    var type by remember(category?.id, parent?.id) {
        mutableStateOf(category?.type ?: parent?.type ?: CategoryType.EXPENSE)
    }
    var color by remember(category?.id) { mutableStateOf(category?.color ?: "#285C49") }
    var sortingOrder by remember(category?.id) { mutableStateOf(category?.sortingOrder?.toString() ?: "0") }
    val valid = name.isNotBlank() && sortingOrder.toIntOrNull() != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (category != null) "编辑分类" else if (parent != null) "添加子分类" else "添加分类") },
        text = {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                parent?.let { Text("父分类：${it.name}") }
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("分类名称") },
                    singleLine = true, enabled = !saving
                )
                SelectionField(
                    label = "收支类型", options = CategoryType.values().toList(), selected = type,
                    optionLabel = { if (it == CategoryType.INCOME) "收入" else "支出" },
                    onSelect = { type = it }, enabled = !saving && parent == null && category == null
                )
                OutlinedTextField(
                    value = sortingOrder, onValueChange = { sortingOrder = it }, label = { Text("排序") },
                    singleLine = true, enabled = !saving, isError = sortingOrder.toIntOrNull() == null
                )
                ColorSelection(color) { if (!saving) color = it }
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = {
                val saved = category?.copy(
                    name = name.trim(), color = color, sortingOrder = sortingOrder.toInt()
                ) ?: Category(
                    name = name.trim(), type = parent?.type ?: type, parentCategoryId = parent?.id,
                    icon = "label", color = color, sortingOrder = sortingOrder.toInt(),
                    isDefault = false, isCustom = true
                )
                onSave(saved)
            }) { Text(if (saving) "保存中…" else "保存") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("取消") } }
    )
}