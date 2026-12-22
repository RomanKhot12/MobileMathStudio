package com.example.mobilemathstudio.ocr

/** Normalized crop rectangle, each edge in 0..1 of the image. */
data class NormCrop(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** Clockwise quarter-turn: (x, y) → (1 − y, x). */
fun rotateCropClockwise(crop: NormCrop): NormCrop = NormCrop(
    left = 1f - crop.bottom,
    top = crop.left,
    right = 1f - crop.top,
    bottom = crop.right,
)

/**
 * Stops a decoder that keeps emitting the same token.
 * Spaces and brackets may repeat a little longer than other tokens.
 */
fun decoderShouldStop(recent: List<Int>, nextId: Int, spaceOrBracket: Boolean): Boolean {
    val limit = if (spaceOrBracket) 16 else 12
    if (recent.size < limit - 1) return false
    return recent.takeLast(limit - 1).all { it == nextId }
}
