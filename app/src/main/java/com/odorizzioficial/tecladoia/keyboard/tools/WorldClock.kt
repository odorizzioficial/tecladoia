package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.KbState
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane
import java.util.Locale
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val ZONES_KEY = "world_zones2"
private const val DEFAULT_ZONES = "America/Sao_Paulo,Europe/Bucharest,America/New_York"

private fun cityOf(zone: String) = zone.substringAfterLast('/').replace('_', ' ')

/** Pais com os fusos disponiveis nele. */
private class CountryZones(val code: String, val name: String, val zones: List<String>)

private fun buildCountries(): List<CountryZones> =
    Locale.getISOCountries().mapNotNull { code ->
        val ids = runCatching { android.icu.util.TimeZone.getAvailableIDs(code).toList() }.getOrDefault(emptyList())
            .filter { it.contains('/') && !it.startsWith("Etc/") }
            .distinct()
            .sorted()
        val name = Locale("", code).displayCountry
        if (ids.isEmpty() || name.isBlank()) null else CountryZones(code, name, ids)
    }.sortedBy { it.name.lowercase() }

private fun plain(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

@Composable
fun WorldClockPanel(state: KbState, actions: KbActions) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().height(36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeightButton(stringResource(R.string.kb_clock_tab_clocks), accent = tab == 0, fontSize = 14, onClick = { tab = 0 })
            WeightButton(stringResource(R.string.kb_clock_tab_alarms), accent = tab == 1, fontSize = 14, onClick = { tab = 1 })
        }
        Box(Modifier.fillMaxSize().padding(top = 6.dp)) {
            if (tab == 0) ClocksTab(state, actions) else AlarmsTab()
        }
    }
}

@Composable
private fun ClocksTab(state: KbState, actions: KbActions) {
    val context = LocalContext.current
    var zones by remember {
        mutableStateOf(
            KeyboardPrefs.getString(context, ZONES_KEY, DEFAULT_ZONES)
                .split(',').filter { it.isNotBlank() }
        )
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    fun persist(list: List<String>) {
        zones = list
        KeyboardPrefs.putString(context, ZONES_KEY, list.joinToString(","))
    }
    val fmt = remember { DateTimeFormatter.ofPattern("HH:mm:ss") }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM") }
    val local = ZoneId.systemDefault()

    if (state.clockAdding) {
        val countries = remember { buildCountries() }
        val country = countries.firstOrNull { it.code == state.clockCountry }
        fun finish() {
            state.clockAdding = false
            state.clockCountry = null
            state.clockQuery = ""
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().height(38.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolButton(
                    if (country == null) stringResource(R.string.common_cancel) else "‹  " + country.name,
                    Modifier.weight(1f).fillMaxSize(), fontSize = 14,
                    onClick = { if (country == null) finish() else state.clockCountry = null }
                )
                if (country == null) {
                    // Campo de busca: toque, digite e confirme com OK.
                    ToolButton(
                        if (state.clockQuery.isBlank()) stringResource(R.string.kb_clock_search) else "🔍 " + state.clockQuery,
                        Modifier.weight(1.4f).fillMaxSize(), accent = state.clockQuery.isNotBlank(), fontSize = 14,
                        onClick = {
                            state.inputText = state.clockQuery
                            state.typingHint = R.string.kb_clock_search
                            actions.onTyping(true)
                        }
                    )
                }
            }
            LazyColumn(Modifier.fillMaxSize(), state = panelListState("clock_pick" + (country?.name ?: "")), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (country == null) {
                    val q = plain(state.clockQuery.trim())
                    val list = countries.filter { q.isEmpty() || plain(it.name).contains(q) || plain(it.zones.joinToString(" ") { z -> cityOf(z) }).contains(q) }
                    items(list, key = { it.code }) { c ->
                        ToolButton(
                            c.name, Modifier.fillMaxWidth().height(38.dp), fontSize = 15,
                            onClick = {
                                if (c.zones.size == 1) {
                                    if (c.zones[0] !in zones) persist(zones + c.zones[0])
                                    finish()
                                } else {
                                    state.clockCountry = c.code
                                }
                            }
                        )
                    }
                } else {
                    items(country.zones, key = { it }) { z ->
                        ToolButton(
                            cityOf(z) + if (z in zones) "  ✓" else "", Modifier.fillMaxWidth().height(38.dp), fontSize = 15,
                            accent = z in zones,
                            onClick = {
                                if (z !in zones) persist(zones + z)
                                finish()
                            }
                        )
                    }
                }
            }
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize(), state = panelListState("clocks"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items(zones, key = { it }) { z ->
            val zone = runCatching { ZoneId.of(z) }.getOrDefault(local)
            val at = Instant.ofEpochMilli(now).atZone(zone)
            val diffH = (zone.rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds -
                local.rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds) / 3600.0
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .glassPane(12f, Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(cityOf(z), color = ToolText, fontSize = 15.sp)
                    val sign = if (diffH >= 0) "+" else ""
                    val shown = if (diffH == Math.rint(diffH)) diffH.toInt().toString() else diffH.toString()
                    Text(
                        "${at.format(dayFmt)}  ·  $sign${shown}h",
                        color = ToolText.copy(alpha = 0.6f), fontSize = 11.sp
                    )
                }
                Text(at.format(fmt), color = ToolText, fontSize = 20.sp)
                Icon(
                    Icons.Rounded.Close, null, tint = ToolText.copy(alpha = 0.6f),
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(18.dp)
                        .clickable { persist(zones - z) }
                )
            }
        }
        item {
            ToolButton(
                stringResource(R.string.kb_clock_add), Modifier.fillMaxWidth().height(38.dp),
                fontSize = 14, onClick = { state.clockQuery = ""; state.clockCountry = null; state.clockAdding = true }
            )
        }
    }
}

@Composable
private fun AlarmsTab() {
    val context = LocalContext.current
    var alarms by remember { mutableStateOf(Alarms.load(context)) }
    var hour by remember { mutableStateOf(7) }
    var minute by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolButton("−", Modifier.width(40.dp).fillMaxSize(), onClick = { hour = (hour + 23) % 24 })
            Text("%02d".format(hour), color = ToolText, fontSize = 26.sp)
            ToolButton("+", Modifier.width(40.dp).fillMaxSize(), onClick = { hour = (hour + 1) % 24 })
            Text(":", color = ToolText, fontSize = 26.sp)
            ToolButton("−", Modifier.width(40.dp).fillMaxSize(), onClick = { minute = (minute + 55) % 60 })
            Text("%02d".format(minute), color = ToolText, fontSize = 26.sp)
            ToolButton("+", Modifier.width(40.dp).fillMaxSize(), onClick = { minute = (minute + 5) % 60 })
            ToolButton(
                stringResource(R.string.kb_alarm_set), Modifier.weight(1f).fillMaxSize(),
                accent = true, fontSize = 14,
                onClick = { alarms = Alarms.add(context, hour, minute) }
            )
        }
        if (alarms.isEmpty()) {
            Text(
                stringResource(R.string.kb_alarm_none), color = ToolText.copy(alpha = 0.6f),
                fontSize = 13.sp, modifier = Modifier.padding(8.dp)
            )
        }
        LazyColumn(Modifier.fillMaxSize(), state = panelListState("alarms"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(alarms, key = { it.id }) { a ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .glassPane(12f, Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "%02d:%02d".format(a.hour, a.minute),
                        color = if (a.enabled) ToolText else ToolText.copy(alpha = 0.45f),
                        fontSize = 22.sp, modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = a.enabled,
                        onCheckedChange = { alarms = Alarms.setEnabled(context, a.id, it) }
                    )
                    Icon(
                        Icons.Rounded.Close, null, tint = ToolText.copy(alpha = 0.6f),
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .size(18.dp)
                            .clickable { alarms = Alarms.remove(context, a.id) }
                    )
                }
            }
        }
    }
}
