"""Shared hazard type/level constants used across pipeline and Qwen-VL module."""

HAZARD_TYPE_MAP = {
    "未戴安全帽": 1,
    "未穿反光背心": 2,
    "禁烟区吸烟": 3,
    "消防通道堵塞": 4,
    "灭火器缺失": 5,
    "灭火器过期": 6,
    "私拉乱接电线": 7,
    "电线裸露": 8,
    "缺少安全警示标志": 9,
    "物料堆放混乱": 10,
    "叉车占用通道": 11,
    "危险化学品泄漏": 12,
    "缺少防护栏": 13,
    "安全网破损": 14,
    "梯子使用不规范": 15,
    "气瓶摆放不规范": 16,
    "未使用个人防护装备": 17,
    "工具散落地面": 18,
    "疏散通道堵塞": 19,
    "危险品存放不规范": 20,
    "粉尘堆积严重": 21,
    "高处坠落风险": 22,
    "叉车碰撞风险": 23,
    "人员疲劳作业": 24,
    "车辆超速": 25,
    "人员聚集风险": 26,
    "设备超负荷运行": 27,
    "违规操作设备": 28,
    "动火作业风险": 29,
    "高空坠物风险": 30,
    "未经授权进入危险区域": 31,
    "车辆倒车盲区风险": 32,
}

HAZARD_LEVEL_MAP = {
    "一般隐患": 1,
    "较大隐患": 2,
    "重大隐患": 3,
    "低": 1,
    "中": 2,
    "高": 3,
}

# Reverse lookup for display
HAZARD_ID_TO_NAME = {v: k for k, v in HAZARD_TYPE_MAP.items()}
HAZARD_LEVEL_ID_TO_NAME = {v: k for k, v in HAZARD_LEVEL_MAP.items() if k in ("一般隐患", "较大隐患", "重大隐患")}

DEFAULT_HAZARD_TYPE_ID = HAZARD_TYPE_MAP["缺少安全警示标志"]  # 9
DEFAULT_HAZARD_LEVEL_ID = HAZARD_LEVEL_MAP["较大隐患"]        # 2

# ============================================================
# SH17 PPE Detection Model Integration
# ============================================================

SH17_CLASS_NAMES = {
    0: "person",
    1: "ear",
    2: "ear-mufs",
    3: "face",
    4: "face-guard",
    5: "face-mask",
    6: "foot",
    7: "tool",
    8: "glasses",
    9: "gloves",
    10: "helmet",
    11: "hands",
    12: "head",
    13: "medical-suit",
    14: "shoes",
    15: "safety-suit",
    16: "safety-vest",
}

PPE_CLASSES = {
    "helmet", "safety-vest", "safety-suit", "gloves", "glasses",
    "face-guard", "face-mask", "ear-mufs", "shoes", "medical-suit",
}

BODY_CLASSES = {"person", "head", "face", "ear", "hands", "foot"}

SH17_HAZARD_RULES = [
    {
        "rule_id": "missing_helmet",
        "condition": "person_detected AND NOT helmet_detected",
        "hazardTypeId": 1,
        "hazardLevelId": 3,
        "reasonText": "作业区域检测到人员但未检测到安全帽，存在头部受伤风险。请立即要求人员佩戴安全帽。",
    },
    {
        "rule_id": "missing_vest",
        "condition": "person_detected AND NOT vest_detected",
        "hazardTypeId": 2,
        "hazardLevelId": 2,
        "reasonText": "作业区域检测到人员但未检测到反光背心/安全背心，存在可视性不足风险。",
    },
    {
        "rule_id": "missing_gloves_with_tool",
        "condition": "hands_detected AND tool_detected AND NOT gloves_detected",
        "hazardTypeId": 17,
        "hazardLevelId": 2,
        "reasonText": "检测到手持工具作业但未佩戴手套，存在手部受伤风险。",
    },
    {
        "rule_id": "missing_face_protection",
        "condition": "person_detected AND tool_detected AND NOT face_guard_detected",
        "hazardTypeId": 17,
        "hazardLevelId": 1,
        "reasonText": "检测到人员操作工具但未佩戴面部防护装备。",
    },
    {
        "rule_id": "no_ppe_at_all",
        "condition": "person_detected AND NOT helmet_detected AND NOT vest_detected AND NOT gloves_detected",
        "hazardTypeId": 17,
        "hazardLevelId": 3,
        "reasonText": "作业区域检测到人员但未检测到任何个人防护装备（安全帽/背心/手套）。",
    },
]
