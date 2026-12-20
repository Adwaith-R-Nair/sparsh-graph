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
        val t = input.trim()
        return side(if (t.contains("=")) t.substringAfter("=") else t)
    }

    /** One side of an equation, tidied. */
    private fun side(input: String): String {
        var t = input.trim().lowercase(Locale.ROOT)
            .replace("−", "-").replace("–", "-").replace("×", "*").replace("÷", "/").replace("π", "pi")
            .replace("²", "^2").replace("³", "^3").replace("√", "sqrt")
        t = t.replace(" ", "")
        // 2x -> 2*x, x(…) -> x*(…), )( -> )*(, 3sin -> 3*sin, xsin -> x*sin, )x -> )*x
        t = t.replace(Regex("(\\d)([a-z(])"), "$1*$2")
            .replace(Regex("(\\))([\\da-z(])"), "$1*$2")
            .replace(Regex("([xy])([\\d(])"), "$1*$2")
            .replace(Regex("([xy])(sin|cos|tan|sqrt|abs|log|ln|exp|pi|e(?![a-z]))"), "$1*$2")
            .replace(Regex("x(?=y)|y(?=x)"), "$0*")
            .replace(Regex("(pi)([x\\d(])"), "$1*$2")
        return t
    }

    /** A compiled expression in x. Throws [Problem] with a plain message when it cannot be read. */
    fun compile(input: String): (Double) -> Double {
        val f = compileSide(normalise(input))
        return { x -> f(x, 0.0) }
    }

    private fun compileSide(src: String): (Double, Double) -> Double {
        if (src.isBlank()) throw Problem("Type an equation, like y = x^2 - 4")
        val p = Parser(src)
        val f = p.expr()
        if (p.i != src.length) throw Problem("I could not read \"${src.substring(p.i)}\"")
        return f
    }

    /** One equation as something to draw: y as a function of x, or a vertical line x = c. */
    sealed interface Curve { val text: String }
    class Fn(override val text: String, val f: (Double) -> Double) : Curve
    class Vertical(override val text: String, val x: Double) : Curve

    /**
     * Any equation that is straight in y: "y = x^2 - 4", "x + y = 5", "2y - x = 4", "x = 3". It is turned into
     * y = f(x) by moving everything to one side, g(x, y) = 0, and solving the straight part for y.
     */
    fun curve(input: String): Curve {
        val text = input.trim()
        val eq = text.count { it == '=' }
        if (eq > 1) throw Problem("Use one equals sign in each equation")
        val (l, r) = if (eq == 0) "y" to text else text.substringBefore("=") to text.substringAfter("=")
        val lf = compileSide(side(l)); val rf = compileSide(side(r))
        val g = { x: Double, y: Double -> lf(x, y) - rf(x, y) }
        val probe = listOf(-3.7, -1.3, 0.4, 1.9, 5.3)
        // a: how much g changes for one step of y. Straight in y means g(x, 2) - g(x, 0) = 2a.
        val a = { x: Double -> g(x, 1.0) - g(x, 0.0) }
        for (x in probe) {
            val a1 = a(x); val a2 = g(x, 2.0) - g(x, 0.0)
            if (a1.isFinite() && a2.isFinite() && abs(a2 - 2 * a1) > 1e-6 * (1 + abs(a1))) throw Problem("Write it as y = ..., for example y = x^2 - 4")
        }
        if (probe.all { abs(a(it)) < 1e-9 }) {
            // No y at all: a vertical line, "x = 3" or "2x - 6 = 0".
            val g0 = g(0.0, 0.0); val g1 = g(1.0, 0.0)
            if (abs(g1 - g0) < 1e-12 || abs(g(2.0, 0.0) - 2 * g1 + g0) > 1e-6) throw Problem("Write it as y = ... or x = a number")
            return Vertical(text, -g0 / (g1 - g0))
        }
        return Fn(text, { x -> -g(x, 0.0) / a(x) })
    }

    /** Where two equations meet, in real values. */
    data class Meet(val x: Double, val y: Double)

    /** How two equations meet: at some points, never (parallel lines), or everywhere (the same line). */
    data class Meeting(val points: List<Meet>, val parallel: Boolean = false, val same: Boolean = false)

    fun meeting(a: Curve, b: Curve, x0: Double, x1: Double): Meeting {
        if (a is Vertical && b is Vertical) return if (abs(a.x - b.x) < 1e-9) Meeting(emptyList(), same = true) else Meeting(emptyList(), parallel = true)
        if (a is Vertical || b is Vertical) {
            val v = (if (a is Vertical) a else b) as Vertical; val f = ((if (a is Fn) a else b) as Fn).f
            val y = runCatching { f(v.x) }.getOrDefault(Double.NaN)
            return Meeting(if (y.isFinite()) listOf(Meet(v.x, y)) else emptyList())
        }
        val f = (a as Fn).f; val g = (b as Fn).f
        val d = { x: Double -> runCatching { f(x) - g(x) }.getOrDefault(Double.NaN) }
        val n = 4000
        val xs = DoubleArray(n) { x0 + (x1 - x0) * it / (n - 1) }
        val ds = DoubleArray(n) { d(xs[it]) }
        val finite = ds.filter { it.isFinite() }
        if (finite.size > n / 2) {
            val spread = finite.max() - finite.min()
            val size = finite.maxOf { abs(it) }
            if (spread < 1e-9 * (1 + size)) return if (size < 1e-9) Meeting(emptyList(), same = true) else Meeting(emptyList(), parallel = true)
        }
        val out = ArrayList<Meet>()
        fun add(x: Double) {
            val y = runCatching { f(x) }.getOrDefault(Double.NaN)
            if (y.isFinite() && out.none { abs(it.x - x) < (x1 - x0) / 400 }) out += Meet(x, y)
        }
        // Jumps of tan x or 1/x also change sign; a real meeting has a small difference on both sides.
        val scale = finite.map { abs(it) }.sorted().let { if (it.isEmpty()) 1.0 else it[it.size / 2] + 1e-9 }
        for (i in 0 until n - 1) {
            val p = ds[i]; val q = ds[i + 1]
            if (!p.isFinite() || !q.isFinite()) continue
            if (p == 0.0) { add(xs[i]); continue }
            if (p * q < 0 && abs(p) + abs(q) < 20 * scale) {
                var lo = xs[i]; var hi = xs[i + 1]; var dlo = p
                repeat(60) { val mid = (lo + hi) / 2; val dm = d(mid); if (dm * dlo <= 0) hi = mid else { lo = mid; dlo = dm } }
                val x = (lo + hi) / 2
                if (abs(d(x)) < 1e-6 * (1 + abs(f(x)))) add(x)
            }
        }
        if (ds.last() == 0.0) add(xs.last())
        return Meeting(out)
    }

    /** Equations written together: "x + y = 5 and x - y = 1", or split by ; or a new line. */
    fun split(input: String): List<String> =
        input.split(Regex("\\s+and\\s+|\\s+aur\\s+|\\s+और\\s+|;|\\n|&|,(?![^()]*\\))", RegexOption.IGNORE_CASE)).map { it.trim() }.filter { it.isNotBlank() }

    /** A number to speak: whole numbers plain, others to two places. */
    fun say(d: Double): String {
        val r = Math.round(d * 100) / 100.0
        return if (abs(r - Math.round(r)) < 1e-9) Math.round(r).toString() else "%.2f".format(Locale.ROOT, r).trimEnd('0').trimEnd('.')
    }

    /**
     * The graph of one equation, or of two or three written together ("x + y = 5 and x - y = 1"). x runs from
     * [xMin] to [xMax] (chosen from the equations when not given, wide enough to show where they meet). Breaks
     * where the value is not a number or jumps off the scale (tan x, 1/x) become gaps. The axes carry the real
     * values, so every point can be spoken as numbers: the graph is exact, not read from a photo.
     */
    fun scene(input: String, xMin: Double? = null, xMax: Double? = null): Scene {
        val parts = split(input)
        if (parts.isEmpty()) throw Problem("Type an equation, like y = x^2 - 4")
        if (parts.size > 3) throw Problem("Up to three equations at a time")
        val curves = parts.map { curve(it) }
        val trig = parts.any { Regex("sin|cos|tan").containsMatchIn(side(it)) }
        var x0 = xMin ?: if (trig) -2 * PI else -10.0
        var x1 = xMax ?: if (trig) 2 * PI else 10.0
        // Fit the view around what matters (crossings, turning points, where lines meet), so x^2 - 4 does not sit
        // squashed at the bottom of a -10..10 view. Trig graphs keep two full turns either side.
        if (xMin == null && xMax == null && !trig) {
            val marks = ArrayList<Double>()
            for (c in curves) when (c) {
                is Vertical -> marks += c.x
                is Fn -> marks += interesting(c.f, -10.0, 10.0)
            }
            marks += pairs(curves).flatMap { (a, b) -> meeting(a, b, -100.0, 100.0).points }.map { it.x }
            if (marks.isNotEmpty()) {
                var lo = marks.min() - 2; var hi = marks.max() + 2
                // Keep the y axis in view when it is near, and never narrower than 8.
                if (lo > 0 && lo < 4) lo = -1.0
                if (hi < 0 && hi > -4) hi = 1.0
                if (hi - lo < 8) { val c = (lo + hi) / 2; lo = c - 4; hi = c + 4 }
                x0 = Math.floor(lo).coerceAtLeast(-100.0); x1 = Math.ceil(hi).coerceAtMost(100.0)
            }
        }
        val verticals = curves.filterIsInstance<Vertical>()
        for (v in verticals) if (v.x !in x0..x1) { x0 = minOf(x0, v.x - 2); x1 = maxOf(x1, v.x + 2) }
        val n = 400
        val xs = DoubleArray(n) { x0 + (x1 - x0) * it / (n - 1) }
        val ys = curves.map { c -> if (c is Fn) DoubleArray(n) { runCatching { c.f(xs[it]) }.getOrDefault(Double.NaN) } else null }
        val meets = pairs(curves).map { (a, b) -> meeting(a, b, x0, x1) }
        val good = ys.filterNotNull().flatMap { a -> a.filter { it.isFinite() } }.sorted()
        if (curves.any { it is Fn } && good.size < n / 10) throw Problem("This equation has no values to draw between ${fmt(x0)} and ${fmt(x1)}")
        // The vertical range: the middle 96 percent of values, so one huge value (tan x) cannot flatten the rest.
        var lo = if (good.isEmpty()) -10.0 else good[(good.size * 0.02).toInt()]
        var hi = if (good.isEmpty()) 10.0 else good[min(good.size - 1, (good.size * 0.98).toInt())]
        for (m in meets.flatMap { it.points }) { lo = minOf(lo, m.y); hi = maxOf(hi, m.y) }
        if (hi - lo < 1e-9) { lo -= 1; hi += 1 }
        val pad = (hi - lo) * 0.08; lo -= pad; hi += pad
        fun xn(x: Double) = (0.04 + 0.92 * (x - x0) / (x1 - x0)).toFloat()
        fun yn(y: Double) = ((y - lo) / (hi - lo)).toFloat()
        val paths = ArrayList<List<Pt>>(); val groups = ArrayList<Int>()
        curves.forEachIndexed { k, c ->
            if (c is Vertical) { paths += List(64) { Pt(xn(c.x), it / 63f) }; groups += k; return@forEachIndexed }
            val yk = ys[k]!!
            var cur = ArrayList<Pt>()
            for (i in 0 until n) {
                val y = yk[i]
                val ok = y.isFinite() && y in lo - (hi - lo) * 0.5..hi + (hi - lo) * 0.5
                val jump = cur.isNotEmpty() && ok && abs(yn(y) - cur.last().y) > 0.5f
                if (!ok || jump) { if (cur.size > 2) { paths += cur; groups += k }; cur = ArrayList() }
                if (ok) cur += Pt(xn(xs[i]), yn(y).coerceIn(0f, 1f))
            }
            if (cur.size > 2) { paths += cur; groups += k }
        }
        if (paths.isEmpty()) throw Problem("Nothing to draw")
        val xAxis = if (0.0 in lo..hi) yn(0.0) else null
        val yAxis = if (0.0 in x0..x1) xn(0.0) else null
        val title = if (curves.size == 1) {
            val c = curves[0]
            if (c is Fn && parts[0].trim().startsWith("y") && parts[0].contains("=")) "y = " + parts[0].substringAfter("=").trim()
            else if (!parts[0].contains("=")) "y = " + parts[0].trim() else parts[0].trim()
        } else parts.joinToString(" and ")
        val crossings = meets.flatMap { it.points }.filter { it.x in x0..x1 }.map { Pt(xn(it.x), yn(it.y)) to (say(it.x) + ", " + say(it.y)) }
        val base = FakeScenes.fromPaths(title, paths, xAxis, yAxis, groups = groups,
            groupNames = if (curves.size > 1) parts else null, crossings = crossings)
        // Exact numbers: the value at the plot's left and right (and bottom and top) edges.
        val xv0 = x0 - 0.04 * (x1 - x0) / 0.92; val xv1 = x1 + 0.04 * (x1 - x0) / 0.92
        return base.copy(
            frame = base.frame.copy(xAxis = AxisCal(xv0, xv1, Source.SYNTHETIC), yAxis = AxisCal(lo, hi, Source.SYNTHETIC)),
            state = SceneState.VERIFIED,
            checks = base.checks + meets.mapIndexedNotNull { i, m ->
                when { m.parallel -> Check("lines parallel", true, listOf(i.toString())); m.same -> Check("same line", true, listOf(i.toString())); else -> null }
            })
    }

    /** Where a curve crosses the x axis or turns, between [a] and [b]. */
    private fun interesting(f: (Double) -> Double, a: Double, b: Double): List<Double> {
        val n = 800
        val xs = DoubleArray(n) { a + (b - a) * it / (n - 1) }
        val ys = DoubleArray(n) { runCatching { f(xs[it]) }.getOrDefault(Double.NaN) }
        val out = ArrayList<Double>()
        for (i in 1 until n - 1) {
            val p = ys[i - 1]; val q = ys[i]; val r = ys[i + 1]
            if (!p.isFinite() || !q.isFinite() || !r.isFinite()) continue
            if (p * q < 0 || q == 0.0) out += xs[i]                       // crosses the x axis
            if ((q - p) * (r - q) < 0) out += xs[i]                        // turns
        }
        return out
    }

    private fun pairs(c: List<Curve>): List<Pair<Curve, Curve>> =
        c.indices.flatMap { i -> (i + 1 until c.size).map { j -> c[i] to c[j] } }

    private fun fmt(d: Double) = if (abs(d - Math.round(d)) < 1e-6) Math.round(d).toString() else "%.2f".format(d)

    /** A small recursive-descent parser: + - * / ^, unary minus, brackets, x, pi, e, and common functions. */
    private class Parser(val s: String) {
        var i = 0
        fun peek() = if (i < s.length) s[i] else '\u0000'
        fun expr(): (Double, Double) -> Double {
            var left = term()
            while (peek() == '+' || peek() == '-') {
                val op = s[i++]; val l = left; val r = term()
                left = if (op == '+') { x, y -> l(x, y) + r(x, y) } else { x, y -> l(x, y) - r(x, y) }
            }
            return left
        }
        fun term(): (Double, Double) -> Double {
            var left = unary()
            while (peek() == '*' || peek() == '/') {
                val op = s[i++]; val l = left; val r = unary()
                left = if (op == '*') { x, y -> l(x, y) * r(x, y) } else { x, y -> l(x, y) / r(x, y) }
            }
            return left
        }
        fun unary(): (Double, Double) -> Double {
            if (peek() == '-') { i++; val u = unary(); return { x, y -> -u(x, y) } }
            if (peek() == '+') { i++; return unary() }
            return power()
        }
        fun power(): (Double, Double) -> Double {
            val base = atom()
            if (peek() == '^') { i++; val e = unary(); return { x, y -> Math.pow(base(x, y), e(x, y)) } }
            return base
        }
        fun atom(): (Double, Double) -> Double {
            val c = peek()
            if (c == '(') { i++; val e = expr(); if (peek() != ')') throw Problem("A bracket is not closed"); i++; return e }
            if (c.isDigit() || c == '.') {
                val start = i
                while (peek().isDigit() || peek() == '.') i++
                val v = s.substring(start, i).toDoubleOrNull() ?: throw Problem("I could not read the number ${s.substring(start, i)}")
                return { _, _ -> v }
            }
            if (c.isLetter()) {
                // Known names are matched at the start, so "sinx" is sin(x) and "xsin" never reaches here.
                val names = listOf("sqrt", "sin", "cos", "tan", "abs", "exp", "log", "ln", "pi", "x", "y", "e")
                val name = names.firstOrNull { s.startsWith(it, i) } ?: run {
                    val start = i; var j = i
                    while (j < s.length && s[j].isLetter()) j++
                    throw Problem("I don't know \"${s.substring(start, j)}\". Use x, y, numbers, + - * / ^, sin, cos, tan, sqrt, log")
                }
                i += name.length
                when (name) {
                    "x" -> return { x, _ -> x }
                    "y" -> return { _, y -> y }
                    "pi" -> return { _, _ -> PI }
                    "e" -> return { _, _ -> Math.E }
                }
                val fn: (Double) -> Double = when (name) {
                    "sin" -> Math::sin; "cos" -> Math::cos; "tan" -> Math::tan
                    "sqrt" -> Math::sqrt; "abs" -> Math::abs; "exp" -> Math::exp
                    "log" -> Math::log10; "ln" -> Math::log
                    else -> throw Problem("I don't know \"$name\"")
                }
                val arg = if (peek() == '(') atom() else power()
                return { x, y -> fn(arg(x, y)) }
            }
            throw Problem(if (c == '\u0000') "The equation ends too early" else "I could not read \"$c\"")
        }
    }
}
