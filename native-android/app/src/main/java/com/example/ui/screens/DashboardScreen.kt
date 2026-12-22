package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.TransactionEntity
import com.example.data.prefs.ThemeMode
import com.example.ui.KoshUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRow
import com.example.ui.theme.HeroGradientEndDark
import com.example.ui.theme.HeroGradientEndLight
import com.example.ui.theme.HeroGradientStartDark
import com.example.ui.theme.HeroGradientStartLight
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    uiState: KoshUiState,
    hasSmsPermission: Boolean,
    onRequestSmsPermission: () -> Unit,
    onDismissOnboarding: () -> Unit,
    onSyncSms: () -> Unit,
    onOpenQuickPaste: () -> Unit,
    onOpenAddManual: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenAllTransactions: () -> Unit,
    onOpenTrends: () -> Unit,
    onSelectMonth: (String) -> Unit,
    onStepMonth: (Int) -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = when (uiState.prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val heroStart = if (isDark) HeroGradientStartDark else HeroGradientStartLight
    val heroEnd = if (isDark) HeroGradientEndDark else HeroGradientEndLight
    val recentTxs = uiState.selectedMonthTransactions.take(6)
    val selectedMonthLabel = Formatters.formatMonthKeyLabel(uiState.selectedMonthKey)
    val isCurrentMonth = uiState.selectedMonthKey == Formatters.currentMonthKey()
    var showMonthDropdown by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Kosh",
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = SpaceGroteskFontFamily),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$selectedMonthLabel · Offline Vault",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GlassCard(
                    onClick = onSyncSms,
                    cornerRadius = 999.dp,
                    tintColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                    modifier = Modifier.testTag("dashboard_sync_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sync SMS inbox",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (uiState.syncProgress.isScanning) "Syncing…" else "Sync",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Sync Progress Banner
        item {
            AnimatedVisibility(visible = uiState.syncProgress.isScanning) {
                val p = uiState.syncProgress
                val fraction = if (p.total > 0) p.scanned.toFloat() / p.total else 0f
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Scanning SMS inbox (${p.scanned}/${p.total})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${p.matched} alerts",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (p.total > 0) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                strokeCap = StrokeCap.Round
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }

        // Month Selector Glass Pill Bar
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_month_selector"),
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onStepMonth(-1) },
                        modifier = Modifier.testTag("home_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous month",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box {
                        Surface(
                            onClick = { showMonthDropdown = true },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("home_month_dropdown_trigger")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = selectedMonthLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Select month",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMonthDropdown,
                            onDismissRequest = { showMonthDropdown = false }
                        ) {
                            uiState.availableMonthKeys.forEach { key ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = Formatters.formatMonthKeyLabel(key),
                                            fontWeight = if (key == uiState.selectedMonthKey) FontWeight.Bold else FontWeight.Normal,
                                            color = if (key == uiState.selectedMonthKey) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    },
                                    onClick = {
                                        onSelectMonth(key)
                                        showMonthDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onStepMonth(1) },
                        enabled = !isCurrentMonth,
                        modifier = Modifier.testTag("home_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next month",
                            tint = if (isCurrentMonth) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        // Hero Monthly Spend Card (no budget bar)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(heroStart, heroEnd)))
                    .clickable(onClick = onOpenTrends)
                    .padding(22.dp)
                    .testTag("hero_spend_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL SPEND · ${selectedMonthLabel.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Net of refunds",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD1FAE5),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = Formatters.formatInr(uiState.monthSpentNet, showDecimals = true),
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = SpaceGroteskFontFamily),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${uiState.monthSpendCount} spend transaction${if (uiState.monthSpendCount != 1) "s" else ""} · Tap for trends",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.74f)
                    )

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroSummaryPill(
                            label = "Spend",
                            value = Formatters.formatCompactInr(uiState.monthSpentNet),
                            icon = Icons.Rounded.ArrowUpward,
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.weight(1f)
                        )
                        HeroSummaryPill(
                            label = "Credit",
                            value = Formatters.formatCompactInr(uiState.monthCreditNet),
                            icon = Icons.Rounded.ArrowDownward,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Action Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Add,
                    label = "Add Cash",
                    onClick = onOpenAddManual,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_cash")
                )
                QuickActionTile(
                    icon = Icons.Rounded.ContentPasteGo,
                    label = "Paste SMS",
                    onClick = onOpenQuickPaste,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_paste_sms")
                )
                QuickActionTile(
                    icon = Icons.Rounded.FileCopy,
                    label = if (uiState.duplicatePairs.isNotEmpty()) {
                        "${uiState.duplicatePairs.size} Dupes"
                    } else {
                        "Dupes"
                    },
                    highlighted = uiState.duplicatePairs.isNotEmpty(),
                    onClick = onOpenDuplicates,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_duplicates")
                )
            }
        }

        // SMS Permission Onboarding Card (non-blocking, dismissible)
        if (!hasSmsPermission && !uiState.prefs.smsOnboardingDismissed) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.img_onboarding_finance),
                            contentDescription = "Automatic on-device SMS expense tracking",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        )
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Auto-track Bank & UPI SMS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Kosh parses HDFC, SBI, ICICI, PhonePe & UPI alerts 100% offline on your phone. Nothing leaves your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRequestSmsPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("grant_sms_permission_button")
                                ) {
                                    Text("Allow SMS Read")
                                }
                                OutlinedButton(onClick = onDismissOnboarding) {
                                    Text("Later")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Duplicate Review Alert Banner
        if (uiState.duplicatePairs.isNotEmpty()) {
            item {
                Surface(
                    onClick = onOpenDuplicates,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileCopy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${uiState.duplicatePairs.size} potential duplicate(s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Review side-by-side to keep totals accurate",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        TextButton(onClick = onOpenDuplicates) {
                            Text("Review")
                        }
                    }
                }
            }
        }

        // Category Breakdown
        if (uiState.monthCategoryBreakdown.isNotEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = 16.dp
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Top Categories",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGroteskFontFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        uiState.monthCategoryBreakdown.take(5).forEach { item ->
                            val color = Color(item.category.colorHex)
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${item.category.name} (${item.count})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${Formatters.formatInr(item.amount)} · ${(item.share * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { item.share.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = color,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "Recent Activity",
                actionLabel = if (uiState.transactions.size > 6) "See All" else null,
                onActionClick = onOpenAllTransactions
            )
        }

        if (recentTxs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No transactions yet",
                    subtitle = "Sync your SMS inbox, paste bank alerts, or add a cash expense to see your spending come alive.",
                    actionLabel = "Try Quick Paste",
                    onAction = onOpenQuickPaste
                )
            }
        } else {
            items(recentTxs, key = { it.id }) { tx ->
                TransactionRow(
                    transaction = tx,
                    category = uiState.categoriesById[tx.categoryId],
                    linkedRefundAmount = uiState.refundAmountsByDebitId[tx.id] ?: 0.0,
                    onClick = { onTransactionClick(tx) }
                )
            }
        }
    }
}

@Composable
private fun HeroSummaryPill(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.09f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 18.dp,
        tintColor = if (highlighted) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f) else null,
        borderColor = if (highlighted) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
