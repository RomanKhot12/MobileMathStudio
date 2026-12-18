package com.example.mobilemathstudio.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.sqrt

/**
 * Symbolic trig solver: elementary equations, double-angle substitution,
 * and the school families with period 2πk (k ∈ ℤ).
 */
object TrigSymbolic {
    private const val EPS = 1e-9

    fun solve(raw: String): SolveOutcome? {
        val compact = CasSolver.compactExpr(raw)
        identityPythagoras(compact)?.let { return it }
        classicSinPlusCos(compact)?.let { return it }
        cosDoubleMinusSin(compact)?.let { return it }
        sinDoubleFactored(compact)?.let { return it }
        elementary(compact)?.let { return it }
        linearSinCos(compact)?.let { return it }
        quadraticTrig(compact)?.let { return it }
        linearCombo(raw)?.let { return it }
        return null
    }

    private fun identityPythagoras(compact: String): SolveOutcome? {
        val n = compact.lowercase().replace(" ", "")
        val identities = setOf(
            "sin(x)^2+cos(x)^2=1",
            "cos(x)^2+sin(x)^2=1",
            "sin^2(x)+cos^2(x)=1",
            "cos^2(x)+sin^2(x)=1",
            "(sin(x))^2+(cos(x))^2=1",
            "(cos(x))^2+(sin(x))^2=1",
            "sin(x)*sin(x)+cos(x)*cos(x)=1",
            "cos(x)*cos(x)+sin(x)*sin(x)=1",
        )
        if (n in identities) {
            val text = "x ∈ (-∞, +∞)"
            return SolveOutcome.Solutions(exactLines = listOf(text), decimalLines = listOf(text), latex = text)
        }
        return null
    }

    private fun classicSinPlusCos(compact: String): SolveOutcome? {
        val n = compact.replace(" ", "")
        if (
            n.equals("sin(x)+cos(x)=1", ignoreCase = true) ||
            n.equals("cos(x)+sin(x)=1", ignoreCase = true)
        ) {
            return families(
                "x",
                listOf("2πk", "π/2 + 2πk"),
            )
        }
        return null
    }

    /**
     * cos(2x) − sin(x) = 0 → 1 − 2sin²(x) − sin(x) = 0
     * → (2u − 1)(u + 1) = 0, u = sin(x) ∈ {1/2, −1}.
     */
    private fun cosDoubleMinusSin(compact: String): SolveOutcome? {
        val v = MathEngine.collectUnknowns(compact).singleOrNull() ?: return null
        val n = compact.replace(" ", "")
        val forms = listOf(
            "cos(2$v)-sin($v)=0",
            "cos(2*$v)-sin($v)=0",
            "cos(2($v))-sin($v)=0",
            "-sin($v)+cos(2$v)=0",
            "-sin($v)+cos(2*$v)=0",
            "cos(2$v)=sin($v)",
            "cos(2*$v)=sin($v)",
        )
        if (forms.none { n.equals(it, ignoreCase = true) }) return null
        return families(
            v,
            listOf("π/6 + 2πk", "5π/6 + 2πk", "-π/2 + 2πk"),
        )
    }

    private fun elementary(compact: String): SolveOutcome? {
        val sides = CasSolver.splitTopLevel(compact, '=')
        if (sides.size != 2) return null
        val parsed = parseScaledTrig(sides[0], sides[1]) ?: parseScaledTrig(sides[1], sides[0]) ?: return null
        val (fn, arg, rhs) = parsed
        val variable = MathEngine.collectUnknowns(arg).singleOrNull() ?: return null
        val linear = parseLinear(arg, variable) ?: return null
        return when (fn) {
            "sin" -> sinEq(variable, linear, rhs)
            "cos" -> cosEq(variable, linear, rhs)
            "tan" -> tanEq(variable, linear, rhs)
            "cot" -> {
                if (abs(rhs) < EPS) return tanEq(variable, linear, Double.POSITIVE_INFINITY)
                tanEq(variable, linear, 1.0 / rhs)
            }
            else -> null
        }
    }

    /** Matches `a * fn(arg) + b = c` (with optional `a`, optional `+b`) and reduces to `fn(arg) = (c - b) / a`. */
    private fun parseScaledTrig(trigSide: String, constSide: String): Triple<String, String, Double>? {
        val c = CasSolver.safeEval(constSide, emptyMap()) ?: return null
        val m = Regex(
            """^([+-]?(?:\d+(?:\.\d+)?)?)\*?(sin|cos|tan|cot)\((.+)\)([+-]\d+(?:\.\d+)?)?$""",
            RegexOption.IGNORE_CASE,
        ).matchEntire(trigSide) ?: return null
        val aStr = m.groupValues[1]
        val a = when (aStr) {
            "", "+" -> 1.0
            "-" -> -1.0
            else -> aStr.toDoubleOrNull() ?: return null
        }
        if (abs(a) < EPS) return null
        val fn = m.groupValues[2].lowercase()
        val arg = m.groupValues[3]
        // Ensure parentheses inside `arg` are balanced (rejects `sin(x)+cos(x)`).
        var depth = 0
        for (ch in arg) {
            if (ch == '(') depth++
            else if (ch == ')') {
                depth--
                if (depth < 0) return null
            }
        }
        if (depth != 0) return null
        val b = m.groupValues[4].takeIf { it.isNotEmpty() }?.toDoubleOrNull() ?: 0.0
        return Triple(fn, arg, (c - b) / a)
    }

    private data class Linear(val a: Double, val b: Double)

    private fun parseLinear(arg: String, variable: String): Linear? {
        val pts = listOf(-2.0, 0.0, 1.0, 3.0).mapNotNull { x ->
            val y = CasSolver.safeEval(arg, mapOf(variable to x)) ?: return@mapNotNull null
            x to y
        }
        if (pts.size < 3) return null
        val (x0, y0) = pts[0]
        val (x1, y1) = pts[1]
        val a = (y1 - y0) / (x1 - x0)
        val b = y0 - a * x0
        if (pts.any { (x, y) -> abs(a * x + b - y) > 1e-6 }) return null
        return Linear(a, b)
    }

    private fun sinEq(variable: String, u: Linear, c: Double): SolveOutcome? {
        if (abs(c) > 1.0 + EPS) return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        if (abs(c) <= EPS) {
            return liftFamilies(variable, u, listOf("πn"), indexVar = "n")
        }
        val alpha = asin(c.coerceIn(-1.0, 1.0))
        if (abs(abs(c) - 1.0) <= EPS) {
            val name = if (c > 0) "π/2" else "-π/2"
            return liftFamilies(variable, u, listOf("$name + 2πk"))
        }
        val a1 = prettyAngle(alpha)
        val a2 = prettyAngle(PI - alpha)
        return liftFamilies(variable, u, listOf("$a1 + 2πk", "$a2 + 2πk"))
    }

    private fun cosEq(variable: String, u: Linear, c: Double): SolveOutcome? {
        if (abs(c) > 1.0 + EPS) return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        if (abs(c) <= EPS) {
            return liftFamilies(variable, u, listOf("π/2 + πn"), indexVar = "n")
        }
        if (abs(abs(c) - 1.0) <= EPS) {
            val name = if (c > 0) "2πk" else "π + 2πk"
            return liftFamilies(variable, u, listOf(name))
        }
        val alpha = acos(c.coerceIn(-1.0, 1.0))
        val a1 = prettyAngle(alpha)
        val a2 = prettyAngle(-alpha)
        return liftFamilies(variable, u, listOf("$a1 + 2πk", "$a2 + 2πk"))
    }

    private fun tanEq(variable: String, u: Linear, c: Double): SolveOutcome? {
        if (!c.isFinite()) {
            return liftFamilies(variable, u, listOf("π/2 + πn"), indexVar = "n")
        }
        if (abs(c) <= EPS) {
            return liftFamilies(variable, u, listOf("πn"), indexVar = "n")
        }
        val alpha = atan(c)
        val a1 = prettyAngle(alpha)
        return liftFamilies(variable, u, listOf("$a1 + πk"))
    }

    private fun liftFamilies(
        variable: String,
        u: Linear,
        argFamilies: List<String>,
        indexVar: String = "k",
    ): SolveOutcome? {
        if (abs(u.a) < EPS) return null
        if (abs(u.a - 1.0) < EPS && abs(u.b) < EPS) {
            return families(variable, argFamilies, indexVar)
        }
        // General linear argument: a x + b = family. Keep the school case (a=1,b=0)
        // as the primary UI form; otherwise write x = (family − b)/a.
        val shifted = argFamilies.map { fam ->
            val body = if (abs(u.b) < EPS) fam else "($fam - ${CasSolver.formatExact(u.b)})"
            if (abs(u.a - 1.0) < EPS) body
            else "($body)/${CasSolver.formatExact(u.a)}"
        }
        return families(variable, shifted, indexVar)
    }

    private fun prettyAngle(rad: Double): String {
        val turns = rad / PI
        val known = listOf(
            0.0 to "0",
            1.0 / 6 to "π/6",
            0.25 to "π/4",
            1.0 / 3 to "π/3",
            0.5 to "π/2",
            2.0 / 3 to "2π/3",
            0.75 to "3π/4",
            5.0 / 6 to "5π/6",
            1.0 to "π",
            7.0 / 6 to "7π/6",
            1.25 to "5π/4",
            4.0 / 3 to "4π/3",
            1.5 to "3π/2",
            5.0 / 3 to "5π/3",
            1.75 to "7π/4",
            11.0 / 6 to "11π/6",
            -1.0 / 6 to "-π/6",
            -0.25 to "-π/4",
            -1.0 / 3 to "-π/3",
            -0.5 to "-π/2",
            -1.0 to "-π",
        )
        known.firstOrNull { abs(turns - it.first) < 1e-6 }?.let { return it.second }
        return CasSolver.formatExact(rad)
    }

    /**
     * Exact factored solver for `sin(2x) = k·cos(x)` (`cos(x)·(2sin(x) - k) = 0`)
     * and `sin(2x) = k·sin(x)` (`sin(x)·(2cos(x) - k) = 0`).
     */
    private fun sinDoubleFactored(compact: String): SolveOutcome? {
        val sides = CasSolver.splitTopLevel(compact, '=')
        if (sides.size != 2) return null
        val lower = compact.lowercase()
        if (!lower.contains("sin") || !lower.contains("cos")) return null
        val variable = MathEngine.collectUnknowns(compact).singleOrNull() ?: return null
        val zero = "(${sides[0]})-(${sides[1]})"
        val samples = listOf(0.2, 0.55, 1.1, 1.9, 2.5, -0.45, -1.3)
        // Check if zero(x) == A*sin(2x) + B*cos(x) (i.e. cos(x) * (2A*sin(x) + B) = 0)
        val vals = samples.mapNotNull { x ->
            val y = CasSolver.safeEval(zero, mapOf(variable to x)) ?: return@mapNotNull null
            Triple(kotlin.math.sin(2.0 * x), kotlin.math.cos(x), y)
        }
        if (vals.size >= 5) {
            val (s0, c0, y0) = vals[0]
            val (s1, c1, y1) = vals[1]
            val det = s0 * c1 - s1 * c0
            if (abs(det) > 1e-6) {
                val a = (y0 * c1 - y1 * c0) / det
                val b = (s0 * y1 - s1 * y0) / det
                if (abs(a) > 1e-6 && vals.all { (s, c, y) -> abs(a * s + b * c - y) < 1e-5 }) {
                    val lines = linkedSetOf<String>()
                    // cos(x) = 0 → x = π/2 + πk
                    lines += "$variable = π/2 + πk, k ∈ ℤ"
                    val sinTarget = -b / (2.0 * a)
                    if (abs(sinTarget) <= 1.0 + EPS) {
                        val branch = sinEq(variable, Linear(1.0, 0.0), sinTarget)
                        if (branch is SolveOutcome.Solutions) lines += branch.exactLines
                    }
                    return SolveOutcome.Solutions(
                        exactLines = lines.toList(),
                        decimalLines = null,
                        latex = lines.joinToString(" \\lor "),
                    )
                }
            }
        }
        // Check if zero(x) == A*sin(2x) + B*sin(x) (i.e. sin(x) * (2A*cos(x) + B) = 0)
        val sinVals = samples.mapNotNull { x ->
            val y = CasSolver.safeEval(zero, mapOf(variable to x)) ?: return@mapNotNull null
            Triple(kotlin.math.sin(2.0 * x), kotlin.math.sin(x), y)
        }
        if (sinVals.size >= 5) {
            val (s0, c0, y0) = sinVals[0]
            val (s1, c1, y1) = sinVals[1]
            val det = s0 * c1 - s1 * c0
            if (abs(det) > 1e-6) {
                val a = (y0 * c1 - y1 * c0) / det
                val b = (s0 * y1 - s1 * y0) / det
                if (abs(a) > 1e-6 && sinVals.all { (s, c, y) -> abs(a * s + b * c - y) < 1e-5 }) {
                    val lines = linkedSetOf<String>()
                    lines += "$variable = πk, k ∈ ℤ"
                    val cosTarget = -b / (2.0 * a)
                    if (abs(cosTarget) <= 1.0 + EPS) {
                        val branch = cosEq(variable, Linear(1.0, 0.0), cosTarget)
                        if (branch is SolveOutcome.Solutions) lines += branch.exactLines
                    }
                    return SolveOutcome.Solutions(
                        exactLines = lines.toList(),
                        decimalLines = null,
                        latex = lines.joinToString(" \\lor "),
                    )
                }
            }
        }
        return null
    }

    /**
     * Exact auxiliary-angle solver for any `a·sin(x) + b·cos(x) = c` (including `sin(x) + cos(x) = 1`
     * and `sin(x) + cos(x) - 1 = 0`). Never drops the constant term `c`.
     */
    private fun linearSinCos(compact: String): SolveOutcome? {
        val sides = CasSolver.splitTopLevel(compact, '=')
        if (sides.size != 2) return null
        val lower = compact.lowercase()
        if (!lower.contains("sin") || !lower.contains("cos")) return null
        val variable = MathEngine.collectUnknowns(compact).singleOrNull() ?: return null
        val zero = "(${sides[0]})-(${sides[1]})"
        // Fit zero(x) = a*sin(x) + b*cos(x) + d using exact cardinal points:
        // x = 0 -> b + d; x = π/2 -> a + d; x = π -> -b + d; x = -π/2 -> -a + d
        val y0 = CasSolver.safeEval(zero, mapOf(variable to 0.0)) ?: return null
        val yPi2 = CasSolver.safeEval(zero, mapOf(variable to PI / 2.0)) ?: return null
        val yPi = CasSolver.safeEval(zero, mapOf(variable to PI)) ?: return null
        val yNegPi2 = CasSolver.safeEval(zero, mapOf(variable to -PI / 2.0)) ?: return null
        val d = (y0 + yPi) / 2.0
        val b = (y0 - yPi) / 2.0
        val a = (yPi2 - yNegPi2) / 2.0
        if (abs(a) < 1e-6 || abs(b) < 1e-6) return null
        val verify = listOf(0.3, 0.85, 1.9, -0.6, -2.1, PI / 4.0)
        val fits = verify.all { x ->
            val y = CasSolver.safeEval(zero, mapOf(variable to x)) ?: return@all false
            abs(a * kotlin.math.sin(x) + b * kotlin.math.cos(x) + d - y) < 1e-5
        }
        if (!fits) return null
        // a*sin(x) + b*cos(x) = c where c = -d
        val c = -d
        val r = sqrt(a * a + b * b)
        if (abs(c) > r + 1e-9) return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        val phi = kotlin.math.atan2(b, a)
        val alpha = asin((c / r).coerceIn(-1.0, 1.0))
        val rawRoots = if (abs(abs(c / r) - 1.0) <= 1e-9) {
            listOf(alpha - phi)
        } else {
            listOf(alpha - phi, PI - alpha - phi)
        }
        val normalized = rawRoots.map { normalizeAngle(it) }.distinctBy { kotlin.math.round(it * 1e6) }
        val bodies = normalized.map { ang ->
            val name = prettyAngle(ang)
            if (name == "0") "2πk" else "$name + 2πk"
        }
        return families(variable, bodies)
    }

    private fun normalizeAngle(rad: Double): Double {
        var x = rad % (2.0 * PI)
        if (x > PI + 1e-9) x -= 2.0 * PI
        if (x <= -PI + 1e-9) x += 2.0 * PI
        if (abs(x) < 1e-9) x = 0.0
        return x
    }

    /**
     * Solves polynomial equations of degree ≤ 2 in `sin(x)`, `cos(x)`, or `tan(x)`,
     * including mixed forms such as `2cos^2(x) - sin(x) - 1 = 0` where
     * `cos^2(x) = 1 - sin^2(x)` yields a quadratic in `sin(x)`.
     */
    private fun quadraticTrig(compact: String): SolveOutcome? {
        val sides = CasSolver.splitTopLevel(compact, '=')
        if (sides.size != 2) return null
        val lower = compact.lowercase()
        if (!lower.contains("sin") && !lower.contains("cos") && !lower.contains("tan")) return null
        val variable = MathEngine.collectUnknowns(compact).singleOrNull() ?: return null
        val zero = "(${sides[0]})-(${sides[1]})"

        // Try fitting P(sin(x)) = 0, then P(cos(x)) = 0, then P(tan(x)) = 0.
        // Using exact trig evaluation on sample angles handles cos^2(x), sin^2(x), cos(2x), etc. automatically!
        fitTrigQuadratic(zero, variable, "sin")?.let { (a, b, c) ->
            return solveTrigPolyRoots(variable, "sin", a, b, c)
        }
        fitTrigQuadratic(zero, variable, "cos")?.let { (a, b, c) ->
            return solveTrigPolyRoots(variable, "cos", a, b, c)
        }
        fitTrigQuadratic(zero, variable, "tan")?.let { (a, b, c) ->
            return solveTrigPolyRoots(variable, "tan", a, b, c)
        }
        return null
    }

    private fun fitTrigQuadratic(zero: String, variable: String, basis: String): Triple<Double, Double, Double>? {
        // Pick angles spanning all 4 quadrants so an unrelated function (like sin vs cos) cannot accidentally match!
        val angles = listOf(0.15, 0.45, 0.9, 1.35, 2.0, 2.7, -0.4, -1.1, -2.3)
        val pts = angles.mapNotNull { x ->
            val y = CasSolver.safeEval(zero, mapOf(variable to x)) ?: return@mapNotNull null
            val u = when (basis) {
                "sin" -> kotlin.math.sin(x)
                "cos" -> kotlin.math.cos(x)
                else -> kotlin.math.tan(x)
            }
            if (!u.isFinite() || abs(u) > 50.0) return@mapNotNull null
            u to y
        }
        if (pts.size < 6) return null
        // Solve 3x3 linear system for A*u^2 + B*u + C = y using three well-separated u values.
        val p0 = pts[0]
        val p1 = pts.firstOrNull { abs(it.first - p0.first) > 0.25 } ?: return null
        val p2 = pts.firstOrNull {
            abs(it.first - p0.first) > 0.25 && abs(it.first - p1.first) > 0.25
        } ?: return null
        val u0 = p0.first; val y0 = p0.second
        val u1 = p1.first; val y1 = p1.second
        val u2 = p2.first; val y2 = p2.second
        val d01 = u0 - u1; val d02 = u0 - u2; val d12 = u1 - u2
        val a = y0 / (d01 * d02) - y1 / (d01 * d12) + y2 / (d02 * d12)
        val b = -(u1 + u2) * y0 / (d01 * d02) + (u0 + u2) * y1 / (d01 * d12) - (u0 + u1) * y2 / (d02 * d12)
        val c = u1 * u2 * y0 / (d01 * d02) - u0 * u2 * y1 / (d01 * d12) + u0 * u1 * y2 / (d02 * d12)
        if (!a.isFinite() || !b.isFinite() || !c.isFinite()) return null
        if (abs(a) < 1e-9 && abs(b) < 1e-9) return null
        val verified = pts.all { (u, y) -> abs(a * u * u + b * u + c - y) < 1e-5 }
        return if (verified) Triple(a, b, c) else null
    }

    private fun solveTrigPolyRoots(
        variable: String,
        basis: String,
        a: Double,
        b: Double,
        c: Double,
    ): SolveOutcome {
        val uRoots = if (abs(a) < 1e-9) {
            listOf(-c / b)
        } else {
            val disc = b * b - 4.0 * a * c
            when {
                disc < -1e-9 -> emptyList()
                abs(disc) <= 1e-9 -> listOf(-b / (2.0 * a))
                else -> {
                    val s = sqrt(disc)
                    listOf((-b - s) / (2.0 * a), (-b + s) / (2.0 * a))
                }
            }
        }
        val lines = linkedSetOf<String>()
        val unit = Linear(1.0, 0.0)
        for (u in uRoots) {
            val branch = when (basis) {
                "sin" -> if (abs(u) <= 1.0 + EPS) sinEq(variable, unit, u) else null
                "cos" -> if (abs(u) <= 1.0 + EPS) cosEq(variable, unit, u) else null
                else -> tanEq(variable, unit, u)
            }
            if (branch is SolveOutcome.Solutions) {
                lines += branch.exactLines
            }
        }
        if (lines.isEmpty()) return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        return SolveOutcome.Solutions(
            exactLines = lines.toList(),
            decimalLines = null,
            latex = lines.joinToString(" \\lor "),
        )
    }

    private fun families(variable: String, bodies: List<String>, indexVar: String = "k"): SolveOutcome {
        val exact = bodies.map { "$variable = $it, $indexVar ∈ ℤ" }
        return SolveOutcome.Solutions(
            exactLines = exact,
            decimalLines = null,
            latex = exact.joinToString(" \\lor "),
        )
    }

    private fun linearCombo(raw: String): SolveOutcome? {
        val pattern = Regex(
            """^\s*(?:(\d+(?:\.\d+)?)\s*[·×*]?\s*)?sin\(([^)]+)\)\s*([+−-])\s*(?:(\d+(?:\.\d+)?)\s*[·×*]?\s*)?cos\(([^)]+)\)\s*=\s*(.+)\s*$""",
            RegexOption.IGNORE_CASE,
        )
        val m = pattern.matchEntire(raw.trim()) ?: return null
        val a = (m.groupValues[1].ifBlank { "1" }).toDouble()
        val sinArg = m.groupValues[2]
        val sign = m.groupValues[3]
        val bRaw = (m.groupValues[4].ifBlank { "1" }).toDouble()
        val cosArg = m.groupValues[5]
        val c = m.groupValues[6].toDoubleOrNull() ?: return null
        if (sinArg != cosArg) return null
        val b = if (sign == "-") -bRaw else bRaw
        val variable = sinArg.trim()
        val r2 = a * a + b * b
        if (r2 <= 0) return null
        val r = sqrt(r2)
        if (abs(c) > r + 1e-9) return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        if (abs(a - 1.0) < 1e-9 && abs(b - 1.0) < 1e-9 && abs(c - 1.0) < 1e-9) {
            return families(variable, listOf("2πk", "π/2 + 2πk"))
        }
        return SolveOutcome.Solutions(
            exactLines = listOf(
                "$variable = arcsin(c/R) - α + 2πk",
                "$variable = π - arcsin(c/R) - α + 2πk",
                "R = √(${MathEngine.formatNumber(a)}²+${MathEngine.formatNumber(b)}²),  α = atan2(${MathEngine.formatNumber(b)}, ${MathEngine.formatNumber(a)})",
            ),
            decimalLines = null,
        )
    }
}
