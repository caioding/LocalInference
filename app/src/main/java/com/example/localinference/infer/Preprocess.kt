package com.example.localinference.infer

import android.graphics.Bitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder

object Preprocess {
    private val IMAGENET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val IMAGENET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    fun resize(bitmap: Bitmap, size: Int): Bitmap =
        Bitmap.createScaledBitmap(bitmap, size, size, true)

    /** NHWC float buffer with the requested normalization. */
    fun toFloatBufferNHWC(bitmap: Bitmap, normalize: Normalize): ByteBuffer {
        val w = bitmap.width
        val h = bitmap.height
        val buf = ByteBuffer.allocateDirect(4 * w * h * 3).order(ByteOrder.nativeOrder())
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (p in pixels) {
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            when (normalize) {
                Normalize.IMAGENET_FLOAT -> {
                    buf.putFloat((r - IMAGENET_MEAN[0]) / IMAGENET_STD[0])
                    buf.putFloat((g - IMAGENET_MEAN[1]) / IMAGENET_STD[1])
                    buf.putFloat((b - IMAGENET_MEAN[2]) / IMAGENET_STD[2])
                }
                Normalize.ZERO_ONE_FLOAT -> {
                    buf.putFloat(r); buf.putFloat(g); buf.putFloat(b)
                }
                Normalize.UINT8 -> error("Use toUint8BufferNHWC for UINT8 models")
            }
        }
        buf.rewind()
        return buf
    }

    fun toUint8BufferNHWC(bitmap: Bitmap): ByteBuffer {
        val w = bitmap.width
        val h = bitmap.height
        val buf = ByteBuffer.allocateDirect(w * h * 3).order(ByteOrder.nativeOrder())
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (p in pixels) {
            buf.put(((p shr 16) and 0xFF).toByte())
            buf.put(((p shr 8) and 0xFF).toByte())
            buf.put((p and 0xFF).toByte())
        }
        buf.rewind()
        return buf
    }

    /** NCHW float array for PyTorch Lite. */
    fun toNCHWFloatArray(bitmap: Bitmap, normalize: Normalize): FloatArray {
        val w = bitmap.width
        val h = bitmap.height
        val out = FloatArray(3 * w * h)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val planeSize = w * h
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            when (normalize) {
                Normalize.IMAGENET_FLOAT -> {
                    out[i] = (r - IMAGENET_MEAN[0]) / IMAGENET_STD[0]
                    out[planeSize + i] = (g - IMAGENET_MEAN[1]) / IMAGENET_STD[1]
                    out[2 * planeSize + i] = (b - IMAGENET_MEAN[2]) / IMAGENET_STD[2]
                }
                Normalize.ZERO_ONE_FLOAT, Normalize.UINT8 -> {
                    out[i] = r
                    out[planeSize + i] = g
                    out[2 * planeSize + i] = b
                }
            }
        }
        return out
    }
}
