package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.math.expr.MathNode
import com.example.mobilemathstudio.math.worksheet.CellWire
import com.example.mobilemathstudio.math.worksheet.WorksheetEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verification tests for Release v0.1.11.1 polish patch:
 * 1. Unified 2D answer formatting (no raw `*`, no raw `^`, vertical fractions for `5π/6` and `1/4 * (-3 + √17)`).
 * 2. MathCAD `Vars (N)` sheet definition collector across global `≡`, wired groups, and local `:=`.
 * 3. Mixed equation + inequality system `{ y = x ; x > 3 }` never returns `No solutions`.
 */
class Release01111Test {

    private fun collectNodes(node: MathNode): List<MathNode> = when (node) {
        is MathNode.Row -> listOf(node) + node.children.flatMap(::collectNodes)
        is MathNode.Fraction -> listOf(node) + collectNodes(node.num) + collectNodes(node.den)
        is MathNode.Power -> listOf(node) + collectNodes(node.base) + collectNodes(node.exp)
        is MathNode.Subscript -> listOf(node) + collectNodes(node.base) + collectNodes(node.sub)
        is MathNode.Root -> listOf(node) + collectNodes(node.radicand) + (node.index?.let(::collectNodes) ?: emptyList())
        is MathNode.Parens -> listOf(node) + collectNodes(node.inner)
        is MathNode.Overline -> listOf(node) + collectNodes(node.inner)
        is MathNode.Matrix -> listOf(node) + node.rows.flatten().flatMap(::collectNodes)
        else -> listOf(node)
    }

    private fun allText(node: MathNode): String =
        collectNodes(node).filterIsInstance<MathNode.Text>().joinToString("") { it.value }

    @Test
    fun unitFractionBeforeParensFoldsIntoSingle2DFraction() {
        val doc = AnswerMath.document("1/4 * (-3 + √17)", mixed = false)
        val nodes = collectNodes(doc.root)
        val fracs = nodes.filterIsInstance<MathNode.Fraction>()
        assertEquals("Expected single 2D fraction, got $nodes", 1, fracs.size)
        val frac = fracs.single()
        assertEquals("4", allText(frac.den))
        val numerator = doc.root.toString()
        assertTrue("Numerator should contain -3 and √17: $numerator", numerator.contains("17") && numerator.contains("Root"))
        assertFalse("Should not contain raw *: ${allText(doc.root)}", "*" in allText(doc.root))
        assertFalse("Should not contain leading 1/4: ${allText(doc.root)}", "1/4" in allText(doc.root))
    }

    @Test
    fun arctanSumEquationProducesClean2DFraction() {
        val res = MathEngine.solve("arctan(x) + arctan(2x) = pi/4") as SolveOutcome.Solutions
        val exact = res.exactLines.single()
        assertFalse("Must not contain raw '*': $exact", "*" in exact)
        val line = AnswerMath.split(exact).single()
        val doc = AnswerMath.document(line.value, mixed = false)
        val fracs = collectNodes(doc.root).filterIsInstance<MathNode.Fraction>()
        assertTrue("Expected 2D fraction in arctan answer ($exact), got $fracs", fracs.isNotEmpty())
        assertFalse("No raw '*' in 2D text: ${allText(doc.root)}", "*" in allText(doc.root))
    }

    @Test
    fun coefficientPiFractionRendersAs2DFraction() {
        for (expr in listOf("π/6 + 2πk", "5π/6 + 2πk", "-π/2 + 2πk")) {
            val doc = AnswerMath.document(expr, mixed = false)
            val fracs = collectNodes(doc.root).filterIsInstance<MathNode.Fraction>()
            assertEquals("Expected vertical 2D fraction for `$expr`", 1, fracs.size)
            assertFalse("Must not leave inline `/` in `$expr`: ${allText(doc.root)}", "/" in allText(doc.root))
        }
        val fivePiDoc = AnswerMath.document("5π/6 + 2πk", mixed = false)
        val fivePiFrac = collectNodes(fivePiDoc.root).filterIsInstance<MathNode.Fraction>().single()
        assertEquals("5π", allText(fivePiFrac.num))
        assertEquals("6", allText(fivePiFrac.den))
    }

    @Test
    fun dependentLinearSystemAndRawMultiplicationHaveNoAsterisk() {
        val directDoc = AnswerMath.document("2*(2-y)", mixed = false)
        assertFalse("Must strip raw `*` from `2*(2-y)`: ${allText(directDoc.root)}", "*" in allText(directDoc.root))

        val res = MathEngine.solveSystem(listOf("x + 2y = 4", "2x + 4y = 8")) as SolveOutcome.Solutions
        val joined = res.exactLines.joinToString("\n")
        assertFalse("Dependent system output must not contain `*`: $joined", "*" in joined)
    }

    @Test
    fun derivativeRendersWithReal2DPowerNodesAndNoRawCaretOrAsterisk() {
        val res = MathEngine.solve("d/dx(x^3 * sin(2x))") as SolveOutcome.Value
        val exact = res.exact
        assertFalse("Derivative must not contain raw '*': $exact", "*" in exact)
        assertFalse("Derivative must not contain '·(': $exact", "·(" in exact)

        val doc = AnswerMath.document(exact, mixed = false)
        val nodes = collectNodes(doc.root)
        val powers = nodes.filterIsInstance<MathNode.Power>()
        assertTrue("Expected 2D MathNode.Power for x^2 / x^3 in `$exact`, got $nodes", powers.isNotEmpty())
        assertFalse("Must not leave raw `^` in rendered text: ${allText(doc.root)}", "^" in allText(doc.root))
        assertFalse("Must not leave raw `*` in rendered text: ${allText(doc.root)}", "*" in allText(doc.root))

        // Direct guard for legacy middot format `x^2·(2x·cos(2x)+3sin(2x))`
        val cleaned = AnswerMath.document("x^2·(2x·cos(2x)+3sin(2x))", mixed = false)
        val cleanedNodes = collectNodes(cleaned.root)
        assertTrue("Expected 2D MathNode.Power", cleanedNodes.any { it is MathNode.Power })
        assertFalse("No raw `^`", "^" in allText(cleaned.root))
        assertFalse("No `·` before paren or function", "·" in allText(cleaned.root))
    }

    @Test
    fun mixedEquationAndInequalitySystemDoesNotSayNoSolutions() {
        val res = MathEngine.solveSystem(listOf("y = x", "x > 3"))
        assertTrue("Expected Solutions for {y = x; x > 3}, got $res", res is SolveOutcome.Solutions)
        val lines = (res as SolveOutcome.Solutions).exactLines
        assertTrue("Should keep curve equation `y = x`: $lines", lines.any { it.replace(" ", "") == "y=x" })
        assertTrue("Should keep domain restriction for x > 3: $lines", lines.any { "3" in it })

        // Contradictory inequalities must still report No solutions.
        val impossible = MathEngine.solveSystem(listOf("y = x", "x > 5", "x < 2"))
        assertTrue("Contradictory constraints must return No solutions, got $impossible", impossible is SolveOutcome.Info)
        assertEquals(SolveMessages.NO_SOLUTIONS, (impossible as SolveOutcome.Info).message)
    }

    @Test
    fun worksheetVarsCollectorIncludesParallelWiredGroupsGlobalAndLocal() {
        val cells = listOf(
            WorksheetEngine.CellInput(id = "g1", x = 0f, y = 0f, text = "g ≡ 9.8"),
            WorksheetEngine.CellInput(id = "a1", x = 0f, y = 100f, text = "a := 5", cachedExact = "a = 5"),
            WorksheetEngine.CellInput(id = "u1", x = 0f, y = 200f, text = "a + 10"),
            WorksheetEngine.CellInput(id = "a2", x = 300f, y = 100f, text = "a := 7", cachedExact = "a = 7"),
            WorksheetEngine.CellInput(id = "u2", x = 300f, y = 200f, text = "a + 10"),
            WorksheetEngine.CellInput(id = "loc", x = 0f, y = 320f, text = "k := 2"),
        )
        val wires = listOf(CellWire("a1", "u1"), CellWire("a2", "u2"))

        val defs = WorksheetEngine.collectSheetDefinitions(cells, wires)
        assertEquals("Expected 4 definitions (g, group1 a, group2 a, local k)", 4, defs.size)

        val byId = defs.associateBy { it.cellId }
        assertEquals(WorksheetEngine.DefinitionScope.Global, byId.getValue("g1").scope)
        assertEquals(WorksheetEngine.DefinitionScope.Group(1), byId.getValue("a1").scope)
        assertEquals(WorksheetEngine.DefinitionScope.Group(2), byId.getValue("a2").scope)
        assertEquals(WorksheetEngine.DefinitionScope.Local, byId.getValue("loc").scope)
    }
}
