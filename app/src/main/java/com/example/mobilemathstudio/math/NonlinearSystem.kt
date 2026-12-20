package com.example.mobilemathstudio.math

import kotlin.math.abs
import kotlin.math.round

/**
 * Real roots of a square (or tall) polynomial system.
 *
 * Symja's `Solve` gives up on some 3-variable systems that do have real
 * roots. Newton from a small grid, checked against every residual, finds
 * those roots and writes the ones that land on a small rational exactly.
 */
object NonlinearSystem {

    fun solve(equations: List<String>, vars: List<String>): SolveOutcome? {
        if (vars.size !in 2..4 || equations.size < vars.size) return null
        val forms = equations.mapNotNull { zeroForm(it) }
        if (forms.size < vars.size) return null
        val origin = vars.associateWith { 0.0 }
        if (forms.any { runCatching { MathEngine.evaluate(it, origin) }.isFailure }) return null

        val n = vars.size
        fun residual(x: DoubleArray): DoubleArray? = runCatching {
            val env = vars.mapIndexed { i, name -> name to x[i] }.toMap()
            DoubleArray(forms.size) { MathEngine.evaluate(forms[it], env) }
        }.getOrNull()

        val found = mutableListOf<DoubleArray>()
        for (seed in seeds(n)) {
            val root = newton(seed, ::residual, n) ?: continue
            if (found.none { distance(it, root) < 1e-4 }) found += root
        }
        if (found.isEmpty()) return null
        found.sortWith { a, b ->
            for (i in 0 until n) {
                val cmp = a[i].compareTo(b[i])
                if (cmp != 0) return@sortWith cmp
            }
            0
        }

        val exact = mutableListOf<String>()
        val decimal = mutableListOf<String>()
        found.forEachIndexed { index, root ->
            if (index > 0) {
                exact += ""
                decimal += ""
            }
            vars.forEachIndexed { i, name ->
                exact += "$name = ${exactish(root[i])}"
                decimal += "$name = ${MathEngine.formatNumber(root[i])}"
            }
        }
        return SolveOutcome.Solutions(exactLines = exact, decimalLines = decimal)
    }

    /** `x*(1/2)` and `3*(1/4)*x` become a single fraction. Already-simple fractions stay. */
    internal fun foldUnitFractions(input: String): String {
        var current = input.replace(" ", "")
        repeat(8) {
            val next = foldOnce(current)
            if (next == current) return current
            current = next
        }
        return current
    }

    internal fun exactish(value: Double): String {
        if (!value.isFinite()) return MathEngine.formatNumber(value)
        val nearest = round(value)
        if (abs(value - nearest) < 1e-7 && abs(nearest) < 1e15) {
            return nearest.toLong().toString()
        }
        for (den in 2..48) {
            val num = round(value * den).toLong()
            if (abs(value * den - num) < 1e-5) return fraction(num, den.toLong())
        }
        return MathEngine.formatNumber(value)
    }

    private fun zeroForm(raw: String): String? {
        val normalized = MathEngine.normalizeForCheck(raw)
        val eq = normalized.indexOf('=')
        if (eq <= 0 || eq >= normalized.lastIndex) return null
        return "(${normalized.take(eq)})-(${normalized.substring(eq + 1)})"
    }

    private fun seeds(n: Int): List<DoubleArray> {
        val grid = doubleArrayOf(-2.0, -1.0, 0.0, 1.0, 2.0, 3.0, 4.0)
        val out = ArrayList<DoubleArray>(400)
        fun walk(depth: Int, acc: DoubleArray) {
            if (out.size >= 400) return
            if (depth == n) {
                out += acc.copyOf()
                return
            }
            for (value in grid) {
                acc[depth] = value
                walk(depth + 1, acc)
            }
        }
        walk(0, DoubleArray(n))
        return out
    }

    private fun newton(
        seed: DoubleArray,
        residual: (DoubleArray) -> DoubleArray?,
        n: Int,
    ): DoubleArray? {
        val x = seed.copyOf()
        val step = 1e-5
        repeat(18) {
            val f = residual(x) ?: return null
            if (f.all { abs(it) < 1e-8 }) return x
            val rows = f.size
            val jac = Array(rows) { DoubleArray(n) }
            for (col in 0 until n) {
                val shifted = x.copyOf()
                shifted[col] += step
                val fp = residual(shifted) ?: return null
                for (row in 0 until rows) jac[row][col] = (fp[row] - f[row]) / step
            }
            val delta = if (rows == n) {
                solveSquare(jac, f) ?: return null
            } else {
                solveNormal(jac, f) ?: return null
            }
            for (i in 0 until n) x[i] -= delta[i]
            if (delta.all { abs(it) < 1e-9 }) return x.takeIf { residual(it)?.all { v -> abs(v) < 1e-6 } == true }
        }
        return x.takeIf { residual(it)?.all { abs(it) < 1e-6 } == true }
    }

    /** J δ = f for a square Jacobian. */
    private fun solveSquare(jac: Array<DoubleArray>, f: DoubleArray): DoubleArray? {
        val n = f.size
        val a = Array(n) { row -> DoubleArray(n + 1) { col -> if (col < n) jac[row][col] else f[row] } }
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) {
                if (abs(a[row][col]) > abs(a[pivot][col])) pivot = row
            }
            if (abs(a[pivot][col]) < 1e-12) return null
            val swap = a[col]
            a[col] = a[pivot]
            a[pivot] = swap
            val div = a[col][col]
            for (k in col..n) a[col][k] /= div
            for (row in 0 until n) {
                if (row == col) continue
                val factor = a[row][col]
                if (factor == 0.0) continue
                for (k in col..n) a[row][k] -= factor * a[col][k]
            }
        }
        return DoubleArray(n) { a[it][n] }
    }

    /** Least squares for a tall system: (JᵀJ) δ = Jᵀf. */
    private fun solveNormal(jac: Array<DoubleArray>, f: DoubleArray): DoubleArray? {
        val rows = f.size
        val cols = jac.first().size
        val normal = Array(cols) { DoubleArray(cols) }
        val rhs = DoubleArray(cols)
        for (c in 0 until cols) {
            for (r in 0 until rows) rhs[c] += jac[r][c] * f[r]
            for (k in 0 until cols) {
                var sum = 0.0
                for (r in 0 until rows) sum += jac[r][c] * jac[r][k]
                normal[c][k] = sum
            }
        }
        return solveSquare(normal, rhs)
    }

    private fun foldOnce(input: String): String {
        var s = input
        // Fold `1/4*(-3+√17)` or `(1/4)*(-3+√17)` or `(-3+√17)*(1/4)` into `(-3+√17)/4`.
        s = foldParenUnitFractions(s)
        s = Regex("""([A-Za-z0-9πe]+)\*\(1/([A-Za-z0-9πe]+)\)""").replace(s) {
            "${it.groupValues[1]}/${it.groupValues[2]}"
        }
        s = Regex("""\(1/([A-Za-z0-9πe]+)\)\*([A-Za-z0-9πe]+)""").replace(s) {
            "${it.groupValues[2]}/${it.groupValues[1]}"
        }
        s = Regex("""(\d+)\*1/(\d+)""").replace(s) { "${it.groupValues[1]}/${it.groupValues[2]}" }
        s = Regex("""([A-Za-zπe]+)\*1/(\d+)""").replace(s) { "${it.groupValues[1]}/${it.groupValues[2]}" }
        s = Regex("""1/(\d+)\*([A-Za-zπe]+)""").replace(s) { "${it.groupValues[2]}/${it.groupValues[1]}" }
        s = Regex("""(\d+)/(\d+)\*([A-Za-zπe]+)""").replace(s) {
            "(${it.groupValues[1]}*${it.groupValues[3]})/${it.groupValues[2]}"
        }
        s = Regex("""([A-Za-zπe]+)\*(\d+)/(\d+)""").replace(s) {
            "(${it.groupValues[2]}*${it.groupValues[1]})/${it.groupValues[3]}"
        }
        return s
    }

    /** Folds `1/d*(...)`, `1/d * (...)`, `(1/d)*(...)`, and `(...)*(1/d)` with balanced parentheses into `(...)/d`. */
    private fun foldParenUnitFractions(input: String): String {
        var s = input
        val prefix = Regex("""(?<![A-Za-z0-9./])(?:\(?\s*1\s*/\s*([A-Za-z0-9πe]+)\s*\)?)\s*\*\s*\(""")
        while (true) {
            val m = prefix.find(s) ?: break
            val open = m.range.last
            val close = matchingParen(s, open) ?: break
            val den = m.groupValues[1]
            val inner = s.substring(open + 1, close)
            s = s.substring(0, m.range.first) + "($inner)/$den" + s.substring(close + 1)
        }
        val suffix = Regex("""\)\s*\*\s*\(?\s*1\s*/\s*([A-Za-z0-9πe]+)\s*\)?(?![A-Za-z0-9./])""")
        while (true) {
            val m = suffix.find(s) ?: break
            val close = m.range.first
            val open = matchingOpenParen(s, close) ?: break
            val den = m.groupValues[1]
            val inner = s.substring(open + 1, close)
            s = s.substring(0, open) + "($inner)/$den" + s.substring(m.range.last + 1)
        }
        return s
    }

    private fun matchingParen(s: String, open: Int): Int? {
        var depth = 0
        for (i in open until s.length) {
            when (s[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun matchingOpenParen(s: String, close: Int): Int? {
        var depth = 0
        for (i in close downTo 0) {
            when (s[i]) {
                ')' -> depth++
                '(' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun fraction(numerator: Long, denominator: Long): String {
        if (denominator == 0L) return numerator.toString()
        val divisor = gcd(abs(numerator), abs(denominator))
        val n = numerator / divisor
        val d = denominator / divisor
        val sign = if (n < 0) "-" else ""
        val body = abs(n).toString()
        return if (d == 1L) "$sign$body" else "$sign$body/$d"
    }

    private fun gcd(a: Long, b: Long): Long {
        var x = a
        var y = b
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0L) 1L else x
    }

    private fun distance(a: DoubleArray, b: DoubleArray): Double {
        var sum = 0.0
        for (i in a.indices) {
            val d = a[i] - b[i]
            sum += d * d
        }
        return kotlin.math.sqrt(sum)
    }
}
