package com.odorizzioficial.tecladoia.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.ColorBoardColors
import com.odorizzioficial.tecladoia.keyboard.KeyboardConfig

private val PRESETS = listOf(
    0xFFFFFFFF, 0xFFF9E4DE, 0xFFFCDCD3, 0xFFFFE0B2, 0xFFFFF59D, 0xFFC8E6C9, 0xFF86F2E4, 0xFFB3E5FC,
    0xFFD1C4E9, 0xFFF8BBD0, 0xFF973311, 0xFFE53935, 0xFFFB8C00, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA,
    0xFF241916, 0xFF1A1C1F, 0xFF33373C, 0xFF000000
).map { it.toInt() }

/** Todas as cores do ColorBoard: cada linha abre um seletor de cor. As mudancas aparecem na previa na hora. */
@Composable
fun ColorBoardSection(cfg: KeyboardConfig, onChange: (KeyboardConfig) -> Unit) {
    var editing by remember { mutableStateOf<String?>(null) }
    val cb = cfg.cb
    val rows = listOf(
        Triple("bg", R.string.kb_cb_bg, cb.background),
        Triple("key", R.string.kb_cb_key, cb.key),
        Triple("special", R.string.kb_cb_special, cb.special),
        Triple("enter", R.string.kb_cb_enter, cb.enter),
        Triple("text", R.string.kb_cb_text, cb.text),
        Triple("chip", R.string.kb_cb_chip, cb.chip),
        Triple("accent", R.string.kb_cb_accent, cb.accent)
    )
    Text(
        stringResource(R.string.kb_cb_colors_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
    )
    rows.forEach { (id, label, color) ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { editing = id }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(label), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
        }
    }
    TextButton(
        onClick = { onChange(cfg.copy(cb = ColorBoardColors())) },
        modifier = Modifier.padding(horizontal = 8.dp)
    ) { Text(stringResource(R.string.kb_cb_reset)) }

    val id = editing
    if (id != null) {
        val current = rows.first { it.first == id }.third
        ColorPickDialog(
            initial = current,
            title = stringResource(rows.first { it.first == id }.second),
            onPick = { picked ->
                onChange(
                    cfg.copy(
                        cb = when (id) {
                            "bg" -> cb.copy(background = picked)
                            "key" -> cb.copy(key = picked)
                            "special" -> cb.copy(special = picked)
                            "enter" -> cb.copy(enter = picked)
                            "text" -> cb.copy(text = picked)
                            "chip" -> cb.copy(chip = picked)
                            else -> cb.copy(accent = picked)
                        }
                    )
                )
            },
            onClose = { editing = null }
        )
    }
}

/** Seletor simples: cores prontas e tres controles (cor, intensidade e brilho). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ColorPickDialog(initial: Int, title: String, onPick: (Int) -> Unit, onClose: () -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var s by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    fun current(): Int = android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    fun apply() = onPick(current())

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(current()))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESETS.forEach { c ->
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    val t = FloatArray(3)
                                    android.graphics.Color.colorToHSV(c, t)
                                    h = t[0]; s = t[1]; v = t[2]
                                    apply()
                                }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.kb_cb_hue), style = MaterialTheme.typography.labelMedium)
                Slider(value = h, onValueChange = { h = it; apply() }, valueRange = 0f..360f)
                Text(stringResource(R.string.kb_cb_sat), style = MaterialTheme.typography.labelMedium)
                Slider(value = s, onValueChange = { s = it; apply() }, valueRange = 0f..1f)
                Text(stringResource(R.string.kb_cb_bri), style = MaterialTheme.typography.labelMedium)
                Slider(value = v, onValueChange = { v = it; apply() }, valueRange = 0f..1f)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.common_ok)) } }
    )
}

/** Vidro Liquido: cor da tecla Enter (padrao, vidro ou qualquer cor) e o modo RGB. */
@Composable
fun EnterKeySection(cfg: KeyboardConfig, onChange: (KeyboardConfig) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Text(
        stringResource(R.string.kb_enter_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
    )
    val options = listOf(0 to R.string.kb_enter_default, 1 to R.string.kb_enter_glass, 2 to R.string.kb_enter_color)
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (mode, label) ->
            androidx.compose.material3.FilterChip(
                selected = cfg.enterMode == mode,
                onClick = {
                    onChange(cfg.copy(enterMode = mode))
                    if (mode == 2) picking = true
                },
                label = { Text(stringResource(label)) }
            )
        }
    }
    if (cfg.enterMode == 2) {
        Row(
            Modifier.fillMaxWidth().clickable { picking = true }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.kb_enter_pick), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
            )
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(cfg.enterColor))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
        }
    }
    com.odorizzioficial.tecladoia.ui.components.ToggleRow(
        title = stringResource(R.string.kb_enter_rgb),
        subtitle = stringResource(R.string.kb_enter_rgb_sub),
        icon = Icons.Rounded.Palette,
        fullText = true,
        checked = cfg.enterRgb,
        onCheckedChange = { onChange(cfg.copy(enterRgb = it)) }
    )
    if (picking) {
        ColorPickDialog(
            initial = cfg.enterColor,
            title = stringResource(R.string.kb_enter_pick),
            onPick = { onChange(cfg.copy(enterMode = 2, enterColor = it)) },
            onClose = { picking = false }
        )
    }
}
