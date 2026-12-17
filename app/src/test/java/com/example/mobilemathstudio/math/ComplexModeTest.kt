package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.settings.AppSettings
import com.example.mobilemathstudio.settings.NumberDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplexModeTest {

    @Test
    fun realModeStillRejectsImaginaryQuadraticRoots() {
        val outcome = MathEngine.solve("x^2+1=0")
        assertTrue(outcome is SolveOutcome.Info)
        assertEquals(SolveMessages.NO_REAL, (outcome as SolveOutcome.Info).message)
        assertEquals(NumberDomain.Real, AppSettings().numberDomain)
    }

    @Test
    fun complexQuadraticRootsArePureImaginary() {
        val text = exact("x^2+1=0")
        assertTrue(text, text.contains("i"))
        assertTrue(text, text.contains("-i"))
        assertFalse(text.contains("I"))
    }

    @Test
    fun complexQuadraticWithRealAndImaginaryParts() {
        val text = exact("x^2+4x+5=0")
        assertTrue(text, text.contains("-2"))
        assertTrue(text, text.contains("i"))
        assertTrue(text, text.contains("+") && text.contains("-"))
    }

    @Test
    fun cubeRootsOfUnityIncludeComplexPair() {
        val text = exact("x^3-1=0")
        assertTrue(text, text.contains("x = 1") || text.contains("x = 1\n") || text.lines().any { it.trim() == "x = 1" })
        assertTrue(text, text.contains("i"))
    }

    @Test
    fun squareRootOfNegativeIsImaginary() {
        val text = value("√(-9)")
        assertTrue(text, text.replace(" ", "").contains("3i"))
    }

    @Test
    fun powersOfI() {
        assertEquals("-i", value("i^3").replace(" ", ""))
        assertEquals("-1", value("i^2").replace(" ", ""))
        assertEquals("-1", value("i^2026").replace(" ", ""))
    }

    @Test
    fun complexDivisionClearsTheDenominator() {
        val text = value("(1+2i)/(3-4i)").replace(" ", "")
        assertTrue(text, text.contains("i"))
        assertFalse(text.contains("/(3"))
        assertTrue(text, text.contains("1/5") || text.contains("0.2"))
    }

    private fun exact(raw: String): String {
        val outcome = MathEngine.solveComplex(raw)
        assertTrue(outcome.toString(), outcome is SolveOutcome.Solutions)
        return (outcome as SolveOutcome.Solutions).exactLines.joinToString("\n")
    }

    private fun value(raw: String): String {
        val outcome = MathEngine.solveComplex(raw)
        assertTrue(outcome.toString(), outcome is SolveOutcome.Value)
        return (outcome as SolveOutcome.Value).exact
    }
}
