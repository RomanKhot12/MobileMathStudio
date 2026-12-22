package com.example.mobilemathstudio.math

/** Plain text and LaTeX for the copy buttons beside an answer. */
object AnswerCopy {
    fun plain(result: String): String {
        val lines = result.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size > 1 && lines.all { '=' in it }) return lines.joinToString(", ")
        return lines.joinToString("\n")
    }

    fun latex(result: String): String {
        val presentation = AnswerMath.present(result)
        return presentation.blocks.joinToString(" \\\\ ") { block ->
            block.lines.joinToString(" \\\\ ") { line ->
                LatexCodec.toLatex(AnswerMath.lineDocument(line, mixed = false).root)
            }
        }
    }
}
