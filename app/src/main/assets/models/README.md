# Model assets

Generate these once with `colab/prepare_models.ipynb` and copy the outputs here:

TFLite (`.tflite`):
- `resnet50.tflite` — 224×224 RGB float32, ImageNet 1000 classes
- `resnet101.tflite` — 224×224 RGB float32, ImageNet 1000 classes
- `ssd_mobilenet_v2.tflite` — 300×300 RGB uint8, COCO 90 classes (TF Hub)
- `yolov8s.tflite` — 640×640 RGB float32, COCO 80 classes
- `yolov12n.tflite` — 640×640 RGB float32, COCO 80 classes

PyTorch Mobile (`.ptl`):
- `resnet50.ptl`
- `resnet101.ptl`
- `ssd_mobilenet_v2.ptl` (uses `ssdlite320_mobilenet_v3_large` as stand-in)
- `yolov8s.ptl`
- `yolov12n.ptl`

The app loads each lazily on first run, so missing files just disable that
(model, runtime) pair without crashing.
