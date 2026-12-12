package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.Snippet
import com.odorizzioficial.tecladoia.keyboard.SnippetStore
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane

/**
 * Criador de botoes: a pessoa guarda textos prontos (Pix, e-mail, endereco...).
 * Tocar no botao insere o texto; digitar o atalho (padrao ?nome) e dar espaco tambem.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ButtonsPanel(state: KbState, actions: KbActions) {
    val context = LocalContext.current
    var list by remember { mutableStateOf(SnippetStore.load(context)) }
    var error by remember { mutableStateOf(false) }

    if (!state.btnWriting) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolButton(
                stringResource(R.string.kb_btn_create), Modifier.fillMaxWidth().height(40.dp), accent = true, fontSize = 15,
                onClick = {
                    actions.onHaptic()
                    state.btnId = ""
                    state.btnName = ""
                    state.btnTrigger = ""
                    state.btnText = ""
                    error = false
                    state.btnWriting = true
                }
            )
            if (list.isEmpty()) {
                Text(
                    stringResource(R.string.kb_btn_none), color = ToolText.copy(alpha = 0.65f),
                    fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                Text(
                    stringResource(R.string.kb_btn_hold_edit), color = ToolText.copy(alpha = 0.5f),
                    fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp)
                )
                LazyVerticalGrid(
                    state = panelGridState("buttons"),
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(list, key = { it.id }) { s ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .glassPane(14f, Color.White.copy(alpha = 0.09f))
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { actions.onHaptic(); actions.onInsert(s.text) },
                                    onLongClick = {
                                        actions.onHaptic()
                                        state.btnId = s.id
                                        state.btnName = s.name
                                        state.btnTrigger = s.trigger
                                        state.btnText = s.text
                                        error = false
                                        state.btnWriting = true
                                    }
                                )
                                .padding(horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                s.name.ifBlank { s.trigger }, color = ToolText, fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                            )
                            if (s.trigger.isNotBlank()) {
                                Text(
                                    s.trigger, color = ToolText.copy(alpha = 0.55f), fontSize = 10.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // --- Criar / editar um botao ---
    val shortcutShown = state.btnTrigger.ifBlank { SnippetStore.defaultTrigger(state.btnName) }
    fun edit(field: Int, current: String, hint: Int) {
        actions.onHaptic()
        state.btnField = field
        state.inputText = current
        state.typingHint = hint
        actions.onTyping(true)
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToolButton(
            if (state.btnName.isBlank()) stringResource(R.string.kb_btn_name_hint)
            else stringResource(R.string.kb_btn_name) + ": " + state.btnName,
            Modifier.fillMaxWidth().height(36.dp), accent = state.btnName.isNotBlank(), fontSize = 13,
            onClick = { edit(0, state.btnName, R.string.kb_btn_name_hint) }
        )
        ToolButton(
            if (shortcutShown.isBlank()) stringResource(R.string.kb_btn_shortcut_hint)
            else stringResource(R.string.kb_btn_shortcut) + ": " + shortcutShown,
            Modifier.fillMaxWidth().height(36.dp), accent = state.btnTrigger.isNotBlank(), fontSize = 13,
            onClick = { edit(1, shortcutShown, R.string.kb_btn_shortcut_hint) }
        )
        ToolButton(
            if (state.btnText.isBlank()) stringResource(R.string.kb_btn_text_hint)
            else stringResource(R.string.kb_btn_text) + ": " + state.btnText.replace('\n', ' '),
            Modifier.fillMaxWidth().height(36.dp), accent = state.btnText.isNotBlank(), fontSize = 13,
            onClick = { edit(2, state.btnText, R.string.kb_btn_text_hint) }
        )
        if (error) {
            Text(
                stringResource(R.string.kb_btn_invalid), color = Color(0xFFFF8A80),
                fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
        Row(Modifier.fillMaxWidth().height(38.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeightButton(stringResource(R.string.common_cancel), fontSize = 13, onClick = { state.btnWriting = false })
            if (state.btnId.isNotEmpty()) {
                WeightButton(stringResource(R.string.kb_btn_delete), fontSize = 13, onClick = {
                    list = list.filter { it.id != state.btnId }
                    SnippetStore.save(context, list)
                    state.btnWriting = false
                })
            }
            WeightButton(
                stringResource(R.string.kb_btn_save), weight = 1.4f, accent = true, fontSize = 13,
                onClick = {
                    val name = state.btnName.trim()
                    val text = state.btnText
                    val trigger = SnippetStore.cleanTrigger(state.btnTrigger.ifBlank { SnippetStore.defaultTrigger(name) })
                    if (name.isEmpty() || text.isBlank()) {
                        error = true
                    } else {
                        val id = state.btnId.ifEmpty { System.currentTimeMillis().toString() }
                        val item = Snippet(id, name, trigger, text)
                        list = if (list.any { it.id == id }) list.map { if (it.id == id) item else it } else list + item
                        SnippetStore.save(context, list)
                        state.btnWriting = false
                    }
                }
            )
        }
    }
}
