package com.odorizzioficial.tecladoia.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.odorizzioficial.tecladoia.domain.CustomPrompt
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup de tudo: ajustes do app e do teclado, botoes, layout das ferramentas, palavras aprendidas,
 * as funcoes (prompts) e as chaves de API (Gemini e VirusTotal). O arquivo guarda as chaves em
 * texto, entao a pessoa deve guardar com cuidado.
 */
object FullBackup {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val SHARED_FILES = listOf("teclado_prefs")

    class Parsed(val prompts: List<CustomPrompt>, val root: JSONObject?)

    private fun dumpShared(sp: SharedPreferences): JSONObject {
        val out = JSONObject()
        sp.all.forEach { (k, v) ->
            val o = JSONObject()
            when (v) {
                is Boolean -> o.put("t", "b").put("v", v)
                is Int -> o.put("t", "i").put("v", v)
                is Long -> o.put("t", "l").put("v", v)
                is Float -> o.put("t", "f").put("v", v.toDouble())
                is String -> o.put("t", "s").put("v", v)
                is Set<*> -> o.put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                else -> return@forEach
            }
            out.put(k, o)
        }
        return out
    }

    private fun restoreShared(sp: SharedPreferences, obj: JSONObject) {
        val e = sp.edit().clear()
        obj.keys().forEach { k ->
            val o = obj.optJSONObject(k) ?: return@forEach
            runCatching {
                when (o.getString("t")) {
                    "b" -> e.putBoolean(k, o.getBoolean("v"))
                    "i" -> e.putInt(k, o.getInt("v"))
                    "l" -> e.putLong(k, o.getLong("v"))
                    "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                    "s" -> e.putString(k, o.getString("v"))
                    "ss" -> {
                        val a = o.getJSONArray("v")
                        e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                    }
                }
            }
        }
        e.commit()
    }

    suspend fun export(context: Context, settings: SettingsRepository, prompts: List<CustomPrompt>): BackupResult {
        val app = context.applicationContext
        val root = JSONObject()
        root.put("app", "tecladoia")
        root.put("version", 2)
        root.put("prompts", JSONArray(json.encodeToString(prompts)))
        val shared = JSONObject()
        SHARED_FILES.forEach { shared.put(it, dumpShared(app.getSharedPreferences(it, Context.MODE_PRIVATE))) }
        root.put("shared", shared)
        root.put("settings", settings.dumpPrefs())
        val secrets = JSONObject()
        secrets.put("gemini", SecureKeyStore(app).readApiKey())
        secrets.put("virustotal", VirusScan.store(app).readApiKey())
        root.put("secrets", secrets)
        return PromptBackup.export(app, prompts, root.toString(2), "backup")
    }

    /** Aceita o backup novo (tudo) e o antigo (so as funcoes). */
    fun read(context: Context, uri: Uri): Parsed? = try {
        context.contentResolver.openInputStream(uri)?.use { s ->
            val text = s.bufferedReader(Charsets.UTF_8).readText().trim()
            if (text.startsWith("[")) {
                json.decodeFromString<List<CustomPrompt>>(text).takeIf { it.isNotEmpty() }?.let { Parsed(it, null) }
            } else {
                val root = JSONObject(text)
                val list = json.decodeFromString<List<CustomPrompt>>(root.optJSONArray("prompts")?.toString() ?: "[]")
                Parsed(list, root)
            }
        }
    } catch (e: Exception) {
        null
    }

    suspend fun apply(context: Context, settings: SettingsRepository, root: JSONObject) {
        val app = context.applicationContext
        root.optJSONObject("shared")?.let { shared ->
            SHARED_FILES.forEach { name ->
                shared.optJSONObject(name)?.let { restoreShared(app.getSharedPreferences(name, Context.MODE_PRIVATE), it) }
            }
        }
        root.optJSONObject("settings")?.let { settings.restorePrefs(it) }
        root.optJSONObject("secrets")?.let { sec ->
            sec.optString("gemini").takeIf { it.isNotBlank() }?.let { settings.saveApiKey(it) }
            sec.optString("virustotal").takeIf { it.isNotBlank() }?.let { VirusScan.store(app).saveApiKey(it) }
        }
    }
}
