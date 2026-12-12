package com.odorizzioficial.tecladoia.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.odorizzioficial.tecladoia.keyboard.TecladoIaService
import com.odorizzioficial.tecladoia.service.KeyboardOverlayService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/** Estado real do Shizuku: so e READY com acesso confirmado. */
enum class ShizukuState {
    /** Nenhum gerenciador do Shizuku instalado. */
    NOT_INSTALLED,

    /** Instalado, mas o servico nao esta rodando (precisa ser iniciado no app Shizuku). */
    NOT_RUNNING,

    /** Rodando, mas o TecladoIA ainda nao foi autorizado. */
    PERMISSION_REQUIRED,

    /** Rodando e autorizado. */
    READY
}

private const val TAG = "ShizukuManager"
private const val PERMISSION_REQUEST_CODE = 4471

/** Gerenciadores conhecidos que implementam a API do Shizuku (oficial e forks). */
private val SHIZUKU_PACKAGES = listOf("moe.shizuku.privileged.api", "com.hamondev.shevery")
private val SHIZUKU_PATTERN = Regex("shizuku|shevery", RegexOption.IGNORE_CASE)

/**
 * Acesso opcional ao Shizuku. Serve para um unico fim: conceder de uma vez as permissoes do
 * app. Sem o Shizuku nada muda: cada permissao continua sendo pedida pela tela do Android.
 */
class ShizukuManager(private val context: Context) {

    private val _state = MutableStateFlow(ShizukuState.NOT_INSTALLED)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private var userService: IUserService? = null
    private var pendingBind: CompletableDeferred<IUserService?>? = null

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, ShizukuUserService::class.java.name)
    ).daemon(false).processNameSuffix("shell").debuggable(false).version(1)

    private val connection = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            userService = service?.let { IUserService.Stub.asInterface(it) }
            pendingBind?.complete(userService)
            pendingBind = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            pendingBind?.complete(null)
            pendingBind = null
        }
    }

    private val binderReceived = Shizuku.OnBinderReceivedListener { refresh() }
    private val binderDead = Shizuku.OnBinderDeadListener { userService = null; refresh() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    fun register() {
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        refresh()
    }

    fun unregister() {
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        Shizuku.removeRequestPermissionResultListener(permissionResult)
        runCatching { Shizuku.unbindUserService(userServiceArgs, connection, true) }
        userService = null
    }

    /** Pacote do gerenciador instalado (oficial ou fork), se houver. */
    fun installedManagerPackage(): String? {
        SHIZUKU_PACKAGES.forEach { pkg ->
            runCatching { context.packageManager.getPackageInfo(pkg, 0) }.onSuccess { return pkg }
        }
        return runCatching {
            context.packageManager.getInstalledApplications(0)
                .map { it.packageName }
                .firstOrNull { SHIZUKU_PATTERN.containsMatchIn(it) }
        }.getOrNull()
    }

    fun refresh() {
        val next = computeState()
        if (next == ShizukuState.READY && _state.value != ShizukuState.READY) userService = null
        _state.value = next
    }

    private fun computeState(): ShizukuState {
        val alive = try { Shizuku.pingBinder() } catch (t: Throwable) { false }
        if (!alive) return if (installedManagerPackage() != null) ShizukuState.NOT_RUNNING else ShizukuState.NOT_INSTALLED
        return try {
            if (Shizuku.isPreV11()) ShizukuState.PERMISSION_REQUIRED
            else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) ShizukuState.READY
            else ShizukuState.PERMISSION_REQUIRED
        } catch (t: Throwable) {
            ShizukuState.NOT_RUNNING
        }
    }

    /** Abre o pedido de autorizacao do proprio Shizuku (nada e concedido em silencio). */
    fun requestPermission() {
        if (!Shizuku.pingBinder()) { refresh(); return }
        try {
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Falha ao pedir autorizacao", t)
        }
        refresh()
    }

    private suspend fun ensureService(): IUserService? {
        userService?.let { return it }
        if (_state.value != ShizukuState.READY) return null
        val deferred = pendingBind ?: CompletableDeferred<IUserService?>().also {
            pendingBind = it
            try {
                Shizuku.bindUserService(userServiceArgs, connection)
            } catch (t: Throwable) {
                Log.w(TAG, "Falha ao vincular o servico", t)
                pendingBind = null
                it.complete(null)
            }
        }
        return withTimeoutOrNull(8_000) { deferred.await() }
    }

    /** Executa um comando com privilegio de shell. Null se o Shizuku nao estiver disponivel. */
    suspend fun exec(command: String): String? = withContext(Dispatchers.IO) {
        val service = ensureService() ?: return@withContext null
        try {
            service.execute(command)?.substringAfter('\n', "")
        } catch (t: Throwable) {
            Log.w(TAG, "Falha ao executar", t)
            userService = null
            null
        }
    }

    /**
     * Concede de uma vez o que o app normalmente pede em varias telas do Android: microfone,
     * notificacoes, instalar a atualizacao, bateria sem restricoes, o servico de acessibilidade
     * e a ativacao do teclado. E o mesmo que `adb shell` faria; a autorizacao do Shizuku em si
     * continua sendo feita pela pessoa.
     */
    suspend fun grantEverything(): Boolean {
        if (_state.value != ShizukuState.READY) return false
        val pkg = context.packageName
        val accessibility = ComponentName(pkg, KeyboardOverlayService::class.java.name).flattenToString()
        val ime = ComponentName(pkg, TecladoIaService::class.java.name).flattenToString()
        val current = exec("settings get secure enabled_accessibility_services")?.trim().orEmpty()
        val list = current.takeIf { it != "null" }.orEmpty().split(':').filter { it.isNotBlank() }
        val services = if (list.any { it.equals(accessibility, true) }) list else list + accessibility
        val commands = buildList {
            add("pm grant $pkg android.permission.RECORD_AUDIO")
            if (Build.VERSION.SDK_INT >= 33) add("pm grant $pkg android.permission.POST_NOTIFICATIONS")
            // Fotos e videos (o teclado oferece o print novo para colar).
            if (Build.VERSION.SDK_INT >= 33) add("pm grant $pkg android.permission.READ_MEDIA_IMAGES")
            else add("pm grant $pkg android.permission.READ_EXTERNAL_STORAGE")
            add("appops set $pkg REQUEST_INSTALL_PACKAGES allow")
            add("dumpsys deviceidle whitelist +$pkg")
            add("settings put secure enabled_accessibility_services '${services.joinToString(":")}'")
            add("settings put secure accessibility_enabled 1")
            add("ime enable $ime")
        }
        exec(commands.joinToString(" 2>/dev/null; ") + " 2>/dev/null") ?: return false
        return true
    }
}
