package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.math.expr.MathNode
import com.example.mobilemathstudio.ocr.NormCrop
import com.example.mobilemathstudio.ocr.OcrLatexNormalizer
import com.example.mobilemathstudio.ocr.decoderShouldStop
import com.example.mobilemathstudio.ocr.rotateCropClockwise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release021Test {
    @Test
    fun integralEchoIsFullyTwoDimensional() {
        val line = "∫(dx)/(√(x^(2)+a^(2))) = ln|x+√(x² + a²)|+C"
        val document = AnswerMath.lineDocument(AnswerMath.split(line).single(), mixed = false)
        val texts = collectText(document.root)
        assertFalse(texts, texts.contains("x^(2)"))
        assertFalse(texts, texts.contains("a^(2)"))
        assertFalse(texts, texts.contains("/"))
        assertTrue(containsFraction(document.root))
        assertTrue(containsRoot(document.root))
        assertTrue(containsPower(document.root))
    }

    @Test
    fun copyStringsCoverNumberFractionSystemAndComplex() {
        assertEquals("42", AnswerCopy.plain("42"))
        assertTrue(AnswerCopy.latex("42").contains("42"))

        assertEquals("3/2", AnswerCopy.plain("3/2"))
        assertTrue(AnswerCopy.latex("3/2").contains("\\frac"))

        assertEquals("x = 1, y = 2", AnswerCopy.plain("x = 1\ny = 2"))
        val systemLatex = AnswerCopy.latex("x = 1\ny = 2")
        assertTrue(systemLatex, systemLatex.contains("x"))
        assertTrue(systemLatex, systemLatex.contains("y"))

        assertEquals("1 + i√3", AnswerCopy.plain("1 + i√3"))
        val complexLatex = AnswerCopy.latex("1 + i√3")
        assertTrue(complexLatex, complexLatex.contains("\\sqrt"))
    }

    @Test
    fun russianAliasesRespectWordBoundariesAndKeepPlusMinus() {
        assertEquals("\\tan(x)", OcrLatexNormalizer.normalize("tg(x)"))
        assertEquals("\\cot(x)", OcrLatexNormalizer.normalize("ctg(x)"))
        assertEquals("\\arctan(x)", OcrLatexNormalizer.normalize("arctg(x)"))
        assertEquals("\\operatorname{arccot}(x)", OcrLatexNormalizer.normalize("arcctg(x)"))
        assertEquals("\\log_{10}(x)", OcrLatexNormalizer.normalize("lg(x)"))
        assertEquals("\\sinh(x)", OcrLatexNormalizer.normalize("sh(x)"))
        assertEquals("\\cosh(x)", OcrLatexNormalizer.normalize("ch(x)"))
        assertEquals("\\tanh(x)", OcrLatexNormalizer.normalize("th(x)"))
        assertEquals("\\tan(x)", OcrLatexNormalizer.normalize("\\operatorname{tg}(x)"))
        assertEquals("stage", OcrLatexNormalizer.normalize("stage"))
        assertEquals("x\\pm y", OcrLatexNormalizer.normalize("x\\pm y"))
    }

    @Test
    fun plusMinusSplitsIntoBothBranches() {
        val outcome = MathEngine.solve("2 ± 3")
        val text = outcomeText(outcome)
        assertTrue(text, text.contains("-1") || text.contains("−1"))
        assertTrue(text, text.contains("5"))

        val equation = MathEngine.solve("x = 1 ± 2")
        val roots = outcomeText(equation)
        assertTrue(roots, roots.contains("-1") || roots.contains("−1"))
        assertTrue(roots, roots.contains("3"))
    }

    @Test
    fun indefiniteIntegralIdentityIsRecognized() {
        val outcome = MathEngine.solve("∫ 2x dx = x^2 + C")
        val text = outcomeText(outcome)
        assertTrue(text, text.contains("True") || text.contains("Верно"))
    }

    @Test
    fun cropRotatesClockwiseAndStaysInsideTheImage() {
        val rotated = rotateCropClockwise(NormCrop(0.1f, 0.2f, 0.8f, 0.7f))
        assertEquals(0.3f, rotated.left, 0.0001f)
        assertEquals(0.1f, rotated.top, 0.0001f)
        assertEquals(0.8f, rotated.right, 0.0001f)
        assertEquals(0.8f, rotated.bottom, 0.0001f)
        assertTrue(rotated.left in 0f..1f && rotated.right in 0f..1f)
        assertTrue(rotated.top in 0f..1f && rotated.bottom in 0f..1f)
    }

    @Test
    fun decoderStopsARepeatedToken() {
        assertFalse(decoderShouldStop(List(10) { 7 }, 7, spaceOrBracket = false))
        assertTrue(decoderShouldStop(List(11) { 7 }, 7, spaceOrBracket = false))
        assertFalse(decoderShouldStop(List(14) { 3 }, 3, spaceOrBracket = true))
        assertTrue(decoderShouldStop(List(15) { 3 }, 3, spaceOrBracket = true))
    }

    private fun outcomeText(outcome: SolveOutcome): String = when (outcome) {
        is SolveOutcome.Solutions -> outcome.exactLines.joinToString("\n")
        is SolveOutcome.Value -> outcome.exact
        is SolveOutcome.Info -> outcome.message
        is SolveOutcome.Error -> outcome.message
    }

    private fun collectText(node: MathNode): String = when (node) {
        is MathNode.Text -> node.value
        is MathNode.Row -> node.children.joinToString("") { collectText(it) }
        is MathNode.Fraction -> collectText(node.num) + collectText(node.den)
        is MathNode.Root -> collectText(node.radicand)
        is MathNode.Power -> collectText(node.base) + collectText(node.exp)
        is MathNode.Parens -> collectText(node.inner)
        else -> ""
    }

    private fun containsFraction(node: MathNode): Boolean = when (node) {
        is MathNode.Fraction -> true
        is MathNode.Row -> node.children.any { containsFraction(it) }
        is MathNode.Root -> containsFraction(node.radicand)
        is MathNode.Power -> containsFraction(node.base) || containsFraction(node.exp)
        is MathNode.Parens -> containsFraction(node.inner)
        else -> false
    }

    private fun containsRoot(node: MathNode): Boolean = when (node) {
        is MathNode.Root -> true
        is MathNode.Row -> node.children.any { containsRoot(it) }
        is MathNode.Fraction -> containsRoot(node.num) || containsRoot(node.den)
        is MathNode.Power -> containsRoot(node.base) || containsRoot(node.exp)
        is MathNode.Parens -> containsRoot(node.inner)
        else -> false
    }

    private fun containsPower(node: MathNode): Boolean = when (node) {
        is MathNode.Power -> true
        is MathNode.Row -> node.children.any { containsPower(it) }
        is MathNode.Fraction -> containsPower(node.num) || containsPower(node.den)
        is MathNode.Root -> containsPower(node.radicand)
        is MathNode.Parens -> containsPower(node.inner)
        else -> false
    }
}
