package com.odorizzioficial.tecladoia.keyboard

import android.accessibilityservice.AccessibilityService
import android.content.ClipboardManager
import android.content.ClipDescription
import android.content.Context
import android.net.Uri
import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.provider.Settings
import android.os.SystemClock
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.odorizzioficial.tecladoia.AppGraph
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.domain.AiAction
import com.odorizzioficial.tecladoia.domain.AiResult
import com.odorizzioficial.tecladoia.domain.AppSettings
import com.odorizzioficial.tecladoia.domain.CustomPrompt
import com.odorizzioficial.tecladoia.domain.Tone
import com.odorizzioficial.tecladoia.keyboard.tools.openTool
import com.odorizzioficial.tecladoia.keyboard.ui.EnterKind
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.KeyboardRoot
import com.odorizzioficial.tecladoia.keyboard.ui.Layer
import com.odorizzioficial.tecladoia.keyboard.ui.Panel
import com.odorizzioficial.tecladoia.keyboard.ui.ShiftMode
import com.odorizzioficial.tecladoia.service.KeyboardOverlayService
import com.odorizzioficial.tecladoia.service.VoiceInputController
import com.odorizzioficial.tecladoia.ui.MainActivity
import com.odorizzioficial.tecladoia.ui.MicPermissionActivity
import com.odorizzioficial.tecladoia.service.OverlayLifecycleOwner
import com.odorizzioficial.tecladoia.service.SensitiveApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch

/**
 * O teclado em si. Os menus de IA ficam dentro dele (nao ha janela flutuante) e
 * as ferramentas (calculadora, relogio, temporizador, calendario) abrem no lugar
 * das teclas. Texto sempre vai direto pela InputConnection: nada passa por
 * servico de acessibilidade, exceto a captura de tela.
 */
class TecladoIaService : InputMethodService(), KbActions {

    private val state = KbState()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var appSettings = AppSettings()
    private var windowBlur by mutableStateOf(false)

    private var lastSpaceAt = 0L
    private var lastShiftAt = 0L
    private var undoOriginal: String? = null
    private var undoResult: String? = null

    // Sugestoes e autocorrecao
    private var dictionary: Dictionary? = null
    private var correctionOk = false
    private var suggestJob: Job? = null

    /** Letras digitadas na palavra atual: reserva para apps que nao deixam o teclado ler o campo. */
    private val shadow = StringBuilder()
    private var loadJob: Job? = null

    /** Analise da palavra que esta sendo digitada (usada na autocorrecao). */
    private class Analysis(val word: String, val valid: Boolean, val fix: Fix?, val second: Fix? = null)

    private var lastAnalysis: Analysis? = null

    /** Ultima palavra escrita por deslizar, para trocar pelas alternativas. */
    private var lastGlide: String? = null

    // Ditado por voz
    private var voice: VoiceInputController? = null
    private var pendingVoice = false

    // Ditado em fluxo: rascunho do trecho atual e fila de trechos esperando a IA corrigir.
    private var voiceLead = ""
    private var voiceLive = ""
    private var voiceQueued = 0
    private var voiceGen = 0
    private val voiceChunks = kotlinx.coroutines.channels.Channel<Pair<Int, String>>(kotlinx.coroutines.channels.Channel.UNLIMITED)
    private var voiceWorker: Job? = null

    /** Botoes de texto pronto (atalho + espaco troca pelo texto). */
    private var snippets: List<com.odorizzioficial.tecladoia.keyboard.Snippet> = emptyList()

    /** Ultima autocorrecao feita: permite desfazer com apagar. */
    private class AutoFix(val original: String, val applied: String)

    private var lastFix: AutoFix? = null
    private var skipWord: String? = null
    private var lastBackspaceAt = 0L
    private var postRefresh: Job? = null
    private var loadingKey: String = ""
    private var suggestSpan: Pair<Int, Int> = 0 to 0

    /**
     * Ajustes mudaram (ex.: deslizando o tamanho nos ajustes do app): o teclado aberto se atualiza na hora.
     * Precisa ficar guardado num campo: o Android so guarda uma referencia fraca ao ouvinte.
     */
    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == "user_words" || key.startsWith("clip")) return@OnSharedPreferenceChangeListener
        // Arrastando as alcas de ajuste: o proprio teclado ja atualizou o estado, sem recarregar tudo a cada passo.
        if (state.panel == Panel.ADJUST && (key.endsWith("key_height2") || key.endsWith("side_pad") ||
                key.endsWith("bottom_pad") || key.endsWith("row_gap") || key.endsWith("key_gap") || key.endsWith("font_sp"))
        ) return@OnSharedPreferenceChangeListener
        scope.launch {
            loadConfig()
            applyWindowBlur()
        }
    }

    /** Ouve o que o usuario copia e guarda no historico da area de transferencia. */
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        scope.launch {
            val offer = withContext(Dispatchers.IO) {
                runCatching { cm.primaryClip }.getOrNull()?.takeIf { it.itemCount > 0 }?.let { lastClipSig = clipSig(it) }
                ClipStore.capture(this@TecladoIaService, cm)
                buildClipOffer(cm)
            }
            if (offer != null) showClipOffer(offer)
        }
    }

    private var clipOfferJob: Job? = null

    /** Assinatura do ultimo item da area de transferencia ja oferecido (para nao oferecer o mesmo duas vezes). */
    private var lastClipSig = ""

    private fun clipSig(clip: android.content.ClipData): String {
        val t = runCatching { clip.getItemAt(0).coerceToText(this)?.toString() }.getOrNull().orEmpty()
        return clip.description.timestamp.toString() + "|" + t.hashCode() + "|" + (clip.getItemAt(0).uri?.toString() ?: "")
    }

    /** Ao abrir o teclado: se algo foi copiado/recortado enquanto ele estava fechado, oferece para colar. */
    private fun offerFreshClip() {
        scope.launch {
            val offer = withContext(Dispatchers.IO) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = runCatching { cm.primaryClip }.getOrNull() ?: return@withContext null
                if (clip.itemCount == 0) return@withContext null
                if (System.currentTimeMillis() - clip.description.timestamp > 600_000L) return@withContext null
                val sig = clipSig(clip)
                if (sig == lastClipSig) return@withContext null
                lastClipSig = sig
                ClipStore.capture(this@TecladoIaService, cm)
                buildClipOffer(cm)
            }
            if (offer != null) showClipOffer(offer)
        }
    }

    // --- Prints novos: aparecem na barra para colar, com uma miniatura ---
    private var shotObserver: android.database.ContentObserver? = null
    private var lastShotId = -1L

    private fun shotPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_IMAGES
        else android.Manifest.permission.READ_EXTERNAL_STORAGE
        return androidx.core.content.ContextCompat.checkSelfPermission(this, perm) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private fun ensureShotObserver() {
        if (shotObserver != null) return
        if (!KeyboardPrefs.getBool(this, "shot_offer", true) || !shotPermission()) return
        val o = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) { checkScreenshot() }
        }
        runCatching {
            contentResolver.registerContentObserver(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, o)
            shotObserver = o
        }
    }

    private fun checkScreenshot(maxAgeSec: Long = 30) {
        if (!KeyboardPrefs.getBool(this, "shot_offer", true)) return
        scope.launch(Dispatchers.IO) {
            val item = runCatching {
                val base = android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val cols = buildList {
                    add(android.provider.MediaStore.Images.Media._ID)
                    add(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
                    add(android.provider.MediaStore.Images.Media.DATE_ADDED)
                    if (Build.VERSION.SDK_INT >= 29) add(android.provider.MediaStore.Images.Media.RELATIVE_PATH)
                }.toTypedArray()
                contentResolver.query(base, cols, null, null, "date_added DESC")?.use { c ->
                    if (!c.moveToFirst()) return@use null
                    val id = c.getLong(0)
                    val name = c.getString(1).orEmpty()
                    val added = c.getLong(2)
                    val path = if (Build.VERSION.SDK_INT >= 29) c.getString(3).orEmpty() else ""
                    val tag = (name + " " + path).lowercase()
                    val isShot = "screenshot" in tag || "captura" in tag || "screen_shot" in tag
                    if (!isShot || id == lastShotId || System.currentTimeMillis() / 1000 - added > maxAgeSec) return@use null
                    val saved = ClipStore.addScreenshot(this@TecladoIaService, android.content.ContentUris.withAppendedId(base, id))
                    if (saved != null) lastShotId = id
                    saved
                }
            }.getOrNull()
            if (item != null) withContext(Dispatchers.Main) { showClipOffer(item) }
        }
    }

    /** O que acabou de ser copiado, para oferecer "colar" na barra (nada de copias sensiveis). */
    private fun buildClipOffer(cm: ClipboardManager): ClipItem? {
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return null
        if (clip.itemCount == 0) return null
        val desc = clip.description
        val sensitive = if (Build.VERSION.SDK_INT >= 33) {
            desc.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
        } else desc.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        if (sensitive) return null
        val imageMime = (0 until desc.mimeTypeCount).map { desc.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
        if (clip.getItemAt(0).uri != null && imageMime != null) {
            // Foto: precisa estar no historico (e de la que sai a imagem para colar).
            return ClipStore.list(this).firstOrNull { it.isImage }
                ?.takeIf { System.currentTimeMillis() - it.time < 15_000 }
        }
        val text = runCatching { clip.getItemAt(0).coerceToText(this)?.toString() }.getOrNull()
        if (text.isNullOrBlank()) return null
        return ClipItem("offer", false, text, "text/plain", System.currentTimeMillis(), false)
    }

    private fun showClipOffer(item: ClipItem) {
        state.clipOffer = item
        clipOfferJob?.cancel()
        clipOfferJob = scope.launch {
            delay(600_000)
            state.clipOffer = null
        }
    }

    override fun onClipDismiss() {
        clipOfferJob?.cancel()
        state.clipOffer = null
    }

    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        instance = this
        dictionary = Dictionary(this)
        runCatching {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).addPrimaryClipChangedListener(clipListener)
        }
        scope.launch(Dispatchers.IO) { ClipStore.purge(this@TecladoIaService) }
        KeyboardPrefs.register(this, prefsListener)
        scope.launch { AppGraph.prompts.prompts.collect { state.prompts = it; refreshStrip() } }
        scope.launch { AppGraph.settings.settings.collect { appSettings = it } }
    }

    override fun onDestroy() {
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        runCatching {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).removePrimaryClipChangedListener(clipListener)
        }
        KeyboardPrefs.unregister(this, prefsListener)
        voice?.release()
        voice = null
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val owner = OverlayLifecycleOwner().also {
            it.onCreate()
            it.onResume()
        }
        lifecycleOwner = owner
        val view = ComposeView(this)
        owner.attachTo(view)
        // A janela do teclado tambem precisa dos donos de ciclo de vida.
        window?.window?.decorView?.let { owner.attachTo(it) }
        view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        view.setContent { KeyboardRoot(state, this, windowBlur) }
        applyWindowBlur()
        return view
    }

    /** Android 12+: borra o app atras do teclado, o que da o efeito de vidro de verdade. */
    private fun applyWindowBlur() {
        // Janela transparente em qualquer versao: e o que deixa a transparencia ajustada aparecer.
        runCatching { window?.window?.setBackgroundDrawableResource(android.R.color.transparent) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            val w = window?.window ?: return
            val wm = getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
            if (state.config.style.solid) {
                // ModBoard nao tem vidro: nada de desfoque atras, so a transparencia escolhida.
                w.setBackgroundBlurRadius(0)
                windowBlur = false
            } else if (wm.isCrossWindowBlurEnabled) {
                w.setBackgroundDrawableResource(android.R.color.transparent)
                w.setBackgroundBlurRadius(48)
                windowBlur = true
            } else {
                windowBlur = false
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        ensureShotObserver()
        offerFreshClip()
        if (shotObserver != null) checkScreenshot(90)
        loadConfig()
        applyWindowBlur()
        // Voltando do seletor de arquivos do verificador de virus: reabre o painel com o resultado.
        if (com.odorizzioficial.tecladoia.data.VirusScan.shouldReopen()) {
            state.panel = Panel.VIRUS
        } else {
            state.panel = Panel.KEYS
        }
        state.tonePicker = false
        state.message = null
        val type = info?.inputType ?: 0
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        val password = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            ) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val protectedApp = SensitiveApps.isProtected(
            info?.packageName, appSettings.protectFinancialApps, appSettings.ignoredApps
        )
        // Senha, banco e carteira: nada de IA nem de leitura do campo.
        state.aiAllowed = !password && !protectedApp && type != 0
        // Sugestoes e autocorrecao: so em campo de texto comum (nunca senha, e-mail, endereco ou banco).
        val plainText = (cls == InputType.TYPE_CLASS_TEXT || type == 0) && !password && !protectedApp &&
            variation != InputType.TYPE_TEXT_VARIATION_URI &&
            variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS &&
            // Busca do Instagram/YouTube e outros marcam "sem sugestoes" para o teclado do sistema; aqui funciona mesmo assim.
            true
        correctionOk = plainText
        shadow.setLength(0)
        state.suggestions = emptyList()
        state.typing = false
        lastFix = null
        skipWord = null
        lastAnalysis = null
        lastGlide = null
        stopVoice(cancel = true)
        loadDictionary()
        state.layer = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) {
            Layer.SYMBOLS_1
        } else {
            Layer.LETTERS
        }
        state.enterKind = enterKindFor(info)
        state.canUndo = false
        state.shift = ShiftMode.OFF
        updateAutoCap()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        stopVoice(cancel = true)
        state.panel = Panel.KEYS
    }

    /** Tocar numa palavra (cursor mudou de lugar) mostra as sugestoes dela. */
    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // Recortar um texto deixa o cursor onde a selecao comecava: tambem conta como mudanca.
        val hadSelection = oldSelStart != oldSelEnd
        if (newSelStart == newSelEnd && (newSelStart != oldSelStart || hadSelection) && lastGlide == null && !state.listening) {
            if (hadSelection) {
                lastFix = null
                state.suggestions = emptyList()
                state.suggestAccent = -1
            }
            refreshSuggestions()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        loadConfig()
    }

    private fun loadConfig() {
        val cfg = KeyboardPrefs.load(this)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        state.config = if (landscape) cfg.copy(keyHeightDp = minOf(cfg.keyHeightDp, 38)) else cfg
        refreshStrip()
        loadDictionary()
        snippets = com.odorizzioficial.tecladoia.keyboard.SnippetStore.load(this)
    }

    /** Barra de cima: a escolha da pessoa, ou o padrao (funcoes de IA + as fixadas nos prompts). */
    private fun refreshStrip() {
        state.stripItems = state.config.resolveStrip(state.prompts)
    }

    private fun enterKindFor(info: EditorInfo?): EnterKind {
        if (info == null) return EnterKind.ENTER
        if (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0) return EnterKind.ENTER
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return EnterKind.ENTER
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> EnterKind.SEARCH
            EditorInfo.IME_ACTION_SEND -> EnterKind.SEND
            EditorInfo.IME_ACTION_GO -> EnterKind.GO
            EditorInfo.IME_ACTION_DONE -> EnterKind.DONE
            else -> EnterKind.ENTER
        }
    }

    private fun updateAutoCap() {
        if (state.shift == ShiftMode.LOCK) return
        val info = currentInputEditorInfo ?: return
        val ic = currentInputConnection ?: return
        val caps = if (info.inputType != 0) ic.getCursorCapsMode(info.inputType) else 0
        state.shift = if (caps != 0) ShiftMode.ONCE else ShiftMode.OFF
    }

    // --- Teclas -----------------------------------------------------------

    override fun onText(text: String) {
        if (state.typing) {
            if (state.inputText.length < MAX_INPUT) state.inputText += text
            if (state.shift == ShiftMode.ONCE) state.shift = ShiftMode.OFF
            return
        }
        val ic = currentInputConnection ?: return
        state.canUndo = false
        if (text.length == 1 && text[0].isLetter()) shadow.append(text) else shadow.setLength(0)
        if (state.clipOffer != null) onClipDismiss()
        lastFix = null
        lastGlide = null
        if (text == " ") {
            val now = System.currentTimeMillis()
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            // Dois espacos seguidos viram ponto + espaco, como no teclado do Google.
            if (now - lastSpaceAt < 350 && before.length == 2 && before[1] == ' ' && before[0].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceAt = 0L
                updateAutoCap()
                refreshSuggestions()
                return
            }
            if (expandSnippet(ic)) {
                lastSpaceAt = 0L
                updateAutoCap()
                refreshSuggestions()
                return
            }
            lastSpaceAt = now
        }
        val boundary = text.length == 1 && (text[0] == ' ' || text[0] == '\n' || text[0] in ".,!?;:")
        if (boundary && correctionOk && state.config.autocorrect) {
            if (autocorrect(ic, text)) {
                if (state.shift == ShiftMode.ONCE) state.shift = ShiftMode.OFF
                if (text == " " || text == "\n" || text == "." || text == "!" || text == "?") updateAutoCap()
                refreshSuggestions()
                return
            }
        }
        ic.commitText(text, 1)
        if (state.shift == ShiftMode.ONCE) state.shift = ShiftMode.OFF
        if (text == " " || text == "\n" || text == "." || text == "!" || text == "?") updateAutoCap()
        refreshSuggestions()
    }

    /** Digitou o atalho de um botao e deu espaco: troca o atalho pelo texto pronto. */
    private fun expandSnippet(ic: android.view.inputmethod.InputConnection): Boolean {
        if (snippets.isEmpty()) return false
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val token = before.takeLastWhile { !it.isWhitespace() }
        if (token.length < 2) return false
        val hit = snippets.firstOrNull { it.trigger.isNotEmpty() && it.trigger.equals(token, ignoreCase = true) } ?: return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(token.length, 0)
        ic.commitText(hit.text + " ", 1)
        ic.endBatchEdit()
        state.canUndo = false
        return true
    }

    override fun onBackspace() {
        if (state.typing) {
            val t = state.inputText
            if (t.isNotEmpty()) state.inputText = t.substring(0, t.offsetByCodePoints(t.length, -1))
            return
        }
        val ic = currentInputConnection ?: return
        state.canUndo = false
        lastGlide = null
        if (shadow.isNotEmpty()) shadow.setLength(shadow.length - 1)
        // Logo depois de uma autocorrecao, apagar devolve a palavra original.
        val fix = lastFix
        if (fix != null) {
            lastFix = null
            val before = ic.getTextBeforeCursor(fix.applied.length, 0)?.toString().orEmpty()
            if (before == fix.applied) {
                // A pessoa nao quis a correcao: aprende a palavra para nao corrigir de novo.
                dictionary?.learn(fix.original)
                ic.beginBatchEdit()
                ic.deleteSurroundingText(fix.applied.length, 0)
                ic.commitText(fix.original, 1)
                ic.endBatchEdit()
                skipWord = fix.original
                refreshSuggestions()
                return
            }
        }
        // Apagar segurando: caminho curto (sem consultar o app a cada letra), so atualiza no fim.
        val nowMs = SystemClock.uptimeMillis()
        val fast = nowMs - lastBackspaceAt < 160
        lastBackspaceAt = nowMs
        if (fast) {
            ic.deleteSurroundingText(1, 0)
            postRefresh?.cancel()
            postRefresh = scope.launch {
                delay(170)
                updateAutoCap()
                refreshSuggestions()
            }
            return
        }
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            when {
                before.isEmpty() -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                before.length == 2 && Character.isSurrogatePair(before[0], before[1]) -> ic.deleteSurroundingText(2, 0)
                else -> ic.deleteSurroundingText(1, 0)
            }
        }
        updateAutoCap()
        refreshSuggestions()
    }

    override fun onEnter() {
        if (state.typing) {
            onTyping(false)
            return
        }
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val multiLine = (info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
        val noEnterAction = (info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (correctionOk && state.config.autocorrect && (multiLine || noEnterAction || action == EditorInfo.IME_ACTION_NONE ||
                action == EditorInfo.IME_ACTION_UNSPECIFIED)
        ) {
            // Enter vira quebra de linha: aproveita para corrigir a palavra antes dela.
            if (autocorrect(ic, "\n")) {
                updateAutoCap()
                refreshSuggestions()
                return
            }
        }
        if (multiLine || noEnterAction || action == EditorInfo.IME_ACTION_NONE ||
            action == EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        } else {
            ic.performEditorAction(action)
        }
        updateAutoCap()
        refreshSuggestions()
    }

    // --- Sugestoes e autocorrecao -----------------------------------------

    /** A palavra (so letras) logo antes do cursor, ou vazio. */
    private fun wordBeforeCursor(ic: android.view.inputmethod.InputConnection): String {
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        val w = before.takeLastWhile { it.isLetter() }
        // O app nao mostra o texto: usa o que o teclado acabou de digitar.
        return if (w.isEmpty() && before.isEmpty() && shadow.isNotEmpty()) shadow.toString() else w
    }

    /** Carrega o dicionario dos idiomas escolhidos (em segundo plano). */
    private fun loadDictionary() {
        val d = dictionary ?: return
        if (!state.config.suggestions && !state.config.autocorrect && !state.config.gestures) return
        val langs = state.config.accentLangs
        // Ja esta carregando (ou carregado): nao cancela nem recomeca.
        if (loadJob?.isActive == true && loadingKey == langs.joinToString(",") { it.code }) return
        loadingKey = langs.joinToString(",") { it.code }
        loadJob?.cancel()
        loadJob = scope.launch {
            withContext(NonCancellable + Dispatchers.Default) { d.load(langs) }
            state.dictReady = d.ready
        }
    }

    /** Texto curto sobre o dicionario, para a tela de ajustes. */
    fun dictionaryStatus(): String? {
        val d = dictionary ?: return null
        return if (d.ready) "${d.size}${d.problem?.let { " · $it" } ?: ""}" else null
    }

    /** Analisa a palavra: existe? se nao, qual a melhor correcao? */
    private fun analyze(d: Dictionary, word: String): Analysis {
        val valid = d.isWord(word)
        if (valid) return Analysis(word, true, null)
        val f = d.fixes(word, 2)
        return Analysis(word, false, f.firstOrNull(), f.getOrNull(1))
    }

    /** A correcao e segura o bastante para ser aplicada sozinha? */
    private fun confident(a: Analysis): Boolean {
        val f = a.fix ?: return false
        if (f.cost <= 0.11) return true // so faltava o acento
        val clear = a.second == null || a.second.cost - f.cost >= 0.4
        return when {
            a.word.length < 3 -> false
            f.cost <= 1.0 -> clear || f.cost <= 0.5
            f.cost <= 1.5 -> a.word.length >= 6 && clear
            else -> false
        }
    }

    /** Palavra em volta do cursor: letras antes + letras depois (tocar no meio de uma palavra errada). */
    private fun wordAround(ic: android.view.inputmethod.InputConnection): Triple<String, Int, Int> {
        val before = wordBeforeCursor(ic)
        val after = ic.getTextAfterCursor(40, 0)?.toString().orEmpty().takeWhile { it.isLetter() }
        return Triple(before + after, before.length, after.length)
    }

    /** Atualiza as sugestoes da palavra em digitacao (ou da palavra em que a pessoa tocou). */
    private fun refreshSuggestions() {
        suggestJob?.cancel()
        val d = dictionary
        // Dicionario ainda nao carregou (ou foi descartado): carrega agora, as sugestoes vem em seguida.
        if (d != null && !d.ready) loadDictionary()
        if (d == null || !d.ready || !correctionOk || state.typing ||
            !(state.config.suggestions || state.config.autocorrect)
        ) {
            if (state.suggestions.isNotEmpty() && lastGlide == null) state.suggestions = emptyList()
            return
        }
        val ic = currentInputConnection
        if (ic == null) {
            state.suggestions = emptyList()
            return
        }
        val (word, nBefore, nAfter) = wordAround(ic)
        if (word.isEmpty()) {
            lastAnalysis = null
            if (lastGlide == null) {
                state.suggestions = emptyList()
                state.suggestAccent = -1
            }
            return
        }
        lastGlide = null
        suggestJob = scope.launch {
            delay(40)
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val a = analyze(d, word)
                    // Palavra errada: ate 3 correcoes; palavra certa (so no fim): completacoes.
                    val fixes = if (a.valid) emptyList() else d.fixes(word, 3)
                    val comps = if (nAfter == 0) d.complete(word, 4) else emptyList()
                    Triple(a, fixes, comps)
                }.getOrElse { Triple(Analysis(word, true, null), emptyList<Fix>(), emptyList<Fix>()) }
            }
            val (analysis, fixList, completions) = result
            // So vale se a palavra ainda e a mesma.
            val cur = currentInputConnection?.let { wordAround(it).first }
            if (cur != word) return@launch
            lastAnalysis = if (nAfter == 0) analysis else null
            suggestSpan = nBefore to nAfter
            if (!state.config.suggestions) return@launch
            val fixes = fixList.map { Dictionary.matchCase(word, it.word) }
            // Correcoes e completacoes na mesma escala: a melhor das duas vem primeiro.
            val merged = (fixList + completions).sortedBy { it.score }.map { Dictionary.matchCase(word, it.word) }
            val comps = completions.map { Dictionary.matchCase(word, it.word) }
            val list = if (analysis.valid) {
                (listOf(word) + comps).distinct().take(3)
            } else {
                // Corrigida primeiro; a palavra como foi escrita fica por ultimo.
                (merged.distinct().filter { !it.equals(word, true) }.take(2) + word).distinct()
            }
            state.suggestions = list
            state.suggestAccent = when {
                !analysis.valid && fixes.isNotEmpty() && confident(analysis) && nAfter == 0 -> 0
                !analysis.valid && fixes.isNotEmpty() -> 0
                analysis.valid && list.size > 1 -> 1
                else -> 0
            }
        }
    }

    /**
     * Corrige a palavra antes do cursor ao digitar espaco ou pontuacao.
     * Devolve verdadeiro se tratou o caractere (corrigiu e ja escreveu [boundary]).
     */
    private fun autocorrect(ic: android.view.inputmethod.InputConnection, boundary: String): Boolean {
        val d = dictionary ?: return false
        if (!d.ready) return false
        val word = wordBeforeCursor(ic)
        if (word.length < 2) return false
        val a = lastAnalysis?.takeIf { it.word == word } ?: analyze(d, word)
        if (a.valid || !confident(a)) return false
        // Nome proprio no meio da frase: deixa como foi escrito.
        if (word.first().isUpperCase() && !atSentenceStart(ic, word)) return false
        if (word.drop(1).any { it.isUpperCase() } && !word.all { it.isUpperCase() }) return false
        val fix = Dictionary.matchCase(word, a.fix!!.word)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(fix + boundary, 1)
        ic.endBatchEdit()
        lastFix = AutoFix(word, fix + boundary)
        lastAnalysis = null
        onHaptic()
        return true
    }

    private fun atSentenceStart(ic: android.view.inputmethod.InputConnection, word: String): Boolean {
        val before = ic.getTextBeforeCursor(word.length + 4, 0)?.toString().orEmpty().dropLast(word.length)
        val t = before.trimEnd(' ')
        return t.isEmpty() || t.last() in ".!?\n"
    }

    override fun onSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val glide = lastGlide
        ic.beginBatchEdit()
        if (glide != null && ic.getTextBeforeCursor(glide.length + 1, 0)?.toString() == "$glide ") {
            // Troca a palavra escrita por deslizar por uma das alternativas.
            ic.deleteSurroundingText(glide.length + 1, 0)
            ic.commitText("$word ", 1)
            lastGlide = word
            ic.endBatchEdit()
            onHaptic()
            return
        }
        val (nBefore, nAfter) = suggestSpan
        val typed = wordBeforeCursor(ic)
        val afterNow = ic.getTextAfterCursor(40, 0)?.toString().orEmpty().takeWhile { it.isLetter() }.length
        if (typed.isNotEmpty() || afterNow > 0) {
            val after = minOf(nAfter, afterNow)
            ic.deleteSurroundingText(if (nBefore > 0) typed.length else 0, after)
        }
        // Tocou no meio de uma palavra: troca sem acrescentar espaco no meio do texto.
        val tail = if (afterNow > 0 && nAfter > 0) "" else " "
        ic.commitText(word + tail, 1)
        ic.endBatchEdit()
        lastFix = null
        lastGlide = null
        state.suggestions = emptyList()
        state.suggestAccent = -1
        if (state.shift == ShiftMode.ONCE) state.shift = ShiftMode.OFF
        updateAutoCap()
        onHaptic()
    }

    // --- Digitacao por deslizar -----------------------------------------------

    override fun onGlide(keys: String, corners: String) {
        val d = dictionary ?: return
        val ic = currentInputConnection ?: return
        val found = d.glide(keys, corners, 3)
        if (found.isEmpty()) {
            state.message = getString(R.string.kb_glide_none)
            return
        }
        val cap = state.shift != ShiftMode.OFF
        val words = found.map { if (cap) it.word.replaceFirstChar { c -> c.uppercase() } else it.word }
        val best = words[0]
        val prev = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val lead = if (prev.isNotEmpty() && !prev[0].isWhitespace() && prev[0] !in "([{\"'") " " else ""
        ic.beginBatchEdit()
        ic.commitText("$lead$best ", 1)
        ic.endBatchEdit()
        if (state.shift == ShiftMode.ONCE) state.shift = ShiftMode.OFF
        lastFix = null
        lastGlide = best
        state.suggestions = words
        state.suggestAccent = 0
        updateAutoCap()
        onHaptic()
    }

    // --- Ditado por voz ---------------------------------------------------------

    private fun voiceTag(): String = when (state.config.accentLangs.firstOrNull()) {
        AccentLang.PT -> "pt-BR"
        AccentLang.ES -> "es-ES"
        AccentLang.FR -> "fr-FR"
        AccentLang.DE -> "de-DE"
        AccentLang.IT -> "it-IT"
        AccentLang.RO -> "ro-RO"
        AccentLang.EN -> "en-US"
        null -> appSettings.language.ifBlank { "pt-BR" }
    }

    override fun onVoice() {
        if (state.listening) {
            stopVoice(cancel = false)
            return
        }
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            pendingVoice = true
            val i = Intent(this, MicPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(i) }
            requestHideSelf(0)
            return
        }
        val v = voice ?: VoiceInputController(this, object : VoiceInputController.Callbacks {
            override fun onPartialTranscript(text: String) {
                state.voiceText = text
            }

            override fun onFinalTranscript(text: String) {
                // O texto ja foi entrando trecho a trecho (onChunk): aqui so termina a escuta.
                state.listening = false
                state.voiceText = ""
            }

            override fun onLivePartial(text: String) {
                voiceLive = text.trim()
                showVoiceLive()
            }

            override fun onChunk(text: String) {
                voiceLive = ""
                onVoiceChunk(text)
            }

            override fun onVoiceError(message: String) {
                state.listening = false
                state.voiceText = ""
                state.message = message
            }

            override fun onRecordingStarted() {
                state.listening = true
                voiceLive = ""
                voiceLead = run {
                    val prev = currentInputConnection?.getTextBeforeCursor(1, 0)?.toString().orEmpty()
                    if (prev.isNotEmpty() && !prev[0].isWhitespace()) " " else ""
                }
            }
        }).also { voice = it }
        if (!v.isAvailable()) {
            state.message = getString(R.string.kb_voice_unavailable)
            return
        }
        state.voiceText = ""
        v.start(voiceTag())
    }

    /** A pessoa usa IA? (chave da nuvem salva ou modelo do aparelho escolhido). Senao o ditado fica como veio. */
    private fun aiUsable(): Boolean =
        appSettings.aiProvider == com.odorizzioficial.tecladoia.domain.AiProvider.OFFLINE || appSettings.hasApiKey

    /** Tira uma primeira palavra repetida que o modelo as vezes devolve ("Oi oi, tudo bem"). */
    private fun dropEchoedFirstWord(raw: String, out: String): String {
        fun words(t: String) = t.trim().split(Regex("\\s+")).map { it.trim(',', '.', '!', '?', ';', ':').lowercase() }
        val r = words(raw)
        val o = words(out)
        if (o.size >= 2 && o[0].isNotEmpty() && o[0] == o[1] && !(r.size >= 2 && r[0] == r[1])) {
            return out.trim().replaceFirst(Regex("^\\S+\\s+"), "")
        }
        return out
    }

    /** Mostra no campo, ainda como rascunho, o que esta sendo falado agora (some e vira texto quando o trecho fecha). */
    private fun showVoiceLive() {
        if (voiceQueued > 0 || voiceLive.isEmpty()) return
        currentInputConnection?.setComposingText(voiceLead + voiceLive, 1)
    }

    /** Escreve um trecho ditado de verdade no campo (troca o rascunho) e segue com o espaco. */
    private fun commitVoice(text: String) {
        val ic = currentInputConnection ?: return
        ic.commitText("$voiceLead$text ", 1)
        voiceLead = ""
        updateAutoCap()
    }

    /**
     * Um trecho ditado fechou (pausa ou fim). Sem IA ele entra como foi dito. Com IA (nuvem ou aparelho)
     * o trecho aparece na hora, e na pausa e trocado pela versao corrigida, um de cada vez e em ordem.
     */
    private fun onVoiceChunk(raw: String) {
        if (!(state.aiAllowed && aiUsable())) {
            commitVoice(raw)
            return
        }
        voiceQueued++
        state.busyLabel = getString(R.string.kb_voice_polishing)
        state.busy = true
        voiceChunks.trySend(voiceGen to raw)
        if (voiceWorker?.isActive != true) {
            voiceWorker = scope.launch {
                for ((gen, text) in voiceChunks) {
                    if (gen == voiceGen) {
                        currentInputConnection?.setComposingText(voiceLead + text, 1)
                        val result = withTimeoutOrNull(15_000) {
                            runCatching { AppGraph.engine.polishTranscript(text) }.getOrNull()
                        }
                        if (gen == voiceGen) {
                            val polished = ((result as? AiResult.Success)?.value ?: "").trim()
                            commitVoice(dropEchoedFirstWord(text, polished).ifEmpty { text })
                        }
                    }
                    voiceQueued = (voiceQueued - 1).coerceAtLeast(0)
                    if (voiceQueued == 0) {
                        state.busy = false
                        showVoiceLive()
                    }
                }
            }
        }
    }

    private fun stopVoice(cancel: Boolean) {
        val v = voice ?: return
        if (cancel) v.cancel() else if (v.isListening) v.stop()
        if (cancel) {
            state.listening = false
            state.voiceText = ""
            // Descarta o que ainda esperava correcao e o rascunho na tela.
            voiceGen++
            if (voiceLive.isNotEmpty() || voiceQueued > 0) currentInputConnection?.setComposingText("", 1)
            voiceLive = ""
            if (voiceQueued > 0) state.busy = false
            voiceQueued = 0
        }
    }

    /** Chamado pela tela de permissao do microfone. */
    fun onMicPermissionResult(granted: Boolean) {
        if (granted && pendingVoice) {
            state.message = getString(R.string.kb_voice_granted)
        }
        pendingVoice = false
    }

    // --- Gestos ------------------------------------------------------------

    override fun onCursor(delta: Int) {
        if (delta == 0) return
        val key = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(delta).coerceAtMost(40)) { sendDownUpKeyEvents(key) }
        lastFix = null
        onHaptic()
        refreshSuggestions()
    }

    override fun onDeleteWord() {
        if (state.typing) {
            state.inputText = state.inputText.trimEnd().substringBeforeLast(' ', "").let { if (it.isEmpty()) "" else "$it " }
            return
        }
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        if (before.isEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            return
        }
        val trimmed = before.trimEnd()
        val spaces = before.length - trimmed.length
        val wordLen = trimmed.takeLastWhile { !it.isWhitespace() }.length
        ic.deleteSurroundingText((spaces + wordLen).coerceAtLeast(1), 0)
        lastFix = null
        updateAutoCap()
        refreshSuggestions()
    }

    // --- Barra de cima e atalhos --------------------------------------------

    override fun onStripItem(id: String) {
        when (id.substringBefore(':')) {
            "ai" -> AiAction.entries.firstOrNull { it.name == id.substringAfter(':') }?.let { onAi(it) }
            "tool" -> {
                openTool(id, this)
                if (state.panel != Panel.KEYS && state.panel != Panel.TOOLS) state.panelDirect = true
            }
            "custom" -> state.prompts.firstOrNull { it.id == id.substringAfter(':') }?.let { onCustom(it) }
        }
    }

    override fun onStripChanged(items: List<String>) {
        state.stripItems = items
        state.config = state.config.copy(stripStored = items)
        KeyboardPrefs.saveStrip(this, items)
    }

    /** Segurar uma ferramenta no menu fixa (ou tira) na barra de cima. */
    override fun onPinTool(id: String) {
        val now = state.stripItems
        if (id in now) {
            onStripChanged(now - id)
            state.message = getString(R.string.kb_strip_removed)
        } else {
            onStripChanged(now + id)
            state.message = getString(R.string.kb_strip_added)
        }
    }

    override fun onConfig(change: (KeyboardConfig) -> KeyboardConfig) {
        // Parte do que esta salvo (sem o limite do modo paisagem) para nao gravar medida reduzida.
        val next = change(KeyboardPrefs.load(this))
        KeyboardPrefs.saveGeometry(this, next)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        state.config = if (landscape) next.copy(keyHeightDp = minOf(next.keyHeightDp, 38)) else next
    }

    override fun onTyping(on: Boolean) {
        if (on) {
            state.typing = true
            state.shift = if (state.inputText.isEmpty()) ShiftMode.ONCE else ShiftMode.OFF
            state.layer = Layer.LETTERS
            return
        }
        state.typing = false
        state.shift = ShiftMode.OFF
        when (state.panel) {
            Panel.REMINDERS -> state.remNote = state.inputText
            Panel.WORLD_CLOCK -> state.clockQuery = state.inputText
            Panel.VIRUS -> {
                state.virusUrl = state.inputText.trim()
                if (state.virusUrl.isNotBlank()) com.odorizzioficial.tecladoia.data.VirusScan.scanUrl(this, state.virusUrl)
            }
            Panel.BUTTONS -> when (state.btnField) {
                0 -> state.btnName = state.inputText.trim()
                1 -> state.btnTrigger = com.odorizzioficial.tecladoia.keyboard.SnippetStore.cleanTrigger(state.inputText)
                else -> state.btnText = state.inputText
            }
            else -> Unit
        }
        state.inputText = ""
        updateAutoCap()
    }

    /** Abre o aplicativo direto na aba Teclado. */
    override fun onOpenApp() {
        val i = Intent(this, MainActivity::class.java)
            // CLEAR_TOP sem SINGLE_TOP recria a tela, entao ela abre direto na aba pedida.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_KEYBOARD)
        runCatching { startActivity(i) }
        requestHideSelf(0)
    }

    override fun onShift() {
        val now = System.currentTimeMillis()
        state.shift = when (state.shift) {
            ShiftMode.OFF -> ShiftMode.ONCE
            ShiftMode.ONCE -> if (now - lastShiftAt < 400) ShiftMode.LOCK else ShiftMode.OFF
            ShiftMode.LOCK -> ShiftMode.OFF
        }
        lastShiftAt = now
    }

    override fun onLayer(layer: Layer) {
        state.layer = layer
    }

    override fun onPanel(panel: Panel) {
        com.odorizzioficial.tecladoia.data.VirusScan.cancelReopen()
        state.panelDirect = false
        state.panel = panel
        state.tonePicker = false
        state.typing = false
        if (panel != Panel.WORLD_CLOCK) state.clockAdding = false
        if (panel != Panel.REMINDERS) state.reminderWriting = false
        if (panel != Panel.BUTTONS) state.btnWriting = false
        if (panel == Panel.KEYS) refreshSuggestions()
    }

    override fun onHaptic() {
        if (!state.config.haptics) return
        window?.window?.decorView?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** Toca num item do historico: texto e digitado; foto vai como imagem se o campo aceitar. */
    override fun onClip(item: ClipItem) {
        onClipDismiss()
        if (!item.isImage) {
            currentInputConnection?.commitText(item.value, 1)
            state.panel = Panel.KEYS
            return
        }
        val ic = currentInputConnection
        val info = currentInputEditorInfo
        val uri: Uri? = ClipStore.contentUri(this, item)
        val accepted = info != null && uri != null && ic != null &&
            EditorInfoCompat.getContentMimeTypes(info).any { ClipDescription.compareMimeTypes(item.mime, it) }
        if (accepted) {
            val desc = ClipDescription("image", arrayOf(item.mime))
            val content = InputContentInfoCompat(uri!!, desc, null)
            val flags = if (Build.VERSION.SDK_INT >= 25) InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION else 0
            if (InputConnectionCompat.commitContent(ic!!, info!!, content, flags, null)) {
                state.panel = Panel.KEYS
                return
            }
        }
        // O campo nao recebe imagem: a foto vai para a area de transferencia do sistema, e a pessoa cola.
        ClipStore.toSystemClip(this, item)
        state.panel = Panel.KEYS
        state.message = getString(R.string.kb_clip_image_copied)
    }

    override fun onInsert(text: String) {
        currentInputConnection?.commitText(text, 1)
        state.panel = Panel.KEYS
    }

    override fun onSwitchKeyboard() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    override fun onDismissMessage() {
        state.message = null
    }

    override fun onScreenshot() {
        val service = KeyboardOverlayService.instance
        if (service == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            state.panel = Panel.KEYS
            state.message = getString(R.string.kb_screenshot_no_service)
            return
        }
        // Recolhe o teclado para ele nao aparecer na imagem.
        requestHideSelf(0)
        scope.launch {
            delay(600)
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
    }

    // --- IA ---------------------------------------------------------------

    private class Target(val text: String, val selection: Boolean, val beforeLen: Int, val afterLen: Int)

    private fun readTarget(): Target? {
        val ic = currentInputConnection ?: return null
        val selected = ic.getSelectedText(0)?.toString()
        if (!selected.isNullOrBlank()) return Target(selected, true, 0, 0)
        val before = ic.getTextBeforeCursor(MAX_CHARS, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(MAX_CHARS, 0)?.toString().orEmpty()
        val all = before + after
        return if (all.isBlank()) null else Target(all, false, before.length, after.length)
    }

    private fun runAi(label: String, block: suspend (String) -> AiResult<String>) {
        if (state.busy || !state.aiAllowed) return
        val target = readTarget()
        if (target == null) {
            state.message = getString(R.string.kb_ai_no_text)
            return
        }
        state.busy = true
        state.busyLabel = label
        state.message = null
        state.tonePicker = false
        scope.launch {
            try {
                when (val r = block(target.text)) {
                    is AiResult.Success -> apply(target, r.value.trim())
                    is AiResult.Failure -> state.message = r.error.message(this@TecladoIaService)
                }
            } catch (t: Throwable) {
                state.message = t.javaClass.simpleName
            } finally {
                state.busy = false
            }
        }
    }

    private fun apply(target: Target, result: String) {
        val ic = currentInputConnection
        if (ic == null || result.isBlank()) {
            state.message = getString(R.string.err_empty_response)
            return
        }
        ic.beginBatchEdit()
        if (!target.selection) ic.deleteSurroundingText(target.beforeLen, target.afterLen)
        ic.commitText(result, 1)
        ic.endBatchEdit()
        undoOriginal = target.text
        undoResult = result
        state.canUndo = true
        onHaptic()
    }

    override fun onAi(action: AiAction) {
        if (action == AiAction.TONE) {
            state.tonePicker = !state.tonePicker
            return
        }
        val instruction = if (action == AiAction.REWRITE) DEFAULT_REWRITE else ""
        runAi(getString(action.labelRes)) { text ->
            AppGraph.engine.run(action = action, text = text, instruction = instruction)
        }
    }

    override fun onTone(tone: Tone) {
        runAi(getString(R.string.overlay_tone_label, getString(tone.labelRes))) { text ->
            AppGraph.engine.run(action = AiAction.TONE, text = text, tone = tone)
        }
    }

    override fun onCustom(prompt: CustomPrompt) {
        runAi(prompt.name) { text -> AppGraph.engine.runCustom(prompt, text) }
    }

    override fun onUndo() {
        val ic = currentInputConnection ?: return
        val original = undoOriginal ?: return
        val result = undoResult ?: return
        val before = ic.getTextBeforeCursor(result.length, 0)?.toString().orEmpty()
        if (before != result) {
            state.message = getString(R.string.overlay_undo_failed)
            state.canUndo = false
            return
        }
        ic.beginBatchEdit()
        ic.deleteSurroundingText(result.length, 0)
        ic.commitText(original, 1)
        ic.endBatchEdit()
        state.canUndo = false
    }

    companion object {
        /** Limite de caracteres lidos ao redor do cursor para a IA. */
        private const val MAX_CHARS = 20_000
        private const val MAX_INPUT = 200

        /** Instancia em uso, para a tela de permissao do microfone avisar o resultado. */
        @Volatile
        var instance: TecladoIaService? = null

        private const val DEFAULT_REWRITE =
            "Reescreva o texto com outra construção, mantendo o significado, " +
                "o idioma e um comprimento parecido com o original."

        /** O TecladoIA e o teclado em uso agora? A barra flutuante some nesse caso. */
        fun isSelected(context: Context): Boolean {
            val current = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD
            ).orEmpty()
            return current.startsWith(context.packageName + "/")
        }

        /** O TecladoIA esta ativado na lista de teclados do aparelho? */
        fun isEnabled(context: Context): Boolean {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            return imm.enabledInputMethodList.any { it.packageName == context.packageName }
        }
    }
}
