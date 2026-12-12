package dev.padviewer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

private val PRESETS = listOf(
    0xFF2FC4FF, 0xFF4D7CFF, 0xFF8B5CFF, 0xFFFF4F8B, 0xFFFF3B30, 0xFFFF9500,
    0xFFFFCC00, 0xFF34C759, 0xFF00E0B8, 0xFFFFFFFF, 0xFFB0B4BC, 0xFF6E7380,
).map { it.toInt() }

/** HSV colour picker: saturation/value square, hue bar, hex input and presets. */
@Composable
fun ColorPickerDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var hex by remember { mutableStateOf("%06X".format(initial and 0xFFFFFF)) }

    fun current(): Int = Color.hsv(hue, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)).toArgb()
    fun syncHex() {
        hex = "%06X".format(current() and 0xFFFFFF)
    }

    fun setFrom(argb: Int) {
        val t = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, t)
        // Keep the hue when picking grey, so the square doesn't jump.
        if (t[1] > 0.001f) hue = t[0]
        sat = t[1]
        value = t[2]
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = { onPick(current()) }) { Text("決定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Saturation (x) / value (y)
                Canvas(
                    Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { p ->
                                sat = (p.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (p.y / size.height).coerceIn(0f, 1f)
                                syncHex()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                                syncHex()
                            }
                        },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val c = Offset(sat * size.width, (1f - value) * size.height)
                    drawCircle(Color.White, radius = 11.dp.toPx(), center = c, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.4f), radius = 13.dp.toPx(), center = c,
                        style = Stroke(1.dp.toPx()))
                }
                // Hue
                val hues = remember { (0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) } }
                Canvas(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { p ->
                                hue = (p.x / size.width).coerceIn(0f, 1f) * 359.9f
                                syncHex()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                hue = (change.position.x / size.width).coerceIn(0f, 1f) * 359.9f
                                syncHex()
                            }
                        },
                ) {
                    drawRect(Brush.horizontalGradient(hues))
                    val x = hue / 360f * size.width
                    drawCircle(Color.White, radius = size.height / 2f - 2.dp.toPx(), center = Offset(x, size.height / 2f),
                        style = Stroke(3.dp.toPx()))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(56.dp).background(Color(current()), RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                    )
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { s ->
                            val clean = s.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                            hex = clean
                            if (clean.length == 6) setFrom(0xFF000000.toInt() or clean.toInt(16))
                        },
                        prefix = { Text("#") },
                        singleLine = true,
                        label = { Text("HEX") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f),
                    )
                }
                // Presets
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESETS.chunked(6).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { c ->
                                Box(
                                    Modifier.size(32.dp).background(Color(c), CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable {
                                            setFrom(c)
                                            syncHex()
                                        },
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}
