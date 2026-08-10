"""测试 YOLO 模型加载和真实推理。"""

import os
import sys
import torch
from ultralytics import YOLO

TEST_IMAGE = os.path.join(os.path.dirname(__file__), "..", "ai-service", "test.jpg")

MODEL_PATHS = [
    os.path.join(os.path.dirname(__file__), "..", "SH17dataset", "model_weights", "yolo8m.pt"),
    os.path.join(os.path.dirname(__file__), "..", "models", "yolo8m.pt"),
]


def find_model():
    for p in MODEL_PATHS:
        if os.path.exists(p):
            return p
    return None


def test_model(model_path, label="模型"):
    print(f"\n{'='*50}")
    print(f"加载 {label}: {model_path}")
    print(f"{'='*50}")

    if not os.path.exists(model_path):
        print(f"❌ 文件不存在，跳过")
        return

    # 兼容旧版 PyTorch checkpoint
    orig_load = torch.load

    def safe_load(*args, **kwargs):
        kwargs.setdefault("weights_only", False)
        return orig_load(*args, **kwargs)

    torch.load = safe_load
    try:
        model = YOLO(model_path)
    finally:
        torch.load = orig_load

    device = "cuda" if torch.cuda.is_available() else "cpu"
    model.to(device)
    print(f"✅ 已加载到 {device.upper()}")

    if not os.path.exists(TEST_IMAGE):
        print(f"⚠️ 测试图片不存在: {TEST_IMAGE}")
        return

    results = model(TEST_IMAGE, imgsz=640, verbose=True)
    for res in results:
        names = res.names
        boxes = res.boxes
        if boxes is not None and len(boxes) > 0:
            print(f"\n检测到 {len(boxes)} 个目标:")
            for cls_id, conf in zip(boxes.cls.int().tolist(), boxes.conf.tolist()):
                name = names.get(cls_id, f"class_{cls_id}")
                print(f"  {name}: {conf:.2%}")
        else:
            print("未检测到目标")

    del model
    torch.cuda.empty_cache()


def main():
    print("YOLO 模型加载与推理测试")
    print(f"PyTorch: {torch.__version__}")
    print(f"CUDA 可用: {torch.cuda.is_available()}")

    if torch.cuda.is_available():
        print(f"GPU: {torch.cuda.get_device_name(0)}")
        print(f"显存: {torch.cuda.get_device_properties(0).total_memory / 1024**3:.1f} GB")

    # 测试 SH17 模型
    sh17_path = find_model()
    if sh17_path:
        test_model(sh17_path, "SH17 PPE 检测")
    else:
        print("❌ 未找到 SH17 模型权重文件")
        for p in MODEL_PATHS:
            print(f"   已检查: {p}")

    # 测试 COCO YOLO（自动下载）
    print(f"\n{'='*50}")
    print("加载 COCO YOLOv8n (自动下载)...")
    print(f"{'='*50}")
    orig_load = torch.load

    def safe_load(*args, **kwargs):
        kwargs.setdefault("weights_only", False)
        return orig_load(*args, **kwargs)

    torch.load = safe_load
    try:
        yolov8n_path = os.path.join(os.path.dirname(__file__), "..", "models", "yolov8n.pt")
        if not os.path.exists(yolov8n_path):
            yolov8n_path = "yolov8n.pt"  # 回退到当前目录，首次运行自动下载
        model = YOLO(yolov8n_path)
        print("✅ COCO YOLOv8n 加载成功")
        if os.path.exists(TEST_IMAGE):
            results = model(TEST_IMAGE, imgsz=640, verbose=False)
            for res in results:
                count = len(res.boxes) if res.boxes is not None else 0
                print(f"检测到 {count} 个 COCO 目标")
    finally:
        torch.load = orig_load


if __name__ == "__main__":
    main()
