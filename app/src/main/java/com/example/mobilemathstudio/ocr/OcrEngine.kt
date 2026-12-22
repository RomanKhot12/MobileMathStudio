package com.example.mobilemathstudio.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer

data class OcrResult(
    val latex: String,
    val rawLatex: String,
    val elapsedMs: Long,
    val wasInverted: Boolean,
)

/**
 * Pix2Text-MFR-1.5 INT8 encoder/decoder runner.
 * Session creation and inference stay off the UI thread.
 */
class OcrEngine(private val modelDir: File) : AutoCloseable {
    private val mutex = Mutex()
    private var env: OrtEnvironment? = null
    private var encoder: OrtSession? = null
    private var decoder: OrtSession? = null
    private var tokenizer: OcrTokenizer? = null
    private var closed = false

    suspend fun recognize(bitmap: Bitmap): Result<OcrResult> = withContext(Dispatchers.Default) {
        mutex.withLock {
            runCatching {
                check(!closed) { "OCR engine is closed" }
                ensureReady()
                val started = System.nanoTime()
                val prepared = preprocess(bitmap)
                val raw = greedyDecode(prepared.pixelValues)
                val latex = OcrLatexNormalizer.normalize(raw)
                val elapsedMs = (System.nanoTime() - started) / 1_000_000L
                OcrResult(
                    latex = latex,
                    rawLatex = raw,
                    elapsedMs = elapsedMs,
                    wasInverted = prepared.inverted,
                )
            }
        }
    }

    override fun close() {
        closed = true
        runCatching { encoder?.close() }
        runCatching { decoder?.close() }
        encoder = null
        decoder = null
        tokenizer = null
    }

    private fun ensureReady() {
        if (encoder != null && decoder != null && tokenizer != null) return
        val encoderFile = File(modelDir, "encoder_model.onnx")
        val decoderFile = File(modelDir, "decoder_model.onnx")
        val tokenizerFile = File(modelDir, "tokenizer.json")
        require(encoderFile.isFile && decoderFile.isFile && tokenizerFile.isFile) {
            "OCR model files are missing"
        }
        val environment = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
            setInterOpNumThreads(1)
        }
        try {
            tokenizer = OcrTokenizer.fromFile(tokenizerFile)
            encoder = environment.createSession(encoderFile.absolutePath, options)
            decoder = environment.createSession(decoderFile.absolutePath, options)
            env = environment
        } finally {
            runCatching { options.close() }
        }
    }

    private data class PreparedImage(
        val pixelValues: FloatArray,
        val inverted: Boolean,
    )

    private fun preprocess(source: Bitmap): PreparedImage {
        val argb = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
                ?: error("Could not convert the cropped image")
        }
        val width = argb.width
        val height = argb.height
        require(width > 0 && height > 0) { "Cropped image is empty" }
        val pixels = IntArray(width * height)
        argb.getPixels(pixels, 0, width, 0, 0, width, height)

        var lumaSum = 0.0
        for (color in pixels) {
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF
            lumaSum += 0.299 * r + 0.587 * g + 0.114 * b
        }
        val mean = (lumaSum / pixels.size).toFloat()
        val inverted = mean < DARK_MEAN_THRESHOLD
        if (inverted) {
            for (i in pixels.indices) {
                val color = pixels[i]
                val a = color and -0x1000000
                val r = 255 - ((color shr 16) and 0xFF)
                val g = 255 - ((color shr 8) and 0xFF)
                val b = 255 - (color and 0xFF)
                pixels[i] = a or (r shl 16) or (g shl 8) or b
            }
        }

        val working = if (inverted || argb !== source) {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                it.setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } else {
            argb
        }

        val scaled = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(working, null, Rect(0, 0, INPUT_SIZE, INPUT_SIZE), paint)
        if (working !== argb && working !== source) working.recycle()

        val scaledPixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        scaled.getPixels(scaledPixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        scaled.recycle()

        val plane = INPUT_SIZE * INPUT_SIZE
        val nchw = FloatArray(3 * plane)
        for (i in scaledPixels.indices) {
            val color = scaledPixels[i]
            val r = ((color shr 16) and 0xFF) / 255f
            val g = ((color shr 8) and 0xFF) / 255f
            val b = (color and 0xFF) / 255f
            nchw[i] = (r - 0.5f) / 0.5f
            nchw[plane + i] = (g - 0.5f) / 0.5f
            nchw[plane * 2 + i] = (b - 0.5f) / 0.5f
        }
        if (argb !== source) argb.recycle()
        return PreparedImage(nchw, inverted)
    }

    private fun greedyDecode(pixelValues: FloatArray): String {
        val environment = env ?: error("ONNX Runtime is not ready")
        val encoderSession = encoder ?: error("Encoder session is not ready")
        val decoderSession = decoder ?: error("Decoder session is not ready")
        val tok = tokenizer ?: error("Tokenizer is not ready")

        val pixelTensor = OnnxTensor.createTensor(
            environment,
            FloatBuffer.wrap(pixelValues),
            longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong()),
        )
        val hidden: FloatArray
        pixelTensor.use { input ->
            encoderSession.run(mapOf("pixel_values" to input)).use { result ->
                hidden = flattenFloats(result[0].value)
            }
        }

        val tokenIds = ArrayList<Long>(64)
        tokenIds += BOS_ID
        val recent = ArrayList<Int>(16)
        OnnxTensor.createTensor(
            environment,
            FloatBuffer.wrap(hidden),
            longArrayOf(1, HIDDEN_TOKENS.toLong(), HIDDEN_DIM.toLong()),
        ).use { encoderHidden ->
            var steps = 0
            while (steps < MAX_LEN) {
                val ids = LongArray(tokenIds.size) { tokenIds[it] }
                val nextId = OnnxTensor.createTensor(
                    environment,
                    LongBuffer.wrap(ids),
                    longArrayOf(1, ids.size.toLong()),
                ).use { inputIds ->
                    decoderSession.run(
                        mapOf(
                            "input_ids" to inputIds,
                            "encoder_hidden_states" to encoderHidden,
                        ),
                    ).use { result ->
                        argmaxLastToken(result[0].value, ids.size)
                    }
                }
                val piece = tok.decode(listOf(nextId), skipSpecialTokens = false)
                val loose = piece.isBlank() || piece.all { it == '(' || it == ')' || it == '[' || it == ']' || it == '{' || it == '}' }
                if (decoderShouldStop(recent, nextId, loose)) break
                tokenIds += nextId.toLong()
                recent += nextId
                steps++
                if (nextId == EOS_ID) break
            }
        }
        return tok.decode(tokenIds.map { it.toInt() }, skipSpecialTokens = true)
    }

    private fun flattenFloats(value: Any?): FloatArray {
        return when (value) {
            is FloatArray -> value
            is Array<*> -> {
                val out = ArrayList<Float>(HIDDEN_TOKENS * HIDDEN_DIM)
                fun walk(node: Any?) {
                    when (node) {
                        is FloatArray -> node.forEach { out += it }
                        is Array<*> -> node.forEach { walk(it) }
                        is Float -> out += node
                        else -> error("Unexpected encoder output type: ${node?.javaClass}")
                    }
                }
                walk(value)
                out.toFloatArray()
            }
            else -> error("Unexpected encoder output: ${value?.javaClass}")
        }
    }

    private fun argmaxLastToken(value: Any?, seqLen: Int): Int {
        val vocab = VOCAB_SIZE
        val logits = when (value) {
            is Array<*> -> {
                val batch = value[0]
                when (batch) {
                    is Array<*> -> {
                        val last = batch[seqLen - 1]
                        when (last) {
                            is FloatArray -> last
                            else -> error("Unexpected logits row type: ${last?.javaClass}")
                        }
                    }
                    is FloatArray -> {
                        val offset = (seqLen - 1) * vocab
                        batch.copyOfRange(offset, offset + vocab)
                    }
                    else -> error("Unexpected logits batch type: ${batch?.javaClass}")
                }
            }
            is FloatArray -> {
                val offset = (seqLen - 1) * vocab
                value.copyOfRange(offset, offset + vocab)
            }
            else -> error("Unexpected decoder output: ${value?.javaClass}")
        }
        var best = 0
        var bestVal = logits[0]
        for (i in 1 until logits.size) {
            if (logits[i] > bestVal) {
                bestVal = logits[i]
                best = i
            }
        }
        return best
    }

    companion object {
        const val INPUT_SIZE = 384
        const val MAX_LEN = 384
        const val VOCAB_SIZE = 1868
        const val HIDDEN_TOKENS = 578
        const val HIDDEN_DIM = 384
        const val BOS_ID = 1L
        const val EOS_ID = 2
        const val DARK_MEAN_THRESHOLD = 127.0f
    }
}
