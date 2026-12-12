package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs

/**
 * Relogio de ponteiro (24 h) como o do Android: toque ou arraste no mostrador para escolher a hora
 * (anel de fora 0-11, anel de dentro 12-23) e depois os minutos (qualquer minuto, nao so de 5 em 5).
 * Tocar em HH ou MM troca entre hora e minuto.
 */
@Composable
fun ClockTimePicker(hour: Int, minute: Int, modifier: Modifier = Modifier, onChange: (Int, Int) -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    val text = ToolText
    val accent = ToolAccent
    val hourNow by rememberUpdatedState(hour)
    val minuteNow by rememberUpdatedState(minute)
    val change by rememberUpdatedState(onChange)

    Row(
        modifier.fillMaxWidth().height(186.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier.width(92.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            for (i in 0..1) {
                val sel = mode == i
                Box(
                    Modifier
                        .fillMaxWidth().height(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (sel) accent.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.10f))
                        .clickable { mode = i },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "%02d".format(if (i == 0) hour else minute),
                        color = if (sel) Color(0xFF14102B) else text, fontSize = 38.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier
                    .fillMaxHeight().aspectRatio(1f)
                    .pointerInput(mode) {
                        fun pick(pos: androidx.compose.ui.geometry.Offset) {
                            val cx = size.width / 2f
                            val dx = pos.x - cx
                            val dy = pos.y - size.height / 2f
                            val angle = (Math.toDegrees(Math.atan2(dx.toDouble(), -dy.toDouble())) + 360.0) % 360.0
                            if (mode == 0) {
                                val r = Math.hypot(dx.toDouble(), dy.toDouble()) / cx
                                val idx = Math.round(angle / 30.0).toInt() % 12
                                change(idx + if (r < 0.64) 12 else 0, minuteNow)
                            } else {
                                change(hourNow, Math.round(angle / 6.0).toInt() % 60)
                            }
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            pick(down.position)
                            down.consume()
                            while (true) {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull() ?: break
                                if (!c.pressed) break
                                pick(c.position)
                                c.consume()
                            }
                            // Soltou a hora: passa para os minutos, como no relogio do Android.
                            if (mode == 0) mode = 1
                        }
                    }
            ) {
                val r = size.minDimension / 2f
                val c = center
                drawCircle(Color.White.copy(alpha = 0.09f), radius = r, center = c)
                val outer = r * 0.82f
                val inner = r * 0.52f
                fun at(deg: Double, rad: Float) = androidx.compose.ui.geometry.Offset(
                    c.x + (rad * Math.sin(Math.toRadians(deg))).toFloat(),
                    c.y - (rad * Math.cos(Math.toRadians(deg))).toFloat()
                )
                // Marcador (bolinha e ponteiro) na posicao escolhida.
                val selPos = if (mode == 0) at((hour % 12) * 30.0, if (hour >= 12) inner else outer)
                else at(minute * 6.0, outer)
                drawLine(accent, c, selPos, strokeWidth = 2.5f * density)
                drawCircle(accent, radius = 3.5f * density, center = c)
                drawCircle(accent, radius = r * 0.15f, center = selPos)

                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                fun label(txt: String, pos: androidx.compose.ui.geometry.Offset, size: Float, selected: Boolean) {
                    paint.textSize = size
                    paint.color = (if (selected) Color(0xFF14102B) else text).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(txt, pos.x, pos.y - (paint.ascent() + paint.descent()) / 2f, paint)
                }
                if (mode == 0) {
                    for (h in 0..11) label("$h", at(h * 30.0, outer), 15f * density, h == hour)
                    for (h in 12..23) label("$h", at((h - 12) * 30.0, inner), 12f * density, h == hour)
                } else {
                    for (m in 0..55 step 5) label("%02d".format(m), at(m * 6.0, outer), 14f * density, m == minute)
                    // Minuto fora das marcas de 5: o numero aparece dentro da bolinha.
                    if (minute % 5 != 0) label("%02d".format(minute), selPos, 13f * density, true)
                }
            }
        }
    }
}

/** Duas chaves (som e vibracao) guardadas nas preferencias do teclado. Ligadas por padrao. */
@Composable
fun SoundVibrateRow(prefSound: String, prefVibrate: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var sound by remember { mutableStateOf(KeyboardPrefs.getBool(context, prefSound, true)) }
    var vib by remember { mutableStateOf(KeyboardPrefs.getBool(context, prefVibrate, true)) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.kb_timer_sound), color = ToolText, fontSize = 13.sp)
            Switch(sound, { sound = it; KeyboardPrefs.putBool(context, prefSound, it) }, Modifier.padding(start = 6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.kb_timer_vibration), color = ToolText, fontSize = 13.sp)
            Switch(vib, { vib = it; KeyboardPrefs.putBool(context, prefVibrate, it) }, Modifier.padding(start = 6.dp))
        }
    }
}
