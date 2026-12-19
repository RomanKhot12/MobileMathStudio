package com.example.mobilemathstudio.math

import com.example.mobilemathstudio.math.expr.MathDocument
import com.example.mobilemathstudio.math.expr.MathNode
import java.math.BigInteger

/** One `x = value` row of an answer. [label] is empty for a bare value. */
data class AnswerLine(val label: String, val value: String)

/** `{` is a simultaneous system, `[` is a disjunction of answers. */
enum class AnswerBrace { None, System, Union }

/** One solution set, with the brace that should stand beside it. */
data class AnswerBlock(val lines: List<AnswerLine>, val brace: AnswerBrace)

/**
 * Blank lines separate alternative solution sets. Several variables in one
 * set are a system; several values of one variable are a disjunction.
 */
data class AnswerPresentation(
    val blocks: List<AnswerBlock>,
    val outer: AnswerBrace,
)

/** A mixed number: `whole` plus `num/den`, all written without a sign. */
data class MixedNumber(val whole: String, val num: String, val den: String)

/**
 * Turns the flat text an engine produces (`x = 121/9`) into something that can be
 * drawn as real mathematics: two-storey fractions and mixed numbers.
 */
object AnswerMath {

    private val FRACTION = Regex("""(-?(?:\d+|π|e))\s*/\s*(\d+|π|e)""")
    private val SIMPLE_FRACTION = Regex("""(-?(?:\d+|[A-Za-zπe]+))/(\d+|[A-Za-zπe]+)""")
    private val TOKEN = Regex("""[A-Za-zπe0-9]+""")
    private val WHOLE_FRACTION = Regex("""^\s*(-?\d+)\s*/\s*(\d+)\s*$""")
    private val LONG_TAIL = Regex("""[.,]\d{11,}""")
    private val IMAGINARY = Regex("""(^|[^A-Za-z])i($|[^A-Za-z])""")
    private val EULER = Regex("""(^|[^A-Za-z])[eE]($|[^A-Za-z])""")
    private const val MINUS = "\u2212"

    fun split(text: String): List<AnswerLine> = text.lines()
        .filter { it.isNotBlank() }
        .map { parseLine(it) }

    fun present(text: String): AnswerPresentation {
        val blocks = text.split(Regex("""\n\s*\n"""))
            .map { block -> block.lines().filter { it.isNotBlank() }.map { parseLine(it) } }
            .filter { it.isNotEmpty() }
            .map { lines -> AnswerBlock(lines, braceFor(lines)) }
        return AnswerPresentation(blocks, AnswerBrace.None)
    }

    private fun parseLine(line: String): AnswerLine {
        val at = line.indexOf('=')
        return if (at < 0) AnswerLine(label = "", value = line.trim())
        else AnswerLine(label = line.take(at).trim(), value = line.substring(at + 1).trim())
    }

    private fun braceFor(lines: List<AnswerLine>): AnswerBrace {
        if (lines.size < 2) return AnswerBrace.None
        val labels = lines.map { it.label }.filter { it.isNotEmpty() }
        return if (labels.size >= 2 && labels.distinct().size >= 2) {
            AnswerBrace.System
        } else {
            AnswerBrace.None
        }
    }

    /**
     * Renders a value as a formula. Every `a/b` inside it becomes a fraction with
     * the numerator above the denominator; when [mixed] is set and the value is a
     * single improper fraction, the equivalent mixed number is appended after an
     * equals sign — `121/9 = 13 4/9`.
     */
    fun document(value: String, mixed: Boolean): MathDocument {
        parseMatrixAnswer(value)?.let { matrix ->
            return MathDocument(root = MathNode.Row(listOf(matrix)))
        }
        val nodes = mutableListOf<MathNode>()
        nodes += valueNodes(value)
        if (mixed) {
            mixedOf(value)?.let { number ->
                nodes += MathNode.Text(" = ")
                nodes += mixedNodes(value.trim().startsWith("-"), number)
            }
        }
        return MathDocument(root = MathNode.Row(nodes))
    }

    /** Renders `[[4, -2], [10, -4]]` as a real 2D parenthesized matrix in the answer plate. */
    private fun parseMatrixAnswer(raw: String): MathNode.Matrix? {
        val s = raw.trim()
        if (!s.startsWith("[[") || !s.endsWith("]]")) return null
        val inner = s.substring(1, s.length - 1).trim()
        val rows = mutableListOf<List<MathNode>>()
        var i = 0
        while (i < inner.length) {
            while (i < inner.length && (inner[i] == ',' || inner[i].isWhitespace())) i++
            if (i >= inner.length) break
            if (inner[i] != '[') return null
            val close = inner.indexOf(']', i + 1)
            if (close < 0) return null
            val cells = inner.substring(i + 1, close).split(',').map { cell ->
                val trimmed = cell.trim()
                val cellNodes = valueNodes(trimmed)
                if (cellNodes.size == 1) cellNodes.first() else MathNode.Row(cellNodes)
            }
            if (cells.isEmpty()) return null
            rows += cells
            i = close + 1
        }
        if (rows.isEmpty()) return null
        return MathNode.Matrix(rows = rows, bracket = com.example.mobilemathstudio.math.expr.MatrixBracket.Paren)
    }

    private val SUBSCRIPT_LABEL = Regex("""^([A-Za-z])_\{?([A-Za-z0-9]+)\}?$""")

    /** A full answer row, including the `x =` (or `z₁ =`) label when there is one. */
    fun lineDocument(line: AnswerLine, mixed: Boolean): MathDocument {
        val value = document(line.value, mixed)
        if (line.label.isEmpty()) return value
        val subMatch = SUBSCRIPT_LABEL.matchEntire(line.label)
        val label: List<MathNode> = when {
            subMatch != null -> listOf(
                MathNode.Subscript(
                    MathNode.Text(subMatch.groupValues[1]),
                    MathNode.Text(subMatch.groupValues[2]),
                ),
                MathNode.Text(" = "),
            )
            line.label.length == 1 && line.label[0].isLetter() ->
                listOf(MathNode.Text(line.label), MathNode.Text(" = "))
            else -> listOf(MathNode.Text("${line.label} = "))
        }
        return MathDocument(root = MathNode.Row(label + value.root.children))
    }

    /** The mixed form of an improper fraction, or null when there is nothing to convert. */
    fun mixedOf(value: String): MixedNumber? {
        val match = WHOLE_FRACTION.matchEntire(value) ?: return null
        val numerator = match.groupValues[1].removePrefix("-").toBigIntegerOrNull() ?: return null
        val denominator = match.groupValues[2].toBigIntegerOrNull() ?: return null
        if (denominator.signum() == 0) return null
        val whole = numerator / denominator
        val rest = numerator.mod(denominator)
        // Proper fractions and plain integers stay as they are.
        if (whole.signum() == 0 || rest.signum() == 0) return null
        return MixedNumber(whole.toString(), rest.toString(), denominator.toString())
    }

    /**
     * The expression whose digits the long-number viewer should expand, or null
     * when there is nothing interesting to open.
     */
    fun inspectSource(value: String): String? {
        val text = value.trim()
        if (text.isEmpty()) return null
        if ('∞' in text || "undefined" in text || IMAGINARY.containsMatchIn(text)) return null
        if (LONG_TAIL.containsMatchIn(text)) return text
        DecimalExpansion.rationalOf(text)?.let { (_, denominator) ->
            return text.takeIf { DecimalExpansion.repeats(denominator) }
        }
        if (looksLikeNumericConstant(text)) {
            if (text == "π" || text == "Pi" || 'π' in text || '√' in text) return text.replace("Pi", "π")
            if (text == "e" || text == "E" || EULER.containsMatchIn(text)) return text
        }
        if ('π' in text) return "π"
        if (EULER.containsMatchIn(text)) return "e"
        return null
    }

    fun isInspectable(value: String): Boolean = inspectSource(value) != null

    /**
     * Digits, arithmetic and the constants π / e / √ — not a free variable like k.
     */
    private fun looksLikeNumericConstant(text: String): Boolean {
        if (text.none { it.isDigit() || it == 'π' || it == 'e' || it == 'E' || it == '√' }) return false
        return text.all { c ->
            c.isDigit() || c == 'π' || c == 'e' || c == 'E' || c == '√' ||
                c == '(' || c == ')' || c == '/' || c == '*' || c == '+' ||
                c == '-' || c == '.' || c == '^' || c == ' '
        }
    }

    private fun valueNodes(value: String): List<MathNode> {
        val nodes = mutableListOf<MathNode>()
        var index = 0
        while (index < value.length) {
            val fraction = fractionAt(value, index)
            if (fraction == null) {
                val next = nextFractionStart(value, index + 1)
                val end = next ?: value.length
                if (end > index) nodes += MathNode.Text(value.substring(index, end))
                index = end
            } else {
                if (fraction.start > index) nodes += MathNode.Text(value.substring(index, fraction.start))
                nodes += fractionNodes(fraction.numerator, fraction.denominator)
                index = fraction.end
            }
        }
        return nodes.ifEmpty { listOf(MathNode.Text(value)) }
    }

    private data class FractionSpan(val start: Int, val end: Int, val numerator: String, val denominator: String)

    /**
     * A fraction whose numerator is a whole operand: `121/9`, `x/2`, or `(3*x)/4`.
     * `sin(x)/2` stays text — the parenthesis belongs to the function.
     */
    private fun fractionAt(value: String, index: Int): FractionSpan? {
        if (index >= value.length) return null
        if (value[index] == '(' && operandStart(value, index)) {
            val close = matchingClose(value, index) ?: return null
            if (value.getOrNull(close + 1) != '/') return null
            val den = denominatorAt(value, close + 2) ?: return null
            return FractionSpan(index, den.end, value.substring(index + 1, close), den.text)
        }
        val simple = SIMPLE_FRACTION.find(value, index) ?: return null
        if (simple.range.first != index) return null
        if (!operandStart(value, index)) return null
        return FractionSpan(index, simple.range.last + 1, simple.groupValues[1], simple.groupValues[2])
    }

    private fun nextFractionStart(value: String, from: Int): Int? {
        var i = from
        while (i < value.length) {
            if (fractionAt(value, i) != null) return i
            i++
        }
        return null
    }

    private fun operandStart(value: String, index: Int): Boolean {
        if (index == 0) return true
        val prev = value[index - 1]
        return prev !in 'A'..'Z' && prev !in 'a'..'z' && prev !in '0'..'9' && prev != 'π'
    }

    private fun matchingClose(value: String, open: Int): Int? {
        var depth = 0
        for (i in open until value.length) {
            when (value[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private data class DenSpan(val end: Int, val text: String)

    private fun denominatorAt(value: String, start: Int): DenSpan? {
        if (start >= value.length) return null
        if (value[start] == '(') {
            val close = matchingClose(value, start) ?: return null
            return DenSpan(close + 1, value.substring(start + 1, close))
        }
        val match = TOKEN.find(value, start) ?: return null
        if (match.range.first != start) return null
        return DenSpan(match.range.last + 1, match.value)
    }

    private fun displayOperand(raw: String): String = raw.replace("*", "")

    private fun fractionNodes(numerator: String, denominator: String): List<MathNode> {
        val negative = numerator.trim().startsWith("-")
        val fraction = MathNode.Fraction(
            num = MathNode.Text(displayOperand(numerator.removePrefix("-").trim())),
            den = MathNode.Text(displayOperand(denominator.trim())),
        )
        // The sign belongs beside the bar, not on top of it.
        return if (negative) listOf(MathNode.Text(MINUS), fraction) else listOf(fraction)
    }

    private fun mixedNodes(negative: Boolean, number: MixedNumber): List<MathNode> {
        val nodes = mutableListOf<MathNode>()
        if (negative) nodes += MathNode.Text(MINUS)
        nodes += MathNode.Text(number.whole)
        nodes += MathNode.Fraction(MathNode.Text(number.num), MathNode.Text(number.den))
        return nodes
    }

    private fun String.toBigIntegerOrNull() = runCatching { BigInteger(this) }.getOrNull()
}
