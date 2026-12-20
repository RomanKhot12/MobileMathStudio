package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.settings.NumberDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Paired Real (`isComplexMode = false`, strictly ℝ) vs Complex (`isComplexMode = true`,
 * strictly ℂ = ℝ ∪ (ℂ \ ℝ)) mathematical contract test suite for Release v0.1.11.3.
 *
 * Enforces two universal invariants:
 * 1. Real mode NEVER emits `i`, `I`, `Complex[...]`, `Re(...)`, or `Im(...)`.
 * 2. For every real-coefficient equation/expression, `RealRoots(E) ⊆ ComplexRoots(E)`.
 */
class RealVsComplexContractTest {

    private fun compact(s: String): String =
        s.replace(" ", "").replace("−", "-")

    private fun outcomeText(outcome: SolveOutcome): String = when (outcome) {
        is SolveOutcome.Value -> outcome.exact
        is SolveOutcome.Solutions -> outcome.exactLines.joinToString("\n")
        is SolveOutcome.Info -> outcome.message
        is SolveOutcome.Error -> outcome.message
    }

    private fun assertStrictlyReal(label: String, outcome: SolveOutcome) {
        when (outcome) {
            is SolveOutcome.Value -> {
                assertTrue(
                    "Real mode leaked non-real Value for `$label`: ${outcome.exact}",
                    DomainContract.isStrictlyRealText(outcome.exact),
                )
            }
            is SolveOutcome.Solutions -> {
                for (line in outcome.exactLines) {
                    if (line.isBlank()) continue
                    val rhs = if ('=' in line) line.substringAfter('=') else line
                    assertTrue(
                        "Real mode leaked non-real root for `$label`: $line",
                        DomainContract.isStrictlyRealText(rhs),
                    )
                }
            }
            is SolveOutcome.Info, is SolveOutcome.Error -> Unit
        }
    }

    private fun assertNoRealSolution(label: String, outcome: SolveOutcome) {
        assertStrictlyReal(label, outcome)
        assertTrue(
            "Expected Info (no real solution) in Real mode for `$label`, got $outcome",
            outcome is SolveOutcome.Info,
        )
        val msg = (outcome as SolveOutcome.Info).message
        assertTrue(
            "Unexpected Info message for `$label`: $msg",
            msg == SolveMessages.NO_SOLUTIONS || msg == SolveMessages.NO_REAL,
        )
    }

    private fun rootRhsSet(outcome: SolveOutcome.Solutions): List<String> =
        outcome.exactLines
            .filter { it.isNotBlank() }
            .map { line -> compact(if ('=' in line) line.substringAfter('=') else line) }

    // 1. x^3 + 8 = 0
    @Test
    fun case01_cubicMixedRealAndComplexRoots() {
        val real = MathEngine.solve("x^3 + 8 = 0") as SolveOutcome.Solutions
        assertStrictlyReal("x^3+8=0", real)
        assertEquals(listOf("-2"), rootRhsSet(real))

        val complex = MathEngine.solveComplex("x^3 + 8 = 0") as SolveOutcome.Solutions
        val roots = rootRhsSet(complex)
        assertEquals("Expected 3 roots in ℂ, got $roots", 3, roots.size)
        assertTrue("Real root -2 must be kept in ℂ: $roots", "-2" in roots)
        assertTrue("Complex conjugate pair with √3 and i expected: $roots", roots.count { "i" in it && "√3" in it } == 2)
    }

    // 2. x^4 - 16 = 0
    @Test
    fun case02_quarticMixedRealAndPureImaginaryRoots() {
        val real = MathEngine.solve("x^4 - 16 = 0") as SolveOutcome.Solutions
        assertStrictlyReal("x^4-16=0", real)
        assertEquals(setOf("-2", "2"), rootRhsSet(real).toSet())

        val complex = MathEngine.solveComplex("x^4 - 16 = 0") as SolveOutcome.Solutions
        val roots = rootRhsSet(complex).toSet()
        assertEquals("Expected {-2, 2, -2i, 2i}, got $roots", setOf("-2", "2", "-2i", "2i"), roots)
    }

    // 3. x^2 + 4x + 13 = 0
    @Test
    fun case03_purelyComplexQuadratic() {
        assertNoRealSolution("x^2+4x+13=0", MathEngine.solve("x^2 + 4x + 13 = 0"))

        val complex = MathEngine.solveComplex("x^2 + 4x + 13 = 0") as SolveOutcome.Solutions
        val roots = rootRhsSet(complex).toSet()
        assertEquals(setOf("-2-3i", "-2+3i"), roots)
    }

    // 4. x^2 - 5x + 6 = 0
    @Test
    fun case04_purelyRealQuadraticUnchangedInComplex() {
        val real = MathEngine.solve("x^2 - 5x + 6 = 0") as SolveOutcome.Solutions
        val complex = MathEngine.solveComplex("x^2 - 5x + 6 = 0") as SolveOutcome.Solutions
        assertStrictlyReal("x^2-5x+6=0", real)
        assertEquals(setOf("2", "3"), rootRhsSet(real).toSet())
        assertEquals(setOf("2", "3"), rootRhsSet(complex).toSet())
    }

    // 5. √(-9)
    @Test
    fun case05_evenRootOfNegativeBlockedInRealAllowedInComplex() {
        val real = MathEngine.solve("√(-9)")
        assertNoRealSolution("√(-9)", real)
        assertFalse("Real mode must NOT output 3i: $real", outcomeText(real).contains("3i"))

        val complex = MathEngine.solveComplex("√(-9)") as SolveOutcome.Value
        assertEquals("3i", compact(complex.exact))
    }

    // 6. ∛(2x - 1) = -3 (odd root of negative is REAL!)
    @Test
    fun case06_oddRootOfNegativeWorksInBothRealAndComplex() {
        val doc = LatexImporter.importOne("\\sqrt[3]{2x - 1} = -3")
        val expr = doc.toLinear()

        val real = MathEngine.solve(expr) as SolveOutcome.Solutions
        assertStrictlyReal(expr, real)
        assertEquals(listOf("-13"), rootRhsSet(real))

        val complex = MathEngine.solveComplex(expr) as SolveOutcome.Solutions
        assertTrue("Complex mode must preserve real root -13: ${rootRhsSet(complex)}", "-13" in rootRhsSet(complex))
    }

    // 7. ln(x^2 - 3) = ln(2x)
    @Test
    fun case07_naturalLogEquationPreservesRealRootInComplex() {
        val real = MathEngine.solve("ln(x^2 - 3) = ln(2x)") as SolveOutcome.Solutions
        assertStrictlyReal("ln(x^2-3)=ln(2x)", real)
        assertEquals(listOf("3"), rootRhsSet(real))

        val complex = MathEngine.solveComplex("ln(x^2 - 3) = ln(2x)") as SolveOutcome.Solutions
        assertTrue("Complex mode must contain real root 3: ${rootRhsSet(complex)}", "3" in rootRhsSet(complex))
    }

    // 8. log_3(x^2 - 8x) = 2
    @Test
    fun case08_baseLogEquationPreservesBothRealRootsInComplex() {
        val real = MathEngine.solve("log_3(x^2 - 8x) = 2") as SolveOutcome.Solutions
        assertStrictlyReal("log_3(x^2-8x)=2", real)
        assertEquals(setOf("-1", "9"), rootRhsSet(real).toSet())

        val complex = MathEngine.solveComplex("log_3(x^2 - 8x) = 2") as SolveOutcome.Solutions
        val cRoots = rootRhsSet(complex).toSet()
        assertTrue("Complex mode must contain -1 and 9, got $cRoots", "-1" in cRoots && "9" in cRoots)
    }

    // 9. {x^2 + y^2 = 1; y = 2}
    @Test
    fun case09_complexCircleLineSystem() {
        val eqs = listOf("x^2 + y^2 = 1", "y = 2")
        val real = MathEngine.solveSystem(eqs, NumberDomain.Real)
        assertNoRealSolution("{x^2+y^2=1; y=2}", real)

        val complex = MathEngine.solveSystem(eqs, NumberDomain.Complex) as SolveOutcome.Solutions
        val text = compact(complex.exactLines.joinToString("\n"))
        assertTrue("Expected x=-i√3 in $text", "x=-i√3" in text || "x=-√3i" in text)
        assertTrue("Expected x=i√3 in $text", "x=i√3" in text || "x=√3i" in text)
        assertTrue("Expected y=2 in $text", "y=2" in text)
    }

    // 10. e^x = -1
    @Test
    fun case10_exponentialNegativeRhs() {
        val real = MathEngine.solve("e^x = -1")
        assertNoRealSolution("e^x = -1", real)
        assertEquals(SolveMessages.NO_REAL, (real as SolveOutcome.Info).message)

        val complex = MathEngine.solveComplex("e^x = -1") as SolveOutcome.Solutions
        val raw = complex.exactLines.joinToString(",")
        val joined = compact(raw)
        assertFalse("Must not contain raw '*' in e^x=-1: $raw", "*" in raw)
        assertTrue(
            "Expected iπ or πi in complex answer for e^x=-1, got $raw",
            "iπ" in joined || "πi" in joined,
        )
        assertTrue("Expected periodic domain `k ∈ ℤ` in `$raw`", "k ∈ ℤ" in raw)
    }

    // 11. sin(x) = 2
    @Test
    fun case11_sineGreaterThanOne() {
        val real = MathEngine.solve("sin(x) = 2")
        assertNoRealSolution("sin(x) = 2", real)
        assertEquals(SolveMessages.NO_REAL, (real as SolveOutcome.Info).message)

        val complex = MathEngine.solveComplex("sin(x) = 2")
        assertTrue("Expected complex Solutions for sin(x)=2, got $complex", complex is SolveOutcome.Solutions)
        val raw = (complex as SolveOutcome.Solutions).exactLines.joinToString(",")
        assertFalse("Must use lowercase `arcsin(`, not `ArcSin(`: $raw", "ArcSin(" in raw)
        assertTrue("Expected `arcsin(2)` or `i` in sin(x)=2 complex solution, got $raw", "arcsin(2)" in raw || "i" in compact(raw))
        assertTrue("Expected periodic domain `k ∈ ℤ` in `$raw`", "k ∈ ℤ" in raw)
        assertFalse("Must not leak raw Re/Im wrapper: $raw", "Re(" in raw || "Im(" in raw)
    }

    // 12. (1 + 2i)/(3 - 4i)
    @Test
    fun case12_complexFractionDivision() {
        // Real mode must NEVER leak an imaginary answer.
        val real = MathEngine.solve("(1 + 2i)/(3 - 4i)")
        assertNoRealSolution("(1+2i)/(3-4i)", real)
        assertEquals(SolveMessages.NO_REAL, (real as SolveOutcome.Info).message)

        val complex = MathEngine.solveComplex("(1 + 2i)/(3 - 4i)") as SolveOutcome.Value
        val c = compact(complex.exact)
        assertTrue("Expected -1/5 in $c", "-1/5" in c)
        assertTrue("Expected 2/5 and i in $c", "2/5" in c && "i" in c)
        assertFalse("Must not wrap simple fraction `2/5` in redundant parens: ${complex.exact}", "(" in complex.exact || ")" in complex.exact)
    }

    // 13. z + 2*conj(z) = 6 + 3i
    @Test
    fun case13_complexConjugateEquation() {
        val doc = LatexImporter.importOne("z + 2\\overline{z} = 6 + 3i")
        val expr = doc.toLinear()

        assertNoRealSolution(expr, MathEngine.solve(expr))

        val complex = MathEngine.solveComplex(expr) as SolveOutcome.Solutions
        assertEquals(listOf("2-3i"), rootRhsSet(complex))
    }

    // 14. ∫_0^π sin(x) dx
    @Test
    fun case14_definiteIntegralMatchesInRealAndComplex() {
        val expr = LatexImporter.importOne("\\int_0^{\\pi} \\sin(x)\\,dx").toLinear()
        val real = MathEngine.solve(expr) as SolveOutcome.Value
        val complex = MathEngine.solveComplex(expr) as SolveOutcome.Value
        assertStrictlyReal(expr, real)
        assertEquals("2", compact(real.exact))
        assertEquals("2", compact(complex.exact))
    }

    // 15. d/dx(x^3 sin(2x))
    @Test
    fun case15_derivativeCleanInBothRealAndComplex() {
        val expr = LatexImporter.importOne("\\frac{d}{dx}(x^3 \\sin(2x))").toLinear()
        val real = MathEngine.solve(expr) as SolveOutcome.Value
        val complex = MathEngine.solveComplex(expr) as SolveOutcome.Value
        assertStrictlyReal(expr, real)
        assertEquals(real.exact, complex.exact)
        assertFalse("No Re/Im wrapper in Complex mode: ${complex.exact}", "Re(" in complex.exact || "Im(" in complex.exact)
        assertFalse("No raw * in derivative: ${complex.exact}", "*" in complex.exact)
    }

    // 16. Universal invariant check: RealRoots(E) ⊆ ComplexRoots(E) and zero `i`/`I` leak in Real mode.
    @Test
    fun case16_universalRealSubsetOfComplexInvariant() {
        val equations = listOf(
            "x^3 + 8 = 0",
            "x^4 - 16 = 0",
            "x^2 + 4x + 13 = 0",
            "x^2 - 5x + 6 = 0",
            LatexImporter.importOne("\\sqrt[3]{2x - 1} = -3").toLinear(),
            "ln(x^2 - 3) = ln(2x)",
            "log_3(x^2 - 8x) = 2",
        )
        for (eq in equations) {
            val real = MathEngine.solve(eq)
            assertStrictlyReal(eq, real)
            if (real is SolveOutcome.Solutions) {
                val complex = MathEngine.solveComplex(eq)
                assertTrue("Real mode found solutions for `$eq`, so Complex mode must too! Got $complex", complex is SolveOutcome.Solutions)
                val cRoots = rootRhsSet(complex as SolveOutcome.Solutions).toSet()
                for (r in rootRhsSet(real)) {
                    assertTrue(
                        "Invariant violated for `$eq`: real root `$r` missing from complex roots $cRoots",
                        r in cRoots,
                    )
                }
            }
        }
    }
}
