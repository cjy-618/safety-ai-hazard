"""多源摄像头定时拍照脚本。

通过 OpenCV 接入各类视频源（USB / RTSP / RTMP），定时抓帧保存到指定目录，
再由 pipeline.py 的 --watch 模式拾取识别。与识别流程解耦。

用法示例：
  # USB 摄像头
  python camera_capture.py --cam 0 --save-dir ./snapshots/cam01 --interval 10
  # 网络 IP 摄像机 / 无人机 RTMP 推流
  python camera_capture.py --cam "rtsp://user:pwd@ip:554/stream" --save-dir ./snapshots/cam02
  # 多路轮询（各路写入 save-dir 下的独立子目录 cam0/cam1/cam2）
  python camera_capture.py --cameras 0,1,2 --save-dir ./snapshots --interval 10
"""

import sys
import os

# Windows GBK 编码下 emoji 会崩溃，强制 UTF-8
if sys.platform == "win32":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")

import time
import argparse
import threading
from datetime import datetime

import cv2


def _parse_source(src: str):
    """将来源字符串解析为 cv2.VideoCapture 可接受的参数。

    纯数字 -> USB 摄像头索引(int)；否则按 URL 字符串处理。
    """
    s = src.strip()
    if s.isdigit():
        return int(s)
    return s


def _atomic_save(frame, save_dir: str, prefix: str) -> str:
    """先写临时文件再 rename，避免 watch 读到半张图。"""
    ts = datetime.now().strftime("%Y%m%d_%H%M%S_") + f"{datetime.now().microsecond // 1000:03d}"
    final_name = f"{prefix}_{ts}.jpg"
    final_path = os.path.join(save_dir, final_name)
    tmp_path = os.path.join(save_dir, f".{final_name}.tmp")
    cv2.imwrite(tmp_path, frame)
    os.replace(tmp_path, final_path)
    return final_path


def capture_loop(source, save_dir: str, interval: float, max_size: int = 0,
                 prefix: str = "cam", stop_event: "threading.Event" = None):
    """单路摄像头采集循环：定时抓帧 -> 保存。支持断流重连。"""
    os.makedirs(save_dir, exist_ok=True)
    cap_src = _parse_source(source) if isinstance(source, str) else source

    cap = None
    backoff = 1.0
    max_backoff = 30.0

    def _open():
        c = cv2.VideoCapture(cap_src)
        return c if c is not None and c.isOpened() else None

    print(f"[{prefix}] 启动采集: source={source} save_dir={save_dir} interval={interval}s")

    try:
        while stop_event is None or not stop_event.is_set():
            # 确保已连接
            if cap is None or not cap.isOpened():
                if cap is not None:
                    cap.release()
                cap = _open()
                if cap is None:
                    print(f"[{prefix}] ⚠️ 无法打开视频源，{backoff:.0f}s 后重连...")
                    _wait(backoff, stop_event)
                    backoff = min(backoff * 2, max_backoff)
                    continue
                backoff = 1.0
                print(f"[{prefix}] ✅ 视频源已连接")

            ok, frame = cap.read()
            if not ok or frame is None:
                print(f"[{prefix}] ⚠️ 读取帧失败，释放并重连...")
                cap.release()
                cap = None
                _wait(backoff, stop_event)
                backoff = min(backoff * 2, max_backoff)
                continue

            # 可选降采样
            if max_size and max(frame.shape[:2]) > max_size:
                scale = max_size / max(frame.shape[:2])
                frame = cv2.resize(frame, None, fx=scale, fy=scale)

            try:
                path = _atomic_save(frame, save_dir, prefix)
                print(f"[{prefix}] 📸 已保存: {path}")
            except Exception as e:
                print(f"[{prefix}] ⚠️ 保存失败（已忽略）: {e}")

            _wait(interval, stop_event)
    finally:
        if cap is not None:
            cap.release()
        print(f"[{prefix}] 采集已停止")


def _wait(seconds: float, stop_event: "threading.Event" = None):
    """可被 stop_event 打断的等待。"""
    if stop_event is None:
        time.sleep(seconds)
        return
    stop_event.wait(timeout=seconds)


def main():
    parser = argparse.ArgumentParser(
        description="多源摄像头定时拍照脚本",
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--cam", type=str,
                       help="单个视频源：USB 索引(如 0)或 URL(rtsp://.../rtmp://...)")
    group.add_argument("--cameras", type=str,
                       help="多路视频源，逗号分隔(如 0,1,2)，各路写入 save-dir 下独立子目录")
    parser.add_argument("--save-dir", type=str, required=True, help="截图保存目录")
    parser.add_argument("--interval", type=float, default=10.0, help="拍照间隔秒数（默认 10）")
    parser.add_argument("--max-size", type=int, default=0,
                        help="可选：降采样长边像素（0 表示不缩放）")
    parser.add_argument("--prefix", type=str, default=None,
                        help="文件名前缀（默认取来源标识）")

    args = parser.parse_args()

    if args.cameras:
        sources = [s.strip() for s in args.cameras.split(",") if s.strip()]
        stop_event = threading.Event()
        threads = []
        for src in sources:
            safe = src.replace(":", "_").replace("/", "_").replace("\\", "_")
            sub_dir = os.path.join(args.save_dir, f"cam{safe}")
            prefix = args.prefix or f"cam{safe}"
            t = threading.Thread(
                target=capture_loop,
                args=(src, sub_dir, args.interval, args.max_size, prefix, stop_event),
                daemon=True,
            )
            t.start()
            threads.append(t)

        print(f"已启动 {len(threads)} 路摄像头采集，Ctrl+C 停止")
        try:
            while any(t.is_alive() for t in threads):
                time.sleep(0.5)
        except KeyboardInterrupt:
            print("\n收到停止信号，正在关闭所有采集线程...")
            stop_event.set()
            for t in threads:
                t.join(timeout=5)
            print("已全部停止，再见！")
    else:
        prefix = args.prefix or "cam"
        try:
            capture_loop(args.cam, args.save_dir, args.interval, args.max_size, prefix)
        except KeyboardInterrupt:
            print("\n收到停止信号，采集结束，再见！")


if __name__ == "__main__":
    main()
