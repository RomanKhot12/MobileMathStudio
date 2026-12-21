package com.example.mobilemathstudio.math

import androidx.compose.ui.geometry.Offset
import com.example.mobilemathstudio.math.expr.MathDocument
import com.example.mobilemathstudio.math.expr.MathEditor
import com.example.mobilemathstudio.math.expr.MathNode
import com.example.mobilemathstudio.settings.AppSettings
import com.example.mobilemathstudio.ui.canvas.CellKind
import com.example.mobilemathstudio.ui.canvas.TypeCanvasState
import com.example.mobilemathstudio.ui.glass.GlassEdgeBleed
import com.example.mobilemathstudio.ui.glass.LiquidGlassPresets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verification tests for Release v0.1.12.1:
 * 1. Quick exponent after `(2 + 7)` wraps `(2 + 7)²` with zero empty base hole.
 * 2. Backspace on a completely empty system `{` unwraps it back to a plain empty formula cell,
 *    while a non-empty system stays a system and edits its active row normally.
 * 3. Liquid Glass default slider values (`Blur = 2.0 dp`, `Mirror = 77%`) & custom overrides.
 * 4. Seamless edge-bleed geometry for Drawer (RIGHT rim only) and Keyboard (TOP rim only).
 */
class Release01121Test {

    private fun countHoles(node: MathNode): Int = when (node) {
        is MathNode.Hole -> 1
        is MathNode.Row -> node.children.sumOf(::countHoles)
        is MathNode.Fraction -> countHoles(node.num) + countHoles(node.den)
        is MathNode.Power -> countHoles(node.base) + countHoles(node.exp)
        is MathNode.Subscript -> countHoles(node.base) + countHoles(node.sub)
        is MathNode.Root -> (node.index?.let(::countHoles) ?: 0) + countHoles(node.radicand)
        is MathNode.Parens -> countHoles(node.inner)
        is MathNode.Overline -> countHoles(node.inner)
        is MathNode.Matrix -> node.rows.sumOf { r -> r.sumOf(::countHoles) }
        is MathNode.Text -> 0
    }

    @Test
    fun quickExponentAfterParenthesizedGroupProducesNoEmptyBaseHole() {
        var doc = MathDocument.empty()
        for (ch in "(2+7)") {
            doc = MathEditor.insertText(doc, ch.toString())
        }
        doc = MathEditor.insertExponent(doc, "2")

        assertEquals("No empty base Hole should appear between `)` and `²`: ${doc.root}", 0, countHoles(doc.root))
        assertEquals("((2+7))^(2)", doc.toLinear())

        // Also works inside a larger expression: `1+(2+7)` + long-press `2` -> `1+((2+7))^(2)`
        var doc2 = MathDocument.empty()
        for (ch in "1+(2+7)") doc2 = MathEditor.insertText(doc2, ch.toString())
        doc2 = MathEditor.insertExponent(doc2, "2")
        assertEquals("Zero empty base holes in `1+(2+7)²`", 0, countHoles(doc2.root))
        assertEquals("1+((2+7))^(2)", doc2.toLinear())

        // Evaluates cleanly to 81!
        val evaluated = MathEngine.solve(doc.toLinear()) as SolveOutcome.Value
        assertEquals("81", evaluated.exact)
    }

    @Test
    fun quickExponentAtStartOrAfterOperatorStillCreatesEmptyBaseSlot() {
        // At start of blank field -> creates empty base hole `□²`
        val atStart = MathEditor.insertExponent(MathDocument.empty(), "2")
        assertEquals(1, countHoles(atStart.root))

        // Immediately after `+` -> creates empty base hole `2+□²`
        var afterPlus = MathDocument.empty()
        afterPlus = MathEditor.insertText(afterPlus, "2+")
        afterPlus = MathEditor.insertExponent(afterPlus, "2")
        assertEquals(1, countHoles(afterPlus.root))
    }

    @Test
    fun backspaceOnCompletelyEmptySystemConvertsBackToPlainFormula() = runBlocking {
        val state = TypeCanvasState()
        state.createCellAtScreen(Offset(120f, 120f))
        state.createOrWrapSystem()
        val sysId = state.focusedId!!
        assertEquals(CellKind.System, state.cells.first { it.id == sysId }.kind)
        assertTrue(state.cells.first { it.id == sysId }.equations.all { it.isBlank() })

        // Backspace on completely empty system -> unwraps `{` into a plain empty Formula cell!
        state.backspace()
        val unwrapped = state.cells.first { it.id == sysId }
        assertEquals("Empty system must unwrap to Formula on Backspace", CellKind.Formula, unwrapped.kind)
        assertTrue("Unwrapped formula must be ready/blank", unwrapped.document.isBlank())
        assertTrue(unwrapped.equations.isEmpty())
    }

    @Test
    fun backspaceOnNonEmptySystemEditsActiveRowWithoutDestroyingSystem() = runBlocking {
        val state = TypeCanvasState()
        state.createCellAtScreen(Offset(120f, 120f))
        state.createOrWrapSystem()
        val sysId = state.focusedId!!
        state.insert("x=5")
        // Move to second empty row and press Backspace: first row is non-empty -> system must STAY!
        state.setActiveEquation(sysId, 1)
        state.backspace()
        val stillSys = state.cells.first { it.id == sysId }
        assertEquals("Non-empty system must NOT unwrap on Backspace", CellKind.System, stillSys.kind)
        assertFalse(stillSys.equations.first().isBlank())
    }

    @Test
    fun liquidGlassSliderDefaultsAndCustomOverridesPropagateToPresets() {
        val defaults = AppSettings()
        assertEquals(2.0f, defaults.liquidGlassBlurDp, 1e-5f)
        assertEquals(0.77f, defaults.liquidGlassMirrorStrength, 1e-5f)

        val zeroBlur = LiquidGlassPresets.floatingTopBar(
            dark = true,
            blurRadiusDp = 0.0f,
            mirrorStrength = 1.0f,
        )
        assertEquals(0.0f, zeroBlur.blurRadiusDp, 1e-5f)
        assertEquals(1.0f, zeroBlur.mirrorStrength, 1e-5f)

        val customDrawer = LiquidGlassPresets.drawerPanel(
            dark = false,
            blurRadiusDp = 6.5f,
            mirrorStrength = 0.35f,
        )
        assertEquals(6.5f, customDrawer.blurRadiusDp, 1e-5f)
        assertEquals(0.35f, customDrawer.mirrorStrength, 1e-5f)
        assertEquals(GlassEdgeBleed.DrawerRightOnly, customDrawer.edgeBleed)

        val customKbd = LiquidGlassPresets.keyboardDock(
            dark = true,
            blurRadiusDp = 0.0f,
            mirrorStrength = 0.90f,
        )
        assertEquals(0.0f, customKbd.blurRadiusDp, 1e-5f)
        assertEquals(0.90f, customKbd.mirrorStrength, 1e-5f)
        assertEquals(GlassEdgeBleed.KeyboardTopOnly, customKbd.edgeBleed)
    }
}
