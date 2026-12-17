package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.math.expr.MathNode
import com.example.mobilemathstudio.math.graph.GraphViewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EnginePolishTest {

    @Test
    fun nonlinearThreeVariableSystemFindsTheKnownRoot() {
        val outcome = MathEngine.solveSystem(
            listOf(
                "x^2 + y - z = 0",
                "x + y^2 + z = 8",
                "2x - y + z^2 = 9",
            ),
        )
        assertTrue("$outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines
        val text = lines.joinToString("\n")
        assertFalse(text.contains("i"))
        assertTrue("expected x=1 y=2 z=3 in $text", hasTriple(lines, 1.0, 2.0, 3.0))
    }

    @Test
    fun realModeDropsImaginaryRoots() {
        val outcome = MathEngine.solve("x^2 + 1 = 0")
        val text = when (outcome) {
            is SolveOutcome.Solutions -> outcome.exactLines.joinToString("\n")
            is SolveOutcome.Info -> outcome.message
            else -> outcome.toString()
        }
        assertFalse(text, Regex("""(?<![A-Za-z])i(?![A-Za-z])""").containsMatchIn(text))
        assertTrue(outcome is SolveOutcome.Info)
    }

    @Test
    fun unitFractionProductsBecomeASingleFraction() {
        assertEquals("x/2", NonlinearSystem.foldUnitFractions("x*(1/2)"))
        assertEquals("x/2", NonlinearSystem.foldUnitFractions("(1/2)*x"))
        assertEquals("(3*x)/4", NonlinearSystem.foldUnitFractions("3*(1/4)*x"))
        assertEquals("-11/9", NonlinearSystem.foldUnitFractions("-11/9"))
    }

    @Test
    fun answerDrawsAFractionForXOverTwo() {
        val doc = AnswerMath.document("x/2", mixed = false)
        assertTrue(doc.root.children.any { it is MathNode.Fraction })
        val scaled = AnswerMath.document("(3*x)/4", mixed = false)
        val fraction = scaled.root.children.filterIsInstance<MathNode.Fraction>().single()
        assertEquals("3x", (fraction.num as MathNode.Text).value)
        assertEquals("4", (fraction.den as MathNode.Text).value)
    }

    @Test
    fun answerBracesDistinguishSystemAndUnion() {
        val system = AnswerMath.present("x = 1\ny = 2\nz = 3")
        assertEquals(AnswerBrace.None, system.outer)
        assertEquals(AnswerBrace.System, system.blocks.single().brace)

        val roots = AnswerMath.present("x = -2\nx = 3")
        assertEquals(AnswerBrace.None, roots.outer)
        assertEquals(AnswerBrace.None, roots.blocks.single().brace)

        val many = AnswerMath.present("x = 1\ny = 2\n\nx = -1\ny = 0")
        assertEquals(AnswerBrace.None, many.outer)
        assertEquals(AnswerBrace.System, many.blocks[0].brace)
        assertEquals(AnswerBrace.System, many.blocks[1].brace)
    }

    @Test
    fun fullscreenViewportIsOneToOne() {
        val fitted = GraphViewport().isometric(200f, 400f)
        val pixelsX = 200.0 / fitted.xSpan
        val pixelsY = 400.0 / fitted.ySpan
        assertEquals(pixelsX, pixelsY, 1e-9)
        assertTrue(fitted.isOneToOne(200f, 400f))
        assertTrue(fitted.isometric(200f, 400f).isOneToOne(200f, 400f))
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
}
