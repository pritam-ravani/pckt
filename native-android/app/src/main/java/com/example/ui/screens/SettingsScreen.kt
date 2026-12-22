package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.prefs.ThemeMode
import com.example.ui.KoshUiState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

@Composable
fun SettingsScreen(
    uiState: KoshUiState,
    hasSmsPermission: Boolean,
    isNotifListenerGranted: Boolean,
    onRequestSmsPermission: () -> Unit,
    onSyncSms: (daysBack: Int) -> Unit,
    onSetScanDays: (Int) -> Unit,
    onOpenQuickPaste: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenNotifListenerSettings: () -> Unit,
    onToggleNotifListener: (Boolean) -> Unit,
    onToggleBudgetAlerts: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "More & Settings",
                style = MaterialTheme.typography.headlineLarge.copy(fontFamily = SpaceGroteskFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "100% offline · Zero cloud uploads · No Play Services needed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Import & Review Tools
        item {
            SettingsSectionLabel("Import & Capture")
        }
        item {
            SettingsActionTile(
                icon = Icons.Rounded.ContentPasteGo,
                title = "Quick Paste / Manual Import",
                subtitle = "Paste SMS or notification alerts with live preview",
                onClick = onOpenQuickPaste,
                modifier = Modifier.testTag("settings_quick_paste")
            )
        }
        item {
            SettingsActionTile(
                icon = Icons.Rounded.FileCopy,
                title = "Duplicates Review",
                subtitle = if (uiState.duplicatePairs.isNotEmpty()) {
                    "${uiState.duplicatePairs.size} potential duplicate pair(s)"
                } else {
                    "No pending duplicates"
                },
                onClick = onOpenDuplicates,
                modifier = Modifier.testTag("settings_duplicates")
            )
        }
        item {
            SettingsActionTile(
                icon = Icons.Rounded.Category,
                title = "Categories & Merchant Rules",
                subtitle = "${uiState.categories.size} categories · ${uiState.merchantRules.size} saved rules",
                onClick = onOpenCategories,
                modifier = Modifier.testTag("settings_categories")
            )
        }

        // SMS Inbox Scan Card
        item {
            com.example.ui.components.GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SMS Inbox Sync", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = when {
                                    !hasSmsPermission -> "Permission not granted"
                                    uiState.prefs.lastSmsSyncTimestamp > 0L -> "Last sync ${Formatters.formatDateTime(uiState.prefs.lastSmsSyncTimestamp)}"
                                    else -> "Ready to scan"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                if (hasSmsPermission) onSyncSms(uiState.prefs.defaultScanDays)
                                else onRequestSmsPermission()
                            }
                        ) {
                            Text(if (hasSmsPermission) "Scan" else "Grant")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Scan window", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "30d", 90 to "90d", 180 to "180d", 0 to "All").forEach { (days, label) ->
                            FilterChip(
                                selected = uiState.prefs.defaultScanDays == days,
                                onClick = { onSetScanDays(days) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Notification Listener Card
        item {
            com.example.ui.components.GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notification Listener", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Capture Truecaller SMS, PhonePe & bank app push alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.prefs.notificationListenerEnabled,
                            onCheckedChange = onToggleNotifListener
                        )
                    }
                    TextButton(onClick = onOpenNotifListenerSettings) {
                        Text(
                            if (isNotifListenerGranted) "System Access: Enabled (Manage)"
                            else "Enable System Notification Access"
                        )
                    }
                }
            }
        }

        // Preferences
        item {
            SettingsSectionLabel("Preferences & Privacy")
        }
        item {
            SettingsToggleTile(
                icon = Icons.Rounded.Fingerprint,
                title = "Biometric / PIN App Lock",
                subtitle = "Require device authentication to open Kosh",
                checked = uiState.prefs.biometricLockEnabled,
                onCheckedChange = onToggleBiometricLock
            )
        }
        item {
            com.example.ui.components.GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Theme", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = uiState.prefs.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                            ) {
                                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }
                }
            }
        }

        // Backup & Export
        item {
            SettingsSectionLabel("Backup & Export (SAF)")
        }
        item {
            SettingsActionTile(
                icon = Icons.Rounded.Upload,
                title = "Export JSON Backup",
                subtitle = "Save full local database via Storage Access Framework",
                onClick = onExportJson
            )
        }
        item {
            SettingsActionTile(
                icon = Icons.Rounded.Download,
                title = "Restore JSON Backup",
                subtitle = "Import transactions, categories & merchant rules",
                onClick = onImportJson
            )
        }
        item {
            SettingsActionTile(
                icon = Icons.Rounded.TableChart,
                title = "Export Filtered CSV",
                subtitle = "Export current Activity view to spreadsheet CSV",
                onClick = onExportCsv
            )
        }

        // Danger Zone
        item {
            SettingsActionTile(
                icon = Icons.Rounded.DeleteForever,
                title = "Clear All Local Data",
                subtitle = "Erase all transactions & custom rules",
                isDestructive = true,
                onClick = { showClearConfirm = true }
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all local data?") },
            text = { Text("This deletes every transaction and learned rule stored on this device. Export a JSON backup first if needed.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    modifier: Modifier = Modifier
) {
    com.example.ui.components.GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    com.example.ui.components.GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
