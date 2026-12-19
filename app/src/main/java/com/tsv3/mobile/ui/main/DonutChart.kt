package com.tsv3.mobile.ui.main

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/** Круговая диаграмма завершённых/просроченных без внешних библиотек. */
class DonutChart @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {
    private var segments = listOf<Pair<Float, Int>>()
    private var centerText = ""

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8EEFC")
        textAlign = Paint.Align.CENTER
        textSize = 38f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    fun set(values: List<Pair<Float, Int>>, center: String) {
        segments = values
        centerText = center
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) - 16f) / 2f
        paint.strokeWidth = radius * 0.34f
        val box = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val total = segments.sumOf { it.first.toDouble() }.toFloat()
        if (total <= 0f) {
            paint.color = Color.parseColor("#26355A")
            canvas.drawArc(box, 0f, 360f, false, paint)
        } else {
            var start = -90f
            segments.forEach { (value, color) ->
                val sweep = value / total * 360f
                paint.color = color
                canvas.drawArc(box, start + 1f, (sweep - 2f).coerceAtLeast(0.5f), false, paint)
                start += sweep
            }
        }
        val fm = textPaint.fontMetrics
        canvas.drawText(centerText, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
    }
}
