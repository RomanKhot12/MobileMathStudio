package com.example.mobilemathstudio.math

/** Splits `±` into a `+` branch and a `−` branch and unions the solved lines. */
object PlusMinus {
    fun expand(raw: String): List<String> {
        val source = raw.replace("\\pm", "±")
        val at = source.indexOf('±')
        if (at < 0) return listOf(source)
        val prefix = source.substring(0, at)
        val suffix = source.substring(at + 1)
        return expand("$prefix+$suffix") + expand("$prefix-$suffix")
    }

    fun merge(outcomes: List<SolveOutcome>): SolveOutcome {
        val lines = mutableListOf<String>()
        val decimals = mutableListOf<String>()
        var sawDecimal = false
        for (outcome in outcomes) {
            when (outcome) {
                is SolveOutcome.Solutions -> {
                    outcome.exactLines.filter { it.isNotBlank() }.forEach { lines += it }
                    val dec = outcome.decimalLines
                    if (dec != null) {
                        sawDecimal = true
                        decimals += dec.filter { it.isNotBlank() }
                    } else {
                        decimals += outcome.exactLines.filter { it.isNotBlank() }
                    }
                }
                is SolveOutcome.Value -> {
                    lines += outcome.exact
                    decimals += outcome.decimal ?: outcome.exact
                    if (outcome.decimal != null && outcome.decimal != outcome.exact) sawDecimal = true
                }
                else -> Unit
            }
        }
        val unique = lines.distinct()
        if (unique.isEmpty()) return outcomes.firstOrNull() ?: SolveOutcome.Info(SolveMessages.NO_SOLUTIONS)
        return SolveOutcome.Solutions(
            exactLines = unique,
            decimalLines = if (sawDecimal) decimals.distinct() else unique,
        )
    }
}
