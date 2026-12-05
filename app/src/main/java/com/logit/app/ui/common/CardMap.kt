package com.logit.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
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
        val zoom = floor(minZoom).toFloat()
        return zoom.coerceIn(3f, 17f)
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
