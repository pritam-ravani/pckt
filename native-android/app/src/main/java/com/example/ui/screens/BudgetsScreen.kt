package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.BudgetEntity
import com.example.ui.KoshUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

@Composable
fun BudgetsScreen(
    uiState: KoshUiState,
    onUpsertBudget: (categoryId: Long?, limit: Double) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onOpenDuplicates: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingCategoryId by remember { mutableStateOf<Long?>(null) }
    var editingLimitText by remember { mutableStateOf("") }

    val overallBudget = uiState.budgets.firstOrNull { it.categoryId == null }
    val categoryBudgets = uiState.budgets.filter { it.categoryId != null }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Budgets & Accounts",
                    style = MaterialTheme.typography.headlineLarge.copy(fontFamily = SpaceGroteskFontFamily),
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = {
                        editingCategoryId = null
                        editingLimitText = ""
                        showBudgetDialog = true
                    },
                    modifier = Modifier.testTag("add_budget_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add budget")
                }
            }
        }

        // Overall Monthly Budget Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Overall Monthly Budget",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGroteskFontFamily)
                            )
                            Text(
                                text = Formatters.monthLabel(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                editingCategoryId = null
                                editingLimitText = overallBudget?.monthlyLimit?.toInt()?.toString().orEmpty()
                                showBudgetDialog = true
                            }
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (overallBudget != null) "Edit" else "Set")
                        }
                    }

                    if (overallBudget != null && overallBudget.monthlyLimit > 0.0) {
                        val ratio = (uiState.monthSpentNet / overallBudget.monthlyLimit).toFloat().coerceIn(0f, 1f)
                        val pct = ((uiState.monthSpentNet / overallBudget.monthlyLimit) * 100).toInt()
                        val statusColor = when {
                            pct >= 100 -> MaterialTheme.colorScheme.error
                            pct >= 80 -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${Formatters.formatInr(uiState.monthSpentNet)} / ${Formatters.formatInr(overallBudget.monthlyLimit)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelLarge,
                                color = statusColor
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )
                        if (pct >= 80) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (pct >= 100) "Monthly limit exceeded" else "Approaching 80%+ monthly threshold",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Set a monthly cap to track remaining spend and receive 80% / 100% alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Category Budgets
        item {
            SectionHeader(
                title = "Category Budgets",
                actionLabel = "Add",
                onActionClick = {
                    editingCategoryId = uiState.categories.firstOrNull { it.isExpense }?.id
                    editingLimitText = ""
                    showBudgetDialog = true
                }
            )
        }

        if (categoryBudgets.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Savings,
                    title = "No category budgets yet",
                    subtitle = "Cap spending on Food, Shopping, or Travel individually."
                )
            }
        } else {
            items(categoryBudgets, key = { it.id }) { budget ->
                val cat = uiState.categoriesById[budget.categoryId]
                val spent = uiState.monthCategoryBreakdown.firstOrNull { it.category.id == budget.categoryId }?.amount ?: 0.0
                val ratio = (spent / budget.monthlyLimit).toFloat().coerceIn(0f, 1f)
                val pct = ((spent / budget.monthlyLimit) * 100).toInt()
                val statusColor = when {
                    pct >= 100 -> MaterialTheme.colorScheme.error
                    pct >= 80 -> MaterialTheme.colorScheme.secondary
                    else -> Color(cat?.colorHex ?: 0xFF10B981)
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat?.name ?: "Category", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Formatters.formatInr(spent)} of ${Formatters.formatInr(budget.monthlyLimit)} · $pct%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteBudget(budget) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Remove budget",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        // Duplicates shortcut
        if (uiState.duplicatePairs.isNotEmpty()) {
            item {
                Surface(
                    onClick = onOpenDuplicates,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FileCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "${uiState.duplicatePairs.size} duplicate pair(s) awaiting review",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text("Open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }

        // Accounts & Cards Breakdown
        item {
            SectionHeader(title = "Accounts & Cards")
        }

        if (uiState.accountSummaries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalance,
                    title = "No accounts detected",
                    subtitle = "Accounts are automatically grouped by bank name and last digits once transactions are imported."
                )
            }
        } else {
            items(uiState.accountSummaries, key = { "${it.bank}_${it.accountDigits}" }) { acc ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.AccountBalance,
                                        contentDescription = acc.bank,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(acc.bank, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "XX${acc.accountDigits} · ${acc.count} txn",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Spent ${Formatters.formatInr(acc.totalDebit)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            if (acc.totalCredit > 0.0) {
                                Text(
                                    text = "+${Formatters.formatCompactInr(acc.totalCredit)} in",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("Set Monthly Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Scope", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = editingCategoryId == null,
                                onClick = { editingCategoryId = null },
                                label = { Text("Overall") }
                            )
                        }
                        items(uiState.categories.filter { it.isExpense }) { cat ->
                            FilterChip(
                                selected = editingCategoryId == cat.id,
                                onClick = { editingCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editingLimitText,
                        onValueChange = { editingLimitText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Monthly Limit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val limit = editingLimitText.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onUpsertBudget(editingCategoryId, limit)
                        showBudgetDialog = false
                    },
                    enabled = limit > 0.0
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") }
            }
        )
    }
}
