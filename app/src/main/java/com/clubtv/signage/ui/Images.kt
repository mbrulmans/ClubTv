package com.clubtv.signage.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import kotlin.math.max
import kotlin.math.min

object Images {

    /** Decodes [file] at roughly [maxWidth] x [maxHeight] or a little more, to save memory. */
    fun decode(file: File, maxWidth: Int, maxHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth && bounds.outHeight / (sample * 2) >= maxHeight) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /**
     * Shrinks a logo to exactly [height] pixels, for drawing pixel for pixel without any further scaling.
     * A single bilinear step, or the GPU's filtering, reads only a few source pixels per screen pixel: shrinking 12
     * times made the logo's thin lines blurry. Halving repeatedly averages every source pixel (like area averaging),
     * and when the logo is shrunk a lot, its partly covered edge pixels are reinforced, so lines thinner than one
     * screen pixel stay visible instead of fading. Fully opaque areas are unchanged.
     */
    fun shrinkLogo(source: Bitmap, height: Int): Bitmap {
        val width = max(1, Math.round(source.width * height.toFloat() / source.height))
        val factor = source.height.toFloat() / height
        var current = source
        while (current.height / 2 >= height) {
            val half = Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true)
            if (current !== source) current.recycle()
            current = half
        }
        val sized = Bitmap.createScaledBitmap(current, width, height, true)
        if (current !== source && current !== sized) current.recycle()
        val boost = when {
            factor >= 6f -> 1.6f
            factor >= 3f -> 1.3f
            else -> return sized
        }
        val pixels = IntArray(width * height)
        sized.getPixels(pixels, 0, width, 0, 0, width, height)
        for (i in pixels.indices) {
            val c = pixels[i]
            val alpha = min(255, Math.round((c ushr 24) * boost))
            pixels[i] = (alpha shl 24) or (c and 0xFFFFFF)
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * Cuts the white or transparent margins around a logo, so the logo fills its tile.
     * The current sponsor images are squares with wide white margins (SPEC 4.4).
     */
    fun trimWhite(bitmap: Bitmap, threshold: Int = 235): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var left = w
        var top = h
        var right = -1
        var bottom = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                val c = pixels[y * w + x]
                if ((c ushr 24) < 16) continue
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                if (r > threshold && g > threshold && b > threshold) continue
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y
            }
        }
        if (right < 0) return bitmap
        val pad = (max(right - left, bottom - top) * 0.04f).toInt()
        left = max(0, left - pad)
        top = max(0, top - pad)
        right = min(w - 1, right + pad)
        bottom = min(h - 1, bottom + pad)
        return Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1)
    }
}
