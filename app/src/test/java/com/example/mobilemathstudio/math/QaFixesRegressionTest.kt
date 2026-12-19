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
    fun latexImportedComplexSystemWithZ1Z2SolvesExactly() {
        val imported = LatexImporter.import(
            "\\begin{cases} (1 + i)z_1 + 2z_2 = 3 - i \\\\ iz_1 - (1 - i)z_2 = 5i \\end{cases}",
        )
        val eqs = imported.documents.map { it.toLinear() }
        val outcome = MathEngine.solveSystem(eqs, domain = NumberDomain.Complex)
        assertTrue("eqs=$eqs → $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertTrue("eqs=$eqs → expected z_1=2+i in $lines", lines.any { it == "z_1=2+i" })
        assertTrue("eqs=$eqs → expected z_2=1-2i in $lines", lines.any { it == "z_2=1-2i" })
    }

    @Test
    fun logBaseAndLatexLogsSolveWithOdz() {
        val log2Latex = LatexImporter.importOne("\\log_2(x + 1) + \\log_2(x - 1) = 3").toLinear()
        val rLog2 = MathEngine.solve(log2Latex)
        assertTrue("log2Latex=$log2Latex → $rLog2", rLog2 is SolveOutcome.Solutions)
        assertEquals(listOf("x=3"), (rLog2 as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") })

        val lnEqLatex = LatexImporter.importOne("\\ln(x^2 - 3) = \\ln(2x)").toLinear()
        val rLnEq = MathEngine.solve(lnEqLatex)
        assertTrue("lnEqLatex=$lnEqLatex → $rLnEq", rLnEq is SolveOutcome.Solutions)
        assertEquals(listOf("x=3"), (rLnEq as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") })

        val lnSumLatex = LatexImporter.importOne("\\ln(x) + \\ln(x - 2) = \\ln(3)").toLinear()
        val rLnSum = MathEngine.solve(lnSumLatex)
        assertTrue("lnSumLatex=$lnSumLatex → $rLnSum", rLnSum is SolveOutcome.Solutions)
        assertEquals(listOf("x=3"), (rLnSum as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") })

        val log3QuadLatex = LatexImporter.importOne("\\log_3(x^2 - 8x) = 2").toLinear()
        val rLog3Real = MathEngine.solve(log3QuadLatex)
        assertTrue("log3Quad real=$log3QuadLatex → $rLog3Real", rLog3Real is SolveOutcome.Solutions)
        assertEquals(listOf("x=-1", "x=9"), (rLog3Real as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") })

        // With "Imaginary numbers: ON" (ℂ extends ℝ), EVERY real root must still be returned!
        for ((label, expr, expected) in listOf(
            Triple("ln(x^2-3)=ln(2x)", lnEqLatex, listOf("x=3")),
            Triple("ln(x)+ln(x-2)=ln(3)", lnSumLatex, listOf("x=3")),
            Triple("log_2(x+1)+log_2(x-1)=3", log2Latex, listOf("x=3")),
            Triple("log_3(x^2-8x)=2", log3QuadLatex, listOf("x=-1", "x=9")),
        )) {
            val complexRes = MathEngine.solveComplex(expr)
            assertTrue("Complex mode dropped real roots for $label: $complexRes", complexRes is SolveOutcome.Solutions)
            assertEquals(
                "Complex mode mismatch for $label",
                expected,
                (complexRes as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") },
            )
        }
    }

    @Test
    fun implicitMultiplicationSplitsImaginaryUnitFromVariablesAndSubscripts() {
        assertEquals("i*z_1", SymjaEngine.splitImaginaryProducts("i z_1"))
        assertEquals("i*z_1", SymjaEngine.splitImaginaryProducts("iz_1"))
        assertEquals("3*i*z_2", SymjaEngine.splitImaginaryProducts("3i z_2"))
        assertEquals("3*i*z_2", SymjaEngine.splitImaginaryProducts("3iz_2"))
        assertEquals("i*x_2", SymjaEngine.splitImaginaryProducts("i x_2"))
        assertEquals("i*a_n", SymjaEngine.splitImaginaryProducts("i a_n"))
        assertEquals("i*x", SymjaEngine.splitImaginaryProducts("i x"))
        assertEquals("i*x", SymjaEngine.splitImaginaryProducts("ix"))
        assertEquals("z_1*i", SymjaEngine.splitImaginaryProducts("z_1 i"))
        assertEquals("x*i", SymjaEngine.splitImaginaryProducts("x i"))
        // Real function names & constants must stay completely intact
        assertEquals("sin(x)", SymjaEngine.splitImaginaryProducts("sin(x)"))
        assertEquals("sinh(x)", SymjaEngine.splitImaginaryProducts("sinh(x)"))
        assertEquals("pi", SymjaEngine.splitImaginaryProducts("pi"))
        assertEquals("ln(x)", SymjaEngine.splitImaginaryProducts("ln(x)"))
        assertEquals("lim(x, 0)", SymjaEngine.splitImaginaryProducts("lim(x, 0)"))
        assertEquals("min(x, 1)", SymjaEngine.splitImaginaryProducts("min(x, 1)"))

        // Exact space-separated LaTeX system: `i z_1 - (1 - i)z_2 = 5i`
        val imported = LatexImporter.import(
            "\\begin{cases} (1 + i)z_1 + 2z_2 = 3 - i \\\\ i z_1 - (1 - i)z_2 = 5i \\end{cases}",
        )
        val eqs = imported.documents.map { it.toLinear() }
        val outcome = MathEngine.solveSystem(eqs, domain = NumberDomain.Complex)
        assertTrue("eqs=$eqs → $outcome", outcome is SolveOutcome.Solutions)
        val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertEquals(listOf("z_1=2+i", "z_2=1-2i"), lines)

        // All 3 subscript patterns together: `iz_1`, `z_1 i`, `3i z_2` (and `3iz_2`)
        for (eq2 in listOf("z_1 i - 3i z_2 = -4 - 5i", "z_1 i - 3iz_2 = -4 - 5i")) {
            val sys2 = MathEngine.solveSystem(
                listOf("iz_1 + 2z_2 = 3 - i", eq2),
                domain = NumberDomain.Complex,
            )
            assertTrue("eq2=$eq2 → $sys2", sys2 is SolveOutcome.Solutions)
            assertEquals(
                listOf("z_1=1+i", "z_2=2-i"),
                (sys2 as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") },
            )
        }
        val latexSys2 = LatexImporter.import(
            "\\begin{cases} iz_1 + 2z_2 = 3 - i \\\\ z_1 i - 3i z_2 = -4 - 5i \\end{cases}",
        )
        val latexOut2 = MathEngine.solveSystem(
            latexSys2.documents.map { it.toLinear() },
            domain = NumberDomain.Complex,
        )
        assertTrue("latexSys2 → $latexOut2", latexOut2 is SolveOutcome.Solutions)
        assertEquals(
            listOf("z_1=1+i", "z_2=2-i"),
            (latexOut2 as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") },
        )
    }

    @Test
    fun complexDiagonalSystemSolvesWithBothZ1Z2AndX1X2AndUnicodeSubscripts() {
        val variants = listOf(
            Triple(
                listOf("(1 + i)z_1 + 2z_2 = 3 - i", "iz_1 - (1 - i)z_2 = 5i"),
                "z_1=2+i",
                "z_2=1-2i",
            ),
            Triple(
                listOf("(1 + i)x_1 + 2x_2 = 3 - i", "ix_1 - (1 - i)x_2 = 5i"),
                "x_1=2+i",
                "x_2=1-2i",
            ),
            Triple(
                listOf("(1 + i)z₁ + 2z₂ = 3 - i", "i·z₁ - (1 - i)z₂ = 5i"),
                "z_1=2+i",
                "z_2=1-2i",
            ),
        )
        for ((eqs, exp1, exp2) in variants) {
            val outcome = MathEngine.solveSystem(eqs, domain = NumberDomain.Complex)
            assertTrue("eqs=$eqs → $outcome", outcome is SolveOutcome.Solutions)
            val lines = (outcome as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
            assertEquals("eqs=$eqs → $lines", listOf(exp1, exp2), lines)
        }
    }

    @Test
    fun latexTrigEquationsSolveCleanlyWithoutConditionalExpression() {
        val sinPlusCos = LatexImporter.importOne("\\sin(x) + \\cos(x) = 1").toLinear()
        val r1 = MathEngine.solve(sinPlusCos)
        assertTrue("sinPlusCos=$sinPlusCos → $r1", r1 is SolveOutcome.Solutions)
        val t1 = (r1 as SolveOutcome.Solutions).exactLines.joinToString("\n")
        assertTrue("sinPlusCos=$sinPlusCos → $t1", t1.contains("2πk") && t1.contains("π/2"))
        assertFalse("Must not leak ConditionalExpression: $t1", t1.contains("ConditionalExpression"))
        assertFalse("Must not leak raw *: $t1", t1.contains("*"))

        val cos2Sin = LatexImporter.importOne("2\\cos^2(x) - \\sin(x) - 1 = 0").toLinear()
        val r2 = MathEngine.solve(cos2Sin)
        assertTrue("cos2Sin=$cos2Sin → $r2", r2 is SolveOutcome.Solutions)
        val t2 = (r2 as SolveOutcome.Solutions).exactLines.joinToString("\n")
        assertTrue("cos2Sin=$cos2Sin → $t2", t2.contains("-π/2 + 2πk") && t2.contains("π/6 + 2πk") && t2.contains("5π/6 + 2πk"))

        val sin2xCos = LatexImporter.importOne("\\sin(2x) = \\cos(x)").toLinear()
        val r3 = MathEngine.solve(sin2xCos)
        assertTrue("sin2xCos=$sin2xCos → $r3", r3 is SolveOutcome.Solutions)
        val t3 = (r3 as SolveOutcome.Solutions).exactLines.joinToString("\n")
        assertFalse("Must not leak ConditionalExpression: $t3", t3.contains("ConditionalExpression"))
        assertFalse("Must not leak raw *: $t3", t3.contains("*"))
        assertTrue("Expected π/6 and π/2 in:\n$t3", t3.contains("π/6") && t3.contains("π/2"))
    }

    @Test
    fun astroidParametricAndExportGraphSampleSmoothly() {
        val astroid = LatexImporter.import(
            "\\begin{cases} x(t) = 4\\cos^3(t) \\\\ y(t) = 4\\sin^3(t) \\end{cases}",
        )
        val eqs = astroid.documents.map { it.toLinear() }
        val series = FunctionGraph.sample(listOf(eqs.joinToString("\n")), -5.0, 5.0, 360, -5.0, 5.0)
        assertEquals("eqs=$eqs → series=$series", 1, series.size)
        assertTrue("Astroid should sample > 500 points", series.single().points.count { it.finite } > 500)

        // Also works even when passed as separate flattened lines (defensive PDF export path)
        val flatLissajous = FunctionGraph.sample(listOf("x(t) = sin(3t)", "y(t) = sin(4t)"), -2.0, 2.0, 360, -2.0, 2.0)
        assertEquals(1, flatLissajous.size)
        assertTrue(flatLissajous.single().points.count { it.finite } > 500)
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
        is MathNode.Overline -> containsHole(node.inner)
        is MathNode.Matrix -> node.rows.any { row -> row.any(::containsHole) }
    }
}
