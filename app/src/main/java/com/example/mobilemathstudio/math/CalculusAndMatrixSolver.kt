package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.math.worksheet.MatrixEngine
import kotlin.math.abs

/**
 * Dedicated pre-parser & Symja bridge for Calculus (derivatives, definite/indefinite
 * integrals, limits), Sums/Products, Matrices/Determinants, Inverse-Trig equations,
 * and Complex Conjugate equations.
 *
 * Runs BEFORE ordinary fraction/equation splitting so `\frac{d}{dx}`, `\int_a^b ... dx`,
 * `\lim_{x→a}`, `\sum_{k=a}^{b}`, and `\begin{pmatrix}...\end{pmatrix}` are never
 * misinterpreted as algebraic fractions, systems, or `Too many unknowns: x, dx`.
 */
object CalculusAndMatrixSolver {

    fun solve(raw: String, complex: Boolean): SolveOutcome? {
        val source = raw.trim()
        if (source.isBlank()) return null

        solveDerivative(source)?.let { return it }
        solveIntegral(source)?.let { return it }
        solveLimit(source)?.let { return it }
        solveSumOrProduct(source)?.let { return it }
        solveMatrixOrDet(source)?.let { return it }
        solveConjugateEquation(source, complex)?.let { return it }
        solveInverseTrigEquation(source)?.let { return it }
        return null
    }

    // ── 1. Derivatives: (d)/(dx)(expr), d/dx(expr), \frac{d}{dt}(expr) ──────

    private val DERIVATIVE_REGEX = Regex(
        """^\s*(?:\(\s*d\s*\)\s*/\s*\(\s*d([A-Za-z])\s*\)|d\s*/\s*d([A-Za-z]))\s*(.+)$""",
    )

    private fun solveDerivative(raw: String): SolveOutcome? {
        val m = DERIVATIVE_REGEX.matchEntire(raw) ?: return null
        val variable = m.groupValues[1].ifEmpty { m.groupValues[2] }
        val body = peelOuterParens(m.groupValues[3].trim())
        if (body.isBlank()) return null
        val symjaBody = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(body))
        return SymjaEngine.evaluateSymbolicCommand("Simplify(D($symjaBody, $variable))")
    }

    // ── 2. Integrals: ∫_a^b expr dx, ∫ expr dx ──────────────────────────────

    private val DEF_INTEGRAL_SUB_SUP = Regex(
        """^\s*\(?\s*∫\s*_\s*(?:\{([^}]+)\}|\(([^)]+)\)|([A-Za-z0-9πe.\-+]+))\s*\)?\s*\^\s*(?:\{([^}]+)\}|\(([^)]+)\)|([A-Za-z0-9πe.\-+]+))\s*(.+)$""",
    )
    private val DEF_INTEGRAL_SUP_SUB = Regex(
        """^\s*\(?\s*∫\s*\^\s*(?:\{([^}]+)\}|\(([^)]+)\)|([A-Za-z0-9πe.\-+]+))\s*\)?\s*_\s*(?:\{([^}]+)\}|\(([^)]+)\)|([A-Za-z0-9πe.\-+]+))\s*(.+)$""",
    )
    private val INDEF_INTEGRAL = Regex("""^\s*∫\s*(.+)$""")
    private val TRAILING_DIFF = Regex("""^(.*?)\s*(?:[·×*]\s*)?d\s*([A-Za-z])\s*$""")

    private fun solveIntegral(raw: String): SolveOutcome? {
        if (!raw.contains('∫') && !raw.startsWith("integral(", ignoreCase = true)) return null
        // Definite integral with bounds: ∫_a^b expr dx
        DEF_INTEGRAL_SUB_SUP.matchEntire(raw)?.let { m ->
            val lower = (m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }).trim()
            val upper = (m.groupValues[4].ifEmpty { m.groupValues[5].ifEmpty { m.groupValues[6] } }).trim()
            val (body, variable) = stripDifferential(m.groupValues[7])
            return evalDefiniteIntegral(body, variable, lower, upper)
        }
        DEF_INTEGRAL_SUP_SUB.matchEntire(raw)?.let { m ->
            val upper = (m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }).trim()
            val lower = (m.groupValues[4].ifEmpty { m.groupValues[5].ifEmpty { m.groupValues[6] } }).trim()
            val (body, variable) = stripDifferential(m.groupValues[7])
            return evalDefiniteIntegral(body, variable, lower, upper)
        }
        INDEF_INTEGRAL.matchEntire(raw)?.let { m ->
            val inner = peelOuterParens(m.groupValues[1].trim())
            val (body, variable) = stripDifferential(inner)
            if (body.isBlank()) return null
            val symjaBody = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(body))
            return SymjaEngine.evaluateSymbolicCommand("Simplify(Integrate($symjaBody, $variable))")
        }
        return null
    }

    private fun evalDefiniteIntegral(body: String, variable: String, lower: String, upper: String): SolveOutcome? {
        if (body.isBlank()) return null
        val sBody = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(body))
        val sLo = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(lower))
        val sHi = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(upper))
        return SymjaEngine.evaluateSymbolicCommand("Simplify(Integrate($sBody, {$variable, $sLo, $sHi}))")
    }

    private fun stripDifferential(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        val m = TRAILING_DIFF.matchEntire(trimmed)
        if (m != null) {
            val expr = m.groupValues[1].trim()
            val v = m.groupValues[2]
            if (expr.isNotEmpty()) return expr to v
        }
        val guessed = MathEngine.collectUnknowns(trimmed).firstOrNull() ?: "x"
        return trimmed to guessed
    }

    // ── 3. Limits: lim_{x → a} expr, lim_(x -> a) expr ──────────────────────

    private val LIMIT_SUB = Regex(
        """^\s*lim\s*_\s*(?:\{([^}]+)\}|\(([^)]+)\))\s*(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private fun solveLimit(raw: String): SolveOutcome? {
        val m = LIMIT_SUB.matchEntire(raw) ?: return null
        val arrowSpec = m.groupValues[1].ifEmpty { m.groupValues[2] }.trim()
        val body = m.groupValues[3].trim()
        if (body.isBlank()) return null
        val arrow = Regex("""^\s*([A-Za-z][A-Za-z0-9_]*)\s*(?:→|->)\s*(.+)$""").matchEntire(arrowSpec)
            ?: return null
        val variable = arrow.groupValues[1]
        val target = arrow.groupValues[2].trim()
        val sBody = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(body))
        val sTarget = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(target))
        return SymjaEngine.evaluateSymbolicCommand("Simplify(Limit($sBody, $variable -> $sTarget))")
    }

    // ── 4. Sums & Products: Σ_{k=a}^{b} expr, ∏_{k=a}^{b} expr ──────────────

    private val SUM_OR_PROD_SUB_SUP = Regex(
        """^\s*\(?\s*(Σ|∏)\s*_\s*(?:\{([^}]+)\}|\(([^)]+)\))\s*\)?\s*\^\s*(?:\{([^}]+)\}|\(([^)]+)\)|([A-Za-z0-9πe.\-+]+))\s*(.+)$""",
    )
    private val SUM_OR_PROD_SUP_SUB = Regex(
        """^\s*\(?\s*(Σ|∏)\s*\^\s*(?:\{([^}]+)\}|\(([^)]+)\)|([A-Za-z0-9πe.\-+]+))\s*\)?\s*_\s*(?:\{([^}]+)\}|\(([^)]+)\))\s*(.+)$""",
    )

    private fun solveSumOrProduct(raw: String): SolveOutcome? {
        if ('Σ' !in raw && '∏' !in raw) return null
        SUM_OR_PROD_SUB_SUP.matchEntire(raw)?.let { m ->
            val op = if (m.groupValues[1] == "∏") "Product" else "Sum"
            val init = m.groupValues[2].ifEmpty { m.groupValues[3] }.trim()
            val upper = m.groupValues[4].ifEmpty { m.groupValues[5].ifEmpty { m.groupValues[6] } }.trim()
            val body = m.groupValues[7].trim()
            return evalSeries(op, init, upper, body)
        }
        SUM_OR_PROD_SUP_SUB.matchEntire(raw)?.let { m ->
            val op = if (m.groupValues[1] == "∏") "Product" else "Sum"
            val upper = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }.trim()
            val init = m.groupValues[5].ifEmpty { m.groupValues[6] }.trim()
            val body = m.groupValues[7].trim()
            return evalSeries(op, init, upper, body)
        }
        return null
    }

    private fun evalSeries(op: String, init: String, upper: String, body: String): SolveOutcome? {
        val assign = Regex("""^\s*([A-Za-z][A-Za-z0-9_]*)\s*=\s*(.+)$""").matchEntire(init) ?: return null
        val indexVar = assign.groupValues[1]
        val lower = assign.groupValues[2].trim()
        val sBody = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(body))
        val sLo = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(lower))
        val sHi = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(upper))
        return SymjaEngine.evaluateSymbolicCommand("Simplify($op($sBody, {$indexVar, $sLo, $sHi}))")
    }

    // ── 5. Matrices & Determinants: [[...]], det([[...]]), A · B ────────────

    private fun solveMatrixOrDet(raw: String): SolveOutcome? {
        if ("[[" !in raw || '=' in raw) return null
        // Normalize `det [[...]]` (without parens) and `]] [[` (implicit matrix multiplication)
        var cleaned = raw.trim()
            .replace("·", "*")
            .replace("×", "*")
            .replace("−", "-")
        cleaned = Regex("""(?i)\bdet\s*(\[\[.+]])""").replace(cleaned) { "det(${it.groupValues[1]})" }
        cleaned = cleaned.replace(Regex("""]]\s*\[\["""), "]]*[[")
        // Fast exact rational/real engine first
        MatrixEngine.evaluate(cleaned)?.let { return it }
        // Symja fallback (supports symbolic & complex matrices via Det / Dot)
        return SymjaEngine.evaluateMatrix(cleaned)
    }

    // ── 6. Complex Conjugate Equations: z + 2*conj(z) = 6 + 3i ──────────────

    private fun solveConjugateEquation(raw: String, complex: Boolean): SolveOutcome? {
        if ('=' !in raw) return null
        if (!raw.contains("conj(", ignoreCase = true) && !raw.contains("Conjugate(", ignoreCase = true)) {
            return null
        }
        return SymjaEngine.solveConjugateEquation(raw, complex)
    }

    // ── 7. Inverse Trig Equations: arctan(A) ± arctan(B) = C ────────────────

    private val ARCTAN_SUM = Regex(
        """^\s*(?:arctan|atan)\s*\(([^)]+)\)\s*([+−-])\s*(?:arctan|atan)\s*\(([^)]+)\)\s*=\s*(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private fun solveInverseTrigEquation(raw: String): SolveOutcome? {
        if ('=' !in raw) return null
        val lower = raw.lowercase()
        if (!lower.contains("arctan") && !lower.contains("atan") &&
            !lower.contains("arcsin") && !lower.contains("asin") &&
            !lower.contains("arccos") && !lower.contains("acos")
        ) {
            return null
        }
        val compact = MathEngine.normalizeForCheck(raw)
        ARCTAN_SUM.matchEntire(compact)?.let { m ->
            val a = m.groupValues[1]
            val op = if (m.groupValues[2] == "+") "+" else "-"
            val denomOp = if (op == "+") "-" else "+"
            val b = m.groupValues[3]
            val rhs = m.groupValues[4]
            val variable = MathEngine.collectUnknowns("$a+$b+$rhs").singleOrNull() ?: "x"
            // tan(arctan(A) ± arctan(B)) = (A ± B) / (1 ∓ A·B) = tan(rhs)
            val tanEq = "(($a)$op($b))/(1$denomOp($a)*($b)) = tan($rhs)"
            val candidateOutcome = SymjaEngine.solveExactUnfiltered(tanEq, variable)
            if (candidateOutcome.isNotEmpty()) {
                val valid = candidateOutcome.filter { (exactStr, numeric) ->
                    val x = numeric ?: return@filter false
                    val lVal = runCatching { MathEngine.evaluate("atan($a)$op atan($b)".replace(" ", ""), mapOf(variable to x)) }.getOrNull()
                        ?: return@filter false
                    val rVal = runCatching { MathEngine.evaluate(rhs, mapOf(variable to x)) }.getOrNull()
                        ?: return@filter false
                    abs(lVal - rVal) < 1e-6
                }
                return if (valid.isEmpty()) {
                    SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
                } else {
                    val exactLines = valid.map { "$variable = ${it.first}" }
                    val decLines = valid.map { "$variable = ${MathEngine.formatNumber(it.second!!)}" }
                    SolveOutcome.Solutions(
                        exactLines = exactLines,
                        decimalLines = decLines.takeIf { it != exactLines },
                        latex = exactLines.joinToString(", "),
                    )
                }
            }
        }
        return null
    }

    private fun peelOuterParens(s: String): String {
        var cur = s.trim()
        while (cur.startsWith("(") && cur.endsWith(")") && cur.length >= 2) {
            var depth = 0
            var enclosesAll = true
            for (i in cur.indices) {
                when (cur[i]) {
                    '(' -> depth++
                    ')' -> {
                        depth--
                        if (depth == 0 && i < cur.lastIndex) {
                            enclosesAll = false
                            break
                        }
                    }
                }
            }
            if (enclosesAll) cur = cur.substring(1, cur.length - 1).trim() else break
        }
        return cur
    }
}
