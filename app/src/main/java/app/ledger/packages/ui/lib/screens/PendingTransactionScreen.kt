package app.ledger.packages.ui.lib.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.ui.lib.viewmodel.PendingTransactionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingTransactionScreen(
    viewModel: PendingTransactionViewModel = hiltViewModel(),
    onNavigateToCategoryList: () -> Unit,
    onNavigateToWalletList: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<PendingTransaction?>(null) }
    var rejecting by remember { mutableStateOf<PendingTransaction?>(null) }
    var showAccessibilityInfo by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val captureAuthorized = rememberCaptureAuthorization()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("自动记账", fontWeight = FontWeight.SemiBold) },
            actions = {
                IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreVert, "自动记账更多操作") }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("刷新待确认账单") }, onClick = {
                        showMenu = false; viewModel.loadPendingTransactions()
                    })
                    DropdownMenuItem(text = { Text("分类管理") }, onClick = {
                        showMenu = false; onNavigateToCategoryList()
                    })
                    DropdownMenuItem(text = { Text("我的账户") }, onClick = {
                        showMenu = false; onNavigateToWalletList()
                    })
                    DropdownMenuItem(text = { Text("捕获授权与设置") }, onClick = {
                        showMenu = false; selectedTab = 1
                    })
                }
            },
            colors = ledgerTopAppBarColors()
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("让生活发生，让账单自己来。", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                PendingCaptureSummary(
                    count = if (state.loading || state.error != null) null else state.transactions.size,
                    authorized = captureAuthorized, onSettings = { selectedTab = 1 }
                )
            }
            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedTab == 0, onClick = { selectedTab = 0 },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = { Text("待确认", fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = selectedTab == 1, onClick = { selectedTab = 1 },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = { Text("记账设置", fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
            if (selectedTab == 0) {
                item {
                    Text("先看一眼，再确认。未确认的账单不会计入收支。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // A failed read is not an empty result. Keep any previously loaded cards visible.
                if (state.error != null && editing == null && rejecting == null) {
                    item {
                        PendingReadFailure(
                            hasPreviousItems = state.transactions.isNotEmpty(),
                            onRetry = viewModel::loadPendingTransactions
                        )
                    }
                }
                if (state.loading) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                            Text(if (state.transactions.isEmpty()) "正在读取待确认账单…" else "正在刷新，保留上次读取结果…",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (state.transactions.isEmpty() && !state.loading && state.error == null) {
                    item { EmptyPendingTransactions(onSettings = { selectedTab = 1 }) }
                }
                items(state.transactions, key = { it.id }) { pending ->
                    PendingReviewCard(
                        pending = pending,
                        categoryName = state.categoryMap[pending.suggestedCategoryId]?.name,
                        walletName = state.walletList.firstOrNull { it.id == pending.suggestedWalletId }?.name,
                        saving = state.saving,
                        onReview = { editing = pending }, onIgnore = { rejecting = pending }
                    )
                }
            } else {
                item {
                    PendingCaptureSettings(
                        authorized = captureAuthorized,
                        onAccessibilityInfo = { showAccessibilityInfo = true },
                        onCategories = onNavigateToCategoryList,
                        onWallets = onNavigateToWalletList
                    )
                }
            }
        }
    }

    editing?.let { pending ->
        PendingConfirmationDialog(
            pending = pending,
            categories = state.categoryMap.values.toList(),
            wallets = state.walletList,
            saving = state.saving,
            onDismiss = { if (!state.saving) editing = null },
            onConfirm = { categoryId, walletId, amount, description ->
                viewModel.confirmPendingTransaction(pending.id, categoryId, walletId, amount, description) {
                    editing = null
                }
            }
        )
    }
    rejecting?.let { pending ->
        AlertDialog(
            onDismissRequest = { if (!state.saving) rejecting = null },
            title = { Text("忽略这笔待确认交易？") },
            text = { Text("“${pending.extractedDescription}”将从待确认列表移除，不会创建正式账目。此操作不可撤销。") },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = 48.dp), enabled = !state.saving, onClick = {
                    viewModel.rejectPendingTransaction(pending.id) { rejecting = null }
                }) { Text("确认忽略", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(modifier = Modifier.heightIn(min = 48.dp), enabled = !state.saving, onClick = { rejecting = null }) { Text("取消") } }
        )
    }
    if (showAccessibilityInfo) {
        AlertDialog(
            onDismissRequest = { showAccessibilityInfo = false },
            title = { Text("账单自动捕获（可选）") },
            text = { Text("仅在你主动选择并在系统无障碍设置中开启本应用服务后，应用才会尝试读取前台账单页面文字以生成待确认项。不开启也可手动记账；确认入账与拒绝均需你主动操作。请先阅读系统权限说明并自行决定是否开启。") },
            confirmButton = {
                TextButton(onClick = {
                    showAccessibilityInfo = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("打开系统无障碍设置") }
            },
            dismissButton = { TextButton(onClick = { showAccessibilityInfo = false }) { Text("暂不开启") } }
        )
    }
    // Read failures stay inline until a refresh succeeds; dismissing a dialog must not reveal a false empty state.
    if (editing != null || rejecting != null) {
        OperationErrorDialog(state.error, viewModel::clearError, viewModel::loadPendingTransactions)
    }
}

@Composable
private fun PendingConfirmationDialog(
    pending: PendingTransaction,
    categories: List<app.ledger.packages.model.Category>,
    wallets: List<app.ledger.packages.model.Wallet>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, String) -> Unit
) {
    var amountText by remember(pending.id) { mutableStateOf(pending.extractedAmount) }
    var description by remember(pending.id) { mutableStateOf(pending.extractedDescription) }
    var categoryId by remember(pending.id) {
        mutableStateOf(pending.suggestedCategoryId.takeIf { id -> categories.any { it.id == id } }.orEmpty())
    }
    var walletId by remember(pending.id) {
        mutableStateOf(pending.suggestedWalletId.takeIf { id -> wallets.any { it.id == id } }.orEmpty())
    }
    val amount = amountText.toDoubleOrNull()
    val valid = amount != null && amount.isFinite() && amount > 0 && description.isNotBlank() &&
        categories.any { it.id == categoryId } && wallets.any { it.id == walletId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("核对交易后确认入账") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().imePadding()
                    .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = amountText, onValueChange = { amountText = it }, label = { Text("金额") },
                    singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amount == null || !amount.isFinite() || amount <= 0
                )
                androidx.compose.material3.OutlinedTextField(
                    value = description, onValueChange = { description = it }, label = { Text("描述") },
                    enabled = !saving, minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                SelectionField(
                    label = "分类", options = categories, selected = categories.firstOrNull { it.id == categoryId },
                    optionLabel = { it.name }, onSelect = { categoryId = it.id }, enabled = !saving
                )
                SelectionField(
                    label = "支付账户", options = wallets, selected = wallets.firstOrNull { it.id == walletId },
                    optionLabel = { it.name }, onSelect = { walletId = it.id }, enabled = !saving
                )
                Text("交易日期保留提取时间：${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(pending.extractedDate))}", style = MaterialTheme.typography.bodySmall)
                Text("只有所选分类和账户仍有效、金额大于零时才能确认。", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = 48.dp), enabled = valid && !saving, onClick = {
                onConfirm(categoryId, walletId, amount ?: return@TextButton, description.trim())
            }) { Text(if (saving) "处理中…" else "确认并入账") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun PendingReadFailure(hasPreviousItems: Boolean, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text("待确认账单读取失败", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Text(
                if (hasPreviousItems) "下方保留上次读取的账单，可能不是最新结果。请刷新后再核对。"
                else "暂时无法读取待确认账单，不代表没有交易。请刷新重试。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("刷新待确认账单")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingCaptureSettings(
    authorized: Boolean?,
    onAccessibilityInfo: () -> Unit,
    onCategories: () -> Unit,
    onWallets: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("捕获授权", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Card(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccessibilityNew, null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("系统无障碍服务", style = MaterialTheme.typography.titleSmall)
                        Text(
                            when (authorized) {
                                true -> "已在系统设置中开启"
                                false -> "未开启 · 可继续手动记账"
                                null -> "状态未能读取，请在系统设置中确认"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text("开启后才会尝试读取前台支持的账单页面文字，整理为待确认项。识别结果需逐笔核对，不会直接入账。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = onAccessibilityInfo,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("阅读说明 / 前往系统设置") }
            }
        }
        Text("记账资料", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        PendingSettingsEntry(
            title = "分类管理", detail = "管理核对入账时可选择的分类",
            icon = Icons.Default.Category, onClick = onCategories
        )
        PendingSettingsEntry(
            title = "账户管理", detail = "管理核对入账时使用的支付账户",
            icon = Icons.Default.AccountBalanceWallet, onClick = onWallets
        )
        Text("捕获授权仅能在系统设置中修改。确认入账与忽略交易，均由你主动操作。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingSettingsEntry(title: String, detail: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyPendingTransactions(onSettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("暂无待确认交易", style = MaterialTheme.typography.titleMedium)
            Text("自动捕获需你主动授权。开启后，支持页面中识别到的账单将先在这里等待核对，也可继续手动记账。",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("查看捕获授权与设置") }
        }
    }
}
