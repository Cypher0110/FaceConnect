package com.faceconnect.app.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import androidx.camera.core.ImageProxy

/** Image helpers for the face scan. Everything here stays in memory — nothing is saved to disk. */
object FaceImageUtils {

    /** Camera frame as an upright bitmap (not mirrored), matching ML Kit's bounding-box coordinates. */
    fun uprightBitmap(image: ImageProxy, rotationDegrees: Int): Bitmap {
        val raw = image.toBitmap()
        if (rotationDegrees == 0) return raw
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }

    /** Face crop with some padding around the detected box. */
    fun cropFace(frame: Bitmap, box: Rect, padding: Float = 0.25f, minSize: Int = 64): Bitmap? {
        val padX = (box.width() * padding).toInt()
        val padY = (box.height() * padding).toInt()
        val left = (box.left - padX).coerceAtLeast(0)
        val top = (box.top - padY).coerceAtLeast(0)
        val right = (box.right + padX).coerceAtMost(frame.width)
        val bottom = (box.bottom + padY).coerceAtMost(frame.height)
        if (right - left < minSize || bottom - top < minSize) return null
        return Bitmap.createBitmap(frame, left, top, right - left, bottom - top)
    }

    /**
     * Sharpness score = variance of the Laplacian on a 128-px-wide grayscale copy.
     * Low values mean a blurry image (motion or out of focus).
     */
    fun sharpness(bitmap: Bitmap): Double {
        val w = 128
        val h = (w.toFloat() * bitmap.height / bitmap.width).toInt().coerceAtLeast(16)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = IntArray(w * h) { i ->
            val c = pixels[i]
            ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        }
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val lap = (4 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]).toDouble()
                sum += lap
                sumSq += lap * lap
                n++
            }
        }
        if (n == 0) return 0.0
        val mean = sum / n
        return sumSq / n - mean * mean
    }

    /** Small mirrored (selfie-style) preview shown in the sign-up circle. Kept in memory only. */
    fun selfieThumbnail(crop: Bitmap): Bitmap {
        val scale = 320f / maxOf(crop.width, crop.height)
        val matrix = Matrix().apply { postScale(-scale, scale) }
        return Bitmap.createBitmap(crop, 0, 0, crop.width, crop.height, matrix, true)
    }

    /** Enlarges a small crop so its longer side is at least [size] px (never shrinks). */
    fun upscaleTo(bitmap: Bitmap, size: Int): Bitmap {
        val longer = maxOf(bitmap.width, bitmap.height)
        if (longer >= size) return bitmap
        val scale = size.toFloat() / longer
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true
        )
    }

    /** Small un-mirrored preview (rear camera). Kept in memory only. */
    fun plainThumbnail(crop: Bitmap): Bitmap {
        val scale = 320f / maxOf(crop.width, crop.height)
        return Bitmap.createScaledBitmap(
            crop, (crop.width * scale).toInt().coerceAtLeast(1), (crop.height * scale).toInt().coerceAtLeast(1), true
        )
    }

    /** Average brightness (0–255) of the frame, sampled from the luminance (Y) plane. */
    fun meanLuma(image: ImageProxy): Int {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        var sum = 0L
        var n = 0
        var y = 0
        while (y < image.height) {
            var x = 0
            while (x < image.width) {
                sum += buffer.get(y * rowStride + x * pixelStride).toInt() and 0xFF
                n++
                x += 16
            }
            y += 16
        }
        return if (n == 0) 0 else (sum / n).toInt()
    }
}
