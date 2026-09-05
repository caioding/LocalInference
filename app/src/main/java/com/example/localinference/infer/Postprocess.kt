package com.example.localinference.infer

import kotlin.math.max
import kotlin.math.min

/** Person class index in COCO and most YOLO COCO checkpoints. */
private const val COCO_PERSON_INDEX = 0
private const val DETECTION_CONF_THRESHOLD = 0.35f
private const val NMS_IOU_THRESHOLD = 0.5f

private data class Box(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float, val score: Float,
)

object Postprocess {

    /**
     * SSD-MobileNetV2 TFLite (TF Hub) outputs:
     * 0: boxes  [1, N, 4]  float
     * 1: classes [1, N]    float (0-based, person == 0)
     * 2: scores [1, N]     float
     * 3: numDetections [1] float
     */
    fun decodeSsd(
        classes: FloatArray,
        scores: FloatArray,
        numDetections: Int,
    ): Int {
        var count = 0
        val n = min(numDetections, scores.size)
        for (i in 0 until n) {
            if (classes[i].toInt() == COCO_PERSON_INDEX && scores[i] >= DETECTION_CONF_THRESHOLD) {
                count++
            }
        }
        return count
    }

    /**
     * YOLOv8/v12 TFLite output is typically [1, 84, N] where
     * 84 = 4 (cx, cy, w, h) + 80 class scores. Pass the flattened buffer.
     */
    fun decodeYolo(raw: FloatArray, channels: Int, numAnchors: Int): Int {
        val classCount = channels - 4
        val candidates = ArrayList<Box>()
        for (i in 0 until numAnchors) {
            val personScore = raw[(4 + COCO_PERSON_INDEX) * numAnchors + i]
            if (personScore < DETECTION_CONF_THRESHOLD) continue
            var bestOther = 0f
            for (c in 0 until classCount) {
                if (c == COCO_PERSON_INDEX) continue
                val s = raw[(4 + c) * numAnchors + i]
                if (s > bestOther) bestOther = s
            }
            if (bestOther > personScore) continue
            val cx = raw[i]
            val cy = raw[numAnchors + i]
            val w = raw[2 * numAnchors + i]
            val h = raw[3 * numAnchors + i]
            candidates += Box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, personScore)
        }
        return nms(candidates).size
    }

    private fun nms(boxes: List<Box>): List<Box> {
        val sorted = boxes.sortedByDescending { it.score }.toMutableList()
        val kept = ArrayList<Box>()
        while (sorted.isNotEmpty()) {
            val top = sorted.removeAt(0)
            kept += top
            sorted.removeAll { iou(top, it) > NMS_IOU_THRESHOLD }
        }
        return kept
    }

    private fun iou(a: Box, b: Box): Float {
        val ix1 = max(a.x1, b.x1); val iy1 = max(a.y1, b.y1)
        val ix2 = min(a.x2, b.x2); val iy2 = min(a.y2, b.y2)
        val iw = max(0f, ix2 - ix1); val ih = max(0f, iy2 - iy1)
        val inter = iw * ih
        val areaA = max(0f, a.x2 - a.x1) * max(0f, a.y2 - a.y1)
        val areaB = max(0f, b.x2 - b.x1) * max(0f, b.y2 - b.y1)
        val union = areaA + areaB - inter
        return if (union <= 0f) 0f else inter / union
    }

    /** ImageNet top-k: 1 if any top-k class is in [personIndices], else 0. */
    fun decodeImagenetTopK(
        logits: FloatArray,
        personIndices: Set<Int>,
        k: Int = 5,
    ): Int {
        val idx = (logits.indices).sortedByDescending { logits[it] }.take(k)
        return if (idx.any { it in personIndices }) 1 else 0
    }
}
