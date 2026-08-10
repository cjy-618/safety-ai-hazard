"""
DeepSeek 文本推理校验模块（第二阶段）
- 不传图片，只做纯文本推理
- 接收 Qwen-VL 的识别结果 + SAM/YOLO 的结构化数据
- 校验隐患判定的合理性，补充遗漏，修正误判
"""
import requests
import socket
import json
import os
import re as re_module
from dotenv import load_dotenv
from constants import HAZARD_TYPE_MAP, HAZARD_LEVEL_MAP

load_dotenv(os.path.join(os.path.dirname(__file__), ".env"), override=True)

API_URL = "https://api.deepseek.com/v1/chat/completions"


def _get_api_key():
    api_key = os.getenv("DEEPSEEK_API_KEY")
    if not api_key:
        raise ValueError(
            "未找到 DEEPSEEK_API_KEY 环境变量！\n"
            "请在 ai-service/.env 中设置 DEEPSEEK_API_KEY=sk-your_key"
        )
    return api_key


def check_network():
    try:
        socket.getaddrinfo('api.deepseek.com', 443)
        return True, "网络连接正常"
    except Exception as e:
        return False, f"网络异常：{str(e)}"


def deepseek_reason(regions, valid_objects, qwen_hazards, sh17_mode=False):
    """
    纯文本推理：校验 Qwen-VL 的隐患分析结果

    Args:
        regions: SAM 分割区域列表
        valid_objects: 区域内有效目标列表
        qwen_hazards: Qwen-VL 已经识别的隐患列表
        sh17_mode: 是否 SH17 模式

    Returns:
        list: 补充/修正后的隐患列表（追加到原始结果后）
    """
    API_KEY = _get_api_key()
    MODEL_NAME = os.getenv("DEEPSEEK_MODEL", "deepseek-chat")

    network_ok, network_msg = check_network()
    if not network_ok:
        print(f"⚠️ DeepSeek 网络不通: {network_msg}，跳过文本校验")
        return []

    hazard_type_lines = "\n".join(
        f"{hid}={name}" for name, hid in HAZARD_TYPE_MAP.items()
    )
    existing_summary = json.dumps(
        [{"id": h.get("hazardTypeId"), "level": h.get("hazardLevelId"),
          "reason": h.get("reasonText", "")[:80]} for h in qwen_hazards],
        ensure_ascii=False, indent=2
    ) if qwen_hazards else "（当前无隐患）"

    ppe_hint = ""
    if sh17_mode:
        ppe_hint = """
SH17 PPE 检测数据（已由专用模型识别）：
- person/head/hands: 人体部位
- helmet/safety-vest/gloves/glasses/safety-suit: 已检测到的防护装备
- tool: 检测到的工具

规则：
- person ✓ 且 helmet ✗ → 未戴安全帽 (hazardTypeId=1)
- person ✓ 且 safety-vest ✗ → 未穿反光背心 (hazardTypeId=2)
- hands ✓ 且 tool ✓ 且 gloves ✗ → 未使用PPE (hazardTypeId=17)
"""

    prompt = f"""
你是安全生产隐患审核专家。请审核以下 AI 初步识别的隐患结果。

{ppe_hint}

【现场数据】
区域信息：{regions}
检测目标：{valid_objects}

【AI 初步识别结果】
{existing_summary}

【完整隐患类型映射表】
{hazard_type_lines}

【隐患等级】
1=一般隐患 2=较大隐患 3=重大隐患

请完成以下任务：
1. 判断 Qwen 识别的每个隐患是否合理（类型匹配吗？等级合适吗？）
2. 根据检测目标和规则，有没有遗漏的隐患？（比如检测到 person 但没报未戴安全帽）
3. 如果有明显错误（比如把安全帽识别成其他），指出来

以 JSON 数组返回你建议补充或修正的隐患：

[
  {{
    "action": "add",           // add=补充遗漏, correct=修正
    "originalHazardTypeId": 0,  // 修正时填原件ID，补充填 0
    "hazardTypeId": 1,
    "hazardLevelId": 3,
    "reasonText": "补充理由：检测到作业人员但初步分析未报告未戴安全帽。"
  }}
]

如果没有补充或修正，返回空数组 []。
只返回 JSON 数组，不要加其他文字。
"""

    headers = {
        "Authorization": f"Bearer {API_KEY}",
        "Content-Type": "application/json"
    }

    data = {
        "model": MODEL_NAME,
        "messages": [{"role": "user", "content": prompt}],
        "temperature": 0.1,
        "max_tokens": 2048,
    }

    response = None
    try:
        print("正在调用 DeepSeek 文本推理校验...")
        response = requests.post(API_URL, json=data, headers=headers, timeout=60)
        print(f"DeepSeek 返回状态码：{response.status_code}")

        if response.status_code == 200:
            res = response.json()
            text = res["choices"][0]["message"]["content"].strip()
            return _parse_deepseek_response(text)
        elif response.status_code == 401:
            print("DeepSeek API Key 验证失败")
            return []
        elif response.status_code == 429:
            print("DeepSeek API 频率超限")
            return []
        else:
            print(f"DeepSeek API 返回异常: {response.status_code}")
            return []

    except requests.exceptions.Timeout:
        print("DeepSeek API 超时")
        return []
    except requests.exceptions.ConnectionError as e:
        print(f"DeepSeek 连接失败: {e}")
        return []
    except Exception as e:
        print(f"DeepSeek 调用异常: {e}")
        return []


def _parse_deepseek_response(text):
    """解析 DeepSeek 返回的 JSON"""
    try:
        items = json.loads(text)
        if isinstance(items, list):
            valid = []
            for item in items:
                if not isinstance(item, dict):
                    continue
                action = item.get("action", "add")
                hid = item.get("hazardTypeId")
                lid = item.get("hazardLevelId")
                reason = item.get("reasonText", "")
                if hid is None or lid is None:
                    continue
                if hid < 1 or hid > 32:
                    continue
                if lid < 1 or lid > 3:
                    continue
                valid.append({
                    "action": action,
                    "originalHazardTypeId": item.get("originalHazardTypeId", 0),
                    "hazardTypeId": hid,
                    "hazardLevelId": lid,
                    "reasonText": reason,
                })
            print(f"DeepSeek 校验完成：{len(valid)} 条建议")
            return valid
    except json.JSONDecodeError:
        pass

    # 尝试从 markdown 代码块提取
    m = re_module.search(r'```(?:json)?\s*([\s\S]*?)\s*```', text)
    if m:
        try:
            items = json.loads(m.group(1))
            if isinstance(items, list):
                return [i for i in items if isinstance(i, dict)]
        except json.JSONDecodeError:
            pass

    print(f"DeepSeek 返回格式无法解析，已跳过: {text[:200]}")
    return []
