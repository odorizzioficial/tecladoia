package com.odorizzioficial.tecladoia.keyboard

import android.content.Context
import android.content.SharedPreferences
import com.odorizzioficial.tecladoia.domain.AiAction
import com.odorizzioficial.tecladoia.domain.CustomPrompt

/** Estilo visual / disposicao de teclas. Novos layouts entram aqui. */
enum class KeyboardStyle(val id: String) {
    PIXEL_GLASS("pixel_glass"),
    MODBOARD("modboard"),

    /** ColorBoard: claro e arejado, com todas as cores escolhidas pela pessoa. */
    GBOARD_LIGHT("gboard_light"),

    /** Vidro liquido com moldura RGB que corre e luz colorida embaixo de cada tecla. */
    RGB("rgb");

    /** ModBoard e ColorBoard tem teclas solidas (so a transparencia deixa o fundo aparecer); vidro e RGB usam a lente. */
    val solid: Boolean get() = this == MODBOARD || this == GBOARD_LIGHT

    /** Prefixo dos ajustes de tamanho e aparencia de cada layout. */
    val prefix: String
        get() = when (this) {
            PIXEL_GLASS -> ""
            MODBOARD -> "mb_"
            GBOARD_LIGHT -> "gl_"
            RGB -> "rg_"
        }

    companion object {
        fun fromId(id: String?): KeyboardStyle =
            if (id == "pixelboard") MODBOARD else entries.firstOrNull { it.id == id } ?: PIXEL_GLASS
    }
}

/**
 * Configuracao do teclado, lida pelo servico a cada abertura do teclado.
 * Os tamanhos padrao copiam o Gboard num Pixel: tecla de 43 dp, 9 dp entre
 * fileiras, 5 dp entre teclas e barra de 49 dp no topo.
 */
data class KeyboardConfig(
    val style: KeyboardStyle = KeyboardStyle.PIXEL_GLASS,
    /** Idiomas de acento, na ordem de prioridade. */
    val accentLangs: List<AccentLang> = AccentResolver.detectFromDevice(),
    /** Verdadeiro enquanto a pessoa nao mexeu: segue o idioma do aparelho. */
    val accentsAuto: Boolean = true,
    /** Tecla Ç propria ao lado do L (como no teclado ABNT2). */
    val cedillaKey: Boolean = false,
    val cedillaAuto: Boolean = true,
    val numberRow: Boolean = true,
    /** Fileira de emojis recentes acima dos numeros. */
    val emojiRow: Boolean = false,
    /** Tecla Enter do Vidro Liquido: 0 = padrao (azul), 1 = vidro, 2 = cor escolhida. */
    val enterMode: Int = 0,
    val enterColor: Int = 0xFF6EA8FF.toInt(),
    /** Enter com moldura e luz RGB, como no layout RGB. */
    val enterRgb: Boolean = false,
    val haptics: Boolean = true,
    val aiBar: Boolean = true,
    val tools: Boolean = true,
    /** 0..1: quanto o vidro entorta o fundo na borda das teclas. */
    val refraction: Float = 0.6f,
    /** 0..1: quao transparente e o painel. */
    val transparency: Float = 0f,
    /** O que a tecla do emoji e a tecla do ponto fazem: emoji, char:., tool:ID ou snip:ID. */
    val emojiKey: String = "emoji",
    val periodKey: String = "char:.",
    val keyHeightDp: Int = DEF_KEY_HEIGHT,
    val rowGapDp: Int = DEF_ROW_GAP,
    val keyGapDp: Int = DEF_KEY_GAP,
    val sidePadDp: Int = DEF_SIDE_PAD,
    val bottomPadDp: Int = DEF_BOTTOM_PAD,
    val fontSp: Int = DEF_FONT,
    /** Modo gestos: deslizar no espaco move o cursor, deslizar em apagar apaga palavras. */
    val gestures: Boolean = true,
    val suggestions: Boolean = true,
    val autocorrect: Boolean = true,
    /** Segurar uma tecla mostra os caracteres (acentos, numeros, simbolos). */
    val longPressChars: Boolean = true,
    val showCharHints: Boolean = false,
    val longPressMs: Int = DEF_LONG_PRESS,
    /** Itens da barra de cima, em ordem. Vazio = padrao (funcoes de IA + suas funcoes fixadas). */
    val stripStored: List<String> = emptyList(),
    /** Calculadora cientifica (seno, log, raiz...). Desligada por padrao. */
    val sciCalc: Boolean = false,
    /** Cores do ColorBoard. */
    val cb: ColorBoardColors = ColorBoardColors()
) {
    /** A tecla Ç aparece sozinha quando o portugues esta entre os idiomas. */
    val showCedilla: Boolean
        get() = if (cedillaAuto) AccentLang.PT in accentLangs else cedillaKey

    companion object {
        const val DEF_KEY_HEIGHT = 42
        const val DEF_ROW_GAP = 10
        const val DEF_KEY_GAP = 5
        const val DEF_SIDE_PAD = 5
        const val DEF_BOTTOM_PAD = 8
        const val DEF_FONT = 22
        const val DEF_LONG_PRESS = 350
        const val STRIP_DP = 49
    }

    /** Volta tamanho e espacamento ao padrao do Gboard. */
    fun withGboardSize(): KeyboardConfig = copy(
        keyHeightDp = DEF_KEY_HEIGHT, rowGapDp = DEF_ROW_GAP, keyGapDp = DEF_KEY_GAP,
        sidePadDp = DEF_SIDE_PAD, bottomPadDp = DEF_BOTTOM_PAD, fontSp = DEF_FONT
    )
}

/** Cores que a pessoa escolhe no ColorBoard (ARGB). Os padroes sao o visual claro e quente. */
data class ColorBoardColors(
    val background: Int = 0xFFF9E4DE.toInt(),
    val key: Int = 0xFFFFFFFF.toInt(),
    val special: Int = 0xFFFCDCD3.toInt(),
    val enter: Int = 0xFF973311.toInt(),
    val text: Int = 0xFF241916.toInt(),
    val chip: Int = 0xFFFFFFFF.toInt(),
    val accent: Int = 0xFF86F2E4.toInt()
)

object KeyboardPrefs {
    private const val FILE = "teclado_prefs"

    private fun sp(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Avisa quando qualquer ajuste muda (usado pelo teclado para se atualizar ao vivo). */
    fun register(context: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp(context).registerOnSharedPreferenceChangeListener(l)

    fun unregister(context: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp(context).unregisterOnSharedPreferenceChangeListener(l)

    fun load(context: Context): KeyboardConfig {
        val p = sp(context)
        // Uma vez so: transparencia desligada em todos os layouts (a pessoa ajusta do jeito dela).
        if (!p.getBoolean("transp_zero_v1", false)) {
            p.edit()
                .putFloat("transparency", 0f).putFloat("mb_transparency", 0f)
                .putFloat("gl_transparency", 0f).putFloat("rg_transparency", 0f)
                .putBoolean("transp_zero_v1", true)
                .apply()
        }
        // Uma vez so: medidas iguais as do Gboard (teclas, espacos e margens), para o toque cair certinho.
        if (!p.getBoolean("geo_gboard_v2", false)) {
            p.edit()
                .putInt("key_height2", KeyboardConfig.DEF_KEY_HEIGHT)
                .putInt("row_gap", KeyboardConfig.DEF_ROW_GAP)
                .putInt("key_gap", KeyboardConfig.DEF_KEY_GAP)
                .putInt("side_pad", KeyboardConfig.DEF_SIDE_PAD)
                .putBoolean("geo_gboard_v2", true)
                .apply()
        }
        val auto = p.getBoolean("accents_auto", true)
        val langs = if (auto) {
            AccentResolver.detectFromDevice()
        } else {
            (p.getString("accent_langs", "") ?: "")
                .split(',')
                .mapNotNull { AccentLang.fromCode(it.trim()) }
                .ifEmpty { AccentResolver.detectFromDevice() }
        }
        val style = KeyboardStyle.fromId(p.getString("style", null))
        return withStyleFields(p, KeyboardConfig(
            style = style,
            accentLangs = langs,
            accentsAuto = auto,
            emojiKey = p.getString("key_emoji", "emoji") ?: "emoji",
            periodKey = p.getString("key_period", "char:.") ?: "char:.",
            cedillaKey = p.getBoolean("cedilla_key", false),
            cedillaAuto = p.getBoolean("cedilla_auto", true),
            haptics = p.getBoolean("haptics", true),
            emojiRow = p.getBoolean("emoji_row", false),
            enterMode = p.getInt("enter_mode", 0),
            enterColor = p.getInt("enter_color", 0xFF6EA8FF.toInt()),
            enterRgb = p.getBoolean("enter_rgb", false),
            aiBar = p.getBoolean("ai_bar", true),
            tools = p.getBoolean("tools", true),
            gestures = p.getBoolean("gestures", true),
            suggestions = p.getBoolean("suggestions", true),
            autocorrect = p.getBoolean("autocorrect", true),
            longPressChars = p.getBoolean("long_press_chars", true),
            showCharHints = p.getBoolean("show_char_hints", false),
            longPressMs = p.getInt("long_press_ms", KeyboardConfig.DEF_LONG_PRESS),
            stripStored = (p.getString("strip_items", "") ?: "").split(',').filter { it.isNotBlank() },
            sciCalc = p.getBoolean("sci_calc", false),
            cb = loadCb(p)
        ), style)
    }

    private fun loadCb(p: SharedPreferences): ColorBoardColors {
        val d = ColorBoardColors()
        return ColorBoardColors(
            background = p.getInt("cb_bg", d.background),
            key = p.getInt("cb_key", d.key),
            special = p.getInt("cb_special", d.special),
            enter = p.getInt("cb_enter", d.enter),
            text = p.getInt("cb_text", d.text),
            chip = p.getInt("cb_chip", d.chip),
            accent = p.getInt("cb_accent", d.accent)
        )
    }

    /** Cada layout guarda o seu proprio tamanho e aparencia (o ModBoard usa o prefixo "mb_"). */
    private fun key(style: KeyboardStyle, name: String) = style.prefix + name

    private fun withStyleFields(p: SharedPreferences, c: KeyboardConfig, style: KeyboardStyle): KeyboardConfig {
        fun k(n: String) = key(style, n)
        val solid = style.solid
        return c.copy(
            style = style,
            numberRow = p.getBoolean(k("number_row"), true),
            refraction = p.getFloat(k("refraction"), 0.6f),
            // ModBoard comeca opaco; o vidro comeca meio transparente.
            transparency = p.getFloat(k("transparency"), 0f),
            keyHeightDp = p.getInt(k("key_height2"), KeyboardConfig.DEF_KEY_HEIGHT),
            rowGapDp = p.getInt(k("row_gap"), KeyboardConfig.DEF_ROW_GAP),
            keyGapDp = p.getInt(k("key_gap"), KeyboardConfig.DEF_KEY_GAP),
            sidePadDp = p.getInt(k("side_pad"), KeyboardConfig.DEF_SIDE_PAD),
            bottomPadDp = p.getInt(k("bottom_pad"), KeyboardConfig.DEF_BOTTOM_PAD),
            fontSp = p.getInt(k("font_sp"), KeyboardConfig.DEF_FONT)
        )
    }

    /** A mesma configuracao, mas com o tamanho e a aparencia guardados para [style]. */
    fun forStyle(context: Context, c: KeyboardConfig, style: KeyboardStyle): KeyboardConfig =
        withStyleFields(sp(context), c, style)

    fun save(context: Context, c: KeyboardConfig) {
        fun k(n: String) = key(c.style, n)
        sp(context).edit()
            .putString("style", c.style.id)
            .putBoolean("accents_auto", c.accentsAuto)
            .putString("key_emoji", c.emojiKey)
            .putString("key_period", c.periodKey)
            .putString("accent_langs", c.accentLangs.joinToString(",") { it.code })
            .putBoolean("cedilla_key", c.cedillaKey)
            .putBoolean("cedilla_auto", c.cedillaAuto)
            .putBoolean(k("number_row"), c.numberRow)
            .putBoolean("haptics", c.haptics)
            .putBoolean("emoji_row", c.emojiRow)
            .putInt("enter_mode", c.enterMode)
            .putInt("enter_color", c.enterColor)
            .putBoolean("enter_rgb", c.enterRgb)
            .putBoolean("ai_bar", c.aiBar)
            .putBoolean("tools", c.tools)
            .putFloat(k("refraction"), c.refraction)
            .putFloat(k("transparency"), c.transparency)
            .putInt(k("key_height2"), c.keyHeightDp)
            .putInt(k("row_gap"), c.rowGapDp)
            .putInt(k("key_gap"), c.keyGapDp)
            .putInt(k("side_pad"), c.sidePadDp)
            .putInt(k("bottom_pad"), c.bottomPadDp)
            .putInt(k("font_sp"), c.fontSp)
            .putBoolean("gestures", c.gestures)
            .putBoolean("suggestions", c.suggestions)
            .putBoolean("autocorrect", c.autocorrect)
            .putBoolean("long_press_chars", c.longPressChars)
            .putBoolean("show_char_hints", c.showCharHints)
            .putInt("long_press_ms", c.longPressMs)
            .putString("strip_items", c.stripStored.joinToString(","))
            .putBoolean("sci_calc", c.sciCalc)
            .putInt("cb_bg", c.cb.background)
            .putInt("cb_key", c.cb.key)
            .putInt("cb_special", c.cb.special)
            .putInt("cb_enter", c.cb.enter)
            .putInt("cb_text", c.cb.text)
            .putInt("cb_chip", c.cb.chip)
            .putInt("cb_accent", c.cb.accent)
            .apply()
    }

    /** Salva so tamanho e aparencia do layout de [c] (usado pelos ajustes dentro do teclado). */
    fun saveGeometry(context: Context, c: KeyboardConfig) {
        fun k(n: String) = key(c.style, n)
        sp(context).edit()
            .putBoolean(k("number_row"), c.numberRow)
            .putFloat(k("refraction"), c.refraction)
            .putFloat(k("transparency"), c.transparency)
            .putInt(k("key_height2"), c.keyHeightDp)
            .putInt(k("row_gap"), c.rowGapDp)
            .putInt(k("key_gap"), c.keyGapDp)
            .putInt(k("side_pad"), c.sidePadDp)
            .putInt(k("bottom_pad"), c.bottomPadDp)
            .putInt(k("font_sp"), c.fontSp)
            .putString("key_emoji", c.emojiKey)
            .putString("key_period", c.periodKey)
            .apply()
    }

    /** Salva so a lista da barra (usada pelo proprio teclado ao arrastar e fixar itens). */
    fun saveStrip(context: Context, items: List<String>) {
        sp(context).edit().putString("strip_items", items.joinToString(",")).apply()
    }

    // --- Armazenamento simples das ferramentas (alarmes, relogios, timer) ---

    fun getString(context: Context, key: String, def: String = ""): String =
        sp(context).getString(key, def) ?: def

    fun putString(context: Context, key: String, value: String) {
        sp(context).edit().putString(key, value).apply()
    }

    fun getLong(context: Context, key: String, def: Long = 0L): Long = sp(context).getLong(key, def)

    fun putLong(context: Context, key: String, value: Long) {
        sp(context).edit().putLong(key, value).apply()
    }

    fun getBool(context: Context, key: String, def: Boolean = false): Boolean = sp(context).getBoolean(key, def)

    fun putBool(context: Context, key: String, value: Boolean) {
        sp(context).edit().putBoolean(key, value).apply()
    }
}

/** Itens da barra de cima do teclado. Ids: "ai:FIX", "tool:CALCULATOR", "custom:<id>". */
object StripIds {
    val AI_DEFAULT = listOf("ai:FIX", "ai:IMPROVE", "ai:TRANSLATE", "ai:TONE", "ai:SUMMARIZE", "ai:REWRITE")
    val TOOLS = listOf(
        "tool:CALCULATOR", "tool:SCREENSHOT", "tool:WORLD_CLOCK", "tool:TIMER", "tool:CALENDAR", "tool:REMINDERS", "tool:CLIPBOARD",
        "tool:BUTTONS", "tool:VIRUS", "tool:KEYCFG", "tool:ADJUST"
    )
}

/** Barra de cima: a escolha da pessoa, ou o padrao (funcoes de IA + as fixadas nos prompts). */
fun KeyboardConfig.resolveStrip(prompts: List<CustomPrompt>): List<String> {
    if (stripStored.isEmpty()) {
        return StripIds.AI_DEFAULT + prompts.filter { it.enabled && it.pinned }.map { "custom:${it.id}" }
    }
    return stripStored.filter { id ->
        val key = id.substringAfter(':')
        when (id.substringBefore(':')) {
            "ai" -> AiAction.entries.any { it.name == key }
            "tool" -> id in StripIds.TOOLS
            "custom" -> prompts.isEmpty() || prompts.any { it.id == key && it.enabled }
            else -> false
        }
    }.distinct()
}
