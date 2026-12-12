package com.odorizzioficial.tecladoia.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardConfig
import kotlin.math.abs
import kotlin.math.roundToInt

private val HANDLE = Color(0xFF8FD6A0)

private const val MAX_KEY_DP = 56
private const val MAX_BOTTOM_DP = 40
private const val MAX_SIDE_DP = 60

/**
 * Altura fixa da janela enquanto se ajusta: a do teclado no maior tamanho possivel.
 * Assim a janela NAO muda enquanto o dedo arrasta (era isso que fazia o ajuste pular sozinho).
 */
fun resizeReserveDp(cfg: KeyboardConfig): Int =
    keysAreaHeightDp(cfg.copy(keyHeightDp = MAX_KEY_DP, bottomPadDp = MAX_BOTTOM_DP))

/**
 * Redimensionar pelo proprio teclado, como no Gboard: segure o Enter e arraste as alças.
 * Alca de cima = altura das teclas, alcas dos lados = margem lateral (largura), alca de baixo = margem inferior.
 *
 * Todas as medidas saem da posicao do dedo dentro de uma area que nao muda de tamanho,
 * entao o arrasto e preciso e nao oscila.
 */
@Composable
fun ResizeOverlay(state: KbState, actions: KbActions) {
    val act = rememberUpdatedState(actions)
    val innerDp = keysAreaHeightDp(state.config)
    Box(Modifier.fillMaxSize()) {
        // O teclado de verdade, encostado embaixo, so para ver o efeito (as teclas nao escrevem aqui).
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(innerDp.dp)) {
            KeysArea(state, NoopActions)
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.30f))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val d = density
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val c0 = state.config
                        val inner0 = keysAreaHeightDp(c0).toFloat()
                        // Posicao atual de cada alca (em dp, medida a partir das bordas da area fixa).
                        val topY = h / d - inner0
                        val bottomY = h / d - c0.bottomPadDp
                        val leftX = c0.sidePadDp.toFloat()
                        val rightX = w / d - c0.sidePadDp
                        val px = down.position.x / d
                        val py = down.position.y / d
                        val inMiddle = py in topY..bottomY
                        val dTop = abs(py - topY)
                        val dBottom = abs(py - bottomY)
                        val dLeft = if (inMiddle) abs(px - leftX) else Float.MAX_VALUE
                        val dRight = if (inMiddle) abs(px - rightX) else Float.MAX_VALUE
                        val best = minOf(dTop, dBottom, dLeft, dRight)
                        // 1 = cima, 2 = esquerda, 3 = baixo, 4 = direita, 0 = longe de qualquer alca
                        val zone = if (best > 34f) 0 else when (best) {
                            dTop -> 1
                            dBottom -> 3
                            dLeft -> 2
                            else -> 4
                        }
                        if (zone != 0) {
                            // Onde o dedo pegou a alca, para ela nao dar um salto no primeiro movimento.
                            val grab = when (zone) {
                                1 -> py - topY
                                3 -> py - bottomY
                                2 -> px - leftX
                                else -> px - rightX
                            }
                            do {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull() ?: break
                                val cfg = state.config
                                val x = c.position.x / d
                                val y = c.position.y / d
                                val hDp = h / d
                                val wDp = w / d
                                when (zone) {
                                    1 -> {
                                        val area = hDp - (y - grab)
                                        val rows = (if (cfg.numberRow) 5 else 4) + (if (cfg.emojiRow) 1 else 0)
                                        val padTop = (4f - cfg.rowGapDp / 2f).coerceAtLeast(0f)
                                        val padBottom = (cfg.bottomPadDp - cfg.rowGapDp / 2f).coerceAtLeast(0f)
                                        val kh = ((area - padTop - padBottom) / rows - cfg.rowGapDp).roundToInt()
                                            .coerceIn(30, MAX_KEY_DP)
                                        if (kh != cfg.keyHeightDp) act.value.onConfig { it.copy(keyHeightDp = kh) }
                                    }
                                    3 -> {
                                        val b = (hDp - (y - grab)).roundToInt().coerceIn(0, MAX_BOTTOM_DP)
                                        if (b != cfg.bottomPadDp) act.value.onConfig { it.copy(bottomPadDp = b) }
                                    }
                                    2 -> {
                                        val s = (x - grab).roundToInt().coerceIn(0, MAX_SIDE_DP)
                                        if (s != cfg.sidePadDp) act.value.onConfig { it.copy(sidePadDp = s) }
                                    }
                                    else -> {
                                        val s = (wDp - (x - grab)).roundToInt().coerceIn(0, MAX_SIDE_DP)
                                        if (s != cfg.sidePadDp) act.value.onConfig { it.copy(sidePadDp = s) }
                                    }
                                }
                                c.consume()
                            } while (c.pressed)
                        }
                    }
                }
                .drawBehind {
                    val cfg = state.config
                    val inner = keysAreaHeightDp(cfg) * density
                    val left = cfg.sidePadDp * density
                    val right = size.width - cfg.sidePadDp * density
                    val top = size.height - inner
                    val bottom = size.height - cfg.bottomPadDp * density
                    val bar = 5.dp.toPx()
                    val len = 56.dp.toPx()
                    val r = CornerRadius(bar, bar)
                    drawRoundRect(
                        HANDLE.copy(alpha = 0.85f), Offset(left, top), Size(right - left, bottom - top),
                        CornerRadius(16.dp.toPx()), style = Stroke(width = 2.dp.toPx())
                    )
                    drawRoundRect(HANDLE, Offset((size.width - len) / 2f, top - bar / 2f), Size(len, bar), r)
                    drawRoundRect(HANDLE, Offset((size.width - len) / 2f, bottom - bar / 2f), Size(len, bar), r)
                    drawRoundRect(HANDLE, Offset(left - bar / 2f, (top + bottom - len) / 2f), Size(bar, len), r)
                    drawRoundRect(HANDLE, Offset(right - bar / 2f, (top + bottom - len) / 2f), Size(bar, len), r)
                }
        )
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(innerDp.dp)) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                PillButton(stringResource(R.string.kb_adj_reset)) {
                    act.value.onHaptic()
                    act.value.onConfig { it.withGboardSize() }
                }
                Spacer(Modifier.height(12.dp))
                PillButton(stringResource(R.string.kb_adj_done), accent = true) {
                    act.value.onHaptic()
                    act.value.onPanel(Panel.KEYS)
                }
            }
        }
    }
}

@Composable
private fun PillButton(text: String, accent: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .width(150.dp)
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(if (accent) HANDLE.copy(alpha = 0.85f) else Color(0xFF3A4A40).copy(alpha = 0.92f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (accent) Color(0xFF06210F) else Color(0xFFE2F5E6), fontSize = 14.sp)
    }
}
