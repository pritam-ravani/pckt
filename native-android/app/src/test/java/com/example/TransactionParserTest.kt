package com.example

import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.domain.parser.DuplicateEngine
import com.example.domain.parser.TransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionParserTest {

    @Test
    fun `hdfc debit sent alert parses accurately`() {
        val sms = "Sent Rs.485.00 From HDFC Bank A/C *1234 To SWIGGY On 22/12/26 Ref 612345678901"
        val parsed = TransactionParser.parse("VK-HDFCBK", sms)
        assertNotNull(parsed)
        assertEquals(485.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("1234", parsed.accountLastDigits)
        assertEquals("HDFC Bank", parsed.sourceBank)
        assertTrue(parsed.merchant.contains("SWIGGY", ignoreCase = true))
        assertEquals("612345678901", parsed.referenceId)
    }

    @Test
    fun `hdfc credit alert parses as credit`() {
        val sms = "Credit Alert! Rs.15,000.00 credited to HDFC Bank A/c XX4321 on 2026-12-20 from ACME CORP. UPI Ref 112233445566"
        val parsed = TransactionParser.parse("HDFCBK", sms)
        assertNotNull(parsed)
        assertEquals(15000.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.CREDIT, parsed.type)
        assertEquals("4321", parsed.accountLastDigits)
    }

    @Test
    fun `sbi upi loose decimal and compact date parse accurately`() {
        val sms = "Dear UPI user A/C X5678 debited by 450.0 on date 26Aug26 trf to ZOMATO Refno 512345678901. If not u? call 1800111109"
        val parsed = TransactionParser.parse("AD-SBIUPI", sms)
        assertNotNull(parsed)
        assertEquals(450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("5678", parsed.accountLastDigits)
        assertTrue(parsed.merchant.contains("ZOMATO", ignoreCase = true))
        assertEquals("SBI", parsed.sourceBank)
    }

    @Test
    fun `icici 3-digit account and semicolon payee parse without avl limit confusion`() {
        val sms = "ICICI Bank Acct XX234 debited for Rs 1299.00 on 22-Dec-26; AMAZON INDIA credited. UPI:435678912345. Avl Bal Rs 24,500.00"
        val parsed = TransactionParser.parse("VM-ICICIB", sms)
        assertNotNull(parsed)
        assertEquals(1299.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("234", parsed.accountLastDigits)
        assertTrue(parsed.merchant.contains("AMAZON INDIA", ignoreCase = true))
    }

    @Test
    fun `icici credit card ignores avl limit`() {
        val sms = "INR 750.00 spent on ICICI Bank Card XX5678 on 21-Dec-26 on STARBUCKS. Avl Limit INR 98,000.00"
        val parsed = TransactionParser.parse("ICICIC", sms)
        assertNotNull(parsed)
        assertEquals(750.0, parsed!!.amount, 0.001)
        assertEquals("5678", parsed.accountLastDigits)
        assertEquals("ICICI Card", parsed.sourceBank)
    }

    @Test
    fun `phonepe payment notification parses accurately`() {
        val sms = "Paid ₹320.00 to Blinkit Commerce via UPI Ref 987654321012 is successful."
        val parsed = TransactionParser.parse("PHONPE", sms)
        assertNotNull(parsed)
        assertEquals(320.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertTrue(parsed.merchant.contains("Blinkit", ignoreCase = true))
        assertEquals("PhonePe", parsed.sourceBank)
    }

    @Test
    fun `generic upi path parses accurately`() {
        val sms = "Rs.220 debited from A/C XX9988 via UPI/P2M/778899001122/Metro Rail."
        val parsed = TransactionParser.parse("AX-AXISBK", sms)
        assertNotNull(parsed)
        assertEquals(220.0, parsed!!.amount, 0.001)
        assertEquals("778899001122", parsed.referenceId)
        assertTrue(parsed.merchant.contains("Metro Rail", ignoreCase = true))
    }

    @Test
    fun `ignores otp promo balance-only and failed alerts`() {
        assertNull(TransactionParser.parse("VK-HDFCBK", "482910 is your OTP for transaction of Rs. 2,500. Do not share."))
        assertNull(TransactionParser.parse("ICICIB", "Avl Limit on your ICICI Card XX1234 is Rs. 1,25,000.00"))
        assertNull(TransactionParser.parse("SBIUPI", "Your UPI payment of Rs. 500 to Swiggy failed due to technical issue."))
        assertNull(TransactionParser.parse("HDFCBK", "Congratulations! Pre-approved loan offer of Rs. 5,00,000. Apply now!"))
    }

    @Test
    fun `duplicate engine matches identical ref id and 5-minute window`() {
        val baseTime = 1_700_000_000_000L
        val a = TransactionEntity(
            id = 1, amount = 450.0, type = "DEBIT", merchant = "Swiggy",
            normalizedMerchant = "swiggy", accountLastDigits = "1234", sourceBank = "HDFC Bank",
            referenceId = "612345678901", timestamp = baseTime, categoryId = 1,
            sourceType = "SMS", messageHash = "h1"
        )
        val b = a.copy(
            id = 2, sourceBank = "PhonePe", sourceType = "NOTIFICATION",
            timestamp = baseTime + 90_000L, messageHash = "h2"
        )
        val res = DuplicateEngine.evaluatePair(a, b)
        assertTrue(res.isDuplicateCandidate)

        val farApart = b.copy(referenceId = "", timestamp = baseTime + 20 * 60_000L)
        val farRes = DuplicateEngine.evaluatePair(a.copy(referenceId = ""), farApart)
        assertFalse(farRes.isDuplicateCandidate)
    }

    @Test
    fun `recurring detector flags monthly subscriptions`() {
        val dayMs = 24L * 60L * 60L * 1000L
        val base = 1_700_000_000_000L
        val list = listOf(
            TransactionEntity(
                id = 10, amount = 649.0, type = "DEBIT", merchant = "Netflix",
                normalizedMerchant = "netflix", accountLastDigits = "1234", sourceBank = "HDFC Card",
                referenceId = "", timestamp = base, categoryId = 8, messageHash = "n1"
            ),
            TransactionEntity(
                id = 11, amount = 649.0, type = "DEBIT", merchant = "Netflix",
                normalizedMerchant = "netflix", accountLastDigits = "1234", sourceBank = "HDFC Card",
                referenceId = "", timestamp = base + 30 * dayMs, categoryId = 8, messageHash = "n2"
            )
        )
        val recurring = DuplicateEngine.detectRecurringIds(list)
        assertTrue(recurring.contains(10L))
        assertTrue(recurring.contains(11L))
    }
}
