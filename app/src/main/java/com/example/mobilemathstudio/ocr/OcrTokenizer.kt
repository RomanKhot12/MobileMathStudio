package com.example.mobilemathstudio.ocr

import java.io.File

/**
 * Pure-Kotlin ByteLevel BPE decoder for the Pix2Text-MFR `tokenizer.json`.
 *
 * Matches `tokenizers.Tokenizer.decode(..., skip_special_tokens=True)` without the
 * native Rust library: token strings are concatenated, GPT-2 byte-unicode symbols
 * are mapped back to raw bytes, and the result is decoded as UTF-8.
 */
class OcrTokenizer private constructor(
    private val idToToken: Array<String?>,
    private val specialIds: Set<Int>,
) {
    val vocabSize: Int get() = idToToken.size

    fun decode(ids: List<Int>, skipSpecialTokens: Boolean = true): String {
        val pieces = StringBuilder()
        for (rawId in ids) {
            val tokenId = rawId
            if (skipSpecialTokens && tokenId in specialIds) continue
            val token = idToToken.getOrNull(tokenId) ?: continue
            pieces.append(token)
        }
        val merged = pieces.toString()
        val raw = ByteArray(merged.length * 4)
        var out = 0
        var i = 0
        while (i < merged.length) {
            val codePoint = merged.codePointAt(i)
            i += Character.charCount(codePoint)
            val mapped = if (codePoint <= 0xFFFF) UNICODE_TO_BYTE[codePoint] else -1
            if (mapped >= 0) {
                raw[out++] = mapped.toByte()
            } else {
                val utf8 = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8)
                utf8.copyInto(raw, out)
                out += utf8.size
            }
        }
        return String(raw, 0, out, Charsets.UTF_8)
    }

    companion object {
        const val EXPECTED_VOCAB_SIZE = 1868
        private val SPECIAL_FALLBACK = setOf(0, 1, 2, 3, 4)

        /** GPT-2 `bytes_to_unicode`: byte → printable stand-in character. */
        val BYTES_TO_UNICODE: CharArray = buildBytesToUnicode()

        /** Reverse table: unicode code point → original byte, or -1. */
        val UNICODE_TO_BYTE: IntArray = IntArray(512) { -1 }.also { table ->
            for (byte in BYTES_TO_UNICODE.indices) {
                table[BYTES_TO_UNICODE[byte].code] = byte
            }
        }

        fun fromFile(file: File): OcrTokenizer = fromJson(file.readText(Charsets.UTF_8))

        fun fromJson(json: String): OcrTokenizer {
            val root = OcrJson.parse(json) as? Map<*, *>
                ?: error("tokenizer.json is not an object")
            val model = root["model"] as? Map<*, *>
                ?: error("tokenizer.json is missing model")
            val vocab = model["vocab"] as? Map<*, *>
                ?: error("tokenizer.json is missing vocab")
            var maxId = -1
            val parsed = ArrayList<Pair<Int, String>>(vocab.size)
            for ((key, value) in vocab) {
                val token = key as? String ?: continue
                val id = (value as? Number)?.toInt() ?: continue
                parsed += id to token
                if (id > maxId) maxId = id
            }
            require(maxId >= 0) { "tokenizer vocab is empty" }
            val idToToken = arrayOfNulls<String>(maxId + 1)
            for ((id, token) in parsed) {
                idToToken[id] = token
            }
            val special = linkedSetOf<Int>()
            val added = root["added_tokens"] as? List<*>
            if (added != null) {
                for (item in added) {
                    val obj = item as? Map<*, *> ?: continue
                    val isSpecial = obj["special"] as? Boolean ?: false
                    if (!isSpecial) continue
                    val id = (obj["id"] as? Number)?.toInt() ?: continue
                    special += id
                }
            }
            if (special.isEmpty()) special += SPECIAL_FALLBACK
            return OcrTokenizer(idToToken, special)
        }

        fun unicodeToByte(ch: Char): Int {
            val code = ch.code
            return if (code < UNICODE_TO_BYTE.size) UNICODE_TO_BYTE[code] else -1
        }

        private fun buildBytesToUnicode(): CharArray {
            val visible = LinkedHashSet<Int>()
            for (code in '!'.code..'~'.code) visible += code
            for (code in '¡'.code..'¬'.code) visible += code
            for (code in '®'.code..'ÿ'.code) visible += code
            val bytes = IntArray(256)
            val chars = IntArray(256)
            var count = 0
            for (code in visible) {
                bytes[count] = code
                chars[count] = code
                count++
            }
            var extra = 0
            for (byte in 0 until 256) {
                if (byte in visible) continue
                bytes[count] = byte
                chars[count] = 256 + extra
                extra++
                count++
            }
            val table = CharArray(256)
            for (i in 0 until 256) {
                table[bytes[i]] = chars[i].toChar()
            }
            return table
        }
    }
}

/** Minimal JSON reader for `tokenizer.json` that also works in JVM unit tests. */
internal object OcrJson {
    fun parse(text: String): Any? = Parser(text).parseValue()

    private class Parser(private val text: String) {
        private var i = 0

        fun parseValue(): Any? {
            skipWs()
            if (i >= text.length) error("Unexpected end of JSON")
            return when (text[i]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    expect("true"); true
                }
                'f' -> {
                    expect("false"); false
                }
                'n' -> {
                    expect("null"); null
                }
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect("{")
            val out = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek('}')) {
                i++
                return out
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(":")
                out[key] = parseValue()
                skipWs()
                when {
                    peek(',') -> i++
                    peek('}') -> {
                        i++
                        return out
                    }
                    else -> error("Expected ',' or '}' at $i")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect("[")
            val out = ArrayList<Any?>()
            skipWs()
            if (peek(']')) {
                i++
                return out
            }
            while (true) {
                out += parseValue()
                skipWs()
                when {
                    peek(',') -> i++
                    peek(']') -> {
                        i++
                        return out
                    }
                    else -> error("Expected ',' or ']' at $i")
                }
            }
        }

        private fun parseString(): String {
            expect("\"")
            val out = StringBuilder()
            while (i < text.length) {
                val ch = text[i++]
                when (ch) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (i >= text.length) error("Unterminated escape")
                        when (val esc = text[i++]) {
                            '"', '\\', '/' -> out.append(esc)
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (i + 4 > text.length) error("Bad unicode escape")
                                val hex = text.substring(i, i + 4)
                                out.append(hex.toInt(16).toChar())
                                i += 4
                            }
                            else -> error("Bad escape \\$esc")
                        }
                    }
                    else -> out.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = i
            if (peek('-')) i++
            while (i < text.length && text[i].isDigit()) i++
            var isFloat = false
            if (peek('.')) {
                isFloat = true
                i++
                while (i < text.length && text[i].isDigit()) i++
            }
            if (i < text.length && (text[i] == 'e' || text[i] == 'E')) {
                isFloat = true
                i++
                if (peek('+') || peek('-')) i++
                while (i < text.length && text[i].isDigit()) i++
            }
            val raw = text.substring(start, i)
            return if (isFloat) raw.toDouble() else raw.toLong()
        }

        private fun skipWs() {
            while (i < text.length && text[i].isWhitespace()) i++
        }

        private fun peek(ch: Char): Boolean = i < text.length && text[i] == ch

        private fun expect(token: String) {
            if (!text.startsWith(token, i)) error("Expected '$token' at $i")
            i += token.length
        }
    }
}
