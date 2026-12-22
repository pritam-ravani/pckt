package com.example.data.repository

import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.DefaultCategories
import com.example.data.db.DuplicateCandidateEntity
import com.example.data.db.KoshDatabase
import com.example.data.db.MerchantRuleEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSource
import com.example.data.db.TransactionType
import com.example.domain.parser.AutoCategorizer
import com.example.domain.parser.DuplicateEngine
import com.example.domain.parser.ParsedTransaction
import com.example.domain.parser.TransactionParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportResult(
    val insertedCount: Int,
    val skippedExactCount: Int,
    val duplicateFlaggedCount: Int
)

class FinanceRepository(private val db: KoshDatabase) {

    private val txDao = db.transactionDao()
    private val catDao = db.categoryDao()
    private val ruleDao = db.merchantRuleDao()
    private val budgetDao = db.budgetDao()
    private val dupDao = db.duplicateCandidateDao()

    val activeTransactions: Flow<List<TransactionEntity>> = txDao.observeActiveTransactions()
    val allTransactions: Flow<List<TransactionEntity>> = txDao.observeAllTransactions()
    val categories: Flow<List<CategoryEntity>> = catDao.observeAll()
    val merchantRules: Flow<List<MerchantRuleEntity>> = ruleDao.observeAll()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val pendingDuplicates: Flow<List<DuplicateCandidateEntity>> = dupDao.observePending()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (catDao.getAllOnce().isEmpty()) {
            catDao.upsertAll(DefaultCategories.list)
        }
    }

    suspend fun ingestParsedTransaction(
        parsed: ParsedTransaction,
        sourceType: TransactionSource,
        customCategoryId: Long? = null,
        tags: String = "",
        note: String = ""
    ): Long = withContext(Dispatchers.IO) {
        ensureSeeded()
        val categories = catDao.getAllOnce()
        val rules = ruleDao.getAllOnce().associateBy { it.normalizedMerchant }
        val normalizedMerchant = TransactionParser.normalizeMerchantName(parsed.merchant)
        val messageHash = TransactionParser.computeMessageHash(parsed.sender, parsed.rawMessage, parsed.timestamp)

        // Exact hash dedup
        if (txDao.getByMessageHash(messageHash) != null) return@withContext -1L

        // Strong duplicate prevention (same ref ID or same amount + merchant within 5-minute window)
        val probe = TransactionEntity(
            id = 0,
            amount = parsed.amount,
            type = parsed.type.name,
            merchant = parsed.merchant,
            normalizedMerchant = normalizedMerchant,
            accountLastDigits = parsed.accountLastDigits,
            sourceBank = parsed.sourceBank,
            referenceId = parsed.referenceId,
            timestamp = parsed.timestamp,
            categoryId = 0,
            sourceType = sourceType.name,
            messageHash = messageHash
        )
        val windowStart = parsed.timestamp - DuplicateEngine.WINDOW_MS
        val windowEnd = parsed.timestamp + DuplicateEngine.WINDOW_MS
        val existingNearby = txDao.findPotentialDuplicates(parsed.amount, parsed.type.name, windowStart, windowEnd)
        val isAutoDuplicate = existingNearby.any { other ->
            val match = DuplicateEngine.evaluatePair(probe, other)
            match.isDuplicateCandidate && match.confidence >= 0.90f
        }
        if (isAutoDuplicate) return@withContext -1L

        val catId = customCategoryId ?: AutoCategorizer.resolveCategoryId(
            merchant = parsed.merchant,
            rawMessage = parsed.rawMessage,
            type = parsed.type,
            isPossibleTransfer = parsed.isPossibleTransfer,
            categories = categories,
            merchantRules = rules
        )

        val fingerprint = DuplicateEngine.buildFingerprint(
            amount = parsed.amount,
            type = parsed.type.name,
            normalizedMerchant = normalizedMerchant,
            timestamp = parsed.timestamp,
            referenceId = parsed.referenceId
        )

        val entity = TransactionEntity(
            amount = parsed.amount,
            type = parsed.type.name,
            merchant = parsed.merchant,
            normalizedMerchant = normalizedMerchant,
            accountLastDigits = parsed.accountLastDigits.ifBlank { if (sourceType == TransactionSource.MANUAL) "CASH" else "" },
            sourceBank = parsed.sourceBank,
            referenceId = parsed.referenceId,
            timestamp = parsed.timestamp,
            categoryId = catId,
            tags = tags,
            note = note,
            rawMessage = parsed.rawMessage,
            sender = parsed.sender,
            sourceType = sourceType.name,
            fingerprint = fingerprint,
            messageHash = messageHash,
            isTransfer = parsed.isPossibleTransfer
        )

        val insertedId = txDao.insert(entity)
        if (insertedId <= 0L) return@withContext -1L

        val inserted = entity.copy(id = insertedId)
        flagDuplicatesFor(inserted)
        refreshRecurringFlags()
        insertedId
    }

    suspend fun ingestBatch(
        items: List<Pair<ParsedTransaction, TransactionSource>>
    ): ImportResult = withContext(Dispatchers.IO) {
        ensureSeeded()
        val categories = catDao.getAllOnce()
        val rules = ruleDao.getAllOnce().associateBy { it.normalizedMerchant }
        val existingHashes = txDao.getAllMessageHashes().toMutableSet()

        var insertedCount = 0
        var skippedExact = 0
        var duplicatesFlagged = 0

        for ((parsed, sourceType) in items) {
            val hash = TransactionParser.computeMessageHash(parsed.sender, parsed.rawMessage, parsed.timestamp)
            if (!existingHashes.add(hash)) {
                skippedExact++
                continue
            }
            val normalizedMerchant = TransactionParser.normalizeMerchantName(parsed.merchant)

            // Strong duplicate prevention across SMS + notifications + pasted alerts
            val probe = TransactionEntity(
                id = 0,
                amount = parsed.amount,
                type = parsed.type.name,
                merchant = parsed.merchant,
                normalizedMerchant = normalizedMerchant,
                accountLastDigits = parsed.accountLastDigits,
                sourceBank = parsed.sourceBank,
                referenceId = parsed.referenceId,
                timestamp = parsed.timestamp,
                categoryId = 0,
                sourceType = sourceType.name,
                messageHash = hash
            )
            val nearby = txDao.findPotentialDuplicates(
                parsed.amount,
                parsed.type.name,
                parsed.timestamp - DuplicateEngine.WINDOW_MS,
                parsed.timestamp + DuplicateEngine.WINDOW_MS
            )
            val isExactOrHighDup = nearby.any { other ->
                val m = DuplicateEngine.evaluatePair(probe, other)
                m.isDuplicateCandidate && m.confidence >= 0.90f
            }
            if (isExactOrHighDup) {
                skippedExact++
                continue
            }

            val catId = AutoCategorizer.resolveCategoryId(
                merchant = parsed.merchant,
                rawMessage = parsed.rawMessage,
                type = parsed.type,
                isPossibleTransfer = parsed.isPossibleTransfer,
                categories = categories,
                merchantRules = rules
            )
            val fingerprint = DuplicateEngine.buildFingerprint(
                amount = parsed.amount,
                type = parsed.type.name,
                normalizedMerchant = normalizedMerchant,
                timestamp = parsed.timestamp,
                referenceId = parsed.referenceId
            )
            val entity = TransactionEntity(
                amount = parsed.amount,
                type = parsed.type.name,
                merchant = parsed.merchant,
                normalizedMerchant = normalizedMerchant,
                accountLastDigits = parsed.accountLastDigits,
                sourceBank = parsed.sourceBank,
                referenceId = parsed.referenceId,
                timestamp = parsed.timestamp,
                categoryId = catId,
                rawMessage = parsed.rawMessage,
                sender = parsed.sender,
                sourceType = sourceType.name,
                fingerprint = fingerprint,
                messageHash = hash,
                isTransfer = parsed.isPossibleTransfer
            )
            val newId = txDao.insert(entity)
            if (newId > 0L) {
                insertedCount++
                duplicatesFlagged += flagDuplicatesFor(entity.copy(id = newId))
            } else {
                skippedExact++
            }
        }
        if (insertedCount > 0) {
            refreshRecurringFlags()
        }
        ImportResult(insertedCount, skippedExact, duplicatesFlagged)
    }

    private suspend fun flagDuplicatesFor(tx: TransactionEntity): Int {
        val windowStart = tx.timestamp - DuplicateEngine.WINDOW_MS
        val windowEnd = tx.timestamp + DuplicateEngine.WINDOW_MS
        val candidates = txDao.findPotentialDuplicates(tx.amount, tx.type, windowStart, windowEnd)
            .filter { it.id != tx.id }

        var flagged = 0
        for (other in candidates) {
            val match = DuplicateEngine.evaluatePair(tx, other)
            if (match.isDuplicateCandidate) {
                val idA = minOf(tx.id, other.id)
                val idB = maxOf(tx.id, other.id)
                val rowId = dupDao.insert(
                    DuplicateCandidateEntity(
                        transactionIdA = idA,
                        transactionIdB = idB,
                        confidence = match.confidence,
                        reason = match.reason
                    )
                )
                if (rowId > 0L) flagged++
            }
        }
        return flagged
    }

    suspend fun refreshRecurringFlags() = withContext(Dispatchers.IO) {
        val all = txDao.getAllTransactionsOnce()
        val recurringIds = DuplicateEngine.detectRecurringIds(all)
        for (tx in all) {
            val shouldBeRecurring = recurringIds.contains(tx.id)
            if (tx.isRecurring != shouldBeRecurring) {
                txDao.updateRecurringFlag(tx.id, shouldBeRecurring)
            }
        }
    }

    suspend fun resolveDuplicateKeepOne(candidate: DuplicateCandidateEntity, keepId: Long) = withContext(Dispatchers.IO) {
        val dropId = if (keepId == candidate.transactionIdA) candidate.transactionIdB else candidate.transactionIdA
        txDao.markExcludedDuplicate(dropId)
        dupDao.updateStatus(candidate.id, "KEPT_ONE")
    }

    suspend fun resolveDuplicateKeepBoth(candidate: DuplicateCandidateEntity) = withContext(Dispatchers.IO) {
        dupDao.updateStatus(candidate.id, "KEPT_BOTH")
    }

    suspend fun resolveDuplicateAutoMerge(candidate: DuplicateCandidateEntity) = withContext(Dispatchers.IO) {
        val a = txDao.getById(candidate.transactionIdA) ?: return@withContext
        val b = txDao.getById(candidate.transactionIdB) ?: return@withContext
        // Keep the richer record (prefer SMS/longer reference/non-blank merchant)
        val primary = if (scoreRichness(a) >= scoreRichness(b)) a else b
        val secondary = if (primary.id == a.id) b else a
        val merged = primary.copy(
            referenceId = primary.referenceId.ifBlank { secondary.referenceId },
            accountLastDigits = primary.accountLastDigits.ifBlank { secondary.accountLastDigits },
            tags = listOf(primary.tags, secondary.tags).filter { it.isNotBlank() }.joinToString(","),
            note = listOf(primary.note, secondary.note).filter { it.isNotBlank() }.joinToString(" | ")
        )
        txDao.update(merged)
        txDao.markExcludedDuplicate(secondary.id)
        dupDao.updateStatus(candidate.id, "MERGED")
    }

    suspend fun autoMergeAllPending() = withContext(Dispatchers.IO) {
        val pending = dupDao.getAllOnce().filter { it.status == "PENDING" }
        pending.forEach { resolveDuplicateAutoMerge(it) }
    }

    private fun scoreRichness(tx: TransactionEntity): Int {
        var score = 0
        if (tx.sourceType == TransactionSource.SMS.name) score += 3
        if (tx.referenceId.isNotBlank()) score += 2
        if (tx.accountLastDigits.isNotBlank()) score += 2
        if (tx.merchant != "Unknown Merchant" && !tx.merchant.endsWith("Merchant")) score += 2
        if (tx.note.isNotBlank()) score += 1
        return score
    }

    suspend fun addManualTransaction(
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
    ) = withContext(Dispatchers.IO) {
        val norm = TransactionParser.normalizeMerchantName(merchant)
        val hash = TransactionParser.computeMessageHash("MANUAL", "$amount|$type|$merchant|$timestamp|$note", timestamp)
        val tx = TransactionEntity(
            amount = amount,
            type = type.name,
            merchant = merchant.ifBlank { "Cash Entry" },
            normalizedMerchant = norm,
            accountLastDigits = accountLabel.ifBlank { "CASH" },
            sourceBank = sourceBank.ifBlank { "Cash" },
            referenceId = "",
            timestamp = timestamp,
            categoryId = categoryId,
            tags = tags,
            note = note,
            rawMessage = "",
            sender = "MANUAL",
            sourceType = TransactionSource.MANUAL.name,
            fingerprint = DuplicateEngine.buildFingerprint(amount, type.name, norm, timestamp, ""),
            messageHash = hash,
            isTransfer = isTransfer
        )
        txDao.insert(tx)
        refreshRecurringFlags()
    }

    suspend fun updateTransaction(
        tx: TransactionEntity,
        applyCategoryToMerchant: Boolean
    ) = withContext(Dispatchers.IO) {
        txDao.update(tx)
        if (applyCategoryToMerchant && tx.normalizedMerchant.isNotBlank()) {
            ruleDao.upsert(
                MerchantRuleEntity(
                    normalizedMerchant = tx.normalizedMerchant,
                    displayMerchant = tx.merchant,
                    categoryId = tx.categoryId
                )
            )
            txDao.updateCategoryForMerchant(tx.normalizedMerchant, tx.categoryId)
        }
    }

    suspend fun deleteTransaction(tx: TransactionEntity) = withContext(Dispatchers.IO) {
        dupDao.deleteForTransaction(tx.id)
        txDao.delete(tx)
        refreshRecurringFlags()
    }

    suspend fun linkRefund(refundId: Long, originalDebitId: Long?) = withContext(Dispatchers.IO) {
        txDao.linkRefund(refundId, originalDebitId)
    }

    suspend fun addCustomCategory(name: String, iconKey: String, colorHex: Long, isExpense: Boolean = true) = withContext(Dispatchers.IO) {
        catDao.insert(
            CategoryEntity(
                name = name.trim(),
                iconKey = iconKey,
                colorHex = colorHex,
                isDefault = false,
                isExpense = isExpense
            )
        )
    }

    suspend fun deleteCategory(category: CategoryEntity) = withContext(Dispatchers.IO) {
        if (!category.isDefault) {
            catDao.delete(category)
        }
    }

    suspend fun upsertBudget(categoryId: Long?, monthlyLimit: Double) = withContext(Dispatchers.IO) {
        val existing = if (categoryId == null) budgetDao.getOverallBudget() else budgetDao.getCategoryBudget(categoryId)
        if (existing != null) {
            budgetDao.upsert(existing.copy(monthlyLimit = monthlyLimit))
        } else {
            budgetDao.upsert(BudgetEntity(categoryId = categoryId, monthlyLimit = monthlyLimit))
        }
    }

    suspend fun deleteBudget(budget: BudgetEntity) = withContext(Dispatchers.IO) {
        budgetDao.delete(budget)
    }

    suspend fun markBudgetAlertSent(budgetId: Long, level: Int, monthKey: String) = withContext(Dispatchers.IO) {
        val all = budgetDao.getAllOnce()
        val target = all.firstOrNull { it.id == budgetId } ?: return@withContext
        val updated = if (level >= 100) {
            target.copy(alert100SentMonth = monthKey)
        } else {
            target.copy(alert80SentMonth = monthKey)
        }
        budgetDao.upsert(updated)
    }

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val catArr = JSONArray()
        catDao.getAllOnce().forEach { c ->
            catArr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("iconKey", c.iconKey)
                put("colorHex", c.colorHex)
                put("isDefault", c.isDefault)
                put("isExpense", c.isExpense)
            })
        }
        root.put("categories", catArr)

        val ruleArr = JSONArray()
        ruleDao.getAllOnce().forEach { r ->
            ruleArr.put(JSONObject().apply {
                put("normalizedMerchant", r.normalizedMerchant)
                put("displayMerchant", r.displayMerchant)
                put("categoryId", r.categoryId)
                put("updatedAt", r.updatedAt)
            })
        }
        root.put("merchantRules", ruleArr)

        val budgetArr = JSONArray()
        budgetDao.getAllOnce().forEach { b ->
            budgetArr.put(JSONObject().apply {
                put("id", b.id)
                if (b.categoryId != null) put("categoryId", b.categoryId) else put("categoryId", JSONObject.NULL)
                put("monthlyLimit", b.monthlyLimit)
                put("alert80SentMonth", b.alert80SentMonth)
                put("alert100SentMonth", b.alert100SentMonth)
            })
        }
        root.put("budgets", budgetArr)

        val txArr = JSONArray()
        txDao.getAllTransactionsOnce().forEach { t ->
            txArr.put(JSONObject().apply {
                put("id", t.id)
                put("amount", t.amount)
                put("type", t.type)
                put("merchant", t.merchant)
                put("normalizedMerchant", t.normalizedMerchant)
                put("accountLastDigits", t.accountLastDigits)
                put("sourceBank", t.sourceBank)
                put("referenceId", t.referenceId)
                put("timestamp", t.timestamp)
                put("categoryId", t.categoryId)
                put("tags", t.tags)
                put("note", t.note)
                put("rawMessage", t.rawMessage)
                put("sender", t.sender)
                put("sourceType", t.sourceType)
                put("fingerprint", t.fingerprint)
                put("messageHash", t.messageHash)
                put("isTransfer", t.isTransfer)
                put("isRecurring", t.isRecurring)
                if (t.linkedRefundToId != null) put("linkedRefundToId", t.linkedRefundToId) else put("linkedRefundToId", JSONObject.NULL)
                put("isExcludedDuplicate", t.isExcludedDuplicate)
            })
        }
        root.put("transactions", txArr)
        root.toString(2)
    }

    suspend fun importFromJson(jsonString: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonString)
        val cats = mutableListOf<CategoryEntity>()
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                cats.add(
                    CategoryEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        iconKey = o.optString("iconKey", "category"),
                        colorHex = o.optLong("colorHex", 0xFF64748B),
                        isDefault = o.optBoolean("isDefault", false),
                        isExpense = o.optBoolean("isExpense", true)
                    )
                )
            }
        }
        if (cats.isNotEmpty()) catDao.upsertAll(cats)

        val rules = mutableListOf<MerchantRuleEntity>()
        root.optJSONArray("merchantRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                rules.add(
                    MerchantRuleEntity(
                        normalizedMerchant = o.getString("normalizedMerchant"),
                        displayMerchant = o.getString("displayMerchant"),
                        categoryId = o.getLong("categoryId"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
        if (rules.isNotEmpty()) ruleDao.upsertAll(rules)

        val budgets = mutableListOf<BudgetEntity>()
        root.optJSONArray("budgets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val catId = if (o.isNull("categoryId")) null else o.getLong("categoryId")
                budgets.add(
                    BudgetEntity(
                        id = o.optLong("id", 0),
                        categoryId = catId,
                        monthlyLimit = o.getDouble("monthlyLimit"),
                        alert80SentMonth = o.optString("alert80SentMonth", ""),
                        alert100SentMonth = o.optString("alert100SentMonth", "")
                    )
                )
            }
        }
        if (budgets.isNotEmpty()) budgetDao.upsertAll(budgets)

        val txs = mutableListOf<TransactionEntity>()
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val refundTo = if (o.isNull("linkedRefundToId")) null else o.getLong("linkedRefundToId")
                txs.add(
                    TransactionEntity(
                        id = 0, // allow Room to assign safely on restore
                        amount = o.getDouble("amount"),
                        type = o.getString("type"),
                        merchant = o.getString("merchant"),
                        normalizedMerchant = o.getString("normalizedMerchant"),
                        accountLastDigits = o.optString("accountLastDigits", ""),
                        sourceBank = o.optString("sourceBank", "Bank"),
                        referenceId = o.optString("referenceId", ""),
                        timestamp = o.getLong("timestamp"),
                        categoryId = o.getLong("categoryId"),
                        tags = o.optString("tags", ""),
                        note = o.optString("note", ""),
                        rawMessage = o.optString("rawMessage", ""),
                        sender = o.optString("sender", ""),
                        sourceType = o.optString("sourceType", TransactionSource.SMS.name),
                        fingerprint = o.optString("fingerprint", ""),
                        messageHash = o.getString("messageHash"),
                        isTransfer = o.optBoolean("isTransfer", false),
                        isRecurring = o.optBoolean("isRecurring", false),
                        linkedRefundToId = refundTo,
                        isExcludedDuplicate = o.optBoolean("isExcludedDuplicate", false)
                    )
                )
            }
        }
        val inserted = txDao.insertAll(txs).count { it > 0L }
        refreshRecurringFlags()
        inserted
    }

    fun buildCsv(transactions: List<TransactionEntity>, categoriesById: Map<Long, CategoryEntity>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount,Merchant,Category,Bank,Account,ReferenceId,Transfer,Recurring,Tags,Note,Source")
        for (tx in transactions) {
            val catName = categoriesById[tx.categoryId]?.name ?: "Other"
            sb.appendLine(
                listOf(
                    sdf.format(Date(tx.timestamp)),
                    tx.type,
                    "%.2f".format(Locale.US, tx.amount),
                    csvEscape(tx.merchant),
                    csvEscape(catName),
                    csvEscape(tx.sourceBank),
                    csvEscape(tx.accountLastDigits),
                    csvEscape(tx.referenceId),
                    tx.isTransfer,
                    tx.isRecurring,
                    csvEscape(tx.tags),
                    csvEscape(tx.note),
                    tx.sourceType
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        dupDao.clearAll()
        txDao.clearAll()
        ruleDao.clearAll()
        budgetDao.clearAll()
        catDao.clearAll()
        catDao.upsertAll(DefaultCategories.list)
    }
}
