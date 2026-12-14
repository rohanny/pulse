package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIsDarkTheme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

// Capture only the wallpaper. Cards must never sample their own rendered content.
@Composable
internal fun WaterLight(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalIsDarkTheme.current
    val accent by animateColorAsState(colors.primary, tween(360), label = "water_light")
    Canvas(modifier.fillMaxSize()) {
        drawRect(colors.background)
        drawRect(Brush.verticalGradient(
            0f to accent.copy(alpha = if (dark) .095f else .075f),
            .48f to accent.copy(alpha = .008f),
            1f to accent.copy(alpha = .035f)
        ))
    }
}

@Composable
internal fun Modifier.liquidGlass(backdrop: Backdrop, shape: Shape = RoundedCornerShape(28.dp)): Modifier {
    val dark = LocalIsDarkTheme.current
    val tint = MaterialTheme.colorScheme.surface.copy(if (dark) .66f else .61f)
    val rim = Brush.linearGradient(listOf(
        Color.White.copy(if (dark) .26f else .90f),
        Color.White.copy(if (dark) .06f else .26f),
        Color.White.copy(if (dark) .14f else .68f)
    ))
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(10.dp.toPx())
            lens(12.dp.toPx(), 20.dp.toPx())
        },
        onDrawSurface = { drawRect(tint) }
    ).border(1.dp, rim, shape).clip(shape)
}

@Composable
internal fun GlassTitle(
    backdrop: Backdrop,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {}
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = modifier.size(48.dp).liquidGlass(backdrop, CircleShape)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
        }
        Text(title, Modifier.weight(1f).padding(horizontal = 14.dp),
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        action()
    }
}

@Composable
internal fun <T> GlassChoices(
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    tag: (T) -> String = { "" },
    select: (T) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val index = choices.indexOf(selected)
    val position by animateFloatAsState(
        index.coerceAtLeast(0).toFloat(), spring(dampingRatio = .94f, stiffness = 540f),
        label = "segment_position"
    )
    Row(Modifier.fillMaxWidth().selectableGroup()
        .background(colors.onSurface.copy(.075f), RoundedCornerShape(26.dp)).padding(4.dp)
        .drawBehind {
            if (index < 0) return@drawBehind
            val slot = size.width / choices.size
            val x = if (layoutDirection == LayoutDirection.Rtl) choices.lastIndex - position else position
            val origin = Offset(x * slot, 0f)
            val bounds = Size(slot, size.height)
            val round = CornerRadius(size.height / 2)
            drawRoundRect(colors.surface, origin, bounds, round)
            drawRoundRect(colors.primary.copy(.24f), origin, bounds, round, style = Stroke(1.dp.toPx()))
        }) {
        choices.forEach { option ->
            val active = option == selected
            val ink by animateColorAsState(
                if (active) colors.primary else colors.onSurface, tween(140), label = "choice_ink"
            )
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                    .selectable(active, role = Role.RadioButton) { select(option) }
                    .then(if (tag(option).isEmpty()) Modifier else Modifier.testTag(tag(option))),
                contentAlignment = Alignment.Center
            ) {
                Text(label(option), style = MaterialTheme.typography.labelLarge,
                    color = ink,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}
