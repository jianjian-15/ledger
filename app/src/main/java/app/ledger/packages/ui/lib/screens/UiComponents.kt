package app.ledger.packages.ui.lib.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal fun formatLedgerAmount(amount: java.math.BigDecimal): String =
    String.format(java.util.Locale.getDefault(), "¥ %,.2f", amount)

@Composable
internal fun LedgerDataError(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("无法生成统计", style = MaterialTheme.typography.titleSmall)
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Text("未忽略异常记录，也未将错误显示为零。请在交易页检查数据。", style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun storedColor(value: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(fallback)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ledgerTopAppBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

@Composable
internal fun OperationErrorDialog(error: Throwable?, onDismiss: () -> Unit, onRetry: () -> Unit) {
    if (error == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("操作失败") },
        text = { Text(error.message?.takeIf { it.isNotBlank() } ?: "操作未完成，请稍后重试") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("确定") } },
        dismissButton = { TextButton(onClick = { onDismiss(); onRetry() }) { Text("刷新") } }
    )
}

@Composable
internal fun <T> SelectionField(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled && options.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selected?.let(optionLabel) ?: if (options.isEmpty()) "暂无可选项" else "请选择")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        onClick = { onSelect(option); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
internal fun ColorSelection(selected: String, onSelected: (String) -> Unit) {
    Text("颜色", style = MaterialTheme.typography.labelMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("#285C49" to "森林绿", "#54758B" to "雾蓝", "#786747" to "麦褐", "#995742" to "暖陶", "#775B76" to "灰紫").forEach { (color, label) ->
            Box(
                modifier = Modifier.size(48.dp)
                    .background(storedColor(color, Color.Gray), RoundedCornerShape(14.dp))
                    .selectable(selected = selected.equals(color, ignoreCase = true), role = Role.RadioButton, onClick = { onSelected(color) })
                    .semantics { contentDescription = label }
                    .padding(12.dp)
            ) {
                if (selected.equals(color, ignoreCase = true)) Text("✓", color = Color.White)
            }
        }
    }
}
