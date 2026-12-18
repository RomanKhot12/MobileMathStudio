package com.example.mobilemathstudio.math.worksheet

import androidx.compose.ui.geometry.Offset
import com.example.mobilemathstudio.math.SolveOutcome
import com.example.mobilemathstudio.settings.AppSettings
import com.example.mobilemathstudio.settings.NumberDomain
import com.example.mobilemathstudio.ui.canvas.CellKind
import com.example.mobilemathstudio.ui.canvas.TypeCanvasState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MathCadWorksheetTest {

    @Test
    fun experimentalModeIsOffByDefault() {
        assertFalse(AppSettings().experimentalMathCad)
        assertFalse(TypeCanvasState().mathCadMode)
    }

    @Test
    fun topToBottomVariableAndFunctionFlowRecalculatesLive() {
        val firstRun = WorksheetEngine.evaluateSheet(
            listOf(
                WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "a := 5"),
                WorksheetEngine.CellInput(id = "c2", x = 0f, y = 80f, text = "f(x) := x^2 + a"),
                WorksheetEngine.CellInput(id = "c3", x = 0f, y = 160f, text = "f(3)"),
                WorksheetEngine.CellInput(id = "c4", x = 0f, y = 240f, text = "y = f(x)"),
            ),
            domain = NumberDomain.Real,
        )
        assertEquals("5", (firstRun.outcomes["c1"] as SolveOutcome.Value).exact)
        assertEquals("14", (firstRun.outcomes["c3"] as SolveOutcome.Value).exact)
        assertEquals(2, firstRun.definitions.size)
        val graphExpr1 = firstRun.resolvedGraphExprs["c4"]?.single().orEmpty()
        assertTrue("Graph expression should substitute a=5: $graphExpr1", graphExpr1.contains("5"))

        // Updating a := 10 above automatically updates f(3) and graph expression below.
        val secondRun = WorksheetEngine.evaluateSheet(
            listOf(
                WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "a := 10"),
                WorksheetEngine.CellInput(id = "c2", x = 0f, y = 80f, text = "f(x) := x^2 + a"),
                WorksheetEngine.CellInput(id = "c3", x = 0f, y = 160f, text = "f(3)"),
                WorksheetEngine.CellInput(id = "c4", x = 0f, y = 240f, text = "y = f(x)"),
            ),
            domain = NumberDomain.Real,
        )
        assertEquals("19", (secondRun.outcomes["c3"] as SolveOutcome.Value).exact)
        val graphExpr2 = secondRun.resolvedGraphExprs["c4"]?.single().orEmpty()
        assertTrue("Graph expression should substitute a=10: $graphExpr2", graphExpr2.contains("10"))
    }

    @Test
    fun unitEngineConvertsAndChecksDimensions() {
        val conv = UnitEngine.evaluate("150 cm -> m") as SolveOutcome.Value
        assertEquals("3/2 m", conv.exact)
        assertEquals("1.5 m", conv.decimal)

        val force = UnitEngine.evaluate("10 kg * 9.8 m/s^2") as SolveOutcome.Value
        assertEquals("98 N", force.exact)

        val power = UnitEngine.evaluate("12 V * 2 A") as SolveOutcome.Value
        assertEquals("24 W", power.exact)

        val work = UnitEngine.evaluate("5 N * 4 m") as SolveOutcome.Value
        assertEquals("20 J", work.exact)

        val sum = UnitEngine.evaluate("5 m + 20 cm") as SolveOutcome.Value
        assertEquals("26/5 m", sum.exact)
        assertEquals("5.2 m", sum.decimal)

        val bad = UnitEngine.evaluate("5 m + 3 s")
        assertTrue("Incompatible units must error: $bad", bad is SolveOutcome.Error)
    }

    @Test
    fun matrixEngineComputesVectorsAndMatrices() {
        val sum = MatrixEngine.evaluate("[1, 2, 3] + [4, 5, 6]") as SolveOutcome.Value
        assertEquals("[5, 7, 9]", sum.exact)

        val dot = MatrixEngine.evaluate("[1, 2] * [3, 4]") as SolveOutcome.Value
        assertEquals("11", dot.exact)

        val det = MatrixEngine.evaluate("det([[1, 2], [3, 4]])") as SolveOutcome.Value
        assertEquals("-2", det.exact)

        val norm = MatrixEngine.evaluate("norm([3, 4])") as SolveOutcome.Value
        assertEquals("5", norm.exact)

        val sheet = WorksheetEngine.evaluateSheet(
            listOf(
                WorksheetEngine.CellInput(id = "m1", x = 0f, y = 0f, text = "M := [[1, 2], [3, 4]]"),
                WorksheetEngine.CellInput(id = "m2", x = 0f, y = 80f, text = "det(M)"),
            ),
        )
        assertEquals("-2", (sheet.outcomes["m2"] as SolveOutcome.Value).exact)
    }

    @Test
    fun globalTripleEqualsAppliesAboveAndBelowWhileLocalAppliesOnlyBelow() {
        val cells = listOf(
            WorksheetEngine.CellInput(id = "top", x = 0f, y = 0f, text = "2 * g"),
            WorksheetEngine.CellInput(id = "mid", x = 0f, y = 80f, text = "a := 5", cachedExact = "5"),
            WorksheetEngine.CellInput(id = "bot", x = 0f, y = 160f, text = "a + g"),
            WorksheetEngine.CellInput(id = "glob", x = 0f, y = 240f, text = "g ≡ 10", cachedExact = "10"),
        )
        // Top cell sees global `g ≡ 10` defined below it!
        val topRes = WorksheetEngine.evaluateCell("top", cells, NumberDomain.Real)!!
        assertEquals("20", (topRes.outcome as SolveOutcome.Value).exact)

        // Bottom cell sees both local `a := 5` above it and global `g ≡ 10` below it!
        val botRes = WorksheetEngine.evaluateCell("bot", cells, NumberDomain.Real)!!
        assertEquals("15", (botRes.outcome as SolveOutcome.Value).exact)

        // Global function `h(x) ≡ 3x + 1` works for cells above it too
        val fnCells = listOf(
            WorksheetEngine.CellInput(id = "call", x = 0f, y = 0f, text = "h(4)"),
            WorksheetEngine.CellInput(id = "def", x = 0f, y = 120f, text = "h(x) ≡ 3x + 1"),
        )
        val fnRes = WorksheetEngine.evaluateCell("call", fnCells, NumberDomain.Real)!!
        assertEquals("13", (fnRes.outcome as SolveOutcome.Value).exact)
    }

    @Test
    fun mathCadSubmitSolvesOnlyTheFocusedBlock() = runBlocking {
        val state = TypeCanvasState()
        state.mathCadMode = true
        val c1 = state.createCellCentered(com.example.mobilemathstudio.math.expr.MathDocument.fromPlain("a := 6"))
        state.submitFocused()
        assertEquals("6", state.cells.first { it.id == c1 }.resultExact)

        val c2 = state.createCellCentered(com.example.mobilemathstudio.math.expr.MathDocument.fromPlain("2 + 2"))
        // Unsubmitted c2 has no result yet (no auto-recalc!)
        assertEquals(null, state.cells.first { it.id == c2 }.resultExact)

        val c3 = state.createCellCentered(com.example.mobilemathstudio.math.expr.MathDocument.fromPlain("a + 4"))
        state.focus(c3)
        state.submitFocused()
        // Strictly c3 solved (using cached `a := 6`), c2 stays untouched!
        assertEquals("10", state.cells.first { it.id == c3 }.resultExact)
        assertEquals(null, state.cells.first { it.id == c2 }.resultExact)
        assertFalse(AppSettings().mathCadSnapGrid)
    }

    @Test
    fun imageAndNoteCellsLifecycleWorksOnCanvas() = runBlocking {
        val state = TypeCanvasState()
        val imgId = state.createImageCell("/tmp/problem.png", aspectRatio = 1.5f)
        val img = state.cells.single { it.id == imgId }
        assertEquals(CellKind.Image, img.kind)
        assertEquals(240f, img.image!!.widthDp, 0.01f)
        assertFalse(state.isKeyboardVisible)

        state.moveCellBy(imgId, Offset(40f, 60f))
        state.resizeImageBy(imgId, 100f)
        assertEquals(340f, state.cells.single { it.id == imgId }.image!!.widthDp, 0.01f)

        state.resetImageSize(imgId)
        assertEquals(240f, state.cells.single { it.id == imgId }.image!!.widthDp, 0.01f)

        state.deleteCell(imgId)
        assertTrue(state.cells.isEmpty())

        val noteId = state.createNoteCell("Beam Load", isHeading = true)
        val note = state.cells.single { it.id == noteId }
        assertEquals(CellKind.Note, note.kind)
        assertEquals("Beam Load", note.note!!.text)
        assertTrue(note.note!!.isHeading)
        state.updateNote(noteId, "Updated Note", isHeading = false)
        assertNotNull(state.cells.single { it.id == noteId }.note)
        assertEquals("Updated Note", state.cells.single { it.id == noteId }.note!!.text)
        assertFalse(state.cells.single { it.id == noteId }.note!!.isHeading)
    }
}
