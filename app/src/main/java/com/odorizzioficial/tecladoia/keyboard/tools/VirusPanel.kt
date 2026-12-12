package com.odorizzioficial.tecladoia.keyboard.tools

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.data.VirusScan
import com.odorizzioficial.tecladoia.data.VtResult
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane
import com.odorizzioficial.tecladoia.ui.VirusPickActivity

private fun openUrl(context: Context, url: String, actions: KbActions) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Verificador de virus: links e arquivos pelo VirusTotal, com a lista dos antivirus, sem sair do teclado. */
@Composable
fun VirusPanel(state: KbState, actions: KbActions) {
    val context = LocalContext.current
    val hasKey = VirusScan.store(context).hasApiKey()
    val res = VirusScan.result

    Column(
        Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (!hasKey) {
            Text(
                stringResource(R.string.kb_virus_need_key), color = ToolText.copy(alpha = 0.85f),
                fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
            ToolButton(stringResource(R.string.kb_virus_config), Modifier.fillMaxWidth().height(42.dp), accent = true, fontSize = 15) {
                actions.onHaptic(); actions.onOpenApp()
            }
            ToolButton(stringResource(R.string.kb_virus_get_key), Modifier.fillMaxWidth().height(42.dp), fontSize = 15) {
                actions.onHaptic(); openUrl(context, VirusScan.KEY_URL, actions)
            }
            return@Column
        }

        Row(Modifier.fillMaxWidth().height(38.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolButton(stringResource(R.string.kb_virus_paste), Modifier.weight(1f).fillMaxSize(), fontSize = 13) {
                actions.onHaptic()
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty().trim()
                if (t.isNotEmpty()) { state.virusUrl = t; VirusScan.scanUrl(context, t) }
            }
            ToolButton(stringResource(R.string.kb_virus_type), Modifier.weight(1f).fillMaxSize(), fontSize = 13) {
                actions.onHaptic()
                state.inputText = ""
                state.typingHint = R.string.kb_virus_type_hint
                actions.onTyping(true)
            }
            ToolButton(stringResource(R.string.kb_virus_file), Modifier.weight(1f).fillMaxSize(), fontSize = 13) {
                actions.onHaptic()
                VirusScan.markReopen()
                VirusScan.clear()
                runCatching {
                    context.startActivity(Intent(context, VirusPickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            if (state.virusUrl.isNotBlank() || res !is VtResult.Idle) {
                // Apagar o link e o resultado para comecar outra verificacao.
                ToolButton("\u2715", Modifier.width(44.dp).fillMaxSize(), fontSize = 14) {
                    actions.onHaptic(); state.virusUrl = ""; VirusScan.clear()
                }
            }
        }
        if (state.virusUrl.isNotBlank() && res !is VtResult.Working) {
            Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.virusUrl, color = ToolText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                )
                ToolButton(stringResource(R.string.kb_virus_scan), Modifier.height(32.dp), accent = true, fontSize = 13) {
                    actions.onHaptic(); VirusScan.scanUrl(context, state.virusUrl)
                }
            }
        }

        if (VirusScan.subject.isNotBlank()) {
            Text(
                "\uD83D\uDCC4 " + VirusScan.subject, color = ToolText, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )
        }
        when (res) {
            is VtResult.Done -> {
                val color = when {
                    res.malicious > 0 -> Color(0xFFFF6B6B)
                    res.suspicious > 0 -> Color(0xFFFFC857)
                    else -> Color(0xFF5CE08A)
                }
                val text = when {
                    res.malicious > 0 -> stringResource(R.string.kb_virus_bad, res.malicious, res.total)
                    res.suspicious > 0 -> stringResource(R.string.kb_virus_warn, res.suspicious, res.total)
                    else -> stringResource(R.string.kb_virus_clean, res.total)
                }
                Row(
                    Modifier.fillMaxWidth().glassPane(12f, color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    ToolButton(stringResource(R.string.kb_virus_report), Modifier.height(30.dp), fontSize = 11) {
                        actions.onHaptic(); openUrl(context, res.link, actions)
                    }
                }
                // A lista dos antivirus: quem achou algo aparece primeiro, em vermelho.
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = panelListState("virus_list")) {
                    items(res.engines, key = { it.name }) { e ->
                        val bad = e.category == "malicious"
                        val warn = e.category == "suspicious"
                        val ok = e.category == "harmless" || e.category == "undetected"
                        val c = when {
                            bad -> Color(0xFFFF6B6B)
                            warn -> Color(0xFFFFC857)
                            ok -> Color(0xFF5CE08A)
                            else -> ToolText.copy(alpha = 0.45f)
                        }
                        val label = when {
                            bad || warn -> e.detail.ifBlank { e.category }
                            ok -> stringResource(R.string.kb_virus_undetected)
                            else -> stringResource(R.string.kb_virus_noanswer)
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (if (bad || warn) "! " else if (ok) "\u2713 " else "\u2022 ") + e.name,
                                color = ToolText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(label, color = c, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            else -> {
                val (text, color) = when (res) {
                    is VtResult.Working -> (
                        if (VirusScan.phase != 1 && VirusScan.progress >= 0.9f)
                            stringResource(R.string.kb_virus_queue, VirusScan.elapsedSec)
                        else stringResource(
                            if (VirusScan.phase == 1) R.string.kb_virus_sending else R.string.kb_virus_working,
                            (VirusScan.progress * 100).toInt()
                        )
                    ) to ToolText
                    is VtResult.Error -> stringResource(
                        when (res.kind) {
                            VtResult.Kind.NO_KEY, VtResult.Kind.BAD_KEY -> R.string.kb_virus_err_key
                            VtResult.Kind.LIMIT -> R.string.kb_virus_err_limit
                            VtResult.Kind.TOO_BIG -> R.string.kb_virus_err_big
                            VtResult.Kind.NET -> R.string.kb_virus_err_net
                            VtResult.Kind.SLOW -> R.string.kb_virus_err_slow
                            VtResult.Kind.OTHER -> R.string.kb_virus_err_other
                        }
                    ) to Color(0xFFFFC857)
                    else -> stringResource(R.string.kb_virus_idle) to ToolText.copy(alpha = 0.6f)
                }
                Box(
                    Modifier.fillMaxWidth().glassPane(14f, color.copy(alpha = 0.16f)).padding(12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text, color = color, fontSize = 14.sp)
                        if (res is VtResult.Error && res.detail.isNotBlank()) {
                            Text(res.detail, color = color.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                        if (res is VtResult.Working) {
                            if (VirusScan.phase != 1 && VirusScan.progress >= 0.9f) {
                                // Passou da estimativa: o VirusTotal esta na fila. Barra sem fim, para ninguem achar que travou.
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = ToolAccent,
                                    trackColor = Color.White.copy(alpha = 0.15f)
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { VirusScan.progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = ToolAccent,
                                    trackColor = Color.White.copy(alpha = 0.15f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
