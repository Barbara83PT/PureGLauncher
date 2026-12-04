package io.pureg.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.PureGTokens

/**
 * Matriz 5×7 (2×7 para `:`) fiel ao protótipo `nothing-lab.html` e leve para TV Boxes <= 2 GB RAM.
 */
internal object NothingDotMatrixGlyphs {
    val glyphs: Map<Char, List<String>> = mapOf(
        '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
        '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        ':' to listOf("00", "00", "11", "00", "11", "00", "00"),
    )

    fun splitTimeAndSuffix(rawTime: String): Pair<String, String> {
        val trimmed = rawTime.trim()
        val matrixBuilder = StringBuilder()
        val suffixBuilder = StringBuilder()
        var inSuffix = false
        for (ch in trimmed) {
            if (!inSuffix && ch in glyphs) {
                matrixBuilder.append(ch)
            } else {
                inSuffix = true
                suffixBuilder.append(ch)
            }
        }
        return matrixBuilder.toString() to suffixBuilder.toString().trim()
    }
}

/**
 * Relógio Dot-Matrix 5×7 desenhado num único [Canvas] leve (sem bitmaps nem animações).
 */
@Composable
fun NothingDotMatrixClock(
    timeText: String,
    modifier: Modifier = Modifier,
    dotStep: Dp = 7.dp,
    dotRadius: Dp = 2.6.dp,
    glyphGap: Dp = 8.dp,
) {
    val palette = LocalNothingPalette.current
    val (matrixChars, suffix) = remember(timeText) {
        NothingDotMatrixGlyphs.splitTimeAndSuffix(timeText)
    }

    if (matrixChars.isBlank()) {
        Text(
            text = timeText,
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                lineHeight = 48.sp,
                shadow = PureGTokens.TextShadow,
            ),
            color = PureGTokens.WallpaperText,
            modifier = modifier.padding(vertical = 2.dp),
        )
        return
    }

    val glyphGrids = remember(matrixChars) {
        matrixChars.mapNotNull { ch ->
            NothingDotMatrixGlyphs.glyphs[ch]?.let { ch to it }
        }
    }

    val totalColumns = remember(glyphGrids) { glyphGrids.sumOf { it.second[0].length } }
    val gapCount = (glyphGrids.size - 1).coerceAtLeast(0)
    val totalWidthDp = dotStep * totalColumns + glyphGap * gapCount
    val totalHeightDp = dotStep * 7

    Row(
        modifier = modifier.padding(vertical = 2.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(width = totalWidthDp, height = totalHeightDp)) {
            val stepPx = dotStep.toPx()
            val radiusPx = dotRadius.toPx()
            val gapPx = glyphGap.toPx()
            var cursorX = 0f

            for ((ch, grid) in glyphGrids) {
                val cols = grid[0].length
                val isColon = ch == ':'
                for (rowIdx in grid.indices) {
                    val rowStr = grid[rowIdx]
                    val cy = rowIdx * stepPx + stepPx * 0.5f
                    for (colIdx in 0 until cols) {
                        val isOn = rowStr[colIdx] == '1'
                        val color = when {
                            isColon && isOn -> palette.clockDotColon
                            isOn -> palette.clockDotOn
                            else -> palette.clockDotOff
                        }
                        val cx = cursorX + colIdx * stepPx + stepPx * 0.5f
                        drawCircle(
                            color = color,
                            radius = radiusPx,
                            center = Offset(cx, cy),
                        )
                    }
                }
                cursorX += cols * stepPx + gapPx
            }
        }

        if (suffix.isNotEmpty()) {
            Text(
                text = suffix,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    shadow = PureGTokens.TextShadow,
                ),
                color = palette.textSecondary,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
    }
}
