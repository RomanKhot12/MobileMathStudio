package com.example.mobilemathstudio.math.worksheet

import com.example.mobilemathstudio.math.MathEngine
import com.example.mobilemathstudio.math.SolveOutcome
import com.example.mobilemathstudio.settings.NumberDomain

/**
 * Top-to-bottom reactive worksheet evaluator for Experimental MathCAD mode.
 *
 * - Supports variable definitions `a := 5`, `r := 150 cm`, `M := [[1, 2], [3, 4]]`.
 * - Supports function definitions `f(x) := x^2 + a`, `g(x, y) := 2x + y`.
 * - Evaluates cells strictly top-to-bottom (left-to-right on the same row), so editing
 *   a variable above automatically propagates to every formula, system, and graph below.
 */
object WorksheetEngine {

    data class CellInput(
        val id: String,
        val x: Float,
        val y: Float,
        val text: String,
        val isSystem: Boolean = false,
        val equations: List<String> = emptyList(),
    )

    data class Definition(
        val cellId: String,
        val name: String,
        val params: List<String>,
        val rawBody: String,
        val exactDisplay: String,
    )

    data class EvalResult(
        val outcomes: Map<String, SolveOutcome>,
        /** Resolved expressions per cell id so linked graphs stay live when variables change. */
        val resolvedGraphExprs: Map<String, List<String>>,
        val definitions: List<Definition>,
    )

    private val VAR_ASSIGN = Regex("""^\s*([A-Za-z][A-Za-z0-9_]*)\s*:=\s*(.+)$""")
    private val FN_ASSIGN = Regex("""^\s*([A-Za-z][A-Za-z0-9_]*)\s*\(\s*([A-Za-z][A-Za-z0-9_]*(?:\s*,\s*[A-Za-z][A-Za-z0-9_]*)*)\s*\)\s*:=\s*(.+)$""")
    private val RESERVED = setOf(
        "sin", "cos", "tan", "cot", "asin", "acos", "atan",
        "arcsin", "arccos", "arctan", "ln", "log", "sqrt", "abs",
        "exp", "lim", "sum", "det", "transpose", "inv", "trace", "norm", "cross",
        "pi", "e", "i",
    )

    internal data class FnDef(val params: List<String>, val body: String)

    fun evaluateSheet(
        cells: List<CellInput>,
        domain: NumberDomain = NumberDomain.Real,
    ): EvalResult {
        // Group cells within 18px vertically as same row so left-to-right reads naturally.
        val ordered = cells.sortedWith(
            compareBy<CellInput> { kotlin.math.round(it.y / 18f).toInt() }.thenBy { it.x },
        )
        val variables = linkedMapOf<String, String>()
        val functions = linkedMapOf<String, FnDef>()
        val outcomes = linkedMapOf<String, SolveOutcome>()
        val resolvedGraph = linkedMapOf<String, List<String>>()
        val definitions = mutableListOf<Definition>()

        for (cell in ordered) {
            if (cell.isSystem) {
                val filled = cell.equations.map { it.trim() }.filter { it.isNotEmpty() }
                if (filled.size < 2) continue
                val substituted = filled.map { expand(it, variables, functions) }
                resolvedGraph[cell.id] = substituted
                outcomes[cell.id] = MathEngine.solveSystem(substituted)
                continue
            }

            val raw = cell.text.trim()
            if (raw.isEmpty()) continue

            val fnMatch = FN_ASSIGN.matchEntire(raw)
            if (fnMatch != null) {
                val name = fnMatch.groupValues[1]
                val params = fnMatch.groupValues[2].split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val rhsRaw = fnMatch.groupValues[3].trim()
                // Capture current sheet variables outside the parameter list (MathCAD lexical scope).
                val capturedVars = variables.filterKeys { it !in params }
                val resolvedBody = expand(rhsRaw, capturedVars, functions)
                functions[name] = FnDef(params, resolvedBody)
                val sig = "$name(${params.joinToString(", ")}) = $resolvedBody"
                outcomes[cell.id] = SolveOutcome.Value(exact = sig, decimal = null, latex = sig)
                if (params.size == 1 && params.single() == "x") {
                    resolvedGraph[cell.id] = listOf("y = $resolvedBody")
                }
                definitions += Definition(cell.id, name, params, rhsRaw, sig)
                continue
            }

            val varMatch = VAR_ASSIGN.matchEntire(raw)
            if (varMatch != null) {
                val name = varMatch.groupValues[1]
                if (name.lowercase() in RESERVED) {
                    outcomes[cell.id] = SolveOutcome.Error("Cannot redefine '$name'", 0, name.length)
                    continue
                }
                val rhsRaw = varMatch.groupValues[2].trim()
                val substituted = expand(rhsRaw, variables, functions)
                val outcome = evaluateSingle(substituted, domain)
                outcomes[cell.id] = outcome
                val stored = when (outcome) {
                    is SolveOutcome.Value -> outcome.exact
                    else -> substituted
                }
                variables[name] = stored
                definitions += Definition(cell.id, name, emptyList(), rhsRaw, "$name = $stored")
                continue
            }

            // Regular formula, equation, unit calc, or matrix expression on the worksheet.
            val substituted = expand(raw, variables, functions)
            resolvedGraph[cell.id] = listOf(substituted)
            outcomes[cell.id] = evaluateSingle(substituted, domain)
        }

        return EvalResult(
            outcomes = outcomes,
            resolvedGraphExprs = resolvedGraph,
            definitions = definitions,
        )
    }

    /** Evaluates one substituted expression using Units -> Matrix -> CAS (Real or Complex). */
    fun evaluateSingle(expr: String, domain: NumberDomain): SolveOutcome {
        UnitEngine.evaluate(expr)?.let { return it }
        MatrixEngine.evaluate(expr)?.let { return it }
        return if (domain == NumberDomain.Complex) {
            MathEngine.solveComplex(expr)
        } else {
            MathEngine.solve(expr)
        }
    }

    /** Substitutes active sheet functions and variables into [expr] with bounded recursion. */
    internal fun expand(
        expr: String,
        variables: Map<String, String>,
        functions: Map<String, FnDef>,
        depth: Int = 0,
    ): String {
        if (depth >= 8 || (variables.isEmpty() && functions.isEmpty())) return expr
        var current = expr
        if (functions.isNotEmpty()) {
            current = substituteFunctions(current, functions, variables, depth)
        }
        if (variables.isNotEmpty()) {
            current = substituteVariables(current, variables)
        }
        return if (current == expr) current else expand(current, variables, functions, depth + 1)
    }

    private fun substituteFunctions(
        input: String,
        functions: Map<String, FnDef>,
        variables: Map<String, String>,
        depth: Int,
    ): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            if (input[i].isLetter()) {
                val start = i
                while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) i++
                val name = input.substring(start, i)
                val def = functions[name]
                if (def != null && i < input.length && input[i] == '(') {
                    val close = matchingParen(input, i)
                    if (close != null) {
                        val rawArgs = splitArgs(input.substring(i + 1, close))
                        if (rawArgs.size == def.params.size) {
                            val argMap = def.params.zip(rawArgs.map { arg ->
                                expand(arg.trim(), variables, functions, depth + 1)
                            }).toMap()
                            val expanded = substituteVariables(def.body, argMap)
                            sb.append('(').append(expanded).append(')')
                            i = close + 1
                            continue
                        }
                    }
                }
                sb.append(name)
            } else {
                sb.append(input[i])
                i++
            }
        }
        return sb.toString()
    }

    private fun substituteVariables(input: String, variables: Map<String, String>): String {
        if (variables.isEmpty()) return input
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c.isLetter()) {
                val start = i
                while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) i++
                val token = input.substring(start, i)
                val replacement = variables[token]
                // Do not substitute a variable name if followed by '(' (it's a function call)
                // or if preceded by a digit and the token is a unit in a quantity like `5m` when m isn't defined.
                val followedByCall = i < input.length && input[i] == '('
                if (replacement != null && !followedByCall) {
                    val needsParens = !replacement.startsWith("[") && replacement.any { it in "+-*/^ " }
                    if (needsParens) sb.append('(').append(replacement).append(')')
                    else sb.append(replacement)
                } else {
                    sb.append(token)
                }
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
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

    private fun splitArgs(s: String): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        var bracket = 0
        var start = 0
        for (i in s.indices) {
            when (s[i]) {
                '(' -> depth++
                ')' -> depth--
                '[' -> bracket++
                ']' -> bracket--
                ',' -> if (depth == 0 && bracket == 0) {
                    out += s.substring(start, i)
                    start = i + 1
                }
            }
        }
        out += s.substring(start)
        return out
    }
}
