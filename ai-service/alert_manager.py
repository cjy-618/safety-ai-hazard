"""统一的多级联动告警模块。

按隐患等级（hazardLevelId）分级路由到不同通道：
- level=3 重大隐患：Windows TTS 语音播报 + 飞书消息卡片推送
- level=2 较大隐患：飞书消息卡片文本通知
- level=1 一般隐患：仅记录到日志文件，不触发实时告警

注：飞书自定义群机器人 webhook 无法直接推送 base64 图片，重大隐患不再推送现场截图。
支持按 (camera_id, hazardTypeId) 去重，窗口内重复告警只记日志不重复推送。
所有外部通道（飞书 / TTS）失败均降级为日志，不影响主识别流程。
"""

import os
import sys
import json
import time
import hmac
import base64
import hashlib
import threading
import traceback
from datetime import datetime

# Windows GBK 编码下 emoji 会崩溃，强制 UTF-8
if sys.platform == "win32":
    try:
        sys.stdout.reconfigure(encoding="utf-8")
        sys.stderr.reconfigure(encoding="utf-8")
    except Exception:
        pass

import requests

from constants import HAZARD_ID_TO_NAME, HAZARD_LEVEL_ID_TO_NAME


def _env_bool(name: str, default: bool) -> bool:
    return os.getenv(name, str(default)).lower() == "true"


def _resolve_project_path(path: str) -> str:
    """将相对路径解析为以项目根目录为基准的绝对路径，避免随 cwd 变化。"""
    if not path or os.path.isabs(path):
        return path
    project_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    return os.path.join(project_root, path)


class AlertManager:
    """告警管理器：多通道、分级、去重。"""

    def __init__(self):
        self.webhook_url = os.getenv("FEISHU_WEBHOOK_URL", "").strip()
        self.enable_feishu = _env_bool("ENABLE_FEISHU_ALERT", True)
        self.webhook_secret = os.getenv("FEISHU_WEBHOOK_SECRET", "").strip()
        self.enable_tts = _env_bool("ENABLE_TTS_ALERT", True)
        try:
            self.dedup_seconds = int(os.getenv("ALERT_DEDUP_SECONDS", "300"))
        except ValueError:
            self.dedup_seconds = 300
        self.log_file = _resolve_project_path(os.getenv("ALERT_LOG_FILE", "alerts.log"))
        try:
            self.tts_loop = int(os.getenv("TTS_LOOP", "2"))
        except ValueError:
            self.tts_loop = 2

        # 去重记录：{(camera_id, hazardTypeId): last_alert_timestamp}
        self._last_alert = {}
        self._tts_available = None  # 延迟检测

        if self.enable_feishu and not self.webhook_url:
            print("⚠️ ENABLE_FEISHU_ALERT=true 但未配置 FEISHU_WEBHOOK_URL，飞书推送将被跳过")

    # ------------------------------------------------------------------
    # 对外主入口
    # ------------------------------------------------------------------
    def dispatch(self, hazards, image_path=None, camera_id=None):
        """根据隐患列表分级派发告警。

        Args:
            hazards: hazard 字典列表，每个含 hazardTypeId / hazardLevelId / reasonText
            image_path: 现场截图路径（重大隐患时推送）
            camera_id: 摄像头/点位标识，用于告警定位与去重
        """
        if not hazards:
            return

        location = camera_id or "未指定点位"
        now = datetime.now()

        for hazard in hazards:
            try:
                type_id = hazard.get("hazardTypeId")
                level_id = hazard.get("hazardLevelId", 1)
                reason = hazard.get("reasonText") or ""
                type_name = HAZARD_ID_TO_NAME.get(type_id, f"未知类型({type_id})")
                level_name = HAZARD_LEVEL_ID_TO_NAME.get(level_id, "一般隐患")

                record = {
                    "time": now.strftime("%Y-%m-%d %H:%M:%S"),
                    "camera": location,
                    "hazardTypeId": type_id,
                    "hazardType": type_name,
                    "hazardLevelId": level_id,
                    "hazardLevel": level_name,
                    "reason": reason,
                }

                # 所有等级都先落日志
                self._log(record)

                # level=1 一般隐患：仅记录，不实时告警
                if level_id <= 1:
                    continue

                # 去重判断（仅对实时告警通道生效）
                if self._is_duplicate(location, type_id, now):
                    print(f"  [告警去重] {location} - {type_name} 在 {self.dedup_seconds}s 内已告警，跳过推送")
                    continue

                if level_id >= 3:
                    # 重大隐患：语音 + 飞书消息卡片
                    self._tts_alert(f"{type_name}。{reason}")
                    self._feishu_card(record)
                elif level_id == 2:
                    # 较大隐患：飞书消息卡片通知
                    self._feishu_card(record)

            except Exception as e:
                print(f"  ⚠️ 告警派发异常（已跳过该条）: {e}")
                traceback.print_exc()

    # ------------------------------------------------------------------
    # 去重
    # ------------------------------------------------------------------
    def _is_duplicate(self, camera_id, type_id, now) -> bool:
        key = (camera_id, type_id)
        last = self._last_alert.get(key)
        if last is not None and (now - last).total_seconds() < self.dedup_seconds:
            return True
        self._last_alert[key] = now
        return False

    # ------------------------------------------------------------------
    # 文案构造
    # ------------------------------------------------------------------
    def _build_card_text(self, record) -> str:
        level_emoji = {"重大隐患": "🔴", "较大隐患": "🟡", "一般隐患": "🟢"}
        emoji = level_emoji.get(record["hazardLevel"], "⚠️")
        return (
            f"**问题**: {record['hazardType']}\n"
            f"**时间**: {record['time']}\n"
            f"**位置**: {record['camera']}\n"
            f"**等级**: {emoji} {record['hazardLevel']}\n"
            f"**建议**: {record['reason']}"
        )

    # ------------------------------------------------------------------
    # 飞书通道
    # ------------------------------------------------------------------
    def _feishu_sign(self, timestamp: str) -> str:
        """飞书自定义机器人加签：HMAC-SHA256(key=timestamp\\nsecret, data="") 后 base64。"""
        string_to_sign = f"{timestamp}\n{self.webhook_secret}"
        hmac_code = hmac.new(
            string_to_sign.encode("utf-8"), digestmod=hashlib.sha256
        ).digest()
        return base64.b64encode(hmac_code).decode("utf-8")

    def _feishu_card(self, record: dict):
        """推送飞书 interactive 消息卡片。"""
        if not self.enable_feishu or not self.webhook_url:
            return
        template = {"重大隐患": "red", "较大隐患": "orange"}.get(
            record["hazardLevel"], "grey"
        )
        data = {
            "msg_type": "interactive",
            "card": {
                "config": {"wide_screen_mode": True},
                "header": {
                    "title": {"tag": "plain_text", "content": "🚨 安全隐患告警"},
                    "template": template,
                },
                "elements": [
                    {
                        "tag": "div",
                        "text": {"tag": "lark_md", "content": self._build_card_text(record)},
                    }
                ],
            },
        }
        # 可选加签
        if self.webhook_secret:
            timestamp = str(int(time.time()))
            data["timestamp"] = timestamp
            data["sign"] = self._feishu_sign(timestamp)
        try:
            resp = requests.post(self.webhook_url, json=data, timeout=10)
            result = resp.json()
            # 飞书成功：code==0（旧版字段 StatusCode==0）
            code = result.get("code", result.get("StatusCode"))
            if code not in (0, None):
                print(f"  ⚠️ 飞书推送返回异常: {result}")
        except Exception as e:
            print(f"  ⚠️ 飞书推送失败（已忽略）: {e}")

    # ------------------------------------------------------------------
    # TTS 语音通道（Windows SAPI）
    # ------------------------------------------------------------------
    def _tts_alert(self, text: str):
        if not self.enable_tts:
            return
        if sys.platform != "win32":
            print("  ℹ️ 非 Windows 平台，跳过 TTS 语音播报")
            return

        def _speak():
            try:
                import win32com.client
                import pythoncom
                pythoncom.CoInitialize()
                try:
                    speaker = win32com.client.Dispatch("SAPI.SpVoice")
                    for _ in range(max(1, self.tts_loop)):
                        speaker.Speak(f"警告！{text}")
                finally:
                    pythoncom.CoUninitialize()
            except ImportError:
                print("  ⚠️ 未安装 pywin32，无法进行 TTS 语音播报（pip install pywin32）")
            except Exception as e:
                print(f"  ⚠️ TTS 语音播报失败（已忽略）: {e}")

        # 后台线程执行，避免阻塞识别循环
        threading.Thread(target=_speak, daemon=True).start()

    # ------------------------------------------------------------------
    # 日志
    # ------------------------------------------------------------------
    def _log(self, record: dict):
        line = (
            f"[{record['time']}] "
            f"camera={record['camera']} "
            f"level={record['hazardLevel']}(id={record['hazardLevelId']}) "
            f"type={record['hazardType']}(id={record['hazardTypeId']}) "
            f"reason={record['reason']}"
        )
        print(f"  📝 [告警日志] {line}")
        try:
            with open(self.log_file, "a", encoding="utf-8") as f:
                f.write(json.dumps(record, ensure_ascii=False) + "\n")
        except Exception as e:
            print(f"  ⚠️ 写入告警日志失败（已忽略）: {e}")
