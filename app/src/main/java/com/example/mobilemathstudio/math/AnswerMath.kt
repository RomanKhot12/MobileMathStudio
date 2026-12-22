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
    // Matches `5π/6`, `-π/2`, `121/9`, `3x/4`, `x/2` — including leading numeric coefficient before `π`/`e`/variable.
    private val SIMPLE_FRACTION = Regex("""(-?(?:\d*[A-Za-zπe]+|\d+))/(\d*[A-Za-zπe]+|\d+)""")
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
        if (at < 0) return AnswerLine(label = "", value = line.trim())
        val label = line.take(at).trim()
        // Only a variable name is a label. An integral or any other left-hand
        // expression stays inside the value so the whole line is drawn in 2D.
        return if (isAnswerLabel(label)) {
            AnswerLine(label = label, value = line.substring(at + 1).trim())
        } else {
            AnswerLine(label = "", value = line.trim())
        }
    }

    private fun isAnswerLabel(label: String): Boolean {
        if (label.isEmpty()) return false
        if (SUBSCRIPT_LABEL.matches(label)) return true
        return label.all { it.isLetterOrDigit() || it == '_' || it == 'π' } && label.any { it.isLetter() }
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
        val normalized = normalizeAnswerDisplay(value)
        return parseAnswer(normalized).ifEmpty { listOf(MathNode.Text(normalized)) }
    }

    /**
     * Walks an answer and turns roots, stacked fractions and powers into nodes.
     * A slash stays text only when it is not a fraction (`sin(x)/2` keeps the call).
     */
    private fun parseAnswer(source: String): List<MathNode> {
        val out = mutableListOf<MathNode>()
        val text = StringBuilder()
        var index = 0
        fun flush() {
            if (text.isNotEmpty()) {
                out += inlineMathNodes(text.toString())
                text.clear()
            }
        }
        while (index < source.length) {
            if (source[index] == '√') {
                flush()
                val (node, next) = parseRoot(source, index)
                out += node
                index = next
                continue
            }
            val fraction = fractionAt(source, index)
            if (fraction != null) {
                flush()
                out += fractionNodes(fraction.numerator, fraction.denominator)
                index = fraction.end
                continue
            }
            text.append(source[index])
            index++
        }
        flush()
        return out
    }

    private fun parseRoot(source: String, start: Int): Pair<MathNode, Int> {
        var i = start + 1
        while (i < source.length && source[i].isWhitespace()) i++
        if (i < source.length && source[i] == '(') {
            val close = matchingClose(source, i)
            if (close != null) {
                val inner = parseAnswer(source.substring(i + 1, close))
                return MathNode.Root(null, wrapInline(inner)) to (close + 1)
            }
        }
        val token = TOKEN.find(source, i)
        if (token != null && token.range.first == i) {
            return MathNode.Root(null, MathNode.Text(token.value)) to (token.range.last + 1)
        }
        return MathNode.Text("√") to (start + 1)
    }

    /**
     * Cleans raw CAS artifacts before building 2D AST nodes:
     * - Folds `1/4 * (-3 + √17)` → `(-3 + √17)/4`
     * - Removes raw `*` (`2*(2-y)` → `2(2-y)`, `2*x` → `2x`, `x^2·(` → `x^2(`)
     */
    internal fun normalizeAnswerDisplay(raw: String): String {
        var s = raw
        if ("1/" in s && '*' in s) {
            s = NonlinearSystem.foldUnitFractions(s)
        }
        s = s
            .replace(Regex("""(\d)\s*\*\s*([A-Za-zπ√(])"""), "$1$2")
            .replace(Regex("""\*\s*\("""), "(")
            .replace(Regex("""\)\s*\*"""), ")")
            .replace(Regex("""·\s*\("""), "(")
            .replace(Regex("""·\s*(sin|cos|tan|cot|ln|log|arcsin|arccos|arctan)\b"""), "$1")
            .replace(Regex("""([A-Za-z0-9)])\s*\*\s*([A-Za-zπ√])"""), "$1$2")
        return s
    }

    /**
     * Parses superscripts (`x^2`, `e^(2x)`, `10^(-3)`, `(x+1)^2`) into real [MathNode.Power]
     * nodes so symbolic/calculus answers render in true 2D instead of raw `^` text.
     */
    private fun inlineMathNodes(segment: String): List<MathNode> {
        if ('^' !in segment) return listOf(MathNode.Text(segment))
        val out = mutableListOf<MathNode>()
        var i = 0
        var textStart = 0

        fun flushText(upTo: Int) {
            if (upTo > textStart) {
                out += MathNode.Text(segment.substring(textStart, upTo))
            }
        }

        while (i < segment.length) {
            if (segment[i] == '^' && i > textStart && i + 1 < segment.length) {
                // Find the base right before '^' (either `(...)` or a single atom: variable/digit run)
                val baseStart = findPowerBaseStart(segment, i, textStart)
                val expEnd = findPowerExpEnd(segment, i + 1)
                if (baseStart < i && expEnd > i + 1) {
                    flushText(baseStart)
                    val baseRaw = segment.substring(baseStart, i)
                    val expRaw = segment.substring(i + 1, expEnd)
                    val expClean = if (expRaw.startsWith("(") && expRaw.endsWith(")") && expRaw.length >= 2) {
                        expRaw.substring(1, expRaw.length - 1)
                    } else {
                        expRaw
                    }
                    val baseNode = if (baseRaw.startsWith("(") && baseRaw.endsWith(")") && baseRaw.length >= 2) {
                        MathNode.Parens(wrapInline(inlineMathNodes(baseRaw.substring(1, baseRaw.length - 1))))
                    } else {
                        MathNode.Text(baseRaw)
                    }
                    val expNode = wrapInline(valueNodes(expClean))
                    out += MathNode.Power(baseNode, expNode)
                    i = expEnd
                    textStart = expEnd
                    continue
                }
            }
            i++
        }
        flushText(segment.length)
        return out.ifEmpty { listOf(MathNode.Text(segment)) }
    }

    private fun wrapInline(nodes: List<MathNode>): MathNode =
        if (nodes.size == 1) nodes.first() else MathNode.Row(nodes)

    private fun findPowerBaseStart(s: String, caretIdx: Int, floor: Int): Int {
        val prev = caretIdx - 1
        if (prev < floor) return caretIdx
        if (s[prev] == ')') {
            var depth = 0
            for (k in prev downTo floor) {
                when (s[k]) {
                    ')' -> depth++
                    '(' -> {
                        depth--
                        if (depth == 0) return k
                    }
                }
            }
            return caretIdx
        }
        if (s[prev].isDigit()) {
            var k = prev
            while (k > floor && s[k - 1].isDigit()) k--
            return k
        }
        if (s[prev].isLetter() || s[prev] == 'π') {
            return prev
        }
        return caretIdx
    }

    private fun findPowerExpEnd(s: String, start: Int): Int {
        if (start >= s.length) return start
        if (s[start] == '(') {
            val close = matchingClose(s, start)
            if (close != null) return close + 1
        }
        var k = start
        if (s[k] == '-' || s[k] == '+') k++
        val mark = k
        while (k < s.length && (s[k].isLetterOrDigit() || s[k] == '.')) k++
        return if (k > mark) k else start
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
        if (value[index] == '√' && operandStart(value, index)) {
            val (_, next) = parseRoot(value, index)
            if (value.getOrNull(next) == '/') {
                val den = denominatorAt(value, next + 1) ?: return null
                return FractionSpan(index, den.end, value.substring(index, next), den.text)
            }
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
        if (value[start] == '√') {
            val (_, next) = parseRoot(value, start)
            if (next > start + 1) return DenSpan(next, value.substring(start, next))
        }
        val match = TOKEN.find(value, start) ?: return null
        if (match.range.first != start) return null
        return DenSpan(match.range.last + 1, match.value)
    }

    private fun displayOperand(raw: String): String = raw.replace("*", "")

    private fun fractionNodes(numerator: String, denominator: String): List<MathNode> {
        val trimmedNum = numerator.trim()
        // Only pull a leading `-` outside the fraction bar when the numerator is a single negative
        // term (like `-11/9` or `-π/2`), NOT a sum like `-3 + √17` whose numerator keeps its own sign!
        val singleNegTerm = trimmedNum.startsWith("-") &&
            !trimmedNum.drop(1).any { it == '+' || it == '-' }
        val numClean = displayOperand(if (singleNegTerm) trimmedNum.removePrefix("-").trim() else trimmedNum)
        val denClean = displayOperand(denominator.trim())
        val fraction = MathNode.Fraction(
            num = wrapInline(parseAnswer(numClean)),
            den = wrapInline(parseAnswer(denClean)),
        )
        // The sign belongs beside the bar, not on top of it.
        return if (singleNegTerm) listOf(MathNode.Text(MINUS), fraction) else listOf(fraction)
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
