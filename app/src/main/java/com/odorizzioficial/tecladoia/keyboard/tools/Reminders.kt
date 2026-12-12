package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Lembretes: a pessoa escreve a nota e escolhe dia, mes, ano e hora. Avisa com som e vibracao. */
@Composable
fun RemindersPanel(state: KbState, actions: KbActions) {
    val context = LocalContext.current
    var list by remember { mutableStateOf(Alarms.loadReminders(context)) }
    var error by remember { mutableStateOf(false) }

    if (!state.reminderWriting) {
        val fmt = remember {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(Locale.getDefault())
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolButton(
                stringResource(R.string.kb_reminder_new), Modifier.fillMaxWidth().height(40.dp), accent = true, fontSize = 15,
                onClick = {
                    val d = LocalDateTime.now().plusHours(1).withMinute(0)
                    state.remDay = d.dayOfMonth; state.remMonth = d.monthValue; state.remYear = d.year
                    state.remHour = d.hour; state.remMinute = 0
                    state.remNote = ""
                    error = false
                    state.reminderWriting = true
                }
            )
            if (list.isEmpty()) {
                Text(
                    stringResource(R.string.kb_reminder_none), color = ToolText.copy(alpha = 0.6f),
                    fontSize = 13.sp, modifier = Modifier.padding(8.dp)
                )
            }
            LazyColumn(Modifier.fillMaxSize(), state = panelListState("reminders"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(list, key = { it.id }) { r ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .glassPane(12f, Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(r.text, color = ToolText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                Instant.ofEpochMilli(r.at).atZone(ZoneId.systemDefault()).format(fmt),
                                color = ToolText.copy(alpha = 0.6f), fontSize = 11.sp
                            )
                        }
                        Icon(
                            Icons.Rounded.Close, null, tint = ToolText.copy(alpha = 0.6f),
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .size(18.dp)
                                .clickable { list = Alarms.removeReminder(context, r.id) }
                        )
                    }
                }
            }
        }
        return
    }

    // --- Escrever um lembrete ---
    val maxDay = YearMonth.of(state.remYear, state.remMonth).lengthOfMonth()
    val thisYear = LocalDateTime.now().year
    Column(
        Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToolButton(
            if (state.remNote.isBlank()) stringResource(R.string.kb_reminder_note_hint) else state.remNote,
            Modifier.fillMaxWidth().height(38.dp), accent = state.remNote.isNotBlank(), fontSize = 14,
            onClick = {
                state.inputText = state.remNote
                state.typingHint = R.string.kb_reminder_note_hint
                actions.onTyping(true)
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniStepper(stringResource(R.string.kb_reminder_day), "%02d".format(state.remDay), Modifier.weight(1f),
                { state.remDay = if (state.remDay <= 1) maxDay else state.remDay - 1 },
                { state.remDay = if (state.remDay >= maxDay) 1 else state.remDay + 1 })
            MiniStepper(stringResource(R.string.kb_reminder_month), "%02d".format(state.remMonth), Modifier.weight(1f),
                { state.remMonth = if (state.remMonth <= 1) 12 else state.remMonth - 1; state.remDay = minOf(state.remDay, YearMonth.of(state.remYear, state.remMonth).lengthOfMonth()) },
                { state.remMonth = if (state.remMonth >= 12) 1 else state.remMonth + 1; state.remDay = minOf(state.remDay, YearMonth.of(state.remYear, state.remMonth).lengthOfMonth()) })
            MiniStepper(stringResource(R.string.kb_reminder_year), state.remYear.toString(), Modifier.weight(1.3f),
                { state.remYear = maxOf(thisYear, state.remYear - 1) },
                { state.remYear = minOf(thisYear + 10, state.remYear + 1) })
            MiniStepper(stringResource(R.string.kb_reminder_hour), "%02d".format(state.remHour), Modifier.weight(1f),
                { state.remHour = (state.remHour + 23) % 24 },
                { state.remHour = (state.remHour + 1) % 24 })
            MiniStepper(stringResource(R.string.kb_reminder_minute), "%02d".format(state.remMinute), Modifier.weight(1f),
                { state.remMinute = (state.remMinute + 55) % 60 },
                { state.remMinute = (state.remMinute + 5) % 60 })
        }
        if (error) {
            Text(
                stringResource(R.string.kb_reminder_invalid), color = Color(0xFFFF8A80),
                fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
        Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeightButton(stringResource(R.string.common_cancel), fontSize = 14, onClick = { state.reminderWriting = false })
            WeightButton(
                stringResource(R.string.kb_reminder_save), weight = 1.4f, accent = true, fontSize = 14,
                onClick = {
                    val day = minOf(state.remDay, maxDay)
                    val at = runCatching {
                        LocalDateTime.of(state.remYear, state.remMonth, day, state.remHour, state.remMinute)
                            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.getOrNull()
                    if (at == null || at <= System.currentTimeMillis() || state.remNote.isBlank()) {
                        error = true
                    } else {
                        list = Alarms.addReminder(context, at, state.remNote)
                        state.reminderWriting = false
                    }
                }
            )
        }
    }
}

@Composable
private fun MiniStepper(label: String, value: String, modifier: Modifier, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = ToolText.copy(alpha = 0.6f), fontSize = 10.sp, maxLines = 1)
        ToolButton("+", Modifier.fillMaxWidth().height(28.dp), fontSize = 16, onClick = onPlus)
        Text(value, color = ToolText, fontSize = 18.sp)
        ToolButton("−", Modifier.fillMaxWidth().height(28.dp), fontSize = 16, onClick = onMinus)
    }
}
