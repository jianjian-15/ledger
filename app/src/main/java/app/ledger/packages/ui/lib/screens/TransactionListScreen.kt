package app.ledger.packages.ui.lib.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSnapshot
import app.ledger.packages.model.Category
import app.ledger.packages.model.Transaction
import app.ledger.packages.ui.lib.viewmodel.TransactionListViewModel
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    viewModel: TransactionListViewModel = hiltViewModel(),
    ledgerSnapshot: LedgerSnapshot?,
    ledgerError: String?,
    selectedType: Transaction.TxType?,
    selectedPeriod: LedgerPeriod,
    onTypeSelected: (Transaction.TxType?) -> Unit,
    onPeriodSelected: (LedgerPeriod) -> Unit,
    onNavigateToCategoryList: () -> Unit,
    onNavigateToWalletList: () -> Unit,
    pendingCount: Int,
    onNavigateToPending: () -> Unit,
    onAddTransaction: () -> Unit,
    suppressOperationError: Boolean = false
) {
    val uiState by viewModel.uiState.collectAsState()
    var showFilterDialog by remember { mutableStateOf(false) }
    var showManagementMenu by remember { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var expandedTransactionId by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<Transaction?>(null) }

    // Clock/time-zone updates also invalidate the root ledger date range and grouping.
    val zoneId = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val dateFormat = remember(zoneId, locale) {
        SimpleDateFormat("yyyy-MM-dd", locale).apply { timeZone = TimeZone.getTimeZone(zoneId) }
    }
    val filteredTransactions = remember(ledgerSnapshot, searchQuery, uiState.categoryMap, uiState.walletList) {
        ledgerSnapshot?.transactions.orEmpty().filter { tx ->
            searchQuery.isBlank() || listOf(
                tx.description,
                uiState.categoryMap[tx.categoryId]?.name.orEmpty(),
                uiState.walletList.firstOrNull { it.id == tx.walletId }?.name.orEmpty(),
                if (tx.amount.isFinite()) BigDecimal.valueOf(tx.amount).toPlainString() else "",
                formatAmount(tx.amount),
                formatAmountWithSign(if (tx.type == Transaction.TxType.INCOME) tx.amount else -tx.amount)
            ).any { it.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }

    // 按日期分组
    val groupedTransactions = remember(filteredTransactions, dateFormat) {
        val groups = mutableMapOf<String, MutableList<Transaction>>()
        filteredTransactions.forEach { transaction ->
            val dateKey = dateFormat.format(Date(transaction.timestamp))
            groups.getOrPut(dateKey) { mutableListOf() }.add(transaction)
        }
        groups.toList().sortedByDescending { it.first }.map { (date, transactions) ->
            TransactionDay(
                date = date,
                transactions = transactions.sortedByDescending { it.timestamp },
                income = transactions.filter { it.type == Transaction.TxType.INCOME }
                    .fold(BigDecimal.ZERO) { total, tx -> total.add(BigDecimal.valueOf(tx.amount)) },
                expense = transactions.filter { it.type == Transaction.TxType.EXPENSE }
                    .fold(BigDecimal.ZERO) { total, tx -> total.add(BigDecimal.valueOf(tx.amount)) }
            )
        }
    }

    val fontScale = LocalDensity.current.fontScale
    val showSubtitle = fontScale <= 1.15f

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Spa, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Text("轻记", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    if (showSubtitle) {
                        Text(
                            "账，悄悄记好。生活，慢慢过。",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            actions = {
                IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" }) {
                    Icon(if (showSearch) Icons.Default.SearchOff else Icons.Default.Search, contentDescription = if (showSearch) "关闭搜索" else "搜索账单")
                }
                Box {
                    IconButton(onClick = { showManagementMenu = true }) { Icon(Icons.Default.Tune, contentDescription = "账本管理") }
                    DropdownMenu(expanded = showManagementMenu, onDismissRequest = { showManagementMenu = false }) {
                        DropdownMenuItem(text = { Text("分类管理") }, leadingIcon = { Icon(Icons.Default.Category, null) },
                            onClick = { showManagementMenu = false; onNavigateToCategoryList() })
                        DropdownMenuItem(text = { Text("账户管理") }, leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, null) },
                            onClick = { showManagementMenu = false; onNavigateToWalletList() })
                    }
                }
            },
            colors = ledgerTopAppBarColors()
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showSearch) item {
                OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("搜索名称、分类、账户、金额") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    shape = RoundedCornerShape(18.dp)
                )
                Text("仅搜索当前日期与收支类型范围；日小计随搜索结果汇总，概览卡仍汇总当前范围。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!uiState.loading && ledgerSnapshot != null) item { LedgerOverviewCard(ledgerSnapshot, selectedPeriod) }
            item { QingjiCaptureLink(pendingCount, onNavigateToPending) }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("最近账单", style = MaterialTheme.typography.titleMedium)
                        Text("${ledgerPeriodLabel(selectedPeriod)} · ${when (selectedType) { null -> "全部收支"; Transaction.TxType.INCOME -> "仅收入"; Transaction.TxType.EXPENSE -> "仅支出" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showFilterDialog = true }) { Icon(Icons.Default.FilterList, "筛选交易") }
                }
            }
            when {
                uiState.loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                filteredTransactions.isEmpty() && uiState.error != null -> item {
                    TransactionLoadError(onRefresh = viewModel::loadTransactions, busy = uiState.saving)
                }
                ledgerError != null -> item { LedgerDataError(ledgerError) }
                filteredTransactions.isEmpty() && ledgerSnapshot == null -> item {
                    TransactionLoadError(onRefresh = viewModel::loadTransactions, busy = uiState.saving)
                }
                filteredTransactions.isEmpty() -> item {
                    QingjiEmptyLedger(
                        searching = searchQuery.isNotBlank(),
                        onAdd = onAddTransaction,
                        onManage = onNavigateToCategoryList,
                        onReset = { searchQuery = ""; onTypeSelected(null); onPeriodSelected(LedgerPeriod.ALL) }
                    )
                }
                else -> {
                    groupedTransactions.forEach { day ->
                        item(key = "date-${day.date}") {
                            TransactionDayHeader(day)
                        }

                        items(day.transactions, key = { it.id }) { transaction ->
                            TransactionItem(
                                transaction = transaction,
                                dateFormat = dateFormat,
                                category = uiState.categoryMap[transaction.categoryId],
                                categoryName = uiState.categoryMap[transaction.categoryId]?.name ?: "分类已删除",
                                walletName = uiState.walletList.firstOrNull { it.id == transaction.walletId }?.name ?: "账户已删除",
                                expanded = expandedTransactionId == transaction.id,
                                onExpandClick = { expandedTransactionId = if (expandedTransactionId == transaction.id) null else transaction.id },
                                onEditClick = { editingTransaction = transaction },
                                onDeleteClick = {
                                    transactionToDelete = transaction
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }

                    // 加载更多指示器（如需要）
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

    }
    editingTransaction?.let { transaction ->
        TransactionEditorDialog(
            transaction = transaction,
            categories = uiState.categoryMap.values.toList(),
            wallets = uiState.walletList,
            saving = uiState.saving,
            onDismiss = { if (!uiState.saving) editingTransaction = null },
            onManageCategories = { if (!uiState.saving) { editingTransaction = null; onNavigateToCategoryList() } },
            onManageWallets = { if (!uiState.saving) { editingTransaction = null; onNavigateToWalletList() } },
            onSave = { viewModel.updateTransaction(it) { editingTransaction = null } }
        )
    }
    if (!suppressOperationError) OperationErrorDialog(uiState.error, viewModel::clearError, viewModel::loadTransactions)

    // 筛选对话框
    if (showFilterDialog) {
        FilterDialog(
            onDismiss = { showFilterDialog = false },
            onApply = { type, period ->
                onTypeSelected(type)
                onPeriodSelected(period)
                showFilterDialog = false
            },
            currentType = selectedType,
            currentPeriod = selectedPeriod
        )
    }

    // 确认删除对话框
    if (showDeleteDialog && transactionToDelete != null) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.saving) {
                    showDeleteDialog = false
                    transactionToDelete = null
                }
            },
            properties = DialogProperties(
                dismissOnBackPress = !uiState.saving,
                dismissOnClickOutside = !uiState.saving
            ),
            title = { Text("确认删除") },
            text = { Text("确定要删除这条交易记录吗？") },
            confirmButton = {
                TextButton(
                    enabled = !uiState.saving,
                    onClick = {
                        if (!uiState.saving) transactionToDelete?.let { tx ->
                            viewModel.deleteTransaction(tx) {
                                showDeleteDialog = false
                                transactionToDelete = null
                            }
                        }
                    }
                ) { Text(if (uiState.saving) "删除中…" else "删除") }
            },
            dismissButton = {
                TextButton(enabled = !uiState.saving, onClick = {
                    if (!uiState.saving) {
                        showDeleteDialog = false
                        transactionToDelete = null
                    }
                }) { Text("取消") }
            }
        )
    }
}

private data class TransactionDay(
    val date: String,
    val transactions: List<Transaction>,
    val income: BigDecimal,
    val expense: BigDecimal
)

@Composable
private fun TransactionDayHeader(day: TransactionDay) {
    val summary = "收入 ${formatLedgerAmount(day.income)} · 支出 ${formatLedgerAmount(day.expense)}"
    val dateStyle = MaterialTheme.typography.labelMedium
    val summaryStyle = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val preferredWidth = with(density) {
        (measurer.measure(day.date, dateStyle, softWrap = false).size.width +
            measurer.measure(summary, summaryStyle, softWrap = false).size.width).toDp()
    } + 16.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp)) {
        if (preferredWidth > maxWidth || density.fontScale > 1.15f) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(day.date, style = dateStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(summary, style = summaryStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(), softWrap = true)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(day.date, style = dateStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(summary, style = summaryStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TransactionLoadError(onRefresh: () -> Unit, busy: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("账单暂时无法加载", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("数据尚未成功加载，暂时无法确认当前范围是否有账单。请刷新后重试。",
                style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onRefresh, enabled = !busy) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("刷新账单")
            }
        }
    }
}

private fun transactionCategoryIcon(icon: String?): ImageVector = when (icon?.lowercase(Locale.ROOT)) {
    "restaurant", "food", "dining", "餐饮" -> Icons.Default.Restaurant
    "coffee", "local_cafe", "咖啡" -> Icons.Default.LocalCafe
    "transport", "directions_bus", "交通" -> Icons.Default.DirectionsBus
    "shopping", "shopping_bag", "购物" -> Icons.Default.ShoppingBag
    "fruit", "grocery", "local_grocery_store", "生鲜" -> Icons.Default.LocalGroceryStore
    "home", "house", "居家" -> Icons.Default.Home
    "salary", "work", "工资" -> Icons.Default.Work
    "fun", "movie", "娱乐" -> Icons.Default.Movie
    "health", "medical_services", "医疗" -> Icons.Default.MedicalServices
    "school", "education", "教育" -> Icons.Default.School
    else -> Icons.Default.Label
}

@Composable
fun TransactionItem(
    transaction: Transaction,
    dateFormat: SimpleDateFormat,
    categoryName: String,
    walletName: String,
    expanded: Boolean,
    onExpandClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    category: Category? = null
) {
    var showMenu by remember(transaction.id) { mutableStateOf(false) }
    val isIncome = transaction.type == Transaction.TxType.INCOME
    val amountColor = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val categoryColor = storedColor(category?.color.orEmpty(), MaterialTheme.colorScheme.primary)
    val amount = formatAmountWithSign(if (isIncome) transaction.amount else -transaction.amount)
    val amountStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val timeFormat = remember(dateFormat) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = dateFormat.timeZone }
    }
    val time = timeFormat.format(Date(transaction.timestamp))
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val amountWidth = with(density) { textMeasurer.measure(amount, amountStyle, softWrap = false).size.width.toDp() }

    Card(
        onClick = onExpandClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            // Measure the actual amount: long amounts and large type get the full card width.
            val stacked = maxWidth < 300.dp || density.fontScale > 1.15f || amountWidth > maxWidth * .32f
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                            .background(categoryColor.copy(alpha = .12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            transactionCategoryIcon(category?.icon),
                            contentDescription = null,
                            tint = categoryColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
                        Text(
                            transaction.description.ifBlank { "未命名交易" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (expanded || stacked) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "$categoryName · $walletName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded || stacked) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!stacked) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(amount, style = amountStyle, color = amountColor, softWrap = true)
                            Text(time, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "编辑或删除这笔账单",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("编辑") },
                                onClick = { showMenu = false; onEditClick() },
                                leadingIcon = { Icon(Icons.Default.Edit, null) }
                            )
                            DropdownMenuItem(
                                text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                onClick = { showMenu = false; onDeleteClick() },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
                if (stacked) {
                    Text(amount, style = amountStyle, color = amountColor, softWrap = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    Text(time, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
                    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Text("完整描述", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(transaction.description.ifBlank { "未命名交易" }, style = MaterialTheme.typography.bodySmall)
                        Text("分类：$categoryName · 账户：$walletName", style = MaterialTheme.typography.bodySmall)
                        Text("发生时间：${dateFormat.format(Date(transaction.timestamp))} $time", style = MaterialTheme.typography.bodySmall)
                        Text("交易 ID：${transaction.id}", style = MaterialTheme.typography.bodySmall)
                        Text("识别度 ${String.format(Locale.getDefault(), "%.0f%%", transaction.confidenceScore * 100)}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // No payment-channel inference from wallet/category names or missing source text.
                        Text("来源：${transaction.rawSource.ifBlank { "未提供" }}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (transaction.isAutoClassified) {
                            Text("已自动分类", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyTransactionsScreen(
    onFilterClick: () -> Unit,
    hasFilters: Boolean,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.ReceiptLong,
            contentDescription = "无交易",
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.size(16.dp))

        Text(
            text = if (hasFilters) "没有找到匹配的交易" else "暂无交易记录",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.size(8.dp))

        Text(
            text = if (hasFilters) "尝试调整筛选条件" else "点击添加按钮开始记账",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.size(24.dp))

        if (hasFilters) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(onClick = onClearFilters) {
                    Text("清除筛选")
                }

                Button(onClick = onFilterClick) {
                    Text("筛选交易")
                }
            }
        } else {
            Button(
                onClick = onFilterClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("开始记账")
            }
        }
    }
}

@Composable
fun FilterDialog(
    onDismiss: () -> Unit,
    onApply: (Transaction.TxType?, LedgerPeriod) -> Unit,
    currentType: Transaction.TxType?,
    currentPeriod: LedgerPeriod
) {
    var draftType by rememberSaveable(currentType) { mutableStateOf(currentType) }
    var draftPeriod by rememberSaveable(currentPeriod) { mutableStateOf(currentPeriod) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("筛选交易") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                RadioButtonRow(
                    selected = draftType == null,
                    onClick = { draftType = null },
                    label = "全部类型"
                )

                RadioButtonRow(
                    selected = draftType == Transaction.TxType.INCOME,
                    onClick = { draftType = Transaction.TxType.INCOME },
                    label = "仅收入"
                )

                RadioButtonRow(
                    selected = draftType == Transaction.TxType.EXPENSE,
                    onClick = { draftType = Transaction.TxType.EXPENSE },
                    label = "仅支出"
                )

                Spacer(modifier = Modifier.size(16.dp))

                Text(
                    text = "日期范围（按本地日历）",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(LedgerPeriod.ALL, LedgerPeriod.TODAY, LedgerPeriod.LAST_7_DAYS, LedgerPeriod.THIS_MONTH, LedgerPeriod.THIS_YEAR).forEach { period ->
                    RadioButtonRow(
                        selected = draftPeriod == period,
                        onClick = { draftPeriod = period },
                        label = ledgerPeriodLabel(period)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(draftType, draftPeriod)
                }
            ) {
                Text("应用")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
fun RadioButtonRow(
    selected: Boolean,
    onClick: () -> Unit,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

fun formatAmount(amount: Double): String {
    return String.format("¥ %.2f", if (amount >= 0) amount else -amount)
}

fun formatAmountWithSign(amount: Double): String {
    return if (amount >= 0) {
        String.format("+¥ %.2f", amount)
    } else {
        String.format("−¥ %.2f", -amount)
    }
}

