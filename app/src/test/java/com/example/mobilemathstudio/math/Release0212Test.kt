package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.settings.SetLayout
import com.example.mobilemathstudio.settings.formatSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release0212Test {
    @Test
    fun commonLogKeepsExactSquareRootsAndDecimalsOnlyOnDemand() {
        val outcome = MathEngine.solve("log(x^2 - 1) = 2") as SolveOutcome.Solutions
        val exact = outcome.exactLines.joinToString("\n")
        assertTrue(exact, exact.contains("√101") || exact.contains("√(101)"))
        assertTrue(exact, exact.contains("-√101") || exact.contains("-√(101)"))
        assertFalse(exact, exact.contains("10.0498756211"))
        val decimal = outcome.decimalLines.orEmpty().joinToString("\n")
        assertTrue(decimal, decimal.contains("10.0498756211"))
        assertTrue(decimal, decimal.contains("-10.0498756211"))
    }

    @Test
    fun setUnionsFormatInlineAndMultiline() {
        val source = "{x = 1} ∪ {x = 2} ∪ {x = 3}"
        assertEquals(source, formatSets(source, SetLayout.Inline))
        assertEquals(
            "{x = 1}\n∪\n{x = 2}\n∪\n{x = 3}",
            formatSets(source, SetLayout.Multiline),
        )
        assertEquals(
            "(-∞, 0)\n∩\n(0, +∞)",
            formatSets("(-∞, 0) ∩ (0, +∞)", SetLayout.Multiline),
        )
    }

    @Test
    fun pairedPlusMinusUsesTwoSynchronizedBranches() {
        val branches = PlusMinus.expand("√(x^2 ± a^2) = x ± a")
        assertEquals(2, branches.size)
        assertTrue(branches[0], branches[0].contains("x^2 + a^2") && branches[0].contains("x + a"))
        assertTrue(branches[1], branches[1].contains("x^2 - a^2") && branches[1].contains("x - a"))

        val values = outcomeText(MathEngine.solve("2 ± 3"))
        assertTrue(values, values.contains("5"))
        assertTrue(values, values.contains("-1") || values.contains("−1"))

        val roots = outcomeText(MathEngine.solve("x = 1 ± 2"))
        assertTrue(roots, roots.contains("3"))
        assertTrue(roots, roots.contains("-1") || roots.contains("−1"))
    }

    @Test
    fun tanCotIdentityIsRecognizedWhenSafe() {
        val outcome = MathEngine.solve("tan(x)+cot(x)=2/sin(2x)")
        val text = outcomeText(outcome)
        assertTrue(text, text.contains("πk/2"))
        assertFalse(text, text.contains("20.4203522483"))
    }

    @Test
    fun logarithmRegressionsStayExact() {
        assertEquals(listOf("x = 3"), (MathEngine.solve("ln(x^2-3)=ln(2x)") as SolveOutcome.Solutions).exactLines)
        assertEquals(
            listOf("x = 3"),
            (MathEngine.solve("log_2(x+1)+log_2(x-1)=3") as SolveOutcome.Solutions).exactLines,
        )
        val log3 = (MathEngine.solve("log_3(x^2-8x)=2") as SolveOutcome.Solutions).exactLines.toSet()
        assertEquals(setOf("x = -1", "x = 9"), log3)
        assertEquals("x = 3/2", (MathEngine.solve("2x = 3") as SolveOutcome.Solutions).exactLines.single())
    }

    private fun outcomeText(outcome: SolveOutcome): String = when (outcome) {
        is SolveOutcome.Solutions -> outcome.exactLines.joinToString("\n")
        is SolveOutcome.Value -> outcome.exact
        is SolveOutcome.Info -> outcome.message
        is SolveOutcome.Error -> outcome.message
    }
}
