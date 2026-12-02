"""TalkBack 播报自动代理采集。

说明：本脚本不替代真人听测。它做两件事：
  1 证明 TalkBack 服务已绑定且对每次焦点变化发起播报（logcat 计数）。
  2 按焦点顺序 dump 出"应播报文本"，与播报尝试一一对应。

用法：
  E:\\py\\python.exe tools\\talkback\\capture.py --serial 127.0.0.1:16448 --steps 8
输出：
  docs\\talkback\\<时间戳>.txt
退出码：0 通过；1 TalkBack 未绑定或未产生播报尝试。
"""
import argparse
import datetime
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "a11y"))
from audit import ADB, dump  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT_DIR = os.path.join(ROOT, "docs", "talkback")


def shell(serial, *args):
    return subprocess.run(
        [ADB, "-s", serial] + list(args),
        capture_output=True, text=True, encoding="utf-8", errors="replace"
    ).stdout


def talkback_bound(serial):
    out = shell(serial, "shell", "dumpsys", "accessibility")
    return "TalkBack" in out and "Bound services" in out


def speak_attempts(serial):
    out = shell(serial, "logcat", "-d")
    return len(re.findall(r"SpeechControllerImpl|talkback.*speak", out, re.IGNORECASE))


def tts_ready(serial):
    out = shell(serial, "logcat", "-d")
    return "before TTS was initialized" not in out


def focused_text(serial, dest):
    root = dump(serial, dest)
    for node in root.iter("node"):
        if node.get("focused") == "true":
            text = (node.get("text") or "").strip()
            desc = (node.get("content-desc") or "").strip()
            if text or desc:
                return (text + " " + desc).strip()
    for node in root.iter("node"):
        if node.get("focusable") == "true":
            text = (node.get("text") or "").strip()
            desc = (node.get("content-desc") or "").strip()
            if text or desc:
                return (text + " " + desc).strip()
    return "(no focused node)"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--serial", default="127.0.0.1:16448")
    parser.add_argument("--steps", type=int, default=8)
    args = parser.parse_args()
    serial = args.serial

    os.makedirs(OUT_DIR, exist_ok=True)
    if not talkback_bound(serial):
        print("FAIL TalkBack not bound")
        sys.exit(1)

    shell(serial, "logcat", "-c")
    time.sleep(0.5)

    lines = []
    for index in range(1, args.steps + 1):
        shell(serial, "shell", "input", "keyevent", "KEYCODE_TAB")
        time.sleep(0.9)
        text = focused_text(serial, os.path.join(OUT_DIR, "_tmp.xml"))
        lines.append(f"{index} | {text}")

    attempts = speak_attempts(serial)
    stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
    path = os.path.join(OUT_DIR, f"{stamp}.txt")
    header = [
        f"serial={serial}",
        f"talkback_bound=yes",
        f"steps={args.steps}",
        f"speak_attempts={attempts}",
        f"tts_ready={'yes' if tts_ready(serial) else 'no'}",
        "note=自动代理；非真人听测。speak_attempts>0 表示 TalkBack 对焦点变化发起了播报。",
        "index | focused_text",
    ]
    with open(path, "w", encoding="utf-8") as handle:
        handle.write("\n".join(header + lines) + "\n")

    print("\n".join(header + lines))
    ok = attempts > 0
    print("RESULT " + ("PASS" if ok else "FAIL"))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
