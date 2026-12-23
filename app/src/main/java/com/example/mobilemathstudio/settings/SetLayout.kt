package com.example.mobilemathstudio.settings

/** How unions and intersections of solution sets are printed. */
enum class SetLayout {
    /** `{ ... }` then `∪` on its own centered line, then the next set. */
    Multiline,
    /** `{ ... } ∪ { ... }` on one line. */
    Inline,
}

/** Reformats top-level `∪` / `∩` without changing the stored solver text. */
fun formatSets(text: String, layout: SetLayout): String {
    return text.lines().joinToString("\n") { line -> formatSetLine(line, layout) }
}

private fun formatSetLine(line: String, layout: SetLayout): String {
    val parts = splitTopLevelSets(line) ?: return line
    if (parts.chunks.size < 2) return line
    return when (layout) {
        SetLayout.Inline -> parts.chunks.joinToString(" ${parts.operator} ")
        SetLayout.Multiline -> parts.chunks.joinToString("\n${parts.operator}\n")
    }
}

private data class SetSplit(val chunks: List<String>, val operator: String)

private fun splitTopLevelSets(line: String): SetSplit? {
    val operator = when {
        "∪" in line -> "∪"
        "∩" in line -> "∩"
        else -> return null
    }
    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    var depth = 0
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        when (ch) {
            '(', '{', '[' -> depth++
            ')', '}', ']' -> depth = (depth - 1).coerceAtLeast(0)
        }
        if (depth == 0 && line.startsWith(operator, i)) {
            chunks += current.toString().trim()
            current.clear()
            i += operator.length
            continue
        }
        current.append(ch)
        i++
    }
    chunks += current.toString().trim()
    if (chunks.any { it.isEmpty() }) return null
    return SetSplit(chunks, operator)
}
