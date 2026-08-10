"""批量测试 10 张图片，完整流水线（CPU + DeepSeek-V4-Flash）"""
import os, sys, json, random, time

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
os.chdir(BASE_DIR)
sys.path.insert(0, os.path.join(BASE_DIR, "..", "ai-service"))
sys.path.insert(0, os.path.join(BASE_DIR, "..", "third-party", "segment-anything-main"))

from pipeline import hazard_recognition_pipeline, get_system_info

DATASET_DIR = os.path.join(BASE_DIR, "..", "SH17dataset", "dataset", "images")
FALLBACK_IMAGE = os.path.join(BASE_DIR, "..", "ai-service", "test.jpg")
TEST_COUNT = 10

def _discover_images():
    """发现可用测试图片，数据集缺失时回退到单张测试图。"""
    all_images = []
    image_dir = DATASET_DIR
    if os.path.isdir(DATASET_DIR):
        all_images = [f for f in os.listdir(DATASET_DIR)
                      if f.lower().endswith(('.jpg', '.jpeg', '.png'))]

    if not all_images:
        print(f"⚠️ 数据集目录不存在或为空: {DATASET_DIR}")
        print(f"   回退使用测试图片: {FALLBACK_IMAGE}")
        if os.path.exists(FALLBACK_IMAGE):
            all_images = [os.path.basename(FALLBACK_IMAGE)]
            image_dir = os.path.dirname(FALLBACK_IMAGE)
        else:
            print("❌ 未找到任何可测试图片")
            sys.exit(1)
    return all_images, image_dir


if __name__ == "__main__":
    all_images, image_dir = _discover_images()
    random.seed(42)
    picked = random.sample(all_images, min(TEST_COUNT, len(all_images)))

    info = get_system_info()
    print(f"Device: {info['device']} | Mode: {info['model_mode']} | Rule: {info['rule_inference']} | Qwen: {info['qwen_inference']} | DS: {info['deepseek_reasoning']}")
    print(f"Dataset: {len(all_images)} images, testing {len(picked)}\n")

    results = []
    t_start = time.time()

    for i, fname in enumerate(picked, 1):
        img_path = os.path.join(image_dir, fname)
        print(f"\n{'#'*60}")
        print(f"[{i}/{len(picked)}] {fname}")
        print(f"{'#'*60}")
        sys.stdout.flush()

        t0 = time.time()
        try:
            result = hazard_recognition_pipeline(img_path)
            elapsed = time.time() - t0
            hazards = result["data"]["results"] if result["status"] == "success" else []
        except Exception as e:
            elapsed = time.time() - t0
            result = {"status": "error", "message": str(e)}
            hazards = []

        results.append({
            "index": i, "filename": fname, "time": round(elapsed, 1),
            "status": result["status"], "hazards": hazards,
        })
        htypes = [h["hazardTypeId"] for h in hazards]
        print(f"  {elapsed:.1f}s | {len(hazards)} hazards: {htypes}")
        sys.stdout.flush()

    total = time.time() - t_start
    print(f"\n{'='*60}")
    print(f"DONE {len(picked)} images | Total {total:.1f}s | Avg {total/len(picked):.1f}s")
    print(f"{'='*60}\n")
    for r in results:
        htypes = [h["hazardTypeId"] for h in r["hazards"]]
        print(f"  [{r['index']:2d}] {r['filename'][:50]:50s} {r['status']:7s} {len(r['hazards']):2d} {htypes}  {r['time']:5.1f}s")

    out = os.path.join(os.path.dirname(__file__), "batch_result.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(results, f, ensure_ascii=False, indent=2)
    print(f"\nSaved: {out}")
