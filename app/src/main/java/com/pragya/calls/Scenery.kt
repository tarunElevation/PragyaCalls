package com.pragya.calls

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

private fun DrawScope.ridge(w: Float, h: Float, pts: List<Pair<Float, Float>>, c: Color) {
    val p = Path()
    p.moveTo(0f, h)
    for (q in pts) p.lineTo(q.first * w, q.second * h)
    p.lineTo(w, h)
    p.close()
    drawPath(p, c)
}

@Composable
fun SceneryAvatar(name: String, modifier: Modifier = Modifier) {
    val k = (name.hashCode() and 0x7fffffff) % 4
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (k) {
            0 -> {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF1B1040), Color(0xFFD6336C), Color(0xFFFFA94D))))
                drawCircle(Color(0xFFFFE08A), radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.58f))
                ridge(w, h, listOf(0f to 0.7f, 0.25f to 0.55f, 0.5f to 0.68f, 0.78f to 0.5f, 1f to 0.66f), Color(0xFF3A1F5C))
                ridge(w, h, listOf(0f to 0.82f, 0.3f to 0.7f, 0.6f to 0.84f, 1f to 0.74f), Color(0xFF170B2E))
            }
            1 -> {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF6EC1FF), Color(0xFFEAF7FF))))
                drawCircle(Color(0xFFFFF3B0), radius = w * 0.08f, center = Offset(w * 0.75f, h * 0.2f))
                ridge(w, h, listOf(0f to 0.6f, 0.3f to 0.38f, 0.55f to 0.58f, 0.8f to 0.36f, 1f to 0.55f), Color(0xFF7C9CB8))
                ridge(w, h, listOf(0f to 0.72f, 0.35f to 0.55f, 0.65f to 0.68f, 1f to 0.58f), Color(0xFF2E7D5B))
                val r = Path()
                r.moveTo(w * 0.46f, h * 0.66f); r.lineTo(w * 0.56f, h * 0.66f)
                r.lineTo(w * 0.95f, h); r.lineTo(w * 0.05f, h); r.close()
                drawPath(r, Color(0xFF4FB3E8))
                val r2 = Path()
                r2.moveTo(w * 0.49f, h * 0.7f); r2.lineTo(w * 0.53f, h * 0.7f)
                r2.lineTo(w * 0.6f, h); r2.lineTo(w * 0.4f, h); r2.close()
                drawPath(r2, Color(0x668ADBFF))
            }
            2 -> {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF0F2B3D), Color(0xFF3C8DAD))))
                ridge(w, h, listOf(0f to 0.5f, 0.3f to 0.3f, 0.7f to 0.35f, 1f to 0.45f), Color(0xFF1F5F5B))
                drawRect(Color(0xE6FFFFFF), topLeft = Offset(w * 0.42f, h * 0.3f), size = Size(w * 0.16f, h * 0.5f))
                ridge(w, h, listOf(0f to 0.25f, 0.42f to 0.3f, 0.42f to 1f), Color(0xFF123A2E))
                ridge(w, h, listOf(0.58f to 1f, 0.58f to 0.3f, 1f to 0.22f), Color(0xFF0E2E25))
                drawRect(Color(0xFF3FA7C9), topLeft = Offset(0f, h * 0.8f), size = Size(w, h * 0.2f))
                drawCircle(Color(0x59FFFFFF), radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.8f))
            }
            else -> {
                drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF050B26), Color(0xFF24407A))))
                for (s in listOf(0.2f to 0.15f, 0.4f to 0.28f, 0.65f to 0.12f, 0.85f to 0.3f, 0.3f to 0.4f))
                    drawCircle(Color.White, radius = w * 0.012f, center = Offset(w * s.first, h * s.second))
                drawCircle(Color(0xFFFFF6D5), radius = w * 0.09f, center = Offset(w * 0.7f, h * 0.25f))
                ridge(w, h, listOf(0f to 0.68f, 0.3f to 0.55f, 0.6f to 0.66f, 1f to 0.5f), Color(0xFF0E1A3D))
                drawRect(Color(0xFF16295A), topLeft = Offset(0f, h * 0.72f), size = Size(w, h * 0.28f))
                drawCircle(Color(0x59FFF6D5), radius = w * 0.06f, center = Offset(w * 0.7f, h * 0.85f))
            }
        }
    }
}
