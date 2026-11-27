package app.ledger.packages.ui.lib.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import app.ledger.packages.ui.TransactionDates
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ledger.packages.model.Category
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.Transaction
import app.ledger.packages.model.Transaction.TxType
import app.ledger.packages.model.Wallet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionEditorDialog(
    transaction: Transaction?,
    categories: List<Category>,
    wallets: List<Wallet>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onManageCategories: (() -> Unit)? = null,
    onManageWallets: (() -> Unit)? = null,
    onSave: (Transaction) -> Unit
) {
    var type by rememberSaveable(transaction?.id) { mutableStateOf(transaction?.type ?: TxType.EXPENSE) }
    var amountText by rememberSaveable(transaction?.id) { mutableStateOf(transaction?.amount?.toString() ?: "0.00") }
    var description by rememberSaveable(transaction?.id) { mutableStateOf(transaction?.description.orEmpty()) }
    var categoryId by rememberSaveable(transaction?.id) { mutableStateOf(transaction?.categoryId.orEmpty()) }
    var walletId by rememberSaveable(transaction?.id) { mutableStateOf(transaction?.walletId.orEmpty()) }
    val draftId = rememberSaveable(transaction?.id) { transaction?.id ?: java.util.UUID.randomUUID().toString() }
    val draftCreatedAt = rememberSaveable(transaction?.id) { transaction?.createdAt ?: System.currentTimeMillis() }
    val originalTimestamp = transaction?.timestamp ?: draftCreatedAt
    // A null choice means no date edit: do not format/parse or truncate the original timestamp.
    var selectedTimestamp by rememberSaveable(transaction?.id) { mutableStateOf<Long?>(null) }
    var showDatePicker by rememberSaveable(transaction?.id) { mutableStateOf(false) }
    val currentSaving by rememberUpdatedState(saving)
    val displayedTimestamp = selectedTimestamp ?: originalTimestamp
    val context = LocalContext.current
    val datePicker = remember(context, transaction?.id) {
        DatePickerDialog(context)
    }
    DisposableEffect(datePicker) {
        onDispose { datePicker.dismiss() }
    }
    LaunchedEffect(showDatePicker, saving) {
        if (showDatePicker && !saving) {
            val date = Calendar.getInstance().apply { timeInMillis = displayedTimestamp }
            datePicker.updateDate(date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH))
            datePicker.setOnDateSetListener { _, year, month, day ->
                if (!currentSaving) selectedTimestamp = TransactionDates.onSelectedDate(originalTimestamp, year, month, day)
                showDatePicker = false
            }
            datePicker.setOnDismissListener { showDatePicker = false }
            datePicker.show()
        } else {
            datePicker.dismiss()
            showDatePicker = false
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !currentSaving }
    )
    val categoryType = if (type == TxType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val validCategories = categories.filter { it.type == categoryType }
    val amount = amountText.toDoubleOrNull()
    val valid = amount != null && amount.isFinite() && amount > 0 && description.isNotBlank() &&
        validCategories.any { it.id == categoryId } && wallets.any { it.id == walletId }

    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = sheetState,
        dragHandle = { if (!saving) BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 680.dp)
                    .imePadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (transaction == null) "记一笔" else "编辑账单", style = MaterialTheme.typography.titleLarge)
                Text("每一笔日常，都值得好好记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RowTypeSelector(type, enabled = !saving) { next ->
                    type = next
                    val nextCategoryType = if (next == TxType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                    if (categories.none { it.id == categoryId && it.type == nextCategoryType }) categoryId = ""
                }
                OutlinedTextField(
                    value = amountText, onValueChange = { amountText = it }, label = { Text("金额") },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.headlineMedium,
                    prefix = { Text("¥", style = MaterialTheme.typography.titleLarge) },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, enabled = !saving,
                    isError = amount == null || !amount.isFinite() || amount <= 0
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it }, label = { Text("描述") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving
                )
                // Recreate selectors when saving starts so a previously opened menu cannot stay interactive.
                key(saving, type) {
                    QingjiCategoryPicker(validCategories, categoryId, enabled = !saving) { categoryId = it }
                    SelectionField(
                        label = "支付账户", options = wallets, selected = wallets.firstOrNull { it.id == walletId },
                        optionLabel = { it.name }, onSelect = { if (!saving) walletId = it.id }, enabled = !saving
                    )
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(), enabled = !saving,
                    onClick = { showDatePicker = true }
                ) {
                    Text("日期：${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(displayedTimestamp))} · 更改")
                }
                if (transaction != null) {
                    Text("仅更改日期，保留原时分秒；不更改则保留原发生时间。", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (validCategories.isEmpty() || wallets.isEmpty()) {
                    Text("开始记账前，先准备好分类和支付账户。设置完成后，再回来记录这一笔。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (validCategories.isEmpty()) {
                    Text("当前类型没有可选分类，请先创建分类。", color = MaterialTheme.colorScheme.error)
                    if (onManageCategories != null) {
                        OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !saving, onClick = onManageCategories) {
                            Text("管理分类 · 创建${if (type == TxType.INCOME) "收入" else "支出"}分类")
                        }
                    } else {
                        Text("请先到分类管理添加分类，再返回记账。", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (wallets.isEmpty()) {
                    Text("没有可选账户，请先创建支付账户。", color = MaterialTheme.colorScheme.error)
                    if (onManageWallets != null) {
                        OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !saving, onClick = onManageWallets) {
                            Text("管理账户 · 创建支付账户")
                        }
                    } else {
                        Text("请先到「账户」添加支付账户，再返回记账。", style = MaterialTheme.typography.bodySmall)
                    }
                }
            Button(modifier = Modifier.fillMaxWidth(), enabled = valid && !saving, onClick = {
                if (saving || !valid) return@Button
                val safeAmount = amount?.takeIf { it.isFinite() && it > 0 } ?: return@Button
                val now = System.currentTimeMillis()
                val timestamp = selectedTimestamp ?: transaction?.timestamp ?: now
                val edited = transaction?.copy(
                    amount = safeAmount,
                    type = type,
                    categoryId = categoryId,
                    walletId = walletId,
                    description = description.trim(),
                    timestamp = timestamp,
                    isVerified = true,
                    updatedAt = now
                ) ?: Transaction(
                    id = draftId,
                    amount = safeAmount,
                    type = type,
                    categoryId = categoryId,
                    walletId = walletId,
                    description = description.trim(),
                    timestamp = timestamp,
                    rawSource = "",
                    confidenceScore = 0f,
                    isAutoClassified = false,
                    isVerified = true,
                    createdAt = now,
                    updatedAt = now
                )
                onSave(edited)
            }) { Text(if (saving) "保存中…" else "保存账单") }
            TextButton(modifier = Modifier.fillMaxWidth(), enabled = !saving, onClick = onDismiss) { Text("取消") }
            }
        }
    }
}

@Composable
private fun RowTypeSelector(type: TxType, enabled: Boolean, onSelect: (TxType) -> Unit) {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.FilterChip(
            selected = type == TxType.EXPENSE, onClick = { onSelect(TxType.EXPENSE) },
            label = { Text("支出") }, enabled = enabled
        )
        androidx.compose.material3.FilterChip(
            selected = type == TxType.INCOME, onClick = { onSelect(TxType.INCOME) },
            label = { Text("收入") }, enabled = enabled
        )
    }
}
