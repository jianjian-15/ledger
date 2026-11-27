package app.ledger.packages.ui.lib.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ledger.packages.ledger.LedgerFilter
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSnapshot
import app.ledger.packages.ledger.LedgerSummary
import app.ledger.packages.model.Transaction
import app.ledger.packages.ui.lib.viewmodel.TransactionsState
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

internal data class LedgerScreenState(val snapshot: LedgerSnapshot?, val error: String?)

/** One calendar capture and one summary shared by both tabs; refresh at clock/date/zone changes. */
@Composable
internal fun rememberLedgerScreenState(
    transactions: List<Transaction>,
    selectedType: Transaction.TxType?,
    selectedPeriod: LedgerPeriod
): LedgerScreenState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun calendarDay(): Pair<LocalDate, ZoneId> {
        val zone = ZoneId.systemDefault()
        return LocalDate.now(zone) to zone
    }
    var calendar by remember { mutableStateOf(calendarDay()) }
    DisposableEffect(context, lifecycleOwner) {
        calendar = calendarDay()
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) calendar = calendarDay()
        }
        lifecycle.addObserver(observer)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                calendar = calendarDay()
            }
        }
        val intents = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
        }
        // Only protected system broadcasts, no exported application action or new permission.
        context.registerReceiver(receiver, intents)
        onDispose {
            context.unregisterReceiver(receiver)
            lifecycle.removeObserver(observer)
        }
    }
    return remember(transactions, selectedType, selectedPeriod, calendar) {
        try {
            val filter = LedgerFilter(
                type = selectedType,
                dateRange = LedgerSummary.dateRange(selectedPeriod, calendar.first, calendar.second)
            )
            LedgerScreenState(LedgerSummary.summarize(transactions, filter), null)
        } catch (error: IllegalArgumentException) {
            LedgerScreenState(null, error.message ?: "账本数据无效，无法汇总")
        }
    }
}

internal fun ledgerPeriodLabel(period: LedgerPeriod): String = when (period) {
    LedgerPeriod.ALL -> "全部时间"
    LedgerPeriod.TODAY -> "今天"
    LedgerPeriod.LAST_7_DAYS -> "近7天"
    LedgerPeriod.THIS_MONTH -> "本月"
    LedgerPeriod.THIS_YEAR -> "全年"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatisticsScreen(
    uiState: TransactionsState,
    ledgerSnapshot: LedgerSnapshot?,
    ledgerError: String?,
    selectedType: Transaction.TxType?,
    selectedPeriod: LedgerPeriod,
    onTypeSelected: (Transaction.TxType?) -> Unit,
    onPeriodSelected: (LedgerPeriod) -> Unit,
    onDismissError: () -> Unit,
    onRetry: () -> Unit,
    suppressOperationError: Boolean = false
) {
    Column(Modifier.fillMaxSize().background(QingjiPaper)) {
        TopAppBar(
            title = { Text("收支统计", fontWeight = FontWeight.SemiBold) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = QingjiPaper, titleContentColor = QingjiInk)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text("把日子，过成心里有数的样子。", style = MaterialTheme.typography.bodyMedium, color = QingjiMuted)
                Text("与交易页共用筛选 · 手工与自动记账统一统计", style = MaterialTheme.typography.bodySmall,
                    color = QingjiMuted)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(LedgerPeriod.LAST_7_DAYS, LedgerPeriod.THIS_MONTH, LedgerPeriod.THIS_YEAR, LedgerPeriod.TODAY, LedgerPeriod.ALL).forEach { period ->
                        FilterChip(selected = selectedPeriod == period, onClick = { onPeriodSelected(period) }, label = { Text(ledgerPeriodLabel(period)) })
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf<Transaction.TxType?>(null, Transaction.TxType.INCOME, Transaction.TxType.EXPENSE).forEach { type ->
                        FilterChip(selected = selectedType == type, onClick = { onTypeSelected(type) }, label = {
                            Text(when (type) { null -> "全部收支"; Transaction.TxType.INCOME -> "仅收入"; Transaction.TxType.EXPENSE -> "仅支出" })
                        })
                    }
                }
            }
            if (uiState.loading) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else if (ledgerError != null) {
                item { LedgerDataError(ledgerError) }
            } else if (ledgerSnapshot != null) {
                item { LedgerOverviewCard(ledgerSnapshot, selectedPeriod) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        QingjiCharts(ledgerSnapshot, selectedPeriod, uiState.categoryMap.mapValues { it.value.name })
                    }
                }
                item {
                    Text("详细分类", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = QingjiInk)
                    Text("按收支类型分别汇总，不混算同名分类", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ledgerSnapshot.categories.isEmpty()) {
                    item {
                        Text("当前筛选暂无交易，收入、支出、结余和笔数均为 0。", modifier = Modifier.padding(vertical = 24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(ledgerSnapshot.categories, key = { "${it.type.name}:${it.categoryId}" }) { category ->
                    val name = uiState.categoryMap[category.categoryId]?.name ?: "分类已删除 / 未分类"
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = QingjiInk)
                            Text("${if (category.type == Transaction.TxType.INCOME) "收入" else "支出"} · ${category.transactionCount} 笔",
                                style = MaterialTheme.typography.labelMedium, color = QingjiMuted)
                            QingjiMoney(category.amount, style = MaterialTheme.typography.titleMedium,
                                color = if (category.type == Transaction.TxType.INCOME) QingjiForest else QingjiInk)
                        }
                    }
                }
            }
        }
    }
    if (!suppressOperationError) OperationErrorDialog(uiState.error, onDismissError, onRetry)
}

@Composable
internal fun LedgerOverviewCard(snapshot: LedgerSnapshot, selectedPeriod: LedgerPeriod = LedgerPeriod.ALL) {
    val fontScale = LocalDensity.current.fontScale
    var visible by rememberSaveable { mutableStateOf(true) }
    // Existing home caller passes just the snapshot: never mislabel its actual range as this month.
    val periodLabel = if (selectedPeriod != LedgerPeriod.ALL) ledgerPeriodLabel(selectedPeriod) else {
        snapshot.filter.dateRange?.let {
            val zone = ZoneId.systemDefault()
            val first = java.time.Instant.ofEpochMilli(it.startInclusive).atZone(zone).toLocalDate()
            val last = java.time.Instant.ofEpochMilli(it.endExclusive - 1).atZone(zone).toLocalDate()
            if (first == last) first.toString() else "$first 至 $last"
        } ?: "全部时间"
    }
    Card(
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
        colors = CardDefaults.cardColors(containerColor = QingjiBanner),
        shape = RoundedCornerShape(22.dp)
    ) {
        // Home currently places this above its list. Bound height and allow local scrolling at large font scales.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(periodLabel, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = .85f))
                    Text("${if (snapshot.filter.type == Transaction.TxType.INCOME) "收入" else "支出"} · ${snapshot.transactionCount} 笔收支记录", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
                IconButton(onClick = { visible = !visible }) {
                    Icon(if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (visible) "隐藏收支金额" else "显示收支金额", tint = Color.White)
                }
            }
            if (visible) QingjiMoney(if (snapshot.filter.type == Transaction.TxType.INCOME) snapshot.income else snapshot.expense,
                MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp), Color.White,
                weight = FontWeight.SemiBold)
            else Text("••••", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            HorizontalDivider(color = Color.White.copy(alpha = .18f))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 280.dp || fontScale > 1.15f) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LedgerSummaryMetric(if (snapshot.filter.type == Transaction.TxType.INCOME) "支出（未计入）" else "收入",
                            if (snapshot.filter.type == Transaction.TxType.INCOME) snapshot.expense else snapshot.income, visible, Modifier.fillMaxWidth())
                        LedgerSummaryMetric("结余", snapshot.net, visible, Modifier.fillMaxWidth())
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Top) {
                        LedgerSummaryMetric(if (snapshot.filter.type == Transaction.TxType.INCOME) "支出（未计入）" else "收入",
                            if (snapshot.filter.type == Transaction.TxType.INCOME) snapshot.expense else snapshot.income, visible, Modifier.weight(1f))
                        LedgerSummaryMetric("结余", snapshot.net, visible, Modifier.weight(1f))
                    }
                }
            }
            Text("结余 = 当前筛选收入 − 支出，非账户余额或总资产。", style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = .85f))
            if (snapshot.filter.type != null) Text(
                "当前仅含${if (snapshot.filter.type == Transaction.TxType.INCOME) "收入" else "支出"}，另一类型未计入。",
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .85f))
        }
    }
}

@Composable
private fun LedgerSummaryMetric(label: String, amount: BigDecimal, visible: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = .85f))
        if (visible) QingjiMoney(amount, MaterialTheme.typography.titleMedium, Color.White)
        else Text("••••", style = MaterialTheme.typography.titleMedium, color = Color.White)
    }
}


