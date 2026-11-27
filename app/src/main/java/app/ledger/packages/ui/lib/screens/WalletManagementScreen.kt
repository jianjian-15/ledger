package app.ledger.packages.ui.lib.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.imePadding
import java.math.BigDecimal
import java.math.RoundingMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.ledger.packages.model.Wallet
import app.ledger.packages.model.Wallet.WalletType
import app.ledger.packages.ui.lib.viewmodel.WalletViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletManagementScreen(
    viewModel: WalletViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var addWallet by remember { mutableStateOf(false) }
    var editWallet by remember { mutableStateOf<Wallet?>(null) }
    var deleteWallet by remember { mutableStateOf<Wallet?>(null) }
    var menuWallet by remember { mutableStateOf<Wallet?>(null) }
    var balancesVisible by rememberSaveable { mutableStateOf(true) }
    var showPageMenu by remember { mutableStateOf(false) }
    val totalBalance = remember(state.wallets) {
        runCatching {
            state.wallets.fold(BigDecimal.ZERO) { total, wallet ->
                require(wallet.balance.isFinite()) { "账户余额含无效数值，无法汇总" }
                total.add(BigDecimal.valueOf(wallet.balance))
            }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("我的账户", fontWeight = FontWeight.SemiBold) },
            actions = {
                IconButton(onClick = { addWallet = true }, enabled = !state.saving) { Icon(Icons.Default.Add, "添加账户") }
                IconButton(onClick = { showPageMenu = true }) { Icon(Icons.Default.MoreVert, "账户更多操作") }
                DropdownMenu(expanded = showPageMenu, onDismissRequest = { showPageMenu = false }) {
                    DropdownMenuItem(text = { Text("刷新账户") }, onClick = {
                        showPageMenu = false; viewModel.loadWallets()
                    })
                }
            },
            colors = ledgerTopAppBarColors()
        )
    }, containerColor = MaterialTheme.colorScheme.background) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("给每一份积累，一个安稳的位置。", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                WalletBalanceSummary(
                    total = totalBalance.getOrNull(),
                    unavailable = state.loading || state.error != null,
                    invalidBalance = totalBalance.isFailure,
                    accountCount = state.wallets.size, visible = balancesVisible,
                    onToggleVisibility = { balancesVisible = !balancesVisible }
                )
            }
            item { Text("日常的底气", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            when {
                state.loading && state.wallets.isEmpty() -> item { CircularProgressIndicator(Modifier.padding(24.dp)) }
                state.error != null && state.wallets.isEmpty() -> item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.padding(18.dp)) {
                            Text("账户暂未加载成功", style = MaterialTheme.typography.titleMedium)
                            Text("无法确认账户是否为空，请刷新后重试。", style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = viewModel::loadWallets) { Text("重新加载") }
                        }
                    }
                }
                state.wallets.isEmpty() -> item {
                    EmptyWalletScreen(onAddClick = { addWallet = true })
                }
                else -> {
                    items(state.wallets, key = { it.id }) { wallet ->
                        WalletItem(
                            wallet = wallet, onPauseBtn = state.saving,
                            onShowBottomSheet = { menuWallet = wallet },
                            balanceVisible = balancesVisible
                        )
                    }
                    item {
                        TextButton(onClick = { addWallet = true }, enabled = !state.saving,
                            modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.size(8.dp)); Text("添加一个账户")
                        }
                    }
                }
            }
        }
    }

    if (addWallet) WalletEditorDialog(
        wallet = null, saving = state.saving,
        onDismiss = { if (!state.saving) addWallet = false },
        onSave = { viewModel.addWallet(it) { addWallet = false } }
    )
    editWallet?.let { wallet -> WalletEditorDialog(
        wallet = wallet, saving = state.saving,
        onDismiss = { if (!state.saving) editWallet = null },
        onSave = { viewModel.updateWallet(it) { editWallet = null } }
    ) }
    deleteWallet?.let { wallet -> AlertDialog(
        onDismissRequest = { if (!state.saving) deleteWallet = null },
        title = { Text("确认删除账户") },
        text = { Text("确定删除“${wallet.name}”吗？有关联交易时删除将失败；不会删除交易记录。") },
        confirmButton = { TextButton(
            enabled = !state.saving, onClick = { viewModel.deleteWallet(wallet) { deleteWallet = null } }
        ) { Text(if (state.saving) "处理中…" else "删除", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(enabled = !state.saving, onClick = { deleteWallet = null }) { Text("取消") } }
    ) }
    menuWallet?.let { wallet -> ModalBottomSheet(
        onDismissRequest = { menuWallet = null }
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(wallet.name, style = MaterialTheme.typography.titleMedium)
            Button(onClick = { editWallet = wallet; menuWallet = null }, modifier = Modifier.fillMaxWidth(),
                enabled = !state.saving) {
                Icon(Icons.Default.Edit, null); Spacer(Modifier.size(8.dp)); Text("编辑账户")
            }
            if (!wallet.isDefault) {
                Button(
                    onClick = { viewModel.setDefaultWallet(wallet.id) { menuWallet = null } },
                    modifier = Modifier.fillMaxWidth(), enabled = !state.saving
                ) { Icon(Icons.Default.Star, null); Spacer(Modifier.size(8.dp)); Text("设为默认") }
                Button(
                    onClick = { deleteWallet = wallet; menuWallet = null },
                    modifier = Modifier.fillMaxWidth(), enabled = !state.saving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Icon(Icons.Default.Delete, null); Spacer(Modifier.size(8.dp)); Text("删除") }
            }
            TextButton(onClick = { menuWallet = null }, modifier = Modifier.fillMaxWidth()) { Text("关闭") }
        }
    } }
    OperationErrorDialog(state.error, viewModel::clearError, viewModel::loadWallets)
}

@Composable
fun WalletItem(
    wallet: Wallet,
    onPauseBtn: Boolean,
    onShowBottomSheet: () -> Unit,
    balanceVisible: Boolean = true
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !onPauseBtn, onClick = onShowBottomSheet),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
            val stacked = maxWidth < 290.dp || LocalDensity.current.fontScale > 1.15f
            val accent = storedColor(wallet.color, MaterialTheme.colorScheme.primary)
            val balance = when {
                !balanceVisible -> "••••••"
                !wallet.balance.isFinite() -> "余额异常，请检查账户"
                else -> "¥ ${formatWalletBalance(BigDecimal.valueOf(wallet.balance))}"
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(accent.copy(alpha = .12f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(when (wallet.type) {
                            WalletType.BANK_ACCOUNT -> Icons.Default.AccountBalance
                            WalletType.CASH -> Icons.Default.Payments
                            WalletType.VIRTUAL -> Icons.Default.Savings
                            WalletType.PAYMENT_WALLET -> Icons.Default.AccountBalanceWallet
                        }, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(wallet.name, style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(getWalletTypeName(wallet.type) + if (wallet.isDefault) " · 默认" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!stacked) {
                        Text(balance.chunked(12).joinToString("\u200B"), Modifier.widthIn(max = 132.dp).padding(start = 8.dp),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            color = if (wallet.balance.isFinite()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = onShowBottomSheet, enabled = !onPauseBtn) {
                        Icon(Icons.Default.MoreVert, "${wallet.name}更多操作")
                    }
                }
                if (stacked) {
                    Text("当前余额", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(balance.chunked(12).joinToString("\u200B"), style = MaterialTheme.typography.titleLarge,
                        color = if (wallet.balance.isFinite()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun formatWalletBalance(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.HALF_UP).toPlainString()

@Composable
private fun WalletBalanceSummary(
    total: BigDecimal?,
    unavailable: Boolean,
    invalidBalance: Boolean,
    accountCount: Int,
    visible: Boolean,
    onToggleVisibility: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("账户总余额", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                IconButton(onClick = onToggleVisibility) {
                    Icon(if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        if (visible) "隐藏所有账户余额" else "显示所有账户余额")
                }
            }
            Text(
                when {
                    !visible -> "••••••"
                    invalidBalance -> "余额异常，无法汇总"
                    unavailable || total == null -> "余额暂不可用"
                    else -> "¥ ${formatWalletBalance(total)}"
                },
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold
            )
            Text(if (unavailable) "账户信息同步中或暂不可用" else "$accountCount 个账户",
                style = MaterialTheme.typography.bodyMedium)
            Text(
                if (invalidBalance) "存在非有效数值，请检查账户余额；未将异常值按零汇总。"
                else "按当前账户余额合计，包含初始余额与已入账收支；不代表资产净值。",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun EmptyWalletScreen(modifier: Modifier = Modifier, onAddClick: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.AccountBalance, "无账户", modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(16.dp))
        Text("暂无支付账户", style = MaterialTheme.typography.titleMedium)
        Text("添加支付账户以管理多种支付方式", modifier = Modifier.padding(vertical = 8.dp))
        Button(onClick = onAddClick) { Icon(Icons.Default.Add, null); Spacer(Modifier.size(8.dp)); Text("添加账户") }
    }
}

@Composable
fun AddWalletDialog(onDismiss: () -> Unit, onAdd: (Wallet) -> Unit) {
    WalletEditorDialog(wallet = null, saving = false, onDismiss = onDismiss, onSave = onAdd)
}

@Composable
fun EditWalletDialog(wallet: Wallet, onDismiss: () -> Unit, onSave: (Wallet) -> Unit) {
    WalletEditorDialog(wallet = wallet, saving = false, onDismiss = onDismiss, onSave = onSave)
}

@Composable
private fun WalletEditorDialog(wallet: Wallet?, saving: Boolean, onDismiss: () -> Unit, onSave: (Wallet) -> Unit) {
    var name by remember(wallet?.id) { mutableStateOf(wallet?.name.orEmpty()) }
    var type by remember(wallet?.id) { mutableStateOf(wallet?.type ?: WalletType.PAYMENT_WALLET) }
    var color by remember(wallet?.id) { mutableStateOf(wallet?.color ?: "#285C49") }
    var initialBalanceText by remember(wallet?.id) {
        mutableStateOf(wallet?.initialBalance?.toString() ?: "0.00")
    }
    val initialBalance = initialBalanceText.toDoubleOrNull()
    val valid = name.isNotBlank() && initialBalance != null && initialBalance.isFinite()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (wallet == null) "添加支付账户" else "编辑支付账户") },
        text = {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("账户名称") }, enabled = !saving, singleLine = true)
                SelectionField(
                    label = "账户类型", options = WalletType.values().toList(), selected = type,
                    optionLabel = ::getWalletTypeName, onSelect = { type = it }, enabled = !saving
                )
                ColorSelection(color) { if (!saving) color = it }
                OutlinedTextField(
                    value = initialBalanceText, onValueChange = { initialBalanceText = it },
                    label = { Text("初始余额（用于调整初始金额）") }, enabled = !saving, singleLine = true,
                    isError = initialBalance == null || !initialBalance.isFinite(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    if (wallet == null) "当前余额将从初始余额开始。"
                    else "当前余额：¥ %.2f。更改初始余额时，当前余额只按差值调整，不会覆盖已发生的收支。".format(wallet.balance),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = {
                val opening = initialBalance ?: return@TextButton
                val updated = wallet?.copy(
                    name = name.trim(), type = type, color = color, initialBalance = opening
                ) ?: Wallet(
                    name = name.trim(), type = type, icon = "wallet", color = color,
                    balance = opening, initialBalance = opening
                )
                onSave(updated)
            }) { Text(if (saving) "保存中…" else "保存") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("取消") } }
    )
}

fun getWalletTypeText(type: WalletType): String = getWalletTypeName(type)

fun getWalletTypeName(type: WalletType): String = when (type) {
    WalletType.PAYMENT_WALLET -> "支付钱包"
    WalletType.BANK_ACCOUNT -> "银行账户"
    WalletType.CASH -> "现金账户"
    WalletType.VIRTUAL -> "虚拟账户"
}
