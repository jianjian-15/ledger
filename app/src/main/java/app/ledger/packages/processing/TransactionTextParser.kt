package app.ledger.packages.processing

import app.ledger.packages.model.Transaction
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.math.BigDecimal

/** Conservative parser for complete, possibly multi-line accessibility detail text. */
object TransactionTextParser {
    data class ParsedTransaction(
        val amount: String,
        val date: Long?,
        val description: String,
        val type: Transaction.TxType?
    )

    private val datePattern = Regex("(?<!\\d)(20\\d{2})[-/年.](\\d{1,2})[-/月.](\\d{1,2})日?(?!\\d)")
    private val timePattern = Regex("(?<!\\d)([01]?\\d|2[0-3]):([0-5]\\d)(?::([0-5]\\d))?(?!\\d)")
    private val numberPattern = Regex("(?<![\\d.,])[-+]?\\s*(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?(?![\\d.,])")
    private val amountLabel = Regex("(?:交易金额|支付金额|付款金额|实付金额|实付款|订单金额|收款金额|到账金额|收入金额|消费金额|转账金额|退款金额|金额|支出|收入|消费|支付|付款|收款|实付|合计|总计|退款)[：:\\s￥¥$]*$")
    private val excludedLabel = Regex("(?:余额|可用余额|账户余额|优惠|折扣|立减|原价|手续费|积分|订单号|交易号|流水号|商户号|卡号|尾号|手机号|电话)[：:\\s￥¥$]*$")

    fun parse(rawData: String): ParsedTransaction? {
        val raw = rawData.trim()
        if (raw.isBlank()) return null
        // Replace dates/times without changing offsets; never concatenate unrelated digits.
        var masked = datePattern.replace(raw) { "#".repeat(it.value.length) }
        masked = timePattern.replace(masked) { "#".repeat(it.value.length) }
        val amounts = mutableSetOf<BigDecimal>()
        for (match in numberPattern.findAll(masked)) {
            val number = match.value.replace(Regex("\\s"), "").replace(",", "")
            val digits = number.substringBefore('.').trimStart('-', '+')
            if (digits.length > 9) continue // identifiers, not a plausible detail amount
            val before = masked.substring(0, match.range.first).takeLast(32)
            val after = masked.substring(match.range.last + 1).take(8)
            if (excludedLabel.containsMatchIn(before)) continue
            val currency = Regex("[￥¥$]\\s*$").containsMatchIn(before) || Regex("^\\s*(?:元|人民币|CNY|RMB)", RegexOption.IGNORE_CASE).containsMatchIn(after)
            val labelled = amountLabel.containsMatchIn(before)
            val signedDetail = number.startsWith('-') || number.startsWith('+')
            val detail = raw.contains("交易详情") || raw.contains("账单详情") || raw.contains("支付成功") || raw.contains("付款成功") || raw.contains("收款成功")
            if (!currency && !labelled && !(signedDetail && detail)) continue
            val amount = number.toBigDecimalOrNull()?.abs() ?: return null
            if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) return null
            amounts.add(amount.stripTrailingZeros())
        }
        if (amounts.size != 1) return null
        val amount = amounts.single()
        if (!amount.toDouble().isFinite()) return null
        return ParsedTransaction(amount.toPlainString(), parseDate(raw), raw, inferType(raw))
    }

    fun inferType(raw: String): Transaction.TxType? {
        val income = Regex("收入|收款成功|已收款|收款金额|到账金额|退款成功|退款金额").containsMatchIn(raw)
        val expense = Regex("支出|付款成功|支付成功|已付款|付款金额|实付款|消费").containsMatchIn(raw)
        return when {
            income && !expense -> Transaction.TxType.INCOME
            expense && !income -> Transaction.TxType.EXPENSE
            else -> null // selected category must decide; never silently assume expense
        }
    }

    private fun parseDate(raw: String): Long? {
        val match = datePattern.find(raw) ?: return null
        return try {
            val date = LocalDate.of(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
            val timeMatch = timePattern.find(raw, match.range.last + 1)
            val time = if (timeMatch == null) LocalTime.MIDNIGHT else LocalTime.of(
                timeMatch.groupValues[1].toInt(), timeMatch.groupValues[2].toInt(), timeMatch.groupValues[3].toIntOrNull() ?: 0
            )
            date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: java.time.DateTimeException) { null }
    }
}
