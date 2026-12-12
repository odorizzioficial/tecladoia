package com.odorizzioficial.tecladoia.keyboard.tools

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs

/**
 * Hora digital: a pessoa digita os numeros (como no relogio do celular) e qualquer minuto vale.
 * Digitar 7, 3, 0 vira 07:30. Os botoes - e + ajustam 1 minuto.
 */
@Composable
fun DigitalTimeEntry(hour: Int, minute: Int, modifier: Modifier = Modifier, onChange: (Int, Int) -> Unit) {
    fun set(h: Int, m: Int) = onChange(h.coerceIn(0, 23), m.coerceIn(0, 59))
    fun typed(d: Int) {
        val digits = ("%02d%02d".format(hour, minute) + d).takeLast(4)
        set(digits.substring(0, 2).toInt(), digits.substring(2, 4).toInt())
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth().height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolButton("\u2212", Modifier.width(44.dp).fillMaxSize(), fontSize = 18, onClick = {
                val t = (hour * 60 + minute + 1439) % 1440; set(t / 60, t % 60)
            })
            Text(
                "%02d:%02d".format(hour, minute), color = ToolText, fontSize = 34.sp,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            ToolButton("+", Modifier.width(44.dp).fillMaxSize(), fontSize = 18, onClick = {
                val t = (hour * 60 + minute + 1) % 1440; set(t / 60, t % 60)
            })
        }
        Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (d in 1..5) ToolButton("$d", Modifier.weight(1f).fillMaxSize(), fontSize = 16, onClick = { typed(d) })
        }
        Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (d in listOf(6, 7, 8, 9, 0)) ToolButton("$d", Modifier.weight(1f).fillMaxSize(), fontSize = 16, onClick = { typed(d) })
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
