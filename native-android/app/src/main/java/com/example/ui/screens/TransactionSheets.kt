package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddManualTransactionSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        amount: Double,
        type: TransactionType,
        merchant: String,
        categoryId: Long,
        accountLabel: String,
        sourceBank: String,
        timestamp: Long,
        tags: String,
        note: String,
        isTransfer: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.DEBIT) }
    var selectedCategoryId by remember { mutableLongStateOf(categories.firstOrNull()?.id ?: 1L) }
    var accountLabel by remember { mutableStateOf("CASH") }
    var sourceBank by remember { mutableStateOf("Cash") }
    var tags by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var isTransfer by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Cash / Manual Entry",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = SpaceGroteskFontFamily)
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = type == TransactionType.DEBIT,
                    onClick = { type = TransactionType.DEBIT },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Spend") }
                SegmentedButton(
                    selected = type == TransactionType.CREDIT,
                    onClick = { type = TransactionType.CREDIT },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Credit") }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_amount_input")
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Merchant / Description") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_merchant_input")
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sourceBank,
                    onValueChange = { sourceBank = it },
                    label = { Text("Source / Wallet") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    label = { Text("Account / Tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tags (comma separated)") },
                placeholder = { Text("office, lunch, reimbursable") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mark as Self-Transfer", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = isTransfer, onCheckedChange = { isTransfer = it })
            }

            val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onSave(
                        parsedAmount,
                        type,
                        merchant.trim().ifBlank { "Cash Entry" },
                        selectedCategoryId,
                        accountLabel.trim(),
                        sourceBank.trim(),
                        System.currentTimeMillis(),
                        tags.trim(),
                        note.trim(),
                        isTransfer
                    )
                    onDismiss()
                },
                enabled = parsedAmount > 0.0,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_save_button")
            ) {
                Text("Save Transaction")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    allDebits: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity, applyToMerchant: Boolean) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    onLinkRefund: (refundId: Long, debitId: Long?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var merchant by remember(transaction) { mutableStateOf(transaction.merchant) }
    var amountText by remember(transaction) { mutableStateOf(transaction.amount.toString()) }
    var categoryId by remember(transaction) { mutableLongStateOf(transaction.categoryId) }
    var tags by remember(transaction) { mutableStateOf(transaction.tags) }
    var note by remember(transaction) { mutableStateOf(transaction.note) }
    var isTransfer by remember(transaction) { mutableStateOf(transaction.isTransfer) }
    var applyRule by remember { mutableStateOf(false) }
    var showRefundPicker by remember { mutableStateOf(false) }

    val categoryChanged = categoryId != transaction.categoryId

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (transaction.type == "CREDIT") "Credit Details" else "Spend Details",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = SpaceGroteskFontFamily)
                    )
                    Text(
                        text = "${transaction.sourceBank} · ${Formatters.formatDateTime(transaction.timestamp)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        onDelete(transaction)
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Merchant") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = categoryId == cat.id,
                        onClick = { categoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            if (categoryChanged || applyRule) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = applyRule,
                        onCheckedChange = { applyRule = it },
                        modifier = Modifier.testTag("apply_merchant_rule_checkbox")
                    )
                    Text(
                        text = "Apply to all future transactions from \"${merchant.ifBlank { transaction.merchant }}\"",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tags (comma separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Column {
                            Text("Mark as Transfer", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Exclude from total expenses",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = isTransfer, onCheckedChange = { isTransfer = it })
                }
            }

            // Refund linking for CREDIT transactions
            if (transaction.type == "CREDIT") {
                val linkedDebit = allDebits.firstOrNull { it.id == transaction.linkedRefundToId }
                OutlinedButton(
                    onClick = { showRefundPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text(
                        if (linkedDebit != null) {
                            "Refund linked to ${linkedDebit.merchant} (${Formatters.formatInr(linkedDebit.amount)})"
                        } else {
                            "Link as Refund to a Spend"
                        }
                    )
                }
            }

            if (transaction.referenceId.isNotBlank() || transaction.rawMessage.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (transaction.referenceId.isNotBlank()) {
                            Text(
                                text = "REF: ${transaction.referenceId}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (transaction.accountLastDigits.isNotBlank()) {
                            Text(
                                text = "ACCOUNT: XX${transaction.accountLastDigits}  ·  SOURCE: ${transaction.sourceType}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (transaction.rawMessage.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = transaction.rawMessage,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val updatedAmount = amountText.toDoubleOrNull() ?: transaction.amount
                    onSave(
                        transaction.copy(
                            merchant = merchant.trim().ifBlank { transaction.merchant },
                            amount = updatedAmount,
                            categoryId = categoryId,
                            tags = tags.trim(),
                            note = note.trim(),
                            isTransfer = isTransfer
                        ),
                        applyRule
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_save_button")
            ) {
                Text("Save Changes")
            }
        }
    }

    if (showRefundPicker) {
        AlertDialog(
            onDismissRequest = { showRefundPicker = false },
            title = { Text("Link Refund to Original Spend") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (transaction.linkedRefundToId != null) {
                        OutlinedButton(
                            onClick = {
                                onLinkRefund(transaction.id, null)
                                showRefundPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Unlink Current Refund") }
                    }
                    allDebits.take(15).forEach { debit ->
                        Surface(
                            onClick = {
                                onLinkRefund(transaction.id, debit.id)
                                showRefundPicker = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(debit.merchant, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        Formatters.formatShortDate(debit.timestamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    Formatters.formatInr(debit.amount),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRefundPicker = false }) { Text("Close") }
            }
        )
    }
}
