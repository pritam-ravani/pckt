package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.data.db.TransactionSource
import com.example.data.repository.FinanceRepository
import com.example.data.repository.ImportResult
import com.example.domain.parser.ParsedTransaction
import com.example.domain.parser.TransactionParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SyncProgress(
    val scanned: Int = 0,
    val total: Int = 0,
    val matched: Int = 0,
    val isScanning: Boolean = false
)

object SmsInboxScanner {

    private const val CHUNK_SIZE = 150

    fun hasReadSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Reads SMS inbox in chunks on Dispatchers.IO to avoid ANRs and memory spikes.
     * Returns null if permission is missing or SecurityException occurs.
     */
    suspend fun scanAndImport(
        context: Context,
        repository: FinanceRepository,
        daysBack: Int = 90,
        onProgress: (SyncProgress) -> Unit = {}
    ): ImportResult? = withContext(Dispatchers.IO) {
        if (!hasReadSmsPermission(context)) return@withContext null

        val minTimestamp = if (daysBack > 0) {
            System.currentTimeMillis() - (daysBack.toLong() * 24L * 60L * 60L * 1000L)
        } else {
            0L
        }

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = if (minTimestamp > 0L) "${Telephony.Sms.DATE} >= ?" else null
        val selectionArgs = if (minTimestamp > 0L) arrayOf(minTimestamp.toString()) else null
        val sortOrder = "${Telephony.Sms.DATE} DESC"

        val chunkBuffer = ArrayList<Pair<ParsedTransaction, TransactionSource>>(CHUNK_SIZE)
        var totalInserted = 0
        var totalSkipped = 0
        var totalDuplicates = 0
        var scanned = 0
        var matched = 0

        try {
            val cursor = context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            ) ?: return@withContext ImportResult(0, 0, 0)

            cursor.use { c ->
                val totalCount = c.count
                val addressIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)

                onProgress(SyncProgress(0, totalCount, 0, isScanning = true))

                while (c.moveToNext()) {
                    scanned++
                    val sender = if (addressIdx >= 0) c.getString(addressIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) c.getString(bodyIdx).orEmpty() else ""
                    val dateMs = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()

                    if (body.isNotBlank()) {
                        val parsed = TransactionParser.parse(sender, body, dateMs)
                        if (parsed != null) {
                            matched++
                            chunkBuffer.add(parsed to TransactionSource.SMS)
                        }
                    }

                    if (chunkBuffer.size >= CHUNK_SIZE) {
                        val res = repository.ingestBatch(chunkBuffer.toList())
                        totalInserted += res.insertedCount
                        totalSkipped += res.skippedExactCount
                        totalDuplicates += res.duplicateFlaggedCount
                        chunkBuffer.clear()
                        onProgress(SyncProgress(scanned, totalCount, matched, isScanning = true))
                    } else if (scanned % 100 == 0) {
                        onProgress(SyncProgress(scanned, totalCount, matched, isScanning = true))
                    }
                }

                if (chunkBuffer.isNotEmpty()) {
                    val res = repository.ingestBatch(chunkBuffer.toList())
                    totalInserted += res.insertedCount
                    totalSkipped += res.skippedExactCount
                    totalDuplicates += res.duplicateFlaggedCount
                    chunkBuffer.clear()
                }
                onProgress(SyncProgress(scanned, totalCount, matched, isScanning = false))
            }
            ImportResult(totalInserted, totalSkipped, totalDuplicates)
        } catch (_: SecurityException) {
            onProgress(SyncProgress(isScanning = false))
            null
        } catch (_: Exception) {
            onProgress(SyncProgress(isScanning = false))
            ImportResult(totalInserted, totalSkipped, totalDuplicates)
        }
    }
}
