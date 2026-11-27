package app.ledger.packages.ui.lib.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ledger.packages.model.Category
import java.util.Locale

/** Uses only real categories; empty storage never creates demonstration options. */
@Composable
internal fun QingjiCategoryPicker(categories: List<Category>, selectedId: String, enabled: Boolean, onSelect: (String) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val choices = if (expanded) categories else categories.take(8).let { first ->
        val selected = categories.firstOrNull { it.id == selectedId }
        if (selected != null && first.none { it.id == selectedId }) first + selected else first
    }
    Text("分类", style = MaterialTheme.typography.labelMedium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 280.dp || LocalDensity.current.fontScale > 1.15f) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.chunked(columns).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { category ->
                        val selected = selectedId == category.id
                        val accent = storedColor(category.color, MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).heightIn(min = 82.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton,
                                onClick = { if (enabled) onSelect(category.id) }).padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(when (category.icon.lowercase(Locale.ROOT)) {
                                "food", "restaurant" -> Icons.Default.Restaurant
                                "coffee", "cafe" -> Icons.Default.LocalCafe
                                "transport", "commute" -> Icons.Default.DirectionsBus
                                "shopping" -> Icons.Default.ShoppingBag
                                "salary", "income" -> Icons.Default.Payments
                                "home", "housing" -> Icons.Default.Home
                                else -> Icons.Default.Category
                            }, null, tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp))
                            Text(category.name, style = MaterialTheme.typography.labelMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (categories.size > 8) TextButton(onClick = { expanded = !expanded }, enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (expanded) "收起分类" else "查看全部 ${categories.size} 个分类")
            }
        }
    }
}
