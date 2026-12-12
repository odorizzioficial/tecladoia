package com.odorizzioficial.tecladoia.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Um item da area de transferencia: texto (ou codigo) ou imagem. */
data class ClipItem(
    val id: String,
    val isImage: Boolean,
    /** Texto copiado, ou o nome do arquivo da imagem. */
    val value: String,
    val mime: String,
    val time: Long,
    val pinned: Boolean
)

/** Opcoes de limpeza automatica, em horas. 0 = nunca apagar. */
object ClipTtl {
    val OPTIONS = listOf(0L, 1L, 24L, 24L * 7, 24L * 30)
    const val DEFAULT = 24L
}

/**
 * Historico da area de transferencia: textos e fotos copiados, guardados so neste aparelho
 * (arquivo JSON + imagens na pasta interna do app). Itens fixados nunca sao apagados sozinhos.
 */
object ClipStore {
    private const val DIR = "clipboard"
    private const val INDEX = "index.json"
    private const val KEY_ENABLED = "clip_enabled"
    private const val KEY_TTL = "clip_ttl_h"
    private const val MAX_IMAGE_BYTES = 12L * 1024 * 1024
    private const val MAX_TEXT = 100_000

    /** Sobe a cada mudanca; telas leem para se atualizar. */
    var rev by mutableIntStateOf(0)
        private set

    fun authority(context: Context) = "${context.packageName}.clipfiles"

    fun enabled(context: Context) = KeyboardPrefs.getBool(context, KEY_ENABLED, true)
    fun setEnabled(context: Context, on: Boolean) = KeyboardPrefs.putBool(context, KEY_ENABLED, on)

    /** Horas ate apagar sozinho; 0 = nunca. */
    fun ttlHours(context: Context): Long =
        KeyboardPrefs.getLong(context, KEY_TTL, ClipTtl.DEFAULT)

    fun setTtlHours(context: Context, hours: Long) {
        KeyboardPrefs.putLong(context, KEY_TTL, hours)
        purge(context)
    }

    private fun dir(context: Context): File =
        File(context.applicationContext.filesDir, DIR).also { it.mkdirs() }

    fun imageFile(context: Context, item: ClipItem): File = File(dir(context), item.value)

    @Synchronized
    private fun read(context: Context): MutableList<ClipItem> {
        val f = File(dir(context), INDEX)
        if (!f.exists()) return mutableListOf()
        return runCatching {
            val arr = JSONArray(f.readText())
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ClipItem(
                    o.getString("id"), o.optBoolean("img"), o.getString("v"),
                    o.optString("m", "text/plain"), o.optLong("t"), o.optBoolean("p")
                )
            }
        }.getOrDefault(mutableListOf())
    }

    @Synchronized
    private fun write(context: Context, items: List<ClipItem>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("img", it.isImage).put("v", it.value)
                    .put("m", it.mime).put("t", it.time).put("p", it.pinned)
            )
        }
        val f = File(dir(context), INDEX)
        val tmp = File(dir(context), "$INDEX.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(f)
        rev++
    }

    /** Fixados primeiro, depois do mais novo para o mais antigo. */
    fun list(context: Context): List<ClipItem> =
        read(context).sortedWith(compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.time })

    fun count(context: Context) = read(context).size

    /** Apaga o que passou do prazo (menos os fixados). */
    @Synchronized
    fun purge(context: Context) {
        val ttl = ttlHours(context)
        if (ttl <= 0L) return
        val limit = System.currentTimeMillis() - ttl * 3_600_000L
        val items = read(context)
        val old = items.filter { !it.pinned && it.time < limit }
        if (old.isEmpty()) return
        old.forEach { deleteFile(context, it) }
        write(context, items - old.toSet())
    }

    private fun deleteFile(context: Context, item: ClipItem) {
        if (item.isImage) runCatching { imageFile(context, item).delete() }
    }

    @Synchronized
    fun addText(context: Context, text: String) {
        val t = text.take(MAX_TEXT)
        if (t.isBlank()) return
        val items = read(context)
        // Copiar de novo o mesmo texto so sobe o item para o topo.
        val same = items.firstOrNull { !it.isImage && it.value == t }
        if (same != null) {
            items[items.indexOf(same)] = same.copy(time = System.currentTimeMillis())
        } else {
            items.add(ClipItem(newId(), false, t, "text/plain", System.currentTimeMillis(), false))
        }
        write(context, items)
        purge(context)
    }

    @Synchronized
    fun addImage(context: Context, uri: Uri, mime: String): Boolean {
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            else -> "jpg"
        }
        val id = newId()
        val name = "$id.$ext"
        val out = File(dir(context), name)
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_IMAGE_BYTES) error("grande demais")
                        o.write(buf, 0, n)
                    }
                }
                true
            } ?: false
        }.getOrDefault(false)
        if (!ok || out.length() == 0L) {
            out.delete()
            return false
        }
        val items = read(context)
        items.add(ClipItem(id, true, name, if (ext == "jpg") "image/jpeg" else "image/$ext", System.currentTimeMillis(), false))
        write(context, items)
        purge(context)
        return true
    }

    /** Guarda um print recem-tirado no historico e devolve o item (para oferecer na barra). */
    fun addScreenshot(context: Context, uri: Uri): ClipItem? {
        if (!enabled(context)) return null
        if (!addImage(context, uri, "image/png")) return null
        return read(context).filter { it.isImage }.maxByOrNull { it.time }
    }

    /** Le o que acabou de ser copiado e guarda. Chamado pelo servico do teclado. */
    fun capture(context: Context, cm: ClipboardManager) {
        if (!enabled(context)) return
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
        if (clip.itemCount == 0) return
        val desc = clip.description
        // Copias marcadas como sensiveis (senhas de gerenciadores) nao entram no historico.
        if (Build.VERSION.SDK_INT >= 33) {
            val sensitive = desc.extras?.getBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            if (sensitive) return
        } else if (desc.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true) {
            return
        }
        val item = clip.getItemAt(0)
        val uri = item.uri
        val imageMime = (0 until desc.mimeTypeCount).map { desc.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
        when {
            uri != null && imageMime != null -> addImage(context, uri, imageMime)
            else -> {
                val text = runCatching { item.coerceToText(context)?.toString() }.getOrNull()
                if (!text.isNullOrBlank()) addText(context, text)
            }
        }
    }

    @Synchronized
    fun togglePin(context: Context, id: String) {
        val items = read(context)
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return
        items[i] = items[i].copy(pinned = !items[i].pinned)
        write(context, items)
    }

    @Synchronized
    fun delete(context: Context, ids: Set<String>) {
        val items = read(context)
        val gone = items.filter { it.id in ids }
        gone.forEach { deleteFile(context, it) }
        write(context, items - gone.toSet())
    }

    /** Apaga tudo, ou so o que nao esta fixado. */
    @Synchronized
    fun clear(context: Context, keepPinned: Boolean) {
        val items = read(context)
        val gone = if (keepPinned) items.filter { !it.pinned } else items
        gone.forEach { deleteFile(context, it) }
        write(context, items - gone.toSet())
    }

    /** Uri de conteudo da imagem, para entregar ao app que esta recebendo. */
    fun contentUri(context: Context, item: ClipItem): Uri? = runCatching {
        FileProvider.getUriForFile(context, authority(context), imageFile(context, item))
    }.getOrNull()

    /** Coloca o item na area de transferencia do sistema. */
    fun toSystemClip(context: Context, item: ClipItem) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = if (item.isImage) {
            val uri = contentUri(context, item) ?: return
            ClipData.newUri(context.contentResolver, "image", uri)
        } else ClipData.newPlainText("text", item.value)
        cm.setPrimaryClip(clip)
    }

    private fun newId() = java.util.UUID.randomUUID().toString().take(12)
}
