package com.odorizzioficial.tecladoia.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Botao criado pela pessoa: toque insere [text]; digitar [trigger] e dar espaco troca pelo texto. */
data class Snippet(val id: String, val name: String, val trigger: String, val text: String)

/** Guarda os botoes de texto pronto (Pix, e-mail, assinatura...) no aparelho. */
object SnippetStore {
    private const val KEY = "snippets_v1"

    fun load(context: Context): List<Snippet> = runCatching {
        val arr = JSONArray(KeyboardPrefs.getString(context, KEY, "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val text = o.optString("text")
            if (text.isEmpty()) return@mapNotNull null
            Snippet(o.optString("id", i.toString()), o.optString("name"), o.optString("trigger"), text)
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, list: List<Snippet>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("name", it.name).put("trigger", it.trigger).put("text", it.text)
            )
        }
        KeyboardPrefs.putString(context, KEY, arr.toString())
    }

    /** Atalho padrao: "?" + o nome sem acento nem espaco (Pix -> ?pix). */
    fun defaultTrigger(name: String): String {
        val plain = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
            .filter { it.isLetterOrDigit() && it.code < 128 }
            .take(14)
        return if (plain.isEmpty()) "" else "?$plain"
    }

    /** Atalho sem espacos; vazio se for curto demais para valer. */
    fun cleanTrigger(raw: String): String = raw.filter { !it.isWhitespace() }.take(24)
}
