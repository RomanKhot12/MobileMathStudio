package com.example.mobilemathstudio.math.expr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ✓ must leave a nested power before jumping to the next fraction slot. */
class ConfirmSlotNestedTest {

    @Test
    fun powerInsideNumeratorReturnsToTheNumeratorFirst() {
        var doc = MathEditor.insertFraction(MathDocument.empty())
        doc = MathEditor.insertPower(doc)
        doc = MathEditor.insertText(doc, "x")
        doc = MathEditor.confirmSlot(doc)
        doc = MathEditor.insertText(doc, "2")
        assertEquals("(x^(2))/()", doc.toLinear())
        assertEquals(listOf(0, 0, 1), doc.caret.path)

        doc = MathEditor.confirmSlot(doc)
        assertNotEquals("jumped to the denominator too early", listOf(0, 1), doc.caret.path)
        assertEquals(listOf(0, 0, 1), doc.caret.path)
        // The checkmark leaves the exponent. The caret is a new hole beside
        // the power, on the numerator's line — not the superscript text.
        assertTrue(MathEditor.nodeAt(doc, doc.caret.path) is MathNode.Hole)
        val numerator = (doc.root.children.single() as MathNode.Fraction).num
        assertTrue(numerator is MathNode.Row)
        val power = (numerator as MathNode.Row).children.first()
        assertTrue(power is MathNode.Power)
        assertTrue((power as MathNode.Power).exp is MathNode.Text)
        assertFalse(caretIsInsideExponent(doc))

        doc = MathEditor.insertText(doc, "+1")
        assertEquals("(x^(2)+1)/()", doc.toLinear())

        doc = MathEditor.confirmSlot(doc)
        assertEquals(listOf(0, 1), doc.caret.path)
    }

    @Test
    fun aBareFractionStillMovesFromNumeratorToDenominator() {
        var doc = MathEditor.insertFraction(MathDocument.empty())
        doc = MathEditor.insertText(doc, "1")
        doc = MathEditor.confirmSlot(doc)
        assertEquals(listOf(0, 1), doc.caret.path)
        assertEquals("(1)/()", doc.toLinear())
    }

    @Test
    fun powerInsideDenominatorStaysInTheDenominator() {
        var doc = MathEditor.insertFraction(MathDocument.empty())
        doc = MathEditor.insertText(doc, "1")
        doc = MathEditor.confirmSlot(doc)
        doc = MathEditor.insertPower(doc)
        doc = MathEditor.insertText(doc, "x")
        doc = MathEditor.confirmSlot(doc)
        doc = MathEditor.insertText(doc, "2")

        doc = MathEditor.confirmSlot(doc)
        assertTrue(doc.caret.path.size >= 2)
        assertEquals(1, doc.caret.path[1])
        assertTrue(MathEditor.nodeAt(doc, doc.caret.path) is MathNode.Hole)
        assertFalse(caretIsInsideExponent(doc))
        doc = MathEditor.insertText(doc, "+3")
        assertTrue(doc.toLinear(), doc.toLinear().contains("x^(2)+3"))
        assertTrue(doc.toLinear().startsWith("(1)/"))
    }

    @Test
    fun confirmAfterAFilledExponentParksTheCaretBesideThePower() {
        var doc = MathEditor.insertPower(MathDocument.empty())
        doc = MathEditor.insertText(doc, "x")
        doc = MathEditor.confirmSlot(doc)
        doc = MathEditor.insertText(doc, "2")

        doc = MathEditor.confirmSlot(doc)
        assertEquals("x^(2)", doc.toLinear())
        assertEquals(listOf(1), doc.caret.path)
        assertTrue(MathEditor.nodeAt(doc, doc.caret.path) is MathNode.Hole)
        assertTrue(doc.root.children[0] is MathNode.Power)
        assertFalse(caretIsInsideExponent(doc))
        assertFalse(caretIsInsideFractionSlot(doc))

        doc = MathEditor.insertText(doc, "+")
        assertEquals("x^(2)+", doc.toLinear())
        assertEquals(listOf(1), doc.caret.path)
        assertEquals(1, doc.caret.offset)
    }

    @Test
    fun confirmAfterBothFractionSlotsParksTheCaretBesideTheFraction() {
        var doc = MathEditor.insertFraction(MathDocument.empty())
        doc = MathEditor.insertText(doc, "1")
        doc = MathEditor.confirmSlot(doc)
        doc = MathEditor.insertText(doc, "2")

        doc = MathEditor.confirmSlot(doc)
        assertEquals("(1)/(2)", doc.toLinear())
        assertEquals(listOf(1), doc.caret.path)
        assertTrue(MathEditor.nodeAt(doc, doc.caret.path) is MathNode.Hole)
        assertTrue(doc.root.children[0] is MathNode.Fraction)
        assertFalse(caretIsInsideFractionSlot(doc))

        doc = MathEditor.insertText(doc, "+")
        assertEquals("(1)/(2)+", doc.toLinear())
    }

    @Test
    fun confirmAfterASquareRootParksTheCaretBesideTheRoot() {
        var doc = MathEditor.insertSqrt(MathDocument.empty())
        doc = MathEditor.insertText(doc, "x")

        doc = MathEditor.confirmSlot(doc)
        assertEquals("√(x)", doc.toLinear())
        assertEquals(listOf(1), doc.caret.path)
        assertTrue(MathEditor.nodeAt(doc, doc.caret.path) is MathNode.Hole)
        assertTrue(doc.root.children[0] is MathNode.Root)
    }

    private fun caretIsInsideExponent(doc: MathDocument): Boolean {
        val path = doc.caret.path
        for (depth in 1 until path.size) {
            val node = MathEditor.nodeAt(doc, path.take(depth))
            if (node is MathNode.Power && path[depth] == 1) return true
        }
        return false
    }

    private fun caretIsInsideFractionSlot(doc: MathDocument): Boolean {
        val path = doc.caret.path
        for (depth in 1 until path.size) {
            val node = MathEditor.nodeAt(doc, path.take(depth))
            if (node is MathNode.Fraction) return true
        }
        return false
    }
}
