package com.logit.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.gms.maps.model.RoundCap
import com.logit.app.R
import com.logit.app.data.model.GeoPoint

fun GeoPoint.toLatLng(): LatLng = LatLng(lat, lng)

object MapStyle {
    fun routeLine(context: Context, points: List<GeoPoint>): PolylineOptions {
        val density = context.resources.displayMetrics.density
        return PolylineOptions()
            .addAll(points.map { it.toLatLng() })
            .color(ContextCompat.getColor(context, R.color.navy))
            .width(5f * density)
            .startCap(RoundCap())
            .endCap(RoundCap())
            .jointType(JointType.ROUND)
    }

    fun spotPin(context: Context, number: Int): BitmapDescriptor {
        val density = context.resources.displayMetrics.density
        val size = (26f * density).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = size / 2f
        val cy = size / 2f
        val radius = size / 2f

        // Outer white ring (2.5dp)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, radius, whitePaint)

        // Navy ring
        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.navy)
            style = Paint.Style.FILL
        }
        val navyRadius = radius - (2.5f * density)
        canvas.drawCircle(cx, cy, navyRadius, navyPaint)

        // Amber centre
        val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.amber)
            style = Paint.Style.FILL
        }
        val amberRadius = navyRadius - (2f * density)
        canvas.drawCircle(cx, cy, amberRadius, amberPaint)

        // Bold navy 11sp number
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.navy)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, context.resources.displayMetrics)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val textBounds = android.graphics.Rect()
        val textStr = number.toString()
        textPaint.getTextBounds(textStr, 0, textStr.length, textBounds)
        val textY = cy + (textBounds.height() / 2f) - textBounds.bottom

        canvas.drawText(textStr, cx, textY, textPaint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    fun meDot(context: Context): BitmapDescriptor {
        val density = context.resources.displayMetrics.density
        val size = (18f * density).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = size / 2f
        val cy = size / 2f
        val radius = size / 2f

        // Outer white ring (3dp)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, radius, whitePaint)

        // Inner navy dot
        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.navy)
            style = Paint.Style.FILL
        }
        val navyRadius = radius - (3f * density)
        canvas.drawCircle(cx, cy, navyRadius, navyPaint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    fun draggablePin(context: Context): BitmapDescriptor {
        val density = context.resources.displayMetrics.density
        val sizePx = (28f * density).toInt()
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.save()
        canvas.translate(2f * density, 2f * density)
        canvas.scale(density, density)

        val path = android.graphics.Path().apply {
            moveTo(12f, 1f)
            cubicTo(6.5f, 1f, 2f, 5.5f, 2f, 11f)
            cubicTo(2f, 16.5f, 12f, 24f, 12f, 24f)
            cubicTo(12f, 24f, 22f, 16.5f, 22f, 11f)
            cubicTo(22f, 5.5f, 17.5f, 1f, 12f, 1f)
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.amber)
            style = Paint.Style.FILL
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.navy)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }

        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)

        canvas.restore()

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}
