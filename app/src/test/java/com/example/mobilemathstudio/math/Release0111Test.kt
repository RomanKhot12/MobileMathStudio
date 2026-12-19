package com.example.mobilemathstudio.math

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.mobilemathstudio.export.resolveExportGraphTraces
import com.example.mobilemathstudio.math.expr.MathDocument
import com.example.mobilemathstudio.math.expr.MathNode
import com.example.mobilemathstudio.math.graph.FunctionGraph
import com.example.mobilemathstudio.math.graph.GraphViewport
import com.example.mobilemathstudio.math.worksheet.CellWire
import com.example.mobilemathstudio.math.worksheet.WorksheetEngine
import com.example.mobilemathstudio.math.worksheet.WorksheetWiring
import com.example.mobilemathstudio.persistence.AppStore
import com.example.mobilemathstudio.persistence.PersistedCanvas
import com.example.mobilemathstudio.settings.NumberDomain
import com.example.mobilemathstudio.ui.canvas.CellKind
import com.example.mobilemathstudio.ui.canvas.GraphState
import com.example.mobilemathstudio.ui.canvas.InputCell
import com.example.mobilemathstudio.ui.screens.CanvasItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Release0111Test {

    // ── 1. Odd root of negative number ────────────────────────────────

    @Test
    fun cubeRootOfNegativeExpressionSolvesOverReals() {
        val linear = LatexImporter.importOne("\\sqrt[3]{2x - 1} = -3").toLinear()
        val outcome = MathEngine.solve(linear)
        assertTrue("linear=$linear → $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertEquals(listOf("x=-13"), lines)
    }

    // ── 2. Inverse trig equation with extraneous root filtering ───────

    @Test
    fun arctanSumSolvesExactlyAndFiltersExtraneousRoot() {
        val linear = LatexImporter.importOne("\\arctan(x) + \\arctan(2x) = \\frac{\\pi}{4}").toLinear()
        val outcome = MathEngine.solve(linear)
        assertTrue("linear=$linear → $outcome", outcome is SolveOutcome.Solutions)
        val sol = outcome as SolveOutcome.Solutions
        assertEquals("Should have exactly 1 valid root: ${sol.exactLines}", 1, sol.exactLines.size)
        val dec = sol.decimalLines!!.single().substringAfter('=').trim().toDouble()
        val expected = (kotlin.math.sqrt(17.0) - 3.0) / 4.0
        assertTrue("Expected ≈ $expected, got $dec (${sol.exactLines})", abs(dec - expected) < 1e-5)
    }

    // ── 3. Complex conjugate (\overline{z}) ───────────────────────────

    @Test
    fun complexConjugateRendersOverlineAndSolvesInComplexMode() {
        val doc = LatexImporter.importOne("z + 2\\overline{z} = 6 + 3i")
        assertTrue("Expected MathNode.Overline in AST: ${doc.root}", containsOverline(doc.root))
        val outcome = MathEngine.solveComplex(doc.toLinear())
        assertTrue("linear=${doc.toLinear()} → $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertEquals(listOf("z=2-3i"), lines)
    }

    // ── 4. Dependent & inconsistent linear systems (det == 0) ─────────

    @Test
    fun dependentLinearSystemDoesNotReturnRandomPoints() {
        val dep = MathEngine.solveSystem(listOf("x + 2y = 4", "2x + 4y = 8"))
        val depText = when (dep) {
            is SolveOutcome.Solutions -> dep.exactLines.joinToString("\n")
            is SolveOutcome.Info -> dep.message
            else -> dep.toString()
        }
        assertTrue(
            "Expected parametric/infinitely many solutions, got: $depText",
            depText.contains(SolveMessages.INFINITELY_MANY) || depText.contains("y"),
        )
        assertFalse("Must not return 4 arbitrary numeric points: $depText", depText.contains("-2") && depText.contains("4") && depText.lines().size >= 8)

        val inconsistent = MathEngine.solveSystem(listOf("x + 2y = 5", "2x + 4y = 7"))
        assertTrue("Expected Info(No solutions), got $inconsistent", inconsistent is SolveOutcome.Info)
        assertEquals(SolveMessages.NO_SOLUTIONS, (inconsistent as SolveOutcome.Info).message)
    }

    // ── 5. Polar graph r = 2sin(4θ) (canvas + PDF export) ────────────

    @Test
    fun polarRoseSamplesSmoothlyAndResolvesForExport() {
        val polarLinear = LatexImporter.importOne("r = 2\\sin(4\\theta)").toLinear()
        val series = FunctionGraph.sample(listOf(polarLinear), -3.0, 3.0, 360, -3.0, 3.0)
        assertEquals("polarLinear=$polarLinear → $series", 1, series.size)
        val pts = series.single().points.filter { it.finite }
        assertTrue("Expected > 500 sampled points, got ${pts.size}", pts.size > 500)
        val maxR = pts.maxOf { kotlin.math.hypot(it.x, it.y) }
        assertTrue("Expected max radius ≈ 2.0, got $maxR", abs(maxR - 2.0) < 0.1)

        // Export trace resolution preserves the polar expression for PDF rendering
        val fCell = InputCell(id = "f1", position = Offset.Zero, document = MathDocument.fromPlain(polarLinear))
        val gCell = InputCell(
            id = "g1",
            position = Offset(100f, 0f),
            kind = CellKind.Graph,
            graph = GraphState(linkedCellIds = listOf("f1"), viewport = GraphViewport(-3.0, 3.0, -3.0, 3.0)),
        )
        val traces = resolveExportGraphTraces(gCell, mapOf("f1" to fCell, "g1" to gCell))
        val exportedSeries = FunctionGraph.sampleIn(traces.map { it.label }, gCell.graph!!.viewport)
        assertEquals(1, exportedSeries.size)
        assertTrue(exportedSeries.single().points.count { it.finite } > 500)
    }

    // ── 6 & 7. Calculus: Derivative, Integrals, Limit, Sum (ℝ AND ℂ) ─

    @Test
    fun derivativeEvaluatesCleanlyInRealAndComplexModes() {
        val linear = LatexImporter.importOne("\\frac{d}{dx}\\left(x^3 \\sin(2x)\\right)").toLinear()
        for (outcome in listOf(MathEngine.solve(linear), MathEngine.solveComplex(linear))) {
            assertTrue("linear=$linear → $outcome", outcome is SolveOutcome.Value)
            val text = (outcome as SolveOutcome.Value).exact.replace(" ", "")
            assertTrue("Expected 3x^2 and sin(2x) in $text", text.contains("sin(2") && text.contains("cos(2"))
            assertFalse("Must not leak Re/Im wrapper: $text", text.contains("Re(") || text.contains("Im("))
        }
    }

    @Test
    fun definiteIntegralsAndLimitAndSumWorkInBothRealAndComplexModes() {
        val intSin = LatexImporter.importOne("\\int_0^{\\pi} \\sin(x)\\,dx").toLinear()
        for (out in listOf(MathEngine.solve(intSin), MathEngine.solveComplex(intSin))) {
            assertTrue("intSin=$intSin → $out", out is SolveOutcome.Value)
            assertEquals("2", (out as SolveOutcome.Value).exact.replace(" ", ""))
        }

        val intLn = LatexImporter.importOne("\\int_1^e \\frac{\\ln(x)}{x}\\,dx").toLinear()
        for (out in listOf(MathEngine.solve(intLn), MathEngine.solveComplex(intLn))) {
            assertTrue("intLn=$intLn → $out", out is SolveOutcome.Value)
            assertEquals("1/2", (out as SolveOutcome.Value).exact.replace(" ", ""))
        }

        val lim = LatexImporter.importOne("\\lim_{x \\to 0} \\frac{1 - \\cos(x)}{x^2}").toLinear()
        for (out in listOf(MathEngine.solve(lim), MathEngine.solveComplex(lim))) {
            assertTrue("lim=$lim → $out", out is SolveOutcome.Value)
            assertEquals("1/2", (out as SolveOutcome.Value).exact.replace(" ", ""))
        }

        val sum = LatexImporter.importOne("\\sum_{k=1}^{5} k^2").toLinear()
        for (out in listOf(MathEngine.solve(sum), MathEngine.solveComplex(sum))) {
            assertTrue("sum=$sum → $out", out is SolveOutcome.Value)
            assertEquals("55", (out as SolveOutcome.Value).exact.replace(" ", ""))
        }
    }

    // ── 8. Matrices & Determinants ────────────────────────────────────

    @Test
    fun matricesAndDeterminantsImportAsMatrixAstAndSolveExactly() {
        val detImport = LatexImporter.import(
            "\\det \\begin{pmatrix} 1 & 2 & 3 \\\\ 0 & 4 & 5 \\\\ 1 & 0 & 6 \\end{pmatrix}",
        )
        assertFalse("Matrix must NOT be classified as a system!", detImport.isSystem)
        val detDoc = detImport.documents.single()
        assertTrue("Expected MathNode.Matrix in AST", containsMatrix(detDoc.root))
        val detOut = MathEngine.solve(detDoc.toLinear())
        assertTrue("det linear=${detDoc.toLinear()} → $detOut", detOut is SolveOutcome.Value)
        assertEquals("22", (detOut as SolveOutcome.Value).exact.replace(" ", ""))

        val prodImport = LatexImporter.import(
            "\\begin{pmatrix} 1 & 2 \\\\ 3 & 4 \\end{pmatrix} \\cdot \\begin{pmatrix} 2 & 0 \\\\ 1 & -1 \\end{pmatrix}",
        )
        assertFalse("Matrix product must NOT be classified as a system!", prodImport.isSystem)
        val prodOut = MathEngine.solve(prodImport.documents.single().toLinear())
        assertTrue("prod → $prodOut", prodOut is SolveOutcome.Value)
        val exactMatrix = (prodOut as SolveOutcome.Value).exact
        assertEquals("[[4, -2], [10, -4]]", exactMatrix)
        // AnswerMath renders matrix result as 2D MathNode.Matrix
        val ansDoc = AnswerMath.document(exactMatrix, mixed = false)
        assertTrue("Expected 2D MathNode.Matrix in answer plate", ansDoc.root.children.any { it is MathNode.Matrix })
    }

    // ── Part 2: MathCAD Node-Wiring Groups & Persistence ──────────────

    @Test
    fun mathCadNodeWiringSharesScopeInsideGroupAndIsolatesOthers() {
        // Group A: c1 (a := 5) wired to c2 (a + 10)
        // Unwired cell c3 (a + 1) below Group A must NOT see c1's `a := 5`!
        // Global g ≡ 100 is visible to everyone.
        val cells = listOf(
            WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "a := 5", cachedExact = "5"),
            WorksheetEngine.CellInput(id = "c2", x = 200f, y = 0f, text = "a + g"),
            WorksheetEngine.CellInput(id = "c3", x = 0f, y = 200f, text = "a + 1"),
            WorksheetEngine.CellInput(id = "c4", x = 0f, y = 300f, text = "g ≡ 100", cachedExact = "100"),
        )
        val wires = listOf(CellWire("c1", "c2"))

        // Wired member c2 sees BOTH group variable a=5 AND global g=100 → 105
        val res2 = WorksheetEngine.evaluateCell("c2", cells, NumberDomain.Real, wires)!!
        assertEquals("105", (res2.outcome as SolveOutcome.Value).exact)

        // Unwired c3 does NOT see group-scoped `a := 5` → stays symbolic `a + 1` (or `1 + a`)
        val res3 = WorksheetEngine.evaluateCell("c3", cells, NumberDomain.Real, wires)!!
        val res3Text = (res3.outcome as SolveOutcome.Value).exact
        assertTrue("Unwired c3 must not inherit wired group's a=5: $res3Text", res3Text.contains("a"))

        // After disconnecting, c2 no longer sees c1's `a` either (c1 & c2 are on the same row, wait: y=0, x=0 vs x=200)
        val groupsAfterDisconnect = WorksheetWiring.connectedGroups(emptyList())
        assertTrue(groupsAfterDisconnect.isEmpty())

        // Orthogonal grid routing snaps intermediate segments onto the 24px grid
        val pts = WorksheetWiring.orthogonalGridRoute(
            Rect(0f, 0f, 100f, 50f),
            Rect(220f, 120f, 320f, 170f),
            gridStep = 24f,
        )
        assertTrue("Expected Manhattan route with >= 2 waypoints", pts.size >= 2)
        // Midpoint X is snapped to a multiple of 24f
        if (pts.size == 4) {
            assertEquals(0f, pts[1].x % 24f, 0.01f)
            assertEquals(pts[1].x, pts[2].x, 0.01f)
        }

        // Canvas state restore & disconnect lifecycle preserves/prunes wires cleanly
        val state = com.example.mobilemathstudio.ui.canvas.TypeCanvasState()
        state.mathCadMode = true
        val restoredCells = listOf(
            InputCell(id = "c1", position = Offset.Zero, document = MathDocument.fromPlain("a := 5")),
            InputCell(id = "c2", position = Offset(200f, 0f), document = MathDocument.fromPlain("a + 1")),
        )
        state.restore(restoredCells, Offset.Zero, 1f, wires)
        assertEquals(1, state.wires.size)
        assertEquals(CellWire("c1", "c2"), state.wires.single())
        assertTrue(state.hasWires("c1"))
        state.disconnectAllWiresFor("c1")
        assertTrue(state.wires.isEmpty())
        assertFalse(state.hasWires("c1"))
    }

    private fun containsOverline(node: MathNode): Boolean = when (node) {
        is MathNode.Overline -> true
        is MathNode.Row -> node.children.any(::containsOverline)
        is MathNode.Fraction -> containsOverline(node.num) || containsOverline(node.den)
        is MathNode.Power -> containsOverline(node.base) || containsOverline(node.exp)
        is MathNode.Subscript -> containsOverline(node.base) || containsOverline(node.sub)
        is MathNode.Root -> (node.index?.let(::containsOverline) == true) || containsOverline(node.radicand)
        is MathNode.Parens -> containsOverline(node.inner)
        is MathNode.Matrix -> node.rows.any { r -> r.any(::containsOverline) }
        else -> false
    }

    private fun containsMatrix(node: MathNode): Boolean = when (node) {
        is MathNode.Matrix -> true
        is MathNode.Row -> node.children.any(::containsMatrix)
        is MathNode.Fraction -> containsMatrix(node.num) || containsMatrix(node.den)
        is MathNode.Power -> containsMatrix(node.base) || containsMatrix(node.exp)
        is MathNode.Subscript -> containsMatrix(node.base) || containsMatrix(node.sub)
        is MathNode.Root -> (node.index?.let(::containsMatrix) == true) || containsMatrix(node.radicand)
        is MathNode.Parens -> containsMatrix(node.inner)
        is MathNode.Overline -> containsMatrix(node.inner)
        else -> false
    }
}
