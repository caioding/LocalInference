package com.example.localinference.infer

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import org.pytorch.IValue
import org.pytorch.LiteModuleLoader
import org.pytorch.Module
import org.pytorch.Tensor
import java.io.File
import java.io.FileOutputStream

class PytorchRunner(private val context: Context) {

    private val cache = mutableMapOf<String, Module>()

    private fun module(assetPath: String): Module = cache.getOrPut(assetPath) {
        // PyTorch Mobile requires a real file path; copy from assets on first use.
        val target = File(context.filesDir, assetPath.substringAfterLast('/'))
        if (!target.exists() || target.length() == 0L) {
            context.assets.open(assetPath).use { input ->
                FileOutputStream(target).use { out -> input.copyTo(out) }
            }
        }
        LiteModuleLoader.load(target.absolutePath)
    }

    fun run(spec: ModelSpec, bitmap: Bitmap): InferenceResult {
        val resized = Preprocess.resize(bitmap, spec.inputSize)
        val mod = try {
            module(spec.ptlAsset)
        } catch (t: Throwable) {
            return InferenceResult(spec.key, Runtime.PYTORCH,
                count = -1, countMethod = spec.countMethod, processTimeMs = 0,
                error = "load failed: ${t.message}")
        }
        val start = SystemClock.elapsedRealtime()
        val count = try {
            when (spec.decoder) {
                DecoderKind.IMAGENET_TOPK -> runImagenet(mod, resized, spec)
                DecoderKind.SSD_TFLITE -> runSsdLike(mod, resized, spec)
                DecoderKind.YOLO -> runYolo(mod, resized, spec)
            }
        } catch (t: Throwable) {
            return InferenceResult(spec.key, Runtime.PYTORCH,
                count = -1, countMethod = spec.countMethod,
                processTimeMs = SystemClock.elapsedRealtime() - start,
                error = "run failed: ${t.message}")
        }
        val elapsed = SystemClock.elapsedRealtime() - start
        return InferenceResult(spec.key, Runtime.PYTORCH, count, spec.countMethod, elapsed)
    }

    private fun nchwTensor(bitmap: Bitmap, spec: ModelSpec): Tensor {
        val data = Preprocess.toNCHWFloatArray(bitmap, spec.normalize)
        return Tensor.fromBlob(
            data,
            longArrayOf(1, 3, spec.inputSize.toLong(), spec.inputSize.toLong())
        )
    }

    private fun runImagenet(mod: Module, bitmap: Bitmap, spec: ModelSpec): Int {
        val input = nchwTensor(bitmap, spec)
        val output = mod.forward(IValue.from(input)).toTensor()
        val logits = output.dataAsFloatArray
        return Postprocess.decodeImagenetTopK(logits, AssetLabels.imagenetPersonIndices(context))
    }

    private fun runYolo(mod: Module, bitmap: Bitmap, spec: ModelSpec): Int {
        val input = nchwTensor(bitmap, spec)
        val output = mod.forward(IValue.from(input)).toTensor()
        // Expected shape [1, 84, N] like TFLite. dataAsFloatArray is row-major.
        val shape = output.shape()
        val channels = shape[1].toInt()
        val anchors = shape[2].toInt()
        return Postprocess.decodeYolo(output.dataAsFloatArray, channels, anchors)
    }

    /**
     * Torchvision SSDLite-MobileNetV3 returns a tuple/dict per image.
     * After lite export it is commonly scripted to return (boxes, scores, labels).
     */
    private fun runSsdLike(mod: Module, bitmap: Bitmap, spec: ModelSpec): Int {
        val input = nchwTensor(bitmap, spec)
        val result = mod.forward(IValue.from(input))
        val tuple = result.toTuple()
        val scores = tuple[1].toTensor().dataAsFloatArray
        val labels = tuple[2].toTensor().dataAsLongArray
        var count = 0
        for (i in scores.indices) {
            if (scores[i] >= 0.35f && labels[i].toInt() == 1 /* COCO person */) count++
        }
        return count
    }

    fun close() {
        cache.values.forEach { runCatching { it.destroy() } }
        cache.clear()
    }
}
