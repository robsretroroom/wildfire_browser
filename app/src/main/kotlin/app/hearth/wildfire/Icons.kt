package app.hearth.wildfire

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Ic { LOCK, SHIELD, TABS, SEARCH, STAR, BACK, FORWARD, RELOAD, DESKTOP, SHARE, PLUS, GEAR, CLOSE, MASK, TEXT, CURSOR, MENU }

/** Line icons in a 24 by 24 grid, drawn in [color]. No icon font, no pictures: they follow the theme like the text. */
@Composable
fun Icon(ic: Ic, color: Color, size: Dp = 20.dp, filled: Boolean = false, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val st = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(vararg pts: Float): Path = Path().apply {
            moveTo(pts[0] * u, pts[1] * u)
            var i = 2
            while (i < pts.size) { lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }
        }
        fun line(vararg pts: Float) = drawPath(p(*pts), color, style = st)
        fun circle(cx: Float, cy: Float, r: Float) = drawCircle(color, r * u, Offset(cx * u, cy * u), style = st)
        fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
            drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u), style = st)
        when (ic) {
            Ic.LOCK -> { rect(5f, 11f, 14f, 10f, 2f); arcTop(color, u, st) }
            Ic.SHIELD -> {
                val path = p(12f, 3f, 20f, 6f, 20f, 12f).apply {
                    cubicTo(20f * u, 17f * u, 16.5f * u, 20f * u, 12f * u, 21f * u)
                    cubicTo(7.5f * u, 20f * u, 4f * u, 17f * u, 4f * u, 12f * u)
                    lineTo(4f * u, 6f * u); close()
                }
                if (filled) drawPath(path, color) else drawPath(path, color, style = st)
            }
            Ic.TABS -> { rect(3f, 7f, 13f, 13f, 3f); line(7f, 4f, 18f, 4f); line(20f, 6f, 20f, 16f) }
            Ic.SEARCH -> { circle(11f, 11f, 7f); line(20f, 20f, 16f, 16f) }
            Ic.STAR -> {
                val path = p(12f, 3f, 14.7f, 8.6f, 20.8f, 9.5f, 16.4f, 13.8f, 17.4f, 19.9f, 12f, 17f, 6.6f, 19.9f, 7.6f, 13.8f, 3.2f, 9.5f, 9.3f, 8.6f).apply { close() }
                if (filled) drawPath(path, color) else drawPath(path, color, style = st)
            }
            Ic.BACK -> line(15f, 5f, 8f, 12f, 15f, 19f)
            Ic.FORWARD -> line(9f, 5f, 16f, 12f, 9f, 19f)
            Ic.RELOAD -> {
                drawArc(color, -60f, 300f, false, Offset(4f * u, 4f * u), Size(16f * u, 16f * u), style = st)
                line(20f, 4f, 20f, 9f, 15f, 9f)
            }
            Ic.DESKTOP -> { rect(3f, 4f, 18f, 12f, 2f); line(8f, 20f, 16f, 20f); line(12f, 16f, 12f, 20f) }
            Ic.SHARE -> { line(12f, 15f, 12f, 3f); line(7f, 8f, 12f, 3f, 17f, 8f); line(5f, 13f, 5f, 19f, 19f, 19f, 19f, 13f) }
            Ic.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Ic.GEAR -> { circle(12f, 12f, 3.2f); circle(12f, 12f, 7.5f); for (a in 0 until 8) spoke(color, u, st, a * 45f) }
            Ic.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            Ic.MASK -> { rect(3f, 8f, 18f, 8f, 4f); circle(8.5f, 12f, 1.6f); circle(15.5f, 12f, 1.6f) }
            Ic.TEXT -> { line(4f, 19f, 9f, 5f, 14f, 19f); line(6f, 14f, 12f, 14f); line(16f, 19f, 18.5f, 12f, 21f, 19f) }
            Ic.MENU -> { line(4f, 7f, 20f, 7f); line(4f, 12f, 20f, 12f); line(4f, 17f, 20f, 17f) }
            Ic.CURSOR -> {
                val path = p(5f, 3f, 19f, 12f, 13f, 13.5f, 16.5f, 20f, 13.5f, 21.5f, 10f, 15f, 5f, 19f).apply { close() }
                drawPath(path, color)
            }
        }
    }
}

private fun DrawScope.arcTop(color: Color, u: Float, st: Stroke) =
    drawArc(color, 180f, 180f, false, Offset(8f * u, 5f * u), Size(8f * u, 12f * u), style = st)

private fun DrawScope.spoke(color: Color, u: Float, st: Stroke, deg: Float) {
    val r = Math.toRadians(deg.toDouble())
    val c = Math.cos(r).toFloat(); val s = Math.sin(r).toFloat()
    drawLine(color, Offset((12f + 7.5f * c) * u, (12f + 7.5f * s) * u), Offset((12f + 10f * c) * u, (12f + 10f * s) * u), st.width, StrokeCap.Round)
}
