package com.example.mobilemathstudio.math.worksheet

import com.example.mobilemathstudio.math.CasSolver
import com.example.mobilemathstudio.math.MathEngine
import com.example.mobilemathstudio.math.SolveOutcome
import kotlin.math.abs
import kotlin.math.pow

/**
 * Lightweight physical units and dimensional analysis adapter for experimental MathCAD mode.
 * Completely independent from Symja: only activates when the input clearly carries unit tokens
 * or an explicit unit conversion (`->`, `→`, or `in <unit>`).
 */
object UnitEngine {

    /** SI exponent vector: [mass kg, length m, time s, current A]. */
    data class Dim(val m: Int = 0, val l: Int = 0, val t: Int = 0, val i: Int = 0) {
        operator fun plus(other: Dim) = Dim(m + other.m, l + other.l, t + other.t, i + other.i)
        operator fun minus(other: Dim) = Dim(m - other.m, l - other.l, t - other.t, i - other.i)
        operator fun times(exp: Int) = Dim(m * exp, l * exp, t * exp, i * exp)
        val isDimensionless: Boolean get() = m == 0 && l == 0 && t == 0 && i == 0

        fun canonicalSymbol(): String {
            if (isDimensionless) return ""
            NAMED_SI[this]?.let { return it }
            val num = mutableListOf<String>()
            val den = mutableListOf<String>()
            fun emit(sym: String, exp: Int) {
                when {
                    exp == 1 -> num += sym
                    exp > 1 -> num += "$sym^$exp"
                    exp == -1 -> den += sym
                    exp < -1 -> den += "$sym^${-exp}"
                }
            }
            emit("kg", m)
            emit("m", l)
            emit("s", t)
            emit("A", i)
            val top = if (num.isEmpty()) "1" else num.joinToString("·")
            return if (den.isEmpty()) top else "$top/${den.joinToString("·")}"
        }
    }

    data class UnitDef(val symbol: String, val scaleToSi: Double, val dim: Dim)
    data class Quantity(val siValue: Double, val dim: Dim)

    private val UNITS: Map<String, UnitDef> = listOf(
        // Length
        UnitDef("mm", 1e-3, Dim(l = 1)),
        UnitDef("cm", 1e-2, Dim(l = 1)),
        UnitDef("m", 1.0, Dim(l = 1)),
        UnitDef("km", 1e3, Dim(l = 1)),
        // Mass
        UnitDef("g", 1e-3, Dim(m = 1)),
        UnitDef("kg", 1.0, Dim(m = 1)),
        // Time
        UnitDef("ms", 1e-3, Dim(t = 1)),
        UnitDef("s", 1.0, Dim(t = 1)),
        UnitDef("min", 60.0, Dim(t = 1)),
        UnitDef("h", 3600.0, Dim(t = 1)),
        // Force, energy, power
        UnitDef("N", 1.0, Dim(m = 1, l = 1, t = -2)),
        UnitDef("kN", 1e3, Dim(m = 1, l = 1, t = -2)),
        UnitDef("J", 1.0, Dim(m = 1, l = 2, t = -2)),
        UnitDef("kJ", 1e3, Dim(m = 1, l = 2, t = -2)),
        UnitDef("W", 1.0, Dim(m = 1, l = 2, t = -3)),
        UnitDef("kW", 1e3, Dim(m = 1, l = 2, t = -3)),
        // Electricity
        UnitDef("V", 1.0, Dim(m = 1, l = 2, t = -3, i = -1)),
        UnitDef("mV", 1e-3, Dim(m = 1, l = 2, t = -3, i = -1)),
        UnitDef("kV", 1e3, Dim(m = 1, l = 2, t = -3, i = -1)),
        UnitDef("A", 1.0, Dim(i = 1)),
        UnitDef("mA", 1e-3, Dim(i = 1)),
        UnitDef("Ohm", 1.0, Dim(m = 1, l = 2, t = -3, i = -2)),
        UnitDef("Ω", 1.0, Dim(m = 1, l = 2, t = -3, i = -2)),
    ).associateBy { it.symbol }

    private val NAMED_SI: Map<Dim, String> = mapOf(
        Dim(m = 1) to "kg",
        Dim(l = 1) to "m",
        Dim(t = 1) to "s",
        Dim(i = 1) to "A",
        Dim(l = 1, t = -1) to "m/s",
        Dim(l = 1, t = -2) to "m/s^2",
        Dim(m = 1, l = 1, t = -2) to "N",
        Dim(m = 1, l = 2, t = -2) to "J",
        Dim(m = 1, l = 2, t = -3) to "W",
        Dim(m = 1, l = 2, t = -3, i = -1) to "V",
        Dim(m = 1, l = 2, t = -3, i = -2) to "Ω",
    )

    private val CONVERSION_SPLIT = Regex("""\s*(?:->|→|\bin\b)\s*""")
    private val NUMBER_UNIT = Regex("""\d\s*(?:mm|cm|km|kg|ms|min|kN|kJ|kW|mV|kV|mA|Ohm|Ω|m|g|s|h|N|J|W|V|A)(?![A-Za-z])""")

    /**
     * Evaluates a physical-unit expression or conversion, or returns null when the input
     * is plain mathematics without units.
     */
    fun evaluate(raw: String): SolveOutcome? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || '=' in trimmed) return null
        val convParts = CONVERSION_SPLIT.split(trimmed, limit = 2)
        val hasConversion = convParts.size == 2 && convParts[1].isNotBlank()
        if (!hasConversion && !NUMBER_UNIT.containsMatchIn(trimmed)) return null

        return try {
            val lhs = parseQuantity(convParts[0]) ?: return null
            if (lhs.dim.isDimensionless && !hasConversion) return null
            if (hasConversion) {
                val target = parseUnitExpression(convParts[1].trim())
                    ?: return SolveOutcome.Error("Unknown unit '${convParts[1].trim()}'", 0, trimmed.length)
                if (lhs.dim != target.dim) {
                    return SolveOutcome.Error(
                        "Incompatible units: ${lhs.dim.canonicalSymbol()} vs ${target.symbol}",
                        0,
                        trimmed.length,
                    )
                }
                val scaled = lhs.siValue / target.scaleToSi
                formatQuantity(scaled, target.symbol)
            } else {
                val unitSym = lhs.dim.canonicalSymbol()
                formatQuantity(lhs.siValue, unitSym)
            }
        } catch (e: UnitError) {
            SolveOutcome.Error(e.message ?: "Unit error", 0, trimmed.length)
        } catch (_: Throwable) {
            null
        }
    }

    /** Formats a value + unit symbol with exact reduced fraction default and decimal toggle. */
    private fun formatQuantity(value: Double, unitSymbol: String): SolveOutcome.Value {
        val exactNum = CasSolver.formatExact(value)
        val decNum = MathEngine.formatNumber(value)
        val suffix = if (unitSymbol.isEmpty()) "" else " $unitSymbol"
        val exact = "$exactNum$suffix"
        val dec = "$decNum$suffix"
        return SolveOutcome.Value(
            exact = exact,
            decimal = dec.takeIf { it != exact },
            latex = exact,
        )
    }

    private fun parseUnitExpression(text: String): UnitDef? {
        UNITS[text]?.let { return it }
        val q = parseQuantity(text) ?: return null
        if (q.siValue == 0.0) return null
        return UnitDef(symbol = text, scaleToSi = q.siValue, dim = q.dim)
    }

    private fun parseQuantity(input: String): Quantity? {
        val normalized = input
            .replace("×", "*")
            .replace("·", "*")
            .replace("÷", "/")
            .replace("−", "-")
        val parser = Parser(normalized)
        val q = parser.parseAddSub() ?: return null
        parser.skipWs()
        if (!parser.eof()) return null
        return q
    }

    private class UnitError(message: String) : Exception(message)

    private class Parser(private val s: String) {
        private var pos = 0

        fun eof(): Boolean = pos >= s.length
        fun peek(): Char? = s.getOrNull(pos)
        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun parseAddSub(): Quantity? {
            var acc = parseMulDiv() ?: return null
            while (true) {
                skipWs()
                when (peek()) {
                    '+' -> {
                        pos++
                        val rhs = parseMulDiv() ?: return null
                        if (acc.dim != rhs.dim) {
                            throw UnitError(
                                "Incompatible units: ${acc.dim.canonicalSymbol()} vs ${rhs.dim.canonicalSymbol()}",
                            )
                        }
                        acc = Quantity(acc.siValue + rhs.siValue, acc.dim)
                    }
                    '-' -> {
                        pos++
                        val rhs = parseMulDiv() ?: return null
                        if (acc.dim != rhs.dim) {
                            throw UnitError(
                                "Incompatible units: ${acc.dim.canonicalSymbol()} vs ${rhs.dim.canonicalSymbol()}",
                            )
                        }
                        acc = Quantity(acc.siValue - rhs.siValue, acc.dim)
                    }
                    else -> return acc
                }
            }
        }

        private fun parseMulDiv(): Quantity? {
            var acc = parseUnary() ?: return null
            while (true) {
                skipWs()
                val c = peek() ?: break
                when {
                    c == '*' -> {
                        pos++
                        val rhs = parseUnary() ?: return null
                        acc = Quantity(acc.siValue * rhs.siValue, acc.dim + rhs.dim)
                    }
                    c == '/' -> {
                        pos++
                        val rhs = parseUnary() ?: return null
                        if (abs(rhs.siValue) < 1e-18) throw UnitError("Division by zero")
                        acc = Quantity(acc.siValue / rhs.siValue, acc.dim - rhs.dim)
                    }
                    c.isLetter() || c == 'Ω' || c == '(' -> {
                        val rhs = parseUnary() ?: return null
                        acc = Quantity(acc.siValue * rhs.siValue, acc.dim + rhs.dim)
                    }
                    else -> return acc
                }
            }
            return acc
        }

        private fun parseUnary(): Quantity? {
            skipWs()
            return when (peek()) {
                '+' -> { pos++; parseUnary() }
                '-' -> {
                    pos++
                    val v = parseUnary() ?: return null
                    Quantity(-v.siValue, v.dim)
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): Quantity? {
            val base = parsePrimary() ?: return null
            skipWs()
            if (peek() != '^') return base
            pos++
            skipWs()
            val exp = parseUnary() ?: return null
            if (!exp.dim.isDimensionless) throw UnitError("Exponent must be dimensionless")
            val intExp = kotlin.math.round(exp.siValue).toInt()
            if (!base.dim.isDimensionless && abs(exp.siValue - intExp) > 1e-9) {
                throw UnitError("Unit exponent must be an integer")
            }
            return Quantity(base.siValue.pow(exp.siValue), base.dim * intExp)
        }

        private fun parsePrimary(): Quantity? {
            skipWs()
            val c = peek() ?: return null
            if (c == '(') {
                pos++
                val inner = parseAddSub() ?: return null
                skipWs()
                if (peek() != ')') return null
                pos++
                return inner
            }
            if (c.isDigit() || c == '.') {
                val start = pos
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                val num = s.substring(start, pos).toDoubleOrNull() ?: return null
                return Quantity(num, Dim())
            }
            if (c.isLetter() || c == 'Ω') {
                val start = pos
                while (pos < s.length && (s[pos].isLetter() || s[pos] == 'Ω')) pos++
                val sym = s.substring(start, pos)
                val unit = UNITS[sym] ?: return null
                return Quantity(unit.scaleToSi, unit.dim)
            }
            return null
        }
    }
}
