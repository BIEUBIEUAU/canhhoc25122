package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CheckStatus
import com.example.domain.DiagnosticItem
import com.example.ui.theme.JetBrainsMono

@Composable
fun DiagnosticsScreen(
    items: List<DiagnosticItem>,
    onRunAllChecks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val passedCount = items.count { it.status == CheckStatus.PASSED }
    val failedCount = items.count { it.status == CheckStatus.FAILED }
    val waitingCount = items.count { it.status == CheckStatus.WAITING_LIVE }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .weight(1f)
        ) {
            Text(
                text = "Kiểm thử ${items.size} hạng mục",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Kiểm tra thực tế bộ máy trạng thái, cảm biến camera trực tiếp và khả năng hoạt động ngoại tuyến.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            // Summary Banner + Run button
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "$passedCount/${items.size} ĐẠT",
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Chờ cảm biến: $waitingCount • Lỗi: $failedCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onRunAllChecks,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("run_all_diagnostics_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PlayCircle, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_run_all_tests))
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { it.number }) { item ->
                    DiagnosticRowCard(item)
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun DiagnosticRowCard(item: DiagnosticItem) {
    val (bg, icon, tint, badgeLabel) = when (item.status) {
        CheckStatus.PASSED -> Quadruple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            Icons.Rounded.CheckCircle,
            MaterialTheme.colorScheme.primary,
            "ĐẠT"
        )
        CheckStatus.FAILED -> Quadruple(
            MaterialTheme.colorScheme.errorContainer,
            Icons.Rounded.ErrorOutline,
            MaterialTheme.colorScheme.error,
            "LỖI"
        )
        CheckStatus.WAITING_LIVE -> Quadruple(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
            Icons.Rounded.HourglassEmpty,
            MaterialTheme.colorScheme.tertiary,
            "CHỜ TEST"
        )
        CheckStatus.PENDING -> Quadruple(
            MaterialTheme.colorScheme.surface,
            Icons.Rounded.HourglassEmpty,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "CHỜ"
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostic_item_${item.number}"),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.number}. ${item.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = badgeLabel,
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tint
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
