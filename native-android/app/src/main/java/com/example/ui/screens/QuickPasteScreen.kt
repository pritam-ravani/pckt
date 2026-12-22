package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.parser.TransactionParser
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

private data class SampleAlert(val label: String, val sender: String, val body: String)

private val sampleAlerts = listOf(
    SampleAlert(
        label = "HDFC Debit",
        sender = "VK-HDFCBK",
        body = "Sent Rs.485.00 From HDFC Bank A/C *1234 To SWIGGY On 22/12/26 Ref 612345678901"
    ),
    SampleAlert(
        label = "SBI UPI",
        sender = "AD-SBIUPI",
        body = "Dear UPI user A/C X5678 debited by 450.0 on date 22Dec26 trf to ZOMATO Refno 512345678901. If not u? call 1800111109"
    ),
    SampleAlert(
        label = "ICICI Credit",
        sender = "VM-ICICIB",
        body = "ICICI Bank Acct XX234 debited for Rs 1299.00 on 22-Dec-26; AMAZON INDIA credited. UPI:435678912345. Avl Bal Rs 24,500.00"
    ),
    SampleAlert(
        label = "PhonePe",
        sender = "PHONPE",
        body = "Paid ₹320.00 to Blinkit Commerce via UPI Ref 987654321012 is successful."
    ),
    SampleAlert(
        label = "OTP (Ignored)",
        sender = "VK-HDFCBK",
        body = "482910 is your OTP for HDFC Bank transaction of Rs. 2,500. Do not share."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPasteScreen(
    onBack: () -> Unit,
    onImport: (sender: String, rawText: String, onDone: (Int, Int) -> Unit) -> Unit
) {
    var sender by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }

    val previewList = remember(sender, text) {
        if (text.isBlank()) emptyList()
        else text.split(Regex("""\n\s*\n|---+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { block -> block to TransactionParser.parse(sender.ifBlank { "PASTE" }, block) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quick Paste & Import") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Paste one or more SMS alerts (separate multiple messages with a blank line). Kosh parses them locally and detects duplicates automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Test parser with a bank template:", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sampleAlerts) { sample ->
                    AssistChip(
                        onClick = {
                            sender = sample.sender
                            text = sample.body
                        },
                        label = { Text(sample.label) },
                        leadingIcon = {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                        }
                    )
                }
            }

            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text("Sender ID (optional)") },
                placeholder = { Text("e.g., VK-HDFCBK, SBIUPI, ICICIB, PHONPE") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("SMS / Notification Text") },
                placeholder = { Text("Paste bank alert text here…") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_paste_input")
            )

            if (previewList.isNotEmpty()) {
                Text("Live Parse Preview", style = MaterialTheme.typography.titleMedium.copy(fontFamily = SpaceGroteskFontFamily))
                previewList.forEach { (raw, parsed) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (parsed != null) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (parsed != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Parsed",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "${parsed.sourceBank} · ${parsed.type.name}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    Text(
                                        Formatters.formatInr(parsed.amount, showDecimals = true),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Merchant: ${parsed.merchant}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = buildString {
                                        if (parsed.accountLastDigits.isNotBlank()) append("A/C XX${parsed.accountLastDigits}  ·  ")
                                        if (parsed.referenceId.isNotBlank()) append("Ref ${parsed.referenceId}  ·  ")
                                        append(Formatters.formatShortDate(parsed.timestamp))
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "Ignored (OTP, promotional, balance-only, failed, or unrecognized format)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = raw.take(100),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    onImport(sender, text) { inserted, _ ->
                        if (inserted > 0) {
                            text = ""
                        }
                    }
                },
                enabled = previewList.any { it.second != null },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_paste_import_button")
            ) {
                val count = previewList.count { it.second != null }
                Text(if (count > 0) "Import $count Transaction(s)" else "Import Transactions")
            }
        }
    }
}
