package com.odorizzioficial.tecladoia.domain

import androidx.annotation.StringRes
import com.odorizzioficial.tecladoia.R

/** Novidades de uma ou mais versoes, com textos localizados. */
data class ReleaseNotes(
    val version: String,
    @StringRes val dateRes: Int,
    @StringRes val highlights: List<Int>,
    /** Quando preenchido, o titulo diz "tudo o que mudou desde a versao X" em vez de uma versao so. */
    val sinceVersion: String? = null
)

/**
 * Novidades mostradas na primeira abertura depois de atualizar (logo apos as
 * permissoes). Ficam numa lista so, reunindo tudo desde a versao [SINCE]: quem
 * atualizou pula varias versoes e le tudo de uma vez, sem cartao por versao.
 */
object Changelog {

    /** Versao atual: comparada com a ultima vista para abrir as novidades. */
    const val CURRENT = "1.10.5"

    /** Primeira versao coberta pela lista de novidades. */
    const val SINCE = "1.2.1"

    val ALL = listOf(
        ReleaseNotes(
            version = CURRENT,
            dateRes = R.string.news_date_oct_2026,
            sinceVersion = SINCE,
            highlights = listOf(
                R.string.news_all_1,
                R.string.news_all_2,
                R.string.news_all_3,
                R.string.news_all_4,
                R.string.news_all_5,
                R.string.news_all_6,
                R.string.news_all_7,
                R.string.news_all_8,
                R.string.news_all_9,
                R.string.news_all_10,
                R.string.news_all_11,
                R.string.news_all_12,
                R.string.news_all_13,
                R.string.news_all_14,
                R.string.news_all_15,
                R.string.news_all_16,
                R.string.news_all_17,
                R.string.news_all_18,
                R.string.news_all_19,
                R.string.news_all_20,
                R.string.news_all_21,
                R.string.news_all_22,
                R.string.news_all_23,
                R.string.news_all_24,
                R.string.news_all_25,
                R.string.news_all_26,
                R.string.news_all_27,
                R.string.news_all_28,
                R.string.news_all_29,
                R.string.news_all_30,
                R.string.news_all_31,
                R.string.news_all_32,
                R.string.news_all_33,
                R.string.news_all_34,
                R.string.news_all_35,
                R.string.news_all_36,
                R.string.news_all_37,
                R.string.news_all_38,
                R.string.news_all_39,
                R.string.news_all_40,
                R.string.news_all_41,
                R.string.news_all_42,
                R.string.news_all_43,
                R.string.news_all_44,
                R.string.news_all_45,
                R.string.news_all_46
            )
        )
    )
}
