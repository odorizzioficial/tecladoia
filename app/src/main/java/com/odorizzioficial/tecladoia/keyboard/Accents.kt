package com.odorizzioficial.tecladoia.keyboard

import androidx.annotation.StringRes
import com.odorizzioficial.tecladoia.R

/**
 * Idiomas de acentuacao do teclado. Separados do layout das teclas: o layout
 * (QWERTY, por exemplo) continua o mesmo e cada idioma so acrescenta as
 * variantes que aparecem ao segurar uma letra.
 */
enum class AccentLang(
    val code: String,
    @StringRes val labelRes: Int,
    /** Letra -> variantes, na ordem em que aparecem ao segurar a tecla. */
    val map: Map<Char, String>
) {
    PT(
        "pt", R.string.kb_lang_pt,
        mapOf(
            // Ordem do portugues do Brasil: primeiro o agudo, depois o til/circunflexo.
            'a' to "áãâàäåāª", 'e' to "éêèëē", 'i' to "íîìïī", 'o' to "óôõòöøōœº", 'u' to "úûùüū",
            'c' to "ç", 'n' to "ñ"
        )
    ),
    ES(
        "es", R.string.kb_lang_es,
        mapOf(
            'a' to "á", 'e' to "é", 'i' to "í", 'o' to "ó", 'u' to "úü",
            'n' to "ñ", '?' to "¿", '!' to "¡"
        )
    ),
    FR(
        "fr", R.string.kb_lang_fr,
        mapOf(
            'a' to "àâæ", 'e' to "éèêë", 'i' to "îï", 'o' to "ôœ", 'u' to "ùûü",
            'c' to "ç", 'y' to "ÿ"
        )
    ),
    DE(
        "de", R.string.kb_lang_de,
        mapOf('a' to "ä", 'o' to "ö", 'u' to "ü", 's' to "ß")
    ),
    IT(
        "it", R.string.kb_lang_it,
        mapOf('a' to "à", 'e' to "èé", 'i' to "ì", 'o' to "òó", 'u' to "ù")
    ),
    RO(
        "ro", R.string.kb_lang_ro,
        mapOf('a' to "ăâ", 'i' to "î", 's' to "ș", 't' to "ț")
    ),
    EN(
        "en", R.string.kb_lang_en,
        // Ingles quase nao usa acento; so as palavras de origem estrangeira.
        mapOf('e' to "é", 'a' to "á", 'n' to "ñ")
    );

    companion object {
        fun fromCode(code: String): AccentLang? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Monta a lista de variantes de uma tecla. A ordem final obedece a ordem dos
 * idiomas que a pessoa escolheu; o que se repete entre idiomas aparece uma vez.
 */
object AccentResolver {

    /** Variantes fixas, independentes de idioma: sempre ao alcance. */
    private val ALWAYS = mapOf(
        // Mesmos caracteres do Gboard ao segurar o ponto (em duas fileiras no popup).
        '.' to "&%+\"-:'@;/()#!,?",
        ',' to ";:'\"",
        '-' to "–—•",
        '$' to "€£¥¢",
        '!' to "¡",
        '?' to "¿",
        // Numeros: primeiro o simbolo do teclado de computador (1! 2@ 3# 4$ 5% 6¨ 7& 8* 9( 0)).
        '1' to "!¹½⅓¼⅛", '2' to "@²⅔", '3' to "#³¾⅜", '4' to "$⁴", '5' to "%⅝",
        '6' to "¨⁶", '7' to "&⅞", '8' to "*⁸", '9' to "(⁹", '0' to ")ⁿ∅°",
        '%' to "‰", '+' to "±", '=' to "≠≈", '*' to "†‡", '&' to "§",
        '"' to "“”„«»", '\'' to "‘’‚‹›"
    )

    fun variants(base: Char, langs: List<AccentLang>): List<String> {
        val lower = base.lowercaseChar()
        val out = LinkedHashSet<String>()
        for (lang in langs) {
            lang.map[lower]?.forEach { out.add(it.toString()) }
        }
        ALWAYS[base]?.forEach { out.add(it.toString()) }
        if (base.isUpperCase()) {
            return out.map { it.uppercase() }.filter { it != base.toString() }
        }
        return out.filter { it != base.toString() }
    }

    /** Idiomas do aparelho viram a escolha inicial: automatico, sem a pessoa configurar nada. */
    fun detectFromDevice(): List<AccentLang> {
        val found = mutableListOf<AccentLang>()
        val locales = android.content.res.Resources.getSystem().configuration.locales
        for (i in 0 until locales.size()) {
            val code = locales[i].language
            AccentLang.fromCode(code)?.let { if (it !in found) found.add(it) }
        }
        return found.ifEmpty { listOf(AccentLang.PT, AccentLang.EN) }
    }
}
