package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kosh_prefs")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val biometricLockEnabled: Boolean = false,
    val budgetAlertsEnabled: Boolean = false,
    val notificationListenerEnabled: Boolean = true,
    val smsOnboardingDismissed: Boolean = false,
    val lastSmsSyncTimestamp: Long = 0L,
    val defaultScanDays: Int = 90
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val BUDGET_ALERTS = booleanPreferencesKey("budget_alerts")
        val NOTIF_LISTENER_ENABLED = booleanPreferencesKey("notif_listener_enabled")
        val SMS_ONBOARDING_DISMISSED = booleanPreferencesKey("sms_onboarding_dismissed")
        val LAST_SMS_SYNC = longPreferencesKey("last_sms_sync")
        val DEFAULT_SCAN_DAYS = intPreferencesKey("default_scan_days")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.LIGHT)
        UserPreferences(
            themeMode = mode,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            budgetAlertsEnabled = prefs[Keys.BUDGET_ALERTS] ?: false,
            notificationListenerEnabled = prefs[Keys.NOTIF_LISTENER_ENABLED] ?: true,
            smsOnboardingDismissed = prefs[Keys.SMS_ONBOARDING_DISMISSED] ?: false,
            lastSmsSyncTimestamp = prefs[Keys.LAST_SMS_SYNC] ?: 0L,
            defaultScanDays = prefs[Keys.DEFAULT_SCAN_DAYS] ?: 90
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setBudgetAlerts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUDGET_ALERTS] = enabled }
    }

    suspend fun setNotificationListenerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIF_LISTENER_ENABLED] = enabled }
    }

    suspend fun setSmsOnboardingDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[Keys.SMS_ONBOARDING_DISMISSED] = dismissed }
    }

    suspend fun setLastSmsSyncTimestamp(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_SMS_SYNC] = timestamp }
    }

    suspend fun setDefaultScanDays(days: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_SCAN_DAYS] = days }
    }
}
