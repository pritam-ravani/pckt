package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.TransactionEntity
import com.example.domain.parser.PaymentModeHelper
import com.example.ui.KoshUiState
import com.example.ui.TransactionFilter
import com.example.ui.components.CategoryIcons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

@Composable
fun TransactionsScreen(
    uiState: KoshUiState,
    filter: TransactionFilter,
    filteredTransactions: List<TransactionEntity>,
    onUpdateFilter: ((TransactionFilter) -> TransactionFilter) -> Unit,
    onResetFilter: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onAssignCategory: (TransactionEntity, categoryId: Long, rememberForMerchant: Boolean) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onAddManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    var categoryEditTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val hasActiveFilter = filter.query.isNotBlank() ||
        filter.type != "ALL" ||
        filter.categoryId != null ||
        filter.noCategoryOnly ||
        filter.bankFilter != null ||
        filter.paymentModeFilter != null ||
        filter.merchantFilter != null ||
        filter.tagFilter.isNotBlank() ||
        filter.dateRangeDays != null ||
        filter.hideTransfers

    val filteredSpendTotal = remember(filteredTransactions, uiState.refundAmountsByDebitId) {
        filteredTransactions
            .filter { it.type == "DEBIT" && !it.isTransfer }
            .sumOf { (it.amount - (uiState.refundAmountsByDebitId[it.id] ?: 0.0)).coerceAtLeast(0.0) }
    }

    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val headerBg = if (isDark) Color(0x1EFFFFFF) else Color(0xB3E9F3EF)
    val dividerColor = if (isDark) Color(0xFF253732) else Color(0xFFE3ECE8)
    val matrixScrollState = rememberScrollState()
    val ledgerScrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = SpaceGroteskFontFamily),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${filteredTransactions.size} unique SMS / entries · Spend ${Formatters.formatInr(filteredSpendTotal)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = onResetFilter,
                            modifier = Modifier.testTag("activity_reset_filters")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterListOff,
                                contentDescription = "Reset filters",
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            Text("Reset")
                        }
                    }
                }
            }

            // Search input
            item {
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_transactions_input"),
                    placeholder = { Text("Search merchant, bank, ref ID, category…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filter.query.isNotBlank()) {
                            IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            // Filter Row 1: Type + Payment Mode (UPI / PhonePe, Card, Cash, Bank)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter.type == "ALL" && filter.paymentModeFilter == null,
                            onClick = { onUpdateFilter { it.copy(type = "ALL", paymentModeFilter = null) } },
                            label = { Text("All") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter.type == "DEBIT",
                            onClick = { onUpdateFilter { it.copy(type = if (it.type == "DEBIT") "ALL" else "DEBIT") } },
                            label = { Text("Spend") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter.type == "CREDIT",
                            onClick = { onUpdateFilter { it.copy(type = if (it.type == "CREDIT") "ALL" else "CREDIT") } },
                            label = { Text("Credit") }
                        )
                    }
                    items(listOf("UPI / PhonePe", "Card", "Cash", "Bank")) { mode ->
                        FilterChip(
                            selected = filter.paymentModeFilter == mode,
                            onClick = {
                                onUpdateFilter {
                                    it.copy(paymentModeFilter = if (it.paymentModeFilter == mode) null else mode)
                                }
                            },
                            label = { Text(mode) }
                        )
                    }
                }
            }

            // Filter Row 2: Merchants (Amazon, Zepto, Blinkit, etc.) + No Category + All Categories
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter.noCategoryOnly,
                            onClick = {
                                onUpdateFilter {
                                    it.copy(noCategoryOnly = !it.noCategoryOnly, categoryId = null)
                                }
                            },
                            label = { Text("No Category") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("filter_no_category")
                        )
                    }
                    items(uiState.availableMerchants) { merchant ->
                        FilterChip(
                            selected = filter.merchantFilter.equals(merchant, ignoreCase = true),
                            onClick = {
                                onUpdateFilter {
                                    it.copy(
                                        merchantFilter = if (it.merchantFilter.equals(merchant, ignoreCase = true)) null else merchant
                                    )
                                }
                            },
                            label = { Text(merchant) }
                        )
                    }
                    items(uiState.categories.filter { it.id != uiState.otherCategoryId }) { cat ->
                        FilterChip(
                            selected = !filter.noCategoryOnly && filter.categoryId == cat.id,
                            onClick = {
                                onUpdateFilter {
                                    it.copy(
                                        categoryId = if (it.categoryId == cat.id) null else cat.id,
                                        noCategoryOnly = false
                                    )
                                }
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            // TABLE 1: Bank-wise Spend Matrix (columns = banks)
            if (uiState.bankMatrixColumns.isNotEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(modifier = Modifier.padding(top = 14.dp, bottom = 10.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = "Bank-wise Spend Table",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Columns show spend per bank · Tap a bank header to filter",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            val bankCols = uiState.bankMatrixColumns
                            val catColW = 112.dp
                            val bankColW = 88.dp
                            val totalColW = 88.dp

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(matrixScrollState)
                            ) {
                                Column {
                                    // Header Row with Banks as Columns
                                    Row(
                                        modifier = Modifier
                                            .background(headerBg)
                                            .padding(vertical = 9.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "CATEGORY",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(catColW)
                                        )
                                        bankCols.forEach { bank ->
                                            val isSelectedBank = filter.bankFilter == bank
                                            Box(
                                                modifier = Modifier
                                                    .width(bankColW)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (isSelectedBank) MaterialTheme.colorScheme.primaryContainer
                                                        else Color.Transparent
                                                    )
                                                    .clickable {
                                                        onUpdateFilter {
                                                            it.copy(bankFilter = if (it.bankFilter == bank) null else bank)
                                                        }
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                Text(
                                                    text = bank.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isSelectedBank) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = "TOTAL",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(totalColW)
                                        )
                                    }

                                    HorizontalDivider(color = dividerColor)

                                    uiState.bankMatrixRows.forEachIndexed { idx, row ->
                                        Row(
                                            modifier = Modifier
                                                .padding(vertical = 9.dp, horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = row.label,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (row.label == "No Category") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.width(catColW)
                                            )
                                            bankCols.forEach { bank ->
                                                val amt = row.amountByBank[bank] ?: 0.0
                                                Text(
                                                    text = if (amt > 0.0) Formatters.formatCompactInr(amt) else "—",
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = if (amt > 0.0) FontWeight.Medium else FontWeight.Normal
                                                    ),
                                                    color = if (amt > 0.0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.width(bankColW)
                                                )
                                            }
                                            Text(
                                                text = Formatters.formatCompactInr(row.total),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = SpaceGroteskFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.width(totalColW)
                                            )
                                        }
                                        if (idx < uiState.bankMatrixRows.lastIndex) {
                                            HorizontalDivider(
                                                color = dividerColor,
                                                thickness = 0.75.dp,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        }
                                    }

                                    // Total Footer Row
                                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), thickness = 1.dp)
                                    val grandTotal = uiState.bankMatrixTotals.values.sum()
                                    Row(
                                        modifier = Modifier
                                            .background(headerBg.copy(alpha = 0.65f))
                                            .padding(vertical = 10.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "TOTAL SPEND",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.width(catColW)
                                        )
                                        bankCols.forEach { bank ->
                                            val totalBank = uiState.bankMatrixTotals[bank] ?: 0.0
                                            Text(
                                                text = Formatters.formatCompactInr(totalBank),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = SpaceGroteskFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.width(bankColW)
                                            )
                                        }
                                        Text(
                                            text = Formatters.formatCompactInr(grandTotal),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(totalColW)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TABLE 2: Date-wise SMS Readings Table
            item {
                if (filteredTransactions.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.TableChart,
                        title = "No matching SMS entries",
                        subtitle = if (hasActiveFilter) {
                            "Clear a filter chip or search query to see all readings."
                        } else {
                            "Sync your SMS inbox, paste bank alerts, or tap + to add cash spend."
                        },
                        actionLabel = if (hasActiveFilter) "Reset Filters" else "Add Cash Entry",
                        onAction = if (hasActiveFilter) onResetFilter else onAddManual
                    )
                } else {
                    val dateColW = 78.dp
                    val merchantColW = 132.dp
                    val bankColW = 104.dp
                    val catColW = 118.dp
                    val amtColW = 84.dp

                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = "Date-wise SMS & Spend Table",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap any category to edit & remember for future messages · Swipe table sideways for all columns",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(ledgerScrollState)
                            ) {
                                Column {
                                    // Table Header
                                    Row(
                                        modifier = Modifier
                                            .background(headerBg)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "DATE",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(dateColW)
                                        )
                                        Text(
                                            text = "MERCHANT / MSG",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(merchantColW)
                                        )
                                        Text(
                                            text = "BANK / MODE",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(bankColW)
                                        )
                                        Text(
                                            text = "CATEGORY",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(catColW)
                                        )
                                        Text(
                                            text = "AMOUNT",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(amtColW)
                                        )
                                    }
                                    HorizontalDivider(color = dividerColor)

                                    val sortedByDate = remember(filteredTransactions) {
                                        filteredTransactions.sortedByDescending { it.timestamp }
                                    }

                                    sortedByDate.forEachIndexed { idx, tx ->
                                        val cat = uiState.categoriesById[tx.categoryId]
                                        val isUnknownCat = tx.categoryId == uiState.otherCategoryId || cat == null
                                        val displayCat = if (isUnknownCat) "No Category" else cat!!.name
                                        val catColor = if (isUnknownCat) Color(0xFFD97706) else Color(cat!!.colorHex)
                                        val mode = PaymentModeHelper.classify(tx)
                                        val shortMode = if (mode.label.startsWith("Bank")) "Bank" else mode.label
                                        val isCredit = tx.type == "CREDIT"

                                        Row(
                                            modifier = Modifier
                                                .clickable { onTransactionClick(tx) }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Date cell
                                            Column(modifier = Modifier.width(dateColW)) {
                                                Text(
                                                    text = Formatters.formatShortDate(tx.timestamp),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = tx.sourceType.lowercase().replaceFirstChar { it.uppercase() },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }

                                            // Merchant cell
                                            Column(modifier = Modifier.width(merchantColW).padding(end = 6.dp)) {
                                                Text(
                                                    text = PaymentModeHelper.canonicalMerchantName(tx.merchant),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = tx.merchant,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            // Bank / Mode cell
                                            Column(modifier = Modifier.width(bankColW).padding(end = 6.dp)) {
                                                Text(
                                                    text = tx.sourceBank,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(shortMode)
                                                        if (tx.accountLastDigits.isNotBlank()) {
                                                            append(" · ")
                                                            append(tx.accountLastDigits)
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            // Tappable Category cell (edits & remembers for future)
                                            Box(
                                                modifier = Modifier.width(catColW).padding(end = 6.dp)
                                            ) {
                                                Surface(
                                                    onClick = { categoryEditTx = tx },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = catColor.copy(alpha = if (isUnknownCat) 0.16f else 0.12f),
                                                    modifier = Modifier
                                                        .heightIn(min = 36.dp)
                                                        .testTag("edit_cat_tx_${tx.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = displayCat,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = catColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Rounded.Edit,
                                                            contentDescription = "Edit category",
                                                            tint = catColor,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            // Amount cell
                                            Text(
                                                text = (if (isCredit) "+" else "−") + Formatters.formatInr(tx.amount),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = SpaceGroteskFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (isCredit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.End,
                                                maxLines = 1,
                                                modifier = Modifier.width(amtColW)
                                            )
                                        }
                                        if (idx < sortedByDate.lastIndex) {
                                            HorizontalDivider(
                                                color = dividerColor,
                                                thickness = 0.75.dp,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddManual,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_transaction")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add manual spend")
        }
    }

    // Quick Category Picker Dialog (Remembers for all future messages by default)
    categoryEditTx?.let { tx ->
        QuickCategoryEditorDialog(
            transaction = tx,
            categories = uiState.categories,
            onDismiss = { categoryEditTx = null },
            onSave = { categoryId, rememberRule ->
                onAssignCategory(tx, categoryId, rememberRule)
                categoryEditTx = null
            }
        )
    }
}

@Composable
private fun QuickCategoryEditorDialog(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long, rememberForMerchant: Boolean) -> Unit
) {
    var selectedId by remember(transaction) { mutableLongStateOf(transaction.categoryId) }
    var rememberRule by remember(transaction) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Category",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = SpaceGroteskFontFamily)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Merchant: ${transaction.merchant} (${Formatters.formatInr(transaction.amount)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                categories.forEach { cat ->
                    val isSel = cat.id == selectedId
                    val catColor = Color(cat.colorHex)
                    Surface(
                        onClick = { selectedId = cat.id },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) catColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = CategoryIcons.resolve(cat.iconKey),
                                contentDescription = cat.name,
                                tint = catColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSel) {
                                Text(
                                    text = "Selected",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = catColor
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { rememberRule = !rememberRule }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberRule,
                        onCheckedChange = { rememberRule = it }
                    )
                    Text(
                        text = "Remember for all past & future transactions from \"${transaction.merchant}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedId, rememberRule) },
                modifier = Modifier.testTag("quick_cat_save_button")
            ) {
                Text("Save & Remember")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
