package com.example.domain.parser

import com.example.data.db.CategoryEntity
import com.example.data.db.DefaultCategories
import com.example.data.db.MerchantRuleEntity
import com.example.data.db.TransactionType
import java.util.Locale

object AutoCategorizer {

    private val keywordRules: List<Pair<String, List<String>>> = listOf(
        DefaultCategories.FOOD to listOf(
            "swiggy", "zomato", "dominos", "pizza", "mcdonald", "kfc", "starbucks",
            "burger king", "subway", "chai", "cafe", "coffee", "restaurant", "bakery",
            "biryani", "dunkin", "barista", "eatsure", "faasos", "behrouz", "haldiram",
            "bikanervala", "saravana", "tiffin", "hotel", "dining", "food"
        ),
        DefaultCategories.GROCERIES to listOf(
            "blinkit", "zepto", "instamart", "bigbasket", "dmart", "d-mart", "reliance fresh",
            "reliance smart", "more supermarket", "nature's basket", "spar", "kirana",
            "grocery", "grofers", "dunzo", "milkbasket", "licious", "fresh", "veggies", "supermarket"
        ),
        DefaultCategories.BILLS to listOf(
            "bescom", "tata power", "adani electricity", "mseb", "bses", "tneb",
            "electricity", "water bill", "gas bill", "indane", "bharat gas", "hp gas",
            "airtel", "jio", "vi ", "vodafone", "bsnl", "broadband", "act fibernet",
            "hathway", "recharge", "postpaid", "prepaid", "fastag", "maintenance",
            "rent", "insurance", "lic", "utility", "billdesk", "bbps"
        ),
        DefaultCategories.SHOPPING to listOf(
            "amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "tata cliq",
            "decathlon", "croma", "reliance digital", "vijay sales", "ikea", "zara",
            "h&m", "uniqlo", "westside", "pantaloons", "lifestyle", "shoppers stop",
            "firstcry", "lenskart", "boat", "apple store", "shopping", "mall", "mart"
        ),
        DefaultCategories.TRAVEL to listOf(
            "uber", "ola", "rapido", "namma yatri", "irctc", "indigo", "air india",
            "vistara", "akasa", "spicejet", "makemytrip", "goibibo", "yatra", "cleartrip",
            "redbus", "abhibus", "metro", "indianoil", "indian oil", "hpcl", "bpcl",
            "bharat petroleum", "petrol", "fuel", "shell", "toll", "parking", "cab", "auto"
        ),
        DefaultCategories.HEALTH to listOf(
            "apollo", "medplus", "1mg", "tata 1mg", "pharmeasy", "netmeds", "practo",
            "hospital", "clinic", "pharmacy", "medical", "chemist", "diagnostic",
            "pathology", "health", "doctor", "dental", "lab", "medicine", "max health",
            "fortis", "manipal"
        ),
        DefaultCategories.SUBSCRIPTIONS to listOf(
            "netflix", "spotify", "hotstar", "disney", "prime video", "youtube",
            "apple.com", "google one", "icloud", "chatgpt", "openai", "notion",
            "adobe", "microsoft", "canva", "sonyliv", "zee5", "jiocinema", "audible",
            "kindle", "newspaper", "subscription", "membership", "autopay"
        ),
        DefaultCategories.TRANSFERS to listOf(
            "self transfer", "credit card bill", "cc bill", "cred", "card payment",
            "imps", "neft", "rtgs", "wallet load", "transfer"
        )
    )

    fun resolveCategoryId(
        merchant: String,
        rawMessage: String,
        type: TransactionType,
        isPossibleTransfer: Boolean,
        categories: List<CategoryEntity>,
        merchantRules: Map<String, MerchantRuleEntity>
    ): Long {
        val normalized = TransactionParser.normalizeMerchantName(merchant)

        // 1. Learned user rule always wins
        merchantRules[normalized]?.let { rule ->
            if (categories.any { it.id == rule.categoryId }) return rule.categoryId
        }

        // 2. Transfers override
        if (isPossibleTransfer) {
            categories.firstOrNull { it.name == DefaultCategories.TRANSFERS }?.let { return it.id }
        }

        // 3. Credits default to Income & Refunds (unless merchant specifically matches)
        val combined = "$merchant $rawMessage".lowercase(Locale.US)
        if (type == TransactionType.CREDIT) {
            categories.firstOrNull { it.name == DefaultCategories.INCOME }?.let { return it.id }
        }

        // 4. Keyword match on merchant first, then full message
        for ((catName, keywords) in keywordRules) {
            if (keywords.any { normalized.contains(it) }) {
                categories.firstOrNull { it.name == catName }?.let { return it.id }
            }
        }
        for ((catName, keywords) in keywordRules) {
            if (keywords.any { combined.contains(it) }) {
                categories.firstOrNull { it.name == catName }?.let { return it.id }
            }
        }

        return categories.firstOrNull { it.name == DefaultCategories.OTHER }?.id
            ?: categories.firstOrNull()?.id
            ?: 10L
    }
}
