"""测试 SAM 模型加载。"""

import os
import sys
import torch

# 多路径搜索 SAM 权重（与 pipeline.py 保持一致，额外检查 PyTorch Hub 缓存）
_CANDIDATES = [
    os.path.join(os.path.dirname(__file__), "..", "SH17dataset", "sam_weights", "sam_vit_h_4b8939.pth"),
    os.path.join(os.path.dirname(__file__), "..", "models", "sam_vit_h_4b8939.pth"),
    "sam_vit_h_4b8939.pth",
    os.path.expanduser("~/.cache/torch/hub/checkpoints/sam_vit_h_4b8939.pth"),
]

CHECKPOINT = None
for p in _CANDIDATES:
    if os.path.exists(p):
        CHECKPOINT = p
        break

if CHECKPOINT is None:
    print("❌ 未找到 SAM 模型权重 (sam_vit_h_4b8939.pth)")
    print("   已检查以下路径：")
    for p in _CANDIDATES:
        print(f"     {p}")
    print("\n   请下载 SAM ViT-H 权重：")
    print("   https://dl.fbaipublicfiles.com/segment_anything/sam_vit_h_4b8939.pth")
    sys.exit(1)

print(f"SAM 权重: {CHECKPOINT}")
print(f"文件大小: {os.path.getsize(CHECKPOINT) / 1024**3:.2f} GB")

from segment_anything import sam_model_registry

SAM_MODEL_TYPE = "vit_h"
device = "cuda" if torch.cuda.is_available() else "cpu"
print(f"设备: {device.upper()}")
print(f"PyTorch: {torch.__version__}")

print("正在加载 SAM ViT-H ...")
sam = sam_model_registry[SAM_MODEL_TYPE](checkpoint=CHECKPOINT)
sam.to(device)
print("✅ SAM 模型加载成功！")

if device == "cuda":
    print(f"GPU 显存: {torch.cuda.get_device_properties(0).total_memory / 1024**3:.1f} GB")
