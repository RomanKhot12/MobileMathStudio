package com.example.mobilemathstudio.math

import androidx.compose.ui.geometry.Offset
import com.example.mobilemathstudio.ui.canvas.InputCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Exact rationals stay the default answer. The decimal form is only the
 * alternate payload the answer plate shows after a tap. Complex mode keeps
 * every non-real root; real mode drops them.
 */
class ExactFractionComplexTest {

    @Test
    fun sumOfUnitFractionsStaysRational() {
        val result = value("1/2 + 1/3")
        assertEquals("5/6", compact(result.exact))
        assertFalse(result.exact.contains('.'))
        assertTrue("decimal ${result.decimal}", result.decimal!!.startsWith("0.8333"))
    }

    @Test
    fun linearEquationPrefersAReducedFraction() {
        val result = solutions("2x = 3")
        assertEquals(listOf("x=3/2"), result.exactLines.map { compact(it) })
        val decimal = result.decimalLines!!.single()
        assertEquals("x=1.5", compact(decimal))
        val plate = InputCell(
            position = Offset.Zero,
            resultExact = result.exactLines.joinToString("\n"),
            resultDecimal = decimal,
        )
        assertEquals("x=3/2", compact(plate.resultText!!))
        assertEquals("x=1.5", compact(plate.copy(showDecimal = true).resultText!!))
    }

    @Test
    fun equationRootsStayReducedFractionsUntilTheTap() {
        assertFractionRoot("3x + 2 = 0", "x=-2/3", "x=-0.6666")
        assertFractionRoot("0.4x = 3", "x=15/2", "x=7.5")
        assertFractionRoot("0.5x = 1", "x=2", "x=2")
        assertFractionRoot("2.5x + 1 = 0", "x=-2/5", "x=-0.4")
        assertFractionRoot("2x^2 - 3x + 1 = 0", null, null)
    }

    @Test
    fun linearSystemKeepsReducedFractions() {
        val outcome = MathEngine.solveSystem(listOf("2x + y = 2", "x - y = 0"))
        assertTrue("$outcome", outcome is SolveOutcome.Solutions)
        val solved = outcome as SolveOutcome.Solutions
        assertEquals(listOf("x=2/3", "y=2/3"), solved.exactLines.map { compact(it) })
        val decimal = solved.decimalLines!!.map { compact(it) }
        assertTrue(decimal.toString(), decimal.all { it.contains("0.6666") })
        val plate = InputCell(
            position = Offset.Zero,
            resultExact = solved.exactLines.joinToString("\n"),
            resultDecimal = solved.decimalLines!!.joinToString("\n"),
        )
        assertEquals("x=2/3", compact(plate.resultText!!.lines().first()))
        assertTrue(compact(plate.copy(showDecimal = true).resultText!!).contains("0.6666"))
    }

    @Test
    fun quadraticRootsStayExactUntilTheTap() {
        val solved = solutions("x^2 = 2")
        assertTrue(solved.exactLines.toString(), solved.exactLines.all { '√' in it })
        assertTrue(solved.exactLines.none { '.' in it })
        assertTrue(solved.decimalLines!!.any { it.contains("1.414") })
        val golden = solutions("x^2 + x - 1 = 0")
        assertTrue(golden.exactLines.toString(), golden.exactLines.all { '√' in it && '.' !in it })
    }

    @Test
    fun fractionCoefficientIsNotSwallowed() {
        assertFractionRoot("(1)/(2)x = 3", "x=6", null)
    }

    @Test
    fun decimalCoefficientSystemStaysRational() {
        val outcome = MathEngine.solveSystem(listOf("0.5x + y = 1", "x - y = 1"))
        assertTrue("$outcome", outcome is SolveOutcome.Solutions)
        val solved = outcome as SolveOutcome.Solutions
        assertEquals(listOf("x=4/3", "y=1/3"), solved.exactLines.map { compact(it) })
        assertTrue(solved.decimalLines!!.joinToString(), solved.decimalLines!!.any { it.contains("1.3333") })
    }

    @Test
    fun productWithAUnitFractionCollapses() {
        val result = value("x * 1/2")
        assertEquals("x/2", compact(result.exact))
        assertFalse(result.exact.contains("1/2"))
    }

    @Test
    fun complexQuadraticsUseCanonicalFractions() {
        assertComplexRoots("x^2 + 1 = 0", "i", "-i")
        assertComplexRoots("x^2 + 2x + 5 = 0", "-1 + 2i", "-1 - 2i")
        assertComplexRoots("2x^2 + 2x + 1 = 0", "-1/2 + (1/2)i", "-1/2 - (1/2)i")
        assertComplexRoots("ix - 3 = 0", "-3i")
        assertComplexRoots("i*x - 3 = 0", "-3i")
        assertComplexRoots("0.5x^2 + 0.5 = 0", "i", "-i")
        assertComplexRoots("0.4x = 3", "15/2")
        val quartic = complexExact("x^4 + 16 = 0")
        assertEquals("four roots:\n$quartic", 4, quartic.lines().count { it.isNotBlank() })
        assertTrue(quartic, quartic.contains("i"))
        assertFalse(quartic, quartic.contains('.'))
    }

    @Test
    fun realModeDropsEveryNonRealRoot() {
        for (equation in listOf(
            "x^2 + 1 = 0",
            "x^2 + 2x + 5 = 0",
            "x^4 + 16 = 0",
            "2x^2 + 2x + 1 = 0",
            "ix - 3 = 0",
        )) {
            val outcome = MathEngine.solve(equation)
            val text = when (outcome) {
                is SolveOutcome.Solutions -> outcome.exactLines.joinToString("\n")
                is SolveOutcome.Info -> outcome.message
                else -> outcome.toString()
            }
            assertFalse("$equation leaked imaginary: $text", imaginaryUnit(text))
            assertTrue("$equation → $text", outcome is SolveOutcome.Info)
        }
    }

    @Test
    fun cubeOfNegativeEightKeepsTheRealRootAndTheComplexPair() {
        val text = complexExact("x^3 + 8 = 0")
        assertTrue(text, text.lines().any { compact(it) == "x=-2" })
        assertTrue(text, text.contains("i"))
        assertFalse(text, imaginaryUnit(realText("x^3 + 8 = 0")))
        assertTrue(realText("x^3 + 8 = 0").contains("-2"))
    }

    @Test
    fun nonlinearThreeVariableSystemStillFindsTheRealRoot() {
        val outcome = MathEngine.solveSystem(
            listOf(
                "x^2 + y - z = 0",
                "x + y^2 + z = 8",
                "2x - y + z^2 = 9",
            ),
        )
        assertTrue("$outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines
        assertTrue(lines.joinToString("\n"), hasTriple(lines, 1.0, 2.0, 3.0))
        assertFalse(lines.joinToString("\n"), imaginaryUnit(lines.joinToString("\n")))
    }

    @Test
    fun squareRootOfNegativeNineIsImaginaryOnlyInComplexMode() {
        val complex = MathEngine.solveComplex("√(-9)")
        assertTrue("$complex", complex is SolveOutcome.Value)
        assertTrue((complex as SolveOutcome.Value).exact.replace(" ", "").contains("3i"))
    }

    private fun assertFractionRoot(equation: String, exact: String?, decimalPrefix: String?) {
        val solved = solutions(equation)
        val lines = solved.exactLines.map { compact(it) }
        if (exact != null) {
            assertEquals("$equation → $lines", listOf(exact), lines)
        }
        assertFalse("$equation exact has a decimal: $lines", lines.any { '.' in it })
        if (decimalPrefix != null && '.' in decimalPrefix) {
            val decimal = solved.decimalLines?.map { compact(it) }.orEmpty()
            assertTrue("$equation decimal $decimal", decimal.any { it.startsWith(decimalPrefix) || it.contains(decimalPrefix.removePrefix("x=")) })
        }
    }

    private fun assertComplexRoots(equation: String, vararg expected: String) {
        val lines = complexExact(equation).lines().map { compact(it) }.filter { it.isNotEmpty() }
        assertEquals("$equation → $lines", expected.size, lines.size)
        for (root in expected) {
            val wanted = "x=${compact(root)}"
            assertTrue("$equation missing `$wanted` in $lines", lines.any { it == wanted })
        }
    }

    private fun complexExact(raw: String): String {
        val outcome = MathEngine.solveComplex(raw)
        assertTrue("$raw → $outcome", outcome is SolveOutcome.Solutions)
        return (outcome as SolveOutcome.Solutions).exactLines.joinToString("\n")
    }

    private fun realText(raw: String): String {
        val outcome = MathEngine.solve(raw)
        return when (outcome) {
            is SolveOutcome.Solutions -> outcome.exactLines.joinToString("\n")
            is SolveOutcome.Info -> outcome.message
            else -> outcome.toString()
        }
    }

    private fun value(raw: String): SolveOutcome.Value {
        val outcome = MathEngine.solve(raw)
        assertTrue("$raw → $outcome", outcome is SolveOutcome.Value)
        return outcome as SolveOutcome.Value
    }

    private fun solutions(raw: String): SolveOutcome.Solutions {
        val outcome = MathEngine.solve(raw)
        assertTrue("$raw → $outcome", outcome is SolveOutcome.Solutions)
        return outcome as SolveOutcome.Solutions
    }

    private fun hasTriple(lines: List<String>, x: Double, y: Double, z: Double): Boolean {
        val sets = mutableListOf<MutableMap<String, Double>>()
        var current = mutableMapOf<String, Double>()
        for (line in lines) {
            if (line.isBlank()) {
                if (current.isNotEmpty()) sets += current
                current = mutableMapOf()
                continue
            }
            val name = line.substringBefore('=').trim()
            val value = line.substringAfter('=').trim()
            parseNumber(value)?.let { current[name] = it }
        }
        if (current.isNotEmpty()) sets += current
        return sets.any { set ->
            close(set["x"], x) && close(set["y"], y) && close(set["z"], z)
        }
    }

    private fun parseNumber(raw: String): Double? {
        val text = raw.replace(" ", "")
        val slash = text.indexOf('/')
        if (slash > 0) {
            val num = text.take(slash).toDoubleOrNull() ?: return null
            val den = text.substring(slash + 1).toDoubleOrNull() ?: return null
            if (den == 0.0) return null
            return num / den
        }
        return text.toDoubleOrNull()
    }

    private fun close(value: Double?, target: Double) = value != null && abs(value - target) < 1e-6

    private fun compact(text: String) = text.replace(" ", "")

    private fun imaginaryUnit(text: String) =
        Regex("""(?<![A-Za-z])i(?![A-Za-z])""").containsMatchIn(text)
}
