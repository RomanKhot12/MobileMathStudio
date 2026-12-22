package com.example.mobilemathstudio.math

import org.matheclipse.core.eval.ExprEvaluator
import org.matheclipse.core.expression.F
import org.matheclipse.core.interfaces.IExpr
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Symja-backed symbolic engine with ODZ filtering for radical equations
 * and pretty-printed exact / decimal forms.
 */
object SymjaEngine {
    private val evaluator = AtomicReference<ExprEvaluator?>(null)

    /** One ExprEvaluator serves every caller and it is not thread-safe. */
    private val lock = Any()

    /** √ immediately followed by a bare number or identifier. */
    private val BARE_ROOT = Regex("""√(\d+(?:\.\d+)?|[A-Za-z]\w*)""")
    private val BARE_I = Regex("""(?<![A-Za-z])I(?![A-Za-z])""")
    private val BARE_I_PRETTY = Regex("""(?<![A-Za-z])i(?![A-Za-z])""")

    private fun eval(): ExprEvaluator {
        Log4jCallerFix.install()
        return evaluator.updateAndGet { existing ->
            existing ?: ExprEvaluator(/* relaxedSyntax = */ false, /* historySize = */ 64)
        }!!
    }

    val isReady: Boolean get() = evaluator.get() != null

    /**
     * Loads Symja's symbol tables (thousands of classes, seconds on a phone) so
     * the first real solve does not pay for it. Must not run on the main thread.
     */
    fun warmUp() {
        synchronized(lock) {
            runCatching { eval().evaluate("Solve(x^2==4,x)") }
        }
    }

    fun solve(raw: String): SolveOutcome = synchronized(lock) { solveLocked(raw) }

    private fun solveLocked(raw: String): SolveOutcome {
        val source = raw.trim()
        if (source.isBlank()) return SolveOutcome.Error("Empty expression", 0, 0)
        return try {
            if (looksLikeODE(source)) {
                return solveODE(source)
            }
            val encoded = encodeSubscripts(source)
            val symja = toSymjaInput(encoded)
            val outcome = when {
                '=' in encoded -> solveEquation(encoded, symja)
                else -> evaluateExpression(symja)
            }
            decodeOutcomeSubscripts(outcome)
        } catch (t: Throwable) {
            // Never crash the UI — fall back to local engine (avoid recurse into Symja).
            MathEngine.solveLocal(raw)
        }
    }

    fun solveSystem(equations: List<String>, complex: Boolean = false): SolveOutcome =
        synchronized(lock) { solveSystemLocked(equations, complex) }

    private val SUBSCRIPT_BRACE = Regex("""([A-Za-z])_\{([A-Za-z0-9]+)\}""")
    private val SUBSCRIPT_PLAIN = Regex("""([A-Za-z])_([A-Za-z0-9]+)""")
    private val SUBSCRIPT_ENCODED = Regex("""([A-Za-z])qsubq([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)
    private val BASE_LOG_BRACE = Regex("""(?i)\blog_\{([^}]+)\}\(""")
    private val BASE_LOG_PLAIN = Regex("""(?i)\blog_([A-Za-z0-9.]+)\(""")

    private fun normalizeUnicodeSubscripts(raw: String): String {
        val map = mapOf(
            '₀' to '0', '₁' to '1', '₂' to '2', '₃' to '3', '₄' to '4',
            '₅' to '5', '₆' to '6', '₇' to '7', '₈' to '8', '₉' to '9',
        )
        if (raw.none { it in map }) return raw
        val sb = StringBuilder(raw.length + 4)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c in map) {
                sb.append('_')
                while (i < raw.length && raw[i] in map) {
                    sb.append(map.getValue(raw[i]))
                    i++
                }
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    /** Rewrites `log_2(expr)` / `log_{b}(expr)` into Symja `Log(base, expr)` before subscript encoding. */
    fun rewriteBaseLogs(raw: String): String {
        val step1 = BASE_LOG_BRACE.replace(raw) { "Log(${it.groupValues[1]}," }
        return BASE_LOG_PLAIN.replace(step1) { "Log(${it.groupValues[1]}," }
    }

    /** Encodes `z_1` / `z_{12}` as `zqsubq1` / `zqsubq12` because `_` is Blank[] in Symja. */
    fun encodeSubscripts(raw: String): String {
        val normalized = rewriteBaseLogs(normalizeUnicodeSubscripts(raw))
        val step1 = SUBSCRIPT_BRACE.replace(normalized) { "${it.groupValues[1]}qsubq${it.groupValues[2]}" }
        return SUBSCRIPT_PLAIN.replace(step1) { "${it.groupValues[1]}qsubq${it.groupValues[2]}" }
    }

    /** Restores `zqsubq1` back to `z_1` for rendering as a real subscript in answers. */
    fun decodeSubscripts(text: String): String =
        SUBSCRIPT_ENCODED.replace(text) { "${it.groupValues[1]}_${it.groupValues[2]}" }

    private fun solveSystemLocked(equations: List<String>, complex: Boolean): SolveOutcome {
        return try {
            val e = eval()
            val preparedEqs = equations.map { eq ->
                val encoded = encodeSubscripts(eq)
                // Always recognize explicit imaginary unit `i` when other variables exist so
                // `(1+i)z_1 + 2z_2 = 3-i` never treats `i` as a third unknown variable.
                val withI = prepareUserInput(encoded)
                CasSolver.rationalizeDecimalLiterals(withI)
            }
            val symjaEqs = preparedEqs.map { eq -> toSymjaInput(eq) }
            val vars = preparedEqs.flatMap { MathEngine.collectUnknowns(it) }.distinct().sorted()
            if (vars.isEmpty()) return SolveOutcome.Info("No unknowns in system")
            // Exact matrix LinearSolve for any square linear system (real or complex coefficients):
            // guarantees exact Q(i) answers without Symja Solve ever returning recursive `z1 = ... - I*z1`.
            exactLinearSystemSolve(e, symjaEqs, vars, complex)?.let { return it }
            // Powers in real mode make Symja's exact Solve stall on some 3+ var systems.
            // The real Newton search is bounded and checks every residual.
            if (!complex && preparedEqs.any { '^' in it }) {
                NonlinearSystem.solve(preparedEqs, vars)?.let { return decodeOutcomeSubscripts(it) }
            }
            val eqList = symjaEqs.joinToString(",")
            val varList = vars.joinToString(",")
            val solved = runCatching { e.evaluate("Solve({$eqList},{$varList})") }.getOrNull()
            val reduced = if (complex) {
                runCatching { e.evaluate("Reduce(And($eqList),{$varList})") }.getOrNull()
            } else {
                runCatching { e.evaluate("Reduce(And($eqList),{$varList},Reals)") }.getOrNull()
            }

            val sets = formatMultiVarSolutions(solved) + formatMultiVarSolutions(reduced)
            val seen = linkedSetOf<String>()
            val exactLines = mutableListOf<String>()
            val decimalLines = mutableListOf<String>()
            var droppedImaginary = false
            for (set in sets) {
                if (set.isEmpty()) continue
                if (!complex && set.any { !isRealSolution(it.second) }) {
                    droppedImaginary = true
                    continue
                }
                // One variable per line: "x = 2" above "y = 3", never comma-joined.
                val allVarsLower = vars.map { it.lowercase() }
                // Reject incomplete/self-referential rules like `z_1 = 1 + 3i - i*z_1`.
                if (set.any { (_, value) ->
                        val rhsText = value.toString().lowercase()
                        allVarsLower.any { v ->
                            Regex("""(?<![a-z0-9])${Regex.escape(v)}(?![a-z0-9])""").containsMatchIn(rhsText)
                        }
                    }
                ) continue
                val exact = set.map { (name, value) ->
                    val printed = if (complex) algebraicForm(value) else shownRoot(value)
                    "${decodeSubscripts(name)} = ${decodeSubscripts(printed)}"
                }
                if (!complex && exact.any { !prettyIsReal(it.substringAfter('=')) }) {
                    droppedImaginary = true
                    continue
                }
                if (!seen.add(exact.joinToString("\n"))) continue
                if (exactLines.isNotEmpty()) {
                    exactLines += ""
                    decimalLines += ""
                }
                exactLines += exact
                decimalLines += set.map { (name, value) ->
                    val dec = if (complex) {
                        complexDecimal(value) ?: algebraicForm(value)
                    } else {
                        numericOrNull(value) ?: shownValue(value)
                    }
                    "${decodeSubscripts(name)} = ${decodeSubscripts(dec)}"
                }
            }
            if (exactLines.isNotEmpty()) {
                return SolveOutcome.Solutions(
                    exactLines = exactLines,
                    decimalLines = decimalLines.takeIf { it != exactLines },
                    latex = exactLines.filter { it.isNotBlank() }.joinToString("; "),
                )
            }

            if (!complex) {
                NonlinearSystem.solve(preparedEqs, vars)?.let { return decodeOutcomeSubscripts(it) }
                // Symja gave up: try a plain numeric linear solve before reporting failure.
                numericLinearSolve(preparedEqs, vars)?.let { return decodeOutcomeSubscripts(it) }
            }
            SolveOutcome.Info(if (droppedImaginary) SolveMessages.NO_REAL else SolveMessages.NO_SOLUTIONS)
        } catch (_: Throwable) {
            if (!complex) {
                runCatching {
                    val preparedEqs = equations.map { encodeSubscripts(it) }
                    val vars = preparedEqs.flatMap { MathEngine.collectUnknowns(it) }.distinct().sorted()
                    numericLinearSolve(preparedEqs, vars)?.let { decodeOutcomeSubscripts(it) }
                }.getOrNull() ?: SolveOutcome.Error("Could not solve system", 0, 0)
            } else {
                SolveOutcome.Error("Could not solve system", 0, 0)
            }
        }
    }

    /**
     * Exact symbolic linear-system solver over ℚ(i) via Symja's matrix `LinearSolve(A, b)`.
     * Returns null for non-linear, singular, or non-square systems so Solve / NonlinearSystem take over.
     */
    private fun exactLinearSystemSolve(
        e: ExprEvaluator,
        symjaEqs: List<String>,
        vars: List<String>,
        complex: Boolean,
    ): SolveOutcome? = runCatching {
        val n = vars.size
        if (n < 2 || symjaEqs.size != n) return null
        val zeroRules = vars.joinToString(",") { "$it->0" }
        val lowerVars = vars.map { it.lowercase() }
        fun containsAnyVar(exprText: String): Boolean {
            val low = exprText.lowercase()
            return lowerVars.any { v ->
                Regex("""(?<![a-z0-9])${Regex.escape(v)}(?![a-z0-9])""").containsMatchIn(low)
            }
        }

        val matrixRows = ArrayList<String>(n)
        val rhsEntries = ArrayList<String>(n)
        val zeroExprs = ArrayList<String>(n)
        for (eq in symjaEqs) {
            val parts = eq.split("==")
            if (parts.size != 2) return null
            val diff = "Expand((${parts[0]})-(${parts[1]}))"
            val expanded = e.evaluate(diff) ?: return null
            val exprStr = expanded.toString()
            zeroExprs += exprStr
            val row = ArrayList<String>(n)
            for (v in vars) {
                val coeff = e.evaluate("Simplify(D($exprStr, $v))") ?: return null
                val cStr = coeff.toString()
                if (containsAnyVar(cStr)) return null // non-linear!
                row += cStr
            }
            val constTerm = e.evaluate("Simplify(-ReplaceAll($exprStr, {$zeroRules}))") ?: return null
            val bStr = constTerm.toString()
            if (containsAnyVar(bStr)) return null
            // Verify the equation is purely affine: A·v - b - expr == 0
            val recon = vars.indices.joinToString("+") { j -> "(${row[j]})*${vars[j]}" }
            val check = e.evaluate("Simplify(Expand(($recon)-($bStr)-($exprStr)))") ?: return null
            if (!check.isZero) return null
            matrixRows += "{${row.joinToString(",")}}"
            rhsEntries += bStr
        }

        val det = e.evaluate("Simplify(Det({${matrixRows.joinToString(",")}}))") ?: return null
        if (det.isZero) {
            // System IS linear and square with det == 0: never fall through to Newton grid points!
            val aRankExpr = e.evaluate("MatrixRank({${matrixRows.joinToString(",")}})")
            val augRows = matrixRows.indices.map { idx ->
                val inner = matrixRows[idx].removePrefix("{").removeSuffix("}")
                "{$inner,${rhsEntries[idx]}}"
            }
            val augRankExpr = e.evaluate("MatrixRank({${augRows.joinToString(",")}})")
            val rA = aRankExpr?.toIntDefault(-1) ?: -1
            val rAug = augRankExpr?.toIntDefault(-1) ?: -1
            if (rA >= 0 && rAug > rA) {
                return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            }
            // Consistent dependent linear system → infinitely many solutions!
            // Try symbolic parametric form from Symja Solve (e.g. `x = 4 - 2y`), else explicit Info.
            val eqList = symjaEqs.joinToString(",")
            val varList = vars.joinToString(",")
            val depSolved = runCatching { e.evaluate("Solve({$eqList},{$varList})") }.getOrNull()
            val depSets = formatMultiVarSolutions(depSolved)
            val paramLines = depSets.firstOrNull()?.mapNotNull { (name, value) ->
                val rhsText = value.toString().lowercase()
                // Reject self-referential `x = ... x ...`, allow dependent `x = 4 - 2y`.
                if (Regex("""(?<![a-z0-9])${Regex.escape(name.lowercase())}(?![a-z0-9])""").containsMatchIn(rhsText)) {
                    null
                } else {
                    val expandedVal = runCatching { e.evaluate("Expand($value)") }.getOrNull() ?: value
                    val prettyVal = shownValue(expandedVal)
                        .replace(Regex("""(\d)\*([A-Za-zπ(])"""), "$1$2")
                        .replace("*(", "(")
                    "${decodeSubscripts(name)} = ${decodeSubscripts(prettyVal)}"
                }
            }.orEmpty()
            return if (paramLines.isNotEmpty()) {
                val lines = paramLines + SolveMessages.INFINITELY_MANY
                SolveOutcome.Solutions(exactLines = lines, decimalLines = null, latex = lines.joinToString(", "))
            } else {
                SolveOutcome.Info(SolveMessages.INFINITELY_MANY)
            }
        }

        val sol = e.evaluate("Simplify(LinearSolve({${matrixRows.joinToString(",")}},{${rhsEntries.joinToString(",")}}))")
            ?: return null
        if (!sol.isList || sol.size() != n + 1) return null

        val exactLines = mutableListOf<String>()
        val decimalLines = mutableListOf<String>()
        for (i in 0 until n) {
            val value = sol.getAt(i + 1)
            val name = decodeSubscripts(vars[i])
            if (!complex && !isRealSolution(value)) {
                return SolveOutcome.Info(SolveMessages.NO_REAL)
            }
            val shown = decodeSubscripts(if (complex) algebraicForm(value) else shownRoot(value))
            if (!complex && !prettyIsReal(shown)) {
                return SolveOutcome.Info(SolveMessages.NO_REAL)
            }
            val dec = decodeSubscripts(
                if (complex) complexDecimal(value) ?: shown else numericOrNull(value) ?: shown,
            )
            exactLines += "$name = $shown"
            decimalLines += "$name = $dec"
        }
        SolveOutcome.Solutions(
            exactLines = exactLines,
            decimalLines = decimalLines.takeIf { it != exactLines },
            latex = exactLines.joinToString("; "),
        )
    }.getOrNull()

    private fun decodeOutcomeSubscripts(outcome: SolveOutcome): SolveOutcome = when (outcome) {
        is SolveOutcome.Value -> outcome.copy(
            exact = decodeSubscripts(outcome.exact),
            decimal = outcome.decimal?.let(::decodeSubscripts),
            latex = decodeSubscripts(outcome.latex),
        )
        is SolveOutcome.Solutions -> outcome.copy(
            exactLines = outcome.exactLines.map(::decodeSubscripts),
            decimalLines = outcome.decimalLines?.map(::decodeSubscripts),
            latex = decodeSubscripts(outcome.latex),
        )
        else -> outcome
    }

    private fun numericOrNull(value: IExpr): String? = runCatching {
        val n = eval().evaluate("N($value)") ?: return null
        if (n.isSymbol || n.isAST) return null
        formatDecimal(n)
    }.getOrNull()

    /**
     * Independent fallback for any square linear system: builds the Jacobian
     * numerically, solves it by Gaussian elimination with partial pivoting and
     * verifies the residuals — which also rejects non-linear input.
     */
    private fun numericLinearSolve(equations: List<String>, vars: List<String>): SolveOutcome? {
        if (vars.isEmpty() || equations.size < vars.size) return null
        val zeroForms = equations.mapNotNull { raw ->
            val normalized = MathEngine.normalizeForCheck(raw)
            val eq = normalized.indexOf('=')
            if (eq < 0) null else "(${normalized.take(eq)})-(${normalized.substring(eq + 1)})"
        }
        if (zeroForms.size < vars.size) return null

        fun residuals(point: Map<String, Double>): List<Double>? = runCatching {
            zeroForms.map { MathEngine.evaluate(it, point) }
        }.getOrNull()

        val origin = vars.associateWith { 0.0 }
        val base = residuals(origin) ?: return null
        val n = vars.size
        val matrix = Array(n) { DoubleArray(n + 1) }
        for (row in 0 until n) matrix[row][n] = -base[row]
        for (col in 0 until n) {
            val shifted = residuals(origin + (vars[col] to 1.0)) ?: return null
            for (row in 0 until n) matrix[row][col] = shifted[row] - base[row]
        }

        // Gaussian elimination with partial pivoting.
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) {
                if (abs(matrix[row][col]) > abs(matrix[pivot][col])) pivot = row
            }
            if (abs(matrix[pivot][col]) < 1e-12) return null
            val tmp = matrix[col]
            matrix[col] = matrix[pivot]
            matrix[pivot] = tmp
            for (row in 0 until n) {
                if (row == col) continue
                val factor = matrix[row][col] / matrix[col][col]
                if (factor == 0.0) continue
                for (k in col..n) matrix[row][k] -= factor * matrix[col][k]
            }
        }

        val solution = vars.indices.associate { i -> vars[i] to matrix[i][n] / matrix[i][i] }
        if (solution.values.any { !it.isFinite() }) return null
        // Guards against silently "solving" a non-linear system.
        val check = residuals(solution) ?: return null
        val tolerance = 1e-6 * (1.0 + base.maxOf { abs(it) })
        if (check.any { abs(it) > tolerance }) return null

        val exact = vars.map { name -> "$name = ${NonlinearSystem.exactish(solution.getValue(name))}" }
        val decimal = vars.map { name -> "$name = ${MathEngine.formatNumber(solution.getValue(name))}" }
        return SolveOutcome.Solutions(
            exactLines = exact,
            decimalLines = decimal.takeIf { it != exact },
        )
    }

    private fun looksLikeODE(source: String): Boolean {
        val s = source.replace(" ", "")
        return s.contains("y'") || s.contains("y''") || s.contains("y'''") ||
            s.contains("dy/dx", ignoreCase = true) ||
            s.contains("d^2y/dx^2", ignoreCase = true) ||
            s.contains("d2y/dx2", ignoreCase = true) ||
            Regex("""d\^\d+y/dx\^\d+""", RegexOption.IGNORE_CASE).containsMatchIn(s) ||
            s.startsWith("DSolve", ignoreCase = true)
    }

    private fun solveODE(raw: String): SolveOutcome {
        val e = eval()
        val prepared = prepareODE(raw)
        val result = runCatching {
            e.evaluate(prepared)
        }.getOrNull() ?: return SolveOutcome.Error("ODE solve failed", 0, raw.length)
        val exact = pretty(result)
            .replace("C(1)", "C₁")
            .replace("C(2)", "C₂")
            .replace("C(3)", "C₃")
            .replace("C[1]", "C₁")
            .replace("C[2]", "C₂")
        return SolveOutcome.Solutions(
            exactLines = listOf(exact),
            decimalLines = null,
            latex = exact,
        )
    }

    private fun prepareODE(raw: String): String {
        if (raw.trim().startsWith("DSolve", ignoreCase = true)) {
            return toSymjaInput(raw)
        }
        var s = raw.trim()
            .replace("−", "-")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("π", "Pi")
        // Higher-order primes first
        s = s.replace("y'''", "D(y(x),{x,3})")
        s = s.replace("y''", "D(y(x),{x,2})")
        s = s.replace("y'", "D(y(x),x)")
        s = s.replace(Regex("""(?i)d\^3y/dx\^3"""), "D(y(x),{x,3})")
        s = s.replace(Regex("""(?i)d\^2y/dx\^2"""), "D(y(x),{x,2})")
        s = s.replace(Regex("""(?i)d2y/dx2"""), "D(y(x),{x,2})")
        s = s.replace(Regex("""(?i)dy/dx"""), "D(y(x),x)")
        // Bare y → y(x) when not already y(
        s = s.replace(Regex("""\by\b(?!\s*\()"""), "y(x)")
        s = insertImplicitMul(s.replace(" ", ""))
        if ('=' in s) {
            val i = s.indexOf('=')
            s = "(${s.take(i)})==(${s.substring(i + 1)})"
        }
        return "DSolve($s, y(x), x)"
    }

    /** One entry per solution set: `[[x to -11/9, y to -11/9]]`. */
    private fun formatMultiVarSolutions(expr: IExpr?): List<List<Pair<String, IExpr>>> {
        if (expr == null || expr.isFalse) return emptyList()
        val out = mutableListOf<List<Pair<String, IExpr>>>()

        fun binding(node: IExpr): Pair<String, IExpr>? = when {
            node.isRule || node.isRuleDelayed -> pretty(node.first()) to node.second()
            node.isAST && node.head() == F.Equal && node.first().isSymbol ->
                pretty(node.first()) to node.second()
            else -> null
        }

        fun walk(node: IExpr) {
            when {
                // size() counts the head, so the last argument is size() - 1.
                node.isList -> {
                    val bindings = mutableListOf<Pair<String, IExpr>>()
                    var allBindings = true
                    for (i in 1 until node.size()) {
                        val child = node.getAt(i)
                        val bound = binding(child)
                        if (bound != null) {
                            bindings += bound
                        } else {
                            allBindings = false
                            walk(child)
                        }
                    }
                    if (allBindings && bindings.isNotEmpty()) out += bindings
                }
                node.isAST && node.head() == F.Or -> {
                    for (i in 1 until node.size()) walk(node.getAt(i))
                }
                node.isAST && node.head() == F.And -> {
                    val parts = mutableListOf<Pair<String, IExpr>>()
                    for (i in 1 until node.size()) {
                        binding(node.getAt(i))?.let { parts += it }
                    }
                    if (parts.isNotEmpty()) out += parts
                }
                else -> binding(node)?.let { out += listOf(it) }
            }
        }
        walk(expr)
        return out
    }

    /** Plain numbers, roots, π and fractions are handled locally without touching Symja. */
    fun toDecimal(exact: String): String? {
        localDecimal(exact)?.let { return it }
        return synchronized(lock) {
            try {
                val n = eval().evaluate("N(${toSymjaInput(exact)})")
                if (n == null || n.isAST || n.isSymbol) null
                else formatDecimal(n)
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun localDecimal(exact: String): String? {
        val source = MathEngine.normalizeForCheck(exact)
        if (source.isEmpty() || MathEngine.collectUnknowns(source).isNotEmpty()) return null
        return try {
            MathEngine.formatNumber(MathEngine.evaluate(source, emptyMap()))
        } catch (_: Exception) {
            null
        }
    }

    /**
     * The value written out with [digits] significant digits — how the long-number
     * viewer gets more of π, e or a root once the reader scrolls that far.
     */
    fun highPrecision(exact: String, digits: Int): String? = synchronized(lock) {
        highPrecisionLocked(exact, digits)
    }

    private fun highPrecisionLocked(exact: String, digits: Int): String? {
        return try {
            val e = eval()
            val wanted = digits.coerceIn(2, 4000)
            val n = e.evaluate("N(${toSymjaInput(exact)}, $wanted)")
                ?: e.evaluate("N(${toSymjaInput(exact)})")
                ?: return null
            if (n.isSymbol) return null
            sanitizeNumeric(n.toString())
        } catch (_: Throwable) {
            null
        }
    }

    /** Drops CAS decorations (` backticks, *^ scientific form) so BigDecimal can parse it. */
    internal fun sanitizeNumeric(raw: String): String? {
        var s = raw.trim().replace("`", "").replace(" ", "")
        if (s.isEmpty() || s == "Null" || s == "Indeterminate") return null
        val sci = Regex("""^([+-]?\d+(?:\.\d+)?)(?:\*\^|\*10\^)([+-]?\d+)$""")
        sci.matchEntire(s)?.let { match ->
            val mantissa = match.groupValues[1]
            val exp = match.groupValues[2].toInt()
            return java.math.BigDecimal(mantissa).scaleByPowerOfTen(exp).toPlainString()
        }
        return s.takeIf { it.any { ch -> ch.isDigit() } }
    }

    private fun evaluateExpression(symja: String): SolveOutcome {
        val e = eval()
        val simplified = e.evaluate("Simplify($symja)") ?: e.evaluate(symja)
            ?: return SolveOutcome.Error("Cannot evaluate")
        if (!DomainContract.isStrictlyRealExpr(simplified, e)) {
            return SolveOutcome.Info(SolveMessages.NO_REAL)
        }
        val exact = DomainContract.cleanImaginaryZeros(shownValue(simplified))
        if (!DomainContract.isStrictlyRealText(exact)) {
            return SolveOutcome.Info(SolveMessages.NO_REAL)
        }
        val decimal = runCatching {
            val n = e.evaluate("N($symja)") ?: return@runCatching null
            if (!DomainContract.isStrictlyRealExpr(n, e)) null else formatDecimal(n)
        }.getOrNull()
        return SolveOutcome.Value(exact = exact, decimal = decimal, latex = exact)
    }

    private fun solveEquation(raw: String, symjaEq: String): SolveOutcome {
        val e = eval()
        val variable = MathEngine.collectUnknowns(raw).singleOrNull() ?: "x"
        // Prefer Reduce for domain-aware solutions; fall back to Solve.
        val reduced = runCatching {
            e.evaluate("Reduce($symjaEq, $variable, Reals)")
        }.getOrNull()
        if (reduced != null) {
            if (reduced.isTrue) {
                return InequalityDomainSolver.domainForIdentity(variable, raw)
            }
            if (reduced.isFalse) {
                val complex = runCatching { e.evaluate("Solve($symjaEq, $variable)") }.getOrNull()
                val hasComplex = extractSolutions(complex).any { !isRealSolution(it) }
                return SolveOutcome.Info(if (hasComplex) SolveMessages.NO_REAL else SolveMessages.NO_SOLUTIONS)
            }
        }
        val solved = runCatching {
            e.evaluate("Solve($symjaEq, $variable)")
        }.getOrNull()

        val candidates = extractSolutions(reduced) + extractSolutions(solved)
        val unique = linkedSetOf<String>()
        val exactLines = mutableListOf<String>()
        val decimalLines = mutableListOf<String>()
        var droppedImaginary = false

        for (cand in candidates) {
            val key = pretty(cand)
            if (!unique.add(key)) continue
            val parametric = isParametric(cand)
            if (!parametric && !isRealSolution(cand)) {
                droppedImaginary = true
                continue
            }
            if (!parametric && !satisfiesOriginal(raw, cand, variable)) continue
            val shown = shownRoot(cand)
            if (!prettyIsReal(shown)) {
                droppedImaginary = true
                continue
            }
            exactLines += "$variable = $shown"
            if (!parametric) {
                runCatching {
                    decimalLines += "$variable = ${formatDecimal(e.evaluate("N($cand)")!!)}"
                }
            }
        }

        // Pattern-based trig fallback if Symja returns empty / numeric-only mess
        if (exactLines.isEmpty()) {
            TrigSymbolic.solve(raw)?.let { return it }
            RadicalSymbolic.solve(raw)?.let { return it }
            CasSolver.solve(raw)?.let { return it }
            return SolveOutcome.Info(if (droppedImaginary) SolveMessages.NO_REAL else SolveMessages.NO_SOLUTIONS)
        }

        // If trig pattern applies and gives cleaner symbolic form, prefer it
        TrigSymbolic.solve(raw)?.let { trig ->
            if (trig is SolveOutcome.Solutions && looksNumericHeavy(exactLines)) return trig
        }
        RadicalSymbolic.solve(raw)?.let { rad ->
            if (rad is SolveOutcome.Solutions) return rad
        }

        return SolveOutcome.Solutions(
            exactLines = exactLines,
            decimalLines = decimalLines.takeIf { it.size == exactLines.size },
            latex = exactLines.joinToString(", "),
        )
    }

    private fun isParametric(expr: IExpr): Boolean {
        val s = expr.toString()
        return "C(" in s || "C[" in s || s.contains("Period") || s.contains("Element")
    }

    private fun looksNumericHeavy(lines: List<String>): Boolean =
        lines.any { line ->
            line.contains(Regex("""\d+\.\d{3,}"""))
        }

    /**
     * Equations are solved over the reals: x² = -1 must read "no solutions"
     * rather than handing a school student ±i. Symbolic families (2πk + …)
     * cannot be evaluated numerically and are kept.
     */
    /**
     * Real mode is strictly closed: delegates to [DomainContract.isStrictlyRealExpr]
     * as the single source of truth across equations, expressions, and systems.
     */
    private fun isRealSolution(candidate: IExpr): Boolean =
        DomainContract.isStrictlyRealExpr(candidate, eval())

    /** Right-hand side after pretty-printing. Delegates to [DomainContract.isStrictlyRealText]. */
    private fun prettyIsReal(value: String): Boolean = DomainContract.isStrictlyRealText(value)

    /** Equation and system roots. A machine float from a decimal coefficient becomes a fraction. */
    private fun shownRoot(expr: IExpr): String {
        val printed = pretty(expr)
        if ('.' !in printed) return shownValue(expr)
        val rational = runCatching { eval().evaluate("Together(Rationalize($expr, 0))") }.getOrNull()
            ?: runCatching { eval().evaluate("Together(Rationalize($expr))") }.getOrNull()
        if (rational != null) {
            val better = shownValue(rational)
            if ('.' !in better) return better
        }
        return shownValue(expr)
    }

    private fun shownValue(expr: IExpr): String {
        val printed = pretty(expr)
        val needsCanonical = '.' in printed || ('*' in printed && '/' in printed) || "Complex" in printed
        val canonical = if (!needsCanonical) {
            printed
        } else {
            val exact = runCatching { eval().evaluate("Together(Cancel(Simplify($expr)))") }.getOrNull()
            if (exact != null) pretty(exact) else printed
        }
        return CasSolver.restoreFractions(NonlinearSystem.foldUnitFractions(canonical))
    }

    private fun satisfiesOriginal(raw: String, candidate: IExpr, variable: String): Boolean {
        return try {
            val e = eval()
            val expr = toSymjaInput(raw)
            val parts = expr.split("==")
            if (parts.size != 2) return true
            val check = e.evaluate("ReplaceAll((${parts[0]})-(${parts[1]}), $variable->$candidate)")
            val num = e.evaluate("N($check)")
            val okEq = num != null && !num.isAST && abs(num.evalDouble()) < 1e-6

            // Also enforce if equation is Sqrt(a)==b then b>=0
            val rhsNonNeg = if (parts[0].trim().startsWith("Sqrt(") || raw.contains("√")) {
                val rhs = e.evaluate("ReplaceAll((${parts[1]}), $variable->$candidate)")
                val rhsN = e.evaluate("N($rhs)")
                rhsN != null && !rhsN.isAST && rhsN.evalDouble() >= -1e-9
            } else {
                true
            }
            // Log ODZ: every Log argument must be positive.
            val logOk = runCatching {
                val logs = e.evaluate("Cases($expr, Log(u_) | Log(b_, u_), {0, Infinity})")
                if (logs == null || logs.size() <= 1) true
                else {
                    var ok = true
                    for (i in 1 until logs.size()) {
                        val node = logs.getAt(i)
                        val arg = if (node.size() >= 3) node.second() else node.first()
                        val v = e.evaluate("N(ReplaceAll($arg, $variable->$candidate))")
                        if (v == null || v.isAST || v.evalDouble() <= 1e-12) ok = false
                    }
                    ok
                }
            }.getOrDefault(true)
            okEq && rhsNonNeg && logOk
        } catch (_: Throwable) {
            // If check fails open, keep candidate only when numeric residual is ok via local engine
            try {
                val xVal = candidate.evalDouble()
                val normalized = MathEngine.normalizeForCheck(raw)
                val eq = normalized.indexOf('=')
                if (eq < 0) return true
                val left = normalized.take(eq)
                val right = normalized.substring(eq + 1)
                val l = MathEngine.evaluate(left, mapOf(variable to xVal))
                val r = MathEngine.evaluate(right, mapOf(variable to xVal))
                abs(l - r) < 1e-6
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun extractSolutions(expr: IExpr?): List<IExpr> {
        if (expr == null || expr.isFalse) return emptyList()
        val out = mutableListOf<IExpr>()
        fun walk(node: IExpr) {
            when {
                // size() counts the head, so the last argument is size() - 1.
                node.isList -> {
                    for (i in 1 until node.size()) walk(node.getAt(i))
                }
                node.isAST && node.head().toString() == "ConditionalExpression" && node.size() >= 2 -> {
                    walk(node.first())
                }
                node.isRule || node.isRuleDelayed -> {
                    val rhs = node.second()
                    if (rhs.isAST && rhs.head().toString() == "ConditionalExpression" && rhs.size() >= 2) {
                        out += rhs.first()
                    } else {
                        out += rhs
                    }
                }
                node.isAST && node.head() == F.Or -> {
                    for (i in 1 until node.size()) walk(node.getAt(i))
                }
                node.isAST && node.head() == F.And -> {
                    for (i in 1 until node.size()) walk(node.getAt(i))
                }
                node.isAST && node.head() == F.Equal -> {
                    // x == value
                    if (node.first().isSymbol) out += node.second()
                }
                else -> Unit
            }
        }
        walk(expr)
        return out
    }

    private fun pretty(expr: IExpr): String {
        var s = expr.toString()
            // Order matters: ComplexInfinity must not become "Complex∞".
            .replace("ComplexInfinity", "∞")
            .replace("DirectedInfinity", "∞")
            .replace("Indeterminate", "undefined")
            .replace("Pi", "π")
            .replace("Infinity", "∞")
            .replace("Sqrt", "√")
            .replace("==", "=")
        // Imaginary unit: I*2 → 2i, bare I → i.
        s = s.replace(Regex("""\bI\*(\d+(?:\.\d+)?)"""), "$1i")
            .replace(Regex("""\bI\b"""), "i")
        // C(1) → k
        s = s.replace(Regex("""C\((\d+)\)"""), "k")
            .replace(Regex("""C\[(\d+)]"""), "k")
        // Clean raw Symja ConditionalExpression(body, Element(k, Integers)) → `body, k ∈ ℤ`
        s = formatConditionalExpression(s)
        return s
    }

    private fun formatConditionalExpression(raw: String): String {
        val m = Regex("""^ConditionalExpression[\[(](.+),\s*(.+)[)\]]$""").matchEntire(raw.trim())
            ?: return raw
        var body = m.groupValues[1].trim()
        val cond = m.groupValues[2].trim()
        // Tidy multiplication stars: `2*π*k` / `2*k*π` → `2πk`, `π*k` → `πk`, `2*π` → `2π`
        body = body
            .replace(Regex("""(\d+)\*k\*π"""), "$1πk")
            .replace(Regex("""(\d+)\*π\*k"""), "$1πk")
            .replace(Regex("""(\d+)\*π"""), "$1π")
            .replace("π*k", "πk")
            .replace("k*π", "πk")
            .replace(Regex("""(\d+)\*([A-Za-zπ])"""), "$1$2")
        val suffix = if (cond.contains("Integers", ignoreCase = true) || cond.contains("ℤ")) {
            ", k ∈ ℤ"
        } else {
            ""
        }
        return "$body$suffix"
    }

    private fun formatDecimal(expr: IExpr): String {
        val d = expr.evalDouble()
        return MathEngine.formatNumber(d)
    }

    /** Convert app keyboard syntax into Symja input. */
    fun toSymjaInput(raw: String): String {
        var s = raw.trim()
            .replace(":=", "=")
            .replace("≡", "=")
            .replace("÷", "/")
            .replace("×", "*")
            .replace("·", "*")
            .replace("−", "-")
            .replace("π", "Pi")
            .replace("∞", "Infinity")
            .replace("√(", "Sqrt(")
            .replace("asin(", "ArcSin(")
            .replace("acos(", "ArcCos(")
            .replace("atan(", "ArcTan(")
            .replace("arcsin(", "ArcSin(")
            .replace("arccos(", "ArcCos(")
            .replace("arctan(", "ArcTan(")
            .replace("log(", "Log(10,")
            .replace("ln(", "Log(")
            .replace("conj(", "Conjugate(")
            .replace(" ", "")
        // Bare radicals (√55, √x) need explicit grouping or Symja reads "Sqrt55".
        s = BARE_ROOT.replace(s) { m -> "Sqrt(${m.groupValues[1]})" }
        s = s.replace("√", "Sqrt")
        s = rewriteTrigPowers(s)
        s = wrapAbsBars(s)
        s = rewriteEuler(s)
        // Implicit multiplication insertion for Symja parser safety
        s = insertImplicitMul(s)
        if ('=' in s) {
            val i = s.indexOf('=')
            s = "(${s.take(i)})==(${s.substring(i + 1)})"
        }
        return s
    }

    /** Rewrites `sin^2(x)` and `sin^(2)(x)` → `(sin(x))^2` so Symja parses function powers cleanly. */
    private fun rewriteTrigPowers(input: String): String {
        val pattern = Regex("""(?i)\b(sin|cos|tan|cot|ln|log)\^\(?([+-]?\d+(?:\.\d+)?)\)?\(""")
        var s = input
        while (true) {
            val m = pattern.find(s) ?: return s
            val open = m.range.last
            var depth = 0
            var close = -1
            for (i in open until s.length) {
                when (s[i]) {
                    '(' -> depth++
                    ')' -> {
                        depth--
                        if (depth == 0) {
                            close = i
                            break
                        }
                    }
                }
            }
            if (close < 0) return s
            val fn = m.groupValues[1]
            val exp = m.groupValues[2]
            val arg = s.substring(open + 1, close)
            s = s.substring(0, m.range.first) + "($fn($arg))^$exp" + s.substring(close + 1)
        }
    }

    /** `|2x-5|` → `Abs(2x-5)`, including nested bars. */
    private fun wrapAbsBars(input: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            if (input[i] == '|') {
                var j = i + 1
                var depth = 0
                while (j < input.length) {
                    when (input[j]) {
                        '(' -> depth++
                        ')' -> depth--
                        '|' -> if (depth == 0) break
                    }
                    j++
                }
                if (j < input.length && input[j] == '|') {
                    sb.append("Abs(").append(wrapAbsBars(input.substring(i + 1, j))).append(")")
                    i = j + 1
                    continue
                }
            }
            sb.append(input[i])
            i++
        }
        return sb.toString()
    }

    /** Bare Euler `e` → Symja `E`, without touching `exp` or scientific `2e-3`. */
    private fun rewriteEuler(input: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            val euler = (c == 'e' || c == 'E') &&
                (i == 0 || !input[i - 1].isLetterOrDigit()) &&
                (i + 1 >= input.length || !input[i + 1].isLetterOrDigit())
            if (euler) {
                val scientific = i > 0 && input[i - 1].isDigit() &&
                    (input.getOrNull(i + 1) == '+' || input.getOrNull(i + 1) == '-' ||
                        input.getOrNull(i + 1)?.isDigit() == true)
                if (!scientific) {
                    sb.append('E')
                    i++
                    continue
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun insertImplicitMul(input: String): String {
        val sb = StringBuilder()
        for (i in input.indices) {
            val c = input[i]
            sb.append(c)
            val n = input.getOrNull(i + 1) ?: break
            if (needsProduct(c, n)) sb.append('*')
        }
        return sb.toString()
    }

    /**
     * Juxtaposition means multiplication only *between* tokens. Splitting a
     * multi-digit literal (55 → 5*5) or an identifier is never correct.
     */
    private fun needsProduct(c: Char, n: Char): Boolean {
        val endsValue = c.isLetterOrDigit() || c == ')' || c == ']' || c == '!'
        val startsValue = n.isLetterOrDigit() || n == '(' || n == '['
        if (!endsValue || !startsValue) return false
        if (c.isDigit() && n.isDigit()) return false
        if (c.isLetter()) return false
        return true
    }

    /**
     * `ix` is the product of the imaginary unit and `x`, not a variable named ix.
     * Function names (`sin`, `integral`, …) are left whole.
     */
    fun prepareUserInput(raw: String): String =
        promoteImaginaryUnit(splitImaginaryProducts(rewriteRuAliases(raw)))

    /** Textbook aliases, longest first, and only as whole words. */
    internal fun rewriteRuAliases(raw: String): String {
        var text = raw
        val aliases = listOf(
            "arctg" to "arctan",
            "arcctg" to "arccot",
            "tg" to "tan",
            "ctg" to "cot",
            "lg" to "log",
            "sh" to "sinh",
            "ch" to "cosh",
            "th" to "tanh",
        )
        for ((alias, replacement) in aliases) {
            text = Regex("""(?<![A-Za-z\\])$alias(?![A-Za-z])""").replace(text, replacement)
        }
        return text
    }

    fun hasImaginaryUnit(prepared: String): Boolean = BARE_I.containsMatchIn(prepared)

    private val RESERVED_WORDS = setOf(
        "sin", "cos", "tan", "cot", "asin", "acos", "atan",
        "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "ln", "log", "sqrt", "abs", "exp", "lim", "sum",
        "min", "max", "in", "int", "inv",
        "integral", "infinity", "pi", "im", "re", "arg",
    )

    // Space-separated implicit products with the imaginary unit `i`:
    //   forward: `i z_1`, `3i z_2`, `i x`, `i (x+1)`, `i 2`, `i √2` -> `...i*...`
    //   reverse: `z_1 i`, `x i`, `a_n i`, `(x+1) i`                  -> `...*i`
    private val I_SPACE_RIGHT = Regex("""(?<![A-Za-z_])([iI])\s+(?=[A-Za-z0-9(√\[])""")
    private val LEFT_SPACE_I = Regex("""(?<=[A-Za-z0-9_)\]])\s+([iI])(?![A-Za-z0-9_])""")

    internal fun splitImaginaryProducts(raw: String): String {
        var spaced = I_SPACE_RIGHT.replace(raw) { "${it.groupValues[1]}*" }
        spaced = LEFT_SPACE_I.replace(spaced) { "*${it.groupValues[1]}" }
        val sb = StringBuilder(spaced.length + 8)
        var i = 0
        while (i < spaced.length) {
            val c = spaced[i]
            val prev = if (i > 0) spaced[i - 1] else null
            val boundary = prev == null || (!prev.isLetter() && prev != '_')
            if (boundary && (c == 'i' || c == 'I')) {
                var j = i + 1
                while (j < spaced.length && (spaced[j].isLetterOrDigit() || spaced[j] == '_' || spaced[j] == '{' || spaced[j] == '}')) {
                    if (spaced[j] == '{' || spaced[j] == '}') {
                        if (j > i + 1 && spaced[j - 1] == '_' || spaced.substring(i, j).contains('{')) {
                            j++
                            continue
                        }
                        break
                    }
                    j++
                }
                val token = spaced.substring(i, j)
                if (token.lowercase() in RESERVED_WORDS) {
                    sb.append(token)
                    i = j
                    continue
                }
                val needLeadingMul = prev != null && (prev.isDigit() || prev == ')')
                if (j > i + 1 && spaced[i + 1].isLetter()) {
                    if (needLeadingMul) sb.append('*')
                    sb.append(c).append('*').append(spaced.substring(i + 1, j))
                    i = j
                    continue
                }
                val next = spaced.getOrNull(i + 1)
                if (next != null && (next.isDigit() || next == '(' || next == '√')) {
                    if (needLeadingMul) sb.append('*')
                    sb.append(c).append('*')
                    i++
                    continue
                }
                if (needLeadingMul) {
                    sb.append('*').append(c)
                    i++
                    continue
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    fun solveComplex(raw: String): SolveOutcome = synchronized(lock) {
        val source = raw.trim()
        if (source.isBlank()) return SolveOutcome.Error("Empty expression", 0, 0)
        val encoded = encodeSubscripts(source)
        val prepared = prepareUserInput(encoded)
        val exactPrepared = if ('=' in prepared) CasSolver.rationalizeDecimalLiterals(prepared) else prepared
        val symja = toSymjaInput(exactPrepared)
        val e = eval()
        if ('=' !in exactPrepared) {
            val value = runCatching { e.evaluate("Simplify(Expand($symja))") }.getOrNull()
                ?: runCatching { e.evaluate(symja) }.getOrNull()
                ?: return SolveOutcome.Error("Cannot evaluate")
            val exact = decodeSubscripts(algebraicForm(value))
            val decimal = complexDecimal(value)?.let(::decodeSubscripts)
            return SolveOutcome.Value(exact = exact, decimal = decimal, latex = exact)
        }
        val variable = MathEngine.collectUnknowns(exactPrepared).singleOrNull() ?: "x"
        // Exact Solve / Reduce first. N() is only the decimal column, never the answer.
        val solved = runCatching { e.evaluate("Solve(Rationalize($symja, 0), $variable)") }.getOrNull()
            ?.takeIf { extractSolutions(it).isNotEmpty() }
            ?: runCatching { e.evaluate("Solve($symja, $variable)") }.getOrNull()
        var roots = extractSolutions(solved)
        if (roots.isEmpty()) {
            val reduced = runCatching { e.evaluate("Reduce($symja, $variable)") }.getOrNull()
            roots = extractSolutions(reduced)
        }
        if (roots.isEmpty()) {
            solveComplexTranscendental(exactPrepared, variable, e)?.let { return it }
            return SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        }
        val displayVar = decodeSubscripts(variable)
        val exactLines = mutableListOf<String>()
        val decimalLines = mutableListOf<String>()
        val seen = linkedSetOf<String>()
        for (root in roots) {
            var shown = DomainContract.cleanImaginaryZeros(decodeSubscripts(algebraicForm(root)))
            val hasInverseTrig = shown.contains("arcsin(") || shown.contains("arccos(")
            val hasParamK = isParametric(root) || Regex("""(?<![A-Za-hj-z])k(?![A-Za-z])""").containsMatchIn(shown)
            if (hasInverseTrig && !hasParamK) {
                shown = "$shown + 2πk, k ∈ ℤ"
            } else if (hasParamK && "k ∈ ℤ" !in shown) {
                shown = "$shown, k ∈ ℤ"
            }
            val line = "$displayVar = $shown"
            if (!seen.add(line)) continue
            exactLines += line
            val dec = complexDecimal(root)?.let { DomainContract.cleanImaginaryZeros(decodeSubscripts(it)) } ?: shown
            decimalLines += "$displayVar = $dec"
        }
        SolveOutcome.Solutions(
            exactLines = exactLines,
            decimalLines = decimalLines.takeIf { it != exactLines },
            latex = exactLines.joinToString(", "),
        )
    }

    /**
     * Exact closed-form complex solutions for elementary transcendental equations
     * where Symja's `Solve`/`Reduce` can return empty:
     * - `e^x = c` (`c < 0`) → `x = iπ` (or `ln(|c|) + iπ`)
     * - `sin(x) = c` (`|c| > 1`) → `x = ±π/2 ± i·ln(|c| + √(c² - 1))`
     * - `cos(x) = c` (`|c| > 1`) → `x = (0 or π) ± i·ln(|c| + √(c² - 1))`
     */
    private fun solveComplexTranscendental(raw: String, variable: String, e: ExprEvaluator): SolveOutcome? {
        val compact = raw.replace(" ", "").replace("−", "-")
        val eqIdx = compact.indexOf('=')
        if (eqIdx <= 0) return null
        val lhs = compact.take(eqIdx)
        val rhs = compact.substring(eqIdx + 1)
        val cVal = runCatching { MathEngine.evaluate(MathEngine.normalizeForCheck(rhs), emptyMap()) }.getOrNull()
            ?: return null
        if (!cVal.isFinite()) return null
        val displayVar = decodeSubscripts(variable)
        val sRhs = toSymjaInput(rhs)

        // 1) e^x = c with c < 0  (e.g. e^x = -1 -> x = iπ)
        if (lhs.equals("e^$variable", ignoreCase = true) || lhs.equals("exp($variable)", ignoreCase = true)) {
            if (cVal < 0.0) {
                val root = e.evaluate("Simplify(Log($sRhs))") ?: return null
                val shown = DomainContract.cleanImaginaryZeros(decodeSubscripts(algebraicForm(root)))
                val dec = complexDecimal(root)?.let { DomainContract.cleanImaginaryZeros(decodeSubscripts(it)) } ?: shown
                val exactLine = "$displayVar = $shown"
                val decLine = "$displayVar = $dec"
                return SolveOutcome.Solutions(
                    exactLines = listOf(exactLine),
                    decimalLines = listOf(decLine).takeIf { it != listOf(exactLine) },
                    latex = exactLine,
                )
            }
        }

        // 2) sin(x) = c with |c| > 1  (e.g. sin(x) = 2 -> π/2 ± i·ln(2 + √3))
        if (lhs.equals("sin($variable)", ignoreCase = true) && abs(cVal) > 1.0 + 1e-9) {
            val baseAngle = if (cVal > 0) "Pi/2" else "-Pi/2"
            val absC = if (cVal > 0) sRhs else "-($sRhs)"
            val r1 = e.evaluate("Simplify($baseAngle - I*Log(($absC) + Sqrt(($absC)^2 - 1)))") ?: return null
            val r2 = e.evaluate("Simplify($baseAngle + I*Log(($absC) + Sqrt(($absC)^2 - 1)))") ?: return null
            return formatComplexRootList(displayVar, listOf(r1, r2))
        }

        // 3) cos(x) = c with |c| > 1  (e.g. cos(x) = 2 -> ±i·ln(2 + √3))
        if (lhs.equals("cos($variable)", ignoreCase = true) && abs(cVal) > 1.0 + 1e-9) {
            val baseAngle = if (cVal > 0) "0" else "Pi"
            val absC = if (cVal > 0) sRhs else "-($sRhs)"
            val r1 = e.evaluate("Simplify($baseAngle - I*Log(($absC) + Sqrt(($absC)^2 - 1)))") ?: return null
            val r2 = e.evaluate("Simplify($baseAngle + I*Log(($absC) + Sqrt(($absC)^2 - 1)))") ?: return null
            return formatComplexRootList(displayVar, listOf(r1, r2))
        }
        return null
    }

    private fun formatComplexRootList(displayVar: String, roots: List<IExpr>): SolveOutcome.Solutions {
        val exactLines = mutableListOf<String>()
        val decLines = mutableListOf<String>()
        for (r in roots) {
            val shown = DomainContract.cleanImaginaryZeros(decodeSubscripts(algebraicForm(r)))
            val dec = complexDecimal(r)?.let { DomainContract.cleanImaginaryZeros(decodeSubscripts(it)) } ?: shown
            exactLines += "$displayVar = $shown"
            decLines += "$displayVar = $dec"
        }
        return SolveOutcome.Solutions(
            exactLines = exactLines,
            decimalLines = decLines.takeIf { it != exactLines },
            latex = exactLines.joinToString(", "),
        )
    }

    /**
     * A bare `i` is the imaginary unit when the equation is in another
     * variable, or when the input is an expression (`i^3`). If `i` is the
     * only unknown in an equation, it stays a variable.
     */
    private fun promoteImaginaryUnit(raw: String): String {
        val letters = Regex("""[A-Za-z]+""").findAll(raw).map { it.value }.toSet()
        val functions = setOf(
            "sin", "cos", "tan", "cot", "asin", "acos", "atan",
            "ln", "log", "sqrt", "abs", "re", "im", "arg",
        )
        val names = letters.filter { it.lowercase() !in functions && it != "i" && it != "I" }
        val iIsUnit = names.isNotEmpty() || '=' !in raw
        if (!iIsUnit) return raw
        return Regex("""(?<![A-Za-z])i(?![A-Za-z])""").replace(raw, "I")
    }

    private fun algebraicForm(expr: IExpr): String {
        val e = eval()
        val re = runCatching { e.evaluate("Simplify(Re($expr))") }.getOrNull()
        val im = runCatching { e.evaluate("Simplify(Im($expr))") }.getOrNull()
        if (re != null && im != null && isFiniteComplexPart(re) && isFiniteComplexPart(im)) {
            val joined = joinReIm(pretty(re), pretty(im))
            if (joined != null) return CasSolver.restoreFractions(joined)
        }
        return CasSolver.restoreFractions(cleanupImaginary(pretty(expr)))
    }

    private fun isFiniteComplexPart(expr: IExpr): Boolean {
        val s = expr.toString()
        return "C(" !in s && "C[" !in s && "Infinity" !in s && "Indeterminate" !in s
    }

    private val SIMPLE_RADICAL = Regex("""√\((\d+|[A-Za-z])\)""")

    private fun tidyComplexRadical(text: String): String =
        SIMPLE_RADICAL.replace(text) { "√${it.groupValues[1]}" }

    private fun joinReIm(reRaw: String, imRaw: String): String? {
        val re = tidyComplexRadical(reRaw.trim())
        val im = tidyComplexRadical(imRaw.trim())
        if (re.isEmpty() || im.isEmpty()) return null
        val imZero = im == "0" || im == "0.0" || im == "-0"
        val reZero = re == "0" || re == "0.0" || re == "-0"
        if (imZero) return re
        val imag = imagTerm(im) ?: return null
        if (reZero) return imag
        return if (imag.startsWith("-")) "$re - ${imag.drop(1).trim()}" else "$re + $imag"
    }

    private fun imagTerm(im: String): String? {
        val trimmed = im.trim().removePrefix("+")
        val negative = trimmed.startsWith("-")
        val mag = trimmed.removePrefix("-").trim()
        if (mag.isEmpty() || mag.any { it == '+' || it == '-' || it == ' ' }) return null
        val core = when {
            mag == "1" -> "i"
            mag == "π" -> "iπ"
            // Single radical without fraction/product: `√3` → `i√3` (no redundant `(√(3))i`).
            Regex("""^\d*√\d+$""").matches(mag) -> "i$mag"
            // Simple numeric fraction: `2/5` → `2/5 i` (vertical fraction without redundant parens).
            Regex("""^\d+/\d+$""").matches(mag) -> "$mag i"
            mag.any { it == '/' || it == '√' || it == '*' } -> "($mag)i"
            else -> "${mag}i"
        }
        return if (negative) "-$core" else core
    }

    private fun cleanupImaginary(raw: String): String {
        var s = raw
            .replace("Complex[", "")
            .replace("ArcSin(", "arcsin(")
            .replace("ArcCos(", "arccos(")
            .replace("ArcTan(", "arctan(")
            .replace(Regex("""\(\s*-?1\s*\)\s*\*\s*I\b"""), "I")
            .replace(Regex("""(?<![A-Za-z0-9])1\s*\*\s*I\b"""), "I")
            .replace(Regex("""(?<![A-Za-z0-9])-1\s*\*\s*I\b"""), "-I")
            .replace(Regex("""\bI\s*\*\s*1\b"""), "I")
        s = s.replace(Regex("""\bI\b"""), "i")
        // Remove ALL raw `*` around `i`, `π`, `k`, and symbolic factors (lookaround catches chained `2i*π*k`).
        s = s
            .replace(Regex("""(?<=[A-Za-z0-9π)])\s*\*\s*(?=[A-Za-zπ√(])"""), "")
            .replace(Regex("""(\d*)iπk\b""")) { "${it.groupValues[1]}πik" }
        return s
    }

    /**
     * Evaluates a direct Symja calculus/series command (`D`, `Integrate`, `Limit`, `Sum`, `Product`).
     * Works identically regardless of Imaginary Numbers toggle — never wraps real calculus in `Re()+Im()i`.
     */
    fun evaluateSymbolicCommand(symjaCommand: String): SolveOutcome? = synchronized(lock) {
        runCatching {
            val e = eval()
            val result = e.evaluate(symjaCommand) ?: return@runCatching null
            val rawStr = result.toString()
            if (rawStr == "Null" || rawStr.startsWith("Integrate(") ||
                rawStr.startsWith("Limit(") || rawStr.startsWith("Sum(") ||
                rawStr.startsWith("Product(") || rawStr.startsWith("D(")
            ) {
                return@runCatching null
            }
            val exact = decodeSubscripts(prettyCalculus(result))
            val dec = runCatching {
                val n = e.evaluate("N($result)")
                if (n != null && !n.isAST && !n.isSymbol) formatDecimal(n) else null
            }.getOrNull()
            SolveOutcome.Value(
                exact = exact,
                decimal = dec?.takeIf { it != exact },
                latex = exact,
            )
        }.getOrNull()
    }

    private fun prettyCalculus(expr: IExpr): String {
        val base = shownValue(expr)
        return base
            .replace("Sin(", "sin(")
            .replace("Cos(", "cos(")
            .replace("Tan(", "tan(")
            .replace("Cot(", "cot(")
            .replace("Log(", "ln(")
            .replace("ArcSin(", "arcsin(")
            .replace("ArcCos(", "arccos(")
            .replace("ArcTan(", "arctan(")
            .replace(Regex("""(\d)\*([A-Za-zπ(])"""), "$1$2")
            .replace("*(", "(")
            .replace(")*", ")")
            .replace(Regex("""\*((?:sin|cos|tan|cot|ln|log|arcsin|arccos|arctan|exp|√))"""), "$1")
            .replace("*", " ")
    }

    /** Evaluates symbolic/complex matrix expressions via Symja `Det` and `Dot`. */
    fun evaluateMatrix(raw: String): SolveOutcome? = synchronized(lock) {
        runCatching {
            val e = eval()
            var symja = raw
                .replace("[", "{")
                .replace("]", "}")
                .replace(Regex("""(?i)\bdet\s*\("""), "Det(")
                .replace("}*{", "}. {")
                .replace("} {", "}. {")
                .replace("}. {", "}.{")
            symja = prepareUserInput(encodeSubscripts(symja))
            val res = e.evaluate("Simplify($symja)") ?: return@runCatching null
            if (res.isList && res.size() > 1 && res.getAt(1).isList) {
                val rows = (1 until res.size()).map { r ->
                    val row = res.getAt(r)
                    (1 until row.size()).joinToString(", ", "[", "]") { c ->
                        decodeSubscripts(algebraicForm(row.getAt(c)))
                    }
                }
                val exact = rows.joinToString(", ", "[", "]")
                return@runCatching SolveOutcome.Value(exact = exact, decimal = null, latex = exact)
            }
            val exact = decodeSubscripts(algebraicForm(res))
            val dec = complexDecimal(res)
            SolveOutcome.Value(exact = exact, decimal = dec?.takeIf { it != exact }, latex = exact)
        }.getOrNull()
    }

    /**
     * Solves equations containing complex conjugation (`z + 2*conj(z) = 6 + 3i`) by writing
     * `z = a + b*I` (`a, b ∈ ℝ`) and solving the resulting 2×2 real system for `(a, b)`.
     */
    fun solveConjugateEquation(raw: String, complex: Boolean): SolveOutcome = synchronized(lock) {
        runCatching {
            val e = eval()
            val encoded = encodeSubscripts(raw)
            val prepared = prepareUserInput(encoded)
            val symjaEq = toSymjaInput(CasSolver.rationalizeDecimalLiterals(prepared))
            val parts = symjaEq.split("==")
            if (parts.size != 2) return@runCatching SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            val unknowns = MathEngine.collectUnknowns(prepared)
                .filter { it.lowercase() != "conj" && it.lowercase() != "conjugate" }
            val variable = unknowns.singleOrNull() ?: "z"
            val reVar = "qrevarq"
            val imVar = "qimvarq"
            val diff = "(${parts[0]})-(${parts[1]})"
            val sub = "ReplaceAll($diff, $variable -> ($reVar + I*$imVar))"
            val reEq = e.evaluate("Simplify(ComplexExpand(Re($sub)))") ?: return@runCatching SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            val imEq = e.evaluate("Simplify(ComplexExpand(Im($sub)))") ?: return@runCatching SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            val sol = e.evaluate("Solve({$reEq == 0, $imEq == 0}, {$reVar, $imVar})") ?: return@runCatching SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            val sets = formatMultiVarSolutions(sol)
            val displayVar = decodeSubscripts(variable)
            val exactLines = mutableListOf<String>()
            val decimalLines = mutableListOf<String>()
            for (set in sets) {
                val map = set.associate { it.first.lowercase() to it.second }
                val aExpr = map[reVar] ?: continue
                val bExpr = map[imVar] ?: continue
                val combined = e.evaluate("Simplify(($aExpr) + I*($bExpr))") ?: continue
                if (!complex && !isRealSolution(combined)) continue
                val shown = decodeSubscripts(algebraicForm(combined))
                val dec = decodeSubscripts(complexDecimal(combined) ?: shown)
                exactLines += "$displayVar = $shown"
                decimalLines += "$displayVar = $dec"
            }
            if (exactLines.isEmpty()) {
                SolveOutcome.Info(if (!complex) SolveMessages.NO_REAL else SolveMessages.NO_SOLUTIONS)
            } else {
                SolveOutcome.Solutions(
                    exactLines = exactLines,
                    decimalLines = decimalLines.takeIf { it != exactLines },
                    latex = exactLines.joinToString(", "),
                )
            }
        }.getOrElse { SolveOutcome.Info(SolveMessages.NO_SOLUTIONS) }
    }

    /** Returns exact real candidate `(prettyString, numericDouble)` pairs for inverse-trig verification. */
    fun solveExactUnfiltered(rawEquation: String, variable: String): List<Pair<String, Double?>> = synchronized(lock) {
        runCatching {
            val e = eval()
            val symja = toSymjaInput(CasSolver.rationalizeDecimalLiterals(rawEquation))
            val solved = e.evaluate("Solve($symja, $variable)") ?: return@runCatching emptyList()
            extractSolutions(solved).mapNotNull { cand ->
                if (!isRealSolution(cand)) return@mapNotNull null
                val exact = tidyComplexRadical(shownRoot(cand))
                val num = runCatching {
                    val n = e.evaluate("N($cand)")
                    if (n != null && !n.isAST && !n.isSymbol) n.evalDouble() else null
                }.getOrNull()
                exact to num
            }
        }.getOrDefault(emptyList())
    }

    private fun complexDecimal(expr: IExpr): String? = runCatching {
        val e = eval()
        val re = e.evaluate("N(Re($expr))") ?: return null
        val im = e.evaluate("N(Im($expr))") ?: return null
        if (re.isAST || im.isAST) return null
        joinReIm(MathEngine.formatNumber(re.evalDouble()), MathEngine.formatNumber(im.evalDouble()))
    }.getOrNull()
}
