package com.odorizzioficial.tecladoia.keyboard.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.odorizzioficial.tecladoia.domain.AiAction
import com.odorizzioficial.tecladoia.domain.CustomPrompt
import com.odorizzioficial.tecladoia.domain.Tone
import com.odorizzioficial.tecladoia.keyboard.KeyboardConfig

enum class ShiftMode { OFF, ONCE, LOCK }

enum class Layer { LETTERS, SYMBOLS_1, SYMBOLS_2 }

enum class Panel { KEYS, TOOLS, CALCULATOR, WORLD_CLOCK, TIMER, CALENDAR, REMINDERS, EMOJI, CLIPBOARD, ADJUST, BUTTONS, VIRUS, KEYCFG }

enum class EnterKind { ENTER, SEARCH, SEND, GO, DONE, NEXT }

/** Tudo o que a tela do teclado le. Vive no servico e muda por Compose State. */
class KbState {
    var config by mutableStateOf(KeyboardConfig())
    var shift by mutableStateOf(ShiftMode.OFF)
    var layer by mutableStateOf(Layer.LETTERS)
    var panel by mutableStateOf(Panel.KEYS)

    /** A ferramenta foi aberta por um atalho da barra: voltar leva direto ao teclado, nao ao menu. */
    var panelDirect by mutableStateOf(false)
    var enterKind by mutableStateOf(EnterKind.ENTER)

    /** Campo de senha, app de banco ou campo sem IA: a barra de IA some. */
    var aiAllowed by mutableStateOf(true)
    var prompts by mutableStateOf<List<CustomPrompt>>(emptyList())

    // Barra de IA
    var busy by mutableStateOf(false)
    var busyLabel by mutableStateOf("")
    var message by mutableStateOf<String?>(null)
    var canUndo by mutableStateOf(false)
    var tonePicker by mutableStateOf(false)

    /** Itens da barra de cima, ja resolvidos (padrao ou escolha da pessoa). */
    var stripItems by mutableStateOf<List<String>>(emptyList())

    /** Sugestoes de palavra enquanto digita. */
    var suggestions by mutableStateOf<List<String>>(emptyList())

    /** Qual sugestao esta em destaque (a que o espaco vai aplicar); -1 = nenhuma. */
    var suggestAccent by mutableStateOf(-1)

    /** O que acabou de ser copiado: aparece na barra para colar com um toque (como no Gboard). */
    var clipOffer by mutableStateOf<com.odorizzioficial.tecladoia.keyboard.ClipItem?>(null)

    /** Dicionario carregado: so entao a digitacao por deslizar fica ativa. */
    var dictReady by mutableStateOf(false)

    /** Ditado por voz em andamento e o texto reconhecido ate agora. */
    var listening by mutableStateOf(false)
    var voiceText by mutableStateOf("")

    /**
     * Digitando dentro de uma ferramenta (busca de cidade, nota do lembrete):
     * as teclas escrevem em [inputText] e nao no app.
     */
    var typing by mutableStateOf(false)
    var inputText by mutableStateOf("")

    /** Titulo mostrado na barra enquanto digita (id de string); 0 = nenhum. */
    var typingHint by mutableStateOf(0)

    // Estado das ferramentas que precisam sobreviver a "digitar" (as teclas ocupam o lugar do painel).
    var reminderWriting by mutableStateOf(false)
    var remNote by mutableStateOf("")
    var remDay by mutableStateOf(1)
    var remMonth by mutableStateOf(1)
    var remYear by mutableStateOf(2026)
    var remHour by mutableStateOf(9)
    var remMinute by mutableStateOf(0)

    /** Link a verificar no VirusTotal. */
    var virusUrl by mutableStateOf("")

    var clockAdding by mutableStateOf(false)
    var clockCountry by mutableStateOf<String?>(null)
    var clockQuery by mutableStateOf("")

    // Criador de botoes (texto pronto): rascunho do botao que esta sendo escrito.
    var btnWriting by mutableStateOf(false)
    var btnId by mutableStateOf("")
    var btnName by mutableStateOf("")
    var btnTrigger by mutableStateOf("")
    var btnText by mutableStateOf("")

    /** Campo em edicao pelo teclado: 0 nome, 1 atalho, 2 texto. */
    var btnField by mutableStateOf(0)
}

/** O que a tela pede ao servico. */
interface KbActions {
    fun onText(text: String)
    fun onBackspace()
    fun onEnter()
    fun onShift()
    fun onLayer(layer: Layer)
    fun onPanel(panel: Panel)
    fun onHaptic()
    fun onAi(action: AiAction)
    fun onTone(tone: Tone)
    fun onCustom(prompt: CustomPrompt)
    fun onUndo()
    fun onDismissMessage()
    fun onInsert(text: String)
    fun onScreenshot()
    fun onSwitchKeyboard()
    fun onCursor(delta: Int)
    fun onDeleteWord()
    fun onSuggestion(word: String)
    fun onStripItem(id: String)
    fun onStripChanged(items: List<String>)
    fun onPinTool(id: String)
    fun onClipDismiss()
    fun onTyping(on: Boolean)
    fun onOpenApp()
    fun onGlide(keys: String, corners: String)
    fun onVoice()
    fun onClip(item: com.odorizzioficial.tecladoia.keyboard.ClipItem)

    /** Muda tamanho/aparencia do layout atual pelo proprio teclado (salva e aplica na hora). */
    fun onConfig(change: (KeyboardConfig) -> KeyboardConfig)
}

/** Acoes vazias: usadas na previa dentro do app, onde nada deve escrever em campo algum. */
object NoopActions : KbActions {
    override fun onText(text: String) {}
    override fun onBackspace() {}
    override fun onEnter() {}
    override fun onShift() {}
    override fun onLayer(layer: Layer) {}
    override fun onPanel(panel: Panel) {}
    override fun onHaptic() {}
    override fun onAi(action: AiAction) {}
    override fun onTone(tone: Tone) {}
    override fun onCustom(prompt: CustomPrompt) {}
    override fun onUndo() {}
    override fun onDismissMessage() {}
    override fun onInsert(text: String) {}
    override fun onScreenshot() {}
    override fun onSwitchKeyboard() {}
    override fun onCursor(delta: Int) {}
    override fun onDeleteWord() {}
    override fun onSuggestion(word: String) {}
    override fun onStripItem(id: String) {}
    override fun onStripChanged(items: List<String>) {}
    override fun onPinTool(id: String) {}
    override fun onClipDismiss() {}
    override fun onTyping(on: Boolean) {}
    override fun onOpenApp() {}
    override fun onGlide(keys: String, corners: String) {}
    override fun onVoice() {}
    override fun onClip(item: com.odorizzioficial.tecladoia.keyboard.ClipItem) {}
    override fun onConfig(change: (KeyboardConfig) -> KeyboardConfig) {}
}
