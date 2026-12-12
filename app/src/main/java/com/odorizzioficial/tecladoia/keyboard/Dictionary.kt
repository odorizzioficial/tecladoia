package com.odorizzioficial.tecladoia.keyboard

import android.content.Context
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min

/** Uma correcao candidata: a palavra e a distancia (0 = so faltavam acentos). */
/** Sugestao de correcao. [cost] e a distancia ponderada (teclas vizinhas custam menos); acento so = 0.1. */
class Fix(val word: String, val cost: Double, val score: Double = cost)

/** Um resultado de digitacao por deslizar. */
class GlideCandidate(val word: String, val score: Double)

/**
 * Dicionario embutido (30 mil palavras por idioma, em ordem de frequencia) usado para
 * sugestoes, correcao automatica e digitacao por deslizar. Funciona offline e nao
 * depende do corretor do Android.
 *
 * Listas de frequencia: rspeer/wordfreq (varias fontes, inclui hermitdave/FrequencyWords), licenca CC BY-SA 4.0.
 */
class Dictionary(context: Context) {

    private class Data(
        val key: String,
        val words: Array<String>,
        val plain: Array<String>,
        /** Menor = mais comum (ja considera a ordem dos idiomas escolhidos). */
        val rank: IntArray,
        val set: HashSet<String>,
        val byFirst: Array<IntArray>
    )

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("teclado_prefs", Context.MODE_PRIVATE)

    @Volatile
    private var data: Data? = null

    @Volatile
    private var user: Set<String> = prefs.getString(USER_KEY, "").orEmpty()
        .split(' ').filter { it.isNotBlank() }.toSet()

    val ready: Boolean get() = data != null

    /** Quantas palavras estao carregadas (para a tela de ajustes mostrar que o dicionario esta ativo). */
    val size: Int get() = data?.words?.size ?: 0

    /** Se algum arquivo de idioma nao abriu, o nome dele (ajuda a achar o problema). */
    @Volatile
    var problem: String? = null
        private set

    /** Carrega (ou recarrega) os idiomas. Chamar fora da thread principal. */
    @Synchronized
    fun load(langs: List<AccentLang>) {
        val use = langs.ifEmpty { listOf(AccentLang.PT, AccentLang.EN) }
        val key = use.joinToString(",") { it.code }
        if (data?.key == key) return
        val words = ArrayList<String>(use.size * 30_000)
        val ranks = ArrayList<Int>(use.size * 30_000)
        val seen = HashSet<String>()
        use.forEachIndexed { langIndex, lang ->
            val lines = runCatching {
                app.assets.open("dict/${lang.code}.txt").bufferedReader().use { it.readLines() }
            }.getOrElse {
                problem = "dict/${lang.code}.txt: ${it.javaClass.simpleName}"
                emptyList()
            }
            lines.forEachIndexed { r, w ->
                if (w.isNotBlank() && seen.add(w)) {
                    words.add(w)
                    ranks.add(r + langIndex * 4000)
                }
            }
        }
        // Variante sem acento muito mais rara que a acentuada (nao/não, voce/você) nao e palavra:
        // vale tambem entre idiomas (o ingles das legendas traz "nao").
        val allPlain = Array(words.size) { plain(words[it]) }
        val bestRank = HashMap<String, Int>()
        val bestWord = HashMap<String, String>()
        for (i in words.indices) {
            val cur = bestRank[allPlain[i]]
            if (cur == null || ranks[i] < cur) {
                bestRank[allPlain[i]] = ranks[i]
                bestWord[allPlain[i]] = words[i]
            }
        }
        val keep = ArrayList<Int>(words.size)
        for (i in words.indices) {
            val p = allPlain[i]
            val b = bestRank[p] ?: 0
            val stripped = words[i] == p && bestWord[p] != p && ranks[i] > 600 && ranks[i] > 40 * b
            if (!stripped) keep.add(i)
        }
        val wordsK = ArrayList<String>(keep.size)
        val ranksK = ArrayList<Int>(keep.size)
        for (i in keep) { wordsK.add(words[i]); ranksK.add(ranks[i]) }
        val arr = wordsK.toTypedArray()
        val plain = Array(arr.size) { allPlain[keep[it]] }
        val first = Array(26) { ArrayList<Int>() }
        for (i in arr.indices) {
            val c = plain[i].firstOrNull() ?: continue
            if (c in 'a'..'z') first[c - 'a'].add(i)
        }
        data = Data(
            key, arr, plain, ranksK.toIntArray(), HashSet(wordsK),
            Array(26) { first[it].toIntArray() }
        )
    }

    fun isWord(word: String): Boolean {
        val d = data ?: return true
        val w = word.lowercase()
        return d.set.contains(w) || user.contains(w)
    }

    /** Palavras do usuario: o que ele recusou corrigir nao e mais corrigido. */
    fun learn(word: String) {
        val w = word.lowercase()
        if (w.length < 2 || user.contains(w)) return
        val next = (listOf(w) + user).take(2000).toSet()
        user = next
        prefs.edit().putString(USER_KEY, next.joinToString(" ")).apply()
    }

    /**
     * Sugestoes enquanto a pessoa digita (como o Gboard): completa a palavra, mostra a mesma palavra
     * com acento (ola -> olá) e tolera erros de digitacao no comeco da palavra (aoar -> aparece).
     */
    fun complete(prefix: String, limit: Int): List<Fix> {
        val d = data ?: return emptyList()
        val typed = prefix.lowercase()
        val p = plain(typed)
        if (p.isEmpty()) return emptyList()
        val fuzzyOk = p.length >= 4
        class Hit(val i: Int, val cost: Double, val score: Double)
        val hits = ArrayList<Hit>()
        val a0 = DoubleArray(p.length + 4)
        val a1 = DoubleArray(p.length + 4)
        val a2 = DoubleArray(p.length + 4)
        for (i in d.words.indices) {
            val cand = d.plain[i]
            if (cand.length < p.length - 1) continue
            if (d.words[i] == typed) continue
            var cost: Double
            if (cand.startsWith(p)) {
                // Mesma palavra com outro acento custa quase nada; completar custa um pouco por letra.
                cost = if (cand.length == p.length) -1.0 else 0.04 * (cand.length - p.length)
            } else if (fuzzyOk && cand[0] == p[0]) {
                var best = 9.0
                for (len in (p.length - 1)..(p.length + 1)) {
                    if (len < 2 || len > cand.length) continue
                    val c = wedit(p, cand.substring(0, len), 1.0, a0, a1, a2)
                    if (c < best) best = c
                }
                if (best > 1.0) continue
                cost = best + 0.04 * maxOf(0, cand.length - p.length) + 0.2
            } else continue
            hits.add(Hit(i, cost, cost + ln(1.0 + d.rank[i]) / 4.0))
        }
        hits.sortBy { it.score }
        val seen = HashSet<String>()
        val out = ArrayList<Fix>(limit)
        for (h in hits) {
            if (!seen.add(d.plain[h.i])) continue
            out.add(Fix(d.words[h.i], h.cost, h.score))
            if (out.size >= limit) break
        }
        return out
    }

    /** Correcoes para uma palavra que nao existe: acentos que faltam e erros de 1 ou 2 letras. */
    fun fixes(word: String, limit: Int): List<Fix> {
        val d = data ?: return emptyList()
        val w = word.lowercase()
        val p = plain(w)
        if (p.length < 2) return emptyList()
        val maxCost = when {
            p.length <= 2 -> 0.0
            p.length == 3 -> 1.0
            p.length <= 5 -> 1.5
            p.length <= 7 -> 2.0
            else -> 2.5
        }
        val maxLen = Math.ceil(maxCost).toInt()
        class Hit(val i: Int, val cost: Double, val score: Double)
        val hits = ArrayList<Hit>()
        val prev2 = DoubleArray(p.length + maxLen + 2)
        val prev = DoubleArray(p.length + maxLen + 2)
        val cur = DoubleArray(p.length + maxLen + 2)
        for (i in d.words.indices) {
            val cand = d.plain[i]
            if (abs(cand.length - p.length) > maxLen) continue
            if (d.words[i] == w) continue
            var cost = if (cand == p) 0.1 else wedit(p, cand, maxCost, prev2, prev, cur)
            if (cost > maxCost) continue
            if (cost > 0.1 && cand[0] != p[0] && !near(cand[0], p[0])) cost += 0.3
            if (cost > maxCost) continue
            hits.add(Hit(i, cost, cost + ln(1.0 + d.rank[i]) / 4.0))
        }
        hits.sortBy { it.score }
        // Variantes que so mudam o acento: fica a mais comum (nada de "você", "vocé" e "voçê" juntas).
        val seen = HashSet<String>()
        val out = ArrayList<Fix>()
        for (h in hits) {
            if (!seen.add(d.plain[h.i])) continue
            out.add(Fix(d.words[h.i], h.cost, h.score))
            if (out.size >= limit) break
        }
        return out
    }

    /**
     * Digitacao por deslizar. [seq] sao as teclas por onde o dedo passou, na ordem;
     * [corners] as teclas onde o caminho mudou de direcao (a palavra deve ter essas letras).
     */
    fun glide(seq: String, corners: String, limit: Int): List<GlideCandidate> {
        val d = data ?: return emptyList()
        if (seq.isEmpty()) return emptyList()
        val first = seq.first()
        val last = seq.last()
        if (first !in 'a'..'z') return emptyList()
        val out = ArrayList<GlideCandidate>()
        for (i in d.byFirst[first - 'a']) {
            val w = d.plain[i]
            if (w.length < 2 || w.last() != last) continue
            if (w.any { it !in 'a'..'z' }) continue
            // Letras da palavra sem repeticao seguida: "ll" e passada uma vez so.
            val sb = StringBuilder()
            for (ch in w) if (sb.isEmpty() || sb.last() != ch) sb.append(ch)
            val lw = sb.toString()
            if (lw.length > seq.length) continue
            // Precisa ser subsequencia do caminho.
            var pos = 0
            var ok = true
            for (ch in lw) {
                val at = seq.indexOf(ch, pos)
                if (at < 0) { ok = false; break }
                pos = at + 1
            }
            if (!ok) continue
            var missing = 0
            for (ch in corners) if (lw.indexOf(ch) < 0) missing++
            val extra = seq.length - lw.length
            val score = -ln(d.rank[i] + 30.0) - 2.2 * missing - 0.18 * extra - (if (w.length <= 2) 1.0 else 0.0)
            out.add(GlideCandidate(d.words[i], score))
        }
        out.sortByDescending { it.score }
        return out.take(limit)
    }

    companion object {
        private val ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

        /** Letras vizinhas no teclado (errar uma pela outra custa menos). */
        private val NEIGH: Map<Char, String> = run {
            // Posicao real das teclas (cada fileira e deslocada um pouco, como no teclado).
            val offset = doubleArrayOf(0.0, 0.25, 0.75)
            val m = HashMap<Char, String>()
            for ((r, row) in ROWS.withIndex()) for ((c, ch) in row.withIndex()) {
                val x = c + offset[r]
                val sb = StringBuilder()
                for ((r2, row2) in ROWS.withIndex()) for ((c2, ch2) in row2.withIndex()) {
                    if (ch2 == ch) continue
                    val dx = abs((c2 + offset[r2]) - x)
                    val ok = if (r2 == r) dx <= 1.01 else abs(r2 - r) == 1 && dx < 1.0
                    if (ok) sb.append(ch2)
                }
                m[ch] = sb.toString()
            }
            m
        }

        fun near(a: Char, b: Char) = NEIGH[a]?.indexOf(b)?.let { it >= 0 } == true

        /** Edicao ponderada: troca por tecla vizinha 0.5, troca 1, inserir/apagar 1, letras trocadas 0.8. */
        private fun wedit(s: String, t: String, max: Double, r0: DoubleArray, r1: DoubleArray, r2: DoubleArray): Double {
            val n = s.length
            val m = t.length
            var pp = r0
            var p1 = r1
            var cc = r2
            for (j in 0..m) p1[j] = j.toDouble()
            for (i in 1..n) {
                cc[0] = i.toDouble()
                var rowMin = cc[0]
                for (j in 1..m) {
                    val sub = if (s[i - 1] == t[j - 1]) 0.0 else if (near(s[i - 1], t[j - 1])) 0.5 else 1.0
                    var v = minOf(p1[j - 1] + sub, p1[j] + 1.0, cc[j - 1] + 1.0)
                    if (i > 1 && j > 1 && s[i - 1] == t[j - 2] && s[i - 2] == t[j - 1]) {
                        v = minOf(v, pp[j - 2] + 0.8)
                    }
                    cc[j] = v
                    if (v < rowMin) rowMin = v
                }
                if (rowMin > max) return max + 1.0
                val tmp = pp
                pp = p1
                p1 = cc
                cc = tmp
            }
            return p1[m]
        }

        private const val USER_KEY = "user_words"
        private val MARKS = Regex("\\p{M}+")

        fun plain(s: String): String {
            val n = Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "")
            return n.replace("ß", "ss").replace("æ", "ae").replace("œ", "oe").replace("ø", "o")
                .replace("ł", "l").replace("đ", "d").replace("ı", "i")
        }

        /** Mantem a capitalizacao do que foi digitado (Voce -> Você, VOCE -> VOCÊ). */
        fun matchCase(original: String, fixed: String): String = when {
            original.length > 1 && original.all { it.isUpperCase() } -> fixed.uppercase()
            original.firstOrNull()?.isUpperCase() == true -> fixed.replaceFirstChar { it.uppercase() }
            else -> fixed
        }

        /** Distancia de edicao com troca de letras vizinhas (teh -> the conta 1). */
        private fun osa(s: String, t: String, max: Int, r0: IntArray, r1: IntArray, r2: IntArray): Int {
            val n = s.length
            val m = t.length
            if (abs(n - m) > max) return max + 1
            var prev2 = r0
            var prev = r1
            var cur = r2
            for (j in 0..m) prev[j] = j
            for (i in 1..n) {
                cur[0] = i
                var rowMin = cur[0]
                for (j in 1..m) {
                    val cost = if (s[i - 1] == t[j - 1]) 0 else 1
                    var v = min(min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost)
                    if (i > 1 && j > 1 && s[i - 1] == t[j - 2] && s[i - 2] == t[j - 1]) {
                        v = min(v, prev2[j - 2] + 1)
                    }
                    cur[j] = v
                    if (v < rowMin) rowMin = v
                }
                if (rowMin > max) return max + 1
                val tmp = prev2
                prev2 = prev
                prev = cur
                cur = tmp
            }
            return prev[m]
        }
    }
}
