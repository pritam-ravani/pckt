package com.example.domain.parser

import com.example.data.db.TransactionEntity
import kotlin.math.abs

object DuplicateEngine {

    const val WINDOW_MS = 5 * 60 * 1000L // 5-minute duplicate detection window

    fun buildFingerprint(
        amount: Double,
        type: String,
        normalizedMerchant: String,
        timestamp: Long,
        referenceId: String
    ): String {
        val roundedAmount = "%.2f".format(java.util.Locale.US, amount)
        val fiveMinBucket = timestamp / WINDOW_MS
        val refPart = referenceId.trim().lowercase(java.util.Locale.US).ifBlank { "noref" }
        return "$type|$roundedAmount|$normalizedMerchant|$fiveMinBucket|$refPart"
    }

    data class MatchResult(
        val isDuplicateCandidate: Boolean,
        val confidence: Float,
        val reason: String
    )

    fun evaluatePair(a: TransactionEntity, b: TransactionEntity): MatchResult {
        if (a.id == b.id && a.id != 0L) return MatchResult(false, 0f, "")
        if (a.type != b.type) return MatchResult(false, 0f, "")
        if (abs(a.amount - b.amount) >= 0.01) return MatchResult(false, 0f, "")

        val timeDiff = abs(a.timestamp - b.timestamp)
        val sameRef = a.referenceId.isNotBlank() &&
            b.referenceId.isNotBlank() &&
            a.referenceId.equals(b.referenceId, ignoreCase = true)

        if (sameRef) {
            return MatchResult(
                isDuplicateCandidate = true,
                confidence = 0.99f,
                reason = "Identical reference ID (${a.referenceId}) and amount"
            )
        }

        if (timeDiff > WINDOW_MS) {
            return MatchResult(false, 0f, "")
        }

        val merchantSim = merchantSimilarity(a.normalizedMerchant, b.normalizedMerchant)
        if (merchantSim >= 0.7f) {
            return MatchResult(
                isDuplicateCandidate = true,
                confidence = 0.92f,
                reason = "Same amount & merchant within 5 min"
            )
        }

        // Different source (e.g., Bank SMS + PhonePe notification) within 5 min for exact same amount
        if (a.sourceType != b.sourceType || a.sourceBank != b.sourceBank) {
            return MatchResult(
                isDuplicateCandidate = true,
                confidence = 0.78f,
                reason = "Same amount across ${a.sourceBank} & ${b.sourceBank} within 5 min"
            )
        }

        return MatchResult(false, 0f, "")
    }

    fun merchantSimilarity(a: String, b: String): Float {
        if (a == b) return 1f
        if (a.isBlank() || b.isBlank()) return 0f
        if (a.contains(b) || b.contains(a)) return 0.85f
        val tokensA = a.split(" ").filter { it.length > 1 }.toSet()
        val tokensB = b.split(" ").filter { it.length > 1 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0f
        val intersection = tokensA.intersect(tokensB).size.toFloat()
        val union = tokensA.union(tokensB).size.toFloat()
        return intersection / union
    }

    /**
     * Auto-detects recurring bills/subscriptions: same normalized merchant,
     * DEBIT, appears at least twice with intervals between 24 and 38 days (monthly)
     * or 6-8 days (weekly), and similar amount (within 15%).
     */
    fun detectRecurringIds(transactions: List<TransactionEntity>): Set<Long> {
        val result = mutableSetOf<Long>()
        val grouped = transactions
            .filter { it.type == "DEBIT" && !it.isExcludedDuplicate && !it.isTransfer }
            .groupBy { it.normalizedMerchant }

        for ((_, list) in grouped) {
            if (list.size < 2) continue
            val sorted = list.sortedBy { it.timestamp }
            var recurringGroup = false
            for (i in 1 until sorted.size) {
                val prev = sorted[i - 1]
                val curr = sorted[i]
                val days = (curr.timestamp - prev.timestamp) / (24L * 60L * 60L * 1000L)
                val maxAmt = maxOf(prev.amount, curr.amount)
                val amtDiffRatio = if (maxAmt > 0) abs(curr.amount - prev.amount) / maxAmt else 1.0
                if (((days in 24..38) || (days in 6..8)) && amtDiffRatio <= 0.15) {
                    recurringGroup = true
                    break
                }
            }
            if (recurringGroup) {
                sorted.forEach { result.add(it.id) }
            }
        }
        return result
    }
}
