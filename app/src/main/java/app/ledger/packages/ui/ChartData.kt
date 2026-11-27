package app.ledger.packages.ui

import app.ledger.packages.ledger.LedgerPeriod
import app.ledger.packages.ledger.LedgerSnapshot
import app.ledger.packages.model.Transaction
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Pure chart projection: consumes only the already-filtered shared snapshot, never storage. */
internal data class LedgerChartBucket(
    val label: String,
    val detail: String,
    val income: BigDecimal,
    val expense: BigDecimal
)

internal data class LedgerChartSeries(
    val rangeLabel: String,
    val groupingLabel: String,
    val buckets: List<LedgerChartBucket>
)

internal object LedgerChartData {
    fun ratio(amount: BigDecimal, total: BigDecimal): Float =
        if (total.signum() <= 0) 0f else amount.divide(total, MathContext.DECIMAL64)
            .toFloat().coerceIn(0f, 1f)

    fun percent(amount: BigDecimal, total: BigDecimal): String =
        if (total.signum() <= 0) "0%" else amount.multiply(BigDecimal(100))
            .divide(total, 1, RoundingMode.HALF_UP).toPlainString() + "%"

    /** Keep huge axis ticks readable; full unabridged amounts remain in native text rows. */
    fun axisAmount(amount: BigDecimal): String = when {
        amount.signum() == 0 -> "0"
        amount.abs() >= BigDecimal("1000000000000") -> amount.round(MathContext(3)).toString()
        amount.abs() >= BigDecimal("100000000") -> amount.divide(BigDecimal("100000000"), 1, RoundingMode.HALF_UP).toPlainString() + "亿"
        amount.abs() >= BigDecimal("10000") -> amount.divide(BigDecimal("10000"), 1, RoundingMode.HALF_UP).toPlainString() + "万"
        else -> amount.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }

    fun trend(snapshot: LedgerSnapshot, period: LedgerPeriod, zone: ZoneId): LedgerChartSeries {
        val records = snapshot.transactions
        records.forEach { require(it.amount.isFinite() && it.amount > 0) { "图表遇到无效金额，请检查交易数据" } }
        val range = snapshot.filter.dateRange
        if (records.isEmpty() && range == null) return LedgerChartSeries("全部时间", "有记录后按日历聚合", emptyList())
        fun date(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val first = range?.let { date(it.startInclusive) } ?: date(records.minOf { it.timestamp })
        val last = range?.let { date(it.endExclusive - 1) } ?: date(records.maxOf { it.timestamp })
        val labels = mutableListOf<String>()
        val details = mutableListOf<String>()
        val index: (Transaction) -> Int
        val grouping: String
        when {
            period == LedgerPeriod.TODAY && range != null -> {
                grouping = "按本地时间每4小时汇总（夏令时重复小时合并）"
                repeat(6) { i ->
                    labels += "${i * 4}–${(i + 1) * 4}时"
                    details += "$first · ${i * 4}:00–${(i + 1) * 4}:00"
                }
                index = { Instant.ofEpochMilli(it.timestamp).atZone(zone).hour / 4 }
            }
            period == LedgerPeriod.LAST_7_DAYS && range != null -> {
                grouping = "按本地日历日汇总，含今天"
                repeat(7) { i ->
                    val day = first.plusDays(i.toLong())
                    labels += "${day.monthValue}/${day.dayOfMonth}"
                    details += day.toString()
                }
                index = { ChronoUnit.DAYS.between(first, date(it.timestamp)).toInt() }
            }
            period == LedgerPeriod.THIS_MONTH && range != null -> {
                grouping = "按月内每7天分段汇总，末段截至月末"
                val count = (last.dayOfMonth + 6) / 7
                repeat(count) { i ->
                    val start = i * 7 + 1
                    val end = minOf((i + 1) * 7, last.dayOfMonth)
                    labels += "$start–$end"
                    details += "${first.withDayOfMonth(start)} 至 ${first.withDayOfMonth(end)}"
                }
                index = { (date(it.timestamp).dayOfMonth - 1) / 7 }
            }
            period == LedgerPeriod.THIS_YEAR && range != null -> {
                grouping = "按季度汇总，空季度为0"
                repeat(4) { i ->
                    labels += "Q${i + 1}"
                    details += "${first.year}年 · ${i * 3 + 1}–${(i + 1) * 3}月"
                }
                index = { (date(it.timestamp).monthValue - 1) / 3 }
            }
            else -> {
                val months = ChronoUnit.MONTHS.between(first.withDayOfMonth(1), last.withDayOfMonth(1)) + 1
                if (months <= 12) {
                    grouping = "按月汇总，空月份为0"
                    repeat(months.toInt()) { i ->
                        val month = first.withDayOfMonth(1).plusMonths(i.toLong())
                        labels += "${month.monthValue}月"
                        details += "${month.year}年${month.monthValue}月"
                    }
                    index = { ChronoUnit.MONTHS.between(first.withDayOfMonth(1), date(it.timestamp).withDayOfMonth(1)).toInt() }
                } else {
                    // Bound the bucket count even for extreme historical/future epoch values.
                    val span = last.year.toLong() - first.year + 1
                    val step = (span + 11) / 12
                    grouping = if (step == 1L) "按年汇总，空年份为0" else "每${step}年汇总，空区间为0"
                    repeat(((span + step - 1) / step).toInt()) { i ->
                        val start = first.year + i * step
                        val end = minOf(start + step - 1, last.year.toLong())
                        labels += if (start == end) "$start" else "$start–$end"
                        details += labels.last() + "年"
                    }
                    index = { ((date(it.timestamp).year.toLong() - first.year) / step).toInt() }
                }
            }
        }
        val income = Array(labels.size) { BigDecimal.ZERO }
        val expense = Array(labels.size) { BigDecimal.ZERO }
        records.forEach { tx ->
            val i = index(tx)
            require(i in labels.indices) { "交易日期与当前统计范围不一致" }
            val amounts = if (tx.type == Transaction.TxType.INCOME) income else expense
            amounts[i] = amounts[i].add(BigDecimal.valueOf(tx.amount))
        }
        return LedgerChartSeries("$first 至 $last", grouping, labels.indices.map {
            LedgerChartBucket(labels[it], details[it], income[it], expense[it])
        })
    }
}
