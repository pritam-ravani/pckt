package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    DEBIT, CREDIT
}

enum class TransactionSource {
    SMS, NOTIFICATION, PASTE, MANUAL
}

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["normalizedMerchant"]),
        Index(value = ["fingerprint"]),
        Index(value = ["messageHash"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String, // "DEBIT" or "CREDIT"
    val merchant: String,
    val normalizedMerchant: String,
    val accountLastDigits: String,
    val sourceBank: String,
    val referenceId: String,
    val timestamp: Long,
    val categoryId: Long,
    val tags: String = "",
    val note: String = "",
    val rawMessage: String = "",
    val sender: String = "",
    val sourceType: String = TransactionSource.SMS.name,
    val fingerprint: String = "",
    val messageHash: String,
    val isTransfer: Boolean = false,
    val isRecurring: Boolean = false,
    val linkedRefundToId: Long? = null,
    val isExcludedDuplicate: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val isExpense: Boolean = true
)

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val normalizedMerchant: String,
    val displayMerchant: String,
    val categoryId: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["categoryId"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long?, // null = overall monthly budget
    val monthlyLimit: Double,
    val alert80SentMonth: String = "",
    val alert100SentMonth: String = ""
)

@Entity(
    tableName = "duplicate_candidates",
    indices = [
        Index(value = ["transactionIdA", "transactionIdB"], unique = true),
        Index(value = ["status"])
    ]
)
data class DuplicateCandidateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionIdA: Long,
    val transactionIdB: Long,
    val confidence: Float,
    val reason: String,
    val status: String = "PENDING", // PENDING, MERGED, KEPT_BOTH, KEPT_ONE
    val createdAt: Long = System.currentTimeMillis()
)
