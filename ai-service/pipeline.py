import sys
import os

sys.path.append(os.path.join(os.path.dirname(__file__), "..", "third-party", "segment-anything-main"))

# Windows GBK 编码下 emoji 会崩溃，强制 UTF-8
if sys.platform == "win32":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")

import cv2
import json
import pathlib
import tempfile
import gc
import re
import threading
import traceback
from datetime import datetime
from typing import Optional, List, Dict

import torch
import numpy as np
from fastapi import FastAPI, File, UploadFile, HTTPException, Query
from fastapi.responses import JSONResponse, FileResponse
from fastapi.staticfiles import StaticFiles
from fastapi.middleware.cors import CORSMiddleware
from ultralytics import YOLO
from segment_anything import sam_model_registry, SamAutomaticMaskGenerator
from pydantic import BaseModel, Field

from dotenv import load_dotenv

load_dotenv(os.path.join(os.path.dirname(__file__), ".env"), override=True)

ENABLE_DEEPSEEK_REASONING = os.getenv("ENABLE_DEEPSEEK_REASONING", "false").lower() == "true"
if ENABLE_DEEPSEEK_REASONING:
    from deepseek_reasoner import deepseek_reason
else:
    deepseek_reason = None

from qwen_vl_module import qwen_vl_infer as llm_infer

from constants import (
    HAZARD_TYPE_MAP, HAZARD_LEVEL_MAP,
    DEFAULT_HAZARD_TYPE_ID, DEFAULT_HAZARD_LEVEL_ID,
    SH17_CLASS_NAMES, SH17_HAZARD_RULES,
    PPE_CLASSES, BODY_CLASSES,
)

MODEL_MODE = os.getenv("MODEL_MODE", "sh17")
SH17_MODEL_PATH = os.getenv(
    "SH17_MODEL_PATH",
    os.path.normpath(os.path.join(os.path.dirname(__file__), "..", "SH17dataset", "model_weights", "yolo8m.pt")),
)
ENABLE_RULE_INFERENCE = os.getenv("ENABLE_RULE_INFERENCE", "true").lower() == "true"
ENABLE_QWEN_INFERENCE = os.getenv("ENABLE_QWEN_INFERENCE", "true").lower() == "true"

if torch.cuda.is_available():
    # 设置 CUDA 内存分配策略，避免内存碎片化
    os.environ['PYTORCH_CUDA_ALLOC_CONF'] = 'max_split_size_mb:128'
    # 限制 PyTorch 使用的显存比例
    torch.cuda.set_per_process_memory_fraction(0.8, 0)  # 限制使用 80% 显存
    DEVICE = "cuda"
else:
    DEVICE = "cpu"

print(f"当前设备：{DEVICE}")
if DEVICE == "cuda":
    print(f"GPU 显存：{torch.cuda.get_device_properties(0).total_memory / 1024 ** 3:.2f} GB")

#  模型初始化（全局单例）
SAM_MODEL_TYPE = "vit_h"

def _find_sam_checkpoint():
    """多路径搜索 SAM 权重文件，优先项目本地 SH17dataset 目录。"""
    candidates = [
        os.path.normpath(os.path.join(os.path.dirname(__file__), "..", "SH17dataset", "sam_weights", "sam_vit_h_4b8939.pth")),
        os.path.normpath(os.path.join(os.path.dirname(__file__), "..", "models", "sam_vit_h_4b8939.pth")),
        "sam_vit_h_4b8939.pth",
    ]
    for p in candidates:
        if os.path.exists(p):
            return p
    raise FileNotFoundError(
        "未找到 SAM 模型权重 (sam_vit_h_4b8939.pth)。\n"
        "请将权重文件放在以下任一位置：\n"
        + "\n".join(f"  - {p}" for p in candidates)
    )

SAM_CHECKPOINT = _find_sam_checkpoint()
sam = None
mask_generator = None
yolo_model = None
sh17_model = None


def _init_sam():
    """内部函数：延迟加载 SAM 模型"""
    global sam, mask_generator
    if sam is None:
        print("正在加载 SAM 模型...")
        sam = sam_model_registry[SAM_MODEL_TYPE](checkpoint=SAM_CHECKPOINT)
        sam.to(DEVICE)
        mask_generator = SamAutomaticMaskGenerator(
            sam,
            points_per_side=16,
            pred_iou_thresh=0.92,
            stability_score_thresh=0.96,
            min_mask_region_area=200,
        )
        print("SAM 模型加载完成")
    return mask_generator


def _find_yolo8x_checkpoint():
    """多路径搜索 YOLOv8x 权重，优先项目本地 models/ 目录，避免依赖当前工作目录。"""
    candidates = [
        os.path.normpath(os.path.join(os.path.dirname(__file__), "..", "models", "yolov8x.pt")),
        os.path.normpath(os.path.join(os.path.dirname(__file__), "yolov8x.pt")),
        "yolov8x.pt",
    ]
    for p in candidates:
        if os.path.exists(p):
            return p
    return candidates[-1]


def _init_yolo():
    global yolo_model
    if yolo_model is None:
        print("正在加载 YOLOv8 模型...")
        original_load = torch.load

        def custom_load(*args, **kwargs):
            kwargs.setdefault('weights_only', False)
            return original_load(*args, **kwargs)

        torch.load = custom_load
        try:
            yolo_model = YOLO(_find_yolo8x_checkpoint())
        finally:
            torch.load = original_load

        print("YOLOv8 模型加载完成")
    return yolo_model


def _init_sh17_yolo():
    global sh17_model
    if sh17_model is None:
        model_path = SH17_MODEL_PATH
        if not os.path.exists(model_path):
            default_dir = os.path.normpath(os.path.join(os.path.dirname(__file__), "..", "SH17dataset", "model_weights"))
            raise FileNotFoundError(
                f"SH17 model not found at {model_path}. "
                f"Set SH17_MODEL_PATH in .env or place weights in {default_dir}"
            )
        print(f"正在加载 SH17 YOLO 模型: {model_path} ...")
        original_load = torch.load

        def custom_load(*args, **kwargs):
            kwargs.setdefault('weights_only', False)
            return original_load(*args, **kwargs)

        torch.load = custom_load
        try:
            sh17_model = YOLO(model_path)
        finally:
            torch.load = original_load

        print("SH17 YOLO 模型加载完成")
    return sh17_model


def release_gpu_cache():
    """Release PyTorch caching allocator fragments. Does NOT free model weights (they stay resident)."""
    gc.collect()
    if DEVICE == "cuda":
        torch.cuda.empty_cache()


def sam_segment(image_path):
    """
    使用 SAM 模型对图片进行区域分割

    Args:
        image_path: 图片路径

    Returns:
        list: 区域列表，每个区域包含 ID、坐标、置信度等信息
    """
    print("\n===== 1. 启动 SAM 区域像素级分割 =====")

    # 初始化 SAM 模型
    mg = _init_sam()

    image = cv2.imread(image_path)
    image_rgb = cv2.cvtColor(image, cv2.COLOR_BGR2RGB)

    # 降低分辨率以减少内存使用（可选）
    max_size = 1280
    scale = 1.0  # 默认缩放比例为1（不缩放）
    original_shape = image_rgb.shape[:2]  # 记录原始尺寸

    if max(image_rgb.shape[:2]) > max_size:
        scale = max_size / max(image_rgb.shape[:2])
        image_rgb = cv2.resize(image_rgb, None, fx=scale, fy=scale)
        print(f"图片已缩放至：{image_rgb.shape[1]}x{image_rgb.shape[0]} (缩放比例: {scale:.3f})")

    masks = mg.generate(image_rgb)

    regions = []
    for idx, mask in enumerate(masks[:5]):  # 限制区域数量
        x, y, w, h = mask["bbox"]
        # 将缩放后的坐标还原为原图坐标
        x_orig = int(x / scale)
        y_orig = int(y / scale)
        w_orig = int(w / scale)
        h_orig = int(h / scale)

        regions.append(
            {
                "region_id": idx + 1,
                "bbox": [x_orig, y_orig, x_orig + w_orig, y_orig + h_orig],
                "confidence": round(mask["stability_score"], 2),
                "region_type": "生产作业区域",
            }
        )
    print(f"SAM 完成，共识别 {len(regions)} 个区域")

    return regions


def yolo_detect(image_path):
    """
    使用 YOLOv8 模型检测图片中的目标对象

    Args:
        image_path: 图片路径

    Returns:
        list: 检测到的目标列表，每个目标包含名称、坐标、置信度
    """
    print("\n===== 2. 启动 YOLOv8 目标检测 =====")

    # 初始化 YOLO 模型
    model = _init_yolo()

    # 使用较小的图片尺寸进行检测
    results = model(image_path, imgsz=640, verbose=False)
    objects = []

    for res in results:
        for box in res.boxes:
            cls_name = res.names[int(box.cls)]
            conf = round(float(box.conf), 2)
            x1, y1, x2, y2 = map(int, box.xyxy[0])
            objects.append({
                "object_name": cls_name,
                "bbox": [x1, y1, x2, y2],
                "confidence": conf
            })

    print(f"YOLO 完成，共检测 {len(objects)} 个目标")

    return objects


def sh17_detect(image_path):
    print("\n===== 2. 启动 SH17 PPE 目标检测 =====")
    model = _init_sh17_yolo()
    results = model(image_path, imgsz=640, verbose=False)
    objects = []
    for res in results:
        for box in res.boxes:
            class_id = int(box.cls)
            cls_name = SH17_CLASS_NAMES.get(
                class_id, res.names.get(class_id, f"class_{class_id}")
            )
            conf = round(float(box.conf), 2)
            x1, y1, x2, y2 = map(int, box.xyxy[0])
            objects.append({
                "object_name": cls_name,
                "bbox": [x1, y1, x2, y2],
                "confidence": conf,
            })
    print(f"SH17 YOLO 完成，共检测 {len(objects)} 个目标")
    return objects


def sh17_rule_infer(sh17_objects, img_width, img_height):
    print("\n===== 4a. SH17 规则引擎推理 =====")
    if not sh17_objects:
        print("  无 SH17 检测目标，跳过规则推理")
        return []

    present_classes = {obj["object_name"] for obj in sh17_objects}
    local_vars = {
        "person_detected": "person" in present_classes,
        "helmet_detected": "helmet" in present_classes,
        "vest_detected": ("safety-vest" in present_classes or "safety-suit" in present_classes),
        "gloves_detected": "gloves" in present_classes,
        "hands_detected": "hands" in present_classes,
        "tool_detected": "tool" in present_classes,
        "face_guard_detected": ("face-guard" in present_classes or "face-mask" in present_classes),
    }

    hazards = []
    for rule in SH17_HAZARD_RULES:
        condition = rule["condition"]
        try:
            parts = condition.split(" AND ")
            match = True
            for part in parts:
                part = part.strip()
                negated = part.startswith("NOT ")
                var_name = part[4:] if negated else part
                value = local_vars.get(var_name, False)
                if negated:
                    if value:
                        match = False
                        break
                else:
                    if not value:
                        match = False
                        break
            if not match:
                continue
        except Exception:
            continue

        person_objs = [o for o in sh17_objects if o["object_name"] == "person"]
        main_obj = person_objs[0] if person_objs else sh17_objects[0]
        x1, y1, x2, y2 = main_obj["bbox"]
        bbox_json = json.dumps({"x": x1, "y": y1, "w": x2 - x1, "h": y2 - y1})
        bbox_json_pct = convert_bbox_to_percentage(bbox_json, img_width, img_height)
        score, confidence = calculate_hazard_score_and_confidence(rule["hazardLevelId"])
        hazards.append({
            "hazardTypeId": rule["hazardTypeId"],
            "hazardLevelId": rule["hazardLevelId"],
            "score": score,
            "confidence": confidence,
            "bboxJson": bbox_json_pct,
            "segmentJson": None,
            "reasonText": rule["reasonText"],
            "ruleMatchJson": json.dumps({
                "rule_id": rule["rule_id"],
                "detected_classes": sorted(present_classes),
            }),
        })
        print(f"  规则匹配: {rule['rule_id']} -> hazardTypeId={rule['hazardTypeId']}")

    print(f"SH17 规则推理完成，发现 {len(hazards)} 个隐患")
    return hazards


def convert_bbox_to_percentage(bbox_json: str, img_width: int, img_height: int) -> str:
    """
    将像素坐标转换为百分比坐标

    Args:
        bbox_json: 边界框 JSON 字符串，格式如 {"x": 100, "y": 200, "w": 50, "h": 60}
        img_width: 图片宽度（像素）
        img_height: 图片高度（像素）

    Returns:
        str: 转换后的百分比坐标 JSON 字符串，格式如 {"x": 10.5, "y": 20.3, "w": 5.2, "h": 6.1}
    """
    import re as re_module

    try:
        # 解析 JSON 字符串
        if isinstance(bbox_json, str):
            bbox = json.loads(bbox_json)
        else:
            bbox = bbox_json

        # 转换为百分比（保留两位小数）
        x_pct = round((bbox['x'] / img_width) * 100, 2)
        y_pct = round((bbox['y'] / img_height) * 100, 2)
        w_pct = round((bbox['w'] / img_width) * 100, 2)
        h_pct = round((bbox['h'] / img_height) * 100, 2)

        # 返回新的 JSON 字符串
        return json.dumps({"x": x_pct, "y": y_pct, "w": w_pct, "h": h_pct})

    except json.JSONDecodeError as e:
        # JSON 解析失败，尝试修复不规范格式
        print(f"   ⚠️ bboxJson 格式错误，尝试修复: {bbox_json}")
        try:
            if isinstance(bbox_json, str):
                # 策略1：使用更智能的正则表达式提取 x, y, w, h
                x_match = re_module.search(r'"x"\s*:\s*(\d+)', bbox_json)
                y_match = re_module.search(r'"y"\s*:\s*(\d+)', bbox_json)
                w_match = re_module.search(r'"w"\s*:\s*(\d+)', bbox_json)
                h_match = re_module.search(r'"h"\s*:\s*(\d+)', bbox_json)

                if x_match and y_match and w_match and h_match:
                    x = int(x_match.group(1))
                    y = int(y_match.group(1))
                    w = int(w_match.group(1))
                    h = int(h_match.group(1))

                    # 转换为百分比
                    x_pct = round((x / img_width) * 100, 2)
                    y_pct = round((y / img_height) * 100, 2)
                    w_pct = round((w / img_width) * 100, 2)
                    h_pct = round((h / img_height) * 100, 2)

                    print(
                        f"   ✅ 修复成功: x={x}, y={y}, w={w}, h={h} -> x={x_pct}%, y={y_pct}%, w={w_pct}%, h={h_pct}%")
                    return json.dumps({"x": x_pct, "y": y_pct, "w": w_pct, "h": h_pct})
                
                # 策略2：处理只有"x"字段名，后面跟着逗号分隔的数字（如 {"x":187,2,342,570}）
                # 匹配 "x": 后跟一个数字，然后用逗号分隔的其他数字
                x_only_match = re_module.search(r'"x"\s*:\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)', bbox_json)
                if x_only_match:
                    x = int(x_only_match.group(1))
                    y = int(x_only_match.group(2))
                    w = int(x_only_match.group(3))
                    h = int(x_only_match.group(4))
                    
                    print(f"   ℹ️ 检测到简化格式，提取: x={x}, y={y}, w={w}, h={h}")
                    
                    # 转换为百分比
                    x_pct = round((x / img_width) * 100, 2)
                    y_pct = round((y / img_height) * 100, 2)
                    w_pct = round((w / img_width) * 100, 2)
                    h_pct = round((h / img_height) * 100, 2)

                    print(
                        f"   ✅ 修复成功: [{x}, {y}, {w}, {h}] -> x={x_pct}%, y={y_pct}%, w={w_pct}%, h={h_pct}%")
                    return json.dumps({"x": x_pct, "y": y_pct, "w": w_pct, "h": h_pct})
                
                # 策略3：如果键名匹配失败，尝试提取前4个数字（兼容旧格式）
                print(f"   ⚠️ 无法通过键名提取，尝试按位置提取数字...")
                all_numbers = re_module.findall(r'\d+', bbox_json)
                if len(all_numbers) >= 4:
                    # 直接使用提取的前4个数字（不过滤，避免过滤掉小坐标值）
                    x, y, w, h = int(all_numbers[0]), int(all_numbers[1]), int(all_numbers[2]), int(all_numbers[3])

                    # 转换为百分比
                    x_pct = round((x / img_width) * 100, 2)
                    y_pct = round((y / img_height) * 100, 2)
                    w_pct = round((w / img_width) * 100, 2)
                    h_pct = round((h / img_height) * 100, 2)

                    print(
                        f"   ✅ 按位置修复成功: [{x}, {y}, {w}, {h}] -> [{x_pct}%, {y_pct}%, {w_pct}%, {h_pct}%]")
                    return json.dumps({"x": x_pct, "y": y_pct, "w": w_pct, "h": h_pct})

                print(f"   ❌ 修复失败: 无法提取足够的坐标数据")

        except Exception as fix_error:
            print(f"   ❌ 修复失败: {fix_error}")
            import traceback
            traceback.print_exc()

        # 返回原始数据
        return bbox_json if isinstance(bbox_json, str) else json.dumps(bbox_json)

    except Exception as e:
        print(f"   ⚠️ 坐标转换失败: {e}，保持原始坐标")
        return bbox_json if isinstance(bbox_json, str) else json.dumps(bbox_json)


def is_inside_region(obj_box, region_box):
    """
    IOU 交集判定：目标 bbox 与区域 bbox 交集 ≥ 20% 即认为关联。
    替换原先的严格完全包含，避免 SAM 区块边缘误杀有效检出。

    Args:
        obj_box: 目标边界框 [x1, y1, x2, y2]
        region_box: 区域边界框 [x1, y1, x2, y2]

    Returns:
        bool: 是否有足够的空间交集
    """
    ox1, oy1, ox2, oy2 = obj_box
    rx1, ry1, rx2, ry2 = region_box
    ix1, iy1 = max(ox1, rx1), max(oy1, ry1)
    ix2, iy2 = min(ox2, rx2), min(oy2, ry2)
    if ix1 >= ix2 or iy1 >= iy2:
        return False
    inter = (ix2 - ix1) * (iy2 - iy1)
    obj_area = (ox2 - ox1) * (oy2 - oy1)
    if obj_area <= 0:
        return False
    return inter / obj_area >= 0.2


def calculate_hazard_score_and_confidence(hazard_level_id: int) -> tuple:
    """
    根据隐患等级计算 score 和 confidence

    Args:
        hazard_level_id: 隐患等级ID（1=一般隐患, 2=较大隐患, 3=重大隐患）

    Returns:
        tuple: (score, confidence)
            - score: 隐患评分（0-100，越高风险越低）
            - confidence: 置信度（0-1）
    """
    # 等级映射到分数和置信度
    level_config = {
        1: {"score": 85.0, "confidence": 0.85},  # 一般隐患（低）
        2: {"score": 60.0, "confidence": 0.75},  # 较大隐患（中）
        3: {"score": 30.0, "confidence": 0.90}  # 重大隐患（高）
    }

    config = level_config.get(hazard_level_id, level_config[2])  # 默认较大隐患
    return config["score"], config["confidence"]


def filter_objects_in_regions(objects, regions):
    """
    筛选位于区域内的有效目标

    Args:
        objects: 目标列表
        regions: 区域列表

    Returns:
        list: 位于区域内的有效目标列表
    """
    print("\n===== 3. 跨模态对齐：筛选区域内目标 =====")
    filtered = []
    for obj in objects:
        for reg in regions:
            if is_inside_region(obj["bbox"], reg["bbox"]):
                filtered.append(obj)
                break
    print(f"筛选后有效目标：{len(filtered)} 个")
    return filtered


def _build_hazard_item(hazard_type_id, hazard_level_id, bbox_json, reason_text,
                       img_width=None, img_height=None):
    """Build a standardized hazard result dict. Converts bbox to percentage coordinates if dimensions provided."""
    if bbox_json and img_width and img_height:
        bbox_json = convert_bbox_to_percentage(bbox_json, img_width, img_height)
    score, confidence = calculate_hazard_score_and_confidence(hazard_level_id)
    return {
        "hazardTypeId": hazard_type_id,
        "hazardLevelId": hazard_level_id,
        "score": score,
        "confidence": confidence,
        "bboxJson": bbox_json,
        "segmentJson": None,
        "reasonText": reason_text,
        "ruleMatchJson": None,
    }


def _make_fallback_hazard(raw_text):
    """Return a default hazard entry used when parsing fails."""
    return _build_hazard_item(
        DEFAULT_HAZARD_TYPE_ID, DEFAULT_HAZARD_LEVEL_ID,
        json.dumps({"x": 50, "y": 50, "w": 20, "h": 20}),
        f"AI 分析结果解析失败，请人工复核。原始输出：{raw_text[:100]}",
    )


def parse_qwen_vl_result(qwen_text: str, image_path: str = None) -> List[Dict]:
    img_width, img_height = None, None
    if image_path:
        img = cv2.imread(image_path)
        if img is not None:
            img_height, img_width = img.shape[:2]
            print(f"   图片尺寸: {img_width}x{img_height}")

    def _normalize_items(items, use_names=False):
        """Convert a list of raw hazard dicts into standardized format.
        When use_names=True, expects hazardTypeName/hazardLevelName keys and advice for reason."""
        cleaned = []
        for item in items:
            if not isinstance(item, dict):
                continue
            if use_names:
                hazard_type_id = HAZARD_TYPE_MAP.get(item.get('hazardTypeName', ''), DEFAULT_HAZARD_TYPE_ID)
                hazard_level_id = HAZARD_LEVEL_MAP.get(item.get('hazardLevelName', ''), DEFAULT_HAZARD_LEVEL_ID)
                reason = item.get('reasonText') or item.get('advice')
            else:
                hazard_type_id = item.get('hazardTypeId', DEFAULT_HAZARD_TYPE_ID)
                hazard_level_id = item.get('hazardLevelId', DEFAULT_HAZARD_LEVEL_ID)
                reason = item.get('reasonText')
            item_bbox = item.get('bboxJson')
            cleaned.append(_build_hazard_item(hazard_type_id, hazard_level_id, item_bbox, reason,
                                              img_width, img_height))
        return cleaned

    try:
        qwen_text = qwen_text.strip()

        # Strategy 1: Direct JSON array
        if qwen_text.startswith('['):
            results = json.loads(qwen_text)
            if isinstance(results, list):
                return _normalize_items(results)

        # Strategy 2: JSON in markdown code fence
        if '```json' in qwen_text:
            match = re.search(r'```json\s*(.*?)\s*```', qwen_text, re.DOTALL)
            if match:
                results = json.loads(match.group(1))
                if isinstance(results, list):
                    return _normalize_items(results)

        # Strategy 3: Old text-format (key-value lines)
        if '违规：是' in qwen_text or '违规: 是' in qwen_text:
            type_match = re.search(r'违规类型[：:](.+?)(?:\n|$)', qwen_text)
            level_match = re.search(r'等级[：:](.+?)(?:\n|$)', qwen_text)
            desc_match = re.search(r'描述[：:](.+?)(?:\n|$)', qwen_text)

            hazard_type_name = type_match.group(1).strip() if type_match else "缺少安全警示标志"
            hazard_level_name = level_match.group(1).strip() if level_match else "中"
            description = desc_match.group(1).strip() if desc_match else qwen_text

            hazard_type_id = HAZARD_TYPE_MAP.get(hazard_type_name, DEFAULT_HAZARD_TYPE_ID)
            hazard_level_id = HAZARD_LEVEL_MAP.get(hazard_level_name, DEFAULT_HAZARD_LEVEL_ID)

            return [_build_hazard_item(hazard_type_id, hazard_level_id, None,
                                       f"建议整改：{description}")]

        return []

    except json.JSONDecodeError as e:
        print(f"⚠️ JSON 解析失败: {e}")
        print(f"   原始内容: {qwen_text[:300]}")

        def _fix_bbox_json(match):
            bbox_content = match.group(1)
            if '"x":' in bbox_content or "'x':" in bbox_content:
                x_m = re.search(r'["\']?x["\']?\s*[:=]\s*(\d+)', bbox_content)
                y_m = re.search(r'["\']?y["\']?\s*[:=]\s*(\d+)', bbox_content)
                w_m = re.search(r'["\']?w["\']?\s*[:=]\s*(\d+)', bbox_content)
                h_m = re.search(r'["\']?h["\']?\s*[:=]\s*(\d+)', bbox_content)
                if x_m and y_m and w_m and h_m:
                    x, y, w, h = x_m.group(1), y_m.group(1), w_m.group(1), h_m.group(1)
                    return f'"bboxJson": "{{\\"x\\":{x},\\"y\\":{y},\\"w\\":{w},\\"h\\":{h}}}"'
            return match.group(0)

        try:
            qwen_text_fixed = re.sub(
                r'"bboxJson":\s*"([^"]*(?:"[^"]*)*[^"]*)"',
                _fix_bbox_json, qwen_text
            )

            # Try parsing the fixed JSON array
            if qwen_text_fixed.startswith('['):
                try:
                    results = json.loads(qwen_text_fixed)
                    if isinstance(results, list):
                        cleaned = _normalize_items(results, use_names=('hazardTypeName' in qwen_text_fixed))
                        if cleaned:
                            print(f"✅ 修复后成功解析 {len(cleaned)} 个隐患")
                            return cleaned
                except json.JSONDecodeError:
                    pass

            # Try extracting individual hazard objects from malformed text
            hazard_pattern = r'\{[^}]*(?:"hazardTypeId"|"hazardTypeName")[^}]*(?:"hazardLevelId"|"hazardLevelName")[^}]*\}'
            matches = re.findall(hazard_pattern, qwen_text_fixed, re.DOTALL)

            if matches:
                print(f"   尝试从截断的 JSON 中提取 {len(matches)} 个隐患对象...")
                cleaned = []
                for match in matches:
                    try:
                        match_fixed = re.sub(
                            r'"bboxJson"\s*:\s*"([^"]*(?:"[^"]*)*[^"]*)"',
                            _fix_bbox_json, match
                        )
                        hazard = json.loads(match_fixed)
                        use_names = 'hazardTypeName' in hazard
                        if use_names:
                            hazard_type_id = HAZARD_TYPE_MAP.get(hazard.get('hazardTypeName', ''), DEFAULT_HAZARD_TYPE_ID)
                            hazard_level_id = HAZARD_LEVEL_MAP.get(hazard.get('hazardLevelName', ''), DEFAULT_HAZARD_LEVEL_ID)
                            reason = hazard.get('reasonText') or hazard.get('advice')
                        else:
                            hazard_type_id = hazard.get('hazardTypeId', DEFAULT_HAZARD_TYPE_ID)
                            hazard_level_id = hazard.get('hazardLevelId', DEFAULT_HAZARD_LEVEL_ID)
                            reason = hazard.get('reasonText') or hazard.get('advice')
                        cleaned.append(_build_hazard_item(hazard_type_id, hazard_level_id,
                                                          hazard.get('bboxJson'), reason,
                                                          img_width, img_height))
                    except json.JSONDecodeError:
                        continue

                if cleaned:
                    print(f"✅ 成功从截断 JSON 中提取 {len(cleaned)} 个隐患")
                    return cleaned

            # Try partial array extraction
            array_match = re.search(r'\[.*?\}(?:\s*,\s*\{[^}]*\})*\s*\]', qwen_text, re.DOTALL)
            if array_match:
                try:
                    results = json.loads(array_match.group(0))
                    if isinstance(results, list):
                        cleaned = _normalize_items(results, use_names=True)
                        print(f"✅ 从部分 JSON 中解析成功，共 {len(cleaned)} 个隐患")
                        return cleaned
                except json.JSONDecodeError:
                    pass

        except Exception as repair_error:
            print(f"   JSON 修复也失败: {repair_error}")

        return [_make_fallback_hazard(qwen_text)]

    except Exception as e:
        print(f"⚠️ 解析 Qwen-VL 结果失败: {e}")
        traceback.print_exc()
        return [_make_fallback_hazard(qwen_text)]


def safety_check(image_path, regions, objects, sh17_mode=False):
    """
    使用 Qwen-VL 进行安全隐患分析

    Args:
        image_path: 图片路径
        regions: 区域列表
        objects: 有效目标列表
        sh17_mode: 是否为 SH17 模式（传递 PPE 上下文给 Qwen-VL）

    Returns:
        list: 隐患列表
    """
    print("\n===== 4b. Qwen-VL-Max 隐患识别推理 =====")
    # 全量安全规则上下文 — 覆盖 32 类隐患
    rules = """请根据图片内容，对照以下安全生产检查项逐项排查：
PPE防护：安全帽/反光背心/面罩/护目镜/手套/安全鞋是否佩戴
消防安全：是否吸烟/明火/消防通道堵塞/灭火器缺失
电气安全：电线私拉乱接/配电箱未上锁/漏电保护缺失
高处作业：临边无防护栏/未系安全带/脚手架不规范
机械安全：设备无防护装置/吊装钢丝绳磨损/挖掘机回转半径站人
危化品：存储不合规/气瓶未固定/粉尘无防爆措施
环境安全：警示标志缺失/安全通道标识缺失/照明不足
特殊作业：受限空间无通风/拆除无人监护/恶劣天气冒险作业"""
    qwen_text = llm_infer(image_path, regions, objects, rules, sh17_mode=sh17_mode)

    hazards = parse_qwen_vl_result(qwen_text, image_path)

    print(f"Qwen-VL 分析完成，发现 {len(hazards)} 个隐患")
    return hazards


def hazard_recognition_pipeline(image_path):
    """
    完整的安全生产隐患三级识别流程

    Args:
        image_path: 输入图片路径

    Returns:
        dict: 包含以下字段的字典
            - status (str): 处理状态 ("success" 或 "error")
            - message (str): 处理消息
            - data (dict): 详细数据
                - regions (list): 识别到的作业区域
                - detected_objects (list): 检测到的所有目标
                - valid_objects_in_regions (list): 区域内的有效目标
                - hazard_analysis (str): 隐患分析结果
    """
    print("\n" + "=" * 60)
    print("开始处理图片：", image_path)
    print("=" * 60)

    try:
        try:
            st = os.stat(image_path)
            file_size = st.st_size / (1024 * 1024)
        except FileNotFoundError:
            raise FileNotFoundError(f"图片文件不存在：{image_path}")
        print(f"图片大小：{file_size:.2f} MB")
        if file_size > 10:
            print("⚠️ 警告：图片较大，建议压缩后上传")

        use_sh17 = MODEL_MODE in ("sh17", "dual")

        # 1. 区域识别
        regions = sam_segment(image_path)

        # 2. 对象识别
        if MODEL_MODE == "coco":
            objects = yolo_detect(image_path)
        elif MODEL_MODE == "dual":
            coco_objects = yolo_detect(image_path)
            sh17_objects = sh17_detect(image_path)
            for obj in sh17_objects:
                obj["object_name"] = f"sh17:{obj['object_name']}"
            objects = coco_objects + sh17_objects
        else:
            objects = sh17_detect(image_path)

        # 3. 跨模态对齐
        valid_objects = filter_objects_in_regions(objects, regions)

        # 4. 隐患推理
        hazards = []
        img = cv2.imread(image_path)
        img_h, img_w = img.shape[:2] if img is not None else (0, 0)

        # 4a. SH17 规则引擎推理 — 使用全量对象，不依赖跨模态筛选
        if use_sh17 and ENABLE_RULE_INFERENCE:
            rule_objects = []
            for o in objects:
                if MODEL_MODE == "dual" and o["object_name"].startswith("sh17:"):
                    o_copy = dict(o)
                    o_copy["object_name"] = o["object_name"][5:]
                    rule_objects.append(o_copy)
                elif MODEL_MODE != "dual" and not o.get("object_name", "").startswith("sh17:"):
                    rule_objects.append(o)
            rule_hazards = sh17_rule_infer(rule_objects, img_w, img_h)
            hazards.extend(rule_hazards)

        # 4b. Qwen-VL 推理 — 传入全量对象，让其自行判断
        if ENABLE_QWEN_INFERENCE:
            qwen_hazards = safety_check(
                image_path, regions, objects,
                sh17_mode=use_sh17,
            )
            existing_types = {h["hazardTypeId"] for h in hazards}
            for h in qwen_hazards:
                if h["hazardTypeId"] not in existing_types:
                    hazards.append(h)

        # 4c. DeepSeek 纯文本推理校验 — 传入全量对象
        if ENABLE_DEEPSEEK_REASONING and deepseek_reason:
            print("\n===== 4c. DeepSeek 文本推理校验 =====")
            try:
                suggestions = deepseek_reason(
                    regions, objects, hazards,
                    sh17_mode=use_sh17,
                )
                for s in suggestions:
                    action = s.get("action", "add")
                    hid = s.get("hazardTypeId")
                    lid = s.get("hazardLevelId")
                    reason = s.get("reasonText", "")
                    if action == "correct":
                        orig_id = s.get("originalHazardTypeId")
                        for h in hazards:
                            if h.get("hazardTypeId") == orig_id:
                                h["hazardTypeId"] = hid
                                h["hazardLevelId"] = lid
                                h["reasonText"] = reason
                                h["ruleMatchJson"] = json.dumps(
                                    {"deepseek_corrected": True})
                                print(f"  DeepSeek 修正: hazardTypeId {orig_id} → {hid}")
                                break
                    else:
                        score, confidence = calculate_hazard_score_and_confidence(lid)
                        hazards.append({
                            "hazardTypeId": hid,
                            "hazardLevelId": lid,
                            "score": score,
                            "confidence": confidence * 0.9,
                            "bboxJson": hazards[0]["bboxJson"] if hazards else '{"x":50,"y":50,"w":20,"h":20}',
                            "segmentJson": None,
                            "reasonText": reason,
                            "ruleMatchJson": json.dumps(
                                {"deepseek_supplement": True}),
                        })
                        print(f"  DeepSeek 补充: hazardTypeId={hid}")
            except Exception as e:
                print(f"  DeepSeek 校验异常（已跳过）: {e}")

        # 5. 构建响应数据
        response_data = {
            "status": "success",
            "message": "隐患识别完成",
            "data": {
                "results": hazards
            }
        }

        print(f"\n{'=' * 60}")
        print(f"隐患识别完成，共发现 {len(hazards)} 个隐患")
        print(f"{'=' * 60}\n")

        return response_data

    except Exception as e:
        error_msg = f"隐患识别失败：{str(e)}"
        print(f"\n❌ {error_msg}")
        return {
            "status": "error",
            "message": error_msg,
            "data": None
        }
    finally:
        release_gpu_cache()


class HazardResult(BaseModel):
    """隐患结果模型"""
    hazardTypeId: int = Field(..., description="隐患类型ID")
    hazardLevelId: int = Field(..., description="隐患等级ID")
    score: float = Field(0.0, description="隐患评分（0-100，越高风险越低）")
    confidence: float = Field(0.0, description="置信度（0-1）")
    bboxJson: Optional[str] = Field(None, description="隐患位置边界框 JSON 字符串（百分比坐标 0-100）")
    segmentJson: Optional[str] = Field(None, description="分割信息（固定为null）")
    reasonText: Optional[str] = Field(None, description="安全建议")
    ruleMatchJson: Optional[str] = Field(None, description="规则匹配信息（固定为null）")


class RecognitionData(BaseModel):
    """识别数据模型"""
    results: List[HazardResult] = Field(..., description="隐患结果列表")


class RecognitionSummary(BaseModel):
    """识别统计信息"""
    regions_count: int = Field(..., description="识别区域数")
    objects_count: int = Field(..., description="检测目标数")
    valid_objects_count: int = Field(..., description="区域内有效目标数")
    hazards_count: int = Field(0, description="发现的隐患数")


class RecognitionResult(BaseModel):
    """识别结果模型"""
    status: str = Field(..., description="处理状态: success/error")
    message: str = Field(..., description="处理消息")
    data: Optional[RecognitionData] = Field(None, description="详细数据")
    summary: Optional[RecognitionSummary] = Field(None, description="识别统计")


class HazardRecognitionService:
    """隐患识别业务服务类"""

    def __init__(self):
        """初始化服务"""
        pass

    def process_image(self, image_path: str) -> RecognitionResult:
        """
        处理图片并进行隐患识别

        Args:
            image_path: 图片文件路径

        Returns:
            RecognitionResult: 识别结果对象
        """
        # 调用原有的识别流程
        result_dict = hazard_recognition_pipeline(image_path)

        # 转换为标准数据模型
        if result_dict["status"] == "success":
            hazards = result_dict["data"]["results"]

            # 将字典列表转换为 HazardResult 对象列表
            hazard_objects = [HazardResult(**hazard) for hazard in hazards]

            recognition_data = RecognitionData(results=hazard_objects)

            summary = RecognitionSummary(
                regions_count=0,  # 新格式不再返回区域信息
                objects_count=0,  # 新格式不再返回目标信息
                valid_objects_count=0,
                hazards_count=len(hazards)
            )

            return RecognitionResult(
                status="success",
                message="隐患识别完成",
                data=recognition_data,
                summary=summary
            )
        else:
            return RecognitionResult(
                status="error",
                message=result_dict["message"],
                data=None
            )


# 创建全局服务实例
recognition_service = HazardRecognitionService()

# 告警管理器（懒加载单例，跨请求保留去重状态；非 API 模式不会创建）
_alert_manager = None


def get_alert_manager():
    """懒加载 AlertManager 单例。load_dotenv 在模块导入早期已执行，env 可用。"""
    global _alert_manager
    if _alert_manager is None:
        from alert_manager import AlertManager
        _alert_manager = AlertManager()
    return _alert_manager


# = 工具函数（保持向后兼容）
def interactive_mode():
    """
    交互式命令行模式，用户可以上传图片进行隐患识别
    """
    print("\n" + "=" * 60)
    print("🔍 安全生产隐患识别系统 - 交互模式")
    print("=" * 60)
    print("\n使用说明：")
    print("1. 输入图片路径进行隐患识别")
    print("2. 输入 'help' 查看帮助信息")
    print("3. 输入 'quit' 或 'exit' 退出程序")
    print("4. 输入 'status' 查看系统状态")
    print("5. 直接按回车可测试默认图片 (test.jpg)")
    print("=" * 60 + "\n")

    while True:
        try:
            user_input = input("请输入图片路径: ").strip()

            # 去除可能存在的引号（单引号或双引号）
            if user_input and user_input[0] in ['"', "'"] and user_input[-1] in ['"', "'"]:
                user_input = user_input[1:-1].strip()

            # 退出命令
            if user_input.lower() in ['quit', 'exit', 'q']:
                print("\n感谢使用，再见！👋\n")
                break

            # 帮助信息
            elif user_input.lower() in ['help', 'h', '?']:
                print("\n" + "-" * 60)
                print("📖 帮助信息")
                print("-" * 60)
                print("支持的图片格式: JPG, JPEG, PNG")
                print("建议图片大小: 不超过 10MB")
                print("\n可用命令:")
                print("  - help/h/?    : 显示此帮助信息")
                print("  - status      : 查看系统状态")
                print("  - quit/q      : 退出程序")
                print("  - 直接回车    : 使用默认测试图片 test.jpg")
                print("-" * 60 + "\n")
                continue

            # 查看系统状态
            elif user_input.lower() == 'status':
                info = get_system_info()
                print("\n" + "-" * 60)
                print("📊 系统状态")
                print("-" * 60)
                print(f"运行设备: {info['device'].upper()}")
                if info['gpu_memory_gb']:
                    print(f"GPU 显存: {info['gpu_memory_gb']} GB")
                print(f"SAM 模型: {'✅ 已加载' if info['sam_loaded'] else '❌ 未加载'}")
                print(f"YOLO 模型: {'✅ 已加载' if info['yolo_loaded'] else '❌ 未加载'}")
                print("-" * 60 + "\n")
                continue

            # 使用默认测试图片
            elif user_input == '':
                image_path = os.path.join(os.path.dirname(__file__), 'test.jpg')
                if not os.path.exists(image_path):
                    print(f"\n⚠️ 警告: 默认测试图片 {image_path} 不存在\n")
                    continue
            else:
                image_path = user_input

            # 验证文件是否存在
            if not os.path.exists(image_path):
                print(f"\n❌ 错误: 文件不存在 - {image_path}\n")
                continue

            # 验证文件类型
            valid_extensions = ['.jpg', '.jpeg', '.png']
            file_ext = os.path.splitext(image_path)[1].lower()
            if file_ext not in valid_extensions:
                print(f"\n❌ 错误: 不支持的文件格式 '{file_ext}'")
                print(f"支持的格式: {', '.join(valid_extensions)}\n")
                continue

            # 执行隐患识别
            print(f"\n🔄 开始处理图片: {image_path}")
            result_obj = recognition_service.process_image(image_path)

            # 转换为字典格式用于显示
            result = {
                'status': result_obj.status,
                'message': result_obj.message,
                'data': result_obj.data,
                'summary': result_obj.summary
            }

            # 显示结果
            if result['status'] == 'success':
                data = result['data']  # RecognitionData 对象
                summary = result['summary']  # RecognitionSummary 对象

                print("\n" + "=" * 60)
                print("✅ 识别完成 - 结果摘要")
                print("=" * 60)
                print(f"🎯 发现隐患数: {summary.hazards_count}")

                # 显示隐患列表
                if data and data.results:
                    print(f"\n📋 隐患详情 (共 {len(data.results)} 个):")
                    print("-" * 60)
                    for idx, hazard in enumerate(data.results, 1):
                        print(f"\n隐患 {idx}:")
                        print(f"  类型ID: {hazard.hazardTypeId}")
                        print(f"  等级ID: {hazard.hazardLevelId}")
                        print(f"  建议: {hazard.reasonText}")
                        print(f"  位置: {hazard.bboxJson}")
                    print("-" * 60)
                else:
                    print("\n✅ 未发现安全隐患，现场安全状况良好！")

                # 询问是否保存详细结果
                save_option = input("\n是否保存详细结果到 JSON 文件? (y/n): ").strip().lower()
                if save_option == 'y':
                    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
                    project_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
                    output_file = os.path.join(project_root, f"result_{timestamp}.json")
                    # 将 Pydantic 模型转换为字典
                    result_dict = {
                        'status': result_obj.status,
                        'message': result_obj.message,
                        'data': result_obj.data.model_dump() if result_obj.data else None,
                        'summary': result_obj.summary.model_dump() if result_obj.summary else None
                    }
                    with open(output_file, 'w', encoding='utf-8') as f:
                        json.dump(result_dict, f, ensure_ascii=False, indent=2)
                    print(f"✅ 结果已保存到: {output_file}\n")
            else:
                print(f"\n❌ 识别失败: {result['message']}\n")

            print()

        except KeyboardInterrupt:
            print("\n\n感谢使用，再见！👋\n")
            break
        except Exception as e:
            print(f"\n❌ 发生错误: {str(e)}\n")
            traceback.print_exc()


def watch_mode(dirs, interval=30, pattern="*.jpg;*.jpeg;*.png", camera_id=None,
               processed_action="move"):
    """监控目录模式：轮询指定目录，发现新图片即识别并派发分级告警。

    Args:
        dirs: 监控目录列表
        interval: 轮询间隔秒数
        pattern: 文件匹配模式，分号分隔的 glob（如 "*.jpg;*.png"）
        camera_id: 摄像头/点位标识，用于告警定位
        processed_action: 已处理图片的处置策略：
            "move" - 移动到 processed/ 子目录（默认，避免重复识别，但会改变原目录）
            "copy" - 复制到 processed/ 子目录，保留原图（内存内去重避免重复识别）
            "none" - 原图保持不动（内存内去重避免重复识别）
    """
    import fnmatch
    import shutil
    import time

    from alert_manager import AlertManager

    patterns = [p.strip() for p in pattern.split(";") if p.strip()]
    watch_dirs = [os.path.abspath(d) for d in dirs]
    for d in watch_dirs:
        os.makedirs(d, exist_ok=True)

    if processed_action not in ("move", "copy", "none"):
        print(f"⚠️ 未知的 processed_action='{processed_action}'，回退为 'move'")
        processed_action = "move"

    alert_manager = AlertManager()

    # copy/none 模式不移动原图，需在内存内记录已处理文件避免重复识别
    # key = f"{abspath}:{mtime_ns}"，文件被覆盖更新（mtime 变化）时会重新识别
    processed_seen = set()

    print("\n" + "=" * 60)
    print("🔍 安全生产隐患识别系统 - 监控目录模式")
    print("=" * 60)
    print(f"监控目录: {', '.join(watch_dirs)}")
    print(f"轮询间隔: {interval}s")
    print(f"匹配模式: {patterns}")
    print(f"点位标识: {camera_id or '未指定'}")
    print(f"处置策略: {processed_action}")
    print("按 Ctrl+C 停止监控")
    print("=" * 60 + "\n")

    def _matches(name):
        return any(fnmatch.fnmatch(name.lower(), pat.lower()) for pat in patterns)

    try:
        while True:
            for wd in watch_dirs:
                processed_dir = os.path.join(wd, "processed")
                os.makedirs(processed_dir, exist_ok=True)
                try:
                    entries = list(os.scandir(wd))
                except FileNotFoundError:
                    continue

                for entry in entries:
                    if not entry.is_file():
                        continue
                    name = entry.name
                    # 跳过临时文件与非匹配文件
                    if name.startswith(".") or not _matches(name):
                        continue

                    image_path = entry.path

                    # copy/none 模式：原图保留在原目录，用 (路径, mtime) 去重避免重复识别
                    seen_key = None
                    if processed_action != "move":
                        try:
                            seen_key = f"{image_path}:{entry.stat().st_mtime_ns}"
                        except OSError:
                            seen_key = image_path
                        if seen_key in processed_seen:
                            continue

                    print(f"\n🆕 发现新图片: {image_path}")
                    try:
                        result = hazard_recognition_pipeline(image_path)
                        if result.get("status") == "success" and result.get("data"):
                            hazards = result["data"].get("results", [])
                            print(f"  识别完成，发现 {len(hazards)} 个隐患，派发告警...")
                            alert_manager.dispatch(hazards, image_path=image_path, camera_id=camera_id)
                        else:
                            print(f"  ⚠️ 识别失败: {result.get('message', '未知错误')}")
                    except Exception as e:
                        print(f"  ❌ 处理图片异常（已跳过）: {e}")
                        traceback.print_exc()
                    finally:
                        # 按处置策略处理已识别图片
                        if processed_action == "move":
                            # 移动到 processed/ 避免重复识别（会改变原目录内容）
                            try:
                                dest = os.path.join(processed_dir, name)
                                if os.path.exists(dest):
                                    base, ext = os.path.splitext(name)
                                    dest = os.path.join(
                                        processed_dir,
                                        f"{base}_{datetime.now().strftime('%H%M%S%f')}{ext}",
                                    )
                                shutil.move(image_path, dest)
                            except Exception as move_err:
                                print(f"  ⚠️ 移动已处理文件失败（已忽略）: {move_err}")
                        elif processed_action == "copy":
                            # 复制副本到 processed/，保留原图；内存内去重避免重复识别
                            try:
                                dest = os.path.join(processed_dir, name)
                                if os.path.exists(dest):
                                    base, ext = os.path.splitext(name)
                                    dest = os.path.join(
                                        processed_dir,
                                        f"{base}_{datetime.now().strftime('%H%M%S%f')}{ext}",
                                    )
                                shutil.copy2(image_path, dest)
                            except Exception as copy_err:
                                print(f"  ⚠️ 复制已处理文件失败（已忽略）: {copy_err}")
                            if seen_key:
                                processed_seen.add(seen_key)
                        else:
                            # none：原图保持不动，仅内存内去重
                            if seen_key:
                                processed_seen.add(seen_key)
                        release_gpu_cache()

            time.sleep(interval)
    except KeyboardInterrupt:
        print("\n\n监控已停止，再见！👋\n")


#  创建 FastAPI 应用
app = FastAPI(
    title="安全生产隐患识别系统",
    description="""
## 系统简介
基于 **SAM（Segment Anything）+ YOLOv8 + Qwen-VL** 三大模型的安全生产隐患三级识别系统。
### 核心功能
1. **区域识别** - SAM 自动分割生产作业区域
2. **目标检测** - YOLOv8 检测人员、设备等目标  
3. **跨模态对齐** - 筛选区域内的有效目标
4. **隐患分析** - Qwen-VL 进行违规行为推理
### API 接口
- `POST /api/v1/hazard-recognition` - 上传图片进行隐患识别（支持单张和批量，自动识别模式）
- `GET /api/v1/health` - 健康检查
### 返回数据格式

#### 单张 / 批量图片识别（统一返回格式）
```json
{
    "total": 1,
    "success_count": 1,
    "failed_count": 0,
    "results": [
        {
            "filename": "image1.jpg",
            "status": "success",
            "hazards": [
                {
                    "hazardTypeId": 1,
                    "hazardLevelId": 3,
                    "score": 30.0,
                    "confidence": 0.90,
                    "bboxJson": "{\"x\":12.5,\"y\":35.2,\"w\":8.3,\"h\":6.1}",
                    "segmentJson": null,
                    "reasonText": "立即要求作业人员佩戴符合标准的安全帽。",
                    "ruleMatchJson": null
                }
            ]
        }
    ]
}
```

> **注意**：`bboxJson` 返回的是**百分比坐标**（取值范围 0–100），服务端已将像素坐标通过 `convert_bbox_to_percentage` 转换完成。

**字段说明**：
- **hazardTypeId**: 隐患类型ID（1-32）
- **hazardLevelId**: 隐患等级ID（1=一般隐患, 2=较大隐患, 3=重大隐患）
- **score**: 隐患评分（0-100，分数越高风险越低）
  - 一般隐患：85.0
  - 较大隐患：60.0
  - 重大隐患：30.0
- **confidence**: 置信度（0-1）
  - 一般隐患：0.85
  - 较大隐患：0.75
  - 重大隐患：0.90
- **bboxJson**: 隐患位置边界框（百分比坐标）
- **segmentJson**: 分割信息（固定为null）
- **reasonText**: 安全建议
- **ruleMatchJson**: 规则匹配信息（固定为null）
    """,
    version="1.0.0",
    docs_url="/docs",
    redoc_url="/redoc"
)

#  配置 CORS，允许前端页面跨域访问
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

_static_dir = pathlib.Path(__file__).parent.parent / "web-frontend"
if _static_dir.exists():
    app.mount("/static", StaticFiles(directory=str(_static_dir)), name="static")

    @app.get("/", include_in_schema=False)
    async def serve_frontend():
        return FileResponse(str(_static_dir / "index.html"))


def get_system_info():
    """
    获取系统运行状态信息
    Returns:
        dict: 系统信息，包括设备类型、显存、模型加载状态等
    """
    return {
        "device": DEVICE,
        "gpu_memory_gb": round(torch.cuda.get_device_properties(0).total_memory / 1024 ** 3,
                               2) if DEVICE == "cuda" else None,
        "sam_loaded": sam is not None,
        "yolo_loaded": yolo_model is not None,
        "sh17_loaded": sh17_model is not None,
        "model_mode": MODEL_MODE,
        "rule_inference": ENABLE_RULE_INFERENCE,
        "qwen_inference": ENABLE_QWEN_INFERENCE,
        "deepseek_reasoning": ENABLE_DEEPSEEK_REASONING,
    }


@app.get("/api/v1/health", summary="健康检查", tags=["系统管理"])
async def health_check():
    """
    检查服务运行状态和模型加载情况

    返回:
        - device: 当前运行设备 (cuda/cpu)
        - gpu_memory_gb: GPU 显存大小
        - sam_loaded: SAM 模型是否已加载
        - yolo_loaded: YOLO 模型是否已加载
    """
    return get_system_info()


@app.post("/api/v1/hazard-recognition", summary="上传图片进行隐患识别", tags=["核心业务"])
async def recognize_hazard(
        files: List[UploadFile] = File(
            ...,
            description="现场图片文件列表（支持 JPG/PNG 格式，最多 20 张，每张最大 10MB）"
        ),
        camera_id: Optional[str] = Query(
            None,
            description="摄像头/点位标识，用于告警定位与去重（不传则显示“未指定点位”）"
        )
):
    """
    ## 功能说明
    批量接收上传的安全生产现场图片，自动进行三级隐患识别分析。

    ## 限制条件
    - 单次最多上传 20 张图片
    - 每张图片支持格式：JPG, JPEG, PNG
    - 每张图片建议大小：不超过 10MB

    ## 处理流程
    对每张图片依次执行：
    1. **区域分割**: 使用 SAM 识别作业区域
    2. **目标检测**: 使用 YOLOv8 检测人员、设备等
    3. **跨模态对齐**: 筛选区域内的有效目标
    4. **隐患推理**: 使用 Qwen-VL 分析违规行为

    ## 请求参数

    - **files**: 上传的图片文件列表
      - 支持格式：JPG, JPEG, PNG
      - 数量限制：1-20 张
      - Content-Type: multipart/form-data

    ## 返回结果

    ```json
    {
        "total": 3,
        "success_count": 2,
        "failed_count": 1,
        "results": [
            {
                "filename": "image1.jpg",
                "status": "success",
                "hazards": [
                    {
                        "hazardTypeId": 1,
                        "hazardLevelId": 3,
                        "score": 30.0,
                        "confidence": 0.90,
                        "bboxJson": "{\"x\": 12.5, \"y\": 35.2, \"w\": 8.3, \"h\": 6.1}",
                        "segmentJson": null,
                        "reasonText": "立即要求作业人员佩戴符合标准的安全帽。",
                        "ruleMatchJson": null
                    }
                ]
            },
            {
                "filename": "image2.jpg",
                "status": "success",
                "hazards": []
            },
            {
                "filename": "image3.jpg",
                "status": "error",
                "message": "识别失败：图片文件损坏"
            }
        ]
    }
    ```

    ## 字段说明

    - **total**: 总图片数量
    - **success_count**: 成功识别的图片数量
    - **failed_count**: 识别失败的图片数量
    - **results**: 每张图片的识别结果列表
      - **filename**: 原始文件名
      - **status**: 识别状态 (success/error)
      - **hazards**: 隐患列表（仅在 status=success 时存在）
      - **message**: 错误消息（仅在 status=error 时存在）

    ## 错误码

    - **400**: 文件数量超限或不支持的文件类型
    - **500**: 内部处理错误

    ## 告警派发

    识别成功且存在隐患时，后台守护线程异步派发分级告警（不阻塞响应）：
    - **level=3 重大隐患**：飞书消息卡片 + Windows TTS 语音播报
    - **level=2 较大隐患**：飞书消息卡片
    - **level=1 一般隐患**：仅记录日志

    按 `(camera_id, hazardTypeId)` 去重，`ALERT_DEDUP_SECONDS`（默认 300s）窗口内不重复推送。
    通过 `camera_id` 查询参数指定点位标识；未传则记为“未指定点位”。
    """
    # 验证文件数量
    max_files = 20
    if len(files) > max_files:
        raise HTTPException(
            status_code=400,
            detail={
                "code": "TOO_MANY_FILES",
                "message": f"单次最多上传 {max_files} 张图片，当前上传 {len(files)} 张",
                "max_files": max_files
            }
        )

    if len(files) == 0:
        raise HTTPException(
            status_code=400,
            detail={
                "code": "NO_FILES",
                "message": "至少需要上传 1 张图片"
            }
        )

    # 验证文件类型
    allowed_types = ["image/jpeg", "image/jpg", "image/png"]
    invalid_files = []
    for idx, file in enumerate(files):
        if file.content_type not in allowed_types:
            invalid_files.append({
                "index": idx,
                "filename": file.filename,
                "content_type": file.content_type
            })

    if invalid_files:
        raise HTTPException(
            status_code=400,
            detail={
                "code": "INVALID_FILE_TYPE",
                "message": f"发现 {len(invalid_files)} 个不支持的文件类型",
                "invalid_files": invalid_files,
                "allowed_types": allowed_types
            }
        )

    print(f"\n{'=' * 60}")
    print(f"开始识别，共 {len(files)} 张图片")
    print(f"{'=' * 60}")

    results = []

    # 逐个处理图片
    for idx, file in enumerate(files, 1):
        tmp_path = None
        try:
            print(f"\n[{idx}/{len(files)}] 处理图片: {file.filename}")

            # 保存临时文件
            with tempfile.NamedTemporaryFile(delete=False, suffix=".jpg") as tmp_file:
                contents = await file.read()
                tmp_file.write(contents)
                tmp_path = tmp_file.name

            # 调用服务类处理图片
            result_obj = recognition_service.process_image(tmp_path)
            result_dict = result_obj.model_dump()

            if result_dict["status"] == "success" and result_dict["data"]:
                hazards = result_dict["data"]["results"]
                results.append({
                    "filename": file.filename,
                    "status": "success",
                    "hazards": hazards
                })
                print(f"  ✅ 识别成功，发现 {len(hazards)} 个隐患")
                # 派发分级告警（飞书/TTS）——守护线程异步执行，避免阻塞 API 响应
                # AlertManager 内部按等级过滤（level>=2 才推送飞书）并做去重
                if hazards:
                    try:
                        threading.Thread(
                            target=get_alert_manager().dispatch,
                            args=(hazards,),
                            kwargs={"camera_id": camera_id},
                            daemon=True,
                        ).start()
                    except Exception as alert_err:
                        print(f"  ⚠️ 告警派发启动失败（已忽略）: {alert_err}")
            else:
                # 失败时返回空 hazards 数组
                results.append({
                    "filename": file.filename,
                    "status": "error",
                    "message": result_dict.get('message', '未知错误'),
                    "hazards": []
                })
                print(f"  ❌ 识别失败: {result_dict.get('message', '未知错误')}")

        except Exception as e:
            error_msg = f"识别失败：{str(e)}"
            print(f"  ❌ {error_msg}")
            # 异常时也返回空 hazards 数组
            results.append({
                "filename": file.filename,
                "status": "error",
                "message": error_msg,
                "hazards": []
            })

        finally:
            if tmp_path:
                try:
                    os.unlink(tmp_path)
                except FileNotFoundError:
                    pass

    print(f"\n{'=' * 60}")
    print(f"批量识别完成：共处理 {len(files)} 张图片")
    print(f"{'=' * 60}\n")

    # 统计成功和失败数量
    success_count = sum(1 for item in results if item.get('status') == 'success')
    failed_count = len(results) - success_count

    return {
        "total": len(files),
        "success_count": success_count,
        "failed_count": failed_count,
        "results": results
    }


def custom_openapi():
    """
    自定义 OpenAPI Schema，修复 Swagger UI 批量文件上传显示问题

    问题: Swagger UI 对 List[UploadFile] 渲染缺陷，显示为乱码字符串数组
    解决: 修改 files 字段为 array 类型，格式为 binary
    """
    if app.openapi_schema:
        return app.openapi_schema

    from fastapi.openapi.utils import get_openapi

    openapi_schema = get_openapi(
        title=app.title,
        version=app.version,
        description=app.description,
        routes=app.routes,
    )

    # 修复所有使用 files 参数的接口 Schema
    for path_key in [ "/api/v1/hazard-recognition"]:
        if path_key in openapi_schema["paths"]:
            post_operation = openapi_schema["paths"][path_key]["post"]

            # 找到 files 参数并修改其 Schema
            if "requestBody" in post_operation:
                request_body = post_operation["requestBody"]
                if "content" in request_body and "multipart/form-data" in request_body["content"]:
                    content = request_body["content"]["multipart/form-data"]
                    if "schema" in content:
                        schema = content["schema"]
                        # 检查是否是数组引用
                        if "$ref" in schema:
                            ref_name = schema["$ref"].split("/")[-1]
                            # 在 components 中找到对应的 schema
                            if "components" in openapi_schema and "schemas" in openapi_schema["components"]:
                                if ref_name in openapi_schema["components"]["schemas"]:
                                    files_schema = openapi_schema["components"]["schemas"][ref_name]
                                    # 修改 items 为文件类型
                                    if "properties" in files_schema and "files" in files_schema["properties"]:
                                        files_schema["properties"]["files"] = {
                                            "type": "array",
                                            "items": {
                                                "type": "string",
                                                "format": "binary"
                                            }
                                        }
                        elif "properties" in schema and "files" in schema["properties"]:
                            # 直接修改内联 schema
                            schema["properties"]["files"] = {
                                "type": "array",
                                "items": {
                                    "type": "string",
                                    "format": "binary"
                                }
                            }

    app.openapi_schema = openapi_schema
    return app.openapi_schema


# 替换默认的 openapi 函数
app.openapi = custom_openapi

# 主程序入口
if __name__ == "__main__":
    import argparse

    parser = argparse.ArgumentParser(
        description="安全生产隐患识别系统",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
使用示例:
  python pipeline.py                          # 启动交互模式
  python pipeline.py --interactive            # 启动交互模式
  python pipeline.py --image test.jpg         # 识别指定图片
  python pipeline.py --api                    # 启动 API 服务
  python pipeline.py --watch ./snapshots/cam01 --watch-interval 30   # 监控目录模式（默认移动已处理图片）
  python pipeline.py --watch ./snapshots/cam01 --watch-processed none # 监控但不改动原图（内存去重）
        """
    )

    parser.add_argument('--interactive', '-i', action='store_true',
                        help='启动交互式命令行模式')
    parser.add_argument('--image', type=str,
                        help='指定要识别的图片路径')
    parser.add_argument('--api', action='store_true',
                        help='启动 FastAPI 服务')
    parser.add_argument('--watch', type=str,
                        help='监控目录模式：监控指定目录（支持逗号分隔多目录），发现新图即识别告警')
    parser.add_argument('--watch-interval', type=float, default=30,
                        help='监控轮询间隔秒数（默认 30）')
    parser.add_argument('--watch-pattern', type=str, default='*.jpg;*.jpeg;*.png',
                        help='监控文件匹配模式，分号分隔（默认 "*.jpg;*.jpeg;*.png"）')
    parser.add_argument('--camera-id', type=str, default=None,
                        help='摄像头/点位标识，用于告警定位文案')
    parser.add_argument('--watch-processed', type=str, default='move',
                        choices=['move', 'copy', 'none'],
                        help='已处理图片处置策略：move=移动到 processed/（默认）；'
                             'copy=复制保留原图；none=原图不动（后两者内存内去重）')

    args = parser.parse_args()

    # 默认启动交互模式
    if args.watch:
        watch_dirs = [d.strip() for d in args.watch.split(',') if d.strip()]
        watch_mode(
            watch_dirs,
            interval=args.watch_interval,
            pattern=args.watch_pattern,
            camera_id=args.camera_id,
            processed_action=args.watch_processed,
        )
    elif args.interactive or (not args.image and not args.api):
        interactive_mode()
    elif args.image:
        # 单次识别模式
        if os.path.exists(args.image):
            result = hazard_recognition_pipeline(args.image)

            print("\n识别结果:")
            print(json.dumps(result, ensure_ascii=False, indent=2))
        else:
            print(f"❌ 错误: 文件不存在 - {args.image}")
    elif args.api:
        # 启动 API 服务（需要 uvicorn）
        print("\n启动 API 服务...")
        print("访问 http://127.0.0.1:8000/docs 查看 API 文档\n")
        import uvicorn

        uvicorn.run(app, host="0.0.0.0", port=8000)
