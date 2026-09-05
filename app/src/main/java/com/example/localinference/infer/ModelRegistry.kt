package com.example.localinference.infer

enum class CountMethod { DETECTION, CLASSIFICATION_TOPK }

enum class Runtime { TFLITE, PYTORCH }

data class ModelSpec(
    val key: String,
    val displayName: String,
    val tfliteAsset: String,
    val ptlAsset: String,
    val inputSize: Int,
    val normalize: Normalize,
    val countMethod: CountMethod,
    val decoder: DecoderKind,
)

enum class Normalize { IMAGENET_FLOAT, ZERO_ONE_FLOAT, UINT8 }

enum class DecoderKind { YOLO, SSD_TFLITE, IMAGENET_TOPK }

object ModelRegistry {
    val ALL: List<ModelSpec> = listOf(
        ModelSpec(
            key = "resnet50",
            displayName = "ResNet50",
            tfliteAsset = "models/resnet50.tflite",
            ptlAsset = "models/resnet50.ptl",
            inputSize = 224,
            normalize = Normalize.IMAGENET_FLOAT,
            countMethod = CountMethod.CLASSIFICATION_TOPK,
            decoder = DecoderKind.IMAGENET_TOPK,
        ),
        ModelSpec(
            key = "resnet101",
            displayName = "ResNet101",
            tfliteAsset = "models/resnet101.tflite",
            ptlAsset = "models/resnet101.ptl",
            inputSize = 224,
            normalize = Normalize.IMAGENET_FLOAT,
            countMethod = CountMethod.CLASSIFICATION_TOPK,
            decoder = DecoderKind.IMAGENET_TOPK,
        ),
        ModelSpec(
            key = "yolov8s",
            displayName = "YOLOv8s",
            tfliteAsset = "models/yolov8s.tflite",
            ptlAsset = "models/yolov8s.ptl",
            inputSize = 640,
            normalize = Normalize.ZERO_ONE_FLOAT,
            countMethod = CountMethod.DETECTION,
            decoder = DecoderKind.YOLO,
        ),
        ModelSpec(
            key = "yolo12n",
            displayName = "YOLO12n",
            tfliteAsset = "models/yolo12n.tflite",
            ptlAsset = "models/yolo12n.ptl",
            inputSize = 640,
            normalize = Normalize.ZERO_ONE_FLOAT,
            countMethod = CountMethod.DETECTION,
            decoder = DecoderKind.YOLO,
        ),
        ModelSpec(
            key = "yolo12x",
            displayName = "YOLO12x",
            tfliteAsset = "models/yolo12x.tflite",
            ptlAsset = "models/yolo12x.ptl",
            inputSize = 640,
            normalize = Normalize.ZERO_ONE_FLOAT,
            countMethod = CountMethod.DETECTION,
            decoder = DecoderKind.YOLO,
        ),
        ModelSpec(
            key = "rtdetr_x",
            displayName = "RT-DETR-X",
            tfliteAsset = "models/rtdetr_x.tflite",
            ptlAsset = "models/rtdetr_x.ptl",
            inputSize = 640,
            normalize = Normalize.ZERO_ONE_FLOAT,
            countMethod = CountMethod.DETECTION,
            decoder = DecoderKind.YOLO,
        ),
    )
}

data class InferenceResult(
    val model: String,
    val runtime: Runtime,
    val count: Int,
    val countMethod: CountMethod,
    val processTimeMs: Long,
    val error: String? = null,
)
