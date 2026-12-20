package com.example.mobilemathstudio.math

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.example.mobilemathstudio.export.CanvasExportLayout
import com.example.mobilemathstudio.math.expr.MathDocument
import com.example.mobilemathstudio.math.worksheet.CellWire
import com.example.mobilemathstudio.math.worksheet.WorksheetEngine
import com.example.mobilemathstudio.math.worksheet.WorksheetWiring
import com.example.mobilemathstudio.settings.NumberDomain
import com.example.mobilemathstudio.ui.canvas.CellKind
import com.example.mobilemathstudio.ui.canvas.InputCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verification tests for Release v0.1.11.2:
 * 1. PDF export keeps Node-Wiring groups atomic on one page and routes wires around intermediate cards.
 * 2. Systems `{ ... }` containing `:=` and query rows (`{x = y; x := 5; y}`, `{x := y; x := 5; y}`).
 * 3. Equations `=` inside Node-Wiring connected groups + overridden-variable detection in `Vars`.
 */
class Release01112Test {

    // ── 1. Systems with `:=` and query rows ──────────────────────────────────

    @Test
    fun systemWithAssignmentAndQuerySolvesCleanly() {
        for (eqs in listOf(
            listOf("x = y", "x := 5", "y"),
            listOf("x := y", "x := 5", "y"),
            listOf("x = y", "x = 5", "y"),
        )) {
            val res = MathEngine.solveSystem(eqs)
            assertTrue("Expected Solutions for $eqs, got $res", res is SolveOutcome.Solutions)
            val lines = (res as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
            assertTrue("Expected x=5 in $lines for $eqs", "x=5" in lines)
            assertTrue("Expected y=5 in $lines for $eqs", "y=5" in lines)
        }
    }

    @Test
    fun systemWithAssignmentsAndExpressionQueryEvaluatesQuery() {
        val res = MathEngine.solveSystem(listOf("x := 5", "y := 7", "x + y"))
        assertTrue("Expected Solutions, got $res", res is SolveOutcome.Solutions)
        val lines = (res as SolveOutcome.Solutions).exactLines.map { it.replace(" ", "") }
        assertTrue("Expected x=5 in $lines", "x=5" in lines)
        assertTrue("Expected y=7 in $lines", "y=7" in lines)
        assertTrue("Expected x+y=12 in $lines", "x+y=12" in lines)
    }

    @Test
    fun mixedEquationInequalityWorksInBothRealAndComplexDomains() {
        for (domain in listOf(NumberDomain.Real, NumberDomain.Complex)) {
            val res = MathEngine.solveSystem(listOf("y = x", "x > 3"), domain)
            assertTrue("Expected Solutions in $domain, got $res", res is SolveOutcome.Solutions)
            val lines = (res as SolveOutcome.Solutions).exactLines
            assertTrue("Must include curve y = x: $lines", lines.any { it.replace(" ", "") == "y=x" })
            assertTrue("Must include constraint > 3: $lines", lines.any { "3" in it })
        }
    }

    // ── 2. Equations `=` inside Node-Wiring connected groups ───────────────────

    @Test
    fun wiredGroupEquationsResolveWithoutBreakingIsolation() {
        // Case A: `x = 5 ── y = 7 ── x + y` -> 12
        run {
            val cells = listOf(
                WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "x = 5"),
                WorksheetEngine.CellInput(id = "c2", x = 180f, y = 0f, text = "y = 7"),
                WorksheetEngine.CellInput(id = "c3", x = 90f, y = 120f, text = "x + y"),
            )
            val wires = listOf(CellWire("c1", "c2"), CellWire("c2", "c3"))
            val res = WorksheetEngine.evaluateCell("c3", cells, NumberDomain.Real, wires)!!
            assertEquals("12", (res.outcome as SolveOutcome.Value).exact)
        }

        // Case B: `x = y ── x := 5 ── x + y` -> 10
        run {
            val cells = listOf(
                WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "x = y"),
                WorksheetEngine.CellInput(id = "c2", x = 180f, y = 0f, text = "x := 5"),
                WorksheetEngine.CellInput(id = "c3", x = 90f, y = 120f, text = "x + y"),
            )
            val wires = listOf(CellWire("c1", "c2"), CellWire("c2", "c3"))
            val res = WorksheetEngine.evaluateCell("c3", cells, NumberDomain.Real, wires)!!
            assertEquals("10", (res.outcome as SolveOutcome.Value).exact)
        }

        // Case C: `x = y ── y = 5 ── y` -> 5 (and querying `x` also gives 5)
        run {
            val cells = listOf(
                WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "x = y"),
                WorksheetEngine.CellInput(id = "c2", x = 180f, y = 0f, text = "y = 5"),
                WorksheetEngine.CellInput(id = "c3", x = 90f, y = 120f, text = "y"),
                WorksheetEngine.CellInput(id = "c4", x = 220f, y = 120f, text = "x"),
            )
            val wires = listOf(CellWire("c1", "c2"), CellWire("c2", "c3"), CellWire("c2", "c4"))
            val resY = WorksheetEngine.evaluateCell("c3", cells, NumberDomain.Real, wires)!!
            val resX = WorksheetEngine.evaluateCell("c4", cells, NumberDomain.Real, wires)!!
            assertEquals("5", (resY.outcome as SolveOutcome.Value).exact)
            assertEquals("5", (resX.outcome as SolveOutcome.Value).exact)
        }

        // Case D: Coupled system `x + y = 10 ── x - y = 2 ── x * y` -> 24
        run {
            val cells = listOf(
                WorksheetEngine.CellInput(id = "c1", x = 0f, y = 0f, text = "x + y = 10"),
                WorksheetEngine.CellInput(id = "c2", x = 200f, y = 0f, text = "x - y = 2"),
                WorksheetEngine.CellInput(id = "c3", x = 100f, y = 120f, text = "x * y"),
            )
            val wires = listOf(CellWire("c1", "c2"), CellWire("c2", "c3"))
            val res = WorksheetEngine.evaluateCell("c3", cells, NumberDomain.Real, wires)!!
            assertEquals("24", (res.outcome as SolveOutcome.Value).exact)
        }

        // Case E: Parallel wired groups with `=` remain isolated from each other.
        run {
            val cells = listOf(
                WorksheetEngine.CellInput(id = "g1a", x = 0f, y = 0f, text = "x = 5"),
                WorksheetEngine.CellInput(id = "g1b", x = 0f, y = 100f, text = "x + 1"),
                WorksheetEngine.CellInput(id = "g2a", x = 300f, y = 0f, text = "x = 7"),
                WorksheetEngine.CellInput(id = "g2b", x = 300f, y = 100f, text = "x + 1"),
            )
            val wires = listOf(CellWire("g1a", "g1b"), CellWire("g2a", "g2b"))
            val r1 = WorksheetEngine.evaluateCell("g1b", cells, NumberDomain.Real, wires)!!
            val r2 = WorksheetEngine.evaluateCell("g2b", cells, NumberDomain.Real, wires)!!
            assertEquals("6", (r1.outcome as SolveOutcome.Value).exact)
            assertEquals("8", (r2.outcome as SolveOutcome.Value).exact)
        }
    }

    @Test
    fun varsCollectorMarksOverriddenDefinitionsWithinSameScopeOnly() {
        val cells = listOf(
            WorksheetEngine.CellInput(id = "a1", x = 0f, y = 0f, text = "x := y"),
            WorksheetEngine.CellInput(id = "a2", x = 0f, y = 100f, text = "x := 5"),
            WorksheetEngine.CellInput(id = "u1", x = 0f, y = 200f, text = "x + 1"),
            WorksheetEngine.CellInput(id = "b1", x = 300f, y = 0f, text = "x := 7"),
            WorksheetEngine.CellInput(id = "u2", x = 300f, y = 100f, text = "x + 1"),
        )
        val wires = listOf(CellWire("a1", "a2"), CellWire("a2", "u1"), CellWire("b1", "u2"))
        val defs = WorksheetEngine.collectSheetDefinitions(cells, wires).associateBy { it.cellId }

        assertTrue("Earlier `x := y` in group #1 must be flagged overridden", defs.getValue("a1").isOverridden)
        assertFalse("Later `x := 5` in group #1 is active", defs.getValue("a2").isOverridden)
        assertFalse("Separate `x := 7` in group #2 must NOT be flagged overridden", defs.getValue("b1").isOverridden)
    }

    // ── 3. PDF pagination & obstacle-aware wire routing ──────────────────────

    private fun dummyCell(id: String, x: Float, y: Float): InputCell = InputCell(
        id = id,
        position = Offset(x, y),
        kind = CellKind.Formula,
        document = MathDocument.empty(),
    )

    @Test
    fun pdfAutoLayoutKeepsWiredGroupTogetherOnSinglePageWithoutDuplicatingCells() {
        // Fill page 0 near bottom with 5 tall unwired blocks, then place a 3-block wired group.
        val filler = (1..5).map { i -> dummyCell("f$i", 40f, i * 440f) }
        val group = listOf(
            dummyCell("g1", 40f, 2650f),
            dummyCell("g2", 320f, 2650f),
            dummyCell("g3", 180f, 2860f),
        )
        val all = filler + group
        val wires = listOf(CellWire("g1", "g2"), CellWire("g2", "g3"))

        val layout = CanvasExportLayout.auto(
            cells = all,
            sizeOf = { Size(240f, 380f) },
            allowMultiplePages = true,
            wires = wires,
        )

        // Exactly 1 PageItem per cell (no duplicated items).
        assertEquals(all.size, layout.items.size)
        assertEquals(all.size, layout.items.map { it.cellId }.distinct().size)

        // All 3 wired blocks MUST land on the exact same page.
        val groupPages = group.map { c -> layout.itemFor(c.id)!!.page }.distinct()
        assertEquals("Wired cluster must not split across PDF pages: $groupPages", 1, groupPages.size)
    }

    @Test
    fun obstacleAwareRouteDetoursAroundIntermediateBlock() {
        val topCard = Rect(100f, 40f, 220f, 90f)
        val middleObstacle = Rect(95f, 130f, 225f, 180f)
        val bottomCard = Rect(100f, 220f, 220f, 270f)

        val route = WorksheetWiring.obstacleAwareRoute(
            from = topCard,
            to = bottomCard,
            obstacles = listOf(middleObstacle),
            clearance = 8f,
            pageWidth = 600f,
            gridStep = 12f,
        )

        assertTrue("Route should have detour segments (>= 4 points), got $route", route.size >= 4)
        assertFalse(
            "Routed wire must NOT intersect intermediate obstacle card: $route",
            WorksheetWiring.polylineHitsAny(route, listOf(middleObstacle)),
        )
    }
}
