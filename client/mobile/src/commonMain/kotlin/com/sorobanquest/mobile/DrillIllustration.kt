package com.sorobanquest.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

@Composable
internal fun DrillIllustration(kind: String, modifier: Modifier = Modifier.size(56.dp)) {
    val (tint, ink) = when (kind) {
        "FLASH_ANZAN" -> Color(0xFFD4F5E9) to Color(0xFF087967)
        "ADD_SUB_CHAIN" -> Color(0xFFFFEDCC) to Color(0xFFA95309)
        "MULTIPLICATION" -> Color(0xFFDDEEFF) to Color(0xFF2167B8)
        "DIVISION" -> Color(0xFFEDE5FF) to Color(0xFF7752C4)
        else -> Color(0xFFFFE2DE) to Color(0xFFBD4943)
    }
    Canvas(modifier.background(tint, RoundedCornerShape(30))) {
        scale(size.width / 56f, pivot = Offset.Zero) {
            when (kind) {
                "FLASH_ANZAN" -> abacus(ink)
                "ADD_SUB_CHAIN" -> {
                    symbol('+', ink, Offset(21f, 20f), 9f)
                    symbol('−', ink, Offset(35f, 37f), 9f)
                }
                "MULTIPLICATION" -> symbol('×', ink, Offset(28f, 28f), 15f)
                "DIVISION" -> symbol('÷', ink, Offset(28f, 28f), 13f)
                else -> {
                    symbol('+', ink, Offset(19f, 19f), 6f)
                    symbol('−', ink, Offset(37f, 19f), 6f)
                    symbol('×', ink, Offset(19f, 37f), 6f)
                    symbol('÷', ink, Offset(37f, 37f), 6f)
                }
            }
        }
    }
}

private fun DrawScope.abacus(ink: Color) {
    drawRoundRect(ink, Offset(10f, 12f), Size(36f, 32f), CornerRadius(5f))
    drawRoundRect(Color(0xFFF0FFF9), Offset(13f, 15f), Size(30f, 26f), CornerRadius(2f))
    for (row in 0..2) {
        val y = 20f + 8f * row
        drawLine(ink.copy(alpha = 0.6f), Offset(13f, y), Offset(43f, y), 1.5f)
        val split = when (row) {
            0 -> 1
            1 -> 3
            else -> 2
        }
        for (i in 0..3) {
            val x = 14f + i * 6f + if (i < split) 0f else 5f
            val bead = if (i < split) ink else Color(0xFFEE935B)
            drawRoundRect(bead, Offset(x, y - 3.2f), Size(5f, 6.4f), CornerRadius(2f))
        }
    }
}

private fun DrawScope.symbol(sign: Char, ink: Color, at: Offset, radius: Float) {
    val weight = (radius * 0.5f).coerceIn(2.8f, 6f)
    rotate(if (sign == '×') 45f else 0f, pivot = at) {
        val dx = Offset(radius, 0f)
        val dy = Offset(0f, radius)
        drawLine(ink, at - dx, at + dx, weight, StrokeCap.Round)
        when (sign) {
            '+', '×' -> drawLine(ink, at - dy, at + dy, weight, StrokeCap.Round)
            '÷' -> {
                drawCircle(ink, weight * 0.58f, at - dy * 0.84f)
                drawCircle(ink, weight * 0.58f, at + dy * 0.84f)
            }
        }
    }
}
