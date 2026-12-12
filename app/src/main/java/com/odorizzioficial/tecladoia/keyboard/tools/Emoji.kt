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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import com.odorizzioficial.tecladoia.keyboard.ui.Panel
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane

private class EmojiGroup(val icon: String, val list: List<String>)

private fun group(icon: String, all: String) = EmojiGroup(icon, all.trim().split(' ').filter { it.isNotBlank() })

private val GROUPS = listOf(
    group(
        "😀",
        "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😮‍💨 🤥 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 🤖"
    ),
    group(
        "👍",
        "👍 👎 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 🖐️ 🖖 👋 🤝 👏 🙌 👐 🤲 🙏 ✍️ 💅 💪 🦾 🧠 👀 👁️ 👅 👄 👶 🧒 👦 👧 🧑 👨 👩 🧓 👴 👵 🙋 🙆 🙅 🤷 🤦 💁 🙇"
    ),
    group(
        "❤️",
        "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ☮️ ✝️ ☪️ 🕉️ ✡️ 🔯 ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ ⭐ 🌟 ✨ ⚡ 🔥 💥 💫 💦 💤 🎉 🎊 🎈 🎁"
    ),
    group(
        "🐶",
        "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🐢 🐍 🦎 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🦈 🐊 🐘 🦒 🦓 🐎 🌵 🌲 🌳 🌴 🌱 🌿 🍀 🍁 🌺 🌻 🌹 🌷 🌼 🌸"
    ),
    group(
        "🍕",
        "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🥑 🥦 🥕 🌽 🌶️ 🥔 🍞 🥐 🧀 🥚 🍳 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥗 🍝 🍜 🍲 🍛 🍣 🍱 🍤 🍙 🍚 🍦 🍩 🍪 🎂 🍰 🍫 🍬 🍭 ☕ 🍵 🥤 🍺 🍷 🥂 🍸 🍹"
    ),
    group(
        "⚽",
        "⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥊 🥋 ⛳ 🎣 🎽 🛹 🎿 ⛷️ 🏂 🏋️ 🤸 🏊 🚴 🏆 🥇 🥈 🥉 🏅 🎮 🕹️ 🎲 🎯 🎳 🎸 🎹 🎺 🎻 🥁 🎤 🎧 🎬 🎨"
    ),
    group(
        "🚗",
        "🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚚 🚜 🏍️ 🚲 🛵 ✈️ 🛫 🛬 🚀 🛸 🚁 ⛵ 🚤 🚢 🚂 🚆 🚇 🏠 🏡 🏢 🏥 🏦 🏫 🏰 🗼 🗽 ⛪ 🌋 🏖️ 🏝️ 🏔️ ⛰️ 🌍 🌎 🌏 🌙 ☀️ ⛅ ☁️ 🌧️ ⛈️ ❄️ 🌈"
    ),
    group(
        "💡",
        "⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💾 📷 🎥 📞 ☎️ 📺 📻 ⏰ ⏳ 🔋 🔌 💡 🔦 🕯️ 💰 💳 💎 🔧 🔨 🛠️ 🔑 🔒 🔓 📦 📫 📝 📌 📎 ✂️ 📚 📖 📅 📆 🔔 🔍 🧲 🧰 ✅ ❌ ❗ ❓ ⚠️ 🚫 ♻️ ➕ ➖ ➗ ✖️ 💯"
    ),
    group(
        "🇧🇷",
        "🇧🇷 🇵🇹 🇺🇸 🇬🇧 🇪🇸 🇫🇷 🇩🇪 🇮🇹 🇷🇴 🇯🇵 🇰🇷 🇨🇳 🇮🇳 🇷🇺 🇲🇽 🇦🇷 🇨🇦 🇦🇺 🇨🇱 🇨🇴 🇺🇾 🇵🇪 🇳🇱 🇨🇭 🇸🇪 🇳🇴 🇹🇷 🇬🇷 🇪🇬 🇿🇦 🏳️ 🏴 🏁 🚩 🏳️‍🌈"
    )
)

private const val RECENT_KEY = "emoji_recent"

/** Painel de emojis (como o do Gboard): categorias em cima, grade embaixo e recentes. */
@Composable
fun EmojiPanel(actions: KbActions) {
    val context = LocalContext.current
    var recents by remember {
        mutableStateOf(KeyboardPrefs.getString(context, RECENT_KEY).split(' ').filter { it.isNotBlank() })
    }
    val scrolls = LocalPanelScrolls.current
    var tab by remember { mutableStateOf(scrolls.emojiTab ?: if (recents.isEmpty()) 1 else 0) }
    scrolls.emojiTab = tab
    val shown = if (tab == 0) recents else GROUPS[tab - 1].list

    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().height(38.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolButton("ABC", Modifier.width(52.dp).fillMaxSize(), fontSize = 13) {
                actions.onHaptic(); actions.onPanel(Panel.KEYS)
            }
            LazyRow(Modifier.weight(1f), state = panelListState("emoji_tabs"), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    TabCell("🕘", tab == 0) { tab = 0 }
                }
                items(GROUPS.size) { i ->
                    TabCell(GROUPS[i].icon, tab == i + 1) { tab = i + 1 }
                }
            }
            ToolButton("⌫", Modifier.width(52.dp).fillMaxSize(), fontSize = 18) {
                actions.onHaptic(); actions.onBackspace()
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.kb_emoji_no_recent), color = ToolText.copy(alpha = 0.6f),
                    fontSize = 13.sp, textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                state = panelGridState("emoji" + tab),
                columns = GridCells.Fixed(8),
                modifier = Modifier.fillMaxSize().padding(top = 2.dp)
            ) {
                items(shown) { e ->
                    Box(
                        Modifier
                            .height(40.dp)
                            .clickable {
                                actions.onHaptic()
                                actions.onText(e)
                                val next = (listOf(e) + recents.filter { it != e }).take(32)
                                recents = next
                                KeyboardPrefs.putString(context, RECENT_KEY, next.joinToString(" "))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(e, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabCell(icon: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .width(40.dp)
            .height(34.dp)
            .then(if (selected) Modifier.glassPane(10f, Color.White.copy(alpha = 0.18f)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(icon, fontSize = 18.sp)
    }
}
