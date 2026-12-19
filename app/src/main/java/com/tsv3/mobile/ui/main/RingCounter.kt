package com.tsv3.mobile.ui.main

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.tsv3.mobile.R

/** Круглый счётчик для главного экрана: дуга прогресса + значение внутри. */
class RingCounter @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {
    private var valueText = ""
    private var fraction = 0f
    private var caption = ""
    private var ringColor = Color.parseColor("#38BDF8")

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#26355A")
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8EEFC")
        textAlign = Paint.Align.CENTER
        textSize = 34f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#93A4C4")
        textAlign = Paint.Align.CENTER
        textSize = 20f
    }

    init {
        attrs?.let {
            val a = context.obtainStyledAttributes(it, R.styleable.RingCounter)
            caption = a.getString(R.styleable.RingCounter_ringCaption) ?: ""
            ringColor = a.getColor(R.styleable.RingCounter_ringColor, ringColor)
            a.recycle()
        }
        arcPaint.color = ringColor
    }

    fun set(text: String, fill: Float, captionText: String? = null) {
        valueText = text
        fraction = fill
        if (captionText != null) caption = captionText
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) - 12f) / 2f
        val stroke = 10f
        trackPaint.strokeWidth = stroke
        arcPaint.strokeWidth = stroke
        val box = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(box, 0f, 360f, false, trackPaint)
        canvas.drawArc(box, -90f, (fraction.coerceIn(0f, 1f) * 360f).coerceAtLeast(0.1f), false, arcPaint)
        val fm = textPaint.fontMetrics
        canvas.drawText(valueText, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
        if (caption.isNotBlank()) canvas.drawText(caption, cx, cy + radius * 0.62f, captionPaint)
    }
}
