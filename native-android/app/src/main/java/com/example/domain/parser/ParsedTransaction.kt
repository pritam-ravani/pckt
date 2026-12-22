package com.example.domain.parser

import com.example.data.db.TransactionType

data class ParsedTransaction(
    val amount: Double,
    val type: TransactionType,
    val accountLastDigits: String,
    val merchant: String,
    val referenceId: String,
    val timestamp: Long,
    val sourceBank: String,
    val rawMessage: String,
    val sender: String,
    val isPossibleTransfer: Boolean = false,
    val isPossibleRefund: Boolean = false
)

interface BankParserRule {
    val name: String
    fun matches(senderNormalized: String, body: String): Boolean
    fun parse(senderNormalized: String, originalSender: String, body: String, fallbackTimestamp: Long): ParsedTransaction?
}
