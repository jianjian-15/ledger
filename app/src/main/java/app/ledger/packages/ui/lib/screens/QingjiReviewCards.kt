package app.ledger.packages.ui.lib.screens

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.ledger.packages.model.PendingTransaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Read-only system state. Enabling capture always remains a system-settings action. */
@Composable
internal fun rememberCaptureAuthorization(): Boolean? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    fun query(): Boolean? = runCatching {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        manager.isEnabled && manager.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        ).any { service ->
            val info = service.resolveInfo.serviceInfo
            info.packageName == context.packageName &&
                info.name == "app.ledger.packages.capture.AutoBookingService"
        }
    }.getOrNull()
    var enabled by remember(context) { mutableStateOf(query()) }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) enabled = query()
        }
        owner.lifecycle.addObserver(observer)
        enabled = query()
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return enabled
}

@Composable
internal fun PendingCaptureSummary(
    count: Int?,
    authorized: Boolean?,
    onSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                when (authorized) {
                    true -> "系统无障碍服务已授权"
                    false -> "自动捕获需自主授权"
                    null -> "授权状态请在系统设置中确认"
                },
                modifier = Modifier.background(
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = .12f), RoundedCornerShape(10.dp)
                ).padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium
            )
            Text("先核对，再入账。", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text("识别结果仅供参考，确认前不会计入收支。", style = MaterialTheme.typography.bodyMedium)
            Text(
                count?.let { "$it 笔待确认" } ?: "待确认笔数正在读取或需刷新",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = onSettings,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
            ) { Text(if (authorized == true) "查看授权与捕获说明" else "了解权限与设置") }
        }
    }
}

@Composable
internal fun PendingReviewCard(
    pending: PendingTransaction,
    categoryName: String?,
    walletName: String?,
    saving: Boolean,
    onReview: () -> Unit,
    onIgnore: () -> Unit
) {
    var expanded by rememberSaveable(pending.id) { mutableStateOf(false) }
    val transactionDate = remember(pending.extractedDate) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(pending.extractedDate))
    }
    Card(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.2f
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    // A receipt denotes a pending record, never an inferred app or payment channel.
                    Box(
                        Modifier.size(40.dp).background(
                            MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)
                        ), contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.ReceiptLong, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (stacked) {
                            Text(pending.extractedDescription.ifBlank { "未命名交易" },
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("¥ ${pending.extractedAmount}", style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Text(pending.extractedDescription.ifBlank { "未命名交易" },
                                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("¥ ${pending.extractedAmount}", modifier = Modifier.weight(.9f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text("${categoryName ?: "分类待选择"} · ${walletName ?: "账户待选择"}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccessTime, null, modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(transactionDate, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(if (expanded) "收起原始内容" else "查看原始内容与识别信息", modifier = Modifier.weight(1f))
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            if (expanded) {
                Column(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // PendingTransaction has no source-app metadata; do not infer a payment channel.
                    Text("来源：原始文本 · 未记录具体渠道", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (pending.confidenceScore.isFinite())
                            "识别置信度：${"%.0f".format(Locale.getDefault(), pending.confidenceScore * 100)}%"
                        else "识别置信度不可用",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(pending.rawData.ifBlank { "无原始内容" }, style = MaterialTheme.typography.bodySmall)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.2f) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PendingReviewAction(saving, onReview, Modifier.fillMaxWidth())
                        PendingIgnoreAction(saving, onIgnore, Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PendingReviewAction(saving, onReview, Modifier.weight(1.4f))
                        PendingIgnoreAction(saving, onIgnore, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingReviewAction(saving: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick, enabled = !saving, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) { Text("核对并入账") }
}

@Composable
private fun PendingIgnoreAction(saving: Boolean, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(
        onClick = onClick, enabled = !saving, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp)
    ) { Text("忽略此笔…") }
}
