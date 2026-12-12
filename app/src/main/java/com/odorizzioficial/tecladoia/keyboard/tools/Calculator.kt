package com.odorizzioficial.tecladoia.keyboard.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import com.odorizzioficial.tecladoia.keyboard.ui.glassPane
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs
import com.odorizzioficial.tecladoia.keyboard.ui.KbActions
import java.math.BigDecimal
import java.math.MathContext

/**
 * Avaliador de expressoes, sem dependencias: + - × ÷ ^ ! % ( ), decimais, π e,
 * sin cos tan asin acos atan ln log abs √ ∛ e multiplicacao implicita (2π, 3(4+1)).
 * Parenteses abertos no fim sao fechados sozinhos. Retorna null quando a conta e invalida.
 */
object Calc {
    fun eval(input: String, deg: Boolean = false): Double? {
        val src = input.replace('×', '*').replace('÷', '/').replace('−', '-').replace(',', '.').replace(" ", "")
        if (src.isEmpty()) return null
        return runCatching {
            val p = Parser(src, deg)
            val v = p.parseExpr()
            if (p.pos != src.length) null else v
        }.getOrNull()?.takeIf { it.isFinite() }
    }

    fun format(v: Double): String {
        val x = if (Math.abs(v) < 1e-12) 0.0 else v
        if (x == Math.rint(x) && Math.abs(x) < 1e15) return x.toLong().toString()
        val bd = BigDecimal(x).round(MathContext(12)).stripTrailingZeros()
        return if (Math.abs(x) >= 1e15 || Math.abs(x) < 1e-6) bd.toString() else bd.toPlainString()
    }

    private class Parser(val s: String, val deg: Boolean) {
        var pos = 0

        private fun clean(v: Double) = if (Math.abs(v) < 1e-12) 0.0 else v
        private fun rad(x: Double) = if (deg) Math.toRadians(x) else x
        private fun angle(r: Double) = if (deg) Math.toDegrees(r) else r

        fun parseExpr(): Double {
            var v = parseTerm()
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]
                val r = parseTerm()
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        private fun startsImplicit(): Boolean {
            if (pos >= s.length) return false
            val c = s[pos]
            return c == '(' || c == 'π' || c == '√' || c == '∛' || c in 'a'..'z' || c.isDigit() || c == '.'
        }

        fun parseTerm(): Double {
            var v = parseUnary()
            while (pos < s.length) {
                val c = s[pos]
                v = when {
                    c == '*' -> { pos++; v * parseUnary() }
                    c == '/' -> { pos++; v / parseUnary() }
                    startsImplicit() -> v * parseUnary()
                    else -> return v
                }
            }
            return v
        }

        fun parseUnary(): Double {
            if (pos < s.length && s[pos] == '-') {
                pos++
                return -parseUnary()
            }
            if (pos < s.length && s[pos] == '+') {
                pos++
                return parseUnary()
            }
            return parsePower()
        }

        fun parsePower(): Double {
            val base = parsePostfix()
            if (pos < s.length && s[pos] == '^') {
                pos++
                return Math.pow(base, parseUnary())
            }
            return base
        }

        fun parsePostfix(): Double {
            var v = parseAtom()
            while (pos < s.length) {
                when (s[pos]) {
                    '%' -> { pos++; v /= 100.0 }
                    '!' -> { pos++; v = factorial(v) }
                    else -> return v
                }
            }
            return v
        }

        private fun factorial(x: Double): Double {
            if (x < 0 || x != Math.rint(x) || x > 170) return Double.NaN
            var r = 1.0
            for (i in 2..x.toInt()) r *= i
            return r
        }

        /** Argumento de funcao: (expr) com o parentese opcional no fim, ou um valor solto (√9). */
        private fun funcArg(): Double {
            if (pos < s.length && s[pos] == '(') {
                pos++
                val v = parseExpr()
                if (pos < s.length) {
                    if (s[pos] != ')') throw IllegalArgumentException()
                    pos++
                }
                return v
            }
            return parseUnary()
        }

        fun parseAtom(): Double {
            if (pos >= s.length) throw IllegalArgumentException()
            val c = s[pos]
            if (c == '(') {
                pos++
                val v = parseExpr()
                if (pos < s.length) {
                    if (s[pos] != ')') throw IllegalArgumentException()
                    pos++
                }
                return v
            }
            if (c == 'π') { pos++; return Math.PI }
            if (c == '√') { pos++; return Math.sqrt(funcArg()) }
            if (c == '∛') { pos++; return Math.cbrt(funcArg()) }
            if (c in 'a'..'z') {
                val start = pos
                while (pos < s.length && s[pos] in 'a'..'z') pos++
                val name = s.substring(start, pos)
                // "e" sozinho e a constante; seguido de ^ continua sendo a constante (e^x).
                if (name == "e") return Math.E
                if (name == "pi") return Math.PI
                val x = funcArg()
                return when (name) {
                    "sin" -> clean(Math.sin(rad(x)))
                    "cos" -> clean(Math.cos(rad(x)))
                    "tan" -> {
                        if (deg) {
                            val m = ((x % 180.0) + 180.0) % 180.0
                            if (Math.abs(m - 90.0) < 1e-9) Double.NaN else clean(Math.tan(rad(x)))
                        } else clean(Math.tan(x))
                    }
                    "asin" -> if (Math.abs(x) > 1) Double.NaN else clean(angle(Math.asin(x)))
                    "acos" -> if (Math.abs(x) > 1) Double.NaN else clean(angle(Math.acos(x)))
                    "atan" -> clean(angle(Math.atan(x)))
                    "ln" -> Math.log(x)
                    "log" -> Math.log10(x)
                    "abs" -> Math.abs(x)
                    "sqrt" -> Math.sqrt(x)
                    "cbrt" -> Math.cbrt(x)
                    else -> throw IllegalArgumentException()
                }
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException()
            return s.substring(start, pos).toDouble()
        }
    }
}

/** Uma tecla: rotulo, o que entra na conta e se e destaque. */
private class K(val label: String, val ins: String = label, val accent: Boolean = false)

private val OPS = setOf("÷", "×", "−", "+")

private val TOKENS = listOf(
    "asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "ln(", "log(", "abs(", "√(", "∛(", "e^(", "10^("
)

/** Entradas que, logo depois de "=", comecam uma conta nova (as outras continuam o resultado). */
private fun restarts(t: String): Boolean {
    val c = t.first()
    return c.isLetterOrDigit() || c in "π.√∛("
}

@Composable
fun CalculatorPanel(actions: KbActions, scientific: Boolean = false) {
    val context = LocalContext.current
    // Liga/desliga a calculadora cientifica aqui mesmo; a escolha fica salva e vale nos ajustes tambem.
    var sci by remember { mutableStateOf(KeyboardPrefs.getBool(context, "sci_calc", scientific)) }
    var expr by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var justEval by remember { mutableStateOf(false) }
    var second by remember { mutableStateOf(false) }
    var deg by remember { mutableStateOf(KeyboardPrefs.getBool(context, "calc_deg", false)) }

    fun refresh() {
        val v = Calc.eval(expr, deg)
        result = v?.let { Calc.format(it) }?.takeIf { it != expr }
    }

    fun press(k: K) {
        actions.onHaptic()
        failed = false
        when (k.ins) {
            "C" -> { expr = ""; result = null; justEval = false }
            "⌫" -> {
                val t = TOKENS.firstOrNull { expr.endsWith(it) }
                expr = if (t != null) expr.dropLast(t.length) else expr.dropLast(1)
                justEval = false
                refresh()
            }
            "=" -> {
                val v = Calc.eval(expr, deg)
                if (v == null) {
                    if (expr.isNotEmpty()) failed = true
                } else {
                    val f = Calc.format(v)
                    expr = f
                    result = null
                    justEval = true
                }
            }
            "2nd" -> second = !second
            "DEG" -> {
                deg = !deg
                KeyboardPrefs.putBool(context, "calc_deg", deg)
                refresh()
            }
            else -> {
                if (justEval && restarts(k.ins)) expr = ""
                justEval = false
                expr += k.ins
                refresh()
            }
        }
    }

    val std = listOf(
        listOf(K("C", accent = false), K("("), K(")"), K("÷")),
        listOf(K("7"), K("8"), K("9"), K("×")),
        listOf(K("4"), K("5"), K("6"), K("−")),
        listOf(K("1"), K("2"), K("3"), K("+")),
        listOf(K("0"), K("."), K("%"), K("="))
    )
    // Colunas cientificas (a segunda tecla troca sin→sin⁻¹, ln→eˣ, etc.).
    val sciCols = listOf(
        listOf(K("2nd"), K("π"), K("e")),
        if (second) listOf(K("sin⁻¹", "asin("), K("eˣ", "e^("), K("x³", "^3"))
        else listOf(K("sin", "sin("), K("ln", "ln("), K("x²", "^2")),
        if (second) listOf(K("cos⁻¹", "acos("), K("10ˣ", "10^("), K("∛", "∛("))
        else listOf(K("cos", "cos("), K("log", "log("), K("√", "√(")),
        if (second) listOf(K("tan⁻¹", "atan("), K("xʸ", "^"), K("n!", "!"))
        else listOf(K("tan", "tan("), K("xʸ", "^"), K("n!", "!")),
        listOf(K(if (deg) "DEG" else "RAD", "DEG"), K("x⁻¹", "^(-1)"), K("|x|", "abs("))
    )

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            // Liga/desliga a calculadora cientifica aqui mesmo.
            Box(
                Modifier
                    .height(30.dp)
                    .glassPane(15f, if (sci) ToolAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f))
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        actions.onHaptic()
                        sci = !sci
                        KeyboardPrefs.putBool(context, "sci_calc", sci)
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(if (sci) R.string.kb_sci_on else R.string.kb_sci_off),
                    color = ToolText, fontSize = 12.sp, maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = expr.ifEmpty { "0" },
                color = ToolText, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth().height(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    failed -> stringResource(R.string.kb_calc_error)
                    result != null -> "= $result"
                    else -> ""
                },
                color = if (failed) ToolAccent else ToolText.copy(alpha = 0.6f), fontSize = 14.sp, maxLines = 1,
                textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
        std.forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (sci) {
                    sciCols[r].forEach { k ->
                        val on = (k.ins == "2nd" && second)
                        WeightButton(k.label, accent = on, fontSize = 13, onClick = { press(k) })
                    }
                }
                row.forEach { k ->
                    WeightButton(
                        k.label, accent = k.ins == "=" || k.label in OPS,
                        fontSize = if (sci) 16 else 18, onClick = { press(k) }
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            WeightButton("⌫", fontSize = 16, onClick = { press(K("⌫")) })
            WeightButton(
                stringResource(R.string.kb_insert), weight = 3f, accent = true, fontSize = 15,
                onClick = {
                    val out = result ?: Calc.eval(expr, deg)?.let { Calc.format(it) }
                    if (out != null) actions.onInsert(out)
                }
            )
        }
    }
}
