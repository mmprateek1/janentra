package com.example.visionavi

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import java.util.Locale

class OverlayView(context: Context?, attrs: AttributeSet?) : View(context, attrs) {

    private var results: List<DetectionResult> = listOf()
    private var imageWidth: Int = 1
    private var imageHeight: Int = 1
    private val scaledRect = RectF()

    private val boxPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }

    private val colors = listOf(
        Color.GREEN, Color.CYAN, Color.YELLOW, Color.MAGENTA, 
        Color.parseColor("#FF5722"), Color.parseColor("#00BCD4"),
        Color.parseColor("#8BC34A"), Color.parseColor("#FFC107")
    )

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 40f
        style = Paint.Style.FILL
        isFakeBoldText = true
    }

    private val textBackgroundPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    fun setResults(results: List<DetectionResult>, imageWidth: Int, imageHeight: Int) {
        this.results = results
        this.imageWidth = imageWidth
        this.imageHeight = imageHeight
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val scaleX = width.toFloat() / imageWidth
        val scaleY = height.toFloat() / imageHeight

        for (result in results) {
            val rect = result.boundingBox
            scaledRect.set(
                rect.left * scaleX,
                rect.top * scaleY,
                rect.right * scaleX,
                rect.bottom * scaleY
            )
            
            val colorIndex = Math.abs(result.className.hashCode()) % colors.size
            val color = colors[colorIndex]
            boxPaint.color = color
            textBackgroundPaint.color = color
            
            canvas.drawRect(scaledRect, boxPaint)
            val label = "${result.className} ${String.format(Locale.US, "%.2f", result.score)}"
            
            val textWidth = textPaint.measureText(label)
            val textHeight = textPaint.textSize
            canvas.drawRect(
                scaledRect.left,
                scaledRect.top - textHeight,
                scaledRect.left + textWidth,
                scaledRect.top,
                textBackgroundPaint
            )
            canvas.drawText(label, scaledRect.left, scaledRect.top - 10f, textPaint)
        }
    }
}
