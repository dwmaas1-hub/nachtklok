package nl.nachtklok

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/**
 * Tekent tijd als klassieke 7-segment LED-cijfers.
 * Ondersteunde tekens: 0-9, ':' en ' ' (leeg cijfer).
 */
class SegmentView(context: Context) : View(context) {

    var text: String = "88:88"
        set(v) { if (field != v) { field = v; requestLayout(); invalidate() } }
    var colonVisible = true
        set(v) { if (field != v) { field = v; invalidate() } }
    var showGhost = false
        set(v) { field = v; invalidate() }
    var color: Int = Color.rgb(255, 42, 26)
        set(v) {
            field = v
            onPaint.color = v
            ghostPaint.color = Color.argb(34, Color.red(v), Color.green(v), Color.blue(v))
            invalidate()
        }

    private val onPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    init { color = color }

    // Verhoudingen, uitgedrukt in "cijferbreedtes"
    private val digitH = 1.75f       // hoogte t.o.v. breedte
    private val colonW = 0.45f
    private val spacing = 0.22f
    private val skew = -0.07f        // lichte schuinstand zoals echte LED-klokken

    /** Breedte/hoogte-verhouding van de huidige tekst, handig om de view te schalen. */
    fun aspectRatio(): Float = unitsWide() / digitH

    private fun unitsWide(): Float {
        var w = 0f
        text.forEachIndexed { i, c ->
            w += if (c == ':') colonW else 1f
            if (i < text.length - 1) w += spacing
        }
        return w + digitH * -skew // ruimte voor schuinstand
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = (w / aspectRatio()).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val units = unitsWide()
        val unit = minOf(width / units, height / digitH)
        val dw = unit
        val dh = unit * digitH
        val totalW = units * unit
        var x = (width - totalW) / 2f + dh * -skew
        val y = (height - dh) / 2f

        canvas.save()
        canvas.skew(skew, 0f)
        canvas.translate(-skew * y, 0f) // corrigeer skew-verschuiving t.o.v. bovenkant
        canvas.translate(0f, 0f)

        text.forEach { c ->
            when (c) {
                ':' -> {
                    drawColon(canvas, x, y, colonW * unit, dh)
                    x += colonW * unit
                }
                else -> {
                    drawDigit(canvas, c, x, y, dw, dh)
                    x += dw
                }
            }
            x += spacing * unit
        }
        canvas.restore()
    }

    private fun drawColon(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val r = w * 0.32f
        val cx = x + w / 2f
        val p = if (colonVisible) onPaint else ghostPaint
        if (!colonVisible && !showGhost) return
        c.drawRect(cx - r, y + h * 0.30f - r, cx + r, y + h * 0.30f + r, p)
        c.drawRect(cx - r, y + h * 0.70f - r, cx + r, y + h * 0.70f + r, p)
    }

    // Segmenten: bit 0..6 = a b c d e f g
    private val masks = mapOf(
        '0' to 0b0111111, '1' to 0b0000110, '2' to 0b1011011, '3' to 0b1001111,
        '4' to 0b1100110, '5' to 0b1101101, '6' to 0b1111101, '7' to 0b0000111,
        '8' to 0b1111111, '9' to 0b1101111, ' ' to 0
    )

    private fun drawDigit(c: Canvas, ch: Char, x: Float, y: Float, w: Float, h: Float) {
        val mask = masks[ch] ?: 0
        val t = w * 0.16f        // dikte segment
        val gap = t * 0.12f      // kleine spleet tussen segmenten
        val half = t / 2f

        val xl = x + half
        val xr = x + w - half
        val yt = y + half
        val ym = y + h / 2f
        val yb = y + h - half

        for (seg in 0..6) {
            val on = mask and (1 shl seg) != 0
            if (!on && !showGhost) continue
            val paint = if (on) onPaint else ghostPaint
            when (seg) {
                0 -> hSeg(c, xl + gap, xr - gap, yt, t, paint)  // a
                1 -> vSeg(c, xr, yt + gap, ym - gap, t, paint)  // b
                2 -> vSeg(c, xr, ym + gap, yb - gap, t, paint)  // c
                3 -> hSeg(c, xl + gap, xr - gap, yb, t, paint)  // d
                4 -> vSeg(c, xl, ym + gap, yb - gap, t, paint)  // e
                5 -> vSeg(c, xl, yt + gap, ym - gap, t, paint)  // f
                6 -> hSeg(c, xl + gap, xr - gap, ym, t, paint)  // g
            }
        }
    }

    private fun hSeg(c: Canvas, x0: Float, x1: Float, y: Float, t: Float, p: Paint) {
        val h = t / 2f
        path.reset()
        path.moveTo(x0, y)
        path.lineTo(x0 + h, y - h)
        path.lineTo(x1 - h, y - h)
        path.lineTo(x1, y)
        path.lineTo(x1 - h, y + h)
        path.lineTo(x0 + h, y + h)
        path.close()
        c.drawPath(path, p)
    }

    private fun vSeg(c: Canvas, x: Float, y0: Float, y1: Float, t: Float, p: Paint) {
        val h = t / 2f
        path.reset()
        path.moveTo(x, y0)
        path.lineTo(x + h, y0 + h)
        path.lineTo(x + h, y1 - h)
        path.lineTo(x, y1)
        path.lineTo(x - h, y1 - h)
        path.lineTo(x - h, y0 + h)
        path.close()
        c.drawPath(path, p)
    }
}
