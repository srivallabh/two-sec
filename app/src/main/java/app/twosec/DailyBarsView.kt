package app.twosec

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors
import java.time.format.TextStyle
import java.util.Locale

/**
 * A small bar chart of pauses per day. Each bar's height is the day's pauses; the darker
 * part at the bottom is how many of those you skipped.
 */
class DailyBarsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var days: List<DayUsage> = emptyList()

    private val density = resources.displayMetrics.density
    private val pausedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.tide_light)
    }
    private val skippedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.tide)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@DailyBarsView, com.google.android.material.R.attr.colorOnSurfaceVariant)
        textSize = sp(12f)
        textAlign = Paint.Align.CENTER
    }
    private val countPaint = Paint(labelPaint).apply { textSize = sp(11f) }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@DailyBarsView, com.google.android.material.R.attr.colorOutlineVariant)
    }
    private val rect = RectF()

    private fun sp(value: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    fun setDays(days: List<DayUsage>) {
        this.days = days
        contentDescription = days.joinToString(". ") {
            resources.getString(
                R.string.stats_chart_day,
                it.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                it.paused, it.skipped,
            )
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = resolveSize((140 * density).toInt(), heightMeasureSpec)
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    override fun onDraw(canvas: Canvas) {
        if (days.isEmpty()) return
        val labelH = labelPaint.textSize + 6 * density
        val countH = countPaint.textSize + 4 * density
        val chartTop = paddingTop + countH
        val chartBottom = height - paddingBottom - labelH
        val chartH = chartBottom - chartTop
        val slot = (width - paddingLeft - paddingRight).toFloat() / days.size
        val barW = minOf(slot * 0.55f, 28 * density)
        val radius = 4 * density
        val max = days.maxOf { it.paused }.coerceAtLeast(1)

        days.forEachIndexed { i, day ->
            val cx = paddingLeft + slot * (i + 0.5f)
            val left = cx - barW / 2
            val right = cx + barW / 2
            if (day.paused == 0) {
                rect.set(left, chartBottom - 2 * density, right, chartBottom)
                canvas.drawRoundRect(rect, density, density, emptyPaint)
            } else {
                val top = chartBottom - chartH * day.paused / max
                rect.set(left, top, right, chartBottom)
                canvas.drawRoundRect(rect, radius, radius, pausedPaint)
                if (day.skipped > 0) {
                    val skipTop = chartBottom - chartH * day.skipped.coerceAtMost(day.paused) / max
                    rect.set(left, skipTop, right, chartBottom)
                    canvas.drawRoundRect(rect, radius, radius, skippedPaint)
                }
                canvas.drawText(day.paused.toString(), cx, top - 4 * density, countPaint)
            }
            val label = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
            canvas.drawText(label, cx, height - paddingBottom - 4 * density, labelPaint)
        }
    }
}
