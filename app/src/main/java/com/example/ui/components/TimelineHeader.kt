package com.example.ui.components

import com.example.ui.theme.LocalIsNoir
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
internal fun TimelineHeader(
    title: String,
    caption: String,
    settingsIcon: ImageVector,
    settingsDescription: String,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    settingsModifier: Modifier = Modifier
) {
    val noir = LocalIsNoir.current
    val accent = MaterialTheme.colorScheme.primary
    Surface(modifier = modifier, shape = RoundedCornerShape(26.dp), color = if (noir) Color.Black else Color(0xFF082844)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 118.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawRect(Brush.linearGradient(if (noir) listOf(Color.Black, Color(0xFF454545)) else listOf(Color(0xFF071D37), lerp(Color(0xFF123653), accent, .55f))))
                val sun = Offset(.77f * w, .76f * h)
                drawCircle(Color.White.copy(.07f), 54.dp.toPx(), sun)
                drawCircle(if (noir) Color.White else Color(0xFFFFDBA9), 31.dp.toPx(), sun)
                repeat(3) { i ->
                    val y = h * (.83f + .075f * i)
                    val path = Path().apply {
                        moveTo(0f, y)
                        cubicTo(.42f*w, y+.17f*h, .61f*w, y-.36f*h, w, y-.08f*h)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(path, if (noir) lerp(Color.LightGray, Color.DarkGray, i*.45f) else lerp(Color(0xFF75E2EB), Color(0xFF094378), i*.44f))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 38.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 14.dp)) {
                    Text(caption, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text(title, style = MaterialTheme.typography.headlineLarge, color = Color.White)
                }
                IconButton(onClick = onSettings, modifier = settingsModifier.background(if (noir) Color.Black.copy(.4f) else Color(0x66071D37), CircleShape)) {
                    Icon(settingsIcon, settingsDescription, tint = Color.White)
                }
            }
        }
    }
}
