"""
FastAPI 服务测试脚本
用于测试安全生产隐患识别系统的 API 接口
"""

import os
import requests

BASE_URL = "http://localhost:8000"


def test_health_check():
    """测试健康检查接口"""
    print("=" * 50)
    print("测试 1: 健康检查接口")
    print("=" * 50)

    try:
        response = requests.get(f"{BASE_URL}/api/v1/health")
        if response.status_code == 200:
            print("✓ 服务运行正常")
            print(f"响应数据：{response.json()}")
        else:
            print(f"✗ 健康检查失败：{response.status_code}")
    except Exception as e:
        print(f"✗ 连接失败：{e}")
        print("请确保 FastAPI 服务正在运行 (python pipeline.py --api)")

    print()


def test_hazard_recognition(image_path="test.jpg"):
    """测试隐患识别接口"""
    print("=" * 50)
    print(f"测试 2: 隐患识别接口 - {image_path}")
    print("=" * 50)

    if not os.path.exists(image_path):
        print(f"✗ 文件不存在：{image_path}")
        print("请确保图片文件存在，或指定正确的路径")
        return

    try:
        image_name = os.path.basename(image_path)
        with open(image_path, "rb") as f:
            file_content = f.read()

        print("正在上传图片并进行隐患识别...")

        response = requests.post(
            f"{BASE_URL}/api/v1/hazard-recognition",
            files=[("files", (image_name, file_content, "image/jpeg"))],
        )

        if response.status_code == 200:
            print("✓ 隐患识别完成")
            result = response.json()

            print(f"\n总计: {result['total']} 张")
            print(f"成功: {result['success_count']} 张")
            print(f"失败: {result['failed_count']} 张")

            for item in result.get("results", []):
                print(f"\n📷 {item['filename']} — {item['status']}")
                for hazard in item.get("hazards", []):
                    print(f"  隐患类型ID: {hazard['hazardTypeId']}")
                    print(f"  等级ID: {hazard['hazardLevelId']}")
                    print(f"  评分: {hazard['score']}")
                    print(f"  置信度: {hazard['confidence']}")
                    print(f"  建议: {hazard['reasonText']}")
                    print(f"  位置: {hazard['bboxJson']}")
                if not item.get("hazards"):
                    print("  ✅ 未发现安全隐患")
            return result
        else:
            print(f"✗ 识别失败：{response.status_code}")
            print(f"错误信息：{response.text[:500]}")

    except Exception as e:
        print(f"✗ 请求失败：{e}")
        print("请确保 FastAPI 服务正在运行")

    print()


def test_invalid_file():
    """测试无效文件格式"""
    print("=" * 50)
    print("测试 3: 测试无效文件格式")
    print("=" * 50)

    try:
        response = requests.post(
            f"{BASE_URL}/api/v1/hazard-recognition",
            files=[("files", ("test.txt", b"This is not an image", "text/plain"))],
        )

        if response.status_code == 400:
            print("✓ 正确拒绝了不支持的文件格式")
            print(f"错误信息：{response.json()}")
        else:
            print(f"响应状态码：{response.status_code}")

    except Exception as e:
        print(f"✗ 测试失败：{e}")

    print()


def test_batch_upload(image_paths):
    """测试批量图片上传"""
    print("=" * 50)
    print(f"测试 4: 批量上传 ({len(image_paths)} 张)")
    print("=" * 50)

    files_payload = []
    for p in image_paths:
        if not os.path.exists(p):
            print(f"⚠️ 跳过不存在的文件: {p}")
            continue
        name = os.path.basename(p)
        with open(p, "rb") as f:
            content = f.read()
        files_payload.append(("files", (name, content, "image/jpeg")))

    if not files_payload:
        print("没有可上传的文件")
        return

    try:
        response = requests.post(
            f"{BASE_URL}/api/v1/hazard-recognition",
            files=files_payload,
            timeout=300,
        )

        if response.status_code == 200:
            result = response.json()
            print(f"✓ 批量识别完成: {result['success_count']}/{result['total']} 成功")
        else:
            print(f"✗ 失败：{response.status_code}")
            print(response.text[:300])

    except Exception as e:
        print(f"✗ 请求失败：{e}")

    print()


def main():
    """运行所有测试"""
    print("\n" + "=" * 60)
    print("安全生产隐患识别系统 - API 接口测试")
    print("=" * 60 + "\n")

    test_health_check()

    this_dir = os.path.dirname(os.path.abspath(__file__))
    default_img = os.path.join(this_dir, "..", "ai-service", "test.jpg")

    if os.path.exists(default_img):
        test_hazard_recognition(default_img)
        test_batch_upload([default_img])
    else:
        print("跳过隐患识别测试：未找到 test.jpg\n")

    test_invalid_file()

    print("\n" + "=" * 60)
    print("测试完成")
    print("=" * 60)
    print("\n提示:")
    print("- 访问 http://localhost:8000/docs 查看完整 API 文档")
    print("- 访问 http://localhost:8000/ 打开前端界面")
    print()


if __name__ == "__main__":
    main()
