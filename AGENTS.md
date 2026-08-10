# AGENTS.md — 智安识险 (Safety AI Hazard Recognition)

Multi-service repo: Python AI service (FastAPI:8000) + Java Spring Boot backend (:8080) + single-file frontend (:3000). Not a git repo; no CI, no formatter/linter. Use `ai-service/.env` as the live config source — it overrides what the docs say.

## Quick references

| Need | Command | From |
|------|---------|------|
| AI API server | `python ai-service/pipeline.py --api` | project root |
| Interactive single-image | `python ai-service/pipeline.py --image test.jpg` | project root |
| Camera capture | `python ai-service/camera_capture.py --cam 0 --save-dir ./snapshots/cam01 --interval 5` | project root |
| Watch dir + alerts | `python ai-service/pipeline.py --watch ./snapshots/cam01 --camera-id 车间A-01` | project root |
| Python AI tests | `python tests/test_api.py`, `tests/test_yolo.py`, `tests/test_sam.py`, `tests/network_diagnosis.py` | project root |
| Batch pipeline test (in-process) | `python tests/batch_test.py` | anywhere (self-chdir) |
| Java backend dev | `mvn -f java-backend/sp-hazard-ai spring-boot:run` | project root |
| Frontend (standalone) | `python -m http.server 3000` | `web-frontend/` |

## Environment (verified)
- Venv lives at `./venv`, Python 3.13.14. Activate with `venv\Scripts\activate` (or call the interpreter directly).
- `torch==2.12.1+cu130` is installed in the venv and **CUDA IS available** (`cuda.is_available()==True`). The docs/CLAUDE.md "CPU only" note is stale — GPU works. Driver handles CUDA 13.0.
- Install deps from `ai-service/`: `pip install -r requirements.txt --extra-index-url https://download.pytorch.org/whl/cu130`.
- Optional Windows TTS: `pip install -r ai-service/requirements-tts-win.txt` (non-Windows skips automatically).

## Live config (`.env` in `ai-service/`, already filled in) — trust this, not the docs
- `MODEL_MODE=sh17` (docs/CLAUDE.md wrongly say `coco`). Uses `SH17_MODEL_PATH=SH17dataset/model_weights/yolo8m.pt`.
- `ENABLE_DEEPSEEK_REASONING=true` + `DEEPSEEK_MODEL=deepseek-v4-flash` (docs/CLAUDE.md wrongly say `false`). DeepSeek second-pass is ON.
- `ENABLE_RULE_INFERENCE=true`, `ENABLE_QWEN_INFERENCE=true`.
- `RECOGNITION_V1_URL=http://localhost:8000/api/v1/hazard-recognition` (mirrors the Java backend URL you must set).
- API keys present: `QWEN_API_KEY` (DashScope Qwen-VL) and `DEEPSEEK_API_KEY`.
- Alert keys: `FEISHU_WEBHOOK_URL`, `ENABLE_FEISHU_ALERT`, `ENABLE_TTS_ALERT`, `ALERT_DEDUP_SECONDS=300`, `ALERT_LOG_FILE`.

## Models (all present locally — no download needed)
- SAM ViT-H: `models/sam_vit_h_4b8939.pth` **and** `SH17dataset/sam_weights/sam_vit_h_4b8939.pth`. `pipeline.py` searches `SH17dataset/sam_weights/` first, then `models/`.
- YOLOv8x (COCO fallback): `models/yolov8x.pt` and `ai-service/yolov8x.pt`.
- YOLOv8n (tests only): `models/yolov8n.pt`.
- SH17 PPE model (17 classes): `SH17dataset/model_weights/yolo8m.pt`.

## Pipeline architecture (the core)
`ai-service/pipeline.py` (single ~1700-line file) orchestrates: SAM segmentation → YOLO/SH17 detection → geometric IOU alignment (≥20% overlap) → SH17 rule engine (5 PPE rules in `constants.py`) → Qwen-VL visual reasoning → optional DeepSeek text correction.
- Models are **lazy-loaded on first API call**, not at startup. First request is slow.
- `constants.py` is the single source of truth: 32 hazard types, 3 levels (1=一般/2=较大/3=重大), 17 SH17 classes, 5 PPE rules.
- `bboxJson` is **percentage coords (0–100)**, already converted from pixels. Frontend can overlay directly.
- `ruleMatchJson` is `null` for Qwen-only results; populated only when the SH17 rule engine fires.
- Rule-engine results are fast/local; Qwen-VL + DeepSeek are network calls (cost ~0.03/0.01 CNY per image, latency 2–4s).

## Frontend
- `web-frontend/index.html` is a single-file Cream-UI SPA. `pipeline.py --api` also mounts it at `http://localhost:8000/` (root) AND serves `/static`.
- Standalone option: `python -m http.server 3000` from `web-frontend/`; it calls the AI service at `http://127.0.0.1:8000` (set `API_BASE` in the page). CORS is wide open (`allow_origins=["*"]`), so cross-origin works.

## Java backend (`java-backend/sp-hazard-ai/`)
- Spring Boot 3.3.5 / Java 17 / MyBatis / PageHelper / JWT(HMAC-SHA256). Port 8080.
- **Critical gotcha:** `app.recognition.v1.url` defaults to `https://example.com/` — must override via env var `RECOGNITION_V1_URL=http://localhost:8000/api/v1/hazard-recognition`, otherwise real inference fails. (Confirmed in `src/main/resources/application.yml`.)
- DB defaults: `jdbc:mysql://localhost:3306/sp_hazard_ai`, user `root`, password `1234`. Init: `mysql -u root -p sp_hazard_ai < sp_hazard_ai.sql`.
- Two inference implementations:
  - V0 mock (`InferenceServiceImpl`, `/api/inference/*`) — works offline without Python AI.
  - V1 real (`InferenceV1ServiceImpl`, `/api/v1/inference/*`) — proxies to the Python service; uses `RECOGNITION_V1_URL`.
- JWT is required for most endpoints; `/api/health` and `/api/auth/login` are public. `JwtAuthInterceptor` blocks unauthenticated calls.
- WebSocket progress: `/ws/inference/tasks/{taskNo}` (auth via `token` query param).
- Build jar: `mvn -f java-backend/sp-hazard-ai clean package -DskipTests`; run: `java -jar target/safety-ai-work-0.0.1-SNAPSHOT.jar`.

## Three services to coordinate
1. Python AI service (8000) — depends on `.env`, local models, DashScope/DeepSeek APIs.
2. Java backend (8080) — depends on MySQL (3306) and Python AI URL env var.
3. Frontend (3000) — depends on Python AI (8000).

## Testing pitfalls
- `tests/test_api.py` requires the AI server already running (`pipeline.py --api`).
- `tests/batch_test.py` imports `pipeline` in-process and chdir's to its own dir — runnable from anywhere; good CPU smoke test (its header prints device/mode toggle states).
- `tests/test_sam.py` / `tests/test_yolo.py` load models directly; SAM first-call load ~seconds + 8GB+ VRAM.
- `tests/network_diagnosis.py` checks DashScope DNS/connectivity/API-key format — run when Qwen-VL calls fail.
- No Java tests are wired for one-shot run; rely on `mvn spring-boot:run` + hit endpoints.
