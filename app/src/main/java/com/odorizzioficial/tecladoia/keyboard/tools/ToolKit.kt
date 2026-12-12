package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane

/** Cor do texto das ferramentas: segue o layout (clara nos escuros, escura no Gboard claro). */
internal val ToolText: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = com.odorizzioficial.tecladoia.keyboard.ui.LocalGlass.current.palette.text
internal val ToolAccent = Color(0xFF6EA8FF)

/** Botao de vidro usado dentro das ferramentas. */
@Composable
internal fun ToolButton(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    fontSize: Int = 18,
    onClick: () -> Unit
) {
    Box(
        modifier
            .glassPane(
                12f,
                if (accent) ToolAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.09f)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = ToolText, fontSize = fontSize.sp)
    }
}

/** Botao com peso dentro de uma Row. */
@Composable
internal fun RowScope.WeightButton(
    text: String,
    modifier: Modifier = Modifier,
    weight: Float = 1f,
    accent: Boolean = false,
    fontSize: Int = 18,
    onClick: () -> Unit
) {
    ToolButton(text, modifier.weight(weight).fillMaxSize(), accent, fontSize, onClick)
}


/** Guarda a rolagem de cada menu do teclado: ao voltar, a lista continua onde estava. */
class PanelScrolls {
    val grids = mutableMapOf<String, androidx.compose.foundation.lazy.grid.LazyGridState>()
    val lists = mutableMapOf<String, androidx.compose.foundation.lazy.LazyListState>()
    var emojiTab: Int? = null
}

val LocalPanelScrolls = androidx.compose.runtime.staticCompositionLocalOf { PanelScrolls() }

@Composable
fun panelGridState(key: String): androidx.compose.foundation.lazy.grid.LazyGridState =
    LocalPanelScrolls.current.let { it.grids.getOrPut(key) { androidx.compose.foundation.lazy.grid.LazyGridState() } }

@Composable
fun panelListState(key: String): androidx.compose.foundation.lazy.LazyListState =
    LocalPanelScrolls.current.let { it.lists.getOrPut(key) { androidx.compose.foundation.lazy.LazyListState() } }
