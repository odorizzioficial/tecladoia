package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartButton
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Switch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.Panel
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

// ---------------------------------------------------------------- menu

private data class ToolEntry(val id: String, val labelRes: Int, val icon: ImageVector, val panel: Panel?)

/** Todas as ferramentas, na ordem do menu. O id e o mesmo usado na barra de cima ("tool:..."). */
private val TOOL_LIST = listOf(
    ToolEntry("tool:CALCULATOR", R.string.kb_tool_calculator, Icons.Rounded.Calculate, Panel.CALCULATOR),
    ToolEntry("tool:SCREENSHOT", R.string.kb_tool_screenshot, Icons.Rounded.CropFree, null),
    ToolEntry("tool:WORLD_CLOCK", R.string.kb_tool_world_clock, Icons.Rounded.Public, Panel.WORLD_CLOCK),
    ToolEntry("tool:TIMER", R.string.kb_tool_timer, Icons.Rounded.Timer, Panel.TIMER),
    ToolEntry("tool:CALENDAR", R.string.kb_tool_calendar, Icons.Rounded.CalendarMonth, Panel.CALENDAR),
    ToolEntry("tool:REMINDERS", R.string.kb_tool_reminders, Icons.Rounded.NotificationsActive, Panel.REMINDERS),
    ToolEntry("tool:CLIPBOARD", R.string.kb_tool_clipboard, Icons.Rounded.ContentPaste, Panel.CLIPBOARD),
    ToolEntry("tool:BUTTONS", R.string.kb_tool_buttons, Icons.Rounded.SmartButton, Panel.BUTTONS),
    ToolEntry("tool:VIRUS", R.string.kb_tool_virus, Icons.Rounded.Security, Panel.VIRUS),
    ToolEntry("tool:KEYCFG", R.string.kb_tool_keycfg, Icons.Rounded.Keyboard, Panel.KEYCFG),
    ToolEntry("tool:ADJUST", R.string.kb_tool_adjust, Icons.Rounded.Tune, Panel.ADJUST)
)

/** Icone e nome de uma ferramenta pelo id, para a barra de cima. */
fun toolIcon(id: String): ImageVector? = TOOL_LIST.firstOrNull { it.id == id }?.icon
fun toolLabelRes(id: String): Int? = TOOL_LIST.firstOrNull { it.id == id }?.labelRes

/** Executa uma ferramenta pelo id (usado pelo menu e pela barra de cima). */
fun openTool(id: String, actions: KbActions) {
    val t = TOOL_LIST.firstOrNull { it.id == id } ?: return
    if (t.panel != null) actions.onPanel(t.panel) else actions.onScreenshot()
}

/** Menu de ferramentas. Tocar abre; segurar fixa (ou solta) a ferramenta na barra de cima. */
/** Ordem e visibilidade das ferramentas no menu, do jeito que a pessoa deixou (guardado no aparelho). */
private object ToolsLayout {
    private const val KEY = "tools_layout"

    /** Todas as ferramentas na ordem salva; o booleano diz se aparece no menu. Novas entram no fim, visiveis. */
    fun loadAll(context: android.content.Context): List<Pair<ToolEntry, Boolean>> {
        val saved = KeyboardPrefs.getString(context, KEY).split(',').filter { it.isNotBlank() }
        val out = ArrayList<Pair<ToolEntry, Boolean>>()
        for (raw in saved) {
            val hidden = raw.startsWith("!")
            val id = raw.removePrefix("!")
            val t = TOOL_LIST.firstOrNull { it.id == id } ?: continue
            if (out.none { it.first.id == id }) out.add(t to !hidden)
        }
        TOOL_LIST.filter { t -> out.none { it.first.id == t.id } }.forEach { out.add(it to true) }
        return out
    }

    fun save(context: android.content.Context, list: List<Pair<ToolEntry, Boolean>>) {
        KeyboardPrefs.putString(context, KEY, list.joinToString(",") { (if (it.second) "" else "!") + it.first.id })
    }
}

/**
 * Menu de ferramentas. Tocar abre; segurar fixa na barra de cima.
 * "Personalizar" deixa esconder/mostrar cada ferramenta e mudar a ordem, com animacao.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToolsMenu(actions: KbActions, pinned: List<String>) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf(ToolsLayout.loadAll(context)) }
    val shown = if (editing) layout else layout.filter { it.second }

    fun commit(next: List<Pair<ToolEntry, Boolean>>) {
        layout = next
        ToolsLayout.save(context, next)
    }
    fun move(id: String, dir: Int) {
        val i = layout.indexOfFirst { it.first.id == id }
        val j = i + dir
        if (i < 0 || j !in layout.indices) return
        commit(layout.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t })
    }
    fun toggle(id: String) {
        // Sempre sobra pelo menos uma ferramenta visivel.
        val visible = layout.count { it.second }
        commit(layout.map {
            if (it.first.id == id && !(it.second && visible <= 1)) it.first to !it.second else it
        })
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (editing) stringResource(R.string.kb_tools_hint) else stringResource(R.string.kb_tools_pin_hint),
                color = ToolText.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 2,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            Box(
                Modifier
                    .height(30.dp)
                    .glassPane(15f, if (editing) ToolAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f))
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        actions.onHaptic()
                        editing = !editing
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(if (editing) R.string.kb_tools_done else R.string.kb_tools_edit),
                    color = ToolText, fontSize = 12.sp
                )
            }
        }
        LazyVerticalGrid(
            state = panelGridState("tools"),
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(shown, key = { it.first.id }) { (t, visible) ->
                val isPinned = t.id in pinned
                Column(
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .height(if (editing) 92.dp else 80.dp)
                        .graphicsLayer { alpha = if (visible) 1f else 0.45f }
                        .glassPane(
                            16f,
                            if (isPinned) ToolAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.09f)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                actions.onHaptic()
                                if (editing) toggle(t.id) else openTool(t.id, actions)
                            },
                            onLongClick = {
                                actions.onHaptic()
                                if (!editing) actions.onPinTool(t.id)
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(t.icon, null, tint = ToolText, modifier = Modifier.size(26.dp))
                    Text(
                        stringResource(t.labelRes), color = ToolText, fontSize = 12.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp, start = 4.dp, end = 4.dp),
                        maxLines = 2
                    )
                    if (editing) {
                        Row(
                            Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniIcon(Icons.Rounded.ChevronLeft, stringResource(R.string.kb_tools_move_left)) {
                                actions.onHaptic(); move(t.id, -1)
                            }
                            MiniIcon(
                                if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                stringResource(if (visible) R.string.kb_tools_hide else R.string.kb_tools_show)
                            ) { actions.onHaptic(); toggle(t.id) }
                            MiniIcon(Icons.Rounded.ChevronRight, stringResource(R.string.kb_tools_move_right)) {
                                actions.onHaptic(); move(t.id, 1)
                            }
                            MiniIcon(
                                Icons.Rounded.PushPin,
                                stringResource(if (isPinned) R.string.kb_tools_unpin else R.string.kb_tools_pin),
                                tint = if (isPinned) ToolAccent else ToolText
                            ) { actions.onHaptic(); actions.onPinTool(t.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniIcon(icon: ImageVector, desc: String, tint: Color = ToolText, onClick: () -> Unit) {
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(17.dp))
    }
}

// ---------------------------------------------------------------- timer

@Composable
fun TimerPanel() {
    val context = LocalContext.current
    var end by remember { mutableLongStateOf(Alarms.timerEnd(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var h by remember { mutableStateOf(0) }
    var m by remember { mutableStateOf(5) }
    var s by remember { mutableStateOf(0) }
    LaunchedEffect(end) {
        while (end > 0L) {
            now = System.currentTimeMillis()
            if (now >= end) {
                end = 0L
                break
            }
            delay(250)
        }
    }
    val running = end > now
    var soundOn by remember { mutableStateOf(Alarms.timerSoundOn(context)) }
    var vibrateOn by remember { mutableStateOf(Alarms.timerVibrateOn(context)) }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        if (running) {
            val left = ((end - now) / 1000).coerceAtLeast(0)
            Text(
                "%02d:%02d:%02d".format(left / 3600, (left % 3600) / 60, left % 60),
                color = ToolText, fontSize = 48.sp
            )
            ToolButton(
                stringResource(R.string.kb_timer_cancel), Modifier.fillMaxWidth().height(42.dp),
                onClick = { Alarms.cancelTimer(context); end = 0L }
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Stepper(h, "h", 99) { h = it }
                Stepper(m, "min", 59) { m = it }
                Stepper(s, "s", 59) { s = it }
            }
            ToolButton(
                stringResource(R.string.kb_timer_start), Modifier.fillMaxWidth().height(42.dp), accent = true,
                onClick = {
                    val total = h * 3600L + m * 60L + s
                    if (total > 0) {
                        Alarms.startTimer(context, total)
                        end = Alarms.timerEnd(context)
                        now = System.currentTimeMillis()
                    }
                }
            )
        }
        // Duas chaves: som e vibracao ao terminar. Desligadas por padrao.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.kb_timer_sound), color = ToolText, fontSize = 13.sp)
                Switch(
                    checked = soundOn, modifier = Modifier.padding(start = 6.dp),
                    onCheckedChange = {
                        soundOn = it
                        KeyboardPrefs.putBool(context, Alarms.PREF_TIMER_SOUND_ON, it)
                    }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.kb_timer_vibration), color = ToolText, fontSize = 13.sp)
                Switch(
                    checked = vibrateOn, modifier = Modifier.padding(start = 6.dp),
                    onCheckedChange = {
                        vibrateOn = it
                        KeyboardPrefs.putBool(context, Alarms.PREF_TIMER_VIBRATE_ON, it)
                    }
                )
            }
        }
    }
}

@Composable
private fun Stepper(value: Int, unit: String, max: Int, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ToolButton("+", Modifier.width(64.dp).height(30.dp), onClick = { onChange(if (value >= max) 0 else value + 1) })
        Text("%02d".format(value) + " " + unit, color = ToolText, fontSize = 22.sp)
        ToolButton("−", Modifier.width(64.dp).height(30.dp), onClick = { onChange(if (value <= 0) max else value - 1) })
    }
}

// ---------------------------------------------------------------- calendario

@Composable
fun CalendarPanel(actions: KbActions) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val locale = Locale.getDefault()
    val today = LocalDate.now()
    val first = locale.let { java.time.temporal.WeekFields.of(it).firstDayOfWeek }
    val shift = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    val cells = List(shift) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    val title = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        .replaceFirstChar { it.uppercase() }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolButton("‹", Modifier.width(44.dp).fillMaxSize(), onClick = { month = month.minusMonths(1) })
            Text(title, color = ToolText, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            ToolButton("›", Modifier.width(44.dp).fillMaxSize(), onClick = { month = month.plusMonths(1) })
        }
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val d = DayOfWeek.of(((first.value - 1 + i) % 7) + 1)
                Text(
                    d.getDisplayName(TextStyle.NARROW, locale), color = ToolText.copy(alpha = 0.6f),
                    fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
            }
        }
        val weeks = cells.chunked(7)
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .padding(1.dp)
                            .then(
                                when {
                                    day == null -> Modifier
                                    day == selected -> Modifier.glassPane(10f, Color(0xFF6EA8FF).copy(alpha = 0.5f))
                                    day == today -> Modifier.glassPane(10f, Color.White.copy(alpha = 0.16f))
                                    else -> Modifier
                                }
                            )
                            .then(if (day != null) Modifier.clickable { selected = day } else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) Text(day.dayOfMonth.toString(), color = ToolText, fontSize = 14.sp)
                    }
                }
            }
        }
        ToolButton(
            stringResource(R.string.kb_insert) + " · " + selected.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)),
            Modifier.fillMaxWidth().height(36.dp), accent = true, fontSize = 13,
            onClick = {
                actions.onInsert(selected.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)))
            }
        )
    }
}
