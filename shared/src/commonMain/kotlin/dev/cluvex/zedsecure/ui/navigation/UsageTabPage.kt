@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.cluvex.zedsecure.domain.usage.DayUsage
import dev.cluvex.zedsecure.domain.usage.UsageCalendar
import dev.cluvex.zedsecure.domain.usage.UsageClock
import dev.cluvex.zedsecure.domain.usage.UsageLedger
import dev.cluvex.zedsecure.domain.usage.UsageRange
import dev.cluvex.zedsecure.domain.usage.UsageStats
import dev.cluvex.zedsecure.shared.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun UsageTabPage(contentPadding: PaddingValues) {
    val days by UsageLedger.days.collectAsStateWithLifecycle()
    var range by remember { mutableStateOf(UsageRange.Day) }
    var picked by remember(range) { mutableStateOf<Int?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val buckets = UsageStats.series(days, range, UsageClock.today())
    val down = MaterialTheme.colorScheme.primary
    val up = MaterialTheme.colorScheme.tertiary
    val labels = listOf(
        stringResource(Res.string.usage_day),
        stringResource(Res.string.usage_week),
        stringResource(Res.string.usage_month),
    )

    fun label(startDay: Int): String {
        val date = UsageCalendar.dateOf(startDay)
        val month = date.month.toString().padStart(2, '0')
        return if (range == UsageRange.Month) "$month/${date.year}" else "${date.day.toString().padStart(2, '0')}/$month/${date.year}"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.nav_usage), style = MaterialTheme.typography.headlineMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            UsageRange.entries.forEachIndexed { i, item ->
                SegmentedButton(
                    selected = range == item,
                    onClick = { range = item },
                    shape = SegmentedButtonDefaults.itemShape(i, UsageRange.entries.size),
                ) { Text(labels[i]) }
            }
        }
        val shown = picked?.let { buckets.getOrNull(it) } ?: buckets.last()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(label(shown.startDay), style = MaterialTheme.typography.labelLarge)
                Text(bytes(shown.usage.total), style = MaterialTheme.typography.headlineLarge)
                Text("↓ ${bytes(shown.usage.down)}", color = down)
                Text("↑ ${bytes(shown.usage.up)}", color = up)
            }
        }
        val max = buckets.maxOf { it.usage.total }.coerceAtLeast(1)
        Canvas(
            Modifier.fillMaxWidth().height(180.dp).pointerInput(range, buckets.size) {
                detectTapGestures { picked = (it.x / size.width * buckets.size).toInt().coerceIn(0, buckets.lastIndex) }
            },
        ) {
            val slot = size.width / buckets.size
            buckets.forEachIndexed { i, bucket ->
                val downHeight = size.height * bucket.usage.down / max
                val upHeight = size.height * bucket.usage.up / max
                val x = i * slot + slot * 0.15f
                drawRect(down, Offset(x, size.height - downHeight), Size(slot * 0.7f, downHeight))
                drawRect(up, Offset(x, size.height - downHeight - upHeight), Size(slot * 0.7f, upHeight))
            }
        }
        buckets.asReversed().filter { it.usage != DayUsage() }.forEach { bucket ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label(bucket.startDay))
                Text(bytes(bucket.usage.total))
            }
        }
        TextButton(onClick = { confirmClear = true }) { Text(stringResource(Res.string.usage_clear)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(Res.string.usage_clear)) },
            text = { Text(stringResource(Res.string.usage_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = { UsageLedger.clear(); confirmClear = false }) { Text(stringResource(Res.string.usage_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(Res.string.usage_cancel)) }
            },
        )
    }
}

private fun bytes(value: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var amount = value.toDouble()
    var unit = 0
    while (amount >= 1024 && unit < units.lastIndex) {
        amount /= 1024
        unit++
    }
    val tenths = (amount * 10).toLong()
    return "${tenths / 10}.${tenths % 10} ${units[unit]}"
}
