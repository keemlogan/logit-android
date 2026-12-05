package com.logit.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.util.TypedValue
import androidx.core.content.ContextCompat
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.logit.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.tan

object CardMap {
    fun fitZoom(south: Double, west: Double, north: Double, east: Double, widthDp: Float, heightDp: Float): Float {
        val lngSpan = if (east >= west) east - west else (360.0 + east - west)
        val latRadNorth = Math.toRadians(north)
        val latRadSouth = Math.toRadians(south)
        val yNorth = ln(tan(Math.PI / 4.0 + latRadNorth / 2.0))
        val ySouth = ln(tan(Math.PI / 4.0 + latRadSouth / 2.0))
        val latSpanY = yNorth - ySouth

        if (lngSpan <= 0.0 || latSpanY <= 0.0 || (north == south && east == west)) {
            return 16f
        }

        val lngZoom = log2(widthDp * 360.0 / (256.0 * lngSpan))
        val latZoom = log2(heightDp * 2.0 * Math.PI / (256.0 * latSpanY))

        val minZoom = min(lngZoom, latZoom)
        val zoom = (floor(minZoom * 2.0) / 2.0).toFloat()
        return zoom.coerceIn(3f, 17f)
    }

    fun photoPin(context: Context, bitmap: Bitmap, number: Int): BitmapDescriptor {
        val density = context.resources.displayMetrics.density
        val canvasSize = (40f * density).toInt()
        val outBitmap = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)

        val cx = 20f * density
        val cy = 20f * density
        val photoRadius = 16f * density
        val borderWidth = 2f * density
        val totalRadius = photoRadius + borderWidth

        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, totalRadius, whitePaint)

        val scaledBitmap = Bitmap.createScaledBitmap(bitmap, (photoRadius * 2).toInt(), (photoRadius * 2).toInt(), true)
        val shader = android.graphics.BitmapShader(scaledBitmap, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
        }
        canvas.save()
        canvas.translate(cx - photoRadius, cy - photoRadius)
        canvas.drawCircle(photoRadius, photoRadius, photoRadius, photoPaint)
        canvas.restore()

        val badgeRadius = 7.5f * density
        val badgeCx = cx + photoRadius * 0.707f
        val badgeCy = cy + photoRadius * 0.707f

        val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.amber)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(badgeCx, badgeCy, badgeRadius, amberPaint)

        val navyStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.navy)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
        }
        canvas.drawCircle(badgeCx, badgeCy, badgeRadius, navyStrokePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.navy)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10f, context.resources.displayMetrics)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val textBounds = android.graphics.Rect()
        val textStr = number.toString()
        textPaint.getTextBounds(textStr, 0, textStr.length, textBounds)
        val textY = badgeCy + (textBounds.height() / 2f) - textBounds.bottom
        canvas.drawText(textStr, badgeCx, textY, textPaint)

        return BitmapDescriptorFactory.fromBitmap(outBitmap)
    }

    suspend fun loadBitmapWithCoil(context: Context, data: Any?, sizeDp: Float): Bitmap? {
        if (data == null) return null
        return withContext(Dispatchers.IO) {
            val density = context.resources.displayMetrics.density
            val sizePx = (sizeDp * density).toInt()
            try {
                val request = ImageRequest.Builder(context)
                    .data(data)
                    .size(sizePx, sizePx)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request)
                val drawable = (result as? SuccessResult)?.drawable ?: return@withContext null
                if (drawable is BitmapDrawable) {
                    drawable.bitmap
                } else {
                    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bitmap
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }
    }
}
