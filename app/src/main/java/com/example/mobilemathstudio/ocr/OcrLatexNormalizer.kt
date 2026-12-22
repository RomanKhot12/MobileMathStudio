package com.example.mobilemathstudio.ocr

/**
 * Kotlin port of `latex_normalizer.py`: raw Pix2Text-MFR LaTeX → compact studio LaTeX.
 */
object OcrLatexNormalizer {
    private val OPERATOR_NAMES = listOf(
        "arcsin", "arccos", "arctan",
        "sin", "cos", "tan", "cot",
        "ln", "log", "lim", "det",
        "exp", "min", "max",
    )
    private val OPERATOR_SET = OPERATOR_NAMES.toSet()
    private val TEXT_COMMANDS = setOf("text", "mathrm", "textrm", "mbox", "textbf", "textit")
    private val OPERATORNAME_PATTERN = Regex(
        """\\(?:operatorname\*?|mathrm)\s*\{\s*([A-Za-z](?:\s*[A-Za-z])*)\s*\}""",
    )
    private val SUPER_PLUS = Regex("""\^\s*\{\s*~\s*\+\s*1\s*\}""")
    private val SUPER_TILDE = Regex("""\^\s*\{\s*~\s*\}""")
    private val SUPER_EMPTY = Regex("""\^\s*\{\s*\}""")
    private val TRAILING_CASES_BREAK = Regex("""\\\\\s*(\\end\s*\{\s*cases\s*\})""")
    private val OVERLINE_DOUBLE = Regex("""\\overline\{\{([^{}]+)\}\}""")
    private val DX = Regex("""(?<![A-Za-z\\])d\s*x(?![A-Za-z])""")
    private val MULTI_SPACE = Regex(""" {2,}""")
    private val TRAILING_COMMAND = Regex("""\\([A-Za-z]+)$""")

    fun normalize(raw: String?): String {
        if (raw == null) return ""
        var text = raw.trim()
        if (text.isEmpty()) return ""

        text = convertRoots(text)
        text = convertOperatorname(text)
        text = text.replace("\\cfrac", "\\frac")
        text = fixSuperscriptArtifacts(text)
        text = text.replace("\\,", "")
        text = dropTrailingCasesBreak(text)
        text = normalizeRuAliases(text)
        text = compactMathSpaces(text)
        text = fixSuperscriptArtifacts(text)
        text = unwrapCasesRows(text)
        text = collapseDoubleBraces(text)
        text = normalizeLeftRight(text)
        text = DX.replace(text, "dx")
        return text.trim()
    }

    private fun convertOperatorname(source: String): String {
        var text = source
        var previous: String? = null
        while (previous != text) {
            previous = text
            text = OPERATORNAME_PATTERN.replace(text) { match ->
                val name = match.groupValues[1].replace(Regex("\\s+"), "").lowercase()
                if (name in OPERATOR_SET) "\\$name" else match.value
            }
        }
        return text
    }

    private fun convertRoots(text: String): String {
        val out = StringBuilder()
        var i = 0
        val n = text.length
        while (i < n) {
            if (isCommandAt(text, i, "root")) {
                val (converted, next) = parseRoot(text, i)
                if (converted != null) {
                    out.append(converted)
                    i = next
                    continue
                }
            }
            out.append(text[i])
            i++
        }
        return out.toString()
    }

    private fun parseRoot(text: String, start: Int): Pair<String?, Int> {
        var i = start + "\\root".length
        i = skipSpaces(text, i)
        if (i >= text.length) return null to start

        val index: String
        if (text[i] == '{') {
            val (body, next) = readBraced(text, i)
            if (body == null) return null to start
            index = body
            i = next
        } else {
            val ofPos = text.indexOf("\\of", i)
            if (ofPos < 0) return null to start
            index = text.substring(i, ofPos).trim()
            i = ofPos
            if (index.isEmpty()) return null to start
        }

        i = skipSpaces(text, i)
        if (!isCommandAt(text, i, "of")) return null to start
        i += "\\of".length
        i = skipSpaces(text, i)
        if (i >= text.length || text[i] != '{') return null to start
        val (body, next) = readBraced(text, i)
        if (body == null) return null to start

        val convertedIndex = convertRoots(index)
        val convertedBody = convertRoots(body)
        return "\\sqrt[$convertedIndex]{$convertedBody}" to next
    }

    private fun fixSuperscriptArtifacts(text: String): String {
        var out = SUPER_PLUS.replace(text, "+1")
        out = SUPER_TILDE.replace(out, "")
        out = SUPER_EMPTY.replace(out, "")
        return out
    }

    private fun dropTrailingCasesBreak(text: String): String =
        TRAILING_CASES_BREAK.replace(text, "$1")

    private fun normalizeLeftRight(text: String): String {
        return text
            .replace("\\left(", "(")
            .replace("\\right)", ")")
            .replace("\\left[", "[")
            .replace("\\right]", "]")
            .replace("\\left|", "|")
            .replace("\\right|", "|")
    }

    private fun collapseDoubleBraces(source: String): String {
        var text = source
        var previous: String? = null
        while (previous != text) {
            previous = text
            text = OVERLINE_DOUBLE.replace(text, "\\\\overline{$1}")
        }
        return text
    }

    private fun normalizeRuAliases(source: String): String {
        var text = source
        val aliases = listOf(
            "arctg" to "\\arctan",
            "arcctg" to "\\operatorname{arccot}",
            "tg" to "\\tan",
            "ctg" to "\\cot",
            "lg" to "\\log_{10}",
            "sh" to "\\sinh",
            "ch" to "\\cosh",
            "th" to "\\tanh",
        )
        for ((alias, replacement) in aliases) {
            val spaced = alias.toCharArray().joinToString("""\s*""")
            text = Regex("""\\(?:operatorname\*?|mathrm|mathsf)\s*\{\s*$spaced\s*\}""").replace(text) { replacement }
            text = Regex("""\\$alias(?![A-Za-z])""").replace(text) { replacement }
            text = Regex("""(?<![A-Za-z\\])$alias(?![A-Za-z])""").replace(text) { replacement }
        }
        return text
    }

    private fun unwrapCasesRows(source: String): String {
        var text = source
        val begin = "\\begin{cases}"
        val end = "\\end{cases}"
        var start = 0
        while (true) {
            val beginAt = text.indexOf(begin, start)
            if (beginAt < 0) return text
            val bodyAt = beginAt + begin.length
            val endAt = text.indexOf(end, bodyAt)
            if (endAt < 0) return text
            val rows = splitTopLevel(text.substring(bodyAt, endAt), "\\\\")
            val unwrapped = rows.joinToString("\\\\") { unwrapOuterBraces(it) }
            text = text.substring(0, bodyAt) + unwrapped + text.substring(endAt)
            start = bodyAt + unwrapped.length + end.length
        }
    }

    private fun unwrapOuterBraces(row: String): String {
        val stripped = row.trim()
        if (!stripped.startsWith("{")) return stripped
        val (inner, next) = readBraced(stripped, 0)
        if (inner == null || next != stripped.length) return stripped
        return inner
    }

    private fun splitTopLevel(text: String, separator: String): List<String> {
        val rows = ArrayList<String>()
        var depth = 0
        var i = 0
        var last = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\') {
                if (depth == 0 && text.startsWith(separator, i)) {
                    rows += text.substring(last, i)
                    i += separator.length
                    last = i
                    continue
                }
                i += if (i + 1 < text.length) 2 else 1
                continue
            }
            if (ch == '{') depth++
            else if (ch == '}') depth = maxOf(0, depth - 1)
            i++
        }
        rows += text.substring(last)
        return rows
    }

    private fun compactMathSpaces(text: String): String {
        val out = ArrayList<String>()
        var i = 0
        val n = text.length
        var textDepth = 0
        val groupStack = ArrayList<Boolean>()

        while (i < n) {
            val ch = text[i]
            if (ch == '\\') {
                val (cmd, next) = readCommand(text, i)
                out += cmd
                i = next
                continue
            }
            if (ch == '{') {
                val isText = groupIsText(out)
                groupStack += isText
                if (isText) textDepth++
                out += "{"
                i++
                continue
            }
            if (ch == '}') {
                if (groupStack.isNotEmpty()) {
                    val isText = groupStack.removeAt(groupStack.lastIndex)
                    if (isText && textDepth > 0) textDepth--
                }
                out += "}"
                i++
                continue
            }
            if (ch.isWhitespace()) {
                var j = i
                while (j < n && text[j].isWhitespace()) j++
                when {
                    textDepth > 0 -> out += " "
                    needsSpaceAfterCommand(out, text, j) -> out += " "
                }
                i = j
                continue
            }
            out += ch.toString()
            i++
        }
        return MULTI_SPACE.replace(out.joinToString(""), " ")
    }

    private fun needsSpaceAfterCommand(out: List<String>, text: String, nextIndex: Int): Boolean {
        if (out.isEmpty() || nextIndex >= text.length) return false
        val prev = out.last()
        val next = text[nextIndex]
        return prev.startsWith("\\") && prev.length > 1 && prev.drop(1).all { it.isAsciiLetter() } && next.isAsciiLetter()
    }

    private fun groupIsText(out: List<String>): Boolean {
        val prefix = out.joinToString("").trimEnd()
        val match = TRAILING_COMMAND.find(prefix) ?: return false
        return match.groupValues[1] in TEXT_COMMANDS
    }

    private fun readCommand(text: String, start: Int): Pair<String, Int> {
        var i = start + 1
        if (i < text.length && text[i].isAsciiLetter()) {
            while (i < text.length && text[i].isAsciiLetter()) i++
            return text.substring(start, i) to i
        }
        if (i < text.length) return text.substring(start, i + 1) to (i + 1)
        return "\\" to i
    }

    private fun isCommandAt(text: String, index: Int, name: String): Boolean {
        val cmd = "\\$name"
        if (!text.startsWith(cmd, index)) return false
        val end = index + cmd.length
        return end >= text.length || !text[end].isAsciiLetter()
    }

    private fun skipSpaces(text: String, index: Int): Int {
        var i = index
        while (i < text.length && text[i].isWhitespace()) i++
        return i
    }

    private fun readBraced(text: String, start: Int): Pair<String?, Int> {
        if (start >= text.length || text[start] != '{') return null to start
        var depth = 0
        var i = start
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\') {
                i += if (i + 1 < text.length) 2 else 1
                continue
            }
            if (ch == '{') depth++
            else if (ch == '}') {
                depth--
                if (depth == 0) return text.substring(start + 1, i) to (i + 1)
            }
            i++
        }
        return null to start
    }

    private fun Char.isAsciiLetter(): Boolean = this in 'A'..'Z' || this in 'a'..'z'
}
