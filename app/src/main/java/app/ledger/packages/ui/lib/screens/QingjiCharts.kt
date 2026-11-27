package app.ledger.packages.ui.lib.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSnapshot
import app.ledger.packages.model.Transaction
import app.ledger.packages.ui.LedgerChartData
import app.ledger.packages.ui.LedgerChartSeries
import java.math.BigDecimal
import java.time.ZoneId

// Follow the existing native theme; do not put bright paper cards inside dark pages.
internal val QingjiPaper: Color @Composable get() = MaterialTheme.colorScheme.background
internal val QingjiForest: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val QingjiInk: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val QingjiMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
// The hero remains forest green in either mode, with deliberately white foreground text.
internal val QingjiBanner = Color(0xFF285C49)
private val QingjiLine: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant

@Composable
private fun qingjiChartColors(): List<Color> = listOf(
    QingjiForest, Color(0xFF718B59), Color(0xFFA4B77E), Color(0xFFC1D39E),
    Color(0xFFBD715B), Color(0xFF7F9991), Color(0xFF8D8168), Color(0xFFB9B2A4)
)

@Composable
internal fun QingjiCharts(snapshot: LedgerSnapshot, period: LedgerPeriod, names: Map<String, String>) {
    // The shared snapshot already reacts to date/time/zone broadcasts. Never re-query or re-filter.
    val zone = ZoneId.systemDefault()
    val result = remember(snapshot, period, zone) { runCatching { LedgerChartData.trend(snapshot, period, zone) } }
    val series = result.getOrNull()
    if (series == null) {
        LedgerDataError(result.exceptionOrNull()?.message ?: "无法生成趋势图")
    } else {
        QingjiTrendCard(series, snapshot, zone.id)
    }
    if (snapshot.filter.type != Transaction.TxType.INCOME) {
        QingjiCategoryChart(snapshot, Transaction.TxType.EXPENSE, names)
    }
    if (snapshot.filter.type != Transaction.TxType.EXPENSE) {
        QingjiCategoryChart(snapshot, Transaction.TxType.INCOME, names)
    }
}

@Composable
private fun QingjiChartCard(content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun QingjiTrendCard(series: LedgerChartSeries, snapshot: LedgerSnapshot, zone: String) {
    val showIncome = snapshot.filter.type != Transaction.TxType.EXPENSE
    val showExpense = snapshot.filter.type != Transaction.TxType.INCOME
    val max = series.buckets.fold(BigDecimal.ZERO) { acc, b -> acc.max(b.income).max(b.expense) }
    val fontScale = LocalDensity.current.fontScale
    // Resolve composable colors before entering Canvas's non-composable draw scope.
    val expenseColor = QingjiForest
    val incomeColor = MaterialTheme.colorScheme.tertiary
    val gridColor = QingjiLine
    var selected by rememberSaveable(series.rangeLabel, series.groupingLabel) { mutableStateOf(0) }
    QingjiChartCard {
        Text("收支趋势", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = QingjiInk)
        Text("${series.rangeLabel}\n${series.groupingLabel}", style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            if (showExpense) ChartKey("支出", QingjiForest)
            if (showIncome) ChartKey("收入", incomeColor)
        }
        Text("单位：元 · 柱高从0起算 · 点击柱组查看金额", style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
        if (series.buckets.isEmpty()) {
            Text("暂无交易。添加记录后显示真实趋势。", color = QingjiMuted, modifier = Modifier.padding(vertical = 24.dp))
        } else {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.height(160.dp).width(68.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(LedgerChartData.axisAmount(max), style = MaterialTheme.typography.labelSmall, color = QingjiMuted)
                    Text(LedgerChartData.axisAmount(max.divide(BigDecimal(2))), style = MaterialTheme.typography.labelSmall, color = QingjiMuted)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = QingjiMuted)
                }
                BoxWithConstraints(Modifier.weight(1f)) {
                    val groupWidth = (maxWidth / series.buckets.size).coerceAtLeast((44f * fontScale.coerceAtLeast(1f)).dp)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                    series.buckets.forEachIndexed { i, bucket ->
                        Column(Modifier.width(groupWidth)
                            .clickable(onClickLabel = "查看${bucket.detail}收支") { selected = i },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Canvas(Modifier.fillMaxWidth().height(160.dp).semantics {
                                contentDescription = "${bucket.detail}，支出${formatLedgerAmount(bucket.expense)}，收入${formatLedgerAmount(bucket.income)}"
                            }) {
                                listOf(0f, size.height / 2, size.height).forEach { y ->
                                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                                }
                                val barWidth = size.width * .22f
                                fun bar(value: BigDecimal, x: Float, color: Color) {
                                    val height = size.height * LedgerChartData.ratio(value, max)
                                    if (height > 0f) drawRect(color, Offset(x, size.height - height), Size(barWidth, height))
                                }
                                if (showExpense) bar(bucket.expense, if (showIncome) size.width * .24f else size.width * .39f, expenseColor)
                                if (showIncome) bar(bucket.income, if (showExpense) size.width * .54f else size.width * .39f, incomeColor)
                            }
                            Text(bucket.label, Modifier.padding(horizontal = 3.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected == i) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected == i) QingjiForest else QingjiMuted)
                        }
                    }
                    }
                }
            }
            val bucket = series.buckets[selected.coerceIn(series.buckets.indices)]
            HorizontalDivider(color = QingjiLine)
            Text(bucket.detail, style = MaterialTheme.typography.labelMedium, color = QingjiInk)
            if (showExpense) ChartMoney("支出", bucket.expense)
            if (showIncome) ChartMoney("收入", bucket.income)
            if (max.signum() == 0) Text("当前范围暂无交易，所有分段均为0。", style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
        }
        Text("日期按 $zone；仅含当前共享筛选内记录。左右滑动查看全部分段，精确金额见选中分段与分类明细。",
            style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
    }
}

@Composable
private fun QingjiCategoryChart(snapshot: LedgerSnapshot, type: Transaction.TxType, names: Map<String, String>) {
    val label = if (type == Transaction.TxType.EXPENSE) "支出" else "收入"
    val categories = snapshot.categories.filter { it.type == type }
    val total = if (type == Transaction.TxType.EXPENSE) snapshot.expense else snapshot.income
    var expanded by rememberSaveable(type) { mutableStateOf(false) }
    val chartColors = qingjiChartColors()
    QingjiChartCard {
        Text(if (type == Transaction.TxType.EXPENSE) "钱都花在哪儿" else "收入从哪里来",
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = QingjiInk)
        Text("仅按${label}分类 · 百分比分母为当前筛选${label}总额", style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
        if (total.signum() <= 0 || categories.isEmpty()) {
            Text("当前筛选暂无${label}，无分类占比。", Modifier.padding(vertical = 20.dp), color = QingjiMuted)
        } else {
            // At most eight arcs; the legend names every merged category below, no fake slices.
            val slices = categories.take(7).map { it.amount }.toMutableList()
            if (categories.size > 7) slices += categories.drop(7).fold(BigDecimal.ZERO) { a, c -> a.add(c.amount) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(148.dp).semantics { contentDescription = "${label}分类占比环图，精确金额及百分比见下方图例" }) {
                    val stroke = 23.dp.toPx()
                    val inset = stroke / 2
                    val diameter = size.minDimension - stroke
                    var start = -90f
                    slices.forEachIndexed { i, amount ->
                        val sweep = 360f * LedgerChartData.ratio(amount, total)
                        drawArc(chartColors[i], start, sweep, false, Offset(inset, inset),
                            Size(diameter, diameter), style = Stroke(stroke))
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${categories.size}", style = MaterialTheme.typography.headlineSmall, color = QingjiInk)
                    Text("项${label}分类", style = MaterialTheme.typography.labelSmall, color = QingjiMuted)
                }
            }
            ChartMoney("${label}合计", total)
            categories.take(7).forEachIndexed { i, category ->
                CategoryLegend(names[category.categoryId] ?: "分类已删除 / 未分类", category.amount, total, chartColors[i])
            }
            if (categories.size > 7) {
                val other = categories.drop(7).fold(BigDecimal.ZERO) { a, c -> a.add(c.amount) }
                CategoryLegend("其他 ${categories.size - 7} 项（仅图中合并）", other, total, chartColors[7])
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起其他分类" else "展开其他分类金额与占比", color = QingjiForest) }
                if (expanded) categories.drop(7).forEach { category ->
                    CategoryLegend(names[category.categoryId] ?: "分类已删除 / 未分类", category.amount, total, chartColors[7])
                }
            }
            Text("同名收支不混算；占比四舍五入后合计可能不为100%。完整分类卡保留在下方。",
                style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
        }
    }
}

@Composable
private fun CategoryLegend(name: String, amount: BigDecimal, total: BigDecimal, color: Color) {
    HorizontalDivider(color = QingjiLine)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        ChartKey("$name · ${LedgerChartData.percent(amount, total)}", color)
        QingjiMoney(amount, style = MaterialTheme.typography.bodyMedium, color = QingjiInk,
            modifier = Modifier.padding(start = 18.dp))
    }
}

@Composable
private fun ChartKey(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(9.dp).background(color, RoundedCornerShape(50)))
        Text(label, style = MaterialTheme.typography.bodySmall, color = QingjiMuted)
    }
}

@Composable
private fun ChartMoney(label: String, amount: BigDecimal) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = QingjiMuted)
        QingjiMoney(amount, style = MaterialTheme.typography.bodyMedium, color = QingjiInk)
    }
}

/** Soft break opportunities keep exact, potentially hundreds-of-digits legacy sums on screen. */
@Composable
internal fun QingjiMoney(
    amount: BigDecimal,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Medium
) {
    val exact = formatLedgerAmount(amount)
    Text(exact.chunked(3).joinToString("\u200B"), modifier.semantics { contentDescription = exact },
        style = style, color = color, fontWeight = weight)
}
