package com.example.mobilemathstudio.math

import org.matheclipse.core.eval.ExprEvaluator
import org.matheclipse.core.interfaces.IExpr
import kotlin.math.abs

/**
 * Single Source of Truth for the ℝ vs ℂ mathematical contract across every solver branch:
 *
 * 1. Real mode (`isComplexMode == false`): strictly ℝ.
 *    Every `Value` and every root / system tuple in `Solutions` is passed through [enforceReal].
 *    No imaginary unit (`i`, `I`, `Complex[a, b]` with |b| > ε, `Re`/`Im` wrappers) can ever leak.
 *
 * 2. Complex mode (`isComplexMode == true`): strictly ℂ = ℝ ∪ (ℂ \ ℝ).
 *    [mergeRealAndComplex] enforces the invariant `RealRoots(E) ⊆ ComplexRoots(E)` with
 *    canonical + numeric deduplication so no valid real root or calculus value is ever lost.
 */
object DomainContract {

    private const val IMAG_EPS = 1e-9

    private val STANDALONE_I = Regex("""(?<![A-Za-z])[iI](?![A-Za-z])""")
    private val ZERO_IMAG_SUFFIX = Regex(
        """\s*[+-]\s*(?:0(?:\.0*)?|0\.\*|(?:\d+(?:\.\d+)?[eE]-\d{2,}))\s*\*?\s*[iI](?![A-Za-z])""",
    )
    private val LEADING_ZERO_PLUS = Regex("""^\s*0(?:\.0*)?\s*\+\s*""")
    private val LEADING_ZERO_MINUS = Regex("""^\s*0(?:\.0*)?\s*-\s*""")
    private val COMPLEX_ZERO_IM = Regex("""Complex\[\s*([^,\]]+)\s*,\s*0(?:\.0*)?\s*]""")

    /** True when Symja [expr] is strictly real (|Im(expr)| ≤ 1e-9 and no unprovably-real `I`). */
    fun isStrictlyRealExpr(expr: IExpr, evaluator: ExprEvaluator): Boolean = runCatching {
        val text = expr.toString()
        // Division-by-zero / indeterminate tokens (`ComplexInfinity` → `∞`, `Indeterminate` → `undefined`)
        // are real-analysis domain limits, not complex numbers `a + bi` with b ≠ 0.
        if (text == "ComplexInfinity" || text == "Indeterminate" || text == "Infinity" || text == "-Infinity") {
            return@runCatching true
        }
        val textNoInf = text.replace("ComplexInfinity", "")
        val looksImaginary = textNoInf.contains("Complex") ||
            STANDALONE_I.containsMatchIn(textNoInf) ||
            textNoInf.contains("Im(") ||
            textNoInf.contains("Re(")

        // Direct numerical evaluation of Im(expr) first.
        val imVal = evaluator.evaluate("N(Im($expr))")
        if (imVal != null && !imVal.isAST && !imVal.isSymbol) {
            val d = imVal.evalDouble()
            if (d.isFinite()) return@runCatching abs(d) <= IMAG_EPS
        }
        // Direct numerical evaluation of expr itself (catches Sqrt(-9), Log(-1), ArcSin(2), etc.).
        val numVal = evaluator.evaluate("N($expr)")
        if (numVal != null) {
            val ns = numVal.toString().replace("ComplexInfinity", "")
            if (ns.contains("Complex") || STANDALONE_I.containsMatchIn(ns)) {
                val nIm = evaluator.evaluate("N(Im($numVal))")
                if (nIm != null && !nIm.isAST && !nIm.isSymbol) {
                    val d = nIm.evalDouble()
                    if (d.isFinite()) return@runCatching abs(d) <= IMAG_EPS
                }
                return@runCatching false
            }
        }
        !looksImaginary
    }.getOrElse {
        val text = expr.toString().replace("ComplexInfinity", "")
        !(text.contains("Complex") || STANDALONE_I.containsMatchIn(text))
    }

    /** True when pretty-printed value/RHS [text] has a non-zero imaginary part or CAS complex artifact. */
    fun hasNonZeroImaginaryPart(text: String): Boolean {
        val cleaned = cleanImaginaryZeros(text).trim()
        if (cleaned.isEmpty()) return false
        val withoutInf = cleaned.replace("ComplexInfinity", "")
        if (withoutInf.contains("Complex[") ||
            withoutInf.contains("Complex(") ||
            withoutInf.contains("Re(") ||
            withoutInf.contains("Im(") ||
            withoutInf.contains("NaN")
        ) {
            return true
        }
        return STANDALONE_I.containsMatchIn(withoutInf)
    }

    /** True when pretty-printed value/RHS [text] is strictly real. */
    fun isStrictlyRealText(text: String): Boolean = !hasNonZeroImaginaryPart(text)

    /** Strips floating-point imaginary zero noise: `a + 0i` → `a`, `0 + bi` → `bi`, `a + 1e-16*i` → `a`. */
    fun cleanImaginaryZeros(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return s
        s = COMPLEX_ZERO_IM.replace(s) { it.groupValues[1].trim() }
        s = ZERO_IMAG_SUFFIX.replace(s, "")
        s = LEADING_ZERO_PLUS.replace(s, "")
        if (LEADING_ZERO_MINUS.containsMatchIn(s)) {
            s = "-" + LEADING_ZERO_MINUS.replace(s, "")
        }
        return s.trim()
    }

    /**
     * Centralized Real-mode post-filter (`isComplexMode == false`).
     * Guarantees no imaginary root, tuple, or expression value ever leaks into ℝ.
     */
    fun enforceReal(outcome: SolveOutcome): SolveOutcome = when (outcome) {
        is SolveOutcome.Value -> {
            val exactClean = cleanImaginaryZeros(outcome.exact)
            if (!isStrictlyRealText(exactClean)) {
                SolveOutcome.Info(SolveMessages.NO_REAL)
            } else {
                val decClean = outcome.decimal?.let(::cleanImaginaryZeros)?.takeIf(::isStrictlyRealText)
                outcome.copy(
                    exact = exactClean,
                    decimal = decClean?.takeIf { it != exactClean },
                    latex = cleanImaginaryZeros(outcome.latex),
                )
            }
        }
        is SolveOutcome.Solutions -> filterRealSolutions(outcome)
        is SolveOutcome.Info, is SolveOutcome.Error -> outcome
    }

    private fun filterRealSolutions(outcome: SolveOutcome.Solutions): SolveOutcome {
        val exactBlocks = splitBlocks(outcome.exactLines)
        val decBlocks = outcome.decimalLines?.let(::splitBlocks)
        val keptExactBlocks = mutableListOf<List<String>>()
        val keptDecBlocks = mutableListOf<List<String>>()
        var droppedAny = false

        exactBlocks.forEachIndexed { bIdx, block ->
            val dBlock = decBlocks?.getOrNull(bIdx)
            val labels = block.map { line -> line.substringBefore('=', "").trim() }
            val distinctNonEmpty = labels.filter { it.isNotEmpty() }.distinct()
            val isMultiVarTuple = distinctNonEmpty.size >= 2

            if (isMultiVarTuple) {
                // Multi-variable system tuple: EVERY coordinate must be strictly real!
                val cleanedLines = block.map(::cleanLineZeros)
                val allReal = cleanedLines.all { line ->
                    val rhs = if ('=' in line) line.substringAfter('=') else line
                    isStrictlyRealText(rhs)
                }
                if (allReal) {
                    keptExactBlocks += cleanedLines
                    if (dBlock != null) keptDecBlocks += dBlock.map(::cleanLineZeros)
                } else {
                    droppedAny = true
                }
            } else {
                // Single-variable list of roots (or domain lines): filter per line.
                val outE = mutableListOf<String>()
                val outD = mutableListOf<String>()
                block.forEachIndexed { lIdx, line ->
                    val cleaned = cleanLineZeros(line)
                    val rhs = if ('=' in cleaned) cleaned.substringAfter('=') else cleaned
                    if (isStrictlyRealText(rhs)) {
                        outE += cleaned
                        if (dBlock != null) outD += cleanLineZeros(dBlock.getOrElse(lIdx) { cleaned })
                    } else {
                        droppedAny = true
                    }
                }
                if (outE.isNotEmpty()) {
                    keptExactBlocks += outE
                    if (dBlock != null) keptDecBlocks += outD
                }
            }
        }

        if (keptExactBlocks.isEmpty()) {
            return SolveOutcome.Info(if (droppedAny) SolveMessages.NO_REAL else SolveMessages.NO_SOLUTIONS)
        }
        val flatExact = joinBlocks(keptExactBlocks)
        val flatDec = if (decBlocks != null && keptDecBlocks.size == keptExactBlocks.size) {
            joinBlocks(keptDecBlocks).takeIf { it != flatExact }
        } else {
            null
        }
        return outcome.copy(
            exactLines = flatExact,
            decimalLines = flatDec,
            latex = flatExact.filter { it.isNotBlank() }.joinToString(", "),
        )
    }

    /**
     * Centralized Complex-mode union (`isComplexMode == true`):
     * guarantees `RealRoots(E) ⊆ ComplexRoots(E)` without duplicating real roots.
     */
    fun mergeRealAndComplex(real: SolveOutcome, complex: SolveOutcome): SolveOutcome {
        if (real is SolveOutcome.Solutions && complex is SolveOutcome.Solutions) {
            return unionSolutions(real, complex)
        }
        if (real is SolveOutcome.Solutions) return real
        if (complex is SolveOutcome.Solutions) return complex
        if (complex is SolveOutcome.Value) {
            val cleaned = cleanImaginaryZeros(complex.exact)
            return complex.copy(
                exact = cleaned,
                decimal = complex.decimal?.let(::cleanImaginaryZeros)?.takeIf { it != cleaned },
                latex = cleanImaginaryZeros(complex.latex),
            )
        }
        if (real is SolveOutcome.Value) return real
        return complex
    }

    private fun unionSolutions(
        real: SolveOutcome.Solutions,
        complex: SolveOutcome.Solutions,
    ): SolveOutcome.Solutions {
        val realBlocks = splitBlocks(real.exactLines)
        val complexBlocks = splitBlocks(complex.exactLines)
        val realDecBlocks = real.decimalLines?.let(::splitBlocks)
        val complexDecBlocks = complex.decimalLines?.let(::splitBlocks)

        // Check whether this is a multi-variable tuple list or single-variable root list.
        val isMultiVar = (realBlocks + complexBlocks).any { blk ->
            blk.map { it.substringBefore('=', "").trim() }.filter { it.isNotEmpty() }.distinct().size >= 2
        }

        if (isMultiVar) {
            val outExact = mutableListOf<List<String>>()
            val outDec = mutableListOf<List<String>>()
            val seenKeys = linkedSetOf<String>()

            fun addTuple(blk: List<String>, dBlk: List<String>?) {
                val cleaned = blk.map(::cleanLineZeros)
                val key = cleaned.joinToString("|") { canonicalKey(it) }
                if (!seenKeys.add(key)) return
                outExact += cleaned
                outDec += (dBlk?.map(::cleanLineZeros) ?: cleaned)
            }

            realBlocks.forEachIndexed { idx, blk -> addTuple(blk, realDecBlocks?.getOrNull(idx)) }
            complexBlocks.forEachIndexed { idx, blk -> addTuple(blk, complexDecBlocks?.getOrNull(idx)) }

            val flatExact = joinBlocks(outExact)
            val flatDec = joinBlocks(outDec).takeIf { it != flatExact }
            return SolveOutcome.Solutions(
                exactLines = flatExact,
                decimalLines = flatDec,
                latex = flatExact.filter { it.isNotBlank() }.joinToString("; "),
            )
        }

        // Single-variable equation: keep all real roots first, then add non-duplicate complex roots.
        val outExact = mutableListOf<String>()
        val outDec = mutableListOf<String>()
        val seenKeys = linkedSetOf<String>()
        val seenRealNums = mutableListOf<Double>()

        fun addLine(line: String, decLine: String?) {
            val cleaned = cleanLineZeros(line)
            if (cleaned.isBlank()) return
            val key = canonicalKey(cleaned)
            if (key in seenKeys) return
            val rhs = if ('=' in cleaned) cleaned.substringAfter('=').trim() else cleaned
            if (isStrictlyRealText(rhs)) {
                val num = runCatching { MathEngine.evaluate(MathEngine.normalizeForCheck(rhs), emptyMap()) }.getOrNull()
                if (num != null && num.isFinite()) {
                    if (seenRealNums.any { abs(it - num) < 1e-6 }) return
                    seenRealNums += num
                }
            }
            seenKeys += key
            outExact += cleaned
            outDec += cleanLineZeros(decLine ?: cleaned)
        }

        real.exactLines.forEachIndexed { idx, line ->
            addLine(line, real.decimalLines?.getOrNull(idx))
        }
        complex.exactLines.forEachIndexed { idx, line ->
            addLine(line, complex.decimalLines?.getOrNull(idx))
        }

        return SolveOutcome.Solutions(
            exactLines = outExact,
            decimalLines = outDec.takeIf { it != outExact },
            latex = outExact.joinToString(", "),
        )
    }

    private fun cleanLineZeros(line: String): String {
        val eq = line.indexOf('=')
        if (eq < 0) return cleanImaginaryZeros(line)
        val lhs = line.take(eq).trim()
        val rhs = cleanImaginaryZeros(line.substring(eq + 1))
        return "$lhs = $rhs"
    }

    private fun canonicalKey(line: String): String =
        line.replace(" ", "").replace("−", "-").lowercase()

    private fun splitBlocks(lines: List<String>): List<List<String>> {
        val blocks = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        for (line in lines) {
            if (line.isBlank()) {
                if (current.isNotEmpty()) {
                    blocks += current
                    current = mutableListOf()
                }
            } else {
                current += line
            }
        }
        if (current.isNotEmpty()) blocks += current
        return blocks
    }

    private fun joinBlocks(blocks: List<List<String>>): List<String> {
        val out = mutableListOf<String>()
        blocks.forEachIndexed { idx, blk ->
            if (idx > 0) out += ""
            out += blk
        }
        return out
    }
}
