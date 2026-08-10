# CLAUDE.md — 智安识险

## 项目概述
"智安识险" — 安全生产隐患 AI 识别系统，比赛项目。多级识别流水线：SAM(区域分割) → SH17 YOLO(PPE检测) → 规则引擎 → Qwen-VL(视觉推理) → DeepSeek(文本校验可选)。

## 路径
- 代码: `ai-service/`
- SH17训练数据集: `SH17dataset/dataset/` (8,099 张，17 类 PPE，含 `data.yaml`)
- SH17模型权重: `SH17dataset/model_weights/` (通过 `.env` 的 `SH17_MODEL_PATH` 配置，默认指向项目本地)
- SAM模型权重: `SH17dataset/sam_weights/` (优先搜索路径；备选 `models/`)
- 前端: `web-frontend/index.html`
- Java后端: `java-backend/sp-hazard-ai/`

## 核心文件
| 文件 | 功能 |
|------|------|
| ai-service/pipeline.py | FastAPI + 流水线 + 交互/单图/API/监控四种模式 (~1698行) |
| ai-service/qwen_vl_module.py | Qwen-VL 视觉推理 (DashScope) |
| ai-service/deepseek_reasoner.py | DeepSeek 文本校验 (OpenAI兼容, 可选) |
| ai-service/constants.py | 32类隐患 + 17类SH17 + 5条规则 |
| ai-service/alert_manager.py | 多级联动告警 (飞书/Windows TTS/日志, 分级+去重) |
| ai-service/camera_capture.py | 多源摄像头 (USB/RTSP/RTMP) 定时抓拍落盘 |
| web-frontend/index.html | 前端 (奶油风/Cream UI) |
| java-backend/sp-hazard-ai/ | Java Spring Boot 后端 (50+ API, JWT, MySQL) |
| java-backend/后端接口文档.md | Java 后端 API 完整文档 |

## 启动
```bash
python pipeline.py                    # 交互模式
python pipeline.py --api              # localhost:8000 + 前端
python pipeline.py --image test.jpg   # 单张测试
python pipeline.py --watch ./snapshots/cam01 --camera-id 车间A-01   # 监控目录 + 分级联动告警
python camera_capture.py --cam 0 --save-dir ./snapshots/cam01      # 摄像头定时抓拍 (供 --watch 拾取)
```

## Java 后端 (Spring Boot 3.3.5, Java 17)
- 代码: `java-backend/sp-hazard-ai/`
- 端口: 8080 (http://localhost:8080/api/health)
- 数据库: MySQL 8.x (localhost:3306/sp_hazard_ai)
- 启动: `cd java-backend/sp-hazard-ai && mvn spring-boot:run`
- AI 调用: 通过 `RECOGNITION_V1_URL` 环境变量指向 Python AI 服务 (application.yml 默认 `https://example.com/`，需改为 `http://localhost:8000/api/v1/hazard-recognition`)
- 认证: JWT (HMAC-SHA256)，无状态
- 模块: platform / recognition / review / collection / dataset / dict / dashboard / stats (50+ API 端点)
- WebSocket: `/ws/inference/tasks/{taskNo}` 推送推理进度
- 阿里云 OSS: 文件上传存储 (需 ALIBABA_CLOUD_ACCESS_KEY_ID/SECRET)
- Docker: `Dockerfile` (两阶段 maven 构建)
- 初始化: 数据库脚本 `sp_hazard_ai.sql` 已提供，位于 `java-backend/sp-hazard-ai/sp_hazard_ai.sql`
- 模拟模式: `InferenceServiceImpl` (v0, `/api/inference/*`) 无需 Python AI 即可本地演示
- V1 接口: `InferenceV1ServiceImpl` (`/api/v1/inference/*`) 通过 `app.recognition.v1.url` 调用 Python AI 服务，支持批量素材识别

## 配置 (.env 需手动创建，参考 ai-service/.env.example)
- `QWEN_API_KEY=sk-xxx` (必填, dashscope.console.aliyun.com)
- `MODEL_MODE=coco` (sh17/coco/dual；当前 ai-service/.env 实际为 `coco`)
- `ENABLE_DEEPSEEK_REASONING=false` (可选；当前 ai-service/.env 实际为 `false`)
- `ENABLE_RULE_INFERENCE=true` (当前 ai-service/.env 实际为 `true`)
- `ENABLE_QWEN_INFERENCE=true` (当前 ai-service/.env 实际为 `true`)
- 监控告警 (`--watch` 使用)：`FEISHU_WEBHOOK_URL`、`ENABLE_FEISHU_ALERT`、`FEISHU_WEBHOOK_SECRET`（可选加签）、`ENABLE_TTS_ALERT`、`ALERT_DEDUP_SECONDS`、`ALERT_LOG_FILE`、`TTS_LOOP`（TTS 需 `pywin32`，见 requirements-tts-win.txt，非 Windows 自动跳过）

## 硬件
GPU: RTX 5060 Laptop 8GB (CUDA 13.0+, Driver 582.05)
⚠️ CUDA PyTorch 尚未安装，当前 CPU 模式
⚠️ 8GB 显存紧张，OOM 时换 SAM ViT-B

## 费用
本地推理免费。Qwen-VL ~0.03元/张。DeepSeek ~0.01元/张(可选)。
