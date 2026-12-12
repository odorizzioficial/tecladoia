package com.odorizzioficial.tecladoia.keyboard.tools

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.ClipItem
import com.odorizzioficial.tecladoia.keyboard.ClipStore
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Area de transferencia do teclado: textos, codigos e fotos copiados.
 * Tocar insere; o alfinete fixa (fixados ficam no topo e nao saem na limpeza automatica);
 * "Selecionar" (ou segurar um item) apaga um por um; "Limpar tudo" apaga de uma vez.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClipboardPanel(actions: KbActions) {
    val context = LocalContext.current
    val rev = ClipStore.rev
    val enabled = remember(rev) { ClipStore.enabled(context) }
    val items = remember(rev) { ClipStore.list(context) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { ClipStore.purge(context) }
    LaunchedEffect(confirmClear) {
        if (confirmClear) {
            delay(3500)
            confirmClear = false
        }
    }
    // Itens que sumiram (apagados) saem da selecao.
    LaunchedEffect(items) { selected = selected.filter { id -> items.any { it.id == id } }.toSet() }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().height(38.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selecting) {
                WeightButton(stringResource(R.string.kb_clip_cancel), fontSize = 13, onClick = {
                    actions.onHaptic(); selecting = false; selected = emptySet()
                })
                WeightButton(
                    stringResource(R.string.kb_clip_delete_n, selected.size), accent = selected.isNotEmpty(),
                    fontSize = 13, weight = 1.4f,
                    onClick = {
                        if (selected.isNotEmpty()) {
                            actions.onHaptic()
                            ClipStore.delete(context, selected)
                            selected = emptySet()
                            selecting = false
                        }
                    }
                )
            } else {
                WeightButton(stringResource(R.string.kb_clip_select), fontSize = 13, onClick = {
                    actions.onHaptic(); selecting = true
                })
                WeightButton(
                    stringResource(if (confirmClear) R.string.kb_clip_confirm else R.string.kb_clip_clear_all),
                    accent = confirmClear, fontSize = 13,
                    onClick = {
                        actions.onHaptic()
                        if (confirmClear) {
                            ClipStore.clear(context, keepPinned = true)
                            confirmClear = false
                        } else if (items.any { !it.pinned }) {
                            confirmClear = true
                        }
                    }
                )
            }
        }
        when {
            !enabled -> Empty(stringResource(R.string.kb_clip_off))
            items.isEmpty() -> Empty(stringResource(R.string.kb_clip_empty))
            else -> LazyVerticalGrid(
                state = panelGridState("clipboard"),
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    val isSel = item.id in selected
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .glassPane(
                                14f,
                                when {
                                    isSel -> ToolAccent.copy(alpha = 0.40f)
                                    item.pinned -> ToolAccent.copy(alpha = 0.16f)
                                    else -> Color.White.copy(alpha = 0.09f)
                                }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    actions.onHaptic()
                                    if (selecting) {
                                        selected = if (isSel) selected - item.id else selected + item.id
                                    } else actions.onClip(item)
                                },
                                onLongClick = {
                                    actions.onHaptic()
                                    selecting = true
                                    selected = selected + item.id
                                }
                            )
                    ) {
                        if (item.isImage) Thumb(item) else Text(
                            item.value.trim(), color = ToolText, fontSize = 12.sp, maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxSize().padding(start = 9.dp, end = 30.dp, top = 7.dp, bottom = 5.dp)
                        )
                        // Alfinete (ou marca de selecao) no canto.
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (item.isImage) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    actions.onHaptic()
                                    if (selecting) {
                                        selected = if (isSel) selected - item.id else selected + item.id
                                    } else ClipStore.togglePin(context, item.id)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selecting) {
                                Icon(
                                    if (isSel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    null, tint = if (isSel) ToolAccent else ToolText.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    stringResource(if (item.pinned) R.string.kb_clip_unpin else R.string.kb_clip_pin),
                                    tint = if (item.pinned) ToolAccent else ToolText.copy(alpha = 0.45f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Empty(text: String) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = ToolText.copy(alpha = 0.65f), fontSize = 13.sp)
    }
}

@Composable
private fun Thumb(item: ClipItem) {
    val context = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, item.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val f = ClipStore.imageFile(context, item).absolutePath
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 400 || bounds.outHeight / sample > 400) sample *= 2
                BitmapFactory.decodeFile(f, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    bmp?.let {
        Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}
