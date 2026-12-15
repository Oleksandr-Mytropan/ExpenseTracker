package cz.expensetracker.expensetracker.ui.dashboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import cz.expensetracker.expensetracker.R

data class PieSlice(
    val label: String,
    val amount: Double,
    val color: Int
)

class ExpensePieChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var slices: List<PieSlice> = emptyList()
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.bg_screen)
    }
    private val rect = RectF()

    fun setData(newSlices: List<PieSlice>) {
        slices = newSlices
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = width.coerceAtMost(height) * 0.16f
        arcPaint.strokeWidth = stroke
        trackPaint.strokeWidth = stroke

        val pad = stroke / 2f + 8f
        val size = width.coerceAtMost(height).toFloat()
        val left = (width - size) / 2f + pad
        val top = (height - size) / 2f + pad
        rect.set(left, top, left + size - 2 * pad, top + size - 2 * pad)

        canvas.drawOval(rect, trackPaint)

        val total = slices.sumOf { it.amount }
        if (total <= 0.0) return

        var startAngle = -90f
        val gap = if (slices.size > 1) 4f else 0f
        slices.forEach { slice ->
            val rawSweep = ((slice.amount / total) * 360.0).toFloat()
            val sweep = (rawSweep - gap).coerceAtLeast(2f)
            arcPaint.color = slice.color
            canvas.drawArc(rect, startAngle, sweep, false, arcPaint)
            startAngle += rawSweep
        }
    }
}