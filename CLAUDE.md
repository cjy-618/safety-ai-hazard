# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

"智安识险" — AI-powered workplace hazard recognition system. Multi-stage inference pipeline: SAM (region segmentation) → YOLO/SH17 (object detection) → cross-modal alignment → rule engine → Qwen-VL (visual reasoning) → optional DeepSeek text verification.

Three tiers: Python AI service (FastAPI :8000), Java business backend (Spring Boot :8080), single-page web frontend (:3000).

## Common commands

### Python AI service (`ai-service/`)

```bash
# Activate venv, then from ai-service/:
python pipeline.py --api              # Start API server (port 8000)
python pipeline.py --interactive       # Interactive CLI mode
python pipeline.py --image <path>      # Single image test
python pipeline.py --watch <dir> --camera-id <id>  # Directory monitor + alerts

# Camera capture (separate terminal, for --watch pipeline)
python camera_capture.py --cam 0 --save-dir ./snapshots/cam01 --interval 10

# Tests (from project root, with venv activated)
python tests/test_api.py               # API integration tests (needs server running)
python tests/test_yolo.py              # YOLO model loading + inference test
python tests/test_sam.py               # SAM model loading test
python tests/batch_test.py             # Batch test on SH17 dataset (10 random images)
python tests/network_diagnosis.py      # Diagnose DashScope API connectivity
```

### Java backend (`java-backend/sp-hazard-ai/`)

```bash
cd java-backend/sp-hazard-ai
mvn spring-boot:run                    # Start on port 8080
# Requires: JDK 17+, Maven 3.6+, MySQL 8.x with database sp_hazard_ai
# Init DB: mysql -u root -p sp_hazard_ai < sp_hazard_ai.sql
```

### Frontend (`web-frontend/`)

```bash
cd web-frontend
python -m http.server 3000             # Serve on port 3000
```

## Architecture

### AI inference pipeline (the core)

1. **SAM** (`third-party/segment-anything-main/`) — pixel-level region segmentation (ViT-H, ~2.4 GB weights in `models/` or `SH17dataset/sam_weights/`)
2. **YOLO/SH17** — object detection. Mode set via `MODEL_MODE` in `.env`:
   - `coco` — YOLOv8x (80 classes, auto-downloaded)
   - `sh17` — custom PPE model (17 classes, weights at `SH17_MODEL_PATH`)
   - `dual` — both models loaded
3. **Cross-modal alignment** — IOU-based filtering of detections within SAM regions (≥20% overlap)
4. **Rule engine** — 5 hard rules in `constants.py` (`SH17_HAZARD_RULES`) for PPE compliance (helmet, vest, gloves, face protection, no PPE)
5. **Qwen-VL** (DashScope API) — visual-semantic reasoning, returns hazard type/level/description/bbox/suggestion
6. **DeepSeek** (optional) — text-only second-pass verification/correction

Lazy loading: SAM and YOLO models load on first API call, not at startup.

### Key Python files

| File | Purpose |
|------|---------|
| `ai-service/pipeline.py` | Main entry: FastAPI app, hazard recognition pipeline, CLI modes, watch mode (~1700 lines) |
| `ai-service/qwen_vl_module.py` | Qwen-VL API wrapper (DashScope), prompt construction, result parsing |
| `ai-service/deepseek_reasoner.py` | DeepSeek text verification (OpenAI-compatible API) |
| `ai-service/constants.py` | 32 hazard types + 6 levels + 17 SH17 classes + 5 PPE rules — single source of truth |
| `ai-service/alert_manager.py` | Graded alert dispatch: log only (level 1) → Feishu card (level 2) → Feishu + Windows TTS (level 3). Dedup by `(camera_id, hazardTypeId)` within configurable window |
| `ai-service/camera_capture.py` | Multi-source capture (USB/RTSP/RTMP), atomic writes (.tmp → rename), auto-reconnect |

### Java backend modules (`java-backend/sp-hazard-ai/`)

Spring Boot 3.3.5, Java 17, MyBatis + PageHelper, JWT auth (HMAC-SHA256).

Package structure under `com.sau.sphazard`:
- `common/` — `ApiResult`, JWT/security, `BaseEntity`, MyBatis config, exception handling
- `infrastructure/` — Aliyun OSS storage, WebSocket (`/ws/inference/tasks/{taskNo}`)
- `modules/platform/` — auth (login/refresh/logout), user/role/permission CRUD, org units, sites
- `modules/recognition/` — inference task scheduling, media upload, results. V0 (`InferenceServiceImpl`) is local mock mode; V1 (`InferenceV1ServiceImpl`) calls Python AI service via `app.recognition.v1.url`
- `modules/review/` — manual review workflow (claim → decide)
- `modules/dict/` — hazard types, levels, scenes, data sources
- `modules/dataset/` — dataset versioning and item management
- `modules/collection/` — batch collection management
- `modules/dashboard/`, `modules/stats/` — summary statistics

### Frontend

Single-file HTML/CSS/JS (`web-frontend/index.html`), cream UI style. Connects directly to Python AI service at `http://127.0.0.1:8000` (configurable via `API_BASE` variable).

### Configuration

**`.env`** (in `ai-service/`, copy from `.env.example`) — Python AI service only:
- `QWEN_API_KEY` — required, from dashscope.console.aliyun.com
- `MODEL_MODE` — `coco` (current default), `sh17`, or `dual`
- `ENABLE_DEEPSEEK_REASONING` — default `false`
- `ENABLE_RULE_INFERENCE`, `ENABLE_QWEN_INFERENCE` — default `true`
- Alert config: `FEISHU_WEBHOOK_URL`, `ENABLE_FEISHU_ALERT`, `ENABLE_TTS_ALERT`, `ALERT_DEDUP_SECONDS`, etc.

**`application.yml`** (Java backend) — key overrides:
- `spring.datasource.username/password` — MySQL credentials
- `app.recognition.v1.url` — must point to `http://127.0.0.1:8000/api/v1/hazard-recognition` (default placeholder is `https://example.com/`)
- `app.jwt.secret` — JWT signing key
- `aliyun.oss.*` — OSS config (optional)

**Model weights** (not in repo):
- `models/sam_vit_h_4b8939.pth` (~2.4 GB, manual download from Meta)
- `models/yolov8x.pt` (~130 MB, auto-downloaded on first COCO mode run)
- `SH17dataset/model_weights/yolo8m.pt` (custom SH17 PPE model, train yourself from the dataset)

### SH17 dataset (`SH17dataset/dataset/`)

8,099 images, 17 PPE classes, 75,994 annotations. YOLO format labels + VOC format + metadata. `data.yaml` at root for Ultralytics training. Train with:
```python
from ultralytics import YOLO
model = YOLO('yolov8m.pt')
model.train(data='SH17dataset/dataset/data.yaml', epochs=100, imgsz=640, batch=8, device=0)
```
