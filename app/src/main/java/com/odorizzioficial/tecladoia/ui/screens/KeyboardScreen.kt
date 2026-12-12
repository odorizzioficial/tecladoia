package com.odorizzioficial.tecladoia.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import kotlin.math.roundToInt
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.odorizzioficial.tecladoia.AppGraph
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.domain.AiAction
import com.odorizzioficial.tecladoia.domain.CustomPrompt
import com.odorizzioficial.tecladoia.keyboard.AccentLang
import com.odorizzioficial.tecladoia.keyboard.KeyboardConfig
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs
import com.odorizzioficial.tecladoia.keyboard.StripIds
import com.odorizzioficial.tecladoia.keyboard.TecladoIaService
import com.odorizzioficial.tecladoia.keyboard.resolveStrip
import com.odorizzioficial.tecladoia.keyboard.tools.Alarms
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.KeyboardRoot
import com.odorizzioficial.tecladoia.keyboard.ui.NoopActions
import com.odorizzioficial.tecladoia.keyboard.ui.resolveStripItem
import com.odorizzioficial.tecladoia.ui.components.AppCard
import com.odorizzioficial.tecladoia.keyboard.ClipStore
import com.odorizzioficial.tecladoia.keyboard.ClipTtl
import com.odorizzioficial.tecladoia.keyboard.KeyboardStyle
import com.odorizzioficial.tecladoia.ui.components.AuroraButton
import com.odorizzioficial.tecladoia.ui.components.SettingRow
import com.odorizzioficial.tecladoia.ui.components.ToggleRow

/** Aba "Teclado": ativar, ver a previa e ajustar tamanho, aparencia, digitacao, gestos e barra. */
@Composable
fun KeyboardScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var cfg by remember { mutableStateOf(KeyboardPrefs.load(context)) }
    var enabled by remember { mutableStateOf(TecladoIaService.isEnabled(context)) }
    var selected by remember { mutableStateOf(TecladoIaService.isSelected(context)) }
    var test by remember { mutableStateOf("") }
    val savedPrompts by AppGraph.prompts.prompts.collectAsState(initial = emptyList())

    // Ao voltar dos ajustes do Android, confere de novo se o teclado ficou ativo.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = TecladoIaService.isEnabled(context)
                selected = TecladoIaService.isSelected(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    // Enquanto esta aba esta aberta, confere de segundo em segundo (os ajustes do Android nem sempre avisam o app).
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            enabled = TecladoIaService.isEnabled(context)
            selected = TecladoIaService.isSelected(context)
            kotlinx.coroutines.delay(1000)
        }
    }

    fun change(next: KeyboardConfig) {
        cfg = next
        KeyboardPrefs.save(context, next)
    }

    // Pagina aberta (null = lista de categorias), como nas configuracoes do app.
    var pageState by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = pageState != null) { pageState = null }
    // Previa ao vivo: o mesmo teclado do servico, sem escrever em campo algum.
    val previewState = remember(cfg, savedPrompts) {
        KbState().apply {
        config = cfg
        prompts = savedPrompts
        stripItems = cfg.resolveStrip(savedPrompts)
        }
    }
    // Uma previa para cada layout do carrossel.
    val glassState = remember(cfg, savedPrompts) {
        KbState().apply {
            config = KeyboardPrefs.forStyle(context, cfg, KeyboardStyle.PIXEL_GLASS)
            prompts = savedPrompts
            stripItems = cfg.resolveStrip(savedPrompts)
        }
    }
    val boardState = remember(cfg, savedPrompts) {
        KbState().apply {
            config = KeyboardPrefs.forStyle(context, cfg, KeyboardStyle.MODBOARD)
            prompts = savedPrompts
            stripItems = cfg.resolveStrip(savedPrompts)
        }
    }
    val lightState = remember(cfg, savedPrompts) {
        KbState().apply {
            config = KeyboardPrefs.forStyle(context, cfg, KeyboardStyle.GBOARD_LIGHT)
            prompts = savedPrompts
            stripItems = cfg.resolveStrip(savedPrompts)
        }
    }
    val rgbState = remember(cfg, savedPrompts) {
        KbState().apply {
            config = KeyboardPrefs.forStyle(context, cfg, KeyboardStyle.RGB)
            prompts = savedPrompts
            stripItems = cfg.resolveStrip(savedPrompts)
        }
    }


    // Ajustando tamanho ou aparencia: com o TecladoIA como teclado, o teclado de verdade abre embaixo
    // e muda ao vivo; sem ele, uma previa em tamanho real fica fixa embaixo.
    val adjusting = pageState == "size" || pageState == "look"
    Column(modifier = modifier.fillMaxSize()) {
    androidx.compose.animation.AnimatedContent(
        targetState = pageState,
        modifier = Modifier.weight(1f),
        transitionSpec = {
            // A mesma linguagem das configuracoes: esmaece e desliza de leve.
            val toDetail = targetState != null && initialState == null
            val dir = if (toDetail) 1 else -1
            (androidx.compose.animation.slideInHorizontally(
                androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ) { w -> dir * w / 6 } + androidx.compose.animation.fadeIn(
                androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            )) togetherWith (androidx.compose.animation.slideOutHorizontally(
                androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ) { w -> -dir * w / 6 } + androidx.compose.animation.fadeOut(
                androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ))
        },
        label = "kb-page"
    ) { page ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(remember(page) { androidx.compose.foundation.ScrollState(0) })
            .padding(horizontal = 16.dp)
    ) {
        if (page != null) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = { pageState = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back))
                }
                Text(
                    stringResource(pageTitleRes(page)),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (page == null) {
        Text(
            stringResource(R.string.kb_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 16.dp)
        )
        Text(
            stringResource(R.string.kb_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )

        // --- Ativar (sempre visivel) --------------------------------------
        Spacer(Modifier.height(16.dp))
        AppCard {
            Column {
                SettingRow(
                    title = stringResource(R.string.kb_step_enable),
                    subtitle = stringResource(R.string.kb_step_enable_sub),
                    icon = Icons.Rounded.Keyboard,
                    onClick = if (enabled) null else ({
                        // Mesma tarefa do app (sem NEW_TASK): ao voltar dos ajustes cai de volta nesta tela.
                        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    })
                ) {
                    if (enabled) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.secondary)
                    else Text(stringResource(R.string.common_activate), color = MaterialTheme.colorScheme.primary)
                }
                SettingRow(
                    title = stringResource(R.string.kb_step_select),
                    subtitle = stringResource(R.string.kb_step_select_sub),
                    icon = Icons.Rounded.Apps,
                    onClick = if (!enabled || selected) null else ({
                        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                            .showInputMethodPicker()
                    })
                ) {
                    if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.secondary)
                    else Text(stringResource(R.string.kb_choose), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = test,
            onValueChange = { test = it },
            placeholder = { Text(stringResource(R.string.kb_test_field)) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        }

        if (page == null) GroupLabel(stringResource(R.string.kb_cat_look))
        Section(page, "layout", stringResource(R.string.kb_layouts_title), Icons.Rounded.ViewCarousel, { pageState = it }) {
                LayoutCarousel(
                    cfg,
                    mapOf(
                        KeyboardStyle.PIXEL_GLASS to glassState, KeyboardStyle.MODBOARD to boardState,
                        KeyboardStyle.GBOARD_LIGHT to lightState, KeyboardStyle.RGB to rgbState
                    )
                    ,
                    onLook = { style ->
                        change(KeyboardPrefs.forStyle(context, cfg, style))
                        pageState = "look"
                    }
                ) { style -> change(KeyboardPrefs.forStyle(context, cfg, style)) }
        }
        Section(page, "size", stringResource(R.string.kb_size_title), Icons.Rounded.Straighten, { pageState = it }) {
            Text(
                stringResource(R.string.kb_size_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LayoutBadge(cfg.style)
            IntSliderRow(stringResource(R.string.kb_key_height), cfg.keyHeightDp, 34..58) { change(cfg.copy(keyHeightDp = it)) }
            IntSliderRow(stringResource(R.string.kb_row_gap), cfg.rowGapDp, 3..16) { change(cfg.copy(rowGapDp = it)) }
            IntSliderRow(stringResource(R.string.kb_key_gap), cfg.keyGapDp, 1..10) { change(cfg.copy(keyGapDp = it)) }
            IntSliderRow(stringResource(R.string.kb_side_margin), cfg.sidePadDp, 0..14) { change(cfg.copy(sidePadDp = it)) }
            IntSliderRow(stringResource(R.string.kb_bottom_margin), cfg.bottomPadDp, 0..28) { change(cfg.copy(bottomPadDp = it)) }
            IntSliderRow(stringResource(R.string.kb_font_size), cfg.fontSp, 15..30) { change(cfg.copy(fontSp = it)) }
            ToggleRow(
                title = stringResource(R.string.kb_number_row),
                subtitle = stringResource(R.string.kb_number_row_sub),
                icon = Icons.Rounded.Keyboard,
                checked = cfg.numberRow,
                onCheckedChange = { change(cfg.copy(numberRow = it)) }
            )
            ToggleRow(
                title = stringResource(R.string.kb_emoji_row),
                subtitle = stringResource(R.string.kb_emoji_row_sub),
                icon = Icons.Rounded.Keyboard,
                fullText = true,
                checked = cfg.emojiRow,
                onCheckedChange = { change(cfg.copy(emojiRow = it)) }
            )
            Box(Modifier.padding(16.dp)) {
                AuroraButton(
                    text = stringResource(R.string.kb_size_reset),
                    onClick = { change(cfg.withGboardSize()) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Section(page, "look", stringResource(R.string.kb_look_title), Icons.Rounded.Tune, { pageState = it }) {
            LayoutBadge(cfg.style)
            if (cfg.style == KeyboardStyle.GBOARD_LIGHT) {
                ColorBoardSection(cfg) { change(it) }
            }
            if (cfg.style == KeyboardStyle.PIXEL_GLASS) {
                EnterKeySection(cfg) { change(it) }
            }
            if (!cfg.style.solid) {
                SliderRow(stringResource(R.string.kb_refraction), cfg.refraction, 0f..1f) {
                    change(cfg.copy(refraction = it))
                }
            }
            SliderRow(stringResource(R.string.kb_transparency), cfg.transparency, 0f..1f) {
                change(cfg.copy(transparency = it))
            }
            ToggleRow(
                title = stringResource(R.string.kb_haptics),
                subtitle = stringResource(R.string.kb_haptics_sub),
                icon = Icons.Rounded.Vibration,
                checked = cfg.haptics,
                onCheckedChange = { change(cfg.copy(haptics = it)) }
            )
            Text(
                stringResource(if (!cfg.style.solid) R.string.kb_glass_note else R.string.kb_solid_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }

        // --- Digitacao: sugestoes, correcao, segurar tecla ------------------
        if (page == null) GroupLabel(stringResource(R.string.kb_cat_typing))
        Section(page, "typing", stringResource(R.string.kb_typing_title), Icons.Rounded.Spellcheck, { pageState = it }) {
            ToggleRow(
                title = stringResource(R.string.kb_suggestions),
                subtitle = stringResource(R.string.kb_suggestions_sub),
                icon = Icons.Rounded.Spellcheck,
                checked = cfg.suggestions,
                onCheckedChange = { change(cfg.copy(suggestions = it)) }
            )
            ToggleRow(
                title = stringResource(R.string.kb_autocorrect),
                subtitle = stringResource(R.string.kb_autocorrect_sub),
                icon = Icons.Rounded.AutoAwesome,
                checked = cfg.autocorrect,
                onCheckedChange = { change(cfg.copy(autocorrect = it)) }
            )
            ToggleRow(
                title = stringResource(R.string.kb_longpress),
                subtitle = stringResource(R.string.kb_longpress_sub),
                icon = Icons.Rounded.TouchApp,
                checked = cfg.longPressChars,
                onCheckedChange = { change(cfg.copy(longPressChars = it)) }
            )
            if (cfg.longPressChars) {
                IntSliderRow(stringResource(R.string.kb_longpress_time) + " (ms)", cfg.longPressMs, 200..700, step = 25) {
                    change(cfg.copy(longPressMs = it))
                }
            }
            val dictStatus = TecladoIaService.instance?.dictionaryStatus()
            Text(
                if (dictStatus != null) stringResource(R.string.kb_dict_ok, dictStatus)
                else stringResource(R.string.kb_dict_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
            Text(
                stringResource(R.string.kb_typing_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }

        // --- Acentos ------------------------------------------------------
        Section(page, "accents", stringResource(R.string.kb_accents_title), Icons.Rounded.Translate, { pageState = it }) {
                ToggleRow(
                    title = stringResource(R.string.kb_accents_auto),
                    subtitle = stringResource(R.string.kb_accents_auto_sub),
                    icon = Icons.Rounded.Translate,
                    checked = cfg.accentsAuto,
                    onCheckedChange = { change(cfg.copy(accentsAuto = it)) }
                )
                ToggleRow(
                    title = stringResource(R.string.kb_show_hints),
                    subtitle = stringResource(R.string.kb_show_hints_sub),
                    icon = Icons.Rounded.Translate,
                    checked = cfg.showCharHints,
                    onCheckedChange = { change(cfg.copy(showCharHints = it)) }
                )
                val ordered = cfg.accentLangs + (AccentLang.entries - cfg.accentLangs.toSet())
                Text(
                    stringResource(R.string.kb_accents_order),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                )
                Text(
                    stringResource(
                        if (cfg.accentsAuto) R.string.kb_accents_order_auto else R.string.kb_accents_order_sub
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
                )
                ordered.forEach { lang ->
                    val on = lang in cfg.accentLangs
                    val idx = cfg.accentLangs.indexOf(lang)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(lang.labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (on) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (!cfg.accentsAuto && on) {
                            ArrowButton(Icons.Rounded.KeyboardArrowUp, idx > 0) {
                                val l = cfg.accentLangs.toMutableList()
                                l.removeAt(idx); l.add(idx - 1, lang)
                                change(cfg.copy(accentLangs = l))
                            }
                            ArrowButton(Icons.Rounded.KeyboardArrowDown, idx < cfg.accentLangs.size - 1) {
                                val l = cfg.accentLangs.toMutableList()
                                l.removeAt(idx); l.add(idx + 1, lang)
                                change(cfg.copy(accentLangs = l))
                            }
                        }
                        Switch(
                            checked = on,
                            enabled = !cfg.accentsAuto && !(on && cfg.accentLangs.size == 1),
                            onCheckedChange = { want ->
                                change(
                                    cfg.copy(
                                        accentLangs = if (want) cfg.accentLangs + lang else cfg.accentLangs - lang
                                    )
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    title = stringResource(R.string.kb_cedilla_auto),
                    subtitle = stringResource(R.string.kb_cedilla_auto_sub),
                    icon = Icons.Rounded.Keyboard,
                    checked = cfg.cedillaAuto,
                    onCheckedChange = { change(cfg.copy(cedillaAuto = it)) }
                )
                if (!cfg.cedillaAuto) {
                    ToggleRow(
                        title = stringResource(R.string.kb_cedilla_key),
                        subtitle = stringResource(R.string.kb_cedilla_key_sub),
                        icon = Icons.Rounded.Keyboard,
                        checked = cfg.cedillaKey,
                        onCheckedChange = { change(cfg.copy(cedillaKey = it)) }
                    )
                }
                Text(
                    stringResource(R.string.kb_tilde_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )

        }

        // --- Modo gestos --------------------------------------------------
        Section(page, "virus", stringResource(R.string.kb_virus_title), Icons.Rounded.Security, { pageState = it }) {
            VirusSection()
        }

        Section(page, "gestures", stringResource(R.string.kb_gestures_title), Icons.Rounded.Gesture, { pageState = it }) {
            ToggleRow(
                title = stringResource(R.string.kb_gestures_switch),
                subtitle = stringResource(R.string.kb_gestures_sub),
                icon = Icons.Rounded.Gesture,
                checked = cfg.gestures,
                onCheckedChange = { change(cfg.copy(gestures = it)) }
            )
            Text(
                stringResource(R.string.kb_gestures_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }

        if (page == null) GroupLabel(stringResource(R.string.kb_cat_tools))
        Section(page, "calc", stringResource(R.string.kb_calc_title), Icons.Rounded.Calculate, { pageState = it }) {
            ToggleRow(
                title = stringResource(R.string.kb_sci_switch),
                subtitle = stringResource(R.string.kb_sci_sub),
                icon = Icons.Rounded.Calculate,
                checked = cfg.sciCalc,
                onCheckedChange = { change(cfg.copy(sciCalc = it)) }
            )
        }

        Section(page, "clip", stringResource(R.string.kb_clip_title), Icons.Rounded.ContentPaste, { pageState = it }) {
            ClipboardSection()
        }

        // --- Dentro do teclado + barra de cima ------------------------------
        Section(page, "inside", stringResource(R.string.kb_inside_title), Icons.Rounded.AutoAwesome, { pageState = it }) {
            ToggleRow(
                title = stringResource(R.string.kb_ai_bar),
                subtitle = stringResource(R.string.kb_ai_bar_sub),
                icon = Icons.Rounded.AutoAwesome,
                checked = cfg.aiBar,
                onCheckedChange = { change(cfg.copy(aiBar = it)) }
            )
            ToggleRow(
                title = stringResource(R.string.kb_tools),
                subtitle = stringResource(R.string.kb_tools_toggle_sub),
                icon = Icons.Rounded.Apps,
                checked = cfg.tools,
                onCheckedChange = { change(cfg.copy(tools = it)) }
            )
        }

        Section(page, "strip", stringResource(R.string.kb_strip_title), Icons.Rounded.Apps, { pageState = it }) {
            StripEditor(cfg, savedPrompts) { change(cfg.copy(stripStored = it)) }
        }

        // --- Som do temporizador -------------------------------------------
        Section(page, "timer", stringResource(R.string.kb_timer_sound_title), Icons.Rounded.MusicNote, { pageState = it }) {
            TimerSoundSection()
        }
        Spacer(Modifier.height(24.dp))
    }
    }
    if (adjusting) PinnedPreview(previewState, scale = 1f)
    }
}

/** Ajustes da area de transferencia: ligar, limpeza automatica e apagar tudo. */
@Composable
private fun ClipboardSection() {
    val context = LocalContext.current
    val rev = ClipStore.rev
    var enabled by remember { mutableStateOf(ClipStore.enabled(context)) }
    var ttl by remember { mutableStateOf(ClipStore.ttlHours(context)) }
    val count = remember(rev) { ClipStore.count(context) }
    var confirm by remember { mutableStateOf(false) }
    val shotPerm = if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_IMAGES
    else android.Manifest.permission.READ_EXTERNAL_STORAGE
    var shotOn by remember {
        mutableStateOf(
            KeyboardPrefs.getBool(context, "shot_offer", true) &&
                androidx.core.content.ContextCompat.checkSelfPermission(context, shotPerm) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    val shotLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> shotOn = granted; KeyboardPrefs.putBool(context, "shot_offer", granted) }
    ToggleRow(
        title = stringResource(R.string.kb_shot_offer),
        subtitle = stringResource(R.string.kb_shot_offer_sub),
        icon = Icons.Rounded.ContentPaste,
        fullText = true,
        checked = shotOn,
        onCheckedChange = {
            if (!it) { shotOn = false; KeyboardPrefs.putBool(context, "shot_offer", false) }
            else if (androidx.core.content.ContextCompat.checkSelfPermission(context, shotPerm) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                shotOn = true; KeyboardPrefs.putBool(context, "shot_offer", true)
            } else shotLauncher.launch(shotPerm)
        }
    )
    ToggleRow(
        title = stringResource(R.string.kb_clip_switch),
        subtitle = stringResource(R.string.kb_clip_switch_sub),
        icon = Icons.Rounded.ContentPaste,
        fullText = true,
        checked = enabled,
        onCheckedChange = { enabled = it; ClipStore.setEnabled(context, it) }
    )
    Text(
        stringResource(R.string.kb_clip_auto_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
    )
    ClipTtl.OPTIONS.forEach { h ->
        val label = when (h) {
            0L -> R.string.kb_clip_ttl_never
            1L -> R.string.kb_clip_ttl_1h
            24L -> R.string.kb_clip_ttl_24h
            24L * 7 -> R.string.kb_clip_ttl_7d
            else -> R.string.kb_clip_ttl_30d
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { ttl = h; ClipStore.setTtlHours(context, h) }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = ttl == h, onClick = { ttl = h; ClipStore.setTtlHours(context, h) })
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    Text(
        stringResource(R.string.kb_clip_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp)
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.kb_clip_count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            enabled = count > 0,
            onClick = {
                if (confirm) {
                    ClipStore.clear(context, keepPinned = false)
                    confirm = false
                } else confirm = true
            }
        ) {
            Text(stringResource(if (confirm) R.string.kb_clip_confirm else R.string.kb_clip_clear_everything))
        }
    }
    Spacer(Modifier.height(8.dp))
}

private fun pageTitleRes(id: String?): Int = when (id) {
    "layout" -> R.string.kb_layouts_title
    "size" -> R.string.kb_size_title
    "look" -> R.string.kb_look_title
    "typing" -> R.string.kb_typing_title
    "accents" -> R.string.kb_accents_title
    "gestures" -> R.string.kb_gestures_title
    "calc" -> R.string.kb_calc_title
    "clip" -> R.string.kb_clip_title
    "inside" -> R.string.kb_inside_title
    "strip" -> R.string.kb_strip_title
    else -> R.string.kb_timer_sound_title
}

/** Titulo pequeno que separa grupos de categorias na lista. */
@Composable
private fun GroupLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 2.dp)
    )
}

/**
 * Uma categoria. Na lista aparece como uma linha com seta; ao tocar abre numa tela propria
 * (como as configuracoes do app), com a seta de voltar no topo.
 */
@Composable
private fun Section(
    page: String?,
    id: String,
    title: String,
    icon: ImageVector,
    onOpen: (String) -> Unit,
    card: Boolean = true,
    content: @Composable () -> Unit
) {
    when (page) {
        null -> {
            Spacer(Modifier.height(8.dp))
            AppCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(id) }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp)
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        id -> {
            Spacer(Modifier.height(10.dp))
            if (card) AppCard { Column(Modifier.padding(vertical = 4.dp)) { content() } } else content()
        }
        else -> {}
    }
}

/** Grupo dentro da tela "Layout, tamanho e aparencia": titulo e um cartao. */
@Composable
private fun DesignGroup(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(14.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
    )
    AppCard { Column(Modifier.padding(vertical = 4.dp)) { content() } }
}

private fun styleTitleRes(style: KeyboardStyle?): Int = when (style) {
    KeyboardStyle.PIXEL_GLASS -> R.string.kb_layout_glass
    KeyboardStyle.MODBOARD -> R.string.kb_layout_modboard
    KeyboardStyle.GBOARD_LIGHT -> R.string.kb_layout_gboard_light
    KeyboardStyle.RGB -> R.string.kb_layout_rgb
    null -> R.string.kb_layout_soon
}

private fun styleSubRes(style: KeyboardStyle?): Int = when (style) {
    KeyboardStyle.PIXEL_GLASS -> R.string.kb_layout_glass_sub
    KeyboardStyle.MODBOARD -> R.string.kb_layout_modboard_sub
    KeyboardStyle.GBOARD_LIGHT -> R.string.kb_layout_gboard_light_sub
    KeyboardStyle.RGB -> R.string.kb_layout_rgb_sub
    null -> R.string.kb_layout_soon_sub
}

private val NeonColor = androidx.compose.ui.graphics.Color(0xFF3DF2FF)

/** Carrossel de layouts: o do meio cresce, os vizinhos espiam, e o escolhido acende em neon. */
@Composable
private fun LayoutCarousel(
    cfg: KeyboardConfig,
    states: Map<KeyboardStyle, KbState>,
    onLook: (KeyboardStyle) -> Unit,
    onPick: (KeyboardStyle) -> Unit
) {
    val styles = KeyboardStyle.entries
    val pager = rememberPagerState(
        initialPage = styles.indexOf(cfg.style).coerceAtLeast(0),
        pageCount = { styles.size }
    )
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "neon")
    val glow by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween<Float>(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "glow"
    )
    Text(
        stringResource(R.string.kb_layout_swipe),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
    HorizontalPager(
        state = pager,
        contentPadding = PaddingValues(horizontal = 44.dp),
        pageSpacing = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) { page ->
        val style: KeyboardStyle? = styles.getOrNull(page)
        val inUse = style != null && cfg.style == style
        Column(
            Modifier
                .padding(horizontal = 4.dp, vertical = 14.dp)
                .graphicsLayer {
                    val off = ((pager.currentPage - page) + pager.currentPageOffsetFraction).let { kotlin.math.abs(it) }.coerceIn(0f, 1f)
                    val k = 1f - 0.09f * off
                    scaleX = k
                    scaleY = k
                    alpha = 1f - 0.45f * off
                }
        ) {
            val shape = RoundedCornerShape(22.dp)
            // Sem a ondulacao quadrada do toque: segurar encolhe leve o cartao, sempre com os cantos arredondados.
            val cardSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val cardPressed by cardSource.collectIsPressedAsState()
            val cardScale by androidx.compose.animation.core.animateFloatAsState(if (cardPressed) 0.975f else 1f, label = "cardPress")
            Box(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { scaleX = cardScale; scaleY = cardScale }
                    .then(if (inUse) Modifier.neonGlow(NeonColor, glow, 22.dp) else Modifier)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(
                        if (inUse) Modifier.border(1.5.dp, NeonColor.copy(alpha = 0.55f + 0.45f * glow), shape)
                        else Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), shape)
                    )
                    .clickable(interactionSource = cardSource, indication = null, enabled = style != null && !inUse) { style?.let(onPick) }
                    .padding(10.dp)
            ) {
                if (style != null) {
                    states[style]?.let { ScaledKeyboard(it) }
                } else {
                    Box(
                        Modifier.fillMaxWidth().height(190.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, start = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(styleTitleRes(style)),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (inUse) NeonColor else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (inUse) {
                    Text(
                        stringResource(R.string.kb_layout_inuse),
                        style = MaterialTheme.typography.labelMedium,
                        color = androidx.compose.ui.graphics.Color(0xFF031418),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(CircleShape)
                            .background(NeonColor.copy(alpha = 0.6f + 0.4f * glow))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                stringResource(styleSubRes(style)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 2.dp, end = 6.dp)
            )
            if (style != null) {
                Row {
                    if (!inUse) {
                        TextButton(onClick = { onPick(style) }) { Text(stringResource(R.string.kb_layout_use)) }
                    }
                    TextButton(onClick = { onLook(style) }) { Text(stringResource(R.string.kb_layout_change_look)) }
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        repeat(styles.size) { i ->
            Box(
                Modifier
                    .padding(3.dp)
                    .size(if (pager.currentPage == i) 9.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (pager.currentPage == i) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
            )
        }
    }
}

/** Brilho neon em volta do contorno: varias camadas de traco que somem para fora. */
private fun Modifier.neonGlow(color: androidx.compose.ui.graphics.Color, strength: Float, corner: androidx.compose.ui.unit.Dp): Modifier =
    this.drawBehind {
        val r = corner.toPx()
        for (i in 1..9) {
            val w = i * 3.2.dp.toPx()
            val a = (0.20f * strength) / (i * 0.9f)
            drawRoundRect(
                color = color.copy(alpha = a.coerceAtMost(0.35f)),
                topLeft = androidx.compose.ui.geometry.Offset(-w / 2f, -w / 2f),
                size = androidx.compose.ui.geometry.Size(size.width + w, size.height + w),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r + w / 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w)
            )
        }
    }

/** O teclado desenhado numa largura fixa de celular e encolhido para caber (miniatura fiel). */
@Composable
private fun ScaledKeyboard(state: KbState, refWidthDp: Int = 392) {
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    Layout(
        content = {
            Box(Modifier.clip(RoundedCornerShape(14.dp))) {
                KeyboardRoot(state, NoopActions, windowBlur = false, inPreview = true)
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val inner = (refWidthDp * dens).toInt()
        val scale = w.toFloat() / inner
        val placeable = measurables[0].measure(androidx.compose.ui.unit.Constraints(minWidth = inner, maxWidth = inner))
        layout(w, (placeable.height * scale).toInt()) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
            }
        }
    }
}

/** Etiqueta "Editando: <layout>": cada layout guarda o proprio tamanho e a propria aparencia. */
@Composable
private fun LayoutBadge(style: KeyboardStyle) {
    Text(
        stringResource(
            R.string.kb_editing_layout,
            stringResource(styleTitleRes(style))
        ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

/** Previa do teclado em tamanho real: ocupa a largura toda da tela, como o teclado de verdade. */
@Composable
private fun PinnedPreview(state: KbState, scale: Float = 1f) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Text(
            stringResource(R.string.kb_preview),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 4.dp)
        )
        KeyboardRoot(state, NoopActions, windowBlur = false, inPreview = true)
    }
}

/** Editor da barra de cima: ordem, remover e adicionar itens. */
@Composable
private fun StripEditor(cfg: KeyboardConfig, prompts: List<CustomPrompt>, onChange: (List<String>) -> Unit) {
    val items = cfg.resolveStrip(prompts)
    Text(
        stringResource(R.string.kb_strip_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
    items.forEachIndexed { i, id ->
        val view = resolveStripItem(id, prompts) ?: return@forEachIndexed
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                (view.emoji?.let { "$it " } ?: "") + view.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            ArrowButton(Icons.Rounded.KeyboardArrowUp, i > 0) {
                val l = items.toMutableList(); l.removeAt(i); l.add(i - 1, id); onChange(l)
            }
            ArrowButton(Icons.Rounded.KeyboardArrowDown, i < items.lastIndex) {
                val l = items.toMutableList(); l.removeAt(i); l.add(i + 1, id); onChange(l)
            }
            ArrowButton(Icons.Rounded.Close, true) { onChange(items - id) }
        }
    }
    val addable = (StripIds.AI_DEFAULT + StripIds.TOOLS +
        prompts.filter { it.enabled }.map { "custom:${it.id}" }).filter { it !in items }
    if (addable.isNotEmpty()) {
        Text(
            stringResource(R.string.kb_strip_add),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp)
        )
        addable.forEach { id ->
            val view = resolveStripItem(id, prompts) ?: return@forEach
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onChange(items + id) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    (view.emoji?.let { "$it " } ?: "") + view.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
    TextButton(
        onClick = { onChange(emptyList()) },
        modifier = Modifier.padding(horizontal = 8.dp)
    ) { Text(stringResource(R.string.kb_strip_reset)) }
}

/** Sons e vibracao: temporizador, alarme e lembrete, cada um com o seu som e as suas chaves. */
@Composable
private fun TimerSoundSection() {
    SoundGroup(R.string.kb_tool_timer, Alarms.PREF_TIMER_SOUND_ON, Alarms.PREF_TIMER_VIBRATE_ON, Alarms.PREF_TIMER_SOUND_URI, false)
    SoundGroup(R.string.kb_alarm_title, Alarms.PREF_ALARM_SOUND, Alarms.PREF_ALARM_VIBRATE, Alarms.PREF_ALARM_SOUND_URI, true)
    SoundGroup(R.string.kb_reminder_notif_title, Alarms.PREF_REM_SOUND, Alarms.PREF_REM_VIBRATE, Alarms.PREF_REM_SOUND_URI, true)
    Text(
        stringResource(R.string.kb_sounds_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp)
    )
}

@Composable
private fun SoundGroup(titleRes: Int, prefSound: String, prefVibrate: String, prefUri: String, defaultOn: Boolean) {
    val context = LocalContext.current
    var soundOn by remember { mutableStateOf(KeyboardPrefs.getBool(context, prefSound, defaultOn)) }
    var vibOn by remember { mutableStateOf(KeyboardPrefs.getBool(context, prefVibrate, defaultOn)) }
    var uri by remember { mutableStateOf(KeyboardPrefs.getString(context, prefUri)) }
    val title = remember(uri) { Alarms.soundTitle(context, uri) }
    val groupTitle = stringResource(titleRes)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val picked: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            uri = picked?.toString().orEmpty()
            KeyboardPrefs.putString(context, prefUri, uri)
        }
    }
    Text(
        groupTitle,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 2.dp)
    )
    ToggleRow(
        title = stringResource(R.string.kb_timer_sound),
        subtitle = stringResource(R.string.kb_sounds_sound_sub),
        icon = Icons.Rounded.MusicNote,
        fullText = true,
        checked = soundOn,
        onCheckedChange = { soundOn = it; KeyboardPrefs.putBool(context, prefSound, it) }
    )
    SettingRow(
        title = stringResource(R.string.kb_timer_sound_pick),
        subtitle = title.ifBlank { stringResource(R.string.kb_timer_sound_default) },
        icon = Icons.Rounded.MusicNote,
        fullText = true,
        onClick = {
            val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, groupTitle)
            if (uri.isNotBlank()) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(uri))
            launcher.launch(i)
        }
    )
    if (uri.isNotBlank()) {
        TextButton(
            onClick = {
                uri = ""
                KeyboardPrefs.putString(context, prefUri, "")
            },
            modifier = Modifier.padding(horizontal = 8.dp)
        ) { Text(stringResource(R.string.kb_timer_sound_default)) }
    }
    ToggleRow(
        title = stringResource(R.string.kb_timer_vibration),
        subtitle = stringResource(R.string.kb_sounds_vibe_sub),
        icon = Icons.Rounded.Vibration,
        fullText = true,
        checked = vibOn,
        onCheckedChange = { vibOn = it; KeyboardPrefs.putBool(context, prefVibrate, it) }
    )
}

@Composable
private fun ArrowButton(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp)) {
        Icon(icon, null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

/** Controle deslizante de numero inteiro, mostrando o valor atual. */
@Composable
private fun IntSliderRow(title: String, value: Int, range: IntRange, step: Int = 1, onChange: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row {
            Text(
                title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(value.toString(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        }
        val steps = ((range.last - range.first) / step - 1).coerceAtLeast(0)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(((it / step).roundToInt() * step).coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = steps
        )
    }
}
