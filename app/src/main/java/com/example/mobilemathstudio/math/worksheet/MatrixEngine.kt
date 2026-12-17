package com.example.mobilemathstudio.math.worksheet

import com.example.mobilemathstudio.math.CasSolver
import com.example.mobilemathstudio.math.MathEngine
import com.example.mobilemathstudio.math.SolveOutcome
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight vector and matrix calculator for experimental MathCAD mode.
 * Supports `[1, 2, 3]`, `[[1, 2], [3, 4]]`, `+`, `-`, `*` (scalar, dot, matrix product),
 * and `det(...)`, `transpose(...)`, `inv(...)`, `trace(...)`, `norm(...)`, `cross(...)`.
 */
object MatrixEngine {

    private sealed class Value {
        data class Scalar(val v: Double) : Value()
        data class Vector(val items: DoubleArray) : Value()
        data class Matrix(val rows: Array<DoubleArray>) : Value() {
            val r: Int get() = rows.size
            val c: Int get() = rows.firstOrNull()?.size ?: 0
        }
    }

    /** Evaluates vector/matrix expressions, or returns null when no bracket/matrix op is present. */
    fun evaluate(raw: String): SolveOutcome? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || '=' in trimmed || '[' !in trimmed) return null
        return try {
            val normalized = trimmed
                .replace("×", "*")
                .replace("·", "*")
                .replace("÷", "/")
                .replace("−", "-")
            val parser = Parser(normalized)
            val result = parser.parseAddSub() ?: return null
            parser.skipWs()
            if (!parser.eof()) return null
            formatResult(result)
        } catch (e: MatrixError) {
            SolveOutcome.Error(e.message ?: "Matrix error", 0, trimmed.length)
        } catch (_: Throwable) {
            null
        }
    }

    private fun formatResult(value: Value): SolveOutcome.Value = when (value) {
        is Value.Scalar -> {
            val exact = CasSolver.formatExact(value.v)
            val dec = MathEngine.formatNumber(value.v)
            SolveOutcome.Value(exact = exact, decimal = dec.takeIf { it != exact }, latex = exact)
        }
        is Value.Vector -> {
            val exact = value.items.joinToString(", ", "[", "]") { CasSolver.formatExact(it) }
            val dec = value.items.joinToString(", ", "[", "]") { MathEngine.formatNumber(it) }
            SolveOutcome.Value(exact = exact, decimal = dec.takeIf { it != exact }, latex = exact)
        }
        is Value.Matrix -> {
            val exact = value.rows.joinToString(", ", "[", "]") { row ->
                row.joinToString(", ", "[", "]") { CasSolver.formatExact(it) }
            }
            val dec = value.rows.joinToString(", ", "[", "]") { row ->
                row.joinToString(", ", "[", "]") { MathEngine.formatNumber(it) }
            }
            SolveOutcome.Value(exact = exact, decimal = dec.takeIf { it != exact }, latex = exact)
        }
    }

    private class MatrixError(message: String) : Exception(message)

    private class Parser(private val s: String) {
        private var pos = 0

        fun eof(): Boolean = pos >= s.length
        fun peek(): Char? = s.getOrNull(pos)
        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun parseAddSub(): Value? {
            var acc = parseMulDiv() ?: return null
            while (true) {
                skipWs()
                when (peek()) {
                    '+' -> { pos++; acc = add(acc, parseMulDiv() ?: return null, sign = 1.0) }
                    '-' -> { pos++; acc = add(acc, parseMulDiv() ?: return null, sign = -1.0) }
                    else -> return acc
                }
            }
        }

        private fun parseMulDiv(): Value? {
            var acc = parseUnary() ?: return null
            while (true) {
                skipWs()
                when (peek()) {
                    '*' -> { pos++; acc = mul(acc, parseUnary() ?: return null) }
                    '/' -> {
                        pos++
                        val rhs = parseUnary() ?: return null
                        if (rhs !is Value.Scalar || abs(rhs.v) < 1e-15) throw MatrixError("Division by scalar only")
                        acc = mul(acc, Value.Scalar(1.0 / rhs.v))
                    }
                    else -> return acc
                }
            }
        }

        private fun parseUnary(): Value? {
            skipWs()
            return when (peek()) {
                '+' -> { pos++; parseUnary() }
                '-' -> { pos++; mul(Value.Scalar(-1.0), parseUnary() ?: return null) }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Value? {
            skipWs()
            val c = peek() ?: return null
            if (c == '[') return parseBracket()
            if (c == '(') {
                pos++
                val inner = parseAddSub() ?: return null
                skipWs()
                if (peek() != ')') return null
                pos++
                return inner
            }
            if (c.isLetter()) {
                val start = pos
                while (pos < s.length && s[pos].isLetterOrDigit()) pos++
                val fn = s.substring(start, pos).lowercase()
                skipWs()
                if (peek() != '(') return null
                pos++
                val args = mutableListOf<Value>()
                skipWs()
                if (peek() != ')') {
                    args += parseAddSub() ?: return null
                    while (true) {
                        skipWs()
                        if (peek() != ',') break
                        pos++
                        args += parseAddSub() ?: return null
                    }
                }
                skipWs()
                if (peek() != ')') return null
                pos++
                return applyFn(fn, args)
            }
            // Scalar literal / numeric subexpression up to operator
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (pos > start) {
                val num = s.substring(start, pos).toDoubleOrNull() ?: return null
                return Value.Scalar(num)
            }
            return null
        }

        private fun parseBracket(): Value? {
            if (peek() != '[') return null
            pos++
            skipWs()
            val items = mutableListOf<Value>()
            if (peek() != ']') {
                items += parseAddSub() ?: return null
                while (true) {
                    skipWs()
                    if (peek() != ',' && peek() != ';') break
                    pos++
                    items += parseAddSub() ?: return null
                }
            }
            skipWs()
            if (peek() != ']') return null
            pos++
            if (items.isEmpty()) throw MatrixError("Empty vector")
            return when {
                items.all { it is Value.Scalar } ->
                    Value.Vector(DoubleArray(items.size) { (items[it] as Value.Scalar).v })
                items.all { it is Value.Vector } -> {
                    val cols = (items.first() as Value.Vector).items.size
                    if (items.any { (it as Value.Vector).items.size != cols }) {
                        throw MatrixError("Matrix rows must have equal length")
                    }
                    Value.Matrix(Array(items.size) { (items[it] as Value.Vector).items.copyOf() })
                }
                else -> throw MatrixError("Mixed vector/matrix nesting")
            }
        }
    }

    private fun add(a: Value, b: Value, sign: Double): Value = when {
        a is Value.Scalar && b is Value.Scalar -> Value.Scalar(a.v + sign * b.v)
        a is Value.Vector && b is Value.Vector -> {
            if (a.items.size != b.items.size) throw MatrixError("Vector dimensions mismatch")
            Value.Vector(DoubleArray(a.items.size) { i -> a.items[i] + sign * b.items[i] })
        }
        a is Value.Matrix && b is Value.Matrix -> {
            if (a.r != b.r || a.c != b.c) throw MatrixError("Matrix dimensions mismatch")
            Value.Matrix(Array(a.r) { i -> DoubleArray(a.c) { j -> a.rows[i][j] + sign * b.rows[i][j] } })
        }
        else -> throw MatrixError("Incompatible types for addition")
    }

    private fun mul(a: Value, b: Value): Value = when {
        a is Value.Scalar && b is Value.Scalar -> Value.Scalar(a.v * b.v)
        a is Value.Scalar && b is Value.Vector -> Value.Vector(DoubleArray(b.items.size) { a.v * b.items[it] })
        a is Value.Vector && b is Value.Scalar -> Value.Vector(DoubleArray(a.items.size) { a.items[it] * b.v })
        a is Value.Scalar && b is Value.Matrix -> Value.Matrix(
            Array(b.r) { i -> DoubleArray(b.c) { j -> a.v * b.rows[i][j] } },
        )
        a is Value.Matrix && b is Value.Scalar -> Value.Matrix(
            Array(a.r) { i -> DoubleArray(a.c) { j -> a.rows[i][j] * b.v } },
        )
        a is Value.Vector && b is Value.Vector -> {
            if (a.items.size != b.items.size) throw MatrixError("Dot product length mismatch")
            var sum = 0.0
            for (i in a.items.indices) sum += a.items[i] * b.items[i]
            Value.Scalar(sum)
        }
        a is Value.Matrix && b is Value.Vector -> {
            if (a.c != b.items.size) throw MatrixError("Matrix × vector dimension mismatch")
            Value.Vector(DoubleArray(a.r) { i ->
                var sum = 0.0
                for (k in 0 until a.c) sum += a.rows[i][k] * b.items[k]
                sum
            })
        }
        a is Value.Matrix && b is Value.Matrix -> {
            if (a.c != b.r) throw MatrixError("Matrix dimensions mismatch (${a.r}×${a.c} vs ${b.r}×${b.c})")
            Value.Matrix(Array(a.r) { i ->
                DoubleArray(b.c) { j ->
                    var sum = 0.0
                    for (k in 0 until a.c) sum += a.rows[i][k] * b.rows[k][j]
                    sum
                }
            })
        }
        else -> throw MatrixError("Incompatible types for multiplication")
    }

    private fun applyFn(fn: String, args: List<Value>): Value = when (fn) {
        "det" -> {
            val m = args.singleOrNull() as? Value.Matrix ?: throw MatrixError("det expects a square matrix")
            if (m.r != m.c) throw MatrixError("det expects a square matrix")
            Value.Scalar(determinant(m.rows))
        }
        "transpose", "t" -> {
            val m = args.singleOrNull() as? Value.Matrix ?: throw MatrixError("transpose expects a matrix")
            Value.Matrix(Array(m.c) { j -> DoubleArray(m.r) { i -> m.rows[i][j] } })
        }
        "trace", "tr" -> {
            val m = args.singleOrNull() as? Value.Matrix ?: throw MatrixError("trace expects a square matrix")
            if (m.r != m.c) throw MatrixError("trace expects a square matrix")
            var sum = 0.0
            for (i in 0 until m.r) sum += m.rows[i][i]
            Value.Scalar(sum)
        }
        "inv" -> {
            val m = args.singleOrNull() as? Value.Matrix ?: throw MatrixError("inv expects a square matrix")
            if (m.r != m.c) throw MatrixError("inv expects a square matrix")
            Value.Matrix(invert(m.rows))
        }
        "norm" -> {
            val v = args.singleOrNull() as? Value.Vector ?: throw MatrixError("norm expects a vector")
            var sum = 0.0
            for (x in v.items) sum += x * x
            Value.Scalar(sqrt(sum))
        }
        "cross" -> {
            if (args.size != 2 || args[0] !is Value.Vector || args[1] !is Value.Vector) {
                throw MatrixError("cross expects two 3D vectors")
            }
            val u = (args[0] as Value.Vector).items
            val v = (args[1] as Value.Vector).items
            if (u.size != 3 || v.size != 3) throw MatrixError("cross expects 3D vectors")
            Value.Vector(
                doubleArrayOf(
                    u[1] * v[2] - u[2] * v[1],
                    u[2] * v[0] - u[0] * v[2],
                    u[0] * v[1] - u[1] * v[0],
                ),
            )
        }
        else -> throw MatrixError("Unknown matrix function '$fn'")
    }

    private fun determinant(src: Array<DoubleArray>): Double {
        val n = src.size
        val a = Array(n) { src[it].copyOf() }
        var sign = 1.0
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) {
                if (abs(a[row][col]) > abs(a[pivot][col])) pivot = row
            }
            if (abs(a[pivot][col]) < 1e-12) return 0.0
            if (pivot != col) {
                val tmp = a[col]
                a[col] = a[pivot]
                a[pivot] = tmp
                sign = -sign
            }
            for (row in col + 1 until n) {
                val factor = a[row][col] / a[col][col]
                for (k in col until n) a[row][k] -= factor * a[col][k]
            }
        }
        var det = sign
        for (i in 0 until n) det *= a[i][i]
        return det
    }

    private fun invert(src: Array<DoubleArray>): Array<DoubleArray> {
        val n = src.size
        val aug = Array(n) { i ->
            DoubleArray(2 * n) { j ->
                if (j < n) src[i][j] else if (j - n == i) 1.0 else 0.0
            }
        }
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) {
                if (abs(aug[row][col]) > abs(aug[pivot][col])) pivot = row
            }
            if (abs(aug[pivot][col]) < 1e-12) throw MatrixError("Matrix is singular")
            val tmp = aug[col]
            aug[col] = aug[pivot]
            aug[pivot] = tmp
            val div = aug[col][col]
            for (k in 0 until 2 * n) aug[col][k] /= div
            for (row in 0 until n) {
                if (row == col) continue
                val factor = aug[row][col]
                if (factor == 0.0) continue
                for (k in 0 until 2 * n) aug[row][k] -= factor * aug[col][k]
            }
        }
        return Array(n) { i -> DoubleArray(n) { j -> aug[i][n + j] } }
    }
}
