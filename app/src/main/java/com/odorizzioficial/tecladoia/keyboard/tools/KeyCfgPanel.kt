package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.SnippetStore
import com.odorizzioficial.tecladoia.keyboard.StripIds
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.KeysArea
import com.odorizzioficial.tecladoia.keyboard.ui.NoopActions
import com.odorizzioficial.tecladoia.keyboard.ui.bottomRowTopDp

/** Cobre uma area e engole os toques: o que esta embaixo fica "bloqueado". */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val d = awaitFirstDown(requireUnconsumed = false)
        d.consume()
    }
}

/**
 * Personalizar tecla: mostra o teclado de verdade, mas so a ultima fileira fica ativa. As duas teclas ao lado
 * da barra de espaco (emoji e ponto) ficam destacadas; tocar numa delas abre a lista de atalhos para ela.
 */
@Composable
fun KeyCfgPanel(state: KbState, actions: KbActions) {
    val context = LocalContext.current
    val cfg = state.config
    var sel by remember { mutableIntStateOf(-1) }
    val snippets = remember { SnippetStore.load(context) }
    val current = if (sel == 0) cfg.emojiKey else cfg.periodKey

    val toolIds = StripIds.TOOLS.filter { it != "tool:KEYCFG" }
    val options = ArrayList<Pair<String, String>>()
    options.add("emoji" to stringResource(R.string.kb_emoji_title))
    options.add("char:." to ".")
    toolIds.forEach { id -> options.add(id to stringResource(toolLabelRes(id) ?: R.string.kb_tools)) }
    snippets.forEach { options.add("snip:${it.id}" to it.name) }

    val topH = bottomRowTopDp(cfg)
    val rowH = (cfg.keyHeightDp + cfg.rowGapDp).toFloat()
    val accent = ToolAccent

    Box(Modifier.fillMaxSize()) {
        KeysArea(state, NoopActions)

        // Parte de cima: bloqueada. Mostra a explicacao ou a lista de atalhos da tecla escolhida.
        Column(
            Modifier
                .fillMaxWidth()
                .height(topH.dp)
                .background(Color.Black.copy(alpha = 0.80f))
                .blockTouches()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (sel < 0) {
                Text(
                    stringResource(R.string.kb_keycfg_hint), color = ToolText.copy(alpha = 0.9f), fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
                Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolButton(stringResource(R.string.kb_keycfg_swap), Modifier.weight(1f).fillMaxSize(), fontSize = 12) {
                        actions.onHaptic()
                        actions.onConfig { it.copy(emojiKey = it.periodKey, periodKey = it.emojiKey) }
                    }
                    ToolButton(stringResource(R.string.kb_keycfg_reset), Modifier.weight(1f).fillMaxSize(), fontSize = 12) {
                        actions.onHaptic()
                        actions.onConfig { it.copy(emojiKey = "emoji", periodKey = "char:.") }
                    }
                    ToolButton(stringResource(R.string.kb_keycfg_switch_ime), Modifier.weight(1f).fillMaxSize(), fontSize = 12) {
                        actions.onHaptic(); actions.onSwitchKeyboard()
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (sel == 0) R.string.kb_keycfg_left else R.string.kb_keycfg_right),
                        color = ToolText, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                    ToolButton("\u2715", Modifier.height(28.dp), fontSize = 13) { actions.onHaptic(); sel = -1 }
                }
                LazyVerticalGrid(
                    state = panelGridState("keycfg"),
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(options, key = { it.first }) { (id, label) ->
                        ToolButton(label, Modifier.fillMaxWidth().height(38.dp), accent = id == current, fontSize = 12) {
                            actions.onHaptic()
                            actions.onConfig { if (sel == 0) it.copy(emojiKey = id) else it.copy(periodKey = id) }
                        }
                    }
                }
            }
        }

        // Ultima fileira: so as duas teclas ao lado do espaco ficam ativas.
        Row(
            Modifier
                .offset(y = topH.dp)
                .fillMaxWidth()
                .height(rowH.dp)
                .padding(horizontal = cfg.sidePadDp.dp)
        ) {
            val shape = RoundedCornerShape(12.dp)
            @Composable
            fun Blocked(weight: Float) {
                Box(Modifier.weight(weight).fillMaxHeight().background(Color.Black.copy(alpha = 0.55f)).blockTouches())
            }
            @Composable
            fun Slot(index: Int) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = (cfg.keyGapDp / 2f).dp, vertical = (cfg.rowGapDp / 2f).dp)
                        .clip(shape)
                        .background(if (sel == index) accent.copy(alpha = 0.30f) else Color.Transparent)
                        .border(if (sel == index) 2.dp else 1.dp, accent.copy(alpha = if (sel == index) 1f else 0.7f), shape)
                        .clickable { actions.onHaptic(); sel = index }
                )
            }
            Blocked(1.5f); Blocked(1f); Slot(0); Blocked(4f); Slot(1); Blocked(1.5f)
        }
        // Margem de baixo (abaixo da ultima fileira): tambem bloqueada.
        Box(
            Modifier
                .offset(y = (topH + rowH).dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = 0.55f))
                .blockTouches()
        )
    }
}
