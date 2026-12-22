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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.DuplicateCandidateEntity
import com.example.data.db.TransactionEntity
import com.example.ui.DuplicatePair
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    pairs: List<DuplicatePair>,
    onBack: () -> Unit,
    onKeepOne: (DuplicateCandidateEntity, keepId: Long) -> Unit,
    onKeepBoth: (DuplicateCandidateEntity) -> Unit,
    onAutoMerge: (DuplicateCandidateEntity) -> Unit,
    onAutoMergeAll: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Duplicates Review") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (pairs.isNotEmpty()) {
                        TextButton(onClick = onAutoMergeAll) {
                            Icon(Icons.Rounded.MergeType, contentDescription = null)
                            Text("Merge All")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (pairs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "No duplicates found",
                    subtitle = "Kosh watches for matching amount, merchant, timestamp (5-min window), and reference ID across SMS and notifications."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(pairs, key = { it.candidate.id }) { pair ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${(pair.candidate.confidence * 100).toInt()}% match",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = Formatters.formatInr(pair.txA.amount, showDecimals = true),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Text(
                                text = pair.candidate.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DuplicateSideCard(
                                    tx = pair.txA,
                                    label = "Keep A",
                                    onKeep = { onKeepOne(pair.candidate, pair.txA.id) },
                                    modifier = Modifier.weight(1f)
                                )
                                DuplicateSideCard(
                                    tx = pair.txB,
                                    label = "Keep B",
                                    onKeep = { onKeepOne(pair.candidate, pair.txB.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onKeepBoth(pair.candidate) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Keep Both") }
                                Button(
                                    onClick = { onAutoMerge(pair.candidate) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Auto-Merge") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateSideCard(
    tx: TransactionEntity,
    label: String,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = tx.sourceBank,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = tx.merchant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${tx.sourceType} · ${Formatters.formatDateTime(tx.timestamp)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (tx.referenceId.isNotBlank()) {
                Text(
                    text = "Ref: ${tx.referenceId}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onKeep,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(label, maxLines = 1)
            }
        }
    }
}
