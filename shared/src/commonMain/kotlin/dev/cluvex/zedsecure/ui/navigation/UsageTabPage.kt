package dev.cluvex.zedsecure.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.cluvex.zedsecure.domain.model.AppSettings
import dev.cluvex.zedsecure.domain.usage.AppUsage
import dev.cluvex.zedsecure.domain.usage.AppUsageEntry
import dev.cluvex.zedsecure.domain.usage.AppUsageReport
import dev.cluvex.zedsecure.domain.usage.UsageCalendar
import dev.cluvex.zedsecure.domain.usage.UsageClock
import dev.cluvex.zedsecure.domain.usage.UsageLedger
import dev.cluvex.zedsecure.domain.usage.UsageRange
import dev.cluvex.zedsecure.domain.usage.UsageStats
import dev.cluvex.zedsecure.shared.resources.*
import dev.cluvex.zedsecure.ui.components.LocalPageBack
import dev.cluvex.zedsecure.ui.components.SegmentedToggle
import dev.cluvex.zedsecure.ui.glass.Glass
import dev.cluvex.zedsecure.ui.glass.GlassSegmented
import dev.cluvex.zedsecure.ui.motion.layoutSign
import dev.cluvex.zedsecure.ui.motion.screenTransition
import dev.cluvex.zedsecure.ui.noir.Noir
import dev.cluvex.zedsecure.ui.noir.NoirCard
import dev.cluvex.zedsecure.ui.noir.NoirChip
import dev.cluvex.zedsecure.ui.noir.NoirSearchField
import dev.cluvex.zedsecure.ui.platform.BackHandler
import dev.cluvex.zedsecure.ui.platform.LocalPlatform
import dev.cluvex.zedsecure.ui.settings.SettingsGroup
import dev.cluvex.zedsecure.ui.settings.SettingsPageScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private const val SLOTS = 12
private const val PAGE = 40

@Composable
fun UsageTabPage(contentPadding: PaddingValues, settings: AppSettings) {
    var tab by remember { mutableIntStateOf(0) }
    var range by remember { mutableStateOf(UsageRange.Day) }
    var detail by remember { mutableStateOf<AppUsageEntry?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var access by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        access = AppUsage.source?.hasAccess() == true
        refresh++
        onPauseOrDispose {}
    }

    val report by produceState<AppUsageReport?>(null, range, access, refresh) {
        value = if (access) AppUsage.source?.report(rangeStart(range), UsageClock.nowMillis()) else AppUsageReport()
    }

    BackHandler(enabled = detail != null) { detail = null }
    val sign = layoutSign()

    AnimatedContent(
        targetState = detail,
        transitionSpec = {
            screenTransition(settings.screenTransition, targetState != null, sign, settings.reduceMotion)
        },
        label = "usage-detail",
    ) { app ->
        if (app == null) {
            SettingsPageScaffold(title = stringResource(Res.string.nav_usage), contentPadding = contentPadding) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Picker(listOf(stringResource(Res.string.usage_overview), stringResource(Res.string.usage_by_app)), tab) { tab = it }
                }
                Ranges(range) { range = it }
                if (tab == 0) {
                    Overview(range, report.takeIf { access }, settings.reduceMotion)
                } else {
                    Apps(report, access, settings.reduceMotion) { detail = it }
                }
                if (!access) AccessCard()
                Spacer(Modifier.height(24.dp))
            }
        } else {
            androidx.compose.runtime.CompositionLocalProvider(LocalPageBack provides { detail = null }) {
                Detail(app, range, contentPadding, settings.reduceMotion)
            }
        }
    }
}

private fun rangeStart(range: UsageRange): Long {
    val today = UsageClock.today()
    val day = when (range) {
        UsageRange.Day -> today
        UsageRange.Week -> UsageCalendar.weekStart(today)
        UsageRange.Month -> UsageCalendar.monthStart(today)
    }
    return day * 86_400_000L - UsageClock.offsetMillis()
}

@Composable
private fun accent(): Color = if (Noir.active) Noir.colors.accent else MaterialTheme.colorScheme.primary

@Composable
private fun ink(): Color = if (Noir.active) Noir.colors.text else MaterialTheme.colorScheme.onSurface

@Composable
private fun muted(): Color = if (Noir.active) Noir.colors.text2 else MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun second(): Color = if (Noir.active) Noir.colors.text else MaterialTheme.colorScheme.tertiary

@Composable
private fun Picker(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    if (Glass.active) {
        GlassSegmented(labels, selected, onSelect)
    } else {
        SegmentedToggle(labels.mapIndexed { i, label -> i to label }, selected, onSelect)
    }
}

@Composable
private fun Ranges(range: UsageRange, onSelect: (UsageRange) -> Unit) {
    val labels = listOf(
        stringResource(Res.string.usage_today),
        stringResource(Res.string.usage_week),
        stringResource(Res.string.usage_month),
    )
    if (Noir.active) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UsageRange.entries.forEach { item ->
                NoirChip(label = labels[item.ordinal], selected = range == item, onClick = { onSelect(item) })
            }
        }
    } else {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Picker(labels, range.ordinal) { onSelect(UsageRange.entries[it]) }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (Noir.active || Glass.active) {
        SettingsGroup(modifier = modifier) {
            Column(Modifier.fillMaxWidth().animateContentSize().padding(18.dp)) { content() }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(Modifier.animateContentSize().padding(18.dp)) { content() }
        }
    }
}

@Composable
private fun Stat(title: String, value: String, modifier: Modifier) {
    if (Noir.active) {
        NoirCard(modifier) {
            Text(title, color = muted(), fontSize = 13.sp)
            Text(value, color = ink(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(16.dp)) {
                Text(title, color = muted(), fontSize = 13.sp)
                Text(value, color = ink(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Overview(range: UsageRange, report: AppUsageReport?, reduceMotion: Boolean) {
    val days by UsageLedger.days.collectAsStateWithLifecycle()
    var picked by remember(range) { mutableStateOf<Int?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val buckets = UsageStats.series(days, range, UsageClock.today()).let {
        if (range == UsageRange.Day) it.takeLast(7) else it
    }
    val shown = picked?.let { buckets.getOrNull(it) } ?: buckets.last()

    fun label(day: Int): String {
        val date = UsageCalendar.dateOf(day)
        return if (range == UsageRange.Month) "${date.month}/${date.year % 100}" else "${date.day}/${date.month}"
    }

    Panel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${stringResource(Res.string.usage_vpn_traffic)} · ${label(shown.startDay)}", color = muted(), fontSize = 13.sp)
            Text(bytes(shown.usage.total), color = ink(), fontSize = 46.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("↓ ${bytes(shown.usage.down)}", color = accent())
                Text("↑ ${bytes(shown.usage.up)}", color = muted())
            }
        }
    }

    val max = buckets.maxOf { it.usage.total }.coerceAtLeast(1)
    val grow by rememberGrow(range, reduceMotion)
    val down = accent()
    val up = second()
    Panel {
        Canvas(
            Modifier.fillMaxWidth().height(160.dp).pointerInput(range, buckets.size) {
                detectTapGestures { picked = (it.x / size.width * buckets.size).toInt().coerceIn(0, buckets.lastIndex) }
            },
        ) {
            val slot = size.width / buckets.size
            val round = CornerRadius(5.dp.toPx())
            buckets.forEachIndexed { i, bucket ->
                val dim = if (picked == null || picked == i) 1f else 0.4f
                val total = size.height * bucket.usage.total / max * grow
                val lower = size.height * bucket.usage.down / max * grow
                val x = i * slot + slot * 0.22f
                drawRoundRect(up, Offset(x, size.height - total), Size(slot * 0.56f, total), round, alpha = dim)
                drawRoundRect(down, Offset(x, size.height - lower), Size(slot * 0.56f, lower), round, alpha = dim)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            buckets.forEach { bucket ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label(bucket.startDay), color = muted(), fontSize = 9.sp, maxLines = 1)
                }
            }
        }
    }

    if (report != null) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(stringResource(Res.string.usage_device_wifi), bytes(report.apps.sumOf { it.wifi }), Modifier.weight(1f))
            Stat(stringResource(Res.string.usage_device_mobile), bytes(report.apps.sumOf { it.mobile }), Modifier.weight(1f))
        }
    }

    TextButton(onClick = { confirmClear = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(Res.string.usage_clear), color = accent())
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

@Composable
private fun rememberGrow(key: Any, reduceMotion: Boolean): androidx.compose.runtime.State<Float> {
    var started by remember(key) { mutableStateOf(reduceMotion) }
    LaunchedEffect(key) { started = true }
    return animateFloatAsState(if (started) 1f else 0f, tween(if (reduceMotion) 0 else 500), label = "usage-grow")
}

@Composable
private fun Apps(report: AppUsageReport?, access: Boolean, reduceMotion: Boolean, onOpen: (AppUsageEntry) -> Unit) {
    if (!access) return
    if (report == null) {
        Panel { Text(stringResource(Res.string.usage_loading), color = muted()) }
        return
    }
    var query by remember { mutableStateOf("") }
    var byName by remember { mutableStateOf(false) }
    var limit by remember { mutableIntStateOf(PAGE) }
    val list = report.apps
        .filter { it.label.contains(query, ignoreCase = true) }
        .let { found -> if (byName) found.sortedBy { it.label.lowercase() } else found }
    val max = report.apps.maxOfOrNull { it.total }?.coerceAtLeast(1) ?: 1L

    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        val hint = stringResource(Res.string.usage_search)
        if (Noir.active) {
            NoirSearchField(query, { query = it }, hint)
        } else {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text(hint) }, singleLine = true)
        }
    }
    TextButton(onClick = { byName = !byName }, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(if (byName) Res.string.usage_sort_name else Res.string.usage_sort_most), color = accent())
    }
    if (list.isEmpty()) Panel { Text(stringResource(Res.string.usage_empty), color = muted()) }
    val grow by rememberGrow(Unit, reduceMotion)
    list.take(limit).forEach { app ->
        Row(
            Modifier.fillMaxWidth().clickable { onOpen(app) }.padding(horizontal = 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(app)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row {
                    Text(app.label, Modifier.weight(1f), color = ink(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(bytes(app.total), color = ink(), fontSize = 13.sp)
                }
                Box(Modifier.fillMaxWidth().padding(top = 7.dp).height(4.dp).clip(CircleShape).background(muted().copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(app.total.toFloat() / max * grow).fillMaxHeight().background(accent()))
                }
            }
        }
    }
    if (list.size > limit) {
        TextButton(onClick = { limit += PAGE }, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(Res.string.usage_more), color = accent())
        }
    }
    report.tunnel?.let {
        Panel {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.usage_tunnel), color = muted())
                    Text(stringResource(Res.string.usage_tunnel_note), color = muted(), fontSize = 12.sp)
                }
                Text(bytes(it.total), color = muted())
            }
        }
    }
}

@Composable
private fun Icon(app: AppUsageEntry) {
    val platform = LocalPlatform.current
    val png by produceState<ByteArray?>(null, app.packageName) {
        value = app.packageName?.let { withContext(Dispatchers.IO) { platform.appIcon(it) } }
    }
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(muted().copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        if (png != null) {
            AsyncImage(model = png, contentDescription = null, modifier = Modifier.size(32.dp))
        } else {
            Text(app.label.take(1).uppercase(), color = ink(), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Detail(app: AppUsageEntry, range: UsageRange, contentPadding: PaddingValues, reduceMotion: Boolean) {
    val slots by produceState(List(SLOTS) { 0L }, app.uid) {
        val from = rangeStart(UsageRange.Day)
        value = AppUsage.source?.slots(app.uid, from, UsageClock.nowMillis(), SLOTS) ?: value
    }
    val grow by rememberGrow(app.uid, reduceMotion)
    val first = accent()
    val rest = second()
    SettingsPageScaffold(title = app.label, contentPadding = contentPadding) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when (range) {
                                UsageRange.Day -> Res.string.usage_today
                                UsageRange.Week -> Res.string.usage_week
                                UsageRange.Month -> Res.string.usage_month
                            },
                        ),
                        color = muted(),
                    )
                    Text(bytes(app.total), color = ink(), fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Text("● Wi-Fi ${bytes(app.wifi)}", color = first, fontSize = 13.sp)
                    Text("● ${stringResource(Res.string.usage_mobile)} ${bytes(app.mobile)}", color = rest, fontSize = 13.sp)
                }
                Canvas(Modifier.size(104.dp).padding(8.dp)) {
                    val stroke = Stroke(12.dp.toPx())
                    val sweep = 360f * app.wifi / app.total.coerceAtLeast(1)
                    drawArc(rest, -90f, 360f * grow, false, style = stroke)
                    drawArc(first, -90f, sweep * grow, false, style = stroke)
                }
            }
        }
        Panel {
            Text(stringResource(Res.string.usage_by_time), color = ink())
            val max = slots.maxOrNull()?.coerceAtLeast(1) ?: 1L
            Canvas(Modifier.fillMaxWidth().padding(top = 12.dp).height(110.dp)) {
                val slot = size.width / slots.size
                slots.forEachIndexed { i, value ->
                    val h = size.height * value / max * grow
                    drawRoundRect(first, Offset(i * slot + slot * 0.2f, size.height - h), Size(slot * 0.6f, h), CornerRadius(4.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { Text(it, color = muted(), fontSize = 10.sp) }
            }
        }
        Panel {
            listOf(
                Res.string.usage_download to app.down,
                Res.string.usage_upload to app.up,
                Res.string.usage_foreground to app.foreground,
                Res.string.usage_background to app.background,
            ).forEach { (name, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(stringResource(name), Modifier.weight(1f), color = muted())
                    Text(bytes(value), color = ink(), fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AccessCard() {
    val source = AppUsage.source ?: return
    Panel {
        Text(stringResource(Res.string.usage_access_note), color = ink())
        Button(onClick = source::openAccessSettings, modifier = Modifier.padding(top = 10.dp)) {
            Text(stringResource(Res.string.usage_access_open))
        }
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
