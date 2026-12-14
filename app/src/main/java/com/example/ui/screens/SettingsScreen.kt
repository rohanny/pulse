package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.theme.PulseColorTheme
import kotlinx.coroutines.launch
import com.kyant.backdrop.Backdrop
import com.example.ui.components.GlassTitle
import com.example.ui.components.GlassChoices
import com.example.ui.components.liquidGlass
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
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
        item {
            GlassTitle(backdrop, "Settings", onBack, Modifier.testTag("settings_back_button"))
        }

        item {
            StaggeredEntrance(index = 1) {
                SettingsSection(title = "Appearance") {
                    SettingsCard(backdrop = backdrop) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.DarkMode)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Theme mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassChoices(
                            AppThemeMode.entries, AppThemeMode.safeFromString(settings.themeMode),
                            label = { it.label }, tag = { "theme_mode_${it.name.lowercase()}" }
                        ) { mode ->
                            onUpdateSettings({ it.copy(themeMode = mode.name) }, "${mode.label} theme applied")
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.ColorLens)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Accent color",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PulseColorTheme.entries.forEach { palette ->
                                val selected = selectedColorTheme == palette
                                val ink = MaterialTheme.colorScheme.onSurface
                                Column(
                                    modifier = Modifier.selectable(selected, role = Role.RadioButton) {
                                        onSelectColorTheme(palette)
                                    }.padding(horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        Modifier.size(48.dp)
                                            .border(2.dp, if (selected) ink else Color.Transparent, CircleShape)
                                            .padding(4.dp)
                                            .background(
                                                if (palette == PulseColorTheme.NOIR) Brush.linearGradient(
                                                    0f to Color.White, .34f to Color.White, .35f to Color.Black, 1f to Color.Black
                                                ) else Brush.linearGradient(listOf(palette.primaryDark, palette.primaryLight, palette.primaryLight)),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) Icon(Icons.Filled.Check, null, tint = Color.White)
                                    }
                                    Text(palette.label, style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = ink)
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
                                    text = "Show a tinted panel behind the widget.",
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
                SettingsSection(title = "Hydration") {
                    SettingsCard(backdrop = backdrop) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.LocalDrink)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Quick log amount (ml)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "From reminder notifications",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassChoices(DEFAULT_CUP_OPTIONS, settings.defaultCupMl, { "$it" }) { cupMl ->
                            onUpdateSettings({ it.copy(defaultCupMl = cupMl) }, "Default vessel set to $cupMl ml")
                        }
                    }
                }
            }
        }

        // Typography
        item {
            StaggeredEntrance(index = 3) {
                SettingsSection(title = "Display") {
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
                        Text(
                            "Your daily hydration goal",
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(.54f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = MaterialTheme.typography.bodyLarge.fontSize * (sliderScale / settings.textScale.coerceAtLeast(.8f))
                            )
                        )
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
                SettingsSection(title = "Software update") {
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
                                    text = "Automatic checks",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Check GitHub for updates when Pulse opens.",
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
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        content()
    }
}

@Composable
private fun SettingsCard(
    backdrop: Backdrop,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth().liquidGlass(backdrop).padding(18.dp)) {
        content()
    }
}

@Composable
private fun SettingsIconBadge(icon: ImageVector) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
