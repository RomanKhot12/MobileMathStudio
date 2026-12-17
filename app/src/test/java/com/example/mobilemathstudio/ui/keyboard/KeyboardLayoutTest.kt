package com.example.mobilemathstudio.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutTest {

    @Test
    fun utilityRowReplacesEnterWithUndoAndRedo() {
        val keys = KeyboardLayouts.utilityRow(KeyboardLayer.Standard, nestedSlot = false)
        val actions = keys.map { it.action }

        assertTrue(KeyAction.Undo in actions)
        assertTrue(KeyAction.Redo in actions)
        assertTrue(KeyAction.Backspace in actions)
        assertFalse(keys.any { it.icon == KeyIcon.Backspace && it.label == "↵" })
        assertFalse(keys.any { it.label == "↵" })
        assertTrue(keys.any { it.icon == KeyIcon.Undo })
        assertTrue(keys.any { it.icon == KeyIcon.Redo })
    }

    @Test
    fun nestedUtilityRowKeepsConfirmAlongsideUndoRedo() {
        val keys = KeyboardLayouts.utilityRow(KeyboardLayer.Standard, nestedSlot = true)
        val actions = keys.map { it.action }

        assertTrue(KeyAction.ConfirmSlot in actions)
        assertTrue(KeyAction.Undo in actions)
        assertTrue(KeyAction.Redo in actions)
        assertFalse(keys.any { it.label == "↵" })
    }

    @Test
    fun acClearsTheActiveFormulaAndIsNotDanger() {
        val ac = KeyboardLayouts.standard().flatten()
            .single { it.action == KeyAction.ClearAll }
        assertFalse(ac.danger)
        assertFalse(ac.accent)
        assertFalse(
            KeyboardLayouts.utilityRow(KeyboardLayer.Standard)
                .any { it.action == KeyAction.ClearAll },
        )
    }

    @Test
    fun canvasClearSitsNextToUndoRedoAndIsDanger() {
        val keys = KeyboardLayouts.utilityRow(KeyboardLayer.Standard, nestedSlot = false)
        val undo = keys.indexOfFirst { it.action == KeyAction.Undo }
        val redo = keys.indexOfFirst { it.action == KeyAction.Redo }
        val clear = keys.indexOfFirst { it.action == KeyAction.ClearCanvas }

        assertTrue(undo >= 0 && redo == undo + 1 && clear == redo + 1)
        assertTrue(keys[clear].danger)
        assertTrue(keys[clear].icon == KeyIcon.ClearCanvas)
    }

    @Test
    fun equalsKeyOffersInequalityFlyout() {
        val eq = KeyboardLayouts.standard().flatten().single { it.label == "=" }
        val labels = eq.flyout.map { it.label }
        assertTrue(labels.containsAll(listOf(">", "<", "≥", "≤", "=")))
        eq.flyout.forEach { opt ->
            assertTrue(opt.action is KeyAction.Insert)
        }
    }

    @Test
    fun advancedLayerHasImaginaryUnitNextToConstants() {
        val keys = KeyboardLayouts.advanced().flatten()
        val labels = keys.map { it.label }
        assertTrue(labels.contains("i"))
        assertTrue(labels.contains("π"))
        assertTrue(labels.contains("e"))
        val i = keys.single { it.label == "i" }
        assertEquals("i", (i.action as KeyAction.Insert).token)
        assertTrue(i.longPressExponent)
    }

    @Test
    fun digitsAndVariablesLongPressAsExponents() {
        val standard = KeyboardLayouts.standard().flatten()
        assertTrue(standard.filter { it.label in listOf("0", "1", "2", "x", "y", "𝑥", "𝑦") }.all { it.longPressExponent })
        assertFalse(standard.single { it.label == "+" }.longPressExponent)
    }

    @Test
    fun keysFallIntoDistinctVisualFamilies() {
        val standard = KeyboardLayouts.standard().flatten().associateBy { it.label }
        listOf("0", "1", "9", ".", ",").forEach { assertEquals(it, KeyRole.Digit, keyRole(standard.getValue(it))) }
        listOf("+", "−", "×", "÷", "=", "(", ")", "%").forEach { assertEquals(it, KeyRole.Operator, keyRole(standard.getValue(it))) }
        listOf("√", "𝑎/𝑏", "𝑥ⁿ", "{").forEach { assertEquals(it, KeyRole.Template, keyRole(standard.getValue(it))) }
        assertEquals(KeyRole.Function, keyRole(standard.getValue("𝑥")))
        assertEquals(KeyRole.Utility, keyRole(standard.getValue("AC")))

        val advanced = KeyboardLayouts.advanced().flatten().associateBy { it.label }
        listOf("sin", "log", "π", "lim", "|𝑥|").forEach { assertEquals(it, KeyRole.Function, keyRole(advanced.getValue(it))) }

        val utility = KeyboardLayouts.utilityRow(KeyboardLayer.Standard, nestedSlot = true).associateBy { it.action }
        assertEquals(KeyRole.Primary, keyRole(utility.getValue(KeyAction.Submit)))
        assertEquals(KeyRole.Confirm, keyRole(utility.getValue(KeyAction.ConfirmSlot)))
        assertEquals(KeyRole.Danger, keyRole(utility.getValue(KeyAction.ClearCanvas)))
        assertEquals(KeyRole.Utility, keyRole(utility.getValue(KeyAction.Backspace)))
    }

    @Test
    fun layerKeyLongPressListsEveryLayoutAndMarksTheActiveOne() {
        val names = LayerMenuLabels("Основная", "Функции и константы", "Буквы")
        val key = KeyboardLayouts.utilityRow(KeyboardLayer.Advanced, menu = names).first()

        assertEquals(KeyIcon.Layer, key.icon)
        assertEquals(FlyoutStyle.Menu, key.flyoutStyle)
        assertFalse(key.flyoutCommitsSelf)
        assertEquals(KeyboardLayer.Letters, (key.action as KeyAction.SwitchLayer).layer)
        assertEquals(listOf("Основная", "Функции и константы", "Буквы"), key.flyout.map { it.label })
        assertEquals(
            listOf(KeyboardLayer.Standard, KeyboardLayer.Advanced, KeyboardLayer.Letters),
            key.flyout.map { (it.action as KeyAction.SwitchLayer).layer },
        )
        assertEquals(listOf(false, true, false), key.flyout.map { it.marked })
    }

    @Test
    fun zeroKeyIsWideAgain() {
        val row = KeyboardLayouts.standard().last()
        assertEquals("0", row[0].label)
        assertEquals(2f, row[0].weight, 0.001f)
        assertEquals(listOf(".", ",", "()"), row.drop(1).map { it.label })
        assertTrue(row.none { it.icon == KeyIcon.LayerPrev || it.icon == KeyIcon.LayerNext })
    }

    @Test
    fun pageKeysCycleBesideTheChevronAndAreNotCaretArrows() {
        val keys = KeyboardLayouts.pageKeys(KeyboardLayer.Standard)
        val caret = KeyboardLayouts.utilityRow(KeyboardLayer.Standard).map { it.icon }

        assertEquals(KeyIcon.LayerPrev, keys[0].icon)
        assertEquals(KeyIcon.LayerNext, keys[1].icon)
        assertEquals(KeyboardLayer.Letters, (keys[0].action as KeyAction.SwitchLayer).layer)
        assertEquals(KeyboardLayer.Advanced, (keys[1].action as KeyAction.SwitchLayer).layer)
        assertEquals(
            listOf(
                KeyboardLayer.Standard,
                KeyboardLayer.Advanced,
                KeyboardLayer.Letters,
                KeyboardLayer.Standard,
            ),
            cycle(KeyboardLayer.Standard, forward = true),
        )
        assertEquals(
            listOf(
                KeyboardLayer.Standard,
                KeyboardLayer.Letters,
                KeyboardLayer.Advanced,
                KeyboardLayer.Standard,
            ),
            cycle(KeyboardLayer.Standard, forward = false),
        )
        assertTrue(KeyIcon.ArrowLeft in caret && KeyIcon.ArrowRight in caret)
        assertTrue(keys.none { it.icon == KeyIcon.ArrowLeft || it.icon == KeyIcon.ArrowRight })
        assertEquals(true, com.example.mobilemathstudio.settings.AppSettings().showKeyboardPageKeys)
    }

    @Test
    fun lettersLayoutHasTopDigitRowOneThroughZeroInEveryScript() {
        val expectedDigits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        for (script in LetterScript.entries) {
            val rows = KeyboardLayouts.letters(script)
            assertEquals("Expected digit row + 3 letter rows for $script", 4, rows.size)
            assertEquals(expectedDigits, rows.first().map { it.label })
            assertTrue(rows.first().all { keyRole(it) == KeyRole.Digit })
            assertTrue(rows.first().all { it.longPressExponent })
        }
    }

    private fun cycle(start: KeyboardLayer, forward: Boolean): List<KeyboardLayer> {
        val seen = mutableListOf(start)
        var layer = start
        repeat(3) {
            val keys = KeyboardLayouts.pageKeys(layer)
            val index = if (forward) 1 else 0
            layer = (keys[index].action as KeyAction.SwitchLayer).layer
            seen += layer
        }
        return seen
    }
}
