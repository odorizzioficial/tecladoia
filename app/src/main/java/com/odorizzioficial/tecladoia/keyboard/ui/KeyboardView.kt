package com.odorizzioficial.tecladoia.keyboard.ui

import android.os.SystemClock
import com.odorizzioficial.tecladoia.keyboard.tools.EmojiRecents
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.odorizzioficial.tecladoia.keyboard.KeyboardStyle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.odorizzioficial.tecladoia.keyboard.AccentResolver
import com.odorizzioficial.tecladoia.keyboard.KeyboardConfig
import kotlin.math.abs
import kotlin.math.roundToInt

private val ENTER_TINT = Color(0xFF6EA8FF).copy(alpha = 0.55f)
private val SPECIAL_TINT = Color.White.copy(alpha = 0.03f)

/** Disposicao de teclas do estilo Pixel (parecida com a do Google). */
/** Espacos entre teclas. A area de toque de cada tecla ocupa a celula inteira (como no Gboard): sem zonas mortas. */
data class KeyGap(val h: Dp, val v: Dp)

val LocalKeyGap = androidx.compose.runtime.compositionLocalOf { KeyGap(5.dp, 9.dp) }

object PixelLayout {
    const val NUMBERS = "1234567890"
    const val ROW1 = "qwertyuiop"
    const val ROW2 = "asdfghjkl"
    const val ROW3 = "zxcvbnm"
    const val EXTRA = "¡¿«»…‰§¤±¬"
    val SYMBOLS_1 = listOf("1234567890", "@#\$_&-+()/", "*\"':;!?")
    val SYMBOLS_2 = listOf("~`|•√π÷×¶∆", "£¢€¥^°={}\\", "%©®™✓[]")
}

/** [variants] ja esta na ordem em que aparece (invertida quando o popup abre para a esquerda). */
private class PopupData(
    val rect: Rect, val label: String, val variants: List<String>, val selected: Int,
    val left: Float, val top: Float = 0f, val cols: Int = 1, val rows: Int = 1
)

/** Onde o popup de variantes fica: a primeira variante sempre em cima do dedo, como no Gboard. */
private class PopupGeo(val left: Float, val top: Float, val cols: Int, val rows: Int, val reversed: Boolean)

private fun popupGeo(rect: Rect, n: Int, areaWidth: Float, minY: Float, density: Float): PopupGeo {
    val cell = CELL_DP * density
    val margin = 4f * density
    val maxCols = ((areaWidth - 2 * margin) / cell).toInt().coerceAtLeast(1)
    val rows = if (n > maxCols || n > 9) 2 else 1
    val cols = (n + rows - 1) / rows
    val total = cols * cell
    var reversed = false
    val left: Float
    val rightEdge = rect.center.x + cell / 2f
    val leftEdge = rect.center.x - cell / 2f
    if (leftEdge >= margin && leftEdge + total <= areaWidth - margin) {
        left = leftEdge
    } else if (leftEdge < margin && margin + total <= areaWidth - margin) {
        left = margin
    } else if (rightEdge - total >= margin) {
        left = rightEdge - total
        reversed = true
    } else {
        left = ((areaWidth - total) / 2f).coerceAtLeast(margin)
    }
    val heightPx = (if (rows == 1) 52f else 100f) * density
    val top = maxOf(rect.top - heightPx - 6f * density, minY)
    return PopupGeo(left, top, cols, rows, reversed)
}

private class PopupHost {
    var data by mutableStateOf<PopupData?>(null)
    var areaWidthPx by mutableStateOf(0f)
    var minYPx by mutableStateOf(0f)

    // Digitacao por deslizar: onde cada letra esta e o rastro do dedo.
    val rects = HashMap<Char, Rect>()
    val noVariants = HashSet<Char>()
    var trail by mutableStateOf<List<Offset>>(emptyList())

    /** A letra sob o ponto (ou a mais proxima, se o dedo passou entre teclas). */
    fun keyAt(p: Offset, slack: Float, maxDist: Float): Char? {
        var best: Char? = null
        var bd = Float.MAX_VALUE
        for ((c, r) in rects) {
            if (r.inflate(slack).contains(p)) return c
            val d = (r.center - p).getDistance()
            if (d < bd) {
                bd = d
                best = c
            }
        }
        return if (bd <= maxDist) best else null
    }
}

/** Reduz o caminho a pontos separados por pelo menos [step]. */
private fun resample(pts: List<Offset>, step: Float): List<Offset> {
    if (pts.isEmpty()) return pts
    val out = ArrayList<Offset>()
    out.add(pts.first())
    for (p in pts) if ((p - out.last()).getDistance() >= step) out.add(p)
    if (out.last() != pts.last()) out.add(pts.last())
    return out
}

/** Teclas em que o caminho muda de direcao: a palavra precisa ter essas letras. */
private fun cornerKeys(pts: List<Offset>, keyAt: (Offset) -> Char?): String {
    val out = LinkedHashSet<Char>()
    pts.firstOrNull()?.let { p -> keyAt(p)?.let { out.add(it) } }
    for (j in 2 until pts.size - 2) {
        val v1 = pts[j] - pts[j - 2]
        val v2 = pts[j + 2] - pts[j]
        val l1 = v1.getDistance()
        val l2 = v2.getDistance()
        if (l1 == 0f || l2 == 0f) continue
        val cos = (v1.x * v2.x + v1.y * v2.y) / (l1 * l2)
        if (cos < 0.3f) keyAt(pts[j])?.let { out.add(it) }
    }
    pts.lastOrNull()?.let { p -> keyAt(p)?.let { out.add(it) } }
    return out.joinToString("")
}

private const val CELL_DP = 42f

/** Borda esquerda do popup de variantes: centrado na tecla e sem sair da janela. */
private fun popupLeft(rect: Rect, count: Int, areaWidth: Float, density: Float): Float {
    val total = CELL_DP * density * count
    val margin = 4f * density
    val ideal = rect.center.x - total / 2f
    return ideal.coerceIn(margin, (areaWidth - total - margin).coerceAtLeast(margin))
}

/** A tecla acende rapido ao tocar e apaga devagar ao soltar, como no Gboard (sem piscar seco). */
@Composable
private fun animLift(pressed: Boolean, target: Float): Float {
    val v by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) target else 0f,
        androidx.compose.animation.core.tween(
            durationMillis = if (pressed) 30 else 140,
            easing = androidx.compose.animation.core.LinearOutSlowInEasing
        ),
        label = "keylift"
    )
    return v
}

private enum class Wait { UP, CANCEL, TIMEOUT }

private suspend fun AwaitPointerEventScope.waitEnd(timeoutMs: Long): Wait {
    var result = Wait.TIMEOUT
    withTimeoutOrNull(timeoutMs) {
        result = if (waitForUpOrCancellation() != null) Wait.UP else Wait.CANCEL
    }
    return result
}

/** Altura total da area de teclas para a configuracao dada. */
fun keysAreaHeightDp(cfg: KeyboardConfig): Int = keysAreaHeightF(cfg).let { Math.ceil(it.toDouble()).toInt() }

private fun keysAreaHeightF(cfg: KeyboardConfig): Float {
    val rows = (if (cfg.numberRow) 5 else 4) + (if (cfg.emojiRow) 1 else 0)
    return rows * (cfg.keyHeightDp + cfg.rowGapDp) + padTopDp(cfg) + padBottomDp(cfg)
}

/** Onde comeca a ultima fileira (emoji, espaco, ponto...) dentro da area de teclas, em dp. */
fun bottomRowTopDp(cfg: KeyboardConfig): Float =
    keysAreaHeightF(cfg) - padBottomDp(cfg) - (cfg.keyHeightDp + cfg.rowGapDp)

private fun padTopDp(cfg: KeyboardConfig) = (4 - cfg.rowGapDp / 2f).coerceAtLeast(0f)
private fun padBottomDp(cfg: KeyboardConfig) = (cfg.bottomPadDp - cfg.rowGapDp / 2f).coerceAtLeast(0f)

/**
 * Teclas e variantes. O popup de acentos e desenhado dentro da propria janela
 * do teclado (por cima da barra de cima), para nunca ser cortado.
 */
@Composable
fun KeysArea(state: KbState, actions: KbActions, modifier: Modifier = Modifier) {
    val cfg = state.config
    val env = LocalGlass.current
    val host = remember { PopupHost() }
    var areaOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val keyH = cfg.keyHeightDp.dp

    val glideOn = cfg.gestures && state.dictReady && state.layer == Layer.LETTERS && !state.typing
    val longMs = cfg.longPressMs
    Box(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                areaOrigin = it.positionInRoot()
                host.areaWidthPx = it.size.width.toFloat()
                host.minYPx = it.positionInRoot().y - (KeyboardConfig.STRIP_DP - 2) * density.density
            }
            .pointerInput(glideOn, longMs) {
                if (!glideOn) return@pointerInput
                val slop = 22.dp.toPx()
                val gap = cfg.keyGapDp.dp.toPx()
                val keyPx = cfg.keyHeightDp.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val start = areaOrigin + down.position
                    val startKey = host.keyAt(start, gap / 2f, keyPx) ?: return@awaitEachGesture
                    val limit = if (startKey in host.noVariants) 1500L else longMs.toLong()
                    val pts = ArrayList<Offset>()
                    pts.add(start)
                    var gliding = false
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            if (gliding) {
                                ch.consume()
                                val rs = resample(pts, 10.dp.toPx())
                                val keyOf = { p: Offset -> host.keyAt(p, gap / 2f, keyPx) }
                                val sb = StringBuilder()
                                rs.forEach { p -> keyOf(p)?.let { c -> if (sb.isEmpty() || sb.last() != c) sb.append(c) } }
                                val corners = cornerKeys(rs, keyOf)
                                host.trail = emptyList()
                                if (sb.length >= 2) actions.onGlide(sb.toString(), corners)
                            }
                            break
                        }
                        val p = areaOrigin + ch.position
                        if (!gliding) {
                            if (ch.uptimeMillis - down.uptimeMillis > limit) break
                            val k = host.keyAt(p, gap / 2f, keyPx)
                            if ((p - start).getDistance() > slop && k != null && k != startKey) gliding = true
                        }
                        if (gliding) {
                            pts.add(p)
                            ch.consume()
                            host.trail = pts.toList()
                        }
                    }
                    host.trail = emptyList()
                }
            }
            .drawWithContent {
                drawContent()
                val t = host.trail
                if (t.size > 1) {
                    val path = Path()
                    path.moveTo(t[0].x - areaOrigin.x, t[0].y - areaOrigin.y)
                    for (i in 1 until t.size) path.lineTo(t[i].x - areaOrigin.x, t[i].y - areaOrigin.y)
                    drawPath(
                        path, env.palette.text.copy(alpha = 0.6f),
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = (cfg.sidePadDp - cfg.keyGapDp / 2f).coerceAtLeast(0f).dp,
                    end = (cfg.sidePadDp - cfg.keyGapDp / 2f).coerceAtLeast(0f).dp,
                    top = padTopDp(cfg).dp, bottom = padBottomDp(cfg).dp
                ),
        ) {
          CompositionLocalProvider(LocalKeyGap provides KeyGap(cfg.keyGapDp.dp, cfg.rowGapDp.dp)) {
            val shifted = state.shift != ShiftMode.OFF
            if (cfg.emojiRow) {
                // Emojis recentes sobre os numeros (e sobre os simbolos).
                val ctx = androidx.compose.ui.platform.LocalContext.current
                EmojiRecents.load(ctx)
                val recent = EmojiRecents.list
                val shown = (recent + EmojiRecents.STARTERS.filter { it !in recent }).take(10)
                KeyRow(cfg) {
                    shown.forEach { e ->
                        ActionKey(
                            weight = 1f, height = keyH, env = env, actions = actions,
                            onTap = { actions.onText(e); EmojiRecents.add(ctx, e) },
                            tint = Color.White.copy(alpha = 0.06f), text = e, textSp = 20
                        )
                    }
                }
            }
            if (state.layer == Layer.LETTERS) {
                if (cfg.numberRow) {
                    KeyRow(cfg) {
                        PixelLayout.NUMBERS.forEach { c ->
                            CharKey(c.toString(), null, cfg, env, keyH, actions, false, host = host)
                        }
                    }
                }
                KeyRow(cfg) {
                    PixelLayout.ROW1.forEachIndexed { i, c ->
                        val hint = if (!cfg.numberRow) PixelLayout.NUMBERS[i] else null
                        CharKey(c.toString(), hint, cfg, env, keyH, actions, shifted, host = host, letter = true)
                    }
                }
                KeyRow(cfg) {
                    // Gboard: a 2a fileira e deslocada meia tecla de cada lado.
                    if (!cfg.showCedilla) Spacer(Modifier.weight(0.5f))
                    PixelLayout.ROW2.forEach { c ->
                        CharKey(c.toString(), null, cfg, env, keyH, actions, shifted, host = host, letter = true)
                    }
                    if (cfg.showCedilla) {
                        CharKey("ç", null, cfg, env, keyH, actions, shifted, host = host)
                    } else Spacer(Modifier.weight(0.5f))
                }
                KeyRow(cfg) {
                    ActionKey(
                        weight = 1.5f, height = keyH, env = env,
                        icon = if (state.shift == ShiftMode.LOCK) Icons.Rounded.KeyboardCapslock else Icons.Rounded.KeyboardArrowUp,
                        tint = if (shifted) Color.White.copy(alpha = 0.22f) else SPECIAL_TINT,
                        actions = actions, onTap = actions::onShift
                    )
                    PixelLayout.ROW3.forEach { c ->
                        CharKey(c.toString(), null, cfg, env, keyH, actions, shifted, host = host, letter = true)
                    }
                    BackspaceKey(1.5f, keyH, env, actions, cfg)
                }
            } else {
                val rows = if (state.layer == Layer.SYMBOLS_1) PixelLayout.SYMBOLS_1 else PixelLayout.SYMBOLS_2
                // Com a fileira de numeros ligada, uma fileira extra mantem a mesma altura das letras.
                if (cfg.numberRow) {
                    KeyRow(cfg) {
                        PixelLayout.EXTRA.forEach { c ->
                            CharKey(c.toString(), null, cfg, env, keyH, actions, false, host = host)
                        }
                    }
                }
                rows.forEachIndexed { index, row ->
                    KeyRow(cfg) {
                        if (index == 2) {
                            ActionKey(
                                weight = 1.5f, height = keyH, env = env,
                                text = if (state.layer == Layer.SYMBOLS_1) "=\\<" else "?123",
                                tint = SPECIAL_TINT, actions = actions,
                                onTap = { actions.onLayer(if (state.layer == Layer.SYMBOLS_1) Layer.SYMBOLS_2 else Layer.SYMBOLS_1) }
                            )
                        }
                        row.forEach { c ->
                            CharKey(c.toString(), null, cfg, env, keyH, actions, false, host = host)
                        }
                        if (index == 2) BackspaceKey(1.5f, keyH, env, actions, cfg)
                    }
                }
            }
            // Ultima fileira: simbolos, virgula, emoji, espaco, ponto, enter.
            KeyRow(cfg) {
                ActionKey(
                    weight = 1.5f, height = keyH, env = env,
                    text = if (state.layer == Layer.LETTERS) "?123" else "ABC",
                    tint = SPECIAL_TINT, actions = actions,
                    onTap = { actions.onLayer(if (state.layer == Layer.LETTERS) Layer.SYMBOLS_1 else Layer.LETTERS) }
                )
                CharKey(",", null, cfg, env, keyH, actions, false, weight = 1f, host = host)
                CustomSlot(cfg.emojiKey, cfg, env, keyH, actions, host)
                SpaceKey(4f, keyH, env, actions, cfg)
                CustomSlot(cfg.periodKey, cfg, env, keyH, actions, host)
                val enterIcon: ImageVector = when (state.enterKind) {
                    EnterKind.SEARCH -> Icons.Rounded.Search
                    EnterKind.SEND -> Icons.AutoMirrored.Rounded.Send
                    EnterKind.DONE, EnterKind.GO -> Icons.Rounded.Check
                    else -> Icons.AutoMirrored.Rounded.KeyboardReturn
                }
                // Vidro Liquido: o Enter pode ter cor propria, ficar em vidro ou ter a luz RGB.
                val glassSkin = cfg.style == KeyboardStyle.PIXEL_GLASS
                val enterTint = if (!glassSkin) ENTER_TINT else when (cfg.enterMode) {
                    1 -> Color.White.copy(alpha = 0.07f)
                    2 -> Color(cfg.enterColor).copy(alpha = 0.75f)
                    else -> ENTER_TINT
                }
                val enterEnv = if (glassSkin && cfg.enterRgb && env.rgbPhase != null) GlassEnv(
                    env.backdrop, env.refraction, env.keyAlpha, env.solid,
                    palette = SkinPalette.GLASS_ENTER_RGB, rgbPhase = env.rgbPhase, spanPx = env.spanPx
                ) else env
                val enterInk = if (glassSkin && cfg.enterMode == 2 && Color(cfg.enterColor).luminance() > 0.6f) Color(0xFF1B1B1B) else null
                ActionKey(
                    weight = 1.5f, height = keyH, env = enterEnv, icon = enterIcon, inkOverride = enterInk,
                    tint = enterTint, actions = actions, onTap = actions::onEnter, lift = 0.08f,
                    onLong = { actions.onStripItem("tool:ADJUST") }, longMs = cfg.longPressMs.toLong()
                )
            }
          }
        }

        // Popup de variantes / previa da tecla.
        host.data?.let { p ->
            if (p.variants.isEmpty()) {
                // Nunca acima do topo da janela (a barra de cima tem STRIP_DP): na fileira de numeros o popup desce um pouco.
                val minY = areaOrigin.y - with(density) { (KeyboardConfig.STRIP_DP - 2).dp.toPx() }
                val y = maxOf(p.rect.top - with(density) { 58.dp.toPx() }, minY)
                val x = p.rect.center.x - with(density) { 26.dp.toPx() }
                Row(
                    Modifier
                        .offset { IntOffset((x - areaOrigin.x).roundToInt(), (y - areaOrigin.y).roundToInt()) }
                        .width(52.dp)
                        .height(52.dp)
                        .glassPane(14f, env.palette.popup.copy(alpha = 0.97f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        p.label, color = env.palette.text, fontSize = 26.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Column(
                    Modifier
                        .offset { IntOffset((p.left - areaOrigin.x).roundToInt(), (p.top - areaOrigin.y).roundToInt()) }
                        .width((CELL_DP * p.cols).dp)
                        .height(if (p.rows == 1) 52.dp else 100.dp)
                        .glassPane(14f, env.palette.popup.copy(alpha = 0.97f)),
                    verticalArrangement = Arrangement.Center
                ) {
                    p.variants.chunked(p.cols).forEachIndexed { r, line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            line.forEachIndexed { c, v ->
                                Box(
                                    Modifier
                                        .width(CELL_DP.dp)
                                        .height(if (p.rows == 1) 44.dp else 46.dp)
                                        .then(
                                            if (r * p.cols + c == p.selected) Modifier.glassPane(10f, Color(0xFF6EA8FF).copy(alpha = 0.65f))
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(v, color = env.palette.text, fontSize = 22.sp)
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
private fun KeyRow(cfg: KeyboardConfig, sidePad: Dp = 0.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = sidePad),
        content = content
    )
}

/** Tecla de letra, numero ou simbolo: toque escreve, segurar abre as variantes. */
@Composable
private fun RowScope.CharKey(
    base: String,
    hint: Char?,
    cfg: KeyboardConfig,
    env: GlassEnv,
    height: Dp,
    actions: KbActions,
    shifted: Boolean,
    host: PopupHost,
    weight: Float = 1f,
    letter: Boolean = false
) {
    val gap = LocalKeyGap.current
    val shown = if (shifted) base.uppercase() else base
    val variants = remember(shown, hint, cfg.accentLangs, cfg.longPressChars) {
        val list = mutableListOf<String>()
        if (cfg.longPressChars) {
            // Acentos primeiro (o agudo na frente); o numero da tecla fica por ultimo.
            shown.firstOrNull()?.let { list.addAll(AccentResolver.variants(it, cfg.accentLangs)) }
            if (hint != null) list.add(hint.toString())
        }
        list.distinct()
    }
    var rect by remember { mutableStateOf(Rect.Zero) }
    var pressed by remember { mutableStateOf(false) }
    val currentActions by rememberUpdatedState(actions)
    val currentVariants by rememberUpdatedState(variants)
    val currentShown by rememberUpdatedState(shown)
    val currentCfg by rememberUpdatedState(cfg)
    if (letter) {
        DisposableEffect(base) { onDispose { host.rects.remove(base[0]) } }
    }

    Box(
        Modifier
            .weight(weight)
            .height(height + gap.v)
            .onGloballyPositioned {
                rect = Rect(it.positionInRoot(), it.size.toSize())
                if (letter) {
                    host.rects[base[0]] = rect
                    if (variants.isEmpty()) host.noVariants.add(base[0]) else host.noVariants.remove(base[0])
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentActions.onHaptic()
                    host.data = PopupData(rect, currentShown, emptyList(), 0, 0f)
                    val vs = currentVariants
                    when (waitEnd(currentCfg.longPressMs.toLong())) {
                        Wait.UP -> currentActions.onText(currentShown)
                        Wait.CANCEL -> Unit
                        Wait.TIMEOUT -> {
                            if (vs.isEmpty()) {
                                // Sem variantes: segurar vale por um toque quando soltar.
                                if (waitForUpOrCancellation() != null) currentActions.onText(currentShown)
                            } else {
                                val cellPx = CELL_DP * density
                                val geo = popupGeo(rect, vs.size, host.areaWidthPx, host.minYPx, density)
                                // Duas fileiras: a primeira variante fica na fileira de baixo, em cima do dedo.
                                val shownList: List<String> = if (geo.rows == 1) {
                                    if (geo.reversed) vs.reversed() else vs
                                } else {
                                    val bottom = vs.take(geo.cols)
                                    val top = vs.drop(geo.cols)
                                    val pad = List(geo.cols - top.size) { "" }
                                    if (geo.reversed) pad + top.reversed() + bottom.reversed() else top + pad + bottom
                                }
                                val rowPx = 46f * density
                                fun pick(x: Float, y: Float): Int {
                                    val col = ((x - geo.left) / cellPx).toInt().coerceIn(0, geo.cols - 1)
                                    val row = if (geo.rows == 1) 0
                                    else ((y - geo.top - 4f * density) / rowPx).toInt().coerceIn(0, geo.rows - 1)
                                    return (row * geo.cols + col).coerceIn(0, shownList.size - 1)
                                }
                                // Soltando sem mexer vale a primeira variante (o acento agudo no E, o A com agudo...).
                                var sel = if (geo.rows == 1) (if (geo.reversed) shownList.size - 1 else 0)
                                else (if (geo.reversed) shownList.size - 1 else geo.cols)
                                var committed = false
                                while (true) {
                                    host.data = PopupData(rect, currentShown, shownList, sel, geo.left, geo.top, geo.cols, geo.rows)
                                    val change = awaitPointerEvent().changes.firstOrNull() ?: break
                                    sel = pick(rect.left + change.position.x, rect.top + change.position.y)
                                    change.consume()
                                    if (!change.pressed) {
                                        committed = true
                                        break
                                    }
                                }
                                if (committed && shownList[sel].isNotEmpty()) currentActions.onText(shownList[sel])
                            }
                        }
                    }
                    pressed = false
                    host.data = null
                }
            }
            .padding(horizontal = gap.h / 2, vertical = gap.v / 2)
            .glassKey(env, cornerDp = 12f, lift = animLift(pressed, 0.25f)),
        contentAlignment = Alignment.Center
    ) {
        Text(shown, color = env.palette.text, fontSize = cfg.fontSp.sp, fontWeight = FontWeight.Normal)
        val corner = hint?.toString() ?: if (cfg.showCharHints && cfg.longPressChars) variants.firstOrNull() else null
        if (corner != null) {
            Text(
                corner, color = env.palette.text.copy(alpha = 0.5f), fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 5.dp)
            )
        }
    }
}

/**
 * A tecla do emoji e a do ponto: cada uma faz o que a pessoa escolheu (emoji, ponto, uma ferramenta ou um botao de texto).
 * Segurar a tecla de atalho abre "Personalizar tecla".
 */
@Composable
private fun RowScope.CustomSlot(
    id: String,
    cfg: KeyboardConfig,
    env: GlassEnv,
    keyH: Dp,
    actions: KbActions,
    host: PopupHost
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val longMs = cfg.longPressMs.toLong()
    val openCfg = { actions.onStripItem("tool:KEYCFG") }
    when {
        id == "char:." -> CharKey(".", null, cfg, env, keyH, actions, false, weight = 1f, host = host)
        id.startsWith("tool:") -> ActionKey(
            weight = 1f, height = keyH, env = env,
            icon = com.odorizzioficial.tecladoia.keyboard.tools.toolIcon(id) ?: Icons.Rounded.EmojiEmotions,
            tint = SPECIAL_TINT, actions = actions,
            onTap = { actions.onStripItem(id) }, onLong = openCfg, longMs = longMs
        )
        id.startsWith("snip:") -> {
            val snip = remember(id) {
                com.odorizzioficial.tecladoia.keyboard.SnippetStore.load(context).firstOrNull { "snip:${it.id}" == id }
            }
            ActionKey(
                weight = 1f, height = keyH, env = env,
                text = snip?.name?.take(4) ?: "?", tint = SPECIAL_TINT, actions = actions,
                onTap = { snip?.let { actions.onInsert(it.text) } }, onLong = openCfg, longMs = longMs
            )
        }
        else -> ActionKey(
            weight = 1f, height = keyH, env = env, icon = Icons.Rounded.EmojiEmotions,
            tint = SPECIAL_TINT, actions = actions,
            onTap = { actions.onPanel(Panel.EMOJI) }, onLong = openCfg, longMs = longMs
        )
    }
}

/** Tecla de funcao (shift, simbolos, enter...) que reage a um toque e, se pedido, a um segurar. */
@Composable
private fun RowScope.ActionKey(
    weight: Float,
    height: Dp,
    env: GlassEnv,
    actions: KbActions,
    onTap: () -> Unit,
    tint: Color,
    icon: ImageVector? = null,
    text: String? = null,
    lift: Float = 0f,
    onLong: (() -> Unit)? = null,
    longMs: Long = 350L,
    textSp: Int = 14,
    inkOverride: Color? = null
) {
    val gap = LocalKeyGap.current
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val longAction by rememberUpdatedState(onLong)
    val act by rememberUpdatedState(actions)
    Box(
        Modifier
            .weight(weight)
            .height(height + gap.v)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    act.onHaptic()
                    if (longAction == null) {
                        val end = waitForUpOrCancellation()
                        pressed = false
                        if (end != null) tap()
                    } else {
                        when (waitEnd(longMs)) {
                            Wait.UP -> tap()
                            Wait.CANCEL -> Unit
                            Wait.TIMEOUT -> {
                                longAction?.invoke()
                                waitForUpOrCancellation()
                            }
                        }
                        pressed = false
                    }
                }
            }
            .padding(horizontal = gap.h / 2, vertical = gap.v / 2)
            .glassKey(env, cornerDp = 12f, lift = lift + animLift(pressed, 0.25f), tint = tint),
        contentAlignment = Alignment.Center
    ) {
        val ink = inkOverride ?: if (tint.alpha > 0.3f) env.palette.onEnter else env.palette.text
        if (icon != null) Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        if (text != null) Text(text, color = ink, fontSize = textSp.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Apagar: um toque apaga um caractere; segurar repete cada vez mais rapido (comeca em 0,3 s).
 * No modo gestos, deslizar para a esquerda apaga palavra por palavra.
 */
@Composable
private fun RowScope.BackspaceKey(weight: Float, height: Dp, env: GlassEnv, actions: KbActions, cfg: KeyboardConfig) {
    val gap = LocalKeyGap.current
    var pressed by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(actions)
    val gestures by rememberUpdatedState(cfg.gestures)
    Box(
        Modifier
            .weight(weight)
            .height(height + gap.v)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    act.onHaptic()
                    act.onBackspace()
                    val startX = down.position.x
                    val stepPx = 28.dp.toPx()
                    var swiped = false
                    var stepped = 0
                    var repeats = 0
                    // O proximo apagar e marcado pelo relogio; movimentos do dedo nao atrasam.
                    var nextAt = SystemClock.uptimeMillis() + 300L
                    while (true) {
                        val wait = (nextAt - SystemClock.uptimeMillis()).coerceAtLeast(1L)
                        val ev = withTimeoutOrNull(wait) { awaitPointerEvent() }
                        if (ev != null) {
                            val ch = ev.changes.firstOrNull()
                            if (ch == null || !ch.pressed) break
                            val dragX = ch.position.x - startX
                            if (gestures && dragX < -stepPx * (stepped + 1)) {
                                swiped = true
                                stepped++
                                act.onDeleteWord()
                                act.onHaptic()
                            }
                        }
                        val now = SystemClock.uptimeMillis()
                        if (now >= nextAt) {
                            if (!swiped) {
                                act.onBackspace()
                                repeats++
                            }
                            nextAt = now + when {
                                repeats > 12 -> 28L
                                repeats > 4 -> 45L
                                else -> 70L
                            }
                        }
                    }
                    pressed = false
                }
            }
            .padding(horizontal = gap.h / 2, vertical = gap.v / 2)
            .glassKey(env, cornerDp = 12f, lift = animLift(pressed, 0.25f), tint = SPECIAL_TINT),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.AutoMirrored.Rounded.Backspace, null, tint = env.palette.text, modifier = Modifier.size(22.dp))
    }
}

/** Espaco: toque escreve; no modo gestos, deslizar move o cursor. */
@Composable
private fun RowScope.SpaceKey(weight: Float, height: Dp, env: GlassEnv, actions: KbActions, cfg: KeyboardConfig) {
    val gap = LocalKeyGap.current
    var pressed by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(actions)
    val gestures by rememberUpdatedState(cfg.gestures)
    Box(
        Modifier
            .weight(weight)
            .height(height + gap.v)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    act.onHaptic()
                    val stepPx = 14.dp.toPx()
                    val slop = 10.dp.toPx()
                    var moved = false
                    var applied = 0
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull() ?: break
                        if (!ch.pressed) {
                            if (!moved) act.onText(" ")
                            break
                        }
                        val dx = ch.position.x - down.position.x
                        if (gestures && (moved || abs(dx) > slop)) {
                            moved = true
                            val steps = (dx / stepPx).toInt()
                            if (steps != applied) {
                                act.onCursor(steps - applied)
                                applied = steps
                            }
                            ch.consume()
                        }
                    }
                    pressed = false
                }
            }
            .padding(horizontal = gap.h / 2, vertical = gap.v / 2)
            .glassKey(env, cornerDp = 12f, lift = animLift(pressed, 0.2f)),
        contentAlignment = Alignment.Center
    ) {}
}
