package app.ledger.packages.ui.lib.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun QingjiCaptureLink(pendingCount: Int, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp).size(23.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(if (pendingCount > 0) "$pendingCount 笔账单，等你核对" else "自动记账，先核对再入账", style = MaterialTheme.typography.titleSmall)
                Text("查看待确认账单与授权说明", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun QingjiEmptyLedger(searching: Boolean, onAdd: () -> Unit, onManage: () -> Unit, onReset: () -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Text(if (searching) "没有找到这笔账单" else "这里，等着记录你的日常", style = MaterialTheme.typography.titleMedium)
            Text(if (searching) "试试其他名称，或重置筛选查看全部账单。" else "先在管理中创建分类和账户，再记下第一笔。已有账单也可能不在当前筛选内。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("记一笔") }
            TextButton(onClick = onManage) { Text("管理分类") }
            TextButton(onClick = onReset) { Text("重置筛选，查看全部") }
        }
    }
}
