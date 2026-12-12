package dev.padviewer.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

/** [Gfx] on android.graphics.Canvas. Paths and shaders are converted once and cached. */
class AndroidGfx : Gfx {
    lateinit var canvas: Canvas

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isSubpixelText = true
    }
    private val fm = Paint.FontMetrics()

    private fun path(p: VPath): Path = toPath(p)

    private fun shader(g: Grad): Shader {
        (g.nativeCache as? Shader)?.let { return it }
        val s = if (g.radial) {
            RadialGradient(g.x0, g.y0, g.r, g.colors, g.stops, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(g.x0, g.y0, g.x1, g.y1, g.colors, g.stops, Shader.TileMode.CLAMP)
        }
        g.nativeCache = s
        return s
    }

    override fun save() {
        canvas.save()
    }

    override fun restore() {
        canvas.restore()
    }

    override fun translate(dx: Float, dy: Float) = canvas.translate(dx, dy)

    override fun scale(sx: Float, sy: Float) = canvas.scale(sx, sy)

    override fun rotate(degrees: Float, px: Float, py: Float) = canvas.rotate(degrees, px, py)

    override fun clipRect(l: Float, t: Float, r: Float, b: Float) {
        canvas.clipRect(l, t, r, b)
    }

    override fun clipPath(p: VPath) {
        canvas.clipPath(path(p))
    }

    override fun fill(p: VPath, argb: Int) {
        fillPaint.shader = null
        fillPaint.color = argb
        canvas.drawPath(path(p), fillPaint)
    }

    override fun fill(p: VPath, g: Grad) {
        fillPaint.color = 0xFF000000.toInt()
        fillPaint.shader = shader(g)
        canvas.drawPath(path(p), fillPaint)
        fillPaint.shader = null
    }

    override fun stroke(p: VPath, argb: Int, width: Float) {
        strokePaint.color = argb
        strokePaint.strokeWidth = width
        canvas.drawPath(path(p), strokePaint)
    }

    override fun circle(cx: Float, cy: Float, r: Float, argb: Int) {
        fillPaint.shader = null
        fillPaint.color = argb
        canvas.drawCircle(cx, cy, r, fillPaint)
    }

    override fun ring(cx: Float, cy: Float, r: Float, argb: Int, width: Float) {
        strokePaint.color = argb
        strokePaint.strokeWidth = width
        canvas.drawCircle(cx, cy, r, strokePaint)
    }

    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, argb: Int, width: Float) {
        strokePaint.color = argb
        strokePaint.strokeWidth = width
        canvas.drawLine(x0, y0, x1, y1, strokePaint)
    }

    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val dst = RectF()

    override fun image(image: Any?, l: Float, t: Float, r: Float, b: Float) {
        val bmp = image as? Bitmap ?: return
        dst.set(l, t, r, b)
        canvas.drawBitmap(bmp, null, dst, imagePaint)
    }

    override fun text(s: String, cx: Float, cy: Float, size: Float, argb: Int, bold: Boolean) {
        textPaint.textSize = size
        textPaint.color = argb
        textPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textPaint.getFontMetrics(fm)
        canvas.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
    }

    companion object {
        /** VPath -> android.graphics.Path, cached on the VPath. */
        fun toPath(p: VPath): Path {
            (p.nativeCache as? Path)?.let { return it }
            val out = Path()
            out.fillType = if (p.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
            val pts = p.points()
            var k = 0
            for (i in 0 until p.opCount()) {
                when (p.opAt(i)) {
                    VPath.MOVE -> { out.moveTo(pts[k], pts[k + 1]); k += 2 }
                    VPath.LINE -> { out.lineTo(pts[k], pts[k + 1]); k += 2 }
                    VPath.QUAD -> { out.quadTo(pts[k], pts[k + 1], pts[k + 2], pts[k + 3]); k += 4 }
                    VPath.CUBIC -> {
                        out.cubicTo(pts[k], pts[k + 1], pts[k + 2], pts[k + 3], pts[k + 4], pts[k + 5])
                        k += 6
                    }
                    else -> out.close()
                }
            }
            p.nativeCache = out
            return out
        }
    }
}
