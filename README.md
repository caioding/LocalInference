# LocalInference

Android + Colab teaching demo: contrast **on-device** vs **cloud** ML inference latency by running the same five person-counting models in both places and publishing every result over MQTT.

## Pieces

- **Android app** (`app/`) — picks one of 10 bundled JPEGs, runs all 5 models locally on either the TFLite or PyTorch Mobile runtime, and/or uploads the image to a Colab endpoint over HTTPS. Each result is published as a JSON MQTT message.
- **Colab notebooks** (`colab/`):
  - `local_inference_server.ipynb` — Flask + ngrok server that runs the same 5 models on the Colab GPU and publishes results.
  - `prepare_models.ipynb` — one-time export of `.tflite` and `.ptl` assets for the Android app.

## Models (3 detection + 2 classification)

| Model | Counts via | Notes |
|---|---|---|
| YOLOv12n | detection | smallest, fastest |
| YOLOv8s | detection | bigger COCO detector |
| SSD-MobileNetV2 | detection | TF Hub TFLite + SSDLite-MNv3 stand-in for `.ptl` |
| ResNet50 | classification top-k | flags person-present, never multi-count |
| ResNet101 | classification top-k | same, slower → highlights size-vs-latency on device |

## MQTT payload

```json
{
  "image_id": "people_03.jpg",
  "source": "android" | "colab",
  "runtime": "tflite" | "pytorch" | "colab-python",
  "model": "yolov12n",
  "count": 4,
  "count_method": "detection" | "classification-topk",
  "process_time_ms": 184,
  "upload_time_ms": 312,        // colab only
  "roundtrip_time_ms": 540,      // android side when calling colab
  "device": "Pixel 7",
  "ts": 1715900000000
}
```

## Setup

### 1. Get the model assets

The `.tflite` / `.ptl` files are **not** in git (they total ~1.6 GB and exceed GitHub's 100 MB per-file limit). They ship as assets on the [`models-v1` release](https://github.com/caioding/LocalInference/releases/tag/models-v1):

```bash
./scripts/download_models.sh
```

That drops all 12 files into `app/src/main/assets/models/`. Alternatively, regenerate them yourself: open `colab/prepare_models.ipynb` in Google Colab → run all cells → download the contents of `out/` into that same folder.

### 2. Add 10 sample images

Put `people_01.jpg` … `people_10.jpg` in `app/src/main/assets/images/`.

### 3. Start the cloud server

Open `colab/local_inference_server.ipynb`, fill in the **Config** cell (MQTT broker + ngrok auth token), run all cells. Copy the printed ngrok URL.

### 4. Configure the app

Install / run the app → tap the gear icon → enter MQTT host/port/(optional)user/pass/TLS, topic, and paste the ngrok URL as the **Cloud endpoint**. Save.

### 5. Demo

Pick a thumbnail → choose runtime (TFLite / PyTorch) → press **Run local**, **Run cloud**, or **Run both**. Watch your MQTT dashboard (or `mosquitto_sub -h <broker> -t 'localinference/#' -v`) for live latency comparisons.

## Verifying end-to-end

```bash
mosquitto_sub -h <your-broker> -t 'localinference/#' -v
```

Expect 5 messages per local run (one per model), 5 more per cloud run, each with a `process_time_ms`. ResNet101 should be the slowest on-device; YOLOv12n typically wins; Colab beats device on the larger models.
