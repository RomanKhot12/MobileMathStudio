package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.export.expandGraphSeries
import com.example.mobilemathstudio.export.resolveExportGraphTraces
import com.example.mobilemathstudio.math.expr.MathDocument
import com.example.mobilemathstudio.math.expr.MathEditor
import com.example.mobilemathstudio.math.expr.MathNode
import com.example.mobilemathstudio.math.graph.FunctionGraph
import com.example.mobilemathstudio.math.graph.GraphViewport
import com.example.mobilemathstudio.settings.NumberDomain
import com.example.mobilemathstudio.ui.canvas.CellKind
import com.example.mobilemathstudio.ui.canvas.GraphState
import com.example.mobilemathstudio.ui.canvas.InputCell
import com.example.mobilemathstudio.ui.keyboard.KeyAction
import com.example.mobilemathstudio.ui.keyboard.KeyIcon
import com.example.mobilemathstudio.ui.keyboard.KeyboardLayouts
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QaFixesRegressionTest {

    // ── Block 1: CAS / Symja ──────────────────────────────────────────

    @Test
    fun complexSystemWithXYFindsExactComplexSolution() {
        val outcome = MathEngine.solveSystem(
            listOf(
                "(1 + i)x + 2y = 3 - i",
                "ix - (1 - i)y = 5i",
            ),
            domain = NumberDomain.Complex,
        )
        assertTrue("Expected Solutions, got $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertTrue("Expected x=2+i in $lines", lines.any { it == "x=2+i" })
        assertTrue("Expected y=1-2i in $lines", lines.any { it == "y=1-2i" })
    }

    @Test
    fun complexSystemWithSubscriptsZ1Z2FindsExactComplexSolution() {
        val outcome = MathEngine.solveSystem(
            listOf(
                "(1 + i)z_1 + 2z_2 = 3 - i",
                "iz_1 - (1 - i)z_2 = 5i",
            ),
            domain = NumberDomain.Complex,
        )
        assertTrue("Expected Solutions, got $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertTrue("Expected z_1=2+i in $lines", lines.any { it == "z_1=2+i" })
        assertTrue("Expected z_2=1-2i in $lines", lines.any { it == "z_2=1-2i" })
    }

    @Test
    fun mixedQuadraticTrigEquationFindsAllPeriodicFamilies() {
        val outcome = MathEngine.solve("2cos^2(x) - sin(x) - 1 = 0")
        assertTrue("Expected Solutions, got $outcome", outcome is SolveOutcome.Solutions)
        val text = (outcome as SolveOutcome.Solutions).exactLines.joinToString("\n")
        assertTrue("Missing -π/2 + 2πk in:\n$text", text.contains("-π/2 + 2πk"))
        assertTrue("Missing π/6 + 2πk in:\n$text", text.contains("π/6 + 2πk"))
        assertTrue("Missing 5π/6 + 2πk in:\n$text", text.contains("5π/6 + 2πk"))
    }

    @Test
    fun logEqualityFiltersExtraneousRootsByOdz() {
        val outcome = MathEngine.solve("ln(x^2 - 3) = ln(2x)")
        assertTrue("Expected Solutions, got $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertEquals(listOf("x=3"), lines)
    }

    @Test
    fun complexRadicalsHaveNoRedundantParentheses() {
        val cubic = MathEngine.solveComplex("x^3 + 8 = 0") as SolveOutcome.Solutions
        val cubicText = cubic.exactLines.joinToString("\n")
        assertFalse("Should not contain (√(3))i: $cubicText", cubicText.contains("(√"))
        assertTrue("Expected clean i√3 in: $cubicText", cubicText.contains("i√3"))

        val quartic = MathEngine.solveComplex("x^4 + 16 = 0") as SolveOutcome.Solutions
        val quarticText = quartic.exactLines.joinToString("\n")
        assertFalse("Should not contain (√(2))i: $quarticText", quarticText.contains("(√"))
        assertTrue("Expected clean i√2 in: $quarticText", quarticText.contains("i√2"))
    }

    // ── Block 2: Graphing Engine ──────────────────────────────────────

    @Test
    fun parametricLissajousCurveSamplesSmoothly() {
        val series = FunctionGraph.sample(
            listOf("x(t) = sin(3t)\ny(t) = sin(4t)"),
            xMin = -2.0,
            xMax = 2.0,
            yMin = -2.0,
            yMax = 2.0,
        )
        assertEquals("Expected 1 parametric series", 1, series.size)
        val pts = series.single().points.filter { it.finite }
        assertTrue("Expected dense smooth curve, got ${pts.size} points", pts.size > 500)
        assertTrue("Expected curve to reach x ≈ 1", pts.maxOf { it.x } > 0.95)
        assertTrue("Expected curve to reach x ≈ -1", pts.minOf { it.x } < -0.95)
        assertTrue("Expected curve to reach y ≈ 1", pts.maxOf { it.y } > 0.95)
        assertTrue("Expected curve to reach y ≈ -1", pts.minOf { it.y } < -0.95)
    }

    @Test
    fun systemCurvesReceiveDistinctColors() {
        val sysCell = InputCell(
            id = "sys1",
            position = Offset.Zero,
            kind = CellKind.System,
            equations = listOf(
                MathDocument.fromPlain("y = x^3 - 3x"),
                MathDocument.fromPlain("y = cos(2x)"),
            ),
        )
        val graphCell = InputCell(
            id = "g1",
            position = Offset(100f, 0f),
            kind = CellKind.Graph,
            graph = GraphState(linkedCellIds = listOf("sys1")),
        )
        val traces = resolveExportGraphTraces(graphCell, mapOf("sys1" to sysCell, "g1" to graphCell))
        val (labels, colors) = expandGraphSeries(traces)
        assertEquals(2, labels.size)
        assertEquals(2, colors.size)
        assertNotEquals("System equations must have distinct colors", colors[0], colors[1])
    }

    @Test
    fun viewportRestoresOneToOneAfterFullscreenCollapse() {
        val fullscreenVp = GraphViewport().isometric(1080f, 2400f)
        assertTrue(fullscreenVp.isOneToOne(1080f, 2400f))
        assertFalse(fullscreenVp.isOneToOne(300f, 260f))
        val collapsedVp = fullscreenVp.isometric(300f, 260f)
        assertTrue(collapsedVp.isOneToOne(300f, 260f))
    }

    // ── Block 3: Subscript AST, Answer Subscript & Auto-Prune Holes ──

    @Test
    fun subscriptBuildsRealAstNodeAndRendersInAnswerWithoutUnderscore() {
        var doc = MathDocument.empty()
        doc = MathEditor.insertText(doc, "z")
        doc = MathEditor.insertSubscript(doc)
        doc = MathEditor.insertText(doc, "1")
        assertEquals("z_1", doc.toLinear())
        val sub = doc.root.children.filterIsInstance<MathNode.Subscript>().single()
        assertEquals("z", (sub.base as MathNode.Text).value)
        assertEquals("1", (sub.sub as MathNode.Text).value)

        // Answer label renders z_1 as MathNode.Subscript too
        val answerDoc = AnswerMath.lineDocument(AnswerLine("z_1", "2 + i"), mixed = false)
        assertTrue(answerDoc.root.children.any { it is MathNode.Subscript })

        // Keyboard exposes dedicated Subscript key
        val advKeys = KeyboardLayouts.advanced().flatten()
        assertTrue(advKeys.any { it.action == KeyAction.InsertSubscript && it.icon == KeyIcon.Subscript })
    }

    @Test
    fun vacatedOptionalHoleAfterPowerInFractionAutoPrunes() {
        // Build fraction -> numerator x^2 -> confirmSlot (creates trailing hole in numerator)
        // -> confirmSlot again (leaves empty trailing hole and enters denominator)
        var doc = MathDocument.empty()
        doc = MathEditor.insertFraction(doc)
        doc = MathEditor.insertText(doc, "x")
        doc = MathEditor.insertExponent(doc, "2")
        // First confirm exits the power into a trailing optional hole in the numerator
        doc = MathEditor.confirmSlot(doc)
        // Second confirm without filling that hole moves to denominator AND prunes the vacated hole
        doc = MathEditor.confirmSlot(doc)
        val frac = doc.root.children.filterIsInstance<MathNode.Fraction>().single()
        assertFalse(
            "Numerator should not keep a dangling empty Hole after leaving it: ${frac.num}",
            containsHole(frac.num),
        )
    }

    private fun containsHole(node: MathNode): Boolean = when (node) {
        is MathNode.Hole -> true
        is MathNode.Text -> false
        is MathNode.Row -> node.children.any(::containsHole)
        is MathNode.Fraction -> containsHole(node.num) || containsHole(node.den)
        is MathNode.Power -> containsHole(node.base) || containsHole(node.exp)
        is MathNode.Subscript -> containsHole(node.base) || containsHole(node.sub)
        is MathNode.Root -> (node.index?.let(::containsHole) == true) || containsHole(node.radicand)
        is MathNode.Parens -> containsHole(node.inner)
    }
}
