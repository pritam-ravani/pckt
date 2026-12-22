package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.KoshApp
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.DuplicateCandidateEntity
import com.example.data.db.MerchantRuleEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSource
import com.example.data.db.TransactionType
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.UserPreferences
import com.example.domain.parser.ParsedTransaction
import com.example.domain.parser.TransactionParser
import com.example.service.SmsInboxScanner
import com.example.service.SmsSyncWorker
import com.example.service.SyncProgress
import com.example.util.BudgetNotifier
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AnalyticsPeriod {
    LAST_MONTH, YEAR
}

data class CategoryBreakdown(
    val category: CategoryEntity,
    val amount: Double,
    val count: Int,
    val share: Float
)

data class PaymentModeBreakdown(
    val mode: com.example.domain.parser.PaymentMode,
    val amount: Double,
    val count: Int,
    val share: Float
)

data class MerchantSummary(
    val merchant: String,
    val primaryBank: String,
    val paymentModeLabel: String,
    val amount: Double,
    val count: Int,
    val share: Float
)

data class AccountSummary(
    val bank: String,
    val accountDigits: String,
    val totalDebit: Double,
    val totalCredit: Double,
    val count: Int
)

data class DuplicatePair(
    val candidate: DuplicateCandidateEntity,
    val txA: TransactionEntity,
    val txB: TransactionEntity
)

data class TransactionFilter(
    val query: String = "",
    val type: String = "ALL", // ALL, DEBIT (Spend), CREDIT
    val categoryId: Long? = null,
    val noCategoryOnly: Boolean = false,
    val bankFilter: String? = null,
    val paymentModeFilter: String? = null, // UPI, Card, Cash, Bank
    val merchantFilter: String? = null, // e.g., Amazon, Zepto, Blinkit
    val tagFilter: String = "",
    val dateRangeDays: Int? = null, // null = All, 7, 30, 90
    val hideTransfers: Boolean = false
)

data class BankMatrixRow(
    val label: String,
    val amountByBank: Map<String, Double>,
    val total: Double
)

data class KoshUiState(
    val transactions: List<TransactionEntity> = emptyList(),
    val selectedMonthKey: String = Formatters.currentMonthKey(),
    val availableMonthKeys: List<String> = listOf(Formatters.currentMonthKey()),
    val selectedMonthTransactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val otherCategoryId: Long? = null,
    val merchantRules: List<MerchantRuleEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val duplicatePairs: List<DuplicatePair> = emptyList(),
    val refundAmountsByDebitId: Map<Long, Double> = emptyMap(),
    val monthSpentNet: Double = 0.0,
    val monthCreditNet: Double = 0.0,
    val monthSpendCount: Int = 0,
    val overallBudgetLimit: Double = 0.0,
    val monthCategoryBreakdown: List<CategoryBreakdown> = emptyList(),
    val paymentModeBreakdown: List<PaymentModeBreakdown> = emptyList(),
    val merchantSummaries: List<MerchantSummary> = emptyList(),
    val accountSummaries: List<AccountSummary> = emptyList(),
    val bankMatrixColumns: List<String> = emptyList(),
    val bankMatrixRows: List<BankMatrixRow> = emptyList(),
    val bankMatrixTotals: Map<String, Double> = emptyMap(),
    val recurringTransactions: List<TransactionEntity> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val availableBanks: List<String> = emptyList(),
    val availableMerchants: List<String> = emptyList(),
    val prefs: UserPreferences = UserPreferences(),
    val syncProgress: SyncProgress = SyncProgress(),
    val statusMessage: String? = null,
    val isUnlocked: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KoshApp
    private val repository = app.repository
    private val preferences = app.preferences

    private val _syncProgress = MutableStateFlow(SyncProgress())
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _filter = MutableStateFlow(TransactionFilter())
    val filter: StateFlow<TransactionFilter> = _filter.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(Formatters.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _isUnlocked = MutableStateFlow(true)
    private var initialLockChecked = false

    private val baseDataFlow = combine(
        repository.activeTransactions,
        repository.categories,
        repository.merchantRules,
        repository.budgets,
        repository.pendingDuplicates
    ) { txs, cats, rules, budgets, dups ->
        BaseDbBundle(txs, cats, rules, budgets, dups)
    }

    private val controlFlow = combine(
        preferences.preferencesFlow,
        _syncProgress,
        _statusMessage,
        _isUnlocked,
        _selectedMonthKey
    ) { prefs, sync, status, unlocked, monthKey ->
        ControlBundle(prefs, sync, status, unlocked, monthKey)
    }

    private data class ControlBundle(
        val prefs: UserPreferences,
        val sync: SyncProgress,
        val status: String?,
        val unlocked: Boolean,
        val selectedMonthKey: String
    )

    val uiState: StateFlow<KoshUiState> = combine(
        baseDataFlow,
        controlFlow
    ) { bundle, ctrl ->
        val prefs = ctrl.prefs
        val sync = ctrl.sync
        val status = ctrl.status
        val unlocked = ctrl.unlocked
        val activeMonthKey = ctrl.selectedMonthKey
        if (!initialLockChecked) {
            initialLockChecked = true
            if (prefs.biometricLockEnabled) {
                _isUnlocked.value = false
            }
        }

        val catsById = bundle.categories.associateBy { it.id }
        val txById = bundle.transactions.associateBy { it.id }

        val duplicatePairs = bundle.duplicates.mapNotNull { cand ->
            val a = txById[cand.transactionIdA] ?: return@mapNotNull null
            val b = txById[cand.transactionIdB] ?: return@mapNotNull null
            DuplicatePair(cand, a, b)
        }

        // Prevent duplicate entries from ever double-counting in UI lists, totals, or tables
        val suppressedDupIds = mutableSetOf<Long>()
        for (pair in duplicatePairs) {
            if (pair.candidate.confidence >= 0.78f) {
                // Keep the richer / earlier record, suppress the secondary duplicate in display
                suppressedDupIds.add(pair.txB.id)
            }
        }
        val seenRefAmount = mutableSetOf<String>()
        val dedupedTransactions = bundle.transactions.filter { tx ->
            if (tx.id in suppressedDupIds) return@filter false
            if (tx.referenceId.isNotBlank()) {
                val key = "${tx.type}|${tx.referenceId.trim().lowercase()}|${"%.2f".format(java.util.Locale.US, tx.amount)}"
                if (!seenRefAmount.add(key)) return@filter false
            }
            true
        }

        // Map refunds linked to debits
        val refundsByDebit = dedupedTransactions
            .filter { it.type == "CREDIT" && it.linkedRefundToId != null }
            .groupBy { it.linkedRefundToId!! }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        val otherCategoryId = bundle.categories
            .firstOrNull { it.name.equals(com.example.data.db.DefaultCategories.OTHER, ignoreCase = true) }?.id

        // Available month keys: current month + last 11 months + any month present in transactions
        val rollingMonths = (0..11).map { offset ->
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.DAY_OF_MONTH, 1)
                add(java.util.Calendar.MONTH, -offset)
            }
            Formatters.currentMonthKey(cal.timeInMillis)
        }
        val txMonthKeys = dedupedTransactions.map { Formatters.currentMonthKey(it.timestamp) }
        val availableMonths = (rollingMonths + txMonthKeys + activeMonthKey)
            .distinct()
            .sortedDescending()

        val monthTxs = dedupedTransactions.filter { Formatters.currentMonthKey(it.timestamp) == activeMonthKey }
        val monthSpendTxs = monthTxs.filter { it.type == "DEBIT" && !it.isTransfer }

        // Net spend excludes transfers and subtracts linked refunds
        val monthSpendNet = monthSpendTxs
            .sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) }

        val monthCreditNet = monthTxs
            .filter { it.type == "CREDIT" && !it.isTransfer && it.linkedRefundToId == null }
            .sumOf { it.amount }

        val allSpendTxs = dedupedTransactions.filter { it.type == "DEBIT" && !it.isTransfer }
        val allSpendTotal = allSpendTxs
            .sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) }

        val catTotals = monthSpendTxs
            .groupBy { it.categoryId }
            .mapNotNull { (catId, list) ->
                val cat = catsById[catId] ?: return@mapNotNull null
                val netSum = list.sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) }
                if (netSum <= 0.0) return@mapNotNull null
                CategoryBreakdown(
                    category = cat,
                    amount = netSum,
                    count = list.size,
                    share = if (monthSpendNet > 0.0) (netSum / monthSpendNet).toFloat() else 0f
                )
            }
            .sortedByDescending { it.amount }

        val paymentModeBreakdown = allSpendTxs
            .groupBy { com.example.domain.parser.PaymentModeHelper.classify(it) }
            .map { (mode, list) ->
                val net = list.sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) }
                PaymentModeBreakdown(
                    mode = mode,
                    amount = net,
                    count = list.size,
                    share = if (allSpendTotal > 0.0) (net / allSpendTotal).toFloat() else 0f
                )
            }
            .sortedByDescending { it.amount }

        val merchantSummaries = allSpendTxs
            .groupBy { com.example.domain.parser.PaymentModeHelper.canonicalMerchantName(it.merchant) }
            .map { (canonicalName, list) ->
                val net = list.sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) }
                val primaryBank = list.groupingBy { it.sourceBank }.eachCount().maxByOrNull { it.value }?.key ?: "Bank"
                val primaryMode = list
                    .groupingBy { com.example.domain.parser.PaymentModeHelper.classify(it).label }
                    .eachCount().maxByOrNull { it.value }?.key ?: "UPI"
                MerchantSummary(
                    merchant = canonicalName,
                    primaryBank = primaryBank,
                    paymentModeLabel = if (primaryMode.startsWith("Bank")) "Bank" else primaryMode,
                    amount = net,
                    count = list.size,
                    share = if (allSpendTotal > 0.0) (net / allSpendTotal).toFloat() else 0f
                )
            }
            .filter { it.amount > 0.0 }
            .sortedByDescending { it.amount }

        val accountSummaries = dedupedTransactions
            .filter { !it.isTransfer }
            .groupBy { it.sourceBank to it.accountLastDigits.ifBlank { "General" } }
            .map { (key, list) ->
                AccountSummary(
                    bank = key.first,
                    accountDigits = key.second,
                    totalDebit = list.filter { it.type == "DEBIT" }
                        .sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) },
                    totalCredit = list.filter { it.type == "CREDIT" && it.linkedRefundToId == null }
                        .sumOf { it.amount },
                    count = list.size
                )
            }
            .sortedByDescending { it.totalDebit }

        val bankMatrixColumns = allSpendTxs
            .map { it.sourceBank.ifBlank { "Bank" } }
            .distinct()
            .sorted()

        val bankMatrixRows = allSpendTxs
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val catName = if (catId == otherCategoryId || catsById[catId] == null) {
                    "No Category"
                } else {
                    catsById[catId]!!.name
                }
                val perBank = list
                    .groupBy { it.sourceBank.ifBlank { "Bank" } }
                    .mapValues { (_, bankTxs) ->
                        bankTxs.sumOf { (it.amount - (refundsByDebit[it.id] ?: 0.0)).coerceAtLeast(0.0) }
                    }
                BankMatrixRow(
                    label = catName,
                    amountByBank = perBank,
                    total = perBank.values.sum()
                )
            }
            .filter { it.total > 0.0 }
            .sortedByDescending { it.total }

        val bankMatrixTotals = bankMatrixColumns.associateWith { bank ->
            bankMatrixRows.sumOf { it.amountByBank[bank] ?: 0.0 }
        }

        val recurring = dedupedTransactions.filter { it.isRecurring && it.type == "DEBIT" }
        val tags = dedupedTransactions
            .flatMap { it.tags.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        val banks = dedupedTransactions
            .map { it.sourceBank }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        val merchants = (listOf("Amazon", "Zepto", "Blinkit", "Swiggy", "Zomato", "Flipkart") +
            dedupedTransactions.map { com.example.domain.parser.PaymentModeHelper.canonicalMerchantName(it.merchant) })
            .filter { it.isNotBlank() && it != "Other" }
            .distinct()

        KoshUiState(
            transactions = dedupedTransactions,
            selectedMonthKey = activeMonthKey,
            availableMonthKeys = availableMonths,
            selectedMonthTransactions = monthTxs,
            categories = bundle.categories,
            categoriesById = catsById,
            otherCategoryId = otherCategoryId,
            merchantRules = bundle.rules,
            budgets = bundle.budgets,
            duplicatePairs = duplicatePairs,
            refundAmountsByDebitId = refundsByDebit,
            monthSpentNet = monthSpendNet,
            monthCreditNet = monthCreditNet,
            monthSpendCount = monthSpendTxs.size,
            overallBudgetLimit = 0.0,
            monthCategoryBreakdown = catTotals,
            paymentModeBreakdown = paymentModeBreakdown,
            merchantSummaries = merchantSummaries,
            accountSummaries = accountSummaries,
            bankMatrixColumns = bankMatrixColumns,
            bankMatrixRows = bankMatrixRows,
            bankMatrixTotals = bankMatrixTotals,
            recurringTransactions = recurring,
            availableTags = tags,
            availableBanks = banks,
            availableMerchants = merchants,
            prefs = prefs,
            syncProgress = sync,
            statusMessage = status,
            isUnlocked = if (prefs.biometricLockEnabled) unlocked else true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KoshUiState()
    )

    private data class BaseDbBundle(
        val transactions: List<TransactionEntity>,
        val categories: List<CategoryEntity>,
        val rules: List<MerchantRuleEntity>,
        val budgets: List<BudgetEntity>,
        val duplicates: List<DuplicateCandidateEntity>
    )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(message: String) {
        _statusMessage.value = message
    }

    fun setUnlocked(unlocked: Boolean) {
        _isUnlocked.value = unlocked
    }

    fun updateFilter(transform: (TransactionFilter) -> TransactionFilter) {
        _filter.value = transform(_filter.value)
    }

    fun resetFilter() {
        _filter.value = TransactionFilter()
    }

    fun setSelectedMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun stepSelectedMonth(delta: Int) {
        val currentKey = _selectedMonthKey.value
        val parts = currentKey.split("-")
        if (parts.size != 2) return
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, parts[0].toIntOrNull() ?: return)
            set(java.util.Calendar.MONTH, (parts[1].toIntOrNull() ?: return) - 1)
            set(java.util.Calendar.DAY_OF_MONTH, 1)
            add(java.util.Calendar.MONTH, delta)
        }
        val nextKey = Formatters.currentMonthKey(cal.timeInMillis)
        val todayKey = Formatters.currentMonthKey()
        if (nextKey <= todayKey) {
            _selectedMonthKey.value = nextKey
        }
    }

    fun assignCategoryAndRemember(tx: TransactionEntity, categoryId: Long, rememberForMerchant: Boolean) {
        viewModelScope.launch {
            repository.updateTransaction(tx.copy(categoryId = categoryId), rememberForMerchant)
            val catName = uiState.value.categoriesById[categoryId]?.name ?: "Category"
            _statusMessage.value = if (rememberForMerchant) {
                "Set \"$catName\" & remembered for future ${tx.merchant} messages."
            } else {
                "Category updated to \"$catName\"."
            }
        }
    }

    fun filteredTransactions(state: KoshUiState, f: TransactionFilter): List<TransactionEntity> {
        val now = System.currentTimeMillis()
        val minTime = f.dateRangeDays?.let { now - it.toLong() * 24L * 60L * 60L * 1000L }
        val q = f.query.trim().lowercase()
        return state.transactions.filter { tx ->
            if (f.type != "ALL" && tx.type != f.type) return@filter false
            if (f.noCategoryOnly) {
                val isUnknown = tx.categoryId == state.otherCategoryId || state.categoriesById[tx.categoryId] == null
                if (!isUnknown) return@filter false
            } else if (f.categoryId != null && tx.categoryId != f.categoryId) {
                return@filter false
            }
            if (f.bankFilter != null && tx.sourceBank != f.bankFilter) return@filter false
            if (f.paymentModeFilter != null) {
                val modeLabel = com.example.domain.parser.PaymentModeHelper.classify(tx).label
                val shortMode = if (modeLabel.startsWith("Bank")) "Bank" else modeLabel
                val match = when (f.paymentModeFilter) {
                    "UPI / PhonePe" -> shortMode.equals("UPI", ignoreCase = true) ||
                        tx.sourceBank.contains("PhonePe", ignoreCase = true) ||
                        tx.rawMessage.contains("phonepe", ignoreCase = true)
                    else -> shortMode.equals(f.paymentModeFilter, ignoreCase = true)
                }
                if (!match) return@filter false
            }
            if (f.merchantFilter != null) {
                val canonical = com.example.domain.parser.PaymentModeHelper.canonicalMerchantName(tx.merchant)
                val matchesMerchant = canonical.equals(f.merchantFilter, ignoreCase = true) ||
                    tx.merchant.contains(f.merchantFilter, ignoreCase = true)
                if (!matchesMerchant) return@filter false
            }
            if (f.hideTransfers && tx.isTransfer) return@filter false
            if (f.tagFilter.isNotBlank() && !tx.tags.contains(f.tagFilter, ignoreCase = true)) return@filter false
            if (minTime != null && tx.timestamp < minTime) return@filter false
            if (q.isNotBlank()) {
                val catName = state.categoriesById[tx.categoryId]?.name.orEmpty()
                val modeLabel = com.example.domain.parser.PaymentModeHelper.classify(tx).label
                val matches = tx.merchant.lowercase().contains(q) ||
                    tx.sourceBank.lowercase().contains(q) ||
                    tx.accountLastDigits.lowercase().contains(q) ||
                    tx.referenceId.lowercase().contains(q) ||
                    tx.note.lowercase().contains(q) ||
                    tx.tags.lowercase().contains(q) ||
                    modeLabel.lowercase().contains(q) ||
                    catName.lowercase().contains(q)
                if (!matches) return@filter false
            }
            true
        }
    }

    fun syncSmsInbox(context: Context, daysBack: Int = uiState.value.prefs.defaultScanDays) {
        if (_syncProgress.value.isScanning) return
        if (!SmsInboxScanner.hasReadSmsPermission(context)) {
            _statusMessage.value = "SMS permission not granted. You can still use Quick Paste or Notification Capture."
            return
        }
        viewModelScope.launch {
            _syncProgress.value = SyncProgress(isScanning = true)
            val result = SmsInboxScanner.scanAndImport(
                context = context,
                repository = repository,
                daysBack = daysBack,
                onProgress = { progress ->
                    _syncProgress.value = progress
                }
            )
            if (result != null) {
                preferences.setLastSmsSyncTimestamp(System.currentTimeMillis())
                checkAndSendBudgetAlerts(context)
                val msg = buildString {
                    append("Synced ${result.insertedCount} new transaction")
                    if (result.insertedCount != 1) append("s")
                    if (result.duplicateFlaggedCount > 0) {
                        append(" · ${result.duplicateFlaggedCount} duplicate")
                        if (result.duplicateFlaggedCount != 1) append("s")
                        append(" flagged")
                    }
                }
                _statusMessage.value = msg
            } else {
                _statusMessage.value = "Could not read SMS inbox."
            }
        }
    }

    fun scheduleBackgroundSmsSync(context: Context, daysBack: Int = 90) {
        val req = OneTimeWorkRequestBuilder<SmsSyncWorker>()
            .setInputData(workDataOf(SmsSyncWorker.KEY_DAYS_BACK to daysBack))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(SmsSyncWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, req)
    }

    fun importPastedMessages(sender: String, rawText: String, onDone: (Int, Int) -> Unit) {
        viewModelScope.launch {
            val blocks = rawText
                .split(Regex("""\n\s*\n|---+"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val parsedList = mutableListOf<Pair<ParsedTransaction, TransactionSource>>()
            for (block in blocks) {
                val parsed = TransactionParser.parse(sender.ifBlank { "PASTE" }, block)
                if (parsed != null) {
                    parsedList.add(parsed to TransactionSource.PASTE)
                }
            }
            if (parsedList.isEmpty()) {
                _statusMessage.value = "No valid transaction alerts found in pasted text."
                onDone(0, 0)
                return@launch
            }
            val res = repository.ingestBatch(parsedList)
            checkAndSendBudgetAlerts(app)
            _statusMessage.value = "Imported ${res.insertedCount} transaction(s)" +
                if (res.duplicateFlaggedCount > 0) ", ${res.duplicateFlaggedCount} duplicate(s) flagged." else "."
            onDone(res.insertedCount, res.duplicateFlaggedCount)
        }
    }

    fun addManualTransaction(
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
    ) {
        viewModelScope.launch {
            repository.addManualTransaction(
                amount = amount,
                type = type,
                merchant = merchant,
                categoryId = categoryId,
                accountLabel = accountLabel,
                sourceBank = sourceBank,
                timestamp = timestamp,
                tags = tags,
                note = note,
                isTransfer = isTransfer
            )
            checkAndSendBudgetAlerts(app)
            _statusMessage.value = "Added ${Formatters.formatInr(amount)} transaction."
        }
    }

    fun updateTransaction(tx: TransactionEntity, applyCategoryToMerchant: Boolean) {
        viewModelScope.launch {
            repository.updateTransaction(tx, applyCategoryToMerchant)
            checkAndSendBudgetAlerts(app)
            _statusMessage.value = if (applyCategoryToMerchant) {
                "Updated & saved rule for ${tx.merchant}."
            } else {
                "Transaction updated."
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
            _statusMessage.value = "Transaction deleted."
        }
    }

    fun linkRefund(refundId: Long, originalDebitId: Long?) {
        viewModelScope.launch {
            repository.linkRefund(refundId, originalDebitId)
            _statusMessage.value = if (originalDebitId != null) {
                "Refund linked — net spending updated."
            } else {
                "Refund unlinked."
            }
        }
    }

    fun resolveDuplicateKeepOne(candidate: DuplicateCandidateEntity, keepId: Long) {
        viewModelScope.launch {
            repository.resolveDuplicateKeepOne(candidate, keepId)
            _statusMessage.value = "Kept selected transaction."
        }
    }

    fun resolveDuplicateKeepBoth(candidate: DuplicateCandidateEntity) {
        viewModelScope.launch {
            repository.resolveDuplicateKeepBoth(candidate)
            _statusMessage.value = "Marked as separate transactions."
        }
    }

    fun resolveDuplicateAutoMerge(candidate: DuplicateCandidateEntity) {
        viewModelScope.launch {
            repository.resolveDuplicateAutoMerge(candidate)
            _statusMessage.value = "Merged duplicate pair."
        }
    }

    fun autoMergeAllDuplicates() {
        viewModelScope.launch {
            repository.autoMergeAllPending()
            _statusMessage.value = "Auto-merged all pending duplicates."
        }
    }

    fun addCustomCategory(name: String, iconKey: String, colorHex: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCustomCategory(name, iconKey, colorHex)
            _statusMessage.value = "Category '$name' created."
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            _statusMessage.value = "Category removed."
        }
    }

    fun upsertBudget(categoryId: Long?, monthlyLimit: Double) {
        if (monthlyLimit <= 0.0) return
        viewModelScope.launch {
            repository.upsertBudget(categoryId, monthlyLimit)
            checkAndSendBudgetAlerts(app)
            _statusMessage.value = "Budget saved."
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repository.deleteBudget(budget)
            _statusMessage.value = "Budget removed."
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { preferences.setBiometricLock(enabled) }
    }

    fun setBudgetAlerts(enabled: Boolean) {
        viewModelScope.launch { preferences.setBudgetAlerts(enabled) }
    }

    fun setNotificationListenerEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setNotificationListenerEnabled(enabled) }
    }

    fun setDefaultScanDays(days: Int) {
        viewModelScope.launch { preferences.setDefaultScanDays(days) }
    }

    fun dismissSmsOnboarding() {
        viewModelScope.launch { preferences.setSmsOnboardingDismissed(true) }
    }

    fun exportJsonToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = repository.exportToJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }
            }.onSuccess {
                _statusMessage.value = "JSON backup exported successfully."
            }.onFailure {
                _statusMessage.value = "Backup failed: ${it.localizedMessage}"
            }
        }
    }

    fun importJsonFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val content = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Cannot read file")
                }
                repository.importFromJson(content)
            }.onSuccess { count ->
                _statusMessage.value = "Restored backup ($count new transactions imported)."
            }.onFailure {
                _statusMessage.value = "Restore failed: invalid backup JSON."
            }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val state = uiState.value
                val filtered = filteredTransactions(state, _filter.value)
                val csv = repository.buildCsv(filtered, state.categoriesById)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }
                filtered.size
            }.onSuccess { count ->
                _statusMessage.value = "Exported $count transactions to CSV."
            }.onFailure {
                _statusMessage.value = "CSV export failed: ${it.localizedMessage}"
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _statusMessage.value = "All local data cleared."
        }
    }

    private suspend fun checkAndSendBudgetAlerts(context: Context) {
        // Budgets are removed for now.
        return
    }
}
