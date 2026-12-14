package com.example.ui.screens

import com.example.ui.components.liquidGlass
import com.kyant.backdrop.Backdrop

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import com.example.ui.components.TimelineHeader
import androidx.compose.foundation.verticalScroll
import android.widget.NumberPicker
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.LocalReminderSnapshot.Companion.REMINDER_MODE_BOTH
import com.example.data.LocalReminderSnapshot.Companion.REMINDER_MODE_INTERVAL
import com.example.data.LocalReminderSnapshot.Companion.REMINDER_MODE_NONE
import com.example.data.LocalReminderSnapshot.Companion.REMINDER_MODE_SCHEDULED
import com.example.data.firstOverlap
import com.example.data.IntervalWindow
import com.example.data.ReminderPrefsStore
import com.example.model.UserSettings
import com.example.notifications.WaterReminderScheduler
import java.util.Calendar
import java.util.Date

private enum class Editor { Add, Fixed, Window, Options }
private data class AlertRow(val start: Long, val window: IntervalWindow? = null)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RemindersScreen(
    wallpaper: Backdrop,
    settings: UserSettings,
    nextReminderEpochMs: Long,
    hasNotificationPermission: Boolean,
    bottomContentPadding: Dp,
    onRequestNotificationPermission: () -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings, String?) -> Unit,
    onScheduleChanged: () -> Unit,
    onSendTestNotification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember(context) { ReminderPrefsStore(context) }
    val initial = remember(store) { store.readSnapshot() }
    var mode by remember { mutableStateOf(initial.reminderMode) }
    var times by remember { mutableStateOf(initial.scheduledTimesMinutes) }
    var windows by remember { mutableStateOf(initial.windows) }
    val fixedOn = mode == REMINDER_MODE_SCHEDULED || mode == REMINDER_MODE_BOTH
    val activeTimes = if (fixedOn) times else emptyList()
    val rows = buildList {
        activeTimes.forEach { add(AlertRow(it)) }
        windows.forEach { add(AlertRow(it.start, it)) }
    }.sortedBy { it.start }
    var editor by rememberSaveable { mutableStateOf<Editor?>(null) }
    var original by rememberSaveable { mutableStateOf<Long?>(null) }
    var windowId by rememberSaveable { mutableStateOf<String?>(null) }
    var start by rememberSaveable { mutableLongStateOf(0) }
    var end by rememberSaveable { mutableLongStateOf(0) }
    var minutes by rememberSaveable { mutableLongStateOf(settings.intervalMinutes) }
    var pickingDuration by rememberSaveable { mutableStateOf(false) }
    var selectedDays by rememberSaveable { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }
    val clock = DateFormat.getTimeFormat(context)
    fun label(value: Long): String = clock.format(Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, (value / 60).toInt())
        set(Calendar.MINUTE, (value % 60).toInt())
    }.time)

    fun openEditor(kind: Editor, existing: Long? = null, window: IntervalWindow? = null) {
        windowId = window?.id
        original = existing
        start = if (kind == Editor.Window) window?.start ?: settings.startMinutesFromMidnight else existing ?: 480L
        end = window?.end ?: settings.endMinutesFromMidnight
        minutes = window?.minutes ?: settings.intervalMinutes
        selectedDays = window?.days ?: setOf(1, 2, 3, 4, 5, 6, 7)
        editor = kind
    }

    var pendingTimePick by remember { mutableStateOf<Triple<String, Long, (Long) -> Unit>?>(null) }

    fun pick(title: String, value: Long, save: (Long) -> Unit) {
        pendingTimePick = Triple(title, value, save)
    }

    pendingTimePick?.let { (title, value, save) ->
        val timePickerState = rememberTimePickerState(
            initialHour = (value / 60).toInt().coerceIn(0, 23),
            initialMinute = (value % 60).toInt().coerceIn(0, 59),
            is24Hour = DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { pendingTimePick = null },
            title = { Text(title) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        save(timePickerState.hour * 60L + timePickerState.minute)
                        pendingTimePick = null
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTimePick = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    fun savePlan(updatedWindows: List<IntervalWindow>, fixed: List<Long>) {
        windows = updatedWindows
        val sorted = fixed.distinct().sorted()
        mode = when {
            windows.isNotEmpty() && sorted.isNotEmpty() -> REMINDER_MODE_BOTH
            windows.isNotEmpty() -> REMINDER_MODE_INTERVAL
            sorted.isNotEmpty() -> REMINDER_MODE_SCHEDULED
            else -> REMINDER_MODE_NONE
        }
        // Keep dormant legacy times when only the interval window is edited.
        if (fixedOn || sorted.isNotEmpty()) times = sorted
        store.savePlan(mode, times, windows)
        WaterReminderScheduler.scheduleFromStoredSnapshot(context)
        onScheduleChanged()
        editor = null
    }

    val scheme = MaterialTheme.colorScheme
    LazyColumn(modifier.widthIn(max = 620.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = bottomContentPadding)) {
        item {
            val status = when {
                !settings.remindersEnabled -> "Reminders paused"
                !hasNotificationPermission -> "Notifications blocked"
                rows.isEmpty() -> "No alerts scheduled"
                nextReminderEpochMs > 0 -> {
                    val day = if (android.text.format.DateUtils.isToday(nextReminderEpochMs)) "today" else DateFormat.getMediumDateFormat(context).format(Date(nextReminderEpochMs))
                    "Next alert $day at ${clock.format(Date(nextReminderEpochMs))}"
                }
                else -> "Daily reminders on"
            }
            TimelineHeader(
                title = "Alerts",
                caption = status,
                settingsIcon = Icons.Outlined.Tune,
                settingsDescription = "Notification settings",
                onSettings = { editor = Editor.Options }
            )
        }
        if (!hasNotificationPermission || (!settings.remindersEnabled && rows.isNotEmpty())) item {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                color = scheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = if (!hasNotificationPermission) "Notifications are off" else "Reminders are paused",
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onPrimaryContainer
                        )
                        Text(
                            text = if (!hasNotificationPermission) "Allow notifications to receive hydration alerts." else "Resume to get your scheduled alerts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Button(
                        onClick = {
                            if (!hasNotificationPermission) onRequestNotificationPermission()
                            else onUpdateSettings({ it.copy(remindersEnabled = true) }, null)
                        },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
                    ) {
                        Text(if (!hasNotificationPermission) "Allow" else "Resume")
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Daily timeline", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = scheme.onBackground)
                Button(onClick = { openEditor(Editor.Add) }) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add alert")
                }
            }
        }
        if (rows.isEmpty()) item {
            Surface(color = scheme.surface, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Schedule, null, tint = scheme.primary)
                    Text("Your day is open", style = MaterialTheme.typography.titleLarge)
                    Text("Add a fixed time or a repeating interval to start your daily schedule.",
                        style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                }
            }
        }
        itemsIndexed(rows, key = { _, row -> row.window?.id ?: "fixed-${row.start}" }) { index, row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.width(26.dp).fillMaxHeight()) {
                    val x = 8.dp.toPx()
                    if (index > 0) drawLine(scheme.outline, Offset(x, 0f), Offset(x, center.y), 2.dp.toPx())
                    if (index < rows.lastIndex) drawLine(scheme.outline, Offset(x, center.y), Offset(x, size.height), 2.dp.toPx())
                    drawCircle(scheme.primary, 5.dp.toPx(), Offset(x, center.y))
                }
                Surface(onClick = { openEditor(if (row.window != null) Editor.Window else Editor.Fixed, row.start, row.window) },
                    color = if (row.window != null) scheme.primaryContainer.copy(.38f) else scheme.surface.copy(.24f),
                    contentColor = scheme.onSurface,
                    shape = MaterialTheme.shapes.large, modifier = Modifier.weight(1f).padding(vertical = 4.dp).liquidGlass(wallpaper, MaterialTheme.shapes.large)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (row.window != null) "${label(row.start)} – ${label(row.window.end)}" else label(row.start),
                                style = MaterialTheme.typography.headlineMedium)
                            val overnight = row.window != null && row.window.end < row.start
                            val subtitle = if (row.window != null) {
                                val w = row.window
                                val is24h = w.start == w.end
                                val spanMin = when {
                                    is24h -> 1440L
                                    w.end > w.start -> w.end - w.start
                                    else -> (1440L - w.start) + w.end
                                }
                                val count = (spanMin / w.minutes).coerceAtLeast(1L)
                                "Every ${w.minutes} min · $count reminders" + (if (overnight) " · Overnight" else "")
                            } else {
                                "Fixed time"
                            }
                            Text(subtitle,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    editor?.let { sheet ->
        ModalBottomSheet(onDismissRequest = { editor = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(when (sheet) {
                    Editor.Add -> "Add alert"
                    Editor.Fixed -> if (original == null) "Add fixed time" else "Edit fixed time"
                    Editor.Window -> if (original == null) "Add interval" else "Edit interval"
                    Editor.Options -> "Notification settings"
                }, style = MaterialTheme.typography.headlineLarge)
                when (sheet) {
                    Editor.Add -> {
                        SheetRow("Fixed time", "Once a day at a time you choose") { openEditor(Editor.Fixed) }
                        SheetRow("Repeating interval", "Repeat between a start and end time") { openEditor(Editor.Window) }
                        if (!fixedOn && times.isNotEmpty()) {
                            TextButton(onClick = { savePlan(windows, times) }) { Text("Restore saved fixed times (${times.size})") }
                        }
                    }
                    Editor.Fixed, Editor.Window -> {
                        if (sheet == Editor.Fixed) {
                            // Top time header + Edit pill (matching Pixel Clock sheet)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label(start),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = scheme.onSurface
                                )
                                FilledTonalButton(
                                    onClick = { pick("Alert time", start) { start = it } },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
                                ) {
                                    Text("Edit")
                                }
                            }
                        }

                        // 7 rounded-square day-of-week chips (M T W T F S S) for both Fixed and Window
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { index, day ->
                                val dayNumber = index + 1
                                val selected = dayNumber in selectedDays
                                Surface(
                                    onClick = {
                                        selectedDays = if (selected) {
                                            if (selectedDays.size > 1) selectedDays - dayNumber else selectedDays
                                        } else {
                                            selectedDays + dayNumber
                                        }
                                    },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                    color = if (selected) scheme.primaryContainer else scheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = day,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Grouped settings card
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                if (sheet == Editor.Window) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { pick("Start time", start) { start = it } }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Schedule, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text("Start time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        Text(label(start), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = scheme.outline.copy(alpha = 0.3f))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { pick("End time", end) { end = it } }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Schedule, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text("End time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        Text(label(end), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = scheme.outline.copy(alpha = 0.3f))
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.Timelapse, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Text("Repeat every", style = MaterialTheme.typography.bodyLarge)
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        val presets = listOf(15L, 30L, 45L, 60L, 90L, 120L)
                                        val custom = minutes !in presets
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            presets.forEach { duration ->
                                                FilterChip(
                                                    selected = minutes == duration,
                                                    onClick = { minutes = duration },
                                                    label = { Text("$duration min") }
                                                )
                                            }
                                            FilterChip(
                                                selected = custom,
                                                onClick = { pickingDuration = true },
                                                label = { Text(if (custom) "$minutes min · Custom" else "Custom") }
                                            )
                                        }
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = scheme.outline.copy(alpha = 0.3f))
                                    val nowCal = Calendar.getInstance()
                                    val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60L + nowCal.get(Calendar.MINUTE)
                                    val spanMin = when {
                                        start == end -> 1440L
                                        end > start -> end - start
                                        else -> (1440L - start) + end
                                    }
                                    val step = minutes.coerceAtLeast(1L)
                                    val totalCount = (spanMin / step).coerceAtLeast(1L)
                                    val remainingToday = (0 until totalCount.toInt()).count { i ->
                                        val fireMin = (start + i * step) % 1440L
                                        if (end > start) fireMin >= nowMinutes else true
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.NotificationsActive, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text("Reminders today", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        Text("$remainingToday of $totalCount left", style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.NotificationsActive, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text("Alert type", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        Text("Fixed time", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        if (pickingDuration) {
                            var draft by rememberSaveable { mutableIntStateOf(minutes.toInt()) }
                            AlertDialog(onDismissRequest = { pickingDuration = false },
                                title = { Text("Interval in minutes") },
                                text = {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        AndroidView(factory = { ctx ->
                                            NumberPicker(ctx).apply {
                                                minValue = 15
                                                maxValue = 480
                                                wrapSelectorWheel = false
                                                descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                                                value = draft
                                                setOnValueChangedListener { _, _, value -> draft = value }
                                            }
                                        })
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        minutes = draft.toLong()
                                        pickingDuration = false
                                    }) { Text("Use interval") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pickingDuration = false }) { Text("Cancel") }
                                })
                        }

                        val duplicate = sheet == Editor.Fixed && start != original && start in activeTimes
                        val windowConflict = if (sheet == Editor.Window) windows.firstOverlap(start, end, windowId) != null else false
                        val fixedVsWindowConflict = if (sheet == Editor.Fixed) {
                            windows.any { w ->
                                if (w.end >= w.start) start in w.start..w.end else start >= w.start || start <= w.end
                            }
                        } else {
                            activeTimes.any { t ->
                                if (end >= start) t in start..end else t >= start || t <= end
                            }
                        }
                        val conflict = windowConflict || fixedVsWindowConflict
                        if (duplicate) Hint("There is already a fixed alert at this time.")

                        // Bottom Delete / Save pill buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (original != null) {
                                FilledTonalButton(
                                    onClick = {
                                        if (sheet == Editor.Window) savePlan(windows.filter { it.id != windowId }, activeTimes)
                                        else savePlan(windows, activeTimes.filter { it != original })
                                    },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = scheme.surfaceVariant,
                                        contentColor = scheme.error
                                    )
                                ) {
                                    Text("Delete")
                                }
                            } else {
                                TextButton(onClick = { editor = null }) { Text("Cancel") }
                            }

                            Button(
                                onClick = {
                                    if (conflict) {
                                        onUpdateSettings({ it }, "Times overlap")
                                    } else if (sheet == Editor.Window) {
                                        val updated = IntervalWindow(
                                            id = windowId ?: java.util.UUID.randomUUID().toString(),
                                            start = start,
                                            end = end,
                                            minutes = minutes,
                                            days = selectedDays
                                        )
                                        savePlan(windows.filter { it.id != windowId } + updated, activeTimes)
                                    } else {
                                        savePlan(windows, activeTimes.filter { it != original } + start)
                                    }
                                },
                                enabled = !duplicate,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
                            ) {
                                Text("Save")
                            }
                        }
                    }
                    Editor.Options -> {
                        SettingSwitch("Daily reminders", settings.remindersEnabled) { value -> onUpdateSettings({ it.copy(remindersEnabled = value) }, null) }
                        SettingSwitch("Pause after daily goal", settings.pauseWhenGoalMet) { value -> onUpdateSettings({ it.copy(pauseWhenGoalMet = value) }, null) }
                        Hint("Notification quick-log amount")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(150L, 250L, 350L, 500L).forEach { ml ->
                                FilterChip(settings.defaultCupMl == ml, { onUpdateSettings({ it.copy(defaultCupMl = ml) }, null) }, label = { Text("$ml ml") })
                            }
                        }
                        OutlinedButton(onClick = onSendTestNotification, enabled = hasNotificationPermission) { Text("Send test notification") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetRow(title: String, value: String, modifier: Modifier = Modifier, click: () -> Unit) {
    Surface(onClick = click, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SettingSwitch(title: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { change(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
