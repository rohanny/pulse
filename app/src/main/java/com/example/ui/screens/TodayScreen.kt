package com.example.ui.screens

import com.example.ui.theme.LocalIsNoir
import com.example.ui.components.liquidGlass
import com.kyant.backdrop.Backdrop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.TimelineHeader
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Today
import androidx.compose.runtime.key
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DrinkType
import com.example.model.UserSettings
import com.example.model.WaterLog
import com.example.model.todayDateKey
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.WaterWaveGauge
import com.example.ui.theme.MonochromePhotoFilter
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class VesselPreset(
    val id: String,
    val amountMl: Long,
    val iconKey: String,
    val label: String,
    val drinkType: DrinkType = DrinkType.WATER
) {
    val iconRes: Int
        get() = VESSEL_ICONS[iconKey] ?: R.drawable.ic_glass_medium
}

internal val VESSEL_ICONS = mapOf(
    "cup" to R.drawable.ic_cup_small,
    "glass" to R.drawable.ic_glass_medium,
    "mug" to R.drawable.ic_mug_large,
    "bottle" to R.drawable.ic_bottle_tall,
    "drop" to R.drawable.ic_water_drop
)

private val DEFAULT_VESSELS = listOf(
    VesselPreset("cup", 150L, "cup", "Cup", DrinkType.WATER),
    VesselPreset("glass", 250L, "glass", "Glass", DrinkType.WATER),
    VesselPreset("mug", 350L, "mug", "Mug", DrinkType.TEA),
    VesselPreset("bottle", 500L, "bottle", "Bottle", DrinkType.WATER)
)

internal fun loadVessels(context: android.content.Context): List<VesselPreset> {
    val prefs = context.getSharedPreferences("pulse_vessels_prefs", android.content.Context.MODE_PRIVATE)
    val raw = prefs.getString("vessels_json", null) ?: return DEFAULT_VESSELS
    return try {
        val arr = org.json.JSONArray(raw)
        val list = (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            val typeName = obj.optString("drinkType", DrinkType.WATER.name)
            val drinkType = DrinkType.entries.firstOrNull { it.name == typeName } ?: DrinkType.WATER
            VesselPreset(
                id = obj.getString("id"),
                amountMl = obj.getLong("amountMl"),
                iconKey = obj.optString("iconKey", "glass"),
                label = obj.getString("label"),
                drinkType = drinkType
            )
        }
        list.ifEmpty { DEFAULT_VESSELS }
    } catch (_: Exception) {
        DEFAULT_VESSELS
    }
}

internal fun saveVessels(context: android.content.Context, vessels: List<VesselPreset>) {
    val arr = org.json.JSONArray()
    vessels.forEach { v ->
        arr.put(
            org.json.JSONObject()
                .put("id", v.id)
                .put("amountMl", v.amountMl)
                .put("iconKey", v.iconKey)
                .put("label", v.label)
                .put("drinkType", v.drinkType.name)
        )
    }
    context.getSharedPreferences("pulse_vessels_prefs", android.content.Context.MODE_PRIVATE)
        .edit()
        .putString("vessels_json", arr.toString())
        .apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    wallpaper: Backdrop,
    settings: UserSettings,
    logs: List<WaterLog>,
    nextReminderEpochMs: Long,
    hasNotificationPermission: Boolean,
    bottomContentPadding: Dp,
    logDayUtc: Long?,
    onLogDayChange: (Long?) -> Unit,
    onLogWater: (Long, DrinkType, Long) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onOpenRemindersTab: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenManageVessels: () -> Unit = {}
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val todayKey = todayDateKey(nowMs)
    val utc = java.util.TimeZone.getTimeZone("UTC")
    val local = java.util.TimeZone.getDefault()
    val selectedLogDateMs = logDayUtc?.let { calendarDay(it, utc, local) } ?: nowMs
    var showDatePicker by remember { mutableStateOf(false) }
    val selectedLogKey = todayDateKey(selectedLogDateMs)
    val isToday = selectedLogKey == todayKey
    val displayedLogs = remember(logs, selectedLogKey) {
        logs.filter { it.dateKey == selectedLogKey }
    }
    val selectedTotalMl = remember(displayedLogs) { displayedLogs.sumOf { it.amountMl } }
    val dateLabel = if (isToday) "Today" else
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(selectedLogDateMs))

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val vessels = remember(context) { loadVessels(context) }
    val scheme = MaterialTheme.colorScheme
    val remaining = (settings.dailyGoalMl - selectedTotalMl).coerceAtLeast(0L)
    val percent = (selectedTotalMl * 100 / settings.dailyGoalMl.coerceAtLeast(1)).coerceIn(0, 100)
    val alert = when {
        !settings.remindersEnabled -> "Alerts paused"
        !hasNotificationPermission -> "Allow alerts"
        nextReminderEpochMs > nowMs -> "Next " + android.text.format.DateFormat.getTimeFormat(context).format(Date(nextReminderEpochMs))
        else -> "Alerts on"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 620.dp),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = 18.dp,
            bottom = bottomContentPadding
        )
    ) {
        item {
            StaggeredEntrance(index = 0) {
                TimelineHeader(
                    title = dateLabel,
                    caption = if (isToday) {
                        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs)) + "  \u00b7  " + alert
                    } else {
                        SimpleDateFormat("EEEE, yyyy", Locale.getDefault()).format(Date(selectedLogDateMs))
                    },
                    settingsIcon = if (isToday) Icons.Filled.Notifications else Icons.Filled.Today,
                    settingsDescription = if (isToday) "Open reminders" else "Return to today",
                    onSettings = { if (isToday) onOpenRemindersTab() else onLogDayChange(null) }
                )
            }
        }
        item {
            StaggeredEntrance(index = 1) {
                Surface(
                    Modifier.fillMaxWidth().padding(top = 16.dp).liquidGlass(wallpaper),
                    shape = RoundedCornerShape(28.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        key(selectedLogKey) {
                            WaterWaveGauge(selectedTotalMl, settings.dailyGoalMl, Modifier.weight(1.3f))
                        }
                        Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)) {
                            Text("Daily goal", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                            Text("$percent%", style = MaterialTheme.typography.headlineLarge, color = scheme.primary)
                            Spacer(Modifier.height(10.dp))
                            Text(if (remaining == 0L) "Goal reached" else "$remaining ml left",
                                style = MaterialTheme.typography.titleMedium)
                            Text(when (displayedLogs.size) {
                                0 -> "No drinks yet"
                                1 -> "1 drink"
                                else -> "${displayedLogs.size} drinks"
                            }, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            StaggeredEntrance(index = 2) {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isToday) "Quick add" else "Add to $dateLabel", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = onOpenManageVessels, modifier = Modifier.testTag("manage_vessels_button")) {
                            Text("Manage")
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val minWidth = 76.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                        val capacity = (maxWidth / minWidth).toInt().coerceIn(1, 4)
                        val rows = (vessels.size + capacity - 1) / capacity
                        val columns = (vessels.size + rows - 1) / rows
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            vessels.chunked(columns).forEach { group ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    group.forEach { preset ->
                                        MinimalQuickAddButton(wallpaper, preset, {
                                            onLogWater(preset.amountMl, preset.drinkType, selectedLogDateMs)
                                        }, Modifier.weight(1f))
                                    }
                                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            StaggeredEntrance(index = 3) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Drink log",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            FilterChip(
                                selected = selectedLogKey != todayKey,
                                onClick = { showDatePicker = true },
                                label = { Text(dateLabel) }
                            )
                        }
                        AnimatedContent(
                            targetState = displayedLogs.size,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                            label = "log_entry_count"
                        ) { count ->
                            if (count > 0) {
                                Text(
                                    text = "$count ${if (count == 1) "entry" else "entries"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Spacer(modifier = Modifier.size(1.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        if (displayedLogs.isEmpty()) {
            item(key = "empty_hydration_state") {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_hydration),
                            colorFilter = if (LocalIsDarkTheme.current || LocalIsNoir.current) MonochromePhotoFilter else null,
                            contentDescription = "Smooth river pebbles stacked beside forest moss in morning light",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Your glass is waiting",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (selectedLogKey == todayKey) "Choose a drink above to get started." else "No drinks recorded on this date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = displayedLogs,
                key = { _, item -> item.id }
            ) { index, log ->
                Column(modifier = Modifier.animateItem()) {
                    MinimalWaterLogRow(
                        log = log,
                        onDelete = { if (log.id > 0L) onDeleteLog(log.id) }
                    )
                    if (index < displayedLogs.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val installTimeMs = remember(context) {
            try {
                context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            } catch (_: Exception) {
                0L
            }
        }
        val installDayStartMs = calendarDay(installTimeMs, local, utc)
        val todayEndMs = calendarDay(nowMs, local, utc)
        val datePickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = calendarDay(selectedLogDateMs, local, utc),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis in installDayStartMs..todayEndMs
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { day ->
                            onLogDayChange(day.takeUnless { it == todayEndMs })
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

}

@Composable
private fun MinimalQuickAddButton(
    wallpaper: Backdrop,
    preset: VesselPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "quick_add_scale_${preset.amountMl}"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .38f),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .liquidGlass(wallpaper, RoundedCornerShape(20.dp))
            .testTag("quick_add_${preset.amountMl}")
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(id = preset.iconRes),
                contentDescription = preset.label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${preset.amountMl} ml",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (preset.drinkType == DrinkType.WATER) preset.label else preset.drinkType.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MinimalWaterLogRow(
    log: WaterLog,
    onDelete: () -> Unit
) {
    val type = log.resolvedDrinkType()
    val timeText = remember(log.loggedAtEpochMs) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(log.loggedAtEpochMs))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("water_log_item"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val vesselIcon = when {
                log.amountMl <= 180L -> R.drawable.ic_cup_small
                log.amountMl <= 300L -> R.drawable.ic_glass_medium
                log.amountMl <= 420L -> R.drawable.ic_mug_large
                else -> R.drawable.ic_bottle_tall
            }
            Icon(
                painter = painterResource(id = vesselIcon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "${log.amountMl} ml",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (type != DrinkType.WATER) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = type.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove hydration entry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// Material date pickers represent a calendar date as midnight UTC.
internal fun calendarDay(ms: Long, from: java.util.TimeZone, to: java.util.TimeZone): Long {
    val date = java.util.Calendar.getInstance(from).apply { timeInMillis = ms }
    return java.util.Calendar.getInstance(to).apply {
        clear()
        set(date.get(java.util.Calendar.YEAR), date.get(java.util.Calendar.MONTH), date.get(java.util.Calendar.DAY_OF_MONTH))
    }.timeInMillis
}
