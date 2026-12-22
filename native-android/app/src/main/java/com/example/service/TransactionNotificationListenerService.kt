package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.KoshApp
import com.example.data.db.TransactionSource
import com.example.domain.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TransactionNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val pkg = notification.packageName ?: return
        if (pkg == packageName) return
        if (!isMonitoredPackage(pkg)) return

        val extras = notification.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = listOf(title, bigText.ifBlank { text }).filter { it.isNotBlank() }.joinToString(" - ")
        if (body.length < 12) return

        val postTime = if (notification.postTime > 0L) notification.postTime else System.currentTimeMillis()
        val senderHint = when {
            pkg.contains("phonepe", ignoreCase = true) -> "PHONPE"
            pkg.contains("hdfc", ignoreCase = true) -> "HDFCBK"
            pkg.contains("icici", ignoreCase = true) -> "ICICIB"
            pkg.contains("sbi", ignoreCase = true) -> "SBIUPI"
            pkg.contains("truecaller", ignoreCase = true) -> title
            else -> title.ifBlank { pkg.substringAfterLast('.') }
        }

        scope.launch {
            val app = applicationContext as? KoshApp ?: return@launch
            val prefs = app.preferences.preferencesFlow.first()
            if (!prefs.notificationListenerEnabled) return@launch

            val parsed = TransactionParser.parse(senderHint, body, postTime) ?: return@launch
            app.repository.ingestParsedTransaction(parsed, TransactionSource.NOTIFICATION)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val monitoredKeywords = listOf(
            "truecaller", "phonepe", "paisa", "paytm", "hdfc", "icici", "sbi",
            "axis", "kotak", "idfc", "indus", "cred", "amazon", "bhim", "upi",
            "messaging", "mms", "sms", "bank", "jupiter", "fi.money", "slice"
        )

        fun isMonitoredPackage(packageName: String): Boolean {
            val lower = packageName.lowercase()
            return monitoredKeywords.any { lower.contains(it) }
        }

        fun isListenerPermissionGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(context, TransactionNotificationListenerService::class.java)
            return enabledListeners.contains(component.flattenToString()) ||
                enabledListeners.contains(context.packageName)
        }
    }
}
