package com.odorizzioficial.tecladoia.keyboard.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.domain.AiAction
import com.odorizzioficial.tecladoia.domain.CustomPrompt
import com.odorizzioficial.tecladoia.domain.Tone
import com.odorizzioficial.tecladoia.keyboard.KeyboardConfig
import com.odorizzioficial.tecladoia.keyboard.tools.CalculatorPanel
import com.odorizzioficial.tecladoia.keyboard.tools.ClipboardPanel
import com.odorizzioficial.tecladoia.keyboard.tools.ButtonsPanel
import com.odorizzioficial.tecladoia.keyboard.tools.CalendarPanel
import com.odorizzioficial.tecladoia.keyboard.tools.EmojiPanel
import com.odorizzioficial.tecladoia.keyboard.tools.RemindersPanel
import com.odorizzioficial.tecladoia.keyboard.tools.TimerPanel
import com.odorizzioficial.tecladoia.keyboard.tools.ToolsMenu
import com.odorizzioficial.tecladoia.keyboard.tools.WorldClockPanel
import com.odorizzioficial.tecladoia.keyboard.tools.toolIcon
import com.odorizzioficial.tecladoia.keyboard.tools.toolLabelRes
import com.odorizzioficial.tecladoia.ui.components.iconVector

/** Cor do texto e dos icones do layout em uso (clara nos escuros, escura no Gboard claro). */
private val TEXT: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = LocalGlass.current.palette.text

/** Um item da barra de cima ja resolvido: rotulo e icone (vetor ou emoji). */
class StripView(val id: String, val label: String, val icon: ImageVector?, val emoji: String?)

@Composable
fun resolveStripItem(id: String, prompts: List<CustomPrompt>): StripView? {
    val kind = id.substringBefore(':')
    val key = id.substringAfter(':')
    return when (kind) {
        "ai" -> runCatching { AiAction.valueOf(key) }.getOrNull()?.let {
            StripView(id, stringResource(it.labelRes), it.iconVector(), null)
        }

        "tool" -> {
            val res = toolLabelRes(id) ?: return null
            StripView(id, stringResource(res), toolIcon(id), null)
        }

        "custom" -> prompts.firstOrNull { it.id == key && it.enabled }?.let {
            StripView(id, it.name, null, it.icon)
        }

        else -> null
    }
}

/**
 * Raiz do teclado: barra de cima (IA, sugestoes, titulo da ferramenta) + teclas ou painel.
 * [inPreview] e usado pela previa dentro do app: sem margem de barra de navegacao.
 */
@Composable
fun KeyboardRoot(state: KbState, actions: KbActions, windowBlur: Boolean, inPreview: Boolean = false) {
    val cfg = state.config
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val rgbSkin = cfg.style == com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.RGB
    // Os layouts solidos (ModBoard, ColorBoard) nao usam o fundo de vidro: nem gera a imagem.
    val backdrop = remember(boxSize, rgbSkin, cfg.style.solid) {
        if (!cfg.style.solid && boxSize.width > 0 && boxSize.height > 0) {
            (if (rgbSkin) buildRgbBackdrop(boxSize.width, boxSize.height) else buildAshBackdrop(boxSize.width, boxSize.height))
                .asImageBitmap()
        } else null
    }
    // Com o desfoque da janela (Android 12+) o painel pode ser mais transparente.
    val solid = cfg.style.solid
    val pal = SkinPalette.of(cfg.style, cfg.cb)
    val rgbOn = pal.rgb
    val enterRgbOn = cfg.style == com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.PIXEL_GLASS && cfg.enterRgb
    val rgbPhase: androidx.compose.runtime.State<Float>? = if (rgbOn || enterRgbOn) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "rgb").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween<Float>(6000, easing = androidx.compose.animation.core.LinearEasing)
            ),
            label = "rgbPhase"
        )
    } else null
    // ModBoard: so transparencia (0 = opaco). Vidro Liquido: mistura com o fundo e a lente.
    val boardAlpha = if (solid) 1f - cfg.transparency * 0.92f else 1f - cfg.transparency * 0.8f
    val env = if (solid) {
        GlassEnv(
            null, 0f, keyAlpha = 1f - cfg.transparency * 0.75f, solid = true,
            palette = pal, rgbPhase = rgbPhase, spanPx = boxSize.width.toFloat().coerceAtLeast(1f)
        )
    } else {
        GlassEnv(
            backdrop, cfg.refraction, keyAlpha = 0.95f - cfg.transparency * 0.6f, solid = false,
            palette = pal, rgbPhase = rgbPhase, spanPx = boxSize.width.toFloat().coerceAtLeast(1f)
        )
    }
    // Ajustando: a janela fica no tamanho maximo e fixa, para arrastar as bordas nao mexer a janela (e nao pular).
    val keyAreaHeight = (if (state.panel == Panel.ADJUST && !state.typing) resizeReserveDp(cfg) else keysAreaHeightDp(cfg)).dp

    val panelScrolls = remember { com.odorizzioficial.tecladoia.keyboard.tools.PanelScrolls() }
    CompositionLocalProvider(LocalGlass provides env, com.odorizzioficial.tecladoia.keyboard.tools.LocalPanelScrolls provides panelScrolls) {
        Box(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { boxSize = it }
                .drawBehind {
                    when {
                        rgbOn -> {
                            // Moldura RGB que corre: o arco-iris gira devagar em volta do teclado.
                            val r = 20.dp.toPx()
                            val m = 2.5.dp.toPx()
                            val t = rgbPhase?.value ?: 0f
                            val frame = Brush.linearGradient(
                                colors = List(7) { i -> rgbColor(t + i / 6f, 0.8f) },
                                start = Offset(0f, 0f), end = Offset(size.width, size.height * 1.6f)
                            )
                            drawRoundRect(frame, size = Size(size.width, size.height + r), cornerRadius = CornerRadius(r, r))
                            val inner = androidx.compose.ui.graphics.Path().apply {
                                addRoundRect(
                                    androidx.compose.ui.geometry.RoundRect(
                                        m, m, size.width - m, size.height + r, CornerRadius(r - m, r - m)
                                    )
                                )
                            }
                            clipPath(inner) {
                                drawRect(pal.background.copy(alpha = boardAlpha))
                                backdrop?.let { drawImage(it, alpha = boardAlpha) }
                            }
                        }
                        cfg.style == com.odorizzioficial.tecladoia.keyboard.KeyboardStyle.GBOARD_LIGHT -> {
                            val r = 20.dp.toPx()
                            drawRoundRect(
                                pal.background.copy(alpha = boardAlpha), size = Size(size.width, size.height + r),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }
                        solid -> drawRect(pal.background.copy(alpha = boardAlpha))
                        else -> backdrop?.let { drawImage(it, alpha = boardAlpha) }
                    }
                }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (rgbOn) Modifier.padding(start = 3.dp, end = 3.dp, top = 3.dp) else Modifier)
                    .then(if (inPreview) Modifier else Modifier.navigationBarsPadding())
            ) {
                TopStrip(state, actions)
                Box(Modifier.fillMaxWidth().height(keyAreaHeight)) {
                    if (state.typing) {
                        KeysArea(state, actions)
                    } else when (state.panel) {
                        Panel.KEYS -> KeysArea(state, actions)
                        Panel.TOOLS -> ToolsMenu(actions, state.stripItems)
                        Panel.CALCULATOR -> CalculatorPanel(actions, cfg.sciCalc)
                        Panel.WORLD_CLOCK -> WorldClockPanel(state, actions)
                        Panel.TIMER -> TimerPanel()
                        Panel.CALENDAR -> CalendarPanel(actions)
                        Panel.REMINDERS -> RemindersPanel(state, actions)
                        Panel.EMOJI -> EmojiPanel(actions)
                        Panel.CLIPBOARD -> ClipboardPanel(actions)
                        Panel.BUTTONS -> ButtonsPanel(state, actions)
                        Panel.VIRUS -> com.odorizzioficial.tecladoia.keyboard.tools.VirusPanel(state, actions)
                        Panel.KEYCFG -> com.odorizzioficial.tecladoia.keyboard.tools.KeyCfgPanel(state, actions)
                        Panel.ADJUST -> ResizeOverlay(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun StripChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    emoji: String? = null,
    accent: Boolean = false,
    lifted: Boolean = false,
    /** Sugestao de palavra: texto centralizado que encolhe ate caber, em vez de ser cortado. */
    fit: Boolean = false,
    leading: (@Composable () -> Unit)? = null
) {
    // Sem a ondulacao quadrada do toque: o feedback e um leve encolher, na propria forma do botao.
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed && !lifted) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "chipPress"
    )
    val fill = when {
        lifted -> Color(0xFF6EA8FF).copy(alpha = 0.40f)
        accent -> Color(0xFF6EA8FF).copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.09f + 0.10f * press)
    }
    Row(
        modifier
            .height(36.dp)
            .graphicsLayer {
                val k = 1f - 0.05f * press
                scaleX = k
                scaleY = k
            }
            .glassPane(18f, fill)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = if (fit) 6.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (fit) Arrangement.Center else Arrangement.Start
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        } else if (icon != null) {
            Icon(icon, null, tint = TEXT, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        } else if (emoji != null) {
            Text(emoji, fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
        }
        if (fit) {
            var size by remember(text) { mutableStateOf(16f) }
            Text(
                text, color = TEXT, fontSize = size.sp, maxLines = 1, softWrap = false,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { r -> if (r.hasVisualOverflow && size > 9f) size = (size - 1f).coerceAtLeast(9f) }
            )
        } else {
            Text(text, color = TEXT, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .glassPane(18f, Color.White.copy(alpha = 0.09f))
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = TEXT, modifier = Modifier.size(20.dp))
    }
}

private fun isAiItem(id: String) = id.startsWith("ai:") || id.startsWith("custom:")

@Composable
private fun TopStrip(state: KbState, actions: KbActions) {
    val cfg = state.config
    Row(
        Modifier
            .fillMaxWidth()
            .height(KeyboardConfig.STRIP_DP.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Mensagem some sozinha depois de alguns segundos.
        val msg = state.message
        LaunchedEffect(msg) {
            if (msg != null) {
                kotlinx.coroutines.delay(3500)
                actions.onDismissMessage()
            }
        }
        val visibleItems = state.stripItems.filter { !isAiItem(it) || (cfg.aiBar && state.aiAllowed) }
        val showSides = state.panel == Panel.KEYS && !state.typing && !state.busy && !state.tonePicker && !state.listening
        // Ferramentas na esquerda, como no Gboard.
        if (showSides && cfg.tools) {
            RoundIcon(Icons.Rounded.Apps, stringResource(R.string.kb_tools)) { actions.onPanel(Panel.TOOLS) }
        }
        when {
            state.listening -> {
                Text(
                    state.voiceText.ifEmpty { stringResource(R.string.kb_listening) },
                    color = TEXT, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )
                RoundIcon(Icons.Rounded.Stop, stringResource(R.string.kb_voice_stop)) { actions.onVoice() }
            }

            state.typing -> {
                // Voltar para a ferramenta sem fechar o teclado.
                RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back)) { actions.onTyping(false) }
                Text(
                    state.inputText.ifEmpty { if (state.typingHint != 0) stringResource(state.typingHint) else "" },
                    color = if (state.inputText.isEmpty()) TEXT.copy(alpha = 0.5f) else TEXT,
                    fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp)
                )
                if (state.inputText.isNotEmpty()) {
                    // Apagar tudo de uma vez.
                    RoundIcon(Icons.Rounded.Close, stringResource(R.string.kb_clear_all)) { actions.onHaptic(); state.inputText = "" }
                }
                StripChip(stringResource(R.string.common_ok), { actions.onTyping(false) }, accent = true)
            }

            state.panel != Panel.KEYS -> {
                RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back)) {
                    actions.onPanel(if (state.panel == Panel.TOOLS || state.panel == Panel.EMOJI || state.panelDirect) Panel.KEYS else Panel.TOOLS)
                }
                Text(
                    stringResource(
                        when (state.panel) {
                            Panel.CALCULATOR -> R.string.kb_tool_calculator
                            Panel.WORLD_CLOCK -> R.string.kb_tool_world_clock
                            Panel.TIMER -> R.string.kb_tool_timer
                            Panel.CALENDAR -> R.string.kb_tool_calendar
                            Panel.REMINDERS -> R.string.kb_tool_reminders
                            Panel.EMOJI -> R.string.kb_emoji_title
                            Panel.CLIPBOARD -> R.string.kb_tool_clipboard
                            Panel.BUTTONS -> R.string.kb_tool_buttons
                            Panel.VIRUS -> R.string.kb_tool_virus
                            Panel.KEYCFG -> R.string.kb_tool_keycfg
                            Panel.ADJUST -> R.string.kb_tool_adjust
                            else -> R.string.kb_tools
                        }
                    ),
                    color = TEXT, fontSize = 16.sp, modifier = Modifier.weight(1f)
                )
                // Atalho: abre as configuracoes do teclado no aplicativo (ao lado do X).
                RoundIcon(Icons.Rounded.Settings, stringResource(R.string.kb_open_settings)) { actions.onOpenApp() }
                RoundIcon(Icons.Rounded.Close, stringResource(R.string.common_close)) { actions.onPanel(Panel.KEYS) }
            }

            state.tonePicker -> {
                RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back)) {
                    actions.onAi(AiAction.TONE)
                }
                Row(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Tone.entries.forEach { tone ->
                        StripChip(stringResource(tone.labelRes), { actions.onTone(tone) })
                    }
                }
            }

            msg != null -> {
                Text(
                    msg, color = TEXT, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { actions.onDismissMessage() }
                )
            }

            state.busy -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = TEXT
                )
                Text(state.busyLabel, color = TEXT, fontSize = 13.sp, modifier = Modifier.weight(1f))
            }

            state.clipOffer != null -> {
                val offer = state.clipOffer!!
                StripChip(
                    if (offer.isImage) stringResource(R.string.kb_clip_offer_image)
                    else offer.value.trim().replace(Regex("\\s+"), " ").take(60),
                    { actions.onClip(offer) },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ContentPaste,
                    accent = true,
                    fit = true,
                    leading = if (offer.isImage) ({ OfferThumb(offer) }) else null
                )
                RoundIcon(Icons.Rounded.Close, stringResource(R.string.common_close)) { actions.onClipDismiss() }
            }

            cfg.suggestions && state.suggestions.isNotEmpty() -> {
                state.suggestions.take(3).forEachIndexed { i, word ->
                    StripChip(
                        word, { actions.onSuggestion(word) },
                        modifier = Modifier.weight(1f), accent = i == state.suggestAccent, fit = true
                    )
                }
            }

            visibleItems.isNotEmpty() || state.canUndo -> {
                ReorderableStrip(state, visibleItems, actions, Modifier.weight(1f))
            }

            else -> Spacer(Modifier.weight(1f))
        }
        // Microfone na direita.
        if (showSides) {
            RoundIcon(Icons.Rounded.Mic, stringResource(R.string.kb_mic)) { actions.onVoice() }
        }
    }
}

/** Miniatura da imagem oferecida para colar (print ou foto copiada). */
@Composable
private fun OfferThumb(item: com.odorizzioficial.tecladoia.keyboard.ClipItem) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bmp by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, item.id) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val f = com.odorizzioficial.tecladoia.keyboard.ClipStore.imageFile(context, item).absolutePath
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(f, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 160 || bounds.outHeight / sample > 160) sample *= 2
                android.graphics.BitmapFactory.decodeFile(f, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    bmp?.let {
        androidx.compose.foundation.Image(
            it, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
        )
    }
}

/**
 * Itens da barra. Segurar um item o "levanta" (cresce, ganha sombra e acompanha o dedo);
 * ao passar por um vizinho, ele desliza suavemente para o lugar vago. Ao soltar, o item
 * assenta no lugar e a nova ordem fica salva. Tocar executa.
 */
@Composable
private fun ReorderableStrip(state: KbState, shown: List<String>, actions: KbActions, modifier: Modifier) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val gapPx = with(density) { 8.dp.toPx() }
    val shadowPx = with(density) { 14.dp.toPx() }
    val scope = rememberCoroutineScope()
    var order by remember(shown) { mutableStateOf(shown) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var lifted by remember { mutableStateOf(false) }
    var dragX by remember { mutableStateOf(0f) }
    val widths = remember { mutableMapOf<String, Float>() }
    val shifts = remember { mutableMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val currentActions by rememberUpdatedState(actions)
    val allItems by rememberUpdatedState(state.stripItems)
    val scroll = rememberScrollState()

    // O vizinho que acabou de trocar de lugar desliza do ponto antigo ate o novo.
    fun slide(id: String, from: Float) {
        val a = shifts.getOrPut(id) { Animatable(0f) }
        scope.launch {
            a.snapTo(from)
            a.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
        }
    }

    // Troca de lugar com quantos vizinhos o dedo ja passou (nao so um por vez).
    fun reorder(id: String) {
        var guard = 0
        while (guard++ < 24) {
            val i = order.indexOf(id)
            if (i < 0) break
            val own = (widths[id] ?: 0f) + gapPx
            if (dragX > 0 && i < order.lastIndex) {
                val neighbor = order[i + 1]
                val nextW = (widths[neighbor] ?: 0f) + gapPx
                if (dragX <= nextW / 2f) break
                order = order.toMutableList().also { it.removeAt(i); it.add(i + 1, id) }
                dragX -= nextW
                slide(neighbor, own)
                currentActions.onHaptic()
            } else if (dragX < 0 && i > 0) {
                val neighbor = order[i - 1]
                val prevW = (widths[neighbor] ?: 0f) + gapPx
                if (-dragX <= prevW / 2f) break
                order = order.toMutableList().also { it.removeAt(i); it.add(i - 1, id) }
                dragX += prevW
                slide(neighbor, -own)
                currentActions.onHaptic()
            } else break
        }
    }

    // Segurando perto da borda, a barra rola sozinha e o item continua andando (sem soltar e pegar de novo).
    var viewportW by remember { mutableStateOf(0f) }
    LaunchedEffect(dragging, lifted) {
        val id = dragging
        if (id != null && lifted) {
            val edge = with(density) { 56.dp.toPx() }
            while (true) {
                val w = widths[id] ?: 0f
                val idx = order.indexOf(id).coerceAtLeast(0)
                var baseX = 0f
                for (k in 0 until idx) baseX += (widths[order[k]] ?: 0f) + gapPx
                val center = baseX + dragX + w / 2f - scroll.value
                val speed = when {
                    center < edge -> -((edge - center) / edge).coerceIn(0f, 1f) * 26f
                    center > viewportW - edge -> ((center - (viewportW - edge)) / edge).coerceIn(0f, 1f) * 26f
                    else -> 0f
                }
                if (speed != 0f) {
                    val used = scroll.scrollBy(speed)
                    if (used != 0f) {
                        dragX += used
                        reorder(id)
                    }
                }
                kotlinx.coroutines.delay(16)
            }
        }
    }

    Row(
        modifier.onSizeChanged { viewportW = it.width.toFloat() }.horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.canUndo) {
            StripChip(
                stringResource(R.string.common_undo), actions::onUndo,
                icon = Icons.AutoMirrored.Rounded.Undo, accent = true
            )
        }
        order.forEach { id ->
          androidx.compose.runtime.key(id) {
            val view = resolveStripItem(id, state.prompts)
            if (view != null) {
            val isDragging = dragging == id
            val lift by animateFloatAsState(
                if (isDragging && lifted) 1f else 0f,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "lift"
            )
            Box(
                Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationX = if (isDragging) dragX else (shifts[id]?.value ?: 0f)
                        val k = 1f + 0.10f * lift
                        scaleX = k
                        scaleY = k
                        translationY = -3.dp.toPx() * lift
                        shadowElevation = shadowPx * lift
                        shape = RoundedCornerShape(18.dp)
                        clip = false
                    }
                    .onSizeChanged { widths[id] = it.width.toFloat() }
                    .pointerInput(id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragging = id
                                lifted = true
                                dragX = 0f
                                currentActions.onHaptic()
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragX += amount.x
                                reorder(id)
                            },
                            onDragEnd = {
                                lifted = false
                                val hidden = allItems.filter { it !in order }
                                currentActions.onStripChanged(order + hidden)
                                val from = dragX
                                scope.launch {
                                    Animatable(from).animateTo(
                                        0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
                                    ) { dragX = value }
                                    dragging = null
                                }
                            },
                            onDragCancel = {
                                lifted = false
                                val from = dragX
                                scope.launch {
                                    Animatable(from).animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) { dragX = value }
                                    dragging = null
                                }
                            }
                        )
                    }
            ) {
                StripChip(
                    view.label, { currentActions.onStripItem(id) },
                    icon = view.icon, emoji = view.emoji, lifted = isDragging && lifted
                )
            }
            }
          }
        }
    }
}
