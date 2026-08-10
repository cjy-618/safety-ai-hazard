import requests
import base64
import socket
import os
from dotenv import load_dotenv
from constants import HAZARD_TYPE_MAP, HAZARD_LEVEL_MAP

load_dotenv(os.path.join(os.path.dirname(__file__), ".env"), override=True)

API_URL = "https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation"


def _get_api_key():
    api_key = os.getenv("QWEN_API_KEY")
    if not api_key:
        raise ValueError(
            "未找到 QWEN_API_KEY 环境变量！\n"
            "请在 ai-service/.env 中设置 QWEN_API_KEY=your_api_key_here"
        )
    return api_key


def check_network():
    try:
        socket.getaddrinfo('dashscope.aliyuncs.com', 443)
        return True, "网络连接正常"
    except Exception as e:
        return False, f"网络异常：{str(e)}"


def qwen_vl_infer(image_path, regions, objects, safety_rules, sh17_mode=False):
    API_KEY = _get_api_key()
    network_ok, network_msg = check_network()
    if not network_ok:
        print(f"⚠️ {network_msg}")
        print("⚠️ 无法连接到阿里云 Qwen-VL API，将返回预设的安全提示")

        return f"""
⚠️ **网络提示**: 无法连接到 Qwen-VL API ({network_msg})

**检测到的目标**:
{chr(10).join([f'- {obj["object_name"]} (置信度：{obj["confidence"]})' for obj in objects])}

**建议检查**:
1. 检查网络连接是否正常
2. 检查 DNS 设置
3. 检查防火墙是否阻止访问
4. 如果使用代理，请确保代理配置正确

**基础安全提示**:
- 请确保作业人员佩戴安全帽
- 禁止在作业区域吸烟或使用明火
- 注意现场安全规范
        """

    try:
        with open(image_path, "rb") as f:
            image_base64 = base64.b64encode(f.read()).decode()
    except Exception as e:
        return f"图片读取失败：{str(e)}"

    sh17_status = ""
    if sh17_mode:
        detected_classes = {obj["object_name"] for obj in objects}
        ppe_checks = [
            ("person", "人员"),
            ("helmet", "安全帽"),
            ("safety-vest", "反光背心"),
            ("gloves", "手套"),
            ("glasses", "护目镜"),
            ("face-guard", "面罩"),
        ]
        status_lines = []
        missing = []
        for cls_name, cn_name in ppe_checks:
            if cls_name in detected_classes:
                status_lines.append(f"  {cn_name}({cls_name}): ✓ 已检测到")
            else:
                status_lines.append(f"  {cn_name}({cls_name}): ✗ SH17未检出（可能漏检，请用视觉确认）")
                if cls_name in ("helmet", "safety-vest", "gloves"):
                    missing.append(cn_name)

        missing_hint = ""
        if missing:
            missing_hint = (
                f"\n⚠️ SH17 未检出: {', '.join(missing)}。"
                f"但这可能是 SH17 漏检（小目标/遮挡/角度）。"
                f"你必须自己看图确认，不要因为 SH17 没检测到就直接判定违规！"
            )

        sh17_status = f"""
【SH17 PPE 检测参考 — 你的视觉判断优先级最高】
{chr(10).join(status_lines)}{missing_hint}

核心原则：
- SH17 是辅助参考，可能漏检（尤其小目标/遮挡/特殊角度）
- **你必须在图片中亲眼看到违规才能报告隐患**
- 如果图片中人头部区域看起来戴了安全帽，即使 SH17 未检出，也判为已佩戴
- SH17 说"未检测到" ≠ 真的不存在
"""

    prompt = f"""
{sh17_status}你是安全生产隐患识别 AI。请仔细观察图片，结合 SH17 PPE 检测数据和 32 类隐患表进行综合判断。

图片区域：{regions}
SH17 检测到的所有目标：{objects}
安全检查规则：{safety_rules}

以 JSON 数组返回隐患。每个隐患对象字段：
- hazardTypeId: 整数，必须从下方映射表选
- hazardLevelId: 整数，1=一般隐患 2=较大隐患 3=重大隐患
- bboxJson: 隐患位置，JSON字符串格式 {{"x":像素x,"y":像素y,"w":像素宽,"h":像素高}}
- reasonText: 整改建议

【32类隐患映射表（必须用左侧ID）】：
{chr(10).join(f'{hid}={name}' for name, hid in HAZARD_TYPE_MAP.items())}

无隐患返回空数组 []。

示例：
[
  {{
    "hazardTypeId": 1,
    "hazardLevelId": 3,
    "bboxJson": "{{\\"x\\":520,\\"y\\":150,\\"w\\":180,\\"h\\":200}}",
    "reasonText": "经视觉确认，该作业人员未佩戴安全帽，存在头部受伤风险。"
  }}
]

规则：
1. hazardTypeId/hazardLevelId 必须是整数
2. bboxJson 为像素坐标的转义 JSON 字符串
3. 只返回 JSON 数组，不输出其他内容
4. **你的视觉判断优先于 SH17 检测结果**，SH17 仅作辅助参考
    """

    headers = {
        "Authorization": f"Bearer {API_KEY}",
        "Content-Type": "application/json"
    }

    data = {
        "model": "qwen-vl-max",
        "input": {
            "messages": [
                {
                    "role": "user",
                    "content": [
                        {"image": f"data:image/jpeg;base64,{image_base64}"},
                        {"text": prompt},
                    ],
                }
            ]
        },
        "parameters": {"result_format": "message"},
    }

    response = None
    try:
        print("正在调用 Qwen-VL API...")
        response = requests.post(API_URL, json=data, headers=headers, timeout=30)

        print(f"Qwen 返回状态码：{response.status_code}")

        if response.status_code == 200:
            res = response.json()
            return res["output"]["choices"][0]["message"]["content"][0]["text"]
        elif response.status_code == 401:
            return "API Key 验证失败，请检查 API_KEY 是否正确"
        elif response.status_code == 429:
            return "API 调用频率超限，请稍后重试"
        else:
            return f"API 调用失败 (状态码：{response.status_code})：{response.text[:200]}"

    except requests.exceptions.Timeout:
        return "API 调用超时，请检查网络连接或稍后重试"
    except requests.exceptions.ConnectionError as e:
        return f"网络连接失败：{str(e)}\n请检查网络连接和 DNS 设置"
    except Exception as e:
        resp_text = response.text if response is not None else '无'
        return f"调用失败：{str(e)}\n返回内容：{resp_text}"