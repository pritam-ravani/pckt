package com.example.domain.parser

import com.example.data.db.TransactionEntity
import java.util.Locale

enum class PaymentMode(val label: String, val colorHex: Long) {
    UPI("UPI", 0xFF059669),
    CARD("Card", 0xFF2563EB),
    CASH("Cash", 0xFFD97706),
    BANK("Bank / NetBanking", 0xFF7C3AED)
}

object PaymentModeHelper {

    fun classify(tx: TransactionEntity): PaymentMode {
        val bank = tx.sourceBank.lowercase(Locale.US)
        val raw = tx.rawMessage.lowercase(Locale.US)
        val acct = tx.accountLastDigits.lowercase(Locale.US)
        val sender = tx.sender.lowercase(Locale.US)
        val tags = tx.tags.lowercase(Locale.US)
        val combined = "$bank $raw $acct $sender $tags"

        return when {
            tx.sourceType == "MANUAL" && (bank.contains("cash") || acct.contains("cash") || tags.contains("cash")) ->
                PaymentMode.CASH
            bank.contains("cash") || acct == "cash" ->
                PaymentMode.CASH
            combined.contains("credit card") || combined.contains("debit card") ||
                bank.contains("card") || sender.contains("hdfccc") ||
                sender.contains("sbicrd") || sender.contains("icicic") ||
                (raw.contains("card") && (raw.contains("spent on") || raw.contains("avl limit") || raw.contains("avbl limit"))) ->
                PaymentMode.CARD
            combined.contains("upi") || combined.contains("phonepe") ||
                combined.contains("gpay") || combined.contains("google pay") ||
                combined.contains("paytm") || combined.contains("bhim") ||
                combined.contains("phonpe") || sender.contains("upi") ||
                raw.contains("vpa") || raw.contains("@") ->
                PaymentMode.UPI
            else -> PaymentMode.BANK
        }
    }

    /**
     * Produces a canonical display name for grouping merchant spend accurately
     * (e.g., "AMAZON INDIA", "AMZN", "Amazon Pay" -> "Amazon").
     */
    fun canonicalMerchantName(merchant: String): String {
        val lower = merchant.lowercase(Locale.US)
        return when {
            lower.contains("amazon") || lower.contains("amzn") -> "Amazon"
            lower.contains("swiggy") -> "Swiggy"
            lower.contains("zomato") -> "Zomato"
            lower.contains("flipkart") -> "Flipkart"
            lower.contains("blinkit") || lower.contains("grofers") -> "Blinkit"
            lower.contains("zepto") -> "Zepto"
            lower.contains("uber") -> "Uber"
            lower.contains("ola") && !lower.contains("solar") -> "Ola"
            lower.contains("bigbasket") || lower.contains("big basket") -> "BigBasket"
            lower.contains("myntra") -> "Myntra"
            lower.contains("nykaa") -> "Nykaa"
            lower.contains("netflix") -> "Netflix"
            lower.contains("spotify") -> "Spotify"
            lower.contains("starbucks") -> "Starbucks"
            lower.contains("dmart") || lower.contains("d-mart") -> "DMart"
            lower.contains("reliance") || lower.contains("jio") -> if (lower.contains("jio")) "Jio" else "Reliance"
            lower.contains("airtel") -> "Airtel"
            else -> merchant.trim().split(Regex("""\s+"""))
                .take(3)
                .joinToString(" ") { w ->
                    if (w.length <= 2) w.uppercase(Locale.US)
                    else w.lowercase(Locale.US).replaceFirstChar { it.uppercase(Locale.US) }
                }
                .ifBlank { "Other" }
        }
    }
}
