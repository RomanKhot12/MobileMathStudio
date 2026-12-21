package com.example.mobilemathstudio.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTokenizerTest {
    private val tokenizer: OcrTokenizer by lazy {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("ocr/tokenizer.json")) {
            "Missing test tokenizer.json"
        }
        OcrTokenizer.fromJson(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    @Test
    fun gpt2ByteLevelMapsSpaceToĠAndRoundTripsAllBytes() {
        assertEquals(256, OcrTokenizer.BYTES_TO_UNICODE.size)
        assertEquals('Ġ', OcrTokenizer.BYTES_TO_UNICODE[32])
        assertEquals(32, OcrTokenizer.unicodeToByte('Ġ'))
        for (byte in 0 until 256) {
            val mapped = OcrTokenizer.BYTES_TO_UNICODE[byte]
            assertEquals(byte, OcrTokenizer.unicodeToByte(mapped))
        }
    }

    @Test
    fun decodeMapsĠToSpaceAndUtf8Bytes() {
        assertEquals(1868, tokenizer.vocabSize)
        assertEquals(" ", tokenizer.decode(listOf(225)))
        assertEquals("sin", tokenizer.decode(listOf(87, 77, 82)))
        assertEquals("π", tokenizer.decode(listOf(144, 227)))
    }

    @Test
    fun decodeSkipsSpecialTokensZeroThroughFour() {
        assertEquals("", tokenizer.decode(listOf(0, 1, 2, 3, 4)))
        assertEquals("sin", tokenizer.decode(listOf(1, 87, 77, 82, 2)))
        assertEquals("<s>sin</s>", tokenizer.decode(listOf(1, 87, 77, 82, 2), skipSpecialTokens = false))
        assertTrue(tokenizer.decode(listOf(0, 1, 3, 4)).isEmpty())
    }
}
