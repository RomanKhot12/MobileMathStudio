package com.example.mobilemathstudio.math

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Recursive-descent expression engine.
 * Supports implicit multiplication: 9x, 2(x+1), (x+1)(x-1).
 */
object MathEngine {

    fun solve(raw: String): SolveOutcome =
        DomainContract.enforceReal(solveRealRaw(raw))

    private fun solveRealRaw(raw: String): SolveOutcome {
        return try {
            expandPlusMinus(raw, complex = false)?.let { return it }
            IntegralIdentity.check(raw)?.let { return it }
            CalculusAndMatrixSolver.solve(raw, complex = false)?.let { return it }
            val prepared = SymjaEngine.prepareUserInput(raw)
            // Real mode is strictly ℝ: if the user typed `i`, evaluate over ℂ then
            // let [DomainContract.enforceReal] keep only strictly real results (e.g. `i^2 = -1`).
            if (SymjaEngine.hasImaginaryUnit(prepared)) {
                return SymjaEngine.solveComplex(prepared)
            }
            // Decimal literals are rationalized only for equations. `1/2 + 1/3`
            // and the other expression path stay on the unchanged evaluator.
            val source = if ('=' in prepared) CasSolver.rationalizeDecimalLiterals(prepared) else prepared
            if (CasSolver.looksLikeOde(source)) return SymjaEngine.solve(source)
            InequalityDomainSolver.solve(source)?.let { return it }
            val drafted = CasSolver.solve(source)
            if (drafted is SolveOutcome.Solutions && prefersExactSolve(source, drafted)) {
                val symbolic = SymjaEngine.solve(source)
                if (symbolic is SolveOutcome.Solutions && !hasDecimalRoot(symbolic)) return symbolic
            }
            if (drafted != null) return drafted
            RadicalSymbolic.solve(source)?.let { return it }
            TrigSymbolic.solve(source)?.let { return it }
            SymjaEngine.solve(source)
        } catch (_: Throwable) {
            runCatching { solveLocal(raw) }.getOrElse {
                SolveOutcome.Error("Could not evaluate", 0, 0)
            }
        }
    }

    /**
     * A polynomial whose numeric solver could only write a decimal still has an
     * exact `Solve` form (`√2`, `(-1+√5)/2`). Radicals and trig keep their own ODZ.
     */
    private fun prefersExactSolve(raw: String, drafted: SolveOutcome.Solutions): Boolean {
        if (!hasDecimalRoot(drafted)) return false
        val compact = raw.replace(" ", "").lowercase()
        return compact.none { it == '√' || it == '|' } &&
            !compact.contains("sqrt") &&
            !compact.contains("sin") &&
            !compact.contains("cos") &&
            !compact.contains("tan") &&
            !compact.contains("log") &&
            !compact.contains("ln") &&
            !compact.contains("abs")
    }

    private fun hasDecimalRoot(outcome: SolveOutcome.Solutions): Boolean =
        outcome.exactLines.any { '.' in it.substringAfter('=', "") }

    /** Keeps real roots. An equation whose every root has Im ≠ 0 is [SolveMessages.NO_REAL]. */
    private fun realsOnly(outcome: SolveOutcome): SolveOutcome = when (outcome) {
        is SolveOutcome.Solutions -> {
            val decimals = outcome.decimalLines
            val exact = mutableListOf<String>()
            val decimal = mutableListOf<String>()
            outcome.exactLines.forEachIndexed { index, line ->
                if (line.isBlank()) {
                    if (exact.lastOrNull()?.isNotBlank() == true) {
                        exact += ""
                        if (decimals != null) decimal += ""
                    }
                    return@forEachIndexed
                }
                if (hasImaginaryUnit(line)) return@forEachIndexed
                exact += line
                if (decimals != null) decimal += decimals.getOrElse(index) { line }
            }
            while (exact.lastOrNull()?.isBlank() == true) {
                exact.removeAt(exact.lastIndex)
                if (decimal.isNotEmpty()) decimal.removeAt(decimal.lastIndex)
            }
            if (exact.none { it.isNotBlank() }) {
                SolveOutcome.Info(SolveMessages.NO_REAL)
            } else {
                outcome.copy(
                    exactLines = exact,
                    decimalLines = decimals?.let { decimal.takeIf { lines -> lines != exact } },
                )
            }
        }
        else -> outcome
    }

    private fun hasImaginaryUnit(text: String): Boolean =
        Regex("""(?<![A-Za-z])i(?![A-Za-z])""").containsMatchIn(text)

    /**
     * Complex branch ("Imaginary numbers: ON"): strictly extends ℝ to ℂ = ℝ ∪ (ℂ \ ℝ).
     * Guarantees the invariant `RealRoots(E) ⊆ ComplexRoots(E)` for every real-coefficient
     * equation by uniting real-domain roots with complex-domain roots via [DomainContract].
     */
    fun solveComplex(raw: String): SolveOutcome {
        return try {
            expandPlusMinus(raw, complex = true)?.let { return it }
            IntegralIdentity.check(raw)?.let { return it }
            CalculusAndMatrixSolver.solve(raw, complex = true)?.let { return it }
            val prepared = SymjaEngine.prepareUserInput(SymjaEngine.encodeSubscripts(raw))
            val hasI = SymjaEngine.hasImaginaryUnit(prepared)
            if (!hasI) {
                if (CasSolver.looksLikeOde(raw)) return SymjaEngine.solve(raw)
                InequalityDomainSolver.solve(raw)?.let { return it }
                // Only short-circuit real trig when real periodic families exist (e.g. `2cos²x - sinx - 1 = 0`).
                // Never short-circuit `No solutions` (e.g. `sin(x) = 2` has complex roots!).
                TrigSymbolic.solve(raw)?.let { trig ->
                    if (trig is SolveOutcome.Solutions) return trig
                }
            }

            val complexOutcome = SymjaEngine.solveComplex(raw)
            if (hasI) return complexOutcome

            if ('=' in raw) {
                // Enforce RealRoots(E) ⊆ ComplexRoots(E) for every real-coefficient equation:
                // preserves odd roots (`∛(2x-1)=-3` → `-13`), log ODZ roots (`ln(x^2-3)=ln(2x)` → `3`),
                // and exact real roots alongside all complex roots (`x^3+8=0`, `x^4-16=0`).
                val realOutcome = solve(raw)
                return DomainContract.mergeRealAndComplex(realOutcome, complexOutcome)
            }

            if (complexOutcome is SolveOutcome.Value) {
                return DomainContract.mergeRealAndComplex(SolveOutcome.Info(""), complexOutcome)
            }
            val realOutcome = solve(raw)
            DomainContract.mergeRealAndComplex(realOutcome, complexOutcome)
        } catch (_: Throwable) {
            SolveOutcome.Error("Could not evaluate", 0, 0)
        }
    }

    private fun isRealOdzEquation(raw: String): Boolean {
        val lower = raw.lowercase()
        return lower.contains("ln(") ||
            lower.contains("log(") ||
            lower.contains("log_") ||
            lower.contains("abs(") ||
            '|' in lower
    }

    /** Solve a system of equations or 1-variable inequalities (2+). Never throws to UI. */
    fun solveSystem(
        equations: List<String>,
        domain: com.example.mobilemathstudio.settings.NumberDomain =
            com.example.mobilemathstudio.settings.NumberDomain.Real,
    ): SolveOutcome {
        val cleaned = equations
            .map {
                CasSolver.rationalizeDecimalLiterals(
                    it.trim().replace(":=", "=").replace("≡", "="),
                )
            }
            .filter { it.isNotEmpty() }
        if (cleaned.size < 2) {
            return SolveOutcome.Error("System needs at least 2 equations", 0, 0)
        }
        val rawResult = try {
            IntegralIdentity.checkSystem(cleaned)?.let { return it }
            InequalityDomainSolver.solveSystemInequalities(cleaned)?.let { return it }
            solveMixedEquationInequalitySystem(cleaned)?.let { return it }

            // Separate genuine relation rows (`=`) from bare query rows (e.g. `{x = y; x := 5; y}`
            // or `{x := 5; y := 7; x + y}`) so Symja never trips on a non-equation row.
            val relationRows = cleaned.filter { '=' in it }
            val queryRows = cleaned.filter { '=' !in it }
            if (relationRows.isNotEmpty() && queryRows.isNotEmpty()) {
                val baseOutcome = if (relationRows.size >= 2) {
                    solveSystemCore(relationRows, domain)
                } else {
                    if (domain == com.example.mobilemathstudio.settings.NumberDomain.Complex) {
                        solveComplex(relationRows.single())
                    } else {
                        solve(relationRows.single())
                    }
                }
                if (baseOutcome is SolveOutcome.Solutions && baseOutcome.exactLines.none { it.isBlank() }) {
                    val bindings = linkedMapOf<String, String>()
                    for (line in baseOutcome.exactLines) {
                        val eq = line.indexOf('=')
                        if (eq > 0) {
                            val k = line.take(eq).trim()
                            val v = line.substring(eq + 1).trim()
                            if (k.isNotEmpty() && v.isNotEmpty()) bindings[k] = v
                        }
                    }
                    val extraExact = mutableListOf<String>()
                    val extraDec = mutableListOf<String>()
                    for (q in queryRows) {
                        // Bare variable already printed in `baseOutcome` (e.g. `y` in `{x = y; x := 5; y}`)
                        if (q in bindings) continue
                        val substituted = com.example.mobilemathstudio.math.worksheet.WorksheetEngine.expandVariables(q, bindings)
                        val qRes = if (domain == com.example.mobilemathstudio.settings.NumberDomain.Complex) {
                            solveComplex(substituted)
                        } else {
                            solve(substituted)
                        }
                        if (qRes is SolveOutcome.Value) {
                            extraExact += "$q = ${qRes.exact}"
                            extraDec += "$q = ${qRes.decimal ?: qRes.exact}"
                        }
                    }
                    if (extraExact.isEmpty()) baseOutcome
                    else {
                        val combinedExact = baseOutcome.exactLines + extraExact
                        val combinedDec = (baseOutcome.decimalLines ?: baseOutcome.exactLines) + extraDec
                        SolveOutcome.Solutions(
                            exactLines = combinedExact,
                            decimalLines = combinedDec.takeIf { it != combinedExact },
                            latex = combinedExact.joinToString("; "),
                        )
                    }
                } else {
                    baseOutcome
                }
            } else {
                solveSystemCore(cleaned, domain)
            }
        } catch (_: Throwable) {
            SolveOutcome.Error("Could not solve system", 0, 0)
        }
        return if (domain == com.example.mobilemathstudio.settings.NumberDomain.Real) {
            DomainContract.enforceReal(rawResult)
        } else {
            rawResult
        }
    }

    private fun solveSystemCore(
        cleaned: List<String>,
        domain: com.example.mobilemathstudio.settings.NumberDomain,
    ): SolveOutcome {
        val isComplex = domain == com.example.mobilemathstudio.settings.NumberDomain.Complex
        if (!isComplex) {
            return DomainContract.enforceReal(SymjaEngine.solveSystem(cleaned, complex = false))
        }
        val complexOut = SymjaEngine.solveSystem(cleaned, complex = true)
        val hasExplicitI = cleaned.any { SymjaEngine.hasImaginaryUnit(SymjaEngine.prepareUserInput(it)) }
        if (hasExplicitI) return complexOut
        // Preserve every real solution tuple in Complex mode (`RealRoots ⊆ ComplexRoots`).
        val realOut = DomainContract.enforceReal(SymjaEngine.solveSystem(cleaned, complex = false))
        return DomainContract.mergeRealAndComplex(realOut, complexOut)
    }

    /**
     * Handles systems mixing curve equations with inequality domain constraints
     * (e.g. `{ y = x ; x > 3 }`, `{ x^2 + y^2 = 9 ; x > 0 }`).
     * Never misreports a consistent ray/arc as "No solutions".
     */
    private fun solveMixedEquationInequalitySystem(lines: List<String>): SolveOutcome? {
        val eqLines = mutableListOf<String>()
        val ineqLines = mutableListOf<String>()
        for (line in lines) {
            val compact = CasSolver.compactExpr(line)
            if (InequalityDomainSolver.splitRelations(compact).isNotEmpty()) {
                ineqLines += line
            } else if ('=' in compact) {
                eqLines += line
            } else {
                return null
            }
        }
        if (eqLines.isEmpty() || ineqLines.isEmpty()) return null

        val ineqOutcome = InequalityDomainSolver.solveSystemInequalities(ineqLines)
        if (ineqOutcome is SolveOutcome.Info && ineqOutcome.message == SolveMessages.NO_SOLUTIONS) {
            return ineqOutcome
        }

        val allVars = lines.flatMap { collectUnknowns(it) }.distinct()
        if (allVars.size == 1) {
            val v = allVars.single()
            // 1-variable equation(s) restricted by inequality: solve and filter roots.
            val eqRes = if (eqLines.size == 1) solve(eqLines.single()) else SymjaEngine.solveSystem(eqLines)
            if (eqRes is SolveOutcome.Solutions) {
                val rels = ineqLines.flatMap { InequalityDomainSolver.splitRelations(CasSolver.compactExpr(it)) }
                val keptExact = mutableListOf<String>()
                val keptDec = mutableListOf<String>()
                eqRes.exactLines.forEachIndexed { idx, line ->
                    val rhs = line.substringAfter('=', "").trim()
                    val num = runCatching { evaluate(normalizeForCheck(rhs), emptyMap()) }.getOrNull()
                    if (num != null && rels.all { rel ->
                            val l = runCatching { evaluate(rel.left, mapOf(v to num)) }.getOrNull() ?: return@all false
                            val r = runCatching { evaluate(rel.right, mapOf(v to num)) }.getOrNull() ?: return@all false
                            when (rel.op) {
                                ">" -> l > r + 1e-9
                                "<" -> l < r - 1e-9
                                ">=", "≥" -> l >= r - 1e-9
                                "<=", "≤" -> l <= r + 1e-9
                                else -> true
                            }
                        }
                    ) {
                        keptExact += line
                        eqRes.decimalLines?.getOrNull(idx)?.let { keptDec += it }
                    }
                }
                return if (keptExact.isEmpty()) SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
                else SolveOutcome.Solutions(
                    exactLines = keptExact,
                    decimalLines = keptDec.takeIf { it.size == keptExact.size && it != keptExact },
                )
            }
        }

        // Multi-variable curve constrained by inequality (e.g. `y = x, x > 3`):
        // represents an infinite ray/arc of solutions — display cleanly instead of "No solutions".
        val domainLine = (ineqOutcome as? SolveOutcome.Solutions)?.exactLines?.joinToString(", ")
            ?: ineqLines.joinToString(", ")
        val outLines = eqLines + domainLine
        return SolveOutcome.Solutions(
            exactLines = outLines,
            decimalLines = null,
            latex = outLines.joinToString(", "),
        )
    }

    fun solveSystemComplex(equations: List<String>): SolveOutcome =
        solveSystem(equations, com.example.mobilemathstudio.settings.NumberDomain.Complex)

    /** Original local recursive-descent path (fallback). */
    private fun expandPlusMinus(raw: String, complex: Boolean): SolveOutcome? {
        if ('±' !in raw && "\\pm" !in raw) return null
        val branches = PlusMinus.expand(raw)
        if (branches.size <= 1) return null
        val outcomes = branches.map { branch ->
            if (complex) solveComplex(branch) else solve(branch)
        }
        return PlusMinus.merge(outcomes)
    }

    fun solveLocal(raw: String): SolveOutcome {
        val source = raw.trim()
        if (source.isBlank()) {
            return SolveOutcome.Error("Empty expression", 0, 0)
        }
        return try {
            when {
                source.contains('=') -> solveEquation(source)
                looksLike(source, "∫", "integral") -> integrate(source)
                looksLike(source, "d/dx", "diff") -> differentiate(source)
                looksLike(source, "lim") -> evaluateLim(source)
                looksLike(source, "Σ", "sum") -> evaluateSum(source)
                else -> {
                    val unknowns = collectUnknowns(source)
                    when {
                        unknowns.isEmpty() -> {
                            val number = evaluate(source, emptyMap())
                            SolveOutcome.Value(
                                exact = CasSolver.formatExact(number),
                                decimal = formatNumber(number),
                            )
                        }
                        unknowns.size == 1 -> {
                            SolveOutcome.Info("Expression contains unknown ${unknowns.first()}. Add \"=\" to solve.")
                        }
                        else -> SolveOutcome.Info("Too many unknowns: ${unknowns.joinToString(", ")}")
                    }
                }
            }
        } catch (e: ParseException) {
            val idx = e.index.coerceIn(0, source.length)
            val end = (idx + e.length).coerceIn(idx, source.length)
            SolveOutcome.Error(e.message ?: "Syntax error", idx, end)
        } catch (e: ArithmeticException) {
            SolveOutcome.Error(e.message ?: "Math error", 0, source.length)
        } catch (e: Exception) {
            SolveOutcome.Error(e.message ?: "Evaluation error", 0, source.length)
        }
    }

    private fun looksLike(source: String, vararg names: String): Boolean =
        names.any { source.startsWith("$it(") || (it.length == 1 && source.startsWith(it) && source.getOrNull(1) == '(') }

    private fun solveEquation(source: String): SolveOutcome {
        CasSolver.solve(source)?.let { return it }
        val eq = source.indexOf('=')
        if (source.indexOf('=', eq + 1) >= 0) {
            return SolveOutcome.Error("Multiple '=' not supported", eq, eq + 1)
        }
        val left = source.take(eq).trim()
        val right = source.substring(eq + 1).trim()
        if (left.isEmpty() || right.isEmpty()) {
            return SolveOutcome.Error("Incomplete equation", eq, eq + 1)
        }
        val combined = "($left)-($right)"
        val unknowns = collectUnknowns(combined)
        return when {
            unknowns.isEmpty() -> {
                val l = evaluate(left, emptyMap())
                val r = evaluate(right, emptyMap())
                if (abs(l - r) < 1e-9) SolveOutcome.Value(exact = "True", decimal = "true")
                else SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            }
            unknowns.size > 1 -> SolveOutcome.Info("Too many unknowns: ${unknowns.joinToString(", ")}")
            else -> solveForVariable(combined, unknowns.first())
        }
    }

    private fun solveForVariable(zeroExpr: String, variable: String): SolveOutcome {
        val y0 = evaluate(zeroExpr, mapOf(variable to 0.0))
        val y1 = evaluate(zeroExpr, mapOf(variable to 1.0))
        val y2 = evaluate(zeroExpr, mapOf(variable to 2.0))
        val c = y0
        val a = (y2 - 2 * y1 + y0) / 2.0
        val b = y1 - y0 - a
        val isPoly = (0..4).all { k ->
            val x = k.toDouble()
            abs(a * x * x + b * x + c - evaluate(zeroExpr, mapOf(variable to x))) < 1e-6
        }
        if (isPoly) {
            if (abs(a) < 1e-12 && abs(b) < 1e-12) {
                return if (abs(c) < 1e-9) InequalityDomainSolver.domainForIdentity(variable, zeroExpr)
                else SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
            }
            if (abs(a) < 1e-12) {
                return rootLines(variable, listOf(-c / b))
            }
            val disc = b * b - 4 * a * c
            return when {
                disc < -1e-9 -> SolveOutcome.Info(SolveMessages.NO_REAL)
                abs(disc) <= 1e-9 -> rootLines(variable, listOf(-b / (2 * a)))
                else -> {
                    val s = sqrt(disc)
                    rootLines(variable, listOf((-b + s) / (2 * a), (-b - s) / (2 * a)))
                }
            }
        }
        val roots = mutableListOf<Double>()
        for (seed in listOf(-10.0, -2.0, -1.0, 0.0, 1.0, 2.0, 10.0)) {
            var x = seed
            repeat(40) {
                val y = evaluate(zeroExpr, mapOf(variable to x))
                val yp = (evaluate(zeroExpr, mapOf(variable to x + 1e-6)) - y) / 1e-6
                if (abs(yp) < 1e-12) return@repeat
                val next = x - y / yp
                if (!next.isFinite()) return@repeat
                if (abs(next - x) < 1e-10) {
                    if (roots.none { abs(it - next) < 1e-6 }) roots += next
                    return@repeat
                }
                x = next
            }
        }
        return if (roots.isEmpty()) SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        else rootLines(variable, roots.sorted())
    }

    /** Exact channel is a reduced fraction when the root is rational; ≈ is the decimal. */
    private fun rootLines(variable: String, roots: List<Double>): SolveOutcome {
        val exact = roots.map { "$variable = ${CasSolver.formatExact(it)}" }
        val decimal = roots.map { "$variable = ${formatNumber(it)}" }
        return SolveOutcome.Solutions(
            exactLines = exact,
            decimalLines = decimal.takeIf { it != exact },
        )
    }

    private fun integrate(source: String): SolveOutcome {
        val inner = extractCallBody(source, listOf("∫", "integral"))
            ?: return SolveOutcome.Error("Invalid integral", 0, source.length)
        val extras = collectUnknowns(inner).filter { it != "x" }
        if (extras.isNotEmpty()) {
            return SolveOutcome.Info("Too many unknowns: ${extras.joinToString(", ")}")
        }
        return polyTransform(inner, integrate = true)
    }

    private fun differentiate(source: String): SolveOutcome {
        val inner = extractCallBody(source, listOf("d/dx", "diff"))
            ?: return SolveOutcome.Error("Invalid derivative", 0, source.length)
        return polyTransform(inner, integrate = false)
    }

    private fun polyTransform(inner: String, integrate: Boolean): SolveOutcome {
        val y0 = evaluate(inner, mapOf("x" to 0.0))
        val y1 = evaluate(inner, mapOf("x" to 1.0))
        val y2 = evaluate(inner, mapOf("x" to 2.0))
        val c = y0
        val a = (y2 - 2 * y1 + y0) / 2.0
        val b = y1 - y0 - a
        val isPoly = (0..4).all { k ->
            val x = k.toDouble()
            abs(a * x * x + b * x + c - evaluate(inner, mapOf("x" to x))) < 1e-6
        }
        if (!isPoly) {
            return SolveOutcome.Info(if (integrate) "Integral form not supported yet" else "Derivative form not supported yet")
        }
        if (integrate) {
            val parts = mutableListOf<String>()
            if (abs(a) > 1e-12) parts += "${formatNumber(a / 3)}*x^3"
            if (abs(b) > 1e-12) parts += "${formatNumber(b / 2)}*x^2"
            if (abs(c) > 1e-12) parts += "${formatNumber(c)}*x"
            val body = if (parts.isEmpty()) "C" else parts.joinToString(" + ") + " + C"
            return SolveOutcome.Value(exact = body, decimal = body)
        }
        val parts = mutableListOf<String>()
        if (abs(2 * a) > 1e-12) parts += "${formatNumber(2 * a)}*x"
        if (abs(b) > 1e-12) parts += formatNumber(b)
        val body = if (parts.isEmpty()) "0" else parts.joinToString(" + ")
        return SolveOutcome.Value(exact = body, decimal = body)
    }

    /** lim(expr, a) — evaluate expr at x = a (continuous polynomial / smooth). */
    private fun evaluateLim(source: String): SolveOutcome {
        val inner = extractCallBody(source, listOf("lim"))
            ?: return SolveOutcome.Error("Use lim(expr, value)", 0, source.length)
        val args = splitTopLevelArgs(inner)
        if (args.size != 2) {
            return SolveOutcome.Error("Use lim(expr, value)", 0, source.length)
        }
        val at = evaluate(args[1], emptyMap())
        val unknowns = collectUnknowns(args[0])
        if (unknowns.size > 1) {
            return SolveOutcome.Info("Too many unknowns: ${unknowns.joinToString(", ")}")
        }
        val variable = unknowns.firstOrNull() ?: "x"
        val value = evaluate(args[0], mapOf(variable to at))
        val text = formatNumber(value)
        return SolveOutcome.Value(exact = text, decimal = text)
    }

    /** Σ(expr, n) — sum expr for k = 1..n (integer n ≥ 0). */
    private fun evaluateSum(source: String): SolveOutcome {
        val inner = extractCallBody(source, listOf("Σ", "sum"))
            ?: return SolveOutcome.Error("Use Σ(expr, n)", 0, source.length)
        val args = splitTopLevelArgs(inner)
        if (args.size != 2) {
            return SolveOutcome.Error("Use Σ(expr, n)", 0, source.length)
        }
        val nVal = evaluate(args[1], emptyMap())
        if (abs(nVal - nVal.toLong()) > 1e-9 || nVal < 0 || nVal > 10_000) {
            return SolveOutcome.Error("n must be an integer 0…10000", 0, source.length)
        }
        val n = nVal.toLong()
        var total = 0.0
        for (k in 1..n) {
            total += evaluate(args[0], mapOf("k" to k.toDouble(), "i" to k.toDouble()))
        }
        val text = formatNumber(total)
        return SolveOutcome.Value(exact = text, decimal = text)
    }

    private fun splitTopLevelArgs(inner: String): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        var start = 0
        for (i in inner.indices) {
            when (inner[i]) {
                '(', '[' -> depth++
                ')', ']' -> depth--
                ',' -> if (depth == 0) {
                    out += inner.substring(start, i).trim()
                    start = i + 1
                }
            }
        }
        out += inner.substring(start).trim()
        return out.filter { it.isNotEmpty() }
    }

    private fun extractCallBody(source: String, names: List<String>): String? {
        for (name in names) {
            val prefix = "$name("
            if (source.startsWith(prefix) && source.endsWith(")")) {
                return source.substring(prefix.length, source.length - 1)
            }
        }
        return null
    }

    fun collectUnknowns(source: String): Set<String> {
        val unknowns = linkedSetOf<String>()
        var i = 0
        while (i < source.length) {
            // Skip d/dx keyword
            if (source.startsWith("d/dx", i)) {
                i += 4
                continue
            }
            val c = source[i]
            if (c.isLetter()) {
                var j = i + 1
                while (j < source.length && (source[j].isLetterOrDigit() || source[j] == '_')) {
                    if (source[j] == '_' && source.getOrNull(j + 1) == '{') {
                        val close = source.indexOf('}', j + 2)
                        if (close > j + 2) {
                            j = close + 1
                            continue
                        }
                    }
                    j++
                }
                val name = source.substring(i, j)
                val key = name.lowercase()
                // `log_2(x)` / `log_{10}(x)` is a base-b logarithm function, not a variable `log_2`.
                val isBaseLog = key.startsWith("log_") && source.getOrNull(j) == '('
                // `I` is the imaginary unit after [SymjaEngine.prepareUserInput], not an unknown.
                if (!isBaseLog && name != "I" && key !in CONSTANTS && key !in FUNCTIONS) unknowns += name
                i = j
            } else {
                i++
            }
        }
        return unknowns
    }

    fun evaluate(source: String, vars: Map<String, Double>): Double =
        CompiledExpression.compile(source).evaluate(vars)

    /**
     * Always a dot separator: a decimal comma would collide with the comma that
     * separates several solutions on one line ("x = 3,5" vs "x = 3, 5").
     */
    fun formatNumber(value: Double): String {
        if (value.isNaN()) return "NaN"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        val asLong = value.toLong()
        if (abs(value - asLong) < 1e-10 && abs(value) < 1e15) return asLong.toString()
        var s = String.format(java.util.Locale.ROOT, "%.10f", value).trimEnd('0').trimEnd('.')
        if (s == "-0") s = "0"
        return s
    }

    /** Lightweight normalizer used by ODZ checkers. */
    fun normalizeForCheck(raw: String): String = raw
        .replace("÷", "/")
        .replace("×", "*")
        .replace("·", "*")
        .replace("−", "-")
        .replace(" ", "")
        .replace("\n", "")

    private val CONSTANTS = setOf("pi", "e", "infinity")
    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "cot", "asin", "acos", "atan",
        "arcsin", "arccos", "arctan", "conj", "conjugate", "det",
        "log", "ln", "sqrt", "abs", "exp", "lim", "sum",
    )

}
