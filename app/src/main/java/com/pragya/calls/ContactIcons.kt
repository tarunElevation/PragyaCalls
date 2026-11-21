package com.pragya.calls

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun BrandIcon(kind: String) {
    Canvas(Modifier.fillMaxSize()) {
        val s = size.minDimension
        val c = Offset(s / 2, s / 2)
        val w = Color.White
        when (kind) {
            "💬" -> {
                drawCircle(Color(0xFF1A73E8), s / 2, c)
                drawRoundRect(w, Offset(s * 0.26f, s * 0.28f), Size(s * 0.48f, s * 0.34f), CornerRadius(s * 0.08f))
                val t = Path().apply {
                    moveTo(s * 0.34f, s * 0.60f)
                    lineTo(s * 0.34f, s * 0.74f)
                    lineTo(s * 0.48f, s * 0.60f)
                    close()
                }
                drawPath(t, w)
            }
            "W" -> {
                drawCircle(Color(0xFF25D366), s / 2, c)
                drawCircle(w, s * 0.27f, Offset(s * 0.5f, s * 0.48f), style = Stroke(s * 0.06f))
                val t = Path().apply {
                    moveTo(s * 0.27f, s * 0.76f)
                    lineTo(s * 0.32f, s * 0.58f)
                    lineTo(s * 0.44f, s * 0.70f)
                    close()
                }
                drawPath(t, w)
                val p = Path().apply {
                    moveTo(s * 0.40f, s * 0.40f)
                    quadraticBezierTo(s * 0.42f, s * 0.58f, s * 0.60f, s * 0.60f)
                }
                drawPath(p, w, style = Stroke(s * 0.07f, cap = StrokeCap.Round))
            }
            "IG" -> {
                val g = Brush.linearGradient(
                    listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5)),
                    start = Offset(0f, s),
                    end = Offset(s, 0f)
                )
                drawCircle(g, s / 2, c)
                drawRoundRect(w, Offset(s * 0.27f, s * 0.27f), Size(s * 0.46f, s * 0.46f), CornerRadius(s * 0.13f), style = Stroke(s * 0.055f))
                drawCircle(w, s * 0.11f, c, style = Stroke(s * 0.055f))
                drawCircle(w, s * 0.03f, Offset(s * 0.65f, s * 0.35f))
            }
            "f" -> {
                drawCircle(Color(0xFF1877F2), s / 2, c)
                val p = Path().apply {
                    moveTo(s * 0.55f, s * 0.80f)
                    lineTo(s * 0.55f, s * 0.42f)
                    quadraticBezierTo(s * 0.55f, s * 0.27f, s * 0.68f, s * 0.27f)
                }
                drawPath(p, w, style = Stroke(s * 0.10f))
                drawLine(w, Offset(s * 0.42f, s * 0.46f), Offset(s * 0.68f, s * 0.46f), s * 0.07f)
            }
            else -> {
                drawCircle(Color(0xFFEA4335), s / 2, c)
                drawRoundRect(w, Offset(s * 0.26f, s * 0.32f), Size(s * 0.48f, s * 0.36f), CornerRadius(s * 0.04f), style = Stroke(s * 0.05f))
                val p = Path().apply {
                    moveTo(s * 0.27f, s * 0.35f)
                    lineTo(s * 0.5f, s * 0.54f)
                    lineTo(s * 0.73f, s * 0.35f)
                }
                drawPath(p, w, style = Stroke(s * 0.05f))
            }
        }
    }
}
