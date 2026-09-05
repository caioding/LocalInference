#!/usr/bin/env bash
# Baixa os modelos de ML da GitHub Release para app/src/main/assets/models/.
# Uso: ./scripts/download_models.sh [tag]
set -euo pipefail

REPO="caioding/LocalInference"
TAG="${1:-models-v1}"
DEST="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/assets/models"

MODELS=(
  resnet50.tflite   resnet50.ptl
  resnet101.tflite  resnet101.ptl
  rtdetr_x.tflite   rtdetr_x.ptl
  yolo12n.tflite    yolo12n.ptl
  yolo12x.tflite    yolo12x.ptl
  yolov8s.tflite    yolov8s.ptl
)

mkdir -p "$DEST"

for m in "${MODELS[@]}"; do
  if [ -f "$DEST/$m" ]; then
    echo "já existe, pulando: $m"
    continue
  fi
  echo "baixando: $m"
  curl -fL --progress-bar -o "$DEST/$m.part" \
    "https://github.com/$REPO/releases/download/$TAG/$m"
  mv "$DEST/$m.part" "$DEST/$m"
done

echo
echo "Modelos disponíveis em: $DEST"
