package com.example.localinference.infer

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class TfliteRunner(private val context: Context) {

    private val cache = mutableMapOf<String, Interpreter>()

    private fun interpreter(assetPath: String): Interpreter = cache.getOrPut(assetPath) {
        val fd = context.assets.openFd(assetPath)
        val input: MappedByteBuffer = FileInputStream(fd.fileDescriptor).use { fis ->
            fis.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        }
        val opts = Interpreter.Options().apply {
            setNumThreads(java.lang.Runtime.getRuntime().availableProcessors().coerceAtMost(4))
            setUseNNAPI(true)
        }
        Interpreter(input, opts)
    }

    fun run(spec: ModelSpec, bitmap: Bitmap): InferenceResult {
        val resized = Preprocess.resize(bitmap, spec.inputSize)
        val tflite = try {
            interpreter(spec.tfliteAsset)
        } catch (t: Throwable) {
            return InferenceResult(spec.key, com.example.localinference.infer.Runtime.TFLITE,
                count = -1, countMethod = spec.countMethod, processTimeMs = 0,
                error = "load failed: ${t.message}")
        }

        val start = SystemClock.elapsedRealtime()
        val count = try {
            when (spec.decoder) {
                DecoderKind.IMAGENET_TOPK -> runImagenet(tflite, resized, spec)
                DecoderKind.SSD_TFLITE -> runSsd(tflite, resized)
                DecoderKind.YOLO -> runYolo(tflite, resized, spec)
            }
        } catch (t: Throwable) {
            return InferenceResult(spec.key, com.example.localinference.infer.Runtime.TFLITE,
                count = -1, countMethod = spec.countMethod,
                processTimeMs = SystemClock.elapsedRealtime() - start,
                error = "run failed: ${t.message}")
        }
        val elapsed = SystemClock.elapsedRealtime() - start
        return InferenceResult(spec.key, com.example.localinference.infer.Runtime.TFLITE,
            count, spec.countMethod, elapsed)
    }

    private fun runImagenet(tflite: Interpreter, bitmap: Bitmap, spec: ModelSpec): Int {
        val input = Preprocess.toFloatBufferNHWC(bitmap, spec.normalize)
        val outShape = tflite.getOutputTensor(0).shape() // [1, 1000]
        val out = Array(outShape[0]) { FloatArray(outShape[1]) }
        tflite.run(input, out)
        return Postprocess.decodeImagenetTopK(out[0], AssetLabels.imagenetPersonIndices(context))
    }

    private fun runSsd(tflite: Interpreter, bitmap: Bitmap): Int {
        val input = Preprocess.toUint8BufferNHWC(bitmap)
        val nMax = tflite.getOutputTensor(0).shape()[1]
        val boxes = Array(1) { Array(nMax) { FloatArray(4) } }
        val classes = Array(1) { FloatArray(nMax) }
        val scores = Array(1) { FloatArray(nMax) }
        val num = FloatArray(1)
        val outputs = mapOf(
            0 to boxes, 1 to classes, 2 to scores, 3 to num
        )
        tflite.runForMultipleInputsOutputs(arrayOf<Any>(input), outputs)
        return Postprocess.decodeSsd(classes[0], scores[0], num[0].toInt())
    }

    private fun runYolo(tflite: Interpreter, bitmap: Bitmap, spec: ModelSpec): Int {
        val input = Preprocess.toFloatBufferNHWC(bitmap, spec.normalize)
        val shape = tflite.getOutputTensor(0).shape() // [1, 84, N]
        val channels = shape[1]
        val anchors = shape[2]
        val out = Array(1) { Array(channels) { FloatArray(anchors) } }
        tflite.run(input, out)
        val flat = FloatArray(channels * anchors)
        for (c in 0 until channels) {
            System.arraycopy(out[0][c], 0, flat, c * anchors, anchors)
        }
        return Postprocess.decodeYolo(flat, channels, anchors)
    }

    fun close() {
        cache.values.forEach { runCatching { it.close() } }
        cache.clear()
    }
}
