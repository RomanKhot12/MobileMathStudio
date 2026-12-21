package com.example.mobilemathstudio.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLatexNormalizerTest {
    @Test
    fun normalizesTheSixComplexPix2TextFormulas() {
        val samples = listOf(
            """x = \cfrac { 1 } { 1 + \cfrac { 2 } { x - \frac { 3 } { 4 } } }""" to
                """x=\frac{1}{1+\frac{2}{x-\frac{3}{4}}}""",
            """\frac { \root 3 \of { 2 x - 1 } } { \root 4 \of { x ^ { 2 } + 5 } } = \, - \, 3""" to
                """\frac{\sqrt[3]{2x-1}}{\sqrt[4]{x^{2}+5}}=-3""",
            """\int _ { 0 } ^ { \pi } \frac { \operatorname { s i n } ^ { 2 } ( x ) } { \sqrt { 1 + \operatorname { c o s } ( x ) } } \, d x""" to
                """\int_{0}^{\pi}\frac{\sin^{2}(x)}{\sqrt{1+\cos(x)}}dx""",
            """\begin{cases} { \frac { x _ { 1 } ^ { ~ + 1 } } { 2 } = y _ { 1 } ^ { } } \\ { \sqrt { x _ { 1 } ^ { 2 } + y _ { 1 } ^ { 2 } } = 5 } \\ \end{cases}""" to
                """\begin{cases}\frac{x_{1}+1}{2}=y_{1}\\\sqrt{x_{1}^{2}+y_{1}^{2}}=5\end{cases}""",
            """2 \mathrm { c o s } ^ { 2 } \left( x \right) - \operatorname { s i n } ( x ) - 1 = 0""" to
                """2\cos^{2}(x)-\sin(x)-1=0""",
            """\left[ a \right] + \left| b \right|""" to
                """[a]+|b|""",
        )
        samples.forEach { (raw, expected) ->
            assertEquals(raw, expected, OcrLatexNormalizer.normalize(raw))
        }
    }

    @Test
    fun keepsCasesBracesAndDoesNotTouchLeftBraceOrRightDot() {
        assertEquals(
            """\left\{x\right.+(y)""",
            OcrLatexNormalizer.normalize("""\left\{ x \right. + \left( y \right)"""),
        )
        assertEquals(
            """\begin{cases}{a}{b}\\c\end{cases}""",
            OcrLatexNormalizer.normalize("""\begin{cases}{a}{b}\\c\end{cases}"""),
        )
        assertEquals(
            """\sqrt[n+1]{\frac{x}{y}}""",
            OcrLatexNormalizer.normalize("""\root n+1 \of { \frac { x } { y } }"""),
        )
    }
}
