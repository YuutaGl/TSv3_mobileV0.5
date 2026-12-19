package com.tsv3.mobile.ui.main

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** Линейный график с заливкой — тренд заявок по месяцам. */
class TrendChart @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {
    private var values = listOf<Int>()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#223A66")
        style = Paint.Style.FILL
    }
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#26355A")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    fun set(data: List<Int>) { values = data; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 12f
        val w = width - pad * 2
        val h = height - pad * 2
        for (i in 0..3) {
            val y = pad + h * i / 3f
            canvas.drawLine(pad, y, pad + w, y, grid)
        }
        if (values.size < 2) return
        val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val step = w / (values.size - 1)
        val path = android.graphics.Path()
        values.forEachIndexed { i, v ->
            val x = pad + step * i
            val y = pad + h - (v.toFloat() / max) * h * 0.9f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val area = android.graphics.Path(path)
        area.lineTo(pad + w, pad + h)
        area.lineTo(pad, pad + h)
        area.close()
        canvas.drawPath(area, fill)
        canvas.drawPath(path, line)
    }
}
