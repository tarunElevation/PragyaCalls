package com.pragya.calls

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Decorative ring: the contact name runs around the content in rainbow colours. Not clickable. */
@Composable
fun NameRing(name: String, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val ringPx = with(density) { 22.dp.toPx() }
    val textPx = with(density) { 13.sp.toPx() }
    val unit = remember(name) { "  " + name.trim().ifEmpty { "PragyaCalls" } + "  \uD83C\uDF39" }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }
    val t = rememberInfiniteTransition(label = "ring")
    val phase by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label = "phase"
    )
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w > ringPx * 2 && h > ringPx * 2) {
                val inset = ringPx * 0.78f
                val path = android.graphics.Path()
                path.addRoundRect(RectF(inset, inset, w - inset, h - inset), 24f, 24f, android.graphics.Path.Direction.CW)
                val perim = 2f * ((w - 2 * inset) + (h - 2 * inset))
                paint.textSize = textPx
                val unitW = paint.measureText(unit)
                val count = (perim / unitW).toInt() + 3
                val text = unit.repeat(count)
                paint.shader = SweepGradient(
                    w / 2f, h / 2f,
                    intArrayOf(
                        0xFFFF5252.toInt(), 0xFFFFD740.toInt(), 0xFF69F0AE.toInt(),
                        0xFF40C4FF.toInt(), 0xFFB388FF.toInt(), 0xFFFF4081.toInt(), 0xFFFF5252.toInt()
                    ),
                    null
                )
                drawIntoCanvas {
                    it.nativeCanvas.drawTextOnPath(text, path, (phase - 1f) * unitW, 0f, paint)
                }
            }
        }
        Box(Modifier.padding(22.dp)) { content() }
    }
}
