package com.odorizzioficial.tecladoia.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.FormBody
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okio.source
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** O que um antivirus disse: [category] e malicious, suspicious, harmless, undetected ou outro (sem resposta). */
class VtEngine(val name: String, val category: String, val detail: String)

/** Resultado de uma verificacao no VirusTotal. */
sealed class VtResult {
    object Idle : VtResult()
    object Working : VtResult()
    class Done(val malicious: Int, val suspicious: Int, val total: Int, val link: String, val engines: List<VtEngine>) : VtResult()
    class Error(val kind: Kind, val detail: String = "") : VtResult()
    enum class Kind { NO_KEY, BAD_KEY, LIMIT, TOO_BIG, NET, SLOW, OTHER }
}

/**
 * Verifica links e arquivos pelo VirusTotal (API v3, plano gratis). A chave e da pessoa:
 * fica cifrada no aparelho e so e enviada ao proprio VirusTotal.
 */
object VirusScan {
    const val SIGNUP_URL = "https://www.virustotal.com/gui/join-us"
    const val KEY_URL = "https://www.virustotal.com/gui/my-apikey"
    private const val API = "https://www.virustotal.com/api/v3"
    private const val MAX_UPLOAD = 32L * 1024 * 1024
    private const val MAX_LARGE = 650L * 1024 * 1024

    var result by mutableStateOf<VtResult>(VtResult.Idle)

    /** O seletor de arquivos abriu outra tela: quando o teclado voltar, reabre o painel. */
    @Volatile
    var reopenUntil = 0L

    /** Ao abrir o seletor de arquivos, o teclado some; ao voltar (ate 3 min depois) reabre o painel. */
    fun markReopen() { reopenUntil = System.currentTimeMillis() + 180_000L }
    fun shouldReopen() = System.currentTimeMillis() < reopenUntil
    fun cancelReopen() { reopenUntil = 0L }

    /** Andamento da verificacao (0..1), so para a pessoa ver que nao travou. */
    var progress by mutableStateOf(0f)

    /** Segundos desde que a verificacao comecou. */
    var elapsedSec by mutableStateOf(0)

    /** Nome (e tamanho) do arquivo em verificacao. */
    var subject by mutableStateOf("")

    /** 0 = conferindo, 1 = enviando o arquivo, 2 = analisando. */
    var phase by mutableStateOf(0)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    fun store(context: Context) = SecureKeyStore(context.applicationContext, "_vt")

    fun scanUrl(context: Context, raw: String) {
        val key = store(context).readApiKey()
        if (key.isBlank()) { result = VtResult.Error(VtResult.Kind.NO_KEY); return }
        subject = ""
        phase = 2
        val url = raw.trim().let { if (it.contains("://")) it else "https://$it" }
        start { analyse(key, post("$API/urls", key, FormBody.Builder().add("url", url).build()),
            "https://www.virustotal.com/gui/url/" + sha256(url.toByteArray())) }
    }

    fun scanFile(context: Context, uri: Uri) {
        val app = context.applicationContext
        val key = store(app).readApiKey()
        if (key.isBlank()) { result = VtResult.Error(VtResult.Kind.NO_KEY); return }
        subject = ""
        start {
          try {
            var name = "arquivo"
            app.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (n >= 0) name = c.getString(n) ?: name
                }
            }
            subject = name
            phase = 0
            // O hash identifica o arquivo: se o VirusTotal ja conhece, nem precisa enviar.
            val md = MessageDigest.getInstance("SHA-256")
            var size = 0L
            app.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                    size += n
                }
            } ?: return@start VtResult.Error(VtResult.Kind.OTHER, "nao deu para ler o arquivo")
            subject = name + "  (" + formatSize(size) + ")"
            val hash = md.digest().joinToString("") { "%02x".format(it) }
            val link = "https://www.virustotal.com/gui/file/$hash"
            val known = get("$API/files/$hash", key)
            if (known.first == 200) {
                // Ja conhecido: pode estar no meio da analise, entao espera os resultados aparecerem.
                var r = known
                repeat(30) {
                    if (r.first != 200) return@start httpError(r.first, r.second)
                    val attrs = JSONObject(r.second).getJSONObject("data").getJSONObject("attributes")
                    parseStats(attrs.getJSONObject("last_analysis_stats"), attrs.optJSONObject("last_analysis_results"), link)
                        ?.let { return@start it }
                    delay(4000)
                    r = get("$API/files/$hash", key)
                }
                return@start VtResult.Error(VtResult.Kind.SLOW)
            } else if (known.first != 404) {
                return@start httpError(known.first, known.second)
            }
            if (size > MAX_LARGE) return@start VtResult.Error(VtResult.Kind.TOO_BIG)
            phase = 1
            // Ate 32 MB envia direto; acima disso o VirusTotal da um endereco proprio de envio (ate 650 MB).
            val target = if (size > MAX_UPLOAD) {
                val u = get("$API/files/upload_url", key)
                if (u.first != 200) return@start httpError(u.first, u.second)
                JSONObject(u.second).getString("data")
            } else "$API/files"
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", name, streamBody(app, uri, size))
                .build()
            val sent = post(target, key, body)
            phase = 2
            analyse(key, sent, link)
          } finally {
            runCatching { app.contentResolver.releasePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
          }
        }
    }

    private fun streamBody(app: Context, uri: Uri, size: Long) = object : okhttp3.RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength() = size
        override fun writeTo(sink: okio.BufferedSink) {
            app.contentResolver.openInputStream(uri)?.use { sink.writeAll(it.source()) }
        }
    }

    private fun formatSize(b: Long): String = when {
        b >= 1024 * 1024 -> "%.1f MB".format(b / 1048576.0)
        b >= 1024 -> "%d KB".format(b / 1024)
        else -> "$b B"
    }

    /** Testa a chave: pergunta ao VirusTotal quem ela e. Devolve o codigo HTTP (200 = funcionando) ou -1 sem conexao. */
    suspend fun testKey(key: String): Int = kotlinx.coroutines.withContext(Dispatchers.IO) {
        if (key.isBlank()) return@withContext 401
        try {
            get("$API/users/${key.trim()}", key.trim()).first
        } catch (e: java.io.IOException) {
            -1
        }
    }

    fun clear() {
        job?.cancel()
        subject = ""
        result = VtResult.Idle
    }

    private fun start(block: suspend () -> VtResult) {
        job?.cancel()
        result = VtResult.Working
        progress = 0f
        elapsedSec = 0
        job = scope.launch {
            val t0 = System.currentTimeMillis()
            val ticker = launch {
                while (true) {
                    delay(300)
                    progress += (0.95f - progress) * 0.05f
                    elapsedSec = ((System.currentTimeMillis() - t0) / 1000).toInt()
                }
            }
            val r = try {
                block()
            } catch (e: java.io.IOException) {
                VtResult.Error(VtResult.Kind.NET, e.javaClass.simpleName)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                VtResult.Error(VtResult.Kind.OTHER, t.javaClass.simpleName + (t.message?.let { ": " + it.take(80) } ?: ""))
            }
            ticker.cancel()
            progress = 1f
            delay(500)
            result = r
        }
    }

    /** Espera a analise terminar (o VirusTotal leva de segundos a um minuto). */
    private suspend fun analyse(key: String, submit: Pair<Int, String>, link: String): VtResult {
        if (submit.first != 200) return httpError(submit.first, submit.second)
        val id = JSONObject(submit.second).getJSONObject("data").getString("id")
        repeat(60) {
            delay(4000)
            val r = get("$API/analyses/$id", key)
            if (r.first != 200) return httpError(r.first, r.second)
            val attrs = JSONObject(r.second).getJSONObject("data").getJSONObject("attributes")
            if (attrs.optString("status") == "completed") {
                return parseStats(attrs.getJSONObject("stats"), attrs.optJSONObject("results"), link) ?: VtResult.Error(VtResult.Kind.OTHER)
            }
        }
        return VtResult.Error(VtResult.Kind.SLOW)
    }

    private fun parseStats(o: JSONObject, results: JSONObject?, link: String): VtResult.Done? {
        val mal = o.optInt("malicious")
        val sus = o.optInt("suspicious")
        val total = mal + sus + o.optInt("harmless") + o.optInt("undetected")
        // Arquivo ou link nunca analisado volta zerado.
        if (total == 0) return null
        val engines = ArrayList<VtEngine>()
        results?.keys()?.forEach { name ->
            val r = results.optJSONObject(name) ?: return@forEach
            engines.add(VtEngine(name, r.optString("category"), if (r.isNull("result")) "" else r.optString("result")))
        }
        fun rank(e: VtEngine) = when (e.category) { "malicious" -> 0; "suspicious" -> 1; "harmless", "undetected" -> 2; else -> 3 }
        engines.sortWith(compareBy<VtEngine>({ rank(it) }, { it.name.lowercase() }))
        return VtResult.Done(mal, sus, total, link, engines)
    }

    private fun httpError(code: Int, body: String = ""): VtResult.Error {
        val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message").orEmpty() }.getOrDefault("")
        return VtResult.Error(
            when (code) {
                401, 403 -> VtResult.Kind.BAD_KEY
                429 -> VtResult.Kind.LIMIT
                else -> VtResult.Kind.OTHER
            },
            "HTTP $code" + if (msg.isNotBlank()) ": $msg" else ""
        )
    }

    private fun get(url: String, key: String): Pair<Int, String> =
        http.newCall(Request.Builder().url(url).header("x-apikey", key).build()).execute().use { it.code to (it.body?.string().orEmpty()) }

    private fun post(url: String, key: String, body: okhttp3.RequestBody): Pair<Int, String> =
        http.newCall(Request.Builder().url(url).header("x-apikey", key).post(body).build()).execute()
            .use { it.code to (it.body?.string().orEmpty()) }

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
