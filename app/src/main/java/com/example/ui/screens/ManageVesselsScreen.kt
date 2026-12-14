package com.example.ui.screens

import com.example.ui.theme.LocalIsNoir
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.DrinkType
import com.kyant.backdrop.Backdrop
import com.example.ui.components.GlassTitle
import com.example.ui.components.liquidGlass
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.kyant.backdrop.effects.vibrancy

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManageVesselsScreen(
    backdrop: Backdrop,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var vessels by remember { mutableStateOf(loadVessels(context)) }
    var editing by remember { mutableStateOf<VesselPreset?>(null) }
    var isAdding by remember { mutableStateOf(false) }

    fun persist(updated: List<VesselPreset>) {
        vessels = updated
        saveVessels(context, updated)
    }

    LazyColumn(
        modifier = modifier.widthIn(max = 620.dp).fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = bottomContentPadding + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassTitle(backdrop, "Vessels", onBack) {
                Button(onClick = { isAdding = true }) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        item {
            Text("Quick add", Modifier.padding(start = 8.dp, top = 12.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Tap a vessel to edit its shortcut on Today.",
                Modifier.padding(start = 8.dp, top = 3.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(vessels, key = { it.id }) { vessel ->
            Row(
                Modifier.fillMaxWidth().liquidGlass(backdrop)
                    .clickable(onClickLabel = "Edit ${vessel.label}") { editing = vessel }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VesselOrb(vessel.iconRes, vessel.drinkType)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(vessel.label, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    Text(vessel.drinkType.displayName, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${vessel.amountMl} ml", Modifier.padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (isAdding || editing != null) {
        val target = editing
        var labelText by remember(target) { mutableStateOf(target?.label ?: "") }
        var amountText by remember(target) { mutableStateOf(target?.amountMl?.toString() ?: "330") }
        var selectedIconKey by remember(target) { mutableStateOf(target?.iconKey ?: "glass") }
        var selectedType by remember(target) { mutableStateOf(target?.drinkType ?: DrinkType.WATER) }

        var confirmRemoval by remember(target) { mutableStateOf(false) }
        val amount = amountText.toLongOrNull() ?: 0L
        val cleanLabel = labelText.trim()
        ModalBottomSheet(
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
            onDismissRequest = {
                editing = null
                isAdding = false
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VesselOrb(VESSEL_ICONS[selectedIconKey] ?: VESSEL_ICONS.getValue("glass"), selectedType)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (isAdding) "New vessel" else "Edit vessel",
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${selectedType.displayName}  /  $amount ml",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (target != null && vessels.size > 1) {
                        IconButton(onClick = { confirmRemoval = true }) {
                            Icon(Icons.Outlined.DeleteOutline, "Remove ${target.label}", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it },
                    label = { Text("Vessel name") },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Amount (ml)") },
                    isError = amount !in 10L..3000L,
                    supportingText = { Text("10 to 3,000 ml") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Icon", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VESSEL_ICONS.forEach { (key, resId) ->
                        val selected = selectedIconKey == key
                        Surface(
                            onClick = { selectedIconKey = key },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = resId),
                                    contentDescription = key,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
                Text("Drink type", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrinkType.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { type ->
                                val active = selectedType == type
                                Surface(
                                    selected = active,
                                    onClick = { selectedType = type },
                                    shape = CircleShape,
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(Modifier.padding(14.dp), contentAlignment = Alignment.Center) {
                                        Text(type.displayName, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        editing = null
                        isAdding = false
                    }) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val updatedItem = VesselPreset(
                                id = target?.id ?: java.util.UUID.randomUUID().toString(),
                                amountMl = amount,
                                iconKey = selectedIconKey,
                                label = cleanLabel,
                                drinkType = selectedType
                            )
                            val nextList = if (isAdding) {
                                vessels + updatedItem
                            } else {
                                vessels.map { if (it.id == updatedItem.id) updatedItem else it }
                            }
                            persist(nextList)
                            editing = null
                            isAdding = false
                        },
                        enabled = cleanLabel.isNotEmpty() && amount in 10L..3000L,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(if (isAdding) "Add vessel" else "Save changes")
                    }
                }
            }
        }
        if (confirmRemoval && target != null) {
            AlertDialog(
                onDismissRequest = { confirmRemoval = false },
                title = { Text("Remove ${target.label}?") },
                text = { Text("This removes the shortcut from Today. Your drink history stays intact.") },
                confirmButton = {
                    TextButton(onClick = {
                        persist(vessels.filter { it.id != target.id })
                        editing = null
                    }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun VesselOrb(icon: Int, type: DrinkType) {
    val tone = if (LocalIsNoir.current) MaterialTheme.colorScheme.primary else when (type) {
        DrinkType.WATER -> MaterialTheme.colorScheme.primary
        DrinkType.SPARKLING -> Color(0xFF16ACCD)
        DrinkType.TEA -> Color(0xFF22AB77)
        DrinkType.ELECTROLYTE -> Color(0xFF9961E7)
    }
    Box(
        Modifier.size(54.dp)
            .background(Brush.linearGradient(listOf(Color.White.copy(.58f), tone.copy(.16f), tone.copy(.44f))), CircleShape)
            .border(1.dp, Color.White.copy(.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), null, Modifier.size(27.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}
