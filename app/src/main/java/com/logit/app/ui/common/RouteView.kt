package com.logit.app.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.logit.app.R
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Segment
import com.logit.app.data.model.TransportMode
import kotlin.math.cos

class RouteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var routePoints: List<GeoPoint> = emptyList()
    private var spotPoints: List<GeoPoint> = emptyList()
    private var segments: List<Segment> = emptyList()

    private val navyColor = ContextCompat.getColor(context, R.color.navy)
    private val mapBgColor = ContextCompat.getColor(context, R.color.map_bg)
    private val amberColor = ContextCompat.getColor(context, R.color.amber)

    private val density = resources.displayMetrics.density

    fun setRoute(route: List<GeoPoint>, spots: List<GeoPoint>, segments: List<Segment> = emptyList()) {
        routePoints = route
        spotPoints = spots
        this.segments = segments
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val allPoints = routePoints + spotPoints
        if (allPoints.isEmpty()) {
            canvas.drawColor(mapBgColor)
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

        val paddingPx = 24f * density
        val availableWidth = width - 2 * paddingPx
        val availableHeight = height - 2 * paddingPx

        if (availableWidth <= 0 || availableHeight <= 0) {
            canvas.drawColor(mapBgColor)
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

        canvas.drawColor(mapBgColor)

        // Draw route segments or full route
        if (routeProjected.size >= 2) {
            if (segments.isEmpty()) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = navyColor
                    style = Paint.Style.STROKE
                    strokeWidth = 5f * density
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val path = Path()
                routeProjected.forEachIndexed { index, pt ->
                    val (px, py) = transform(pt.first, pt.second)
                    if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, paint)
            } else {
                for (seg in segments) {
                    val start = seg.from.coerceIn(0, routeProjected.size - 1)
                    val end = seg.to.coerceIn(0, routeProjected.size - 1)
                    if (start < end) {
                        val subProjected = routeProjected.subList(start, end + 1)
                        if (subProjected.size >= 2) {
                            val colorRes = TransportStyle.colorResForMode(seg.mode)
                            val color = ContextCompat.getColor(context, colorRes)
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                this.color = color
                                style = Paint.Style.STROKE
                                strokeWidth = 5f * density
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                            }
                            if (seg.mode == TransportMode.PLANE) {
                                paint.pathEffect = DashPathEffect(floatArrayOf(20f * density, 10f * density), 0f)
                            }
                            val path = Path()
                            subProjected.forEachIndexed { idx, pt ->
                                val (px, py) = transform(pt.first, pt.second)
                                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            canvas.drawPath(path, paint)
                        }
                    }
                }
            }
        }

        // Draw spots
        val spotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amberColor
            style = Paint.Style.FILL
        }

        val spotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 12f * density
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }

        spotsProjected.forEachIndexed { index, pt ->
            val (px, py) = transform(pt.first, pt.second)
            val radius = 10f * density
            canvas.drawCircle(px, py, radius, spotFillPaint)
            canvas.drawCircle(px, py, radius, spotStrokePaint)

            val text = (index + 1).toString()
            val fontMetrics = textPaint.fontMetrics
            val textY = py - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText(text, px, textY, textPaint)
        }
    }
}
