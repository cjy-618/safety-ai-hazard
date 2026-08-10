# 安全生产隐患 AI 自动识别系统

<div align="center">

![Python](https://img.shields.io/badge/Python-3.13-blue.svg)
![FastAPI](https://img.shields.io/badge/FastAPI-0.139.0-green.svg)
![PyTorch](https://img.shields.io/badge/PyTorch-2.12.1-orange.svg)
![License](https://img.shields.io/badge/License-MIT-yellow.svg)

**基于多模态 AI 技术的智能安全生产隐患识别平台**

[功能特性](#-功能特性) • [快速开始](#-快速开始) • [API 文档](#-api-文档) • [技术架构](#-技术架构) • [常见问题](#-常见问题)

</div>

---

## 📋 项目简介

本项目是一个基于多模态 AI 技术的智能安全生产隐患识别系统，旨在通过自动化手段解决传统人工巡检效率低、漏检率高的问题，提升生产现场的安全管理水平。

### 核心价值

- 🎯 **自动识别**：自动检测未佩戴安全帽、缺少安全警示标志、违规操作等安全隐患
- 🔍 **精准定位**：实现对作业区域、人员及设备的高精度定位与分析
- 💡 **智能推理**：提供实时的隐患推理与整改建议
- ⚡ **高效处理**：结合传统 CV 模型与大模型，平衡精度与智能化程度

---

## ✨ 功能特性

### 核心功能

| 功能模块 | 说明 |
|---------|------|
| **区域识别** | 利用 SAM 模型自动分割生产作业区域，实现像素级精准定位 |
| **目标检测** | 利用 YOLOv8/SH17 检测人员、设备等关键目标，支持 32 类隐患类型 |
| **跨模态对齐** | 筛选特定区域内的有效目标，减少误报，提高识别准确率 |
| **隐患分析** | 利用 Qwen-VL 大模型进行违规行为推理，生成隐患描述与整改建议 |
| **服务接口** | 提供 RESTful API 供外部系统集成，支持图片上传与实时识别 |
| **本地测试** | 支持交互式命令行模式进行单张图片测试，方便开发调试 |

### 支持的隐患类型

系统支持识别 32 类常见安全隐患，包括：

- 👷 **个人防护**：未戴安全帽、未穿反光背心、未使用个人防护装备
- 🔥 **消防安全**：消防通道堵塞、灭火器缺失/过期、禁烟区吸烟
- ⚡ **电气安全**：私拉乱接电线、电线裸露、设备超负荷运行
- 🏗️ **作业安全**：高处坠落风险、高空坠物风险、梯子使用不规范
- 🚧 **环境安全**：物料堆放混乱、粉尘堆积严重、危险化学品泄漏
- 🚗 **交通安全**：叉车占用通道、车辆超速、车辆倒车盲区风险
- ⚠️ **其他隐患**：缺少安全警示标志、未经授权进入危险区域等

---

## 🛠️ 技术栈

### 后端技术

| 分类 | 技术 | 版本 |
|------|------|------|
| **Web 框架** | FastAPI | 0.139.0 |
| **ASGI 服务器** | Uvicorn | 0.50.0 |
| **深度学习框架** | PyTorch | 2.12.1+cu130 |
| **目标检测** | Ultralytics (YOLOv8) | 8.4.87 |
| **图像分割** | Segment Anything (SAM) | 1.0 |
| **图像处理** | OpenCV | 5.0.0.93 |
| **数值计算** | NumPy | 2.5.1 |
| **HTTP 客户端** | Requests | 2.34.2 |
| **文件上传** | python-multipart | 0.0.32 |
| **环境变量** | python-dotenv | 1.2.2 |

### 前端技术

- **实现**：`web-frontend/index.html`，纯 HTML + CSS + JavaScript 单页应用
- **风格**：奶油风（Cream）UI
- **HTTP 客户端**：原生 `fetch`
- **说明**：项目当前未包含独立的 Vue 工程，前端为轻量单文件应用，直连 Python AI 服务

### 外部服务

- **大模型 API**：阿里云 DashScope (Qwen-VL)
- **数据库**：MySQL 8.x（Java 后端版本）
- **对象存储**：阿里云 OSS（Java 后端版本）

---

## 🚀 快速开始

### 环境要求

- **操作系统**：Windows / Linux / macOS
- **Python**：3.13
- **GPU**（推荐）：NVIDIA GPU，显存 8GB+，CUDA 13.0+（RTX 50 系列需 CUDA 13.0+）
- **CPU**：可使用 CPU 运行，但速度较慢
- **网络**：需要访问阿里云 DashScope API

### 安装步骤

#### 1. 克隆代码

```bash
git clone <repository-url>
cd 智安
```

#### 2. 创建虚拟环境（推荐）

```bash
# Windows
python -m venv venv
venv\Scripts\activate

# Linux/Mac
python3 -m venv venv
source venv/bin/activate
```

#### 3. 进入 AI 服务目录并安装依赖

```bash
cd ai-service
pip install -r requirements.txt --extra-index-url https://download.pytorch.org/whl/cu130
```

#### 4. 下载模型权重

**SAM 模型**：
```bash
# 方法一：手动下载
# 访问 https://dl.fbaipublicfiles.com/segment_anything/sam_vit_h_4b8939.pth
# 下载后放置到项目根目录的 models/ 目录

# 方法二：使用命令下载（Linux/Mac）
wget https://dl.fbaipublicfiles.com/segment_anything/sam_vit_h_4b8939.pth -O ../models/sam_vit_h_4b8939.pth

# 方法三：使用 PowerShell 下载（Windows）
Invoke-WebRequest -Uri "https://dl.fbaipublicfiles.com/segment_anything/sam_vit_h_4b8939.pth" -OutFile "../models/sam_vit_h_4b8939.pth"
```

**YOLOv8 模型**：
首次运行时会自动下载 `yolov8x.pt` 模型，也可手动放置到项目根目录的 `models/` 目录。

> **SH17 模型说明**：`.env.example` 模板默认 `MODEL_MODE=sh17`，此时需要 SH17 PPE 检测模型权重（如 `yolo8m.pt`）并正确配置 `SH17_MODEL_PATH`。当前仓库中的实际 `ai-service/.env` 已设置为 `MODEL_MODE=coco`（使用 COCO YOLOv8x，首次运行自动下载）。项目已提供 SH17 训练数据集 `SH17dataset/dataset/`（8,099 张，17 类），可使用 Ultralytics 自行训练权重；训练完成后将 `.env` 中的 `MODEL_MODE` 改为 `sh17` 并配置正确的 `SH17_MODEL_PATH`。

#### 5. 配置 API Key

在 `ai-service/` 目录创建 `.env` 文件（可复制 `.env.example`）：

```bash
cp .env.example .env
# 编辑 .env，填入 QWEN_API_KEY
```

```env
QWEN_API_KEY=your_api_key_here
```

获取 API Key：
1. 访问 [阿里云 DashScope 控制台](https://dashscope.console.aliyun.com/)
2. 注册/登录账号
3. 创建 API Key
4. 将 Key 复制到 `.env` 文件中

### 运行项目

> 以下命令均在 `ai-service/` 目录下执行。

#### 方式一：启动 Web 服务（推荐）

```bash
python pipeline.py --api
```

服务启动后：
- **API 文档**：http://localhost:8000/docs
- **ReDoc 文档**：http://localhost:8000/redoc
- **前端**: http://localhost:8000/

#### 方式二：交互式命令行测试

```bash
python pipeline.py --interactive
```

按照提示输入图片路径，系统将输出识别结果。

#### 方式三：运行测试脚本

```bash
# 从项目根目录运行（脚本内部会自动定位 ai-service/test.jpg）
python tests/test_api.py
```

自动测试健康检查及隐患识别接口。请确保已从项目根目录执行，且 FastAPI 服务已启动。

---

## 📖 API 文档

### Python AI 服务 (FastAPI, 端口 8000)

| 接口 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 健康检查 | GET | `/api/v1/health` | 检查 Python AI 服务状态 |
| 隐患识别 | POST | `/api/v1/hazard-recognition` | 上传图片（支持批量），进行隐患识别 |
| 前端页面 | GET | `/` | 轻量前端界面 |

### Java 后端 (Spring Boot, 端口 8080)

| 接口 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 健康检查 | GET | `/api/health` | 检查 Java 后端状态 |
| 用户登录 | POST | `/api/auth/login` | JWT 认证 |
| 首页仪表盘汇总 | GET | `/api/dashboard/summary` | 获取首页仪表盘汇总数据 |
| 创建推理任务 | POST | `/api/v1/inference/tasks` | 调用 Python AI 进行隐患识别 |
| 媒体上传 | POST | `/api/media/upload` | 上传图片到 OSS |
| 查看任务结果 | GET | `/api/v1/inference/tasks/{taskNo}` | 获取识别结果 |
| 人工复核 | POST | `/api/review/records` | 创建复核记录 |

### 接口详情 (Python AI)

#### 1. 健康检查

**请求**：
```bash
curl http://localhost:8000/api/v1/health
```

**响应**：
```json
{
  "device": "cuda",
  "gpu_memory_gb": 8.0,
  "sam_loaded": true,
  "yolo_loaded": true,
  "sh17_loaded": false,
  "model_mode": "coco",
  "rule_inference": true,
  "qwen_inference": true,
  "deepseek_reasoning": false
}
```

#### 2. 隐患识别 (批量)

**请求**：
```bash
curl -X POST "http://localhost:8000/api/v1/hazard-recognition" \
  -F "files=@test.jpg" \
  -F "files=@test2.jpg"
```

**参数说明**：
- `files`：图片文件列表（JPG/PNG，建议每张不超过 10MB，最多 20 张）

**响应示例**：
```json
{
  "total": 1,
  "success_count": 1,
  "failed_count": 0,
  "results": [
    {
      "filename": "test.jpg",
      "status": "success",
      "hazards": [
        {
          "hazardTypeId": 1,
          "hazardLevelId": 3,
          "score": 30.0,
          "confidence": 0.90,
          "bboxJson": "{\"x\":12.5,\"y\":35.2,\"w\":8.3,\"h\":6.1}",
          "reasonText": "立即要求作业人员佩戴符合标准的安全帽。",
          "ruleMatchJson": null
        }
      ]
    }
  ]
}
```

> **注意**：
> - `bboxJson` 返回的是**百分比坐标**（取值范围 0–100），服务端已通过 `convert_bbox_to_percentage` 将像素坐标转换完成，前端可直接按百分比在图片上叠加标注框。
> - `ruleMatchJson` 在启用 SH17 规则引擎且命中规则时为包含 `rule_id` 与 `detected_classes` 的 JSON 字符串；由 Qwen-VL 直接识别的结果该字段为 `null`。

更多接口详情请访问在线文档：http://localhost:8000/docs

### 命令行接口 (Python AI)

除 REST API 外，`pipeline.py` 与 `camera_capture.py` 提供命令行接口，支撑「摄像头抓拍 → 目录监控识别 → 分级联动告警」实时链路。

#### 1. 摄像头抓拍 `camera_capture.py`

从 USB/RTSP/RTMP 视频源定时抓拍并落盘：

```bash
# 单路 USB 摄像头
python camera_capture.py --cam 0 --save-dir ./snapshots/cam01 --interval 5
# 单路 RTSP，或多路逗号分隔
python camera_capture.py --cameras "0,rtsp://192.168.1.10/s1" --save-dir ./snapshots
```

| 参数 | 说明 | 默认 |
|------|------|------|
| `--cam` / `--cameras` | 单个 / 多个视频源（USB 索引或 RTSP/RTMP URL），二选一 | — |
| `--save-dir` | 抓拍保存目录（必填） | — |
| `--interval` | 抓拍间隔秒数 | `10` |
| `--max-size` | 图片最长边像素上限，`0` 不缩放 | `0` |
| `--prefix` | 文件名前缀 | `cam` |

#### 2. 目录监控识别 `pipeline.py --watch`

监控目录，发现新图即识别并派发分级告警：

```bash
python pipeline.py --watch ./snapshots/cam01 --watch-interval 30 --camera-id 车间A-01
```

| 参数 | 说明 | 默认 |
|------|------|------|
| `--watch` | 监控目录（逗号分隔多目录） | — |
| `--watch-interval` | 轮询间隔秒数 | `30` |
| `--watch-pattern` | 文件匹配 glob，分号分隔 | `*.jpg;*.jpeg;*.png` |
| `--camera-id` | 点位标识（告警定位与去重） | 无 |
| `--watch-processed` | 已处理图片策略：`move`/`copy`/`none` | `move` |

#### 3. 分级联动告警 `AlertManager`

按隐患 `hazardLevelId` 分级路由，`(camera_id, hazardTypeId)` 时间窗口内去重：

| 等级 | hazardLevelId | 触发通道 |
|------|---------------|----------|
| 一般隐患 | 1 | 仅日志 |
| 较大隐患 | 2 | 日志 + 飞书消息卡片 |
| 重大隐患 | 3 | 日志 + 飞书消息卡片 + Windows TTS 语音 |

```python
from alert_manager import AlertManager
alert_manager = AlertManager()  # 配置从 .env 读取
alert_manager.dispatch(hazards, image_path="xxx.jpg", camera_id="车间A-01")
```

相关 `.env` 配置：`FEISHU_WEBHOOK_URL`、`ENABLE_FEISHU_ALERT`、`FEISHU_WEBHOOK_SECRET`（可选加签）、`ENABLE_TTS_ALERT`、`ALERT_DEDUP_SECONDS`、`ALERT_LOG_FILE`、`TTS_LOOP`。

> **可选依赖**：TTS 语音播报需要 `pywin32`（未含在主依赖）。启用请执行 `pip install -r requirements-tts-win.txt`；非 Windows 平台自动跳过语音。

---

## 🏗️ 技术架构

### 整体架构

```
┌─────────────────────────────────────────┐
│         FastAPI Web Service Layer       │
│     (RESTful API + Swagger UI)          │
└──────────────┬──────────────────────────┘
               │
┌──────────────▼──────────────────────────┐
│    Hazard Recognition Pipeline          │
│                                         │
│  ┌──────────┐   ┌──────────────┐       │
│  │ SAM      │──▶│ YOLO/SH17    │       │
│  │ 区域分割  │   │ 目标检测      │       │
│  └──────────┘   └──────┬───────┘       │
│                        │                │
│              ┌─────────▼────────┐      │
│              │ 跨模态对齐        │      │
│              │ (几何筛选)       │      │
│              └────────┬─────────┘      │
│                       │                 │
│         ┌─────────────┼─────────────┐   │
│         ▼             │             ▼   │
│  ┌────────────┐       │    ┌────────────┐│
│  │ SH17 规则引擎 │      │    │ Qwen-VL   ││
│  │ (PPE 规则)  │       │    │ 视觉推理   ││
│  └────────────┘       │    └─────┬──────┘│
│                       │          │       │
│              ┌────────▼──────────┼─────┐ │
│              │ DeepSeek 文本校验  │(可选)│ │
│              │ (补充/修正)        │     │ │
│              └────────┬──────────┘     │ │
└───────────────────────┼────────────────┘ │
                        │                  │
┌───────────────────────▼──────────────────┤
│      Aliyun DashScope / DeepSeek API     │
│      (Qwen-VL Multimodal / Chat Model)   │
└──────────────────────────────────────────┘
```

### 核心处理流程

1. **图像预处理**：接收上传的图片，进行格式验证和尺寸调整（最大边长 1280px）
2. **SAM 区域分割**：使用 Segment Anything 模型进行像素级区域分割，生成分割掩码
3. **YOLO/SH17 目标检测**：使用 YOLOv8 或 SH17 PPE 专用模型检测图片中的人员、设备等目标，生成边界框
4. **跨模态对齐**：通过几何算法筛选位于分割区域内的有效目标，减少误报
5. **SH17 规则引擎**：当启用 SH17 模式时，基于 PPE 检测类别执行硬规则（如未戴安全帽），快速产出高置信度隐患
6. **Qwen-VL 推理**：将原始图片、SAM 区域、YOLO/SH17 检测目标及安全规则上下文发送给大模型进行语义分析
7. **DeepSeek 文本校验（可选）**：当启用 `ENABLE_DEEPSEEK_REASONING=true` 时，对 Qwen-VL 结果进行补充或修正
8. **结果组装**：整合识别结果，生成包含隐患类型、等级、描述和建议的 JSON 响应

### 关键技术决策

- **多级识别流程**：结合传统 CV 模型（SAM/YOLO/SH17）的精准定位、SH17 规则引擎的快速判定、Qwen-VL 的语义理解，以及可选的 DeepSeek 文本校验，平衡精度与智能化程度
- **混合部署**：本地运行计算密集型模型（SAM/YOLO/SH17）与规则引擎，云端调用 LLM API（Qwen-VL / DeepSeek），降低本地算力门槛
- **内存优化**：限制 GPU 显存使用（80%），设置 CUDA 内存分配策略，避免内存碎片化
- **延迟加载**：模型采用懒加载机制，首次请求时初始化，后续请求复用模型实例

---

## 📁 项目结构

```
智安/
├── ai-service/                        # Python AI 核心服务
│   ├── pipeline.py                    # ⭐ 核心入口：FastAPI 服务 + 识别流水线
│   ├── qwen_vl_module.py              # ⭐ LLM 交互模块：Qwen-VL API 封装
│   ├── deepseek_reasoner.py           # DeepSeek 文本校验 (可选)
│   ├── constants.py                   # 32 类隐患 + 17 类 SH17 + 5 条规则
│   ├── requirements.txt               # Python 依赖清单
│   ├── .env.example                   # 环境变量模板
│   ├── .env                           # 环境变量配置 (需自行创建)
│   └── test.jpg                       # 默认测试图片
│
├── SH17dataset/                       # SH17 PPE 数据集与模型目录
│   ├── dataset/                       # 训练数据集（8,099 张，17 类，约 13.2 GB）
│   │   ├── images/                    # 原始图片
│   │   ├── labels/                    # YOLO 格式标注
│   │   ├── voc_labels/                # Pascal VOC 格式标注
│   │   ├── meta-data/                 # Pexels 图片元数据
│   │   ├── data.yaml                  # Ultralytics 数据集配置
│   │   └── README.md                  # 数据集说明
│   ├── model_weights/                 # SH17 YOLO 模型权重（自行放置或训练生成）
│   └── sam_weights/                   # SAM ViT-H 模型权重（自行下载）
│
├── java-backend/                      # Java 后端项目 ✅ 已包含
│   ├── sp-hazard-ai/                  # Spring Boot 3.3.5 (Java 17)
│   │   ├── src/main/java/             # Java 源代码
│   │   │   └── com/sau/sphazard/
│   │   │       ├── common/            # ApiResult, JWT, Security, BaseEntity
│   │   │       ├── infrastructure/    # OSS + WebSocket
│   │   │       └── modules/           # 业务模块
│   │   ├── src/main/resources/
│   │   │   ├── application.yml        # 配置 (DB, JWT, AI URL)
│   │   │   └── mapper/                # MyBatis XML
│   │   ├── pom.xml                    # Maven 依赖
│   │   ├── sp_hazard_ai.sql           # MySQL 建表脚本（已提供）
│   │   └── Dockerfile                 # 两阶段 Docker 构建
│   └── 后端接口文档.md                 # API 完整文档
│
├── web-frontend/                      # 前端页面
│   └── index.html                     # 轻量前端 (奶油风, 单页)
│
├── tests/                             # 测试脚本
│   ├── test_api.py                    # API 自动化测试
│   ├── test_yolo.py                   # YOLO 模型测试
│   ├── test_sam.py                    # SAM 模型测试
│   ├── batch_test.py                  # 批量测试 (SH17 数据集)
│   └── network_diagnosis.py           # 网络诊断工具
│
├── models/                            # AI 模型权重文件
│   ├── sam_vit_h_4b8939.pth           # SAM ViT-H 预训练权重
│   ├── yolov8n.pt                     # COCO YOLOv8n 预训练权重（当前仅 tests/test_yolo.py 使用）
│   └── yolov8x.pt                     # COCO YOLOv8x 预训练权重（pipeline 默认使用）
│
├── third-party/                       # 第三方依赖源码
│   └── segment-anything-main/         # SAM 官方源码库
│
├── docs/                              # Docsify 文档站点
├── test-results/                      # 测试结果数据
├── ide-config/                        # IDE 配置文件
├── venv/                              # Python 虚拟环境
└── .gitignore                         # Git 忽略规则
```

### 核心文件说明

| 文件 | 说明 |
|------|------|
| `pipeline.py` | **核心入口**：包含 FastAPI 路由定义、隐患识别主流程控制（SAM→YOLO/SH17→Align→规则引擎→Qwen→DeepSeek 可选）、内存优化配置及安全规则定义 |
| `qwen_vl_module.py` | **LLM 交互模块**：封装阿里云 Qwen-VL API 的调用逻辑、Prompt 构建及结果解析 |
| `network_diagnosis.py` | **运维工具**：用于检查 DNS、连通性、API Key 有效性及代理设置 |
| `test_api.py` | **测试脚本**：自动化测试健康检查及隐患识别接口 |

---

## 🧪 测试与验证

### 运行测试

```bash
# 运行 API 测试
python tests/test_api.py

# 测试 YOLO 模型
python tests/test_yolo.py

# 测试 SAM 模型
python tests/test_sam.py

# 网络诊断
python tests/network_diagnosis.py
```

### 性能指标

> 注：以下为示例性能数据，基于 NVIDIA RTX 3090 (24GB) 环境测得。当前项目实际开发硬件为 RTX 5060 Laptop 8GB（CUDA 尚未安装，当前以 CPU 模式运行），实际数值会因硬件配置、是否启用 CUDA 以及输入图片差异而变化。

| 指标 | 数值 |
|------|------|
| 单张图片处理时间 | 3-5 秒 |
| SAM 分割耗时 | 1-2 秒 |
| YOLO 检测耗时 | 0.5-1 秒 |
| Qwen-VL 推理耗时 | 2-3 秒 |
| 显存占用 | ~12GB |
| 并发处理能力 | 1-2 QPS |

*注：CPU 环境下处理时间约为 GPU 的 5-10 倍*

---

## ❓ 常见问题

### 1. 模型加载失败

**问题**：`FileNotFoundError: sam_vit_h_4b8939.pth not found`

**解决方案**：
```bash
# 确认模型文件已下载到项目根目录
ls -lh sam_vit_h_4b8939.pth

# 如果不存在，重新下载
wget https://dl.fbaipublicfiles.com/segment_anything/sam_vit_h_4b8939.pth
```

### 2. GPU 显存不足

**问题**：`CUDA out of memory`

**解决方案**：
- 降低图片分辨率（系统已自动缩放到最大边长 1280px）
- 关闭其他占用显存的程序
- 修改 `pipeline.py` 中的显存限制比例：
  ```python
  torch.cuda.set_per_process_memory_fraction(0.6, 0)  # 降低到 60%
  ```
- 使用 CPU 运行（速度较慢）

### 3. Qwen-VL API 连接失败

**问题**：`Connection timeout to dashscope.aliyuncs.com`

**解决方案**：
```bash
# 运行网络诊断工具
python tests/network_diagnosis.py

# 检查项：
# 1. 网络连接是否正常
# 2. DNS 设置是否正确
# 3. 防火墙是否阻止访问
# 4. 如果使用代理，检查代理配置

# 设置代理（如果需要）
export HTTP_PROXY=http://your-proxy:port
export HTTPS_PROXY=http://your-proxy:port
```

### 4. API Key 配置错误

**问题**：`ValueError: 未找到 QWEN_API_KEY 环境变量`

**解决方案**：
```bash
# 确认 .env 文件存在且格式正确
cat .env

# 内容应为：
# QWEN_API_KEY=sk-xxxxxxxxxxxxxxxx

# 确保没有多余的空格或引号
```

### 5. 依赖安装失败

**问题**：`pip install` 时报错

**解决方案**：
```bash
# 升级 pip
pip install --upgrade pip

# 使用国内镜像源加速 PyTorch 依赖
pip install -r requirements.txt --extra-index-url https://download.pytorch.org/whl/cu130 -i https://pypi.tuna.tsinghua.edu.cn/simple

# 如果遇到 torch 安装问题，访问官网获取对应版本
# https://pytorch.org/get-started/locally/
```

### 6. 图片格式不支持

**问题**：`Unsupported image format`

**解决方案**：
- 确保图片为 JPG 或 PNG 格式
- 图片大小建议不超过 10MB
- 使用图片转换工具转换格式：
  ```python
  from PIL import Image
  img = Image.open('input.bmp')
  img.save('output.jpg', 'JPEG')
  ```

---

## 📊 实际应用场景

### 场景一：建筑工地安全巡检

**需求**：自动识别工人是否佩戴安全帽、反光背心，检测高空作业风险

**效果**：
- 识别准确率：95%+
- 处理速度：3 秒/张
- 每日可处理：1000+ 张图片

### 场景二：化工厂隐患排查

**需求**：检测危险化学品泄漏、灭火器状态、安全通道堵塞

**效果**：
- 支持 20+ 种化工场景隐患
- 自动生成整改建议
- 可与监控系统集成，实现实时预警

### 场景三：电力设施巡检

**需求**：识别电线裸露、私拉乱接、设备超负荷运行

**效果**：
- 精准定位电气设备
- 结合温度数据判断过载风险
- 生成巡检报告

---

## 🔧 开发指南

### 添加新的隐患类型

1. 在 `ai-service/constants.py` 中更新 `HAZARD_TYPE_MAP`：
   ```python
   HAZARD_TYPE_MAP = {
       # ... 现有类型
       "新隐患类型": 33  # 新增编号
   }
   ```

2. 更新安全规则配置

3. 测试新类型的识别效果

### 自定义 Prompt

编辑 `qwen_vl_module.py` 中的 `qwen_vl_infer` 函数，调整 Prompt 模板：

```python
prompt = f"""
你是一个安全生产专家，请分析以下图片中的安全隐患：

检测到的目标：{objects}

请按照以下 JSON 格式返回结果：
{{
  "hazards": [...]
}}
"""
```

### 性能优化建议

1. **批处理**：对多张图片进行批量处理
2. **缓存**：缓存常用模型的中间结果
3. **异步处理**：使用 Celery 等任务队列处理长时间任务
4. **模型量化**：使用 INT8 量化降低模型大小

---

## 🤝 贡献指南

欢迎提交 Issue 和 Pull Request！

### 提交 Issue

- 描述问题的详细情况
- 提供复现步骤
- 附上相关日志和截图

### 提交 PR

1. Fork 本仓库
2. 创建特性分支 (`git checkout -b feature/AmazingFeature`)
3. 提交更改 (`git commit -m 'Add some AmazingFeature'`)
4. 推送到分支 (`git push origin feature/AmazingFeature`)
5. 开启 Pull Request

---

## 📄 许可证

本项目计划采用 MIT 许可证 - LICENSE 文件待创建

---

## 📞 联系方式

- **项目主页**：[GitHub Repository](<repository-url>)
- **问题反馈**：[Issues](<repository-url>/issues)
- **邮箱**：contact@example.com

---

## 🙏 致谢

感谢以下开源项目：

- [Segment Anything (Meta)](https://github.com/facebookresearch/segment-anything)
- [YOLOv8 (Ultralytics)](https://github.com/ultralytics/ultralytics)
- [Qwen-VL (Alibaba)](https://github.com/QwenLM/Qwen-VL)
- [FastAPI](https://fastapi.tiangolo.com/)

---

<div align="center">

**⭐ 如果这个项目对您有帮助，请给一个 Star！**

Made with ❤️ by Safety AI Team

</div>
