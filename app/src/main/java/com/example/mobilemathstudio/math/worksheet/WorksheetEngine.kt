package com.example.mobilemathstudio.math.worksheet

import com.example.mobilemathstudio.math.MathEngine
import com.example.mobilemathstudio.math.SolveOutcome
import com.example.mobilemathstudio.settings.NumberDomain

/**
 * Worksheet evaluator for Experimental MathCAD mode.
 *
 * - Supports local definitions `a := 5`, `f(x) := x^2 + a` (scoped to cells below).
 * - Supports global definitions `g ≡ 9.8`, `h(x) ≡ 2x` (visible everywhere on the sheet,
 *   regardless of vertical position above or below).
 * - Supports on-demand single-cell evaluation ([evaluateCell]) so pressing Submit solves
 *   strictly the focused block using existing definitions without re-solving other blocks.
 */
object WorksheetEngine {

    data class CellInput(
        val id: String,
        val x: Float,
        val y: Float,
        val text: String,
        val isSystem: Boolean = false,
        val equations: List<String> = emptyList(),
        /** Already computed exact result of this cell, reused as cached context for definitions. */
        val cachedExact: String? = null,
    )

    sealed interface DefinitionScope {
        data object Global : DefinitionScope
        data class Group(val index: Int) : DefinitionScope
        data object Local : DefinitionScope
    }

    data class Definition(
        val cellId: String,
        val name: String,
        val params: List<String>,
        val rawBody: String,
        val exactDisplay: String,
        val isGlobal: Boolean = false,
        val scope: DefinitionScope = if (isGlobal) DefinitionScope.Global else DefinitionScope.Local,
        /** True when another definition of the same name appears later in the same scope. */
        val isOverridden: Boolean = false,
    )

    data class EvalResult(
        val outcomes: Map<String, SolveOutcome>,
        /** Resolved expressions per cell id so linked graphs stay live when variables change. */
        val resolvedGraphExprs: Map<String, List<String>>,
        val definitions: List<Definition>,
    )

    data class SingleCellResult(
        val outcome: SolveOutcome,
        val resolvedGraphExprs: List<String>?,
        val definitions: List<Definition>,
    )

    private val VAR_ASSIGN = Regex("""^\s*([A-Za-z][A-Za-z0-9_]*)\s*(:=|≡)\s*(.+)$""")
    private val FN_ASSIGN = Regex(
        """^\s*([A-Za-z][A-Za-z0-9_]*)\s*\(\s*([A-Za-z][A-Za-z0-9_]*(?:\s*,\s*[A-Za-z][A-Za-z0-9_]*)*)\s*\)\s*(:=|≡)\s*(.+)$""",
    )
    private val RESERVED = setOf(
        "sin", "cos", "tan", "cot", "asin", "acos", "atan",
        "arcsin", "arccos", "arctan", "ln", "log", "sqrt", "abs",
        "exp", "lim", "sum", "det", "transpose", "inv", "trace", "norm", "cross",
        "pi", "e", "i",
    )

    internal data class FnDef(val params: List<String>, val body: String)

    /**
     * Evaluates strictly [targetId] using:
     * 1) All global `≡` definitions anywhere on the sheet (above OR below), and
     * 2) All local `:=` definitions above [targetId] (reusing already computed values when available).
     * Never re-solves unrelated formula/equation cells on the canvas.
     */
    fun evaluateCell(
        targetId: String,
        cells: List<CellInput>,
        domain: NumberDomain = NumberDomain.Real,
        wires: List<CellWire> = emptyList(),
    ): SingleCellResult? {
        val ordered = sortTopToBottom(cells)
        val targetIndex = ordered.indexOfFirst { it.id == targetId }
        if (targetIndex < 0) return null
        val target = ordered[targetIndex]

        val variables = linkedMapOf<String, String>()
        val functions = linkedMapOf<String, FnDef>()
        val definitions = mutableListOf<Definition>()

        // Pass 1: collect all global `≡` definitions from anywhere on the sheet (excluding target itself).
        for (cell in ordered) {
            if (cell.id == targetId || cell.isSystem) continue
            collectDefinition(
                cell = cell,
                onlyGlobal = true,
                variables = variables,
                functions = functions,
                definitions = definitions,
                domain = domain,
                useCache = true,
            )
        }

        val group = WorksheetWiring.groupMembersOf(targetId, wires)
        val allWired = WorksheetWiring.allWiredCellIds(wires)
        if (group.size > 1) {
            // Node-wired group scope:
            // 1) Collect all `:=` definitions inside the connected group (ordered top-to-bottom),
            //    completely isolated from unrelated blocks on the sheet.
            for (cell in ordered) {
                if (cell.id == targetId || cell.isSystem || cell.id !in group) continue
                collectDefinition(
                    cell = cell,
                    onlyGlobal = false,
                    variables = variables,
                    functions = functions,
                    definitions = definitions,
                    domain = domain,
                    useCache = true,
                )
            }
            // 2) Also collect plain equations (`=`) inside the same connected group and solve
            //    them jointly (together with any `:=` bindings) so wired blocks like
            //    `x = 5 ── y = 7 ── x + y`, `x = y ── y = 5 ── y`, and `x = y ── x := 5 ── x + y`
            //    resolve cleanly without re-evaluating other blocks on the sheet.
            val groupEquations = mutableListOf<String>()
            for (cell in ordered) {
                if (cell.id == targetId || cell.id !in group) continue
                if (cell.isSystem) {
                    cell.equations.map { it.trim() }
                        .filter { eq -> '=' in eq && !hasInequalityOp(eq) }
                        .forEach { groupEquations += it.replace(":=", "=").replace("≡", "=") }
                } else {
                    val raw = cell.text.trim()
                    if (raw.isNotEmpty() &&
                        FN_ASSIGN.matchEntire(raw) == null &&
                        VAR_ASSIGN.matchEntire(raw) == null &&
                        '=' in raw &&
                        !hasInequalityOp(raw)
                    ) {
                        groupEquations += raw
                    }
                }
            }
            if (groupEquations.isNotEmpty()) {
                solveGroupEquationsIntoVariables(groupEquations, variables, functions, domain)
            }
        } else {
            // Unwired cell: layer un-wired local `:=` definitions strictly above targetId
            // (wired groups do not pollute unwired blocks).
            for (idx in 0 until targetIndex) {
                val cell = ordered[idx]
                if (cell.isSystem || cell.id in allWired) continue
                collectDefinition(
                    cell = cell,
                    onlyGlobal = false,
                    variables = variables,
                    functions = functions,
                    definitions = definitions,
                    domain = domain,
                    useCache = true,
                )
            }
        }

        // Pass 3: evaluate ONLY the target block itself.
        val (outcome, graphExprs) = evalTarget(target, variables, functions, definitions, domain)

        // Also keep definitions below target visible in the Vars list (read-only snapshot) without solving them.
        for (idx in (targetIndex + 1) until ordered.size) {
            val cell = ordered[idx]
            if (cell.isSystem) continue
            val raw = cell.text.trim()
            if (raw.isEmpty()) continue
            val fn = FN_ASSIGN.matchEntire(raw)
            if (fn != null && fn.groupValues[3] == ":=") {
                val name = fn.groupValues[1]
                val params = fn.groupValues[2].split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val body = fn.groupValues[4].trim()
                val display = cell.cachedExact ?: "$name(${params.joinToString(", ")}) = $body"
                definitions += Definition(cell.id, name, params, body, display, isGlobal = false)
            } else {
                val v = VAR_ASSIGN.matchEntire(raw)
                if (v != null && v.groupValues[2] == ":=") {
                    val name = v.groupValues[1]
                    val rhs = v.groupValues[3].trim()
                    val display = "$name = ${cell.cachedExact ?: rhs}"
                    definitions += Definition(cell.id, name, emptyList(), rhs, display, isGlobal = false)
                }
            }
        }

        return SingleCellResult(
            outcome = outcome,
            resolvedGraphExprs = graphExprs,
            definitions = definitions.distinctBy { it.cellId },
        )
    }

    /** Full-sheet pass (used by tests & batch checks), supporting both `≡` (global) and `:=` (local). */
    fun evaluateSheet(
        cells: List<CellInput>,
        domain: NumberDomain = NumberDomain.Real,
    ): EvalResult {
        val ordered = sortTopToBottom(cells)
        val variables = linkedMapOf<String, String>()
        val functions = linkedMapOf<String, FnDef>()
        val outcomes = linkedMapOf<String, SolveOutcome>()
        val resolvedGraph = linkedMapOf<String, List<String>>()
        val definitions = mutableListOf<Definition>()

        // Pass 1: evaluate all global `≡` definitions first so cells above them can reference them.
        for (cell in ordered) {
            if (cell.isSystem) continue
            val raw = cell.text.trim()
            val isGlobalDef = (FN_ASSIGN.matchEntire(raw)?.groupValues?.get(3) == "≡") ||
                (VAR_ASSIGN.matchEntire(raw)?.groupValues?.get(2) == "≡")
            if (!isGlobalDef) continue
            val (outcome, graphExprs) = evalTarget(cell, variables, functions, definitions, domain)
            outcomes[cell.id] = outcome
            if (graphExprs != null) resolvedGraph[cell.id] = graphExprs
        }

        // Pass 2: walk top-to-bottom for local `:=` definitions and all remaining expressions/systems.
        for (cell in ordered) {
            if (cell.id in outcomes) continue
            if (cell.isSystem) {
                val filled = cell.equations.map { it.trim() }.filter { it.isNotEmpty() }
                if (filled.size < 2) continue
                val substituted = filled.map { expand(it, variables, functions) }
                resolvedGraph[cell.id] = substituted
                outcomes[cell.id] = MathEngine.solveSystem(substituted, domain)
                continue
            }
            val raw = cell.text.trim()
            if (raw.isEmpty()) continue
            val (outcome, graphExprs) = evalTarget(cell, variables, functions, definitions, domain)
            outcomes[cell.id] = outcome
            if (graphExprs != null) resolvedGraph[cell.id] = graphExprs
        }

        return EvalResult(
            outcomes = outcomes,
            resolvedGraphExprs = resolvedGraph,
            definitions = definitions.distinctBy { it.cellId },
        )
    }

    private fun sortTopToBottom(cells: List<CellInput>): List<CellInput> =
        cells.sortedWith(
            compareBy<CellInput> { kotlin.math.round(it.y / 18f).toInt() }.thenBy { it.x },
        )

    private fun collectDefinition(
        cell: CellInput,
        onlyGlobal: Boolean,
        variables: MutableMap<String, String>,
        functions: MutableMap<String, FnDef>,
        definitions: MutableList<Definition>,
        domain: NumberDomain,
        useCache: Boolean,
    ) {
        val raw = cell.text.trim()
        if (raw.isEmpty()) return

        val fnMatch = FN_ASSIGN.matchEntire(raw)
        if (fnMatch != null) {
            val isGlobal = fnMatch.groupValues[3] == "≡"
            if (isGlobal != onlyGlobal) return
            val name = fnMatch.groupValues[1]
            val params = fnMatch.groupValues[2].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val rhsRaw = fnMatch.groupValues[4].trim()
            val capturedVars = variables.filterKeys { it !in params }
            val resolvedBody = expand(rhsRaw, capturedVars, functions)
            functions[name] = FnDef(params, resolvedBody)
            val op = if (isGlobal) "≡" else "="
            val sig = "$name(${params.joinToString(", ")}) $op $resolvedBody"
            definitions += Definition(cell.id, name, params, rhsRaw, sig, isGlobal = isGlobal)
            return
        }

        val varMatch = VAR_ASSIGN.matchEntire(raw)
        if (varMatch != null) {
            val isGlobal = varMatch.groupValues[2] == "≡"
            if (isGlobal != onlyGlobal) return
            val name = varMatch.groupValues[1]
            if (name.lowercase() in RESERVED) return
            val rhsRaw = varMatch.groupValues[3].trim()
            val cacheValid = useCache &&
                !cell.cachedExact.isNullOrBlank() &&
                (domain == NumberDomain.Complex || com.example.mobilemathstudio.math.DomainContract.isStrictlyRealText(cell.cachedExact))
            val stored = if (cacheValid) {
                cell.cachedExact!!
            } else {
                val substituted = expand(rhsRaw, variables, functions)
                when (val outcome = evaluateSingle(substituted, domain)) {
                    is SolveOutcome.Value -> outcome.exact
                    else -> substituted
                }
            }
            variables[name] = stored
            val op = if (isGlobal) "≡" else "="
            definitions += Definition(cell.id, name, emptyList(), rhsRaw, "$name $op $stored", isGlobal = isGlobal)
        }
    }

    private fun evalTarget(
        cell: CellInput,
        variables: MutableMap<String, String>,
        functions: MutableMap<String, FnDef>,
        definitions: MutableList<Definition>,
        domain: NumberDomain,
    ): Pair<SolveOutcome, List<String>?> {
        if (cell.isSystem) {
            val filled = cell.equations.map { it.trim() }.filter { it.isNotEmpty() }
            if (filled.size < 2) {
                return SolveOutcome.Error("System needs at least 2 equations", 0, 0) to null
            }
            val substituted = filled.map { expand(it, variables, functions) }
            return MathEngine.solveSystem(substituted, domain) to substituted
        }

        val raw = cell.text.trim()
        if (raw.isEmpty()) return SolveOutcome.Error("Empty expression", 0, 0) to null

        val fnMatch = FN_ASSIGN.matchEntire(raw)
        if (fnMatch != null) {
            val name = fnMatch.groupValues[1]
            val params = fnMatch.groupValues[2].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val isGlobal = fnMatch.groupValues[3] == "≡"
            val rhsRaw = fnMatch.groupValues[4].trim()
            val capturedVars = variables.filterKeys { it !in params }
            val resolvedBody = expand(rhsRaw, capturedVars, functions)
            functions[name] = FnDef(params, resolvedBody)
            val op = if (isGlobal) "≡" else "="
            val sig = "$name(${params.joinToString(", ")}) $op $resolvedBody"
            val graphExpr = if (params.size == 1 && params.single() == "x") listOf("y = $resolvedBody") else null
            definitions += Definition(cell.id, name, params, rhsRaw, sig, isGlobal = isGlobal)
            return SolveOutcome.Value(exact = sig, decimal = null, latex = sig) to graphExpr
        }

        val varMatch = VAR_ASSIGN.matchEntire(raw)
        if (varMatch != null) {
            val name = varMatch.groupValues[1]
            if (name.lowercase() in RESERVED) {
                return SolveOutcome.Error("Cannot redefine '$name'", 0, name.length) to null
            }
            val isGlobal = varMatch.groupValues[2] == "≡"
            val rhsRaw = varMatch.groupValues[3].trim()
            val substituted = expand(rhsRaw, variables, functions)
            val outcome = evaluateSingle(substituted, domain)
            val stored = when (outcome) {
                is SolveOutcome.Value -> outcome.exact
                else -> substituted
            }
            variables[name] = stored
            val op = if (isGlobal) "≡" else "="
            definitions += Definition(cell.id, name, emptyList(), rhsRaw, "$name $op $stored", isGlobal = isGlobal)
            return outcome to null
        }

        val substituted = expand(raw, variables, functions)
        return evaluateSingle(substituted, domain) to listOf(substituted)
    }

    /** Evaluates one substituted expression using Units -> Matrix -> CAS (Real or Complex). */
    fun evaluateSingle(expr: String, domain: NumberDomain): SolveOutcome {
        UnitEngine.evaluate(expr)?.let { return it }
        MatrixEngine.evaluate(expr)?.let { return it }
        return if (domain == NumberDomain.Complex) {
            MathEngine.solveComplex(expr)
        } else {
            MathEngine.solve(expr)
        }
    }

    /** Public variable-only substitution helper reused by `MathEngine.solveSystem` query rows. */
    internal fun expandVariables(expr: String, variables: Map<String, String>): String =
        expand(expr, variables, emptyMap())

    private fun hasInequalityOp(raw: String): Boolean =
        '<' in raw || '>' in raw || '≤' in raw || '≥' in raw

    /**
     * Solves plain `=` equations belonging to the same Node-Wiring connected group and
     * merges any uniquely determined variable values into [variables]:
     * 1) Iterative single-equation propagation (`x = 5`, then `x = y` → `5 = y` → `y = 5`).
     * 2) Joint `MathEngine.solveSystem` on any remaining coupled multi-variable equations
     *    (e.g. `x + y = 10` and `x - y = 2` → `x = 6, y = 4`).
     */
    private fun solveGroupEquationsIntoVariables(
        groupEquations: List<String>,
        variables: MutableMap<String, String>,
        functions: Map<String, FnDef>,
        domain: NumberDomain,
    ) {
        val remaining = groupEquations.toMutableList()

        // Step 1: iterative propagation of 1-unknown equations.
        var progressed = true
        var guard = 0
        while (progressed && remaining.isNotEmpty() && guard < remaining.size + 4) {
            progressed = false
            guard++
            val iter = remaining.iterator()
            while (iter.hasNext()) {
                val eq = iter.next()
                val sub = expand(eq, variables, functions)
                val unknowns = MathEngine.collectUnknowns(sub)
                if (unknowns.isEmpty()) {
                    iter.remove()
                    continue
                }
                if (unknowns.size == 1) {
                    val v = unknowns.single()
                    val res = evaluateSingle(sub, domain)
                    if (res is SolveOutcome.Solutions && res.exactLines.size == 1) {
                        val line = res.exactLines.single()
                        val eqIdx = line.indexOf('=')
                        if (eqIdx > 0) {
                            val name = line.take(eqIdx).trim()
                            val rhs = line.substring(eqIdx + 1).trim()
                            if (name == v && rhs.isNotEmpty() && name !in variables) {
                                variables[name] = rhs
                                iter.remove()
                                progressed = true
                            }
                        }
                    }
                }
            }
        }

        // Step 2: solve any remaining coupled equations jointly as a mini-system.
        if (remaining.size >= 2) {
            val expanded = remaining
                .map { expand(it, variables, functions) }
                .filter { '=' in it && MathEngine.collectUnknowns(it).isNotEmpty() }
            if (expanded.size >= 2) {
                val sysOutcome = MathEngine.solveSystem(expanded, domain)
                if (sysOutcome is SolveOutcome.Solutions && sysOutcome.exactLines.none { it.isBlank() }) {
                    val parsed = linkedMapOf<String, String>()
                    var unique = true
                    for (line in sysOutcome.exactLines) {
                        val eqIdx = line.indexOf('=')
                        if (eqIdx <= 0) {
                            unique = false
                            break
                        }
                        val name = line.take(eqIdx).trim()
                        val rhs = line.substring(eqIdx + 1).trim()
                        if (name.isEmpty() || rhs.isEmpty() || name in parsed) {
                            unique = false
                            break
                        }
                        parsed[name] = rhs
                    }
                    if (unique) {
                        for ((k, v) in parsed) {
                            if (k !in variables) variables[k] = v
                        }
                    }
                }
            }
        }
    }

    /** Substitutes active sheet functions and variables into [expr] with bounded recursion. */
    internal fun expand(
        expr: String,
        variables: Map<String, String>,
        functions: Map<String, FnDef>,
        depth: Int = 0,
    ): String {
        if (depth >= 8 || (variables.isEmpty() && functions.isEmpty())) return expr
        var current = expr
        if (functions.isNotEmpty()) {
            current = substituteFunctions(current, functions, variables, depth)
        }
        if (variables.isNotEmpty()) {
            current = substituteVariables(current, variables)
        }
        return if (current == expr) current else expand(current, variables, functions, depth + 1)
    }

    private fun substituteFunctions(
        input: String,
        functions: Map<String, FnDef>,
        variables: Map<String, String>,
        depth: Int,
    ): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            if (input[i].isLetter()) {
                val start = i
                while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) i++
                val name = input.substring(start, i)
                val def = functions[name]
                if (def != null && i < input.length && input[i] == '(') {
                    val close = matchingParen(input, i)
                    if (close != null) {
                        val rawArgs = splitArgs(input.substring(i + 1, close))
                        if (rawArgs.size == def.params.size) {
                            val argMap = def.params.zip(rawArgs.map { arg ->
                                expand(arg.trim(), variables, functions, depth + 1)
                            }).toMap()
                            val expanded = substituteVariables(def.body, argMap)
                            sb.append('(').append(expanded).append(')')
                            i = close + 1
                            continue
                        }
                    }
                }
                sb.append(name)
            } else {
                sb.append(input[i])
                i++
            }
        }
        return sb.toString()
    }

    private fun substituteVariables(input: String, variables: Map<String, String>): String {
        if (variables.isEmpty()) return input
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c.isLetter()) {
                val start = i
                while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) i++
                val token = input.substring(start, i)
                val replacement = variables[token]
                val followedByCall = i < input.length && input[i] == '('
                if (replacement != null && !followedByCall) {
                    val precededByFactor = start > 0 && (input[start - 1].isDigit() || input[start - 1] == ')')
                    if (precededByFactor) sb.append('*')
                    val needsParens = !replacement.startsWith("[") && replacement.any { it in "+-*/^ " }
                    if (needsParens) sb.append('(').append(replacement).append(')')
                    else sb.append(replacement)
                    val followedByFactor = i < input.length && (input[i].isLetterOrDigit() || input[i] == '(')
                    if (followedByFactor) sb.append('*')
                } else {
                    sb.append(token)
                }
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    private fun matchingParen(s: String, open: Int): Int? {
        var depth = 0
        for (i in open until s.length) {
            when (s[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    /**
     * Fast pure-Kotlin scan of every variable/function definition on the sheet
     * (global `≡`, wired Node-Wiring group `:=`, and standalone local `:=`),
     * so the MathCAD `Vars (N)` badge and sheet-definitions dialog are always accurate
     * even before/after editing or across multiple parallel wired groups.
     */
    fun collectSheetDefinitions(
        cells: List<CellInput>,
        wires: List<CellWire> = emptyList(),
    ): List<Definition> {
        val ordered = sortTopToBottom(cells)
        val groups = WorksheetWiring.connectedGroups(wires)
        val out = mutableListOf<Definition>()

        for (cell in ordered) {
            if (cell.isSystem) continue
            val text = cell.text.trim()
            if (text.isEmpty() || (":=" !in text && "≡" !in text)) continue

            val groupIdx = groups.indexOfFirst { cell.id in it }
            fun scopeFor(isGlobal: Boolean): DefinitionScope = when {
                isGlobal -> DefinitionScope.Global
                groupIdx >= 0 -> DefinitionScope.Group(groupIdx + 1)
                else -> DefinitionScope.Local
            }

            FN_ASSIGN.matchEntire(text)?.let { m ->
                val name = m.groupValues[1]
                if (name.lowercase() !in RESERVED) {
                    val params = m.groupValues[2].split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    val op = m.groupValues[3]
                    val isGlobal = op == "≡"
                    val body = m.groupValues[4].trim()
                    if (body.isNotEmpty()) {
                        out += Definition(
                            cellId = cell.id,
                            name = name,
                            params = params,
                            rawBody = body,
                            exactDisplay = "$name(${params.joinToString(", ")}) $op $body",
                            isGlobal = isGlobal,
                            scope = scopeFor(isGlobal),
                        )
                    }
                }
                continue
            }

            VAR_ASSIGN.matchEntire(text)?.let { m ->
                val name = m.groupValues[1]
                if (name.lowercase() !in RESERVED) {
                    val op = m.groupValues[2]
                    val isGlobal = op == "≡"
                    val body = m.groupValues[3].trim()
                    if (body.isNotEmpty()) {
                        val shown = cell.cachedExact?.takeIf { it.isNotBlank() }?.let { cached ->
                            if ('=' in cached || '≡' in cached) cached.substringAfter('=').substringAfter('≡').trim()
                            else cached
                        } ?: body
                        out += Definition(
                            cellId = cell.id,
                            name = name,
                            params = emptyList(),
                            rawBody = body,
                            exactDisplay = "$name $op $shown",
                            isGlobal = isGlobal,
                            scope = scopeFor(isGlobal),
                        )
                    }
                }
            }
        }
        // Flag duplicate definitions in the same scope: the bottom-most definition wins,
        // and earlier entries with the same (name, scope) are marked `isOverridden = true`.
        val lastIndexByKey = HashMap<Pair<String, DefinitionScope>, Int>()
        out.forEachIndexed { idx, def ->
            lastIndexByKey[def.name to def.scope] = idx
        }
        return out.mapIndexed { idx, def ->
            val lastIdx = lastIndexByKey[def.name to def.scope] ?: idx
            if (idx < lastIdx) def.copy(isOverridden = true) else def
        }
    }

    private fun splitArgs(s: String): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        var bracket = 0
        var start = 0
        for (i in s.indices) {
            when (s[i]) {
                '(' -> depth++
                ')' -> depth--
                '[' -> bracket++
                ']' -> bracket--
                ',' -> if (depth == 0 && bracket == 0) {
                    out += s.substring(start, i)
                    start = i + 1
                }
            }
        }
        out += s.substring(start)
        return out
    }
}
