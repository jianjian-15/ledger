package app.ledger.packages.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import app.ledger.packages.ui.lib.screens.TransactionEditorDialog
import app.ledger.packages.ui.lib.screens.OperationErrorDialog
import app.ledger.packages.ui.lib.viewmodel.PendingTransactionViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.model.Transaction
import app.ledger.packages.ui.lib.screens.rememberLedgerScreenState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.ledger.packages.ui.lib.theme.AutoBookingTheme
import app.ledger.packages.ui.lib.screens.CategoryManagementScreen
import app.ledger.packages.ui.lib.screens.PendingTransactionScreen
import app.ledger.packages.ui.lib.screens.TransactionListScreen
import app.ledger.packages.ui.lib.screens.StatisticsScreen
import app.ledger.packages.ui.lib.viewmodel.TransactionListViewModel
import app.ledger.packages.ui.lib.screens.WalletManagementScreen
import dagger.hilt.android.AndroidEntryPoint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoBookingApp() {
    val navController = rememberNavController()
    // Both tabs observe the same existing repository-backed state and one filter snapshot.
    val transactionViewModel: TransactionListViewModel = hiltViewModel()
    val transactionState by transactionViewModel.uiState.collectAsState()
    var selectedType by rememberSaveable { mutableStateOf<Transaction.TxType?>(null) }
    var selectedPeriod by rememberSaveable { mutableStateOf(LedgerPeriod.THIS_MONTH) }
    var showQuickEntry by rememberSaveable { mutableStateOf(false) }
    val pendingViewModel: PendingTransactionViewModel = hiltViewModel()
    val pendingState by pendingViewModel.uiState.collectAsState()
    val ledger = rememberLedgerScreenState(transactionState.transactions, selectedType, selectedPeriod)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "transactions"
    val tabs = listOf(
        AppTab("transactions", "明细", Icons.Default.ReceiptLong),
        AppTab("pending", "自动", Icons.Default.AutoAwesome),
        AppTab("statistics", "统计", Icons.Default.BarChart),
        AppTab("wallets", "账户", Icons.Default.AccountBalanceWallet)
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                tabs.forEachIndexed { index, tab ->
                    if (index == 2) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            FilledIconButton(
                                onClick = { showQuickEntry = true },
                                modifier = Modifier.size(52.dp), shape = RoundedCornerShape(18.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) { Icon(Icons.Default.Add, contentDescription = "记一笔", modifier = Modifier.size(28.dp)) }
                        }
                    }
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                        icon = {
                            BadgedBox(badge = {
                                if (tab.route == "pending" && pendingState.transactions.isNotEmpty()) {
                                    Badge { Text(if (pendingState.transactions.size > 99) "99+" else pendingState.transactions.size.toString()) }
                                }
                            }) { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(22.dp)) }
                        },
                        label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "transactions",
            modifier = Modifier.padding(padding)
        ) {
            composable("transactions") {
                TransactionListScreen(
                    viewModel = transactionViewModel,
                    ledgerSnapshot = ledger.snapshot,
                    ledgerError = ledger.error,
                    selectedType = selectedType,
                    selectedPeriod = selectedPeriod,
                    onTypeSelected = { selectedType = it },
                    onPeriodSelected = { selectedPeriod = it },
                    onNavigateToCategoryList = { navController.navigate("categories") },
                    onNavigateToWalletList = { navController.navigate("wallets") },
                    pendingCount = pendingState.transactions.size,
                    onNavigateToPending = { navController.navigate("pending") },
                    onAddTransaction = { showQuickEntry = true },
                    suppressOperationError = showQuickEntry
                )
            }
            composable("pending") {
                PendingTransactionScreen(
                    viewModel = pendingViewModel,
                    onNavigateToCategoryList = { navController.navigate("categories") },
                    onNavigateToWalletList = { navController.navigate("wallets") }
                )
            }
            composable("categories") {
                CategoryManagementScreen(navigateBack = { navController.popBackStack() })
            }
            composable("wallets") {
                WalletManagementScreen()
            }
            composable("statistics") {
                StatisticsScreen(
                    uiState = transactionState,
                    ledgerSnapshot = ledger.snapshot,
                    ledgerError = ledger.error,
                    selectedType = selectedType,
                    selectedPeriod = selectedPeriod,
                    onTypeSelected = { selectedType = it },
                    onPeriodSelected = { selectedPeriod = it },
                    onDismissError = transactionViewModel::clearError,
                    onRetry = transactionViewModel::loadTransactions,
                    suppressOperationError = showQuickEntry
                )
            }
        }
    }
    if (showQuickEntry) {
        TransactionEditorDialog(
            transaction = null,
            categories = transactionState.categoryMap.values.toList(),
            wallets = transactionState.walletList,
            saving = transactionState.saving,
            onDismiss = { if (!transactionState.saving) showQuickEntry = false },
            onManageCategories = { showQuickEntry = false; navController.navigate("categories") },
            onManageWallets = { showQuickEntry = false; navController.navigate("wallets") },
            onSave = { transactionViewModel.addTransaction(it) { showQuickEntry = false } }
        )
        OperationErrorDialog(transactionState.error, transactionViewModel::clearError, transactionViewModel::loadTransactions)
    }
}

private data class AppTab(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
@Composable
fun MergedAccountingRoot() {
    AutoBookingTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AutoBookingApp()
        }
    }
}
