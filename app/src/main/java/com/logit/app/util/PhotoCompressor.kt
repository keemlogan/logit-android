package com.logit.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object PhotoCompressor {

    fun targetSize(width: Int, height: Int, max: Int = 1600): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= max || longest <= 0) {
            return Pair(width, height)
        }
        val scale = max.toFloat() / longest
        val targetWidth = (width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (height * scale).toInt().coerceAtLeast(1)
        return Pair(targetWidth, targetHeight)
    }

    suspend fun compress(context: Context, uri: Uri, max: Int = 1600): ByteArray = withContext(Dispatchers.IO) {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        val inputStream1 = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open input stream for uri: $uri")
        inputStream1.use { inputStream ->
            BitmapFactory.decodeStream(inputStream, null, options)
        }

        val rawWidth = options.outWidth
        val rawHeight = options.outHeight

        var inSampleSize = 1
        var halfW = rawWidth / 2
        var halfH = rawHeight / 2
        while (halfW / inSampleSize >= max && halfH / inSampleSize >= max) {
            inSampleSize *= 2
        }

        options.inJustDecodeBounds = false
        options.inSampleSize = inSampleSize
        val inputStream2 = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open input stream for uri: $uri")
        val decodedBitmap = inputStream2.use { inputStream ->
            BitmapFactory.decodeStream(inputStream, null, options)
        } ?: throw IllegalArgumentException("Could not decode bitmap for uri: $uri")

        val rotation = context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val exif = ExifInterface(inputStream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0

        val rotatedBitmap = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val rot = Bitmap.createBitmap(decodedBitmap, 0, 0, decodedBitmap.width, decodedBitmap.height, matrix, true)
            if (rot !== decodedBitmap) {
                decodedBitmap.recycle()
            }
            rot
        } else {
            decodedBitmap
        }

        val (targetW, targetH) = targetSize(rotatedBitmap.width, rotatedBitmap.height, max)
        val finalBitmap = if (targetW != rotatedBitmap.width || targetH != rotatedBitmap.height) {
            val scaled = Bitmap.createScaledBitmap(rotatedBitmap, targetW, targetH, true)
            if (scaled !== rotatedBitmap) {
                rotatedBitmap.recycle()
            }
            scaled
        } else {
            rotatedBitmap
        }

        val outputStream = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        if (finalBitmap !== decodedBitmap && finalBitmap !== rotatedBitmap) {
            finalBitmap.recycle()
        }
        outputStream.toByteArray()
    }
}
