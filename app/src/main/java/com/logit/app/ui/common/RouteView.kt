package com.logit.app.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.logit.app.R
import com.logit.app.data.model.GeoPoint
import kotlin.math.cos

class RouteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var routePoints: List<GeoPoint> = emptyList()
    private var spotPoints: List<GeoPoint> = emptyList()

    private val navyColor = ContextCompat.getColor(context, R.color.navy)
    private val navySoftColor = ContextCompat.getColor(context, R.color.navy_soft)
    private val amberColor = ContextCompat.getColor(context, R.color.amber)

    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = navyColor
        style = Paint.Style.STROKE
        strokeWidth = 4f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val spotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amberColor
        style = Paint.Style.FILL
    }

    private val spotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = navyColor
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = navyColor
        textSize = 12f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    fun setRoute(route: List<GeoPoint>, spots: List<GeoPoint>) {
        routePoints = route
        spotPoints = spots
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val allPoints = routePoints + spotPoints
        if (allPoints.isEmpty()) {
            canvas.drawColor(navySoftColor)
            return
        }

        val lats = allPoints.map { it.lat }
        val meanLat = lats.average()
        val cosMeanLat = cos(Math.toRadians(meanLat))

        val routeProjected = routePoints.map { pt -> pt.lng * cosMeanLat to -pt.lat }
        val spotsProjected = spotPoints.map { pt -> pt.lng * cosMeanLat to -pt.lat }
        val allProjected = routeProjected + spotsProjected

        val minX = allProjected.minOf { it.first }
        val maxX = allProjected.maxOf { it.first }
        val minY = allProjected.minOf { it.second }
        val maxY = allProjected.maxOf { it.second }

        val dataWidth = if (maxX == minX) 1.0 else maxX - minX
        val dataHeight = if (maxY == minY) 1.0 else maxY - minY

        val paddingPx = 24f * resources.displayMetrics.density
        val availableWidth = width - 2 * paddingPx
        val availableHeight = height - 2 * paddingPx

        if (availableWidth <= 0 || availableHeight <= 0) {
            canvas.drawColor(navySoftColor)
            return
        }

        val scaleX = availableWidth / dataWidth
        val scaleY = availableHeight / dataHeight
        val scale = minOf(scaleX, scaleY)

        val contentWidth = dataWidth * scale
        val contentHeight = dataHeight * scale
        val offsetX = paddingPx + (availableWidth - contentWidth) / 2f
        val offsetY = paddingPx + (availableHeight - contentHeight) / 2f

        fun transform(x: Double, y: Double): Pair<Float, Float> {
            val px = (offsetX + (x - minX) * scale).toFloat()
            val py = (offsetY + (y - minY) * scale).toFloat()
            return Pair(px, py)
        }

        canvas.drawColor(navySoftColor)

        // Draw route line
        if (routeProjected.size >= 2) {
            val path = Path()
            routeProjected.forEachIndexed { index, pt ->
                val (px, py) = transform(pt.first, pt.second)
                if (index == 0) {
                    path.moveTo(px, py)
                } else {
                    path.lineTo(px, py)
                }
            }
            canvas.drawPath(path, routePaint)
        }

        // Draw spots
        spotsProjected.forEachIndexed { index, pt ->
            val (px, py) = transform(pt.first, pt.second)
            val radius = 10f * resources.displayMetrics.density
            canvas.drawCircle(px, py, radius, spotFillPaint)
            canvas.drawCircle(px, py, radius, spotStrokePaint)

            val text = (index + 1).toString()
            val fontMetrics = textPaint.fontMetrics
            val textY = py - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText(text, px, textY, textPaint)
        }
    }
}
