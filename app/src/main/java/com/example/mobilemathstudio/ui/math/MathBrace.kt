package com.example.mobilemathstudio.ui.math

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Soft enough to sit beside the formula, still easy to read. */
internal const val BRACE_ALPHA = 0.76f

/**
 * The serif delimiter used by a system card and by an answer.
 * Size grows with the row count and then stops, the same way the
 * original system brace did, so the curls stay calligraphic.
 */
@Composable
fun MathBrace(
    color: Color,
    lines: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = "{",
        color = color.copy(alpha = BRACE_ALPHA),
        fontSize = (28 + lines.coerceAtLeast(1) * 4).coerceAtMost(48).sp,
        fontWeight = FontWeight.Light,
        fontFamily = FontFamily.Serif,
        modifier = modifier,
    )
}
