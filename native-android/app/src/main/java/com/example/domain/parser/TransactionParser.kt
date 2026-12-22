package com.example.domain.parser

import com.example.data.db.TransactionType
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Modular, pure-Kotlin SMS & notification transaction parser supporting
 * HDFC, SBI / SBI Card, ICICI, PhonePe, and generic Indian bank/UPI formats.
 */
object TransactionParser {

    private val ignoreKeywords = listOf(
        "otp", "one time password", "one-time password", "verification code",
        "login code", "secret code", "do not share", "valid for", "pin reset",
        "declined", "failed", "unsuccessful", "rejected", "could not be processed",
        "will be debited", "will be auto-debited", "reminder", "due on",
        "minimum due", "total due", "statement generated", "bill generated",
        "pre-approved", "apply now", "cashback up to", "offer valid", "hurry",
        "congratulations", "win up to", "loan offer", "emi offer", "reward points"
    )

    private val balanceOnlyPattern = Regex(
        """(?i)(avl\.?\s*(?:bal|balance|limit|lmt)|available\s*(?:bal|balance|limit)|current\s*balance|closing\s*balance|account\s*balance\s*is)"""
    )

    private val transactionActionPattern = Regex(
        """(?i)\b(debited|credited|spent|paid|sent|received|withdrawn|deposited|refund(?:ed)?|reversed|reversal|purchase|charged|trf|transferred|txn|payment\s+of|credit\s+alert|upi)\b"""
    )

    private val amountPattern = Regex(
        """(?i)(?:INR|Rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val accountDigitsPattern = Regex(
        """(?i)(?:a/c|acct|account|card|ending(?:\s+with)?|no\.?|xx+)\s*(?:no\.?\s*)?(?:ending\s*)?(?:x+|\*+)?([0-9]{3,4})\b"""
    )

    private val upiRefPattern = Regex(
        """(?i)(?:upi\s*(?:ref(?:\s*no\.?)?|rrn|id)?[:\s#-]*|ref(?:erence)?\s*(?:no\.?|id)?[:\s#-]*|rrn[:\s#-]*)([A-Za-z0-9]{8,22})"""
    )

    private val upiPathPattern = Regex(
        """(?i)UPI/(?:P2M|P2P|P2A)/([0-9]{6,18})/([^/\n,;]+)"""
    )

    private val rules: List<BankParserRule> = listOf(
        HdfcParserRule,
        SbiParserRule,
        IciciParserRule,
        PhonePeParserRule,
        GenericIndianBankRule
    )

    fun parse(
        sender: String,
        body: String,
        fallbackTimestamp: Long = System.currentTimeMillis()
    ): ParsedTransaction? {
        val cleanedBody = body.replace('\r', ' ').replace('\n', ' ').replace(Regex("""\s+"""), " ").trim()
        if (cleanedBody.length < 10) return null
        if (shouldIgnore(cleanedBody)) return null

        val senderNormalized = normalizeSender(sender)
        for (rule in rules) {
            if (rule.matches(senderNormalized, cleanedBody)) {
                val parsed = rule.parse(senderNormalized, sender, cleanedBody, fallbackTimestamp)
                if (parsed != null && parsed.amount > 0.0) {
                    return parsed
                }
            }
        }
        return null
    }

    fun normalizeSender(sender: String): String {
        // Strip DLT prefixes like VK-, VM-, AD-, JD-, BZ-, CP-, AX-, TX-, JX- and suffixes like -S, -T
        return sender.uppercase(Locale.US)
            .replace(Regex("""^[A-Z]{2}[-_]"""), "")
            .replace(Regex("""[-_][A-Z0-9]{1,2}$"""), "")
            .replace(Regex("""[^A-Z0-9]"""), "")
    }

    fun shouldIgnore(body: String): Boolean {
        val lower = body.lowercase(Locale.US)
        if (ignoreKeywords.any { lower.contains(it) }) {
            // Allow "Payment of Rs. X to Y is successful" even if substring checks trigger nothing else
            if (lower.contains("failed") || lower.contains("declined") ||
                lower.contains("unsuccessful") || lower.contains("otp") ||
                lower.contains("one time password") || lower.contains("one-time password") ||
                lower.contains("verification code") || lower.contains("do not share") ||
                lower.contains("rejected") || lower.contains("could not be processed") ||
                lower.contains("pre-approved") || lower.contains("apply now") ||
                lower.contains("cashback up to") || lower.contains("statement generated") ||
                lower.contains("minimum due") || lower.contains("will be debited") ||
                lower.contains("will be auto-debited")
            ) {
                return true
            }
        }

        val hasAction = transactionActionPattern.containsMatchIn(body)
        if (!hasAction) return true

        // Balance-only alert check: mentions Avl Bal/Limit without debit/credit/spent/paid/sent/received/refund
        val strictAction = Regex("""(?i)\b(debited|credited|spent|paid|sent|received|withdrawn|deposited|refund(?:ed)?|reversed|reversal|purchase|charged|trf|transferred|payment\s+of|credit\s+alert)\b""")
        if (balanceOnlyPattern.containsMatchIn(body) && !strictAction.containsMatchIn(body)) {
            return true
        }

        return false
    }

    fun extractSafeAmount(body: String): Double? {
        // Strip balance/limit segments so we never accidentally parse "Avl Limit Rs. 45,000"
        val masked = body
            .replace(Regex("""(?i)(?:avl\.?|available|curr(?:ent)?|closing|total|net|clear|os)\s*(?:bal(?:ance)?|limit|lmt)[^.;,]*"""), " ")
            .replace(Regex("""(?i)(?:bal(?:ance)?)\s*(?:is|:)?\s*(?:INR|Rs\.?|₹)\s*[0-9,]+(?:\.[0-9]{1,2})?"""), " ")

        val match = amountPattern.find(masked) ?: return null
        val numStr = match.groupValues[1].replace(",", "")
        val value = numStr.toDoubleOrNull() ?: return null
        return if (value > 0.0) value else null
    }

    fun extractAccountDigits(body: String): String {
        val match = accountDigitsPattern.find(body)
        if (match != null) return match.groupValues[1]
        val alt = Regex("""(?i)(?:xx+|\*+)([0-9]{3,4})\b""").find(body)
        return alt?.groupValues?.get(1) ?: ""
    }

    fun extractReferenceId(body: String): String {
        upiPathPattern.find(body)?.let { return it.groupValues[1] }
        upiRefPattern.find(body)?.let {
            val candidate = it.groupValues[1]
            if (candidate.any { ch -> ch.isDigit() } && candidate.length >= 6) return candidate
        }
        return ""
    }

    fun parseDate(dateStr: String, fallback: Long): Long {
        val trimmed = dateStr.trim()
        val formats = listOf(
            "dd/MM/yy",
            "dd-MM-yy",
            "yyyy-MM-dd",
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "ddMMMyy",
            "dd-MMM-yy",
            "dd MMM yy",
            "ddMMMyyyy",
            "dd-MMM-yyyy"
        )
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                sdf.isLenient = false
                val parsed = sdf.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return fallback
    }

    fun extractFirstDate(body: String, fallback: Long): Long {
        val datePatterns = listOf(
            Regex("""\b(\d{4}-\d{2}-\d{2})\b"""),
            Regex("""\b(\d{2}[/-]\d{2}[/-]\d{2,4})\b"""),
            Regex("""(?i)\b(\d{2}-?[A-Za-z]{3}-?\d{2,4})\b"""),
            Regex("""(?i)\b(\d{2}\s+[A-Za-z]{3}\s+\d{2,4})\b""")
        )
        for (p in datePatterns) {
            val match = p.find(body)
            if (match != null) {
                val ts = parseDate(match.groupValues[1], -1L)
                if (ts > 0L) return ts
            }
        }
        return fallback
    }

    fun cleanMerchant(raw: String): String {
        val cleaned = raw
            .replace(Regex("""(?i)\b(on|via|ref|upi|avl|bal|not\s+you|if\s+not|call|info|block|sms|is\s+successful|successfully|dated|at\s+\d{1,2}:\d{2}).*$"""), "")
            .replace(Regex("""(?i)\b(bank|a/c|acct|account)\s*(xx+|\*+)?\d*\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '.', ',', ';', ':', '-', '/', '@', '*')
            .take(48)

        return if (cleaned.isBlank()) "Unknown Merchant" else cleaned
    }

    fun normalizeMerchantName(merchant: String): String {
        return merchant.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
            .ifBlank { "unknown" }
    }

    fun detectPossibleTransfer(body: String, merchant: String): Boolean {
        val lower = "$body $merchant".lowercase(Locale.US)
        return lower.contains("self transfer") ||
            lower.contains("credit card bill") ||
            lower.contains("cc bill") ||
            lower.contains("card payment") ||
            lower.contains("cred club") ||
            lower.contains("cred.club") ||
            lower.contains("neft to self") ||
            lower.contains("imps to self") ||
            lower.contains("wallet load")
    }

    fun detectPossibleRefund(body: String, type: TransactionType): Boolean {
        if (type != TransactionType.CREDIT) return false
        val lower = body.lowercase(Locale.US)
        return lower.contains("refund") ||
            lower.contains("reversal") ||
            lower.contains("reversed") ||
            lower.contains("cashback") ||
            lower.contains("chargeback")
    }

    fun computeMessageHash(sender: String, body: String, timestamp: Long): String {
        val bucket = timestamp / 60_000L // minute bucket
        val input = "${sender.trim().lowercase(Locale.US)}|${body.trim().lowercase(Locale.US)}|$bucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

internal object HdfcParserRule : BankParserRule {
    override val name = "HDFC Bank"

    private val dateRegex = Regex("""\b(\d{4}-\d{2}-\d{2}|\d{2}[/-]\d{2}[/-]\d{2,4})\b""")
    private val toMerchantRegex = Regex("""(?i)\b(?:to|at|towards|from)\s+([A-Za-z0-9@._&' \-]{2,45}?)(?=\s+(?:on|via|ref|upi|avl|not\s+you|dated|info|\d{2}[/-]\d{2}|$)|[.;,]|$)""")
    private val creditAlertFromRegex = Regex("""(?i)(?:from|by)\s+([A-Za-z0-9@._&' \-]{2,45}?)(?=\s+(?:on|via|ref|upi|avl|info|credited|$)|[.;,]|$)""")

    override fun matches(senderNormalized: String, body: String): Boolean {
        return senderNormalized.contains("HDFCBK") ||
            senderNormalized.contains("HDFCCC") ||
            senderNormalized.contains("HDFC") ||
            body.contains("HDFC Bank", ignoreCase = true) ||
            body.contains("HDFC Card", ignoreCase = true)
    }

    override fun parse(senderNormalized: String, originalSender: String, body: String, fallbackTimestamp: Long): ParsedTransaction? {
        val amount = TransactionParser.extractSafeAmount(body) ?: return null
        val lower = body.lowercase(Locale.US)
        val type = when {
            lower.contains("credit alert") || lower.contains("credited") || lower.contains("refund") || lower.contains("received") -> TransactionType.CREDIT
            lower.contains("sent") || lower.contains("debited") || lower.contains("spent") || lower.contains("paid") || lower.contains("withdrawn") -> TransactionType.DEBIT
            else -> return null
        }

        val dateMatch = dateRegex.find(body)
        val timestamp = dateMatch?.let { TransactionParser.parseDate(it.groupValues[1], fallbackTimestamp) } ?: fallbackTimestamp
        val account = TransactionParser.extractAccountDigits(body)
        val ref = TransactionParser.extractReferenceId(body)

        val merchantRaw = if (type == TransactionType.CREDIT) {
            creditAlertFromRegex.find(body)?.groupValues?.get(1)
                ?: toMerchantRegex.find(body)?.groupValues?.get(1)
                ?: "HDFC Credit"
        } else {
            toMerchantRegex.find(body)?.groupValues?.get(1)
                ?: Regex("""(?i)UPI/[^/]+/[^/]+/([^/\n,;]+)""").find(body)?.groupValues?.get(1)
                ?: "HDFC Merchant"
        }
        val merchant = TransactionParser.cleanMerchant(merchantRaw)
        val sourceLabel = if (senderNormalized.contains("HDFCCC") || body.contains("Card", ignoreCase = true)) {
            "HDFC Card"
        } else {
            "HDFC Bank"
        }

        return ParsedTransaction(
            amount = amount,
            type = type,
            accountLastDigits = account,
            merchant = merchant,
            referenceId = ref,
            timestamp = timestamp,
            sourceBank = sourceLabel,
            rawMessage = body,
            sender = originalSender,
            isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, merchant),
            isPossibleRefund = TransactionParser.detectPossibleRefund(body, type)
        )
    }
}

internal object SbiParserRule : BankParserRule {
    override val name = "State Bank of India"

    private val sbiMerchantRegex = Regex(
        """(?i)(?:trf\s+to|transfer\s+to|paid\s+to|to|at)\s+([A-Za-z0-9@._&' \-]{2,45}?)(?=\s+(?:on|ref|refno|upi|avl|bal|if\s+not|not\s+u|\d{2}[A-Za-z]{3}\d{2}|$)|[.;,]|$)"""
    )
    private val compactDateRegex = Regex("""(?i)\b(\d{2}[A-Za-z]{3}\d{2,4}|\d{2}-[A-Za-z]{3}-\d{2,4}|\d{2}[/-]\d{2}[/-]\d{2,4})\b""")

    override fun matches(senderNormalized: String, body: String): Boolean {
        return senderNormalized.contains("SBIUPI") ||
            senderNormalized.contains("SBIINB") ||
            senderNormalized.contains("SBICRD") ||
            senderNormalized.contains("SBIPSG") ||
            senderNormalized.contains("ATMSBI") ||
            senderNormalized.contains("SBIBNK") ||
            body.contains("SBI Card", ignoreCase = true) ||
            body.contains("A/C X", ignoreCase = true) && body.contains("SBI", ignoreCase = true)
    }

    private val sbiLooseAmountRegex = Regex(
        """(?i)(?:debited|credited|spent|paid)\s+(?:by|for|with)\s+(?:INR|Rs\.?|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    override fun parse(senderNormalized: String, originalSender: String, body: String, fallbackTimestamp: Long): ParsedTransaction? {
        val amount = TransactionParser.extractSafeAmount(body)
            ?: sbiLooseAmountRegex.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: return null
        val lower = body.lowercase(Locale.US)
        val type = when {
            lower.contains("credited") || lower.contains("refund") || lower.contains("reversed") || lower.contains("received") -> TransactionType.CREDIT
            lower.contains("debited") || lower.contains("spent") || lower.contains("paid") || lower.contains("withdrawn") || lower.contains("trf to") -> TransactionType.DEBIT
            else -> return null
        }

        val dateMatch = compactDateRegex.find(body)
        val timestamp = dateMatch?.let { TransactionParser.parseDate(it.groupValues[1], fallbackTimestamp) } ?: fallbackTimestamp
        val account = TransactionParser.extractAccountDigits(body)
        val ref = TransactionParser.extractReferenceId(body)
        val merchantRaw = sbiMerchantRegex.find(body)?.groupValues?.get(1)
            ?: Regex("""(?i)by\s+([A-Za-z0-9@._&' \-]{2,40}?)(?=\s+on|[.;,]|$)""").find(body)?.groupValues?.get(1)
            ?: if (type == TransactionType.CREDIT) "SBI Credit" else "SBI Merchant"
        val merchant = TransactionParser.cleanMerchant(merchantRaw)
        val sourceLabel = if (senderNormalized.contains("SBICRD") || body.contains("SBI Card", ignoreCase = true)) {
            "SBI Card"
        } else {
            "SBI"
        }

        return ParsedTransaction(
            amount = amount,
            type = type,
            accountLastDigits = account,
            merchant = merchant,
            referenceId = ref,
            timestamp = timestamp,
            sourceBank = sourceLabel,
            rawMessage = body,
            sender = originalSender,
            isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, merchant),
            isPossibleRefund = TransactionParser.detectPossibleRefund(body, type)
        )
    }
}

internal object IciciParserRule : BankParserRule {
    override val name = "ICICI Bank"

    // ICICI often has "; <Payee> credited"
    private val iciciSemicolonPayee = Regex("""(?i);\s*([A-Za-z0-9@._&' \-]{2,45}?)\s+(?:credited|debited)""")
    private val iciciCardMerchant = Regex("""(?i)\bon\s+([A-Za-z0-9@._&' \-]{2,45}?)(?=\s+(?:on\s+\d|avl|avbl|info|sms|call|if\s+not|ref|upi|$)|[.;,]|$)""")
    private val iciciAccount = Regex("""(?i)(?:acct|a/c|card)\s*(?:xx+|\*+)([0-9]{3,4})\b""")

    override fun matches(senderNormalized: String, body: String): Boolean {
        return senderNormalized.contains("ICICIB") ||
            senderNormalized.contains("ICICIT") ||
            senderNormalized.contains("ICICIC") ||
            senderNormalized.contains("ICICI") ||
            body.contains("ICICI Bank", ignoreCase = true) ||
            body.contains("ICICI Card", ignoreCase = true)
    }

    override fun parse(senderNormalized: String, originalSender: String, body: String, fallbackTimestamp: Long): ParsedTransaction? {
        val amount = TransactionParser.extractSafeAmount(body) ?: return null
        val lower = body.lowercase(Locale.US)
        val type = when {
            lower.contains("credited to your") || lower.contains("is credited with") || lower.contains("refund") || lower.contains("received") -> TransactionType.CREDIT
            lower.contains("debited") || lower.contains("spent") || lower.contains("paid") || lower.contains("charged") || lower.contains("purchase") -> TransactionType.DEBIT
            else -> return null
        }

        val timestamp = TransactionParser.extractFirstDate(body, fallbackTimestamp)
        val account = iciciAccount.find(body)?.groupValues?.get(1)
            ?: TransactionParser.extractAccountDigits(body)
        val ref = TransactionParser.extractReferenceId(body)

        val merchantRaw = iciciSemicolonPayee.find(body)?.groupValues?.get(1)
            ?: Regex("""(?i)(?:info|from|to)[:\s]+([A-Za-z0-9@._&' \-]{2,45}?)(?=\s+(?:avl|avbl|on|ref|sms|call|$)|[.;,]|$)""").find(body)?.groupValues?.get(1)
            ?: iciciCardMerchant.findAll(body)
                .map { it.groupValues[1].trim() }
                .firstOrNull { !it.matches(Regex("""\d{2}[-/A-Za-z].*""")) }
            ?: if (type == TransactionType.CREDIT) "ICICI Credit" else "ICICI Merchant"
        val merchant = TransactionParser.cleanMerchant(merchantRaw)
        val sourceLabel = if (senderNormalized.contains("ICICIC") || body.contains("Credit Card", ignoreCase = true)) {
            "ICICI Card"
        } else {
            "ICICI Bank"
        }

        return ParsedTransaction(
            amount = amount,
            type = type,
            accountLastDigits = account,
            merchant = merchant,
            referenceId = ref,
            timestamp = timestamp,
            sourceBank = sourceLabel,
            rawMessage = body,
            sender = originalSender,
            isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, merchant),
            isPossibleRefund = TransactionParser.detectPossibleRefund(body, type)
        )
    }
}

internal object PhonePeParserRule : BankParserRule {
    override val name = "PhonePe"

    private val paidToPattern = Regex(
        """(?i)(?:paid|sent)\s+(?:INR|Rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+to\s+([A-Za-z0-9@._&' \-]{2,48}?)(?=\s+(?:via|using|from|on|ref|utr|upi|is\s+successful|$)|[.;,]|$)"""
    )
    private val paymentOfPattern = Regex(
        """(?i)payment\s+of\s+(?:INR|Rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+(?:to|for)\s+([A-Za-z0-9@._&' \-]{2,48}?)(?=\s+(?:is\s+successful|via|using|from|on|ref|utr|upi|$)|[.;,]|$)"""
    )
    private val receivedFromPattern = Regex(
        """(?i)received\s+(?:INR|Rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+from\s+([A-Za-z0-9@._&' \-]{2,48}?)(?=\s+(?:via|in|on|ref|utr|upi|$)|[.;,]|$)"""
    )

    override fun matches(senderNormalized: String, body: String): Boolean {
        return senderNormalized.contains("PHONPE") ||
            senderNormalized.contains("PHONEP") ||
            senderNormalized.contains("PHONEPE") ||
            body.contains("PhonePe", ignoreCase = true) ||
            paidToPattern.containsMatchIn(body) ||
            paymentOfPattern.containsMatchIn(body)
    }

    override fun parse(senderNormalized: String, originalSender: String, body: String, fallbackTimestamp: Long): ParsedTransaction? {
        val ref = TransactionParser.extractReferenceId(body)
        val account = TransactionParser.extractAccountDigits(body)
        val timestamp = TransactionParser.extractFirstDate(body, fallbackTimestamp)

        receivedFromPattern.find(body)?.let { m ->
            val amt = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val merchant = TransactionParser.cleanMerchant(m.groupValues[2])
            return ParsedTransaction(
                amount = amt,
                type = TransactionType.CREDIT,
                accountLastDigits = account,
                merchant = merchant,
                referenceId = ref,
                timestamp = timestamp,
                sourceBank = "PhonePe",
                rawMessage = body,
                sender = originalSender,
                isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, merchant),
                isPossibleRefund = TransactionParser.detectPossibleRefund(body, TransactionType.CREDIT)
            )
        }

        val debitMatch = paidToPattern.find(body) ?: paymentOfPattern.find(body)
        if (debitMatch != null) {
            val amt = debitMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val merchant = TransactionParser.cleanMerchant(debitMatch.groupValues[2])
            return ParsedTransaction(
                amount = amt,
                type = TransactionType.DEBIT,
                accountLastDigits = account,
                merchant = merchant,
                referenceId = ref,
                timestamp = timestamp,
                sourceBank = "PhonePe",
                rawMessage = body,
                sender = originalSender,
                isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, merchant),
                isPossibleRefund = false
            )
        }

        // Generic fallback within PhonePe sender
        val amt = TransactionParser.extractSafeAmount(body) ?: return null
        val lower = body.lowercase(Locale.US)
        val type = if (lower.contains("received") || lower.contains("credited") || lower.contains("refund")) {
            TransactionType.CREDIT
        } else {
            TransactionType.DEBIT
        }
        return ParsedTransaction(
            amount = amt,
            type = type,
            accountLastDigits = account,
            merchant = "PhonePe Payment",
            referenceId = ref,
            timestamp = timestamp,
            sourceBank = "PhonePe",
            rawMessage = body,
            sender = originalSender,
            isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, ""),
            isPossibleRefund = TransactionParser.detectPossibleRefund(body, type)
        )
    }
}

internal object GenericIndianBankRule : BankParserRule {
    override val name = "Generic UPI/Bank"

    private val upiPathRegex = Regex("""(?i)UPI/(?:P2M|P2P|P2A)/([0-9]{6,18})/([^/\n,;]+)""")
    private val genericMerchantRegex = Regex(
        """(?i)(?:to|at|towards|from|info[:\s]+|vpa\s+)\s*([A-Za-z0-9@._&' \-]{2,45}?)(?=\s+(?:on|via|ref|upi|avl|bal|is\s+successful|not\s+you|$)|[.;,]|$)"""
    )

    override fun matches(senderNormalized: String, body: String): Boolean {
        return true // Fallback for any bank/UPI alert passing shouldIgnore()
    }

    override fun parse(senderNormalized: String, originalSender: String, body: String, fallbackTimestamp: Long): ParsedTransaction? {
        val amount = TransactionParser.extractSafeAmount(body) ?: return null
        val lower = body.lowercase(Locale.US)
        val type = when {
            lower.contains("credited") || lower.contains("received") || lower.contains("refund") || lower.contains("deposited") || lower.contains("reversed") -> TransactionType.CREDIT
            lower.contains("debited") || lower.contains("spent") || lower.contains("paid") || lower.contains("sent") || lower.contains("withdrawn") || lower.contains("purchase") || lower.contains("charged") -> TransactionType.DEBIT
            else -> return null
        }

        val upiMatch = upiPathRegex.find(body)
        val ref = upiMatch?.groupValues?.get(1) ?: TransactionParser.extractReferenceId(body)
        val merchantRaw = upiMatch?.groupValues?.get(2)
            ?: genericMerchantRegex.find(body)?.groupValues?.get(1)
            ?: if (type == TransactionType.CREDIT) "Bank Credit" else "UPI/Bank Payment"
        val merchant = TransactionParser.cleanMerchant(merchantRaw)
        val account = TransactionParser.extractAccountDigits(body)
        val timestamp = TransactionParser.extractFirstDate(body, fallbackTimestamp)
        val bankLabel = inferBankName(senderNormalized, body)

        return ParsedTransaction(
            amount = amount,
            type = type,
            accountLastDigits = account,
            merchant = merchant,
            referenceId = ref,
            timestamp = timestamp,
            sourceBank = bankLabel,
            rawMessage = body,
            sender = originalSender,
            isPossibleTransfer = TransactionParser.detectPossibleTransfer(body, merchant),
            isPossibleRefund = TransactionParser.detectPossibleRefund(body, type)
        )
    }

    private fun inferBankName(sender: String, body: String): String {
        val combined = "$sender $body".uppercase(Locale.US)
        return when {
            combined.contains("AXIS") -> "Axis Bank"
            combined.contains("KOTAK") -> "Kotak Bank"
            combined.contains("PNB") -> "PNB"
            combined.contains("BOB") || combined.contains("BARODA") -> "Bank of Baroda"
            combined.contains("IDFC") -> "IDFC FIRST"
            combined.contains("INDUS") -> "IndusInd"
            combined.contains("YESBNK") || combined.contains("YES BANK") -> "Yes Bank"
            combined.contains("FEDERL") || combined.contains("FEDERAL") -> "Federal Bank"
            combined.contains("CANBNK") || combined.contains("CANARA") -> "Canara Bank"
            combined.contains("PAYTM") -> "Paytm"
            combined.contains("GPAY") || combined.contains("GOOGLE PAY") -> "Google Pay"
            combined.contains("UPI") -> "UPI"
            else -> if (sender.isNotBlank()) sender.take(10) else "Bank"
        }
    }
}
