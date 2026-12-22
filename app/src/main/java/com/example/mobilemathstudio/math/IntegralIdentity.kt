package com.example.mobilemathstudio.math

import java.util.Locale

/**
 * Checks an indefinite-integral identity by differentiating the proposed
 * antiderivative. A failed proof returns null so the caller can show the
 * equality itself instead of a false "no solutions".
 */
object IntegralIdentity {

    fun check(raw: String): SolveOutcome? {
        val source = raw.trim()
        if ('∫' !in source || '=' !in source) return null
        return checkEquation(source, conditions = emptyList())
    }

    fun checkSystem(lines: List<String>): SolveOutcome? {
        val integralRows = lines.filter { '∫' in it && '=' in it }
        if (integralRows.size != 1) return null
        val conditions = lines.filter { it != integralRows.single() }
        if (conditions.any { '∫' in it }) return null
        return checkEquation(integralRows.single(), conditions)
    }

    private fun checkEquation(equation: String, conditions: List<String>): SolveOutcome? {
        val eq = equation.indexOf('=')
        if (eq <= 0 || equation.indexOf('=', eq + 1) >= 0) return null
        val left = equation.take(eq).trim()
        val right = equation.substring(eq + 1).trim()
        if (!left.startsWith("∫")) return null
        val body = left.removePrefix("∫").trim()
        val (integrand, variable) = splitDifferential(body)
        if (integrand.isBlank()) return null
        val antiderivative = stripConstant(right)
        val proven = runCatching { proves(integrand, antiderivative, variable) }.getOrDefault(false)
        val russian = Locale.getDefault().language == "ru"
        if (!proven) {
            // Show the equality itself. Answer rendering turns it into 2D.
            return SolveOutcome.Solutions(
                exactLines = listOf(equation),
                decimalLines = listOf(equation),
            )
        }
        val status = if (russian) "Верно (тождество)" else "True"
        val lines = mutableListOf(status)
        conditions.mapNotNull { intervalOf(it) }.forEach { lines += it }
        return SolveOutcome.Solutions(exactLines = lines, decimalLines = lines)
    }

    private fun proves(integrand: String, antiderivative: String, variable: String): Boolean {
        val f = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(integrand))
        val bigF = SymjaEngine.toSymjaInput(SymjaEngine.encodeSubscripts(antiderivative))
        val diff = SymjaEngine.evaluateSymbolicCommand(
            "Simplify(D($bigF, $variable) - ($f))",
        ) ?: return false
        val exact = when (diff) {
            is SolveOutcome.Value -> diff.exact.trim()
            is SolveOutcome.Solutions -> diff.exactLines.joinToString()
            else -> return false
        }
        return exact == "0" || exact == "0.0"
    }

    private fun splitDifferential(body: String): Pair<String, String> {
        val match = Regex("""^(.*?)\s*(?:[·×*]\s*)?d\s*([A-Za-z])\s*$""").matchEntire(body.trim())
        if (match != null && match.groupValues[1].isNotBlank()) {
            return match.groupValues[1].trim().removeSurrounding("(", ")") to match.groupValues[2]
        }
        val variable = MathEngine.collectUnknowns(body).firstOrNull { it != "a" } ?: "x"
        return body to variable
    }

    private fun stripConstant(right: String): String {
        return right.replace(Regex("""\+\s*C\s*$"""), "").trim()
    }

    private fun intervalOf(condition: String): String? {
        val compact = condition.replace(" ", "")
        val match = Regex("""^([A-Za-z])(>|≥|>=)0$""").matchEntire(compact) ?: return condition.takeIf { it.isNotBlank() }
        val name = match.groupValues[1]
        val open = match.groupValues[2] == ">"
        return if (open) "$name ∈ (0, +∞)" else "$name ∈ [0, +∞)"
    }
}
