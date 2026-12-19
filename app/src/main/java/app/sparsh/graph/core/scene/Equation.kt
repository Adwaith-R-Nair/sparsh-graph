package app.sparsh.graph.core.scene

import sparsh.curve.Pt
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * An equation typed or spoken by a student ("y = x² − 4", "y equals sine x") turned into a graph to trace. Fully
 * offline and exact: no photo, no AI. Pure Kotlin, so it is unit tested.
 */
object Equation {

    class Problem(message: String) : Exception(message)

    /** Spoken words to symbols: "y equals x squared minus four" -> "y = x^2 - 4". */
    fun fromSpeech(s: String): String {
        var t = " " + s.lowercase(Locale.ROOT) + " "
        val words = listOf(
            " equals " to " = ", " equal to " to " = ", " is equal to " to " = ",
            " squared " to " ^2 ", " square " to " ^2 ", " cubed " to " ^3 ", " to the power of " to " ^ ", " to the power " to " ^ ", " power " to " ^ ",
            " plus " to " + ", " minus " to " - ", " times " to " * ", " into " to " * ", " multiplied by " to " * ",
            " divided by " to " / ", " over " to " / ", " by " to " / ",
            " sine " to " sin ", " cosine " to " cos ", " tangent " to " tan ", " square root of " to " sqrt ", " root " to " sqrt ",
            " log " to " log ", " open bracket " to " ( ", " close bracket " to " ) ",
            " zero " to " 0 ", " one " to " 1 ", " two " to " 2 ", " three " to " 3 ", " four " to " 4 ", " five " to " 5 ",
            " six " to " 6 ", " seven " to " 7 ", " eight " to " 8 ", " nine " to " 9 ", " ten " to " 10 ",
            " half " to " 0.5 ", " pie " to " pi ", " why " to " y ", " ex " to " x ")
        repeat(2) { for ((a, b) in words) t = t.replace(a, b) }
        return t.trim().replace(Regex("\\s+"), " ")
    }

    /** The right-hand side of "y = ...", tidied: unicode powers and signs, implicit multiplication. */
    fun normalise(input: String): String {
        var t = input.trim().lowercase(Locale.ROOT)
            .replace("−", "-").replace("–", "-").replace("×", "*").replace("÷", "/").replace("π", "pi")
            .replace("²", "^2").replace("³", "^3").replace("√", "sqrt")
        if (t.contains("=")) t = t.substringAfter("=")
        t = t.replace(" ", "")
        // 2x -> 2*x, x(…) -> x*(…), )( -> )*(, 3sin -> 3*sin, xsin -> x*sin, )x -> )*x
        t = t.replace(Regex("(\\d)([a-z(])"), "$1*$2")
            .replace(Regex("(\\))([\\da-z(])"), "$1*$2")
            .replace(Regex("x([\\d(])"), "x*$1")
            .replace(Regex("x(sin|cos|tan|sqrt|abs|log|ln|exp|pi|e(?![a-z]))"), "x*$1")
            .replace(Regex("(pi)([x\\d(])"), "$1*$2")
        return t
    }

    /** A compiled expression in x. Throws [Problem] with a plain message when it cannot be read. */
    fun compile(input: String): (Double) -> Double {
        val src = normalise(input)
        if (src.isBlank()) throw Problem("Type an equation, like y = x^2 - 4")
        val p = Parser(src)
        val f = p.expr()
        if (p.i != src.length) throw Problem("I could not read \"${src.substring(p.i)}\"")
        return f
    }

    /**
     * The graph: x from [xMin] to [xMax] (chosen from the equation when not given), sampled finely; breaks where
     * the value is not a number or jumps off the scale (tan x, 1/x) become gaps.
     */
    fun scene(input: String, xMin: Double? = null, xMax: Double? = null): Scene {
        val f = compile(input)
        val trig = Regex("sin|cos|tan").containsMatchIn(normalise(input))
        val x0 = xMin ?: if (trig) -2 * PI else -10.0
        val x1 = xMax ?: if (trig) 2 * PI else 10.0
        val n = 400
        val xs = DoubleArray(n) { x0 + (x1 - x0) * it / (n - 1) }
        val ys = DoubleArray(n) { runCatching { f(xs[it]) }.getOrDefault(Double.NaN) }
        val good = ys.filter { it.isFinite() }.sorted()
        if (good.size < n / 10) throw Problem("This equation has no values to draw between ${fmt(x0)} and ${fmt(x1)}")
        // The vertical range: the middle 96 percent of values, so one huge value (tan x) cannot flatten the rest.
        var lo = good[(good.size * 0.02).toInt()]; var hi = good[min(good.size - 1, (good.size * 0.98).toInt())]
        if (hi - lo < 1e-9) { lo -= 1; hi += 1 }
        val pad = (hi - lo) * 0.08; lo -= pad; hi += pad
        fun xn(x: Double) = (0.04 + 0.92 * (x - x0) / (x1 - x0)).toFloat()
        fun yn(y: Double) = ((y - lo) / (hi - lo)).toFloat()
        val paths = ArrayList<List<Pt>>()
        var cur = ArrayList<Pt>()
        for (i in 0 until n) {
            val y = ys[i]
            val ok = y.isFinite() && y in lo - (hi - lo) * 0.5..hi + (hi - lo) * 0.5
            val jump = cur.isNotEmpty() && ok && abs(yn(y) - cur.last().y) > 0.5f
            if (!ok || jump) { if (cur.size > 2) paths += cur; cur = ArrayList() }
            if (ok) cur += Pt(xn(xs[i]), yn(y).coerceIn(0f, 1f))
        }
        if (cur.size > 2) paths += cur
        if (paths.isEmpty()) throw Problem("Nothing to draw")
        val xAxis = if (0.0 in lo..hi) yn(0.0) else null
        val yAxis = if (0.0 in x0..x1) xn(0.0) else null
        val title = "y = " + input.substringAfter("=").trim().ifBlank { input.trim() }
        return FakeScenes.fromPaths(title, paths, xAxis, yAxis)
    }

    private fun fmt(d: Double) = if (abs(d - Math.round(d)) < 1e-6) Math.round(d).toString() else "%.2f".format(d)

    /** A small recursive-descent parser: + - * / ^, unary minus, brackets, x, pi, e, and common functions. */
    private class Parser(val s: String) {
        var i = 0
        fun peek() = if (i < s.length) s[i] else '\u0000'
        fun expr(): (Double) -> Double {
            var left = term()
            while (peek() == '+' || peek() == '-') {
                val op = s[i++]; val l = left; val r = term()
                left = if (op == '+') { x -> l(x) + r(x) } else { x -> l(x) - r(x) }
            }
            return left
        }
        fun term(): (Double) -> Double {
            var left = unary()
            while (peek() == '*' || peek() == '/') {
                val op = s[i++]; val l = left; val r = unary()
                left = if (op == '*') { x -> l(x) * r(x) } else { x -> l(x) / r(x) }
            }
            return left
        }
        fun unary(): (Double) -> Double {
            if (peek() == '-') { i++; val u = unary(); return { x -> -u(x) } }
            if (peek() == '+') { i++; return unary() }
            return power()
        }
        fun power(): (Double) -> Double {
            val base = atom()
            if (peek() == '^') { i++; val e = unary(); return { x -> Math.pow(base(x), e(x)) } }
            return base
        }
        fun atom(): (Double) -> Double {
            val c = peek()
            if (c == '(') { i++; val e = expr(); if (peek() != ')') throw Problem("A bracket is not closed"); i++; return e }
            if (c.isDigit() || c == '.') {
                val start = i
                while (peek().isDigit() || peek() == '.') i++
                val v = s.substring(start, i).toDoubleOrNull() ?: throw Problem("I could not read the number ${s.substring(start, i)}")
                return { v }
            }
            if (c.isLetter()) {
                // Known names are matched at the start, so "sinx" is sin(x) and "xsin" never reaches here.
                val names = listOf("sqrt", "sin", "cos", "tan", "abs", "exp", "log", "ln", "pi", "x", "e")
                val name = names.firstOrNull { s.startsWith(it, i) } ?: run {
                    val start = i; var j = i
                    while (j < s.length && s[j].isLetter()) j++
                    throw Problem("I don't know \"${s.substring(start, j)}\". Use x, numbers, + - * / ^, sin, cos, tan, sqrt, log")
                }
                i += name.length
                when (name) {
                    "x" -> return { x -> x }
                    "pi" -> return { PI }
                    "e" -> return { Math.E }
                }
                val fn: (Double) -> Double = when (name) {
                    "sin" -> Math::sin; "cos" -> Math::cos; "tan" -> Math::tan
                    "sqrt" -> Math::sqrt; "abs" -> Math::abs; "exp" -> Math::exp
                    "log" -> Math::log10; "ln" -> Math::log
                    else -> throw Problem("I don't know \"$name\"")
                }
                val arg = if (peek() == '(') atom() else power()
                return { x -> fn(arg(x)) }
            }
            throw Problem(if (c == '\u0000') "The equation ends too early" else "I could not read \"$c\"")
        }
    }
}
