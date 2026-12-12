package com.odorizzioficial.tecladoia.keyboard.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.LinearGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance

/*
 * Vidro liquido do teclado.
 *
 * A ideia vem do WM Keyboard (wasi-master/wmkeyboard, licenca MIT): a janela de
 * um teclado nao enxerga o app que fica atras dela, entao o "vidro" e feito
 * sobre um fundo proprio (aqui, o cinza "ash" escuro, estilo iOS) que cada tecla
 * amostra no lugar onde esta. Do Android 13 em diante um pequeno shader (AGSL)
 * entorta esse fundo na borda da tecla, separa um pouco as cores e acende um
 * fio de luz, como uma lente grossa. Abaixo disso a tecla fica em vidro fosco
 * translucido, com o mesmo fio de luz. O shader abaixo e original deste projeto.
 */

/** O fundo que as teclas amostram, e o quanto elas entortam e deixam passar. */
class GlassEnv(
    val backdrop: ImageBitmap?,
    val refraction: Float,
    val keyAlpha: Float,
    /** Layouts de teclas solidas (ModBoard, Gboard claro, RGB): sem vidro nem lente. */
    val solid: Boolean = false,
    val palette: SkinPalette = SkinPalette.GLASS,
    /** Layout RGB: fase da animacao (0..1), lida so na hora de desenhar. */
    val rgbPhase: androidx.compose.runtime.State<Float>? = null,
    /** Layout RGB: largura da janela, para espalhar o arco-iris pelas colunas. */
    val spanPx: Float = 1f
)

/** Cores de cada layout. */
class SkinPalette(
    val background: Color,
    val letter: Color,
    val special: Color,
    val enter: Color,
    val chip: Color,
    val accent: Color,
    val text: Color,
    /** Cor do icone sobre a tecla de acao (enter). */
    val onEnter: Color,
    /** Fundo do popup de variantes. */
    val popup: Color,
    /** Sombra leve embaixo das teclas (Gboard claro). */
    val keyShadow: Boolean = false,
    /** Luz colorida embaixo das teclas (RGB). */
    val rgb: Boolean = false
) {
    companion object {
        val GLASS = SkinPalette(
            Color(0xFF1A1C1F), Color(0xFF33373C), Color(0xFF3B4858), Color(0xFF4A6FA5), Color(0xFF2D3035),
            Color(0xFF3E5C94), Color(0xFFF2F2F7), Color(0xFFF2F2F7), Color(0xFF2C2E33)
        )
        /** Vidro Liquido com so a tecla Enter em modo RGB. */
        val GLASS_ENTER_RGB = SkinPalette(
            Color(0xFF1A1C1F), Color(0xFF33373C), Color(0xFF3B4858), Color(0xFF4A6FA5), Color(0xFF2D3035),
            Color(0xFF3E5C94), Color(0xFFF2F2F7), Color(0xFFF2F2F7), Color(0xFF2C2E33),
            rgb = true
        )
        val MODBOARD = SkinPalette(
            Color(0xFF1A1C1F), Color(0xFF33373C), Color(0xFF3B4858), Color(0xFF4A6FA5), Color(0xFF2D3035),
            Color(0xFF3E5C94), Color(0xFFF2F2F7), Color(0xFFF2F2F7), Color(0xFF2C2E33)
        )

        /** Gboard claro: tons quentes, teclas brancas e a tecla de acao terracota. */
        val GBOARD_LIGHT = SkinPalette(
            Color(0xFFF9E4DE), Color(0xFFFFFFFF), Color(0xFFFCDCD3), Color(0xFF973311), Color(0xFFFFFFFF),
            Color(0xFF86F2E4), Color(0xFF241916), Color(0xFFFFFFFF), Color(0xFFFFFFFF),
            keyShadow = true
        )

        /** RGB: vidro liquido com luz colorida; texto bem claro para ler com folga. */
        val RGB = SkinPalette(
            Color(0xFF120A14), Color(0xFF33373C), Color(0xFF3B4858), Color(0xFF4A6FA5), Color(0xFF2D3035),
            Color(0xFF3E5C94), Color(0xFFFFFFFF), Color(0xFFFFFFFF), Color(0xFF2C2E33),
            rgb = true
        )

        /** ColorBoard: todas as cores vem da escolha da pessoa. */
        fun colorBoard(cb: com.odorizzioficial.tecladoia.keyboard.ColorBoardColors): SkinPalette {
            val key = Color(cb.key)
            val enter = Color(cb.enter)
            return SkinPalette(
                background = Color(cb.background), letter = key, special = Color(cb.special), enter = enter,
                chip = Color(cb.chip), accent = Color(cb.accent), text = Color(cb.text),
                onEnter = if (enter.luminance() > 0.55f) Color(0xFF1B1B1B) else Color.White,
                popup = key, keyShadow = key.luminance() > 0.5f
            )
        }

        fun of(
            style: com.odorizzioficial.tecladoia.keyboard.KeyboardStyle,
            cb: com.odorizzioficial.tecladoia.keyboard.ColorBoardColors = com.odorizzioficial.tecladoia.keyboard.ColorBoardColors()
        ) = when (style) {
            com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.PIXEL_GLASS -> GLASS
            com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.MODBOARD -> MODBOARD
            com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.GBOARD_LIGHT -> colorBoard(cb)
            com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.RGB -> RGB
        }
    }
}

/** As sete cores do arco-iris RGB, deslocadas pela fase da animacao. */
fun rgbColor(turn: Float, sat: Float = 0.75f): Color {
    val h = ((turn % 1f) + 1f) % 1f * 360f
    return Color.hsv(h, sat, 1f)
}

/** Cores do layout ModBoard (tema escuro no estilo do teclado do Pixel). */
object ModBoardColors {
    val Background = Color(0xFF1A1C1F)
    val Letter = Color(0xFF33373C)
    val Special = Color(0xFF3B4858)
    val Enter = Color(0xFF4A6FA5)
    val Chip = Color(0xFF2D3035)
    val Accent = Color(0xFF3E5C94)
}

val LocalGlass = compositionLocalOf { GlassEnv(null, 0.6f, 0.9f) }

/** Fundo cinza "ash": gradiente escuro com manchas suaves, para a lente ter o que entortar. */
fun buildAshBackdrop(width: Int, height: Int): Bitmap {
    val w = width.coerceAtLeast(2)
    val h = height.coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(
        0f, 0f, 0f, h.toFloat(),
        intArrayOf(0xFF3A3D43.toInt(), 0xFF26282C.toInt(), 0xFF1B1C1F.toInt()),
        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    fun blob(cx: Float, cy: Float, r: Float, color: Int) {
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        bp.shader = RadialGradient(
            cx * w, cy * h, r * w, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bp)
    }
    blob(0.18f, 0.28f, 0.55f, 0x773C6EA8)
    blob(0.82f, 0.62f, 0.60f, 0x6A7A4BA0)
    blob(0.52f, 0.95f, 0.50f, 0x4455808F)
    // Faixas de luz: sem elas o fundo e liso e a refracao nao tem o que entortar.
    val streak = Paint(Paint.ANTI_ALIAS_FLAG)
    streak.shader = LinearGradient(
        0f, 0f, w.toFloat(), h * 0.6f,
        intArrayOf(0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF), floatArrayOf(0.2f, 0.35f, 0.5f), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), streak)
    val streak2 = Paint(Paint.ANTI_ALIAS_FLAG)
    streak2.shader = LinearGradient(
        0f, h.toFloat(), w.toFloat(), h * 0.3f,
        intArrayOf(0x00FFFFFF, 0x2AFFFFFF, 0x00FFFFFF), floatArrayOf(0.5f, 0.65f, 0.8f), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), streak2)
    return bmp
}

object LiquidLens {
    /** Android 13+ e o programa compila neste aparelho (feito uma vez e lembrado). */
    val available: Boolean by lazy {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runCatching { RuntimeShader(SOURCE) }.isSuccess
    }

    // language=AGSL
    private const val SOURCE = """
        uniform shader backdrop;
        uniform float2 size;
        uniform float radius;
        uniform float bevel;
        uniform float refractPx;
        uniform float lift;
        uniform float rim;

        float roundBox(float2 p, float2 ext, float r) {
            float2 q = abs(p) - ext + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 p) {
            float2 c = size * 0.5;
            float2 l = p - c;
            float d = roundBox(l, c, radius);
            float2 n = float2(
                roundBox(l + float2(1.0, 0.0), c, radius) - roundBox(l - float2(1.0, 0.0), c, radius),
                roundBox(l + float2(0.0, 1.0), c, radius) - roundBox(l - float2(0.0, 1.0), c, radius)
            );
            float nl = length(n);
            if (nl > 0.0001) {
                n = n / nl;
            } else {
                n = float2(0.0, -1.0);
            }
            float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
            float slope = pow(1.0 - t, 2.0);
            float2 off = -n * (slope * refractPx);
            float2 lo = float2(1.0);
            float2 hi = size - 1.0;
            float3 col = float3(
                float4(backdrop.eval(clamp(p + off * 0.9, lo, hi))).r,
                float4(backdrop.eval(clamp(p + off, lo, hi))).g,
                float4(backdrop.eval(clamp(p + off * 1.1, lo, hi))).b
            );
            float facing = dot(n, float2(-0.866, -0.5));
            float hair = clamp(1.0 - abs(d + 1.0) / 2.0, 0.0, 1.0);
            float spec = rim * hair * (pow(max(facing, 0.0), 3.0) * 0.55 + pow(max(-facing, 0.0), 3.0) * 0.25);
            col = clamp(col + float3(spec + lift), 0.0, 1.0);
            return half4(half3(col), 1.0);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun shader(
        bitmap: Bitmap,
        origin: Offset,
        size: Size,
        radiusPx: Float,
        refraction: Float,
        density: Float,
        lift: Float
    ): Shader? = runCatching {
        val base = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        base.setLocalMatrix(Matrix().apply { setTranslate(-origin.x, -origin.y) })
        val short = size.minDimension
        RuntimeShader(SOURCE).apply {
            setInputShader("backdrop", base)
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("radius", radiusPx.coerceIn(0f, short / 2f))
            setFloatUniform("bevel", (16f * density).coerceAtMost(short * 0.4f).coerceAtLeast(2f))
            setFloatUniform("refractPx", refraction * 1.1f * short * 0.5f)
            setFloatUniform("rim", 0.3f + refraction * 1.7f)
            setFloatUniform("lift", lift)
        }
    }.getOrNull()
}

/**
 * Pinta a tecla de vidro. [lift] clareia o vidro (tecla apertada ou de destaque)
 * e [tint] da a cor de fundo da tecla (ex.: o azul da tecla Enter).
 */
fun Modifier.glassKey(
    env: GlassEnv,
    cornerDp: Float,
    lift: Float = 0f,
    tint: Color = Color.White.copy(alpha = 0.07f)
): Modifier = composed {
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (env.solid) {
        val pal = env.palette
        val base = when {
            tint.alpha < 0.05f -> pal.special
            tint.alpha > 0.3f -> pal.enter
            else -> pal.letter
        }
        val isEnter = tint.alpha > 0.3f
        // Sem vidro: so a transparencia escolhida deixa o app de tras aparecer.
        val fillColor = base.copy(alpha = env.keyAlpha.coerceIn(0.15f, 1f))
        val liftColor = if (pal.keyShadow) Color.Black else Color.White
        val rgbOn = pal.rgb
        return@composed this
            .then(if (rgbOn) Modifier.onGloballyPositioned { origin = it.positionInRoot() } else Modifier)
            .drawBehind {
                // Como no Gboard: teclas de letra com cantos suaves e a tecla de acao em formato de pilula.
                val radius = if (isEnter) size.height / 2f else cornerDp * 0.9f * density
                if (pal.keyShadow) {
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.14f * fillColor.alpha),
                        topLeft = Offset(0f, 1.2f * density), cornerRadius = CornerRadius(radius, radius)
                    )
                }
                drawRoundRect(fillColor, cornerRadius = CornerRadius(radius, radius))
                if (lift > 0f) {
                    drawRoundRect(liftColor.copy(alpha = (lift * (if (pal.keyShadow) 0.25f else 0.35f)).coerceAtMost(0.3f)), cornerRadius = CornerRadius(radius, radius))
                }
                if (rgbOn) drawRgbGlow(env, origin.x, radius)
            }
    }
    this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val radius = cornerDp * density
            val rr = RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius, radius))
            val bmp = env.backdrop
            val lens: Paint? =
                if (bmp != null && LiquidLens.available && Build.VERSION.SDK_INT >= 33) {
                    LiquidLens.shader(
                        bmp.asAndroidBitmap(), origin, size, radius, env.refraction, density, lift * 0.35f
                    )?.let { s ->
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = s
                            alpha = (255 * env.keyAlpha).toInt()
                        }
                    }
                } else null
            val r = env.refraction.coerceIn(0f, 1f)
            val lightRim = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.20f + 0.70f * r),
                    Color.White.copy(alpha = 0.03f + 0.10f * r),
                    Color.Black.copy(alpha = 0.20f + 0.30f * r)
                ),
                start = Offset.Zero, end = Offset(size.width, size.height)
            )
            val sheen = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.03f + 0.22f * r), Color.Transparent),
                startY = 0f, endY = size.height * 0.6f
            )
            onDrawBehind {
                drawIntoCanvas { canvas ->
                    if (lens != null) {
                        canvas.nativeCanvas.drawRoundRect(
                            0f, 0f, size.width, size.height, radius, radius, lens
                        )
                    }
                }
                if (lens == null) {
                    // Vidro fosco: preenchimento claro e translucido sobre o fundo.
                    drawRoundRectCompat(rr, Color.White.copy(alpha = (0.03f + env.keyAlpha * 0.13f) + lift * 0.2f))
                }
                drawRoundRectCompat(rr, tint)
                drawRoundRect(
                    sheen, topLeft = Offset(rr.left, rr.top), size = Size(rr.width, rr.height),
                    cornerRadius = rr.topLeftCornerRadius
                )
                if (env.palette.rgb) {
                    val phase = env.rgbPhase?.value ?: 0f
                    val rimRgb = Brush.horizontalGradient(
                        colors = List(3) { i ->
                            rgbColor((origin.x + size.width * i / 2f) / env.spanPx + phase, 0.7f).copy(alpha = 0.85f)
                        },
                        startX = 0f, endX = size.width
                    )
                    drawRoundRectStroke(rr, rimRgb)
                    drawRgbGlow(env, origin.x, radius)
                } else {
                    drawRoundRectStroke(rr, lightRim)
                }
            }
        }
}

/** Luz colorida embaixo da tecla; a cor corre pelas colunas com o tempo (layout RGB). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRgbGlow(env: GlassEnv, originX: Float, radius: Float) {
    val turn = (originX + size.width / 2f) / env.spanPx + (env.rgbPhase?.value ?: 0f)
    val c = rgbColor(turn)
    val line = 2f * density
    val inset = radius * 0.45f
    for (i in 3 downTo 1) {
        drawRoundRect(
            c.copy(alpha = 0.10f * (4 - i)),
            topLeft = Offset(inset - i * density, size.height - line - i * 1.6f * density),
            size = Size(size.width - 2 * inset + 2 * i * density, line + i * 3.2f * density),
            cornerRadius = CornerRadius(line + i * density)
        )
    }
    val lineTop = Offset(inset, size.height - line - 1.5f * density)
    val lineSize = Size(size.width - 2 * inset, line)
    if (size.width > size.height * 3f) {
        // Espaco: o arco-iris inteiro numa linha so.
        val phase = env.rgbPhase?.value ?: 0f
        val rainbow = Brush.horizontalGradient(
            colors = List(6) { i -> rgbColor((originX + size.width * i / 5f) / env.spanPx + phase) },
            startX = 0f, endX = size.width
        )
        drawRoundRect(rainbow, topLeft = lineTop, size = lineSize, cornerRadius = CornerRadius(line))
    } else {
        drawRoundRect(c, topLeft = lineTop, size = lineSize, cornerRadius = CornerRadius(line))
    }
}

/** Fundo do vidro RGB: escuro, com manchas de cor para a lente ter o que entortar. */
fun buildRgbBackdrop(width: Int, height: Int): Bitmap {
    val w = width.coerceAtLeast(2)
    val h = height.coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(
        0f, 0f, 0f, h.toFloat(),
        intArrayOf(0xFF241A2E.toInt(), 0xFF181220.toInt(), 0xFF0F0B15.toInt()),
        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    fun blob(cx: Float, cy: Float, r: Float, color: Int) {
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        bp.shader = RadialGradient(cx * w, cy * h, r * w, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bp)
    }
    blob(0.10f, 0.25f, 0.45f, 0x66FF3B7F)
    blob(0.50f, 0.85f, 0.50f, 0x5500D4FF)
    blob(0.92f, 0.35f, 0.50f, 0x666C5CE7)
    blob(0.70f, 0.10f, 0.35f, 0x4422E58A)
    val streak = Paint(Paint.ANTI_ALIAS_FLAG)
    streak.shader = LinearGradient(
        0f, 0f, w.toFloat(), h * 0.6f,
        intArrayOf(0x00FFFFFF, 0x30FFFFFF, 0x00FFFFFF), floatArrayOf(0.2f, 0.35f, 0.5f), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), streak)
    return bmp
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectCompat(rr: RoundRect, color: Color) {
    drawRoundRect(color, topLeft = Offset(rr.left, rr.top), size = Size(rr.width, rr.height), cornerRadius = rr.topLeftCornerRadius)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectStroke(rr: RoundRect, brush: Brush) {
    drawRoundRect(
        brush, topLeft = Offset(rr.left + 0.5f, rr.top + 0.5f),
        size = Size(rr.width - 1f, rr.height - 1f), cornerRadius = rr.topLeftCornerRadius,
        style = Stroke(width = 1.dp.toPx())
    )
}

/** Superficie de vidro sem lente (barra de cima, paineis): translucida, com o fio de luz. */
fun Modifier.glassPane(cornerDp: Float, fill: Color = Color.White.copy(alpha = 0.08f)): Modifier = composed {
    val genv = LocalGlass.current
    if (genv.solid) {
        val c = when {
            fill.alpha >= 0.9f -> fill
            fill.blue > fill.red + 0.1f -> genv.palette.accent
            else -> genv.palette.chip
        }.let { it.copy(alpha = it.alpha * genv.keyAlpha.coerceIn(0.15f, 1f)) }
        return@composed this.drawBehind {
            val r = cornerDp * density
            drawRoundRect(c, cornerRadius = CornerRadius(r, r))
        }
    }
    this.drawBehind {
        val r = cornerDp * density
        drawRoundRect(fill, cornerRadius = CornerRadius(r, r))
        drawRoundRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.04f), Color.Black.copy(alpha = 0.28f)),
                start = Offset.Zero, end = Offset(size.width, size.height)
            ),
            topLeft = Offset(0.5f, 0.5f), size = Size(size.width - 1f, size.height - 1f),
            cornerRadius = CornerRadius(r, r), style = Stroke(width = 1.dp.toPx())
        )
    }
}
