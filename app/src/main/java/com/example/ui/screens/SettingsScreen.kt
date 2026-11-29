package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.UserSettings
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.pressBounce
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PulseColorTheme
import kotlinx.coroutines.launch
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.abs
import kotlin.math.roundToInt

private data class TextScalePreset(
    val label: String,
    val scale: Float,
    val testTag: String
)

private val TEXT_SCALE_PRESETS = listOf(
    TextScalePreset("Compact", 0.82f, "text_scale_compact"),
    TextScalePreset("Small", 0.90f, "text_scale_small"),
    TextScalePreset("Standard", 1.00f, "text_scale_standard"),
    TextScalePreset("Large", 1.15f, "text_scale_large")
)

private val DEFAULT_CUP_OPTIONS = listOf(150L, 250L, 350L, 500L)

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    backdrop: Backdrop,
    settings: UserSettings,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings, String?) -> Unit,
    selectedColorTheme: PulseColorTheme = PulseColorTheme.OCEAN,
    onSelectColorTheme: (PulseColorTheme) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var sliderScale by remember(settings.textScale) {
        mutableFloatStateOf(settings.textScale.coerceIn(0.80f, 1.25f))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 620.dp),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 14.dp,
            bottom = bottomContentPadding + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            StaggeredEntrance(index = 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = onBack,
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .pressBounce(backInteraction, pressedScale = 0.92f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Appearance, vessels & typography",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Appearance & Color Theme
        item {
            StaggeredEntrance(index = 1) {
                SettingsSection(title = "APPEARANCE") {
                    SettingsCard(backdrop = backdrop) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.Palette)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Theme mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val currentMode = AppThemeMode.safeFromString(settings.themeMode)
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = currentMode == mode,
                                    onClick = {
                                        onUpdateSettings(
                                            { it.copy(themeMode = mode.name) },
                                            "${mode.label} theme applied"
                                        )
                                    },
                                    label = { Text(mode.label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.ColorLens)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Accent palette",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PulseColorTheme.entries.forEach { palette ->
                                val selected = selectedColorTheme == palette
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = { onSelectColorTheme(palette) },
                                        shape = CircleShape,
                                        color = palette.primaryLight,
                                        border = if (selected) {
                                            BorderStroke(2.5.dp, MaterialTheme.colorScheme.onBackground)
                                        } else {
                                            null
                                        },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        if (selected) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = palette.label,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = palette.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(12.dp))

                        val context = androidx.compose.ui.platform.LocalContext.current
                        val widgetPrefs = remember(context) {
                            context.getSharedPreferences("pulse_theme_prefs", android.content.Context.MODE_PRIVATE)
                        }
                        var showWidgetBg by remember {
                            androidx.compose.runtime.mutableStateOf(widgetPrefs.getBoolean("widget_bg", true))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Widget background",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Show card background on home widgets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = showWidgetBg,
                                onCheckedChange = { enabled ->
                                    showWidgetBg = enabled
                                    widgetPrefs.edit().putBoolean("widget_bg", enabled).apply()
                                    com.example.widget.PulseWidgetProvider.refresh(context)
                                    com.example.widget.PulseSmallWidgetProvider.refresh(context)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Hydration Defaults
        item {
            StaggeredEntrance(index = 2) {
                SettingsSection(title = "HYDRATION") {
                    SettingsCard(backdrop = backdrop) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.LocalDrink)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Default vessel size",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Used for quick-log notifications",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DEFAULT_CUP_OPTIONS.forEach { cupMl ->
                                FilterChip(
                                    selected = settings.defaultCupMl == cupMl,
                                    onClick = {
                                        onUpdateSettings(
                                            { it.copy(defaultCupMl = cupMl) },
                                            "Default vessel set to $cupMl ml"
                                        )
                                    },
                                    label = { Text("${cupMl}ml") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Typography
        item {
            StaggeredEntrance(index = 3) {
                SettingsSection(title = "TYPOGRAPHY") {
                    SettingsCard(backdrop = backdrop) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SettingsIconBadge(Icons.Outlined.FormatSize)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Text size",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = "${(sliderScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TEXT_SCALE_PRESETS.forEach { preset ->
                                val selected = abs(sliderScale - preset.scale) < 0.03f
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        sliderScale = preset.scale
                                        onUpdateSettings(
                                            { it.copy(textScale = preset.scale) },
                                            "Text size set to ${preset.label}"
                                        )
                                    },
                                    label = { Text(preset.label) },
                                    modifier = Modifier.testTag(preset.testTag)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Slider(
                            value = sliderScale,
                            onValueChange = { sliderScale = it },
                            onValueChangeFinished = {
                                val rounded = (sliderScale * 20f).roundToInt() / 20f
                                sliderScale = rounded
                                onUpdateSettings(
                                    { it.copy(textScale = rounded) },
                                    "Text size updated"
                                )
                            },
                            valueRange = 0.80f..1.25f
                        )
                    }
                }
            }
        }

        // Software Update
        item {
            StaggeredEntrance(index = 4) {
                SettingsSection(title = "SOFTWARE UPDATE") {
                    SettingsCard(backdrop = backdrop) {
                        val updateContext = androidx.compose.ui.platform.LocalContext.current
                        val updatePrefs = remember(updateContext) {
                            updateContext.getSharedPreferences("pulse_theme_prefs", android.content.Context.MODE_PRIVATE)
                        }
                        var autoCheckUpdates by remember {
                            androidx.compose.runtime.mutableStateOf(updatePrefs.getBoolean("auto_check_updates", true))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "LOOK FOR UPDATES",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "When Pulse opens, it checks GitHub Releases for a newer version and offers it.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = autoCheckUpdates,
                                onCheckedChange = { enabled ->
                                    autoCheckUpdates = enabled
                                    updatePrefs.edit().putBoolean("auto_check_updates", enabled).apply()
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        Spacer(modifier = Modifier.height(14.dp))
                        val updateScope = androidx.compose.runtime.rememberCoroutineScope()
                        var updateStatus by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
                        var availableUpdate by remember { androidx.compose.runtime.mutableStateOf<com.example.update.UpdateInfo?>(null) }
                        var isBusy by remember { androidx.compose.runtime.mutableStateOf(false) }
                        var showUpdateDialog by remember { androidx.compose.runtime.mutableStateOf(false) }

                        val currentVersion = remember(updateContext) {
                            try {
                                updateContext.packageManager.getPackageInfo(updateContext.packageName, 0).versionName ?: "1.0"
                            } catch (_: Exception) {
                                "1.0"
                            }
                        }

                        androidx.compose.material3.FilledTonalButton(
                            onClick = {
                                showUpdateDialog = true
                                if (!isBusy) {
                                    isBusy = true
                                    availableUpdate = null
                                    updateStatus = "Checking GitHub Releases..."
                                    updateScope.launch {
                                        try {
                                            val info = com.example.update.AppUpdater.checkForUpdate(currentVersion)
                                            if (info != null) {
                                                availableUpdate = info
                                                updateStatus = "Update available: v${info.versionName}"
                                            } else {
                                                updateStatus = "You're up to date (v$currentVersion)"
                                            }
                                        } catch (_: Exception) {
                                            updateStatus = "Could not check for updates"
                                        } finally {
                                            isBusy = false
                                        }
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = when {
                                    availableUpdate != null -> "Install v${availableUpdate!!.versionName}"
                                    isBusy -> "Checking..."
                                    else -> "Check for updates"
                                }
                            )
                        }
                        if (showUpdateDialog) {
                            val info = availableUpdate
                            androidx.compose.material3.ModalBottomSheet(
                                onDismissRequest = { if (!isBusy) showUpdateDialog = false }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isBusy -> "Checking for updates"
                                            info != null -> "Update available · v${info.versionName}"
                                            else -> "Software update"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isBusy) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            androidx.compose.material3.CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                            Text(
                                                text = updateStatus ?: "Checking GitHub Releases...",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    } else if (info != null) {
                                        Text(
                                            text = info.releaseNotes.ifBlank { "A new version of Pulse is ready to download and install." },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            text = updateStatus ?: "You're up to date (v$currentVersion).",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!isBusy && info != null) {
                                            androidx.compose.material3.TextButton(onClick = { showUpdateDialog = false }) {
                                                Text("Later")
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            androidx.compose.material3.Button(
                                                onClick = {
                                                    isBusy = true
                                                    updateStatus = "Downloading v${info.versionName}..."
                                                    updateScope.launch {
                                                        try {
                                                            com.example.update.AppUpdater.downloadAndInstall(
                                                                updateContext,
                                                                info.apkUrl,
                                                                info.versionName
                                                            )
                                                            showUpdateDialog = false
                                                            updateStatus = "Installer opened"
                                                        } catch (_: Exception) {
                                                            updateStatus = "Download failed"
                                                        } finally {
                                                            isBusy = false
                                                        }
                                                    }
                                                },
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text("Install")
                                            }
                                        } else if (!isBusy) {
                                            androidx.compose.material3.Button(
                                                onClick = { showUpdateDialog = false },
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text("OK")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        content()
    }
}

@Composable
private fun SettingsCard(
    backdrop: Backdrop,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsIconBadge(icon: ImageVector) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
