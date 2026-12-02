"""天坦读屏 + 华为 TTS 真实发声验证。

与 capture.py 的区别：capture.py 只证明"发起播报"；本脚本验证真实发声链路：
  1 logcat 中 TTS 引擎（com.android.appletts）确实收到 onSynthesizeText: 文本
    并输出 onSynthesizeText: done。
  2 dumpsys audio 中 uid 10044 的 appletts AudioTrack 出现 state:started，
    且 usage=USAGE_ASSISTANCE_ACCESSIBILITY（无障碍播报音频流真正开播）。

用法：
  E:\\py\\python.exe tools\\talkback\\verify_voice.py --serial 127.0.0.1:16512
可选：
  --serial   目标设备（默认 127.0.0.1:16512）
  --rounds   触发轮数，每轮发送 TAB(61) + DPAD_DOWN(20)（默认 3）
  --wait     每次按键后等待朗读的秒数（默认 1.6）
  --uid      appletts 的 uid（默认自动探测，失败用 10044）
退出码：0 PASS；1 FAIL。
"""
import argparse
import datetime
import os
import re
import shutil
import subprocess
import sys
import time

try:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
except Exception:
    pass

try:
    sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "a11y"))
    from audit import ADB  # noqa: E402
except Exception:
    ADB = shutil.which("adb") or "adb"

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT_DIR = os.path.join(ROOT, "docs", "talkback")

APP_PKG = "com.android.appletts"
TB_PKG = "com.bjbyhd.screenreader_huawei"
USAGE = "USAGE_ASSISTANCE_ACCESSIBILITY"
KEYS = [("61", "TAB"), ("20", "DPAD_DOWN")]

NEW_RE = re.compile(
    r"new player piid:(\d+) uid/pid:(\d+)/\d+ type:(\S+) attr:.*?usage=(\w+)"
)
STATE_RE = re.compile(r"player piid:(\d+) state:(\w+)")
LIVE_RE = re.compile(
    r"AudioPlaybackConfiguration piid:(\d+) .*?type:(\S+) u/pid:(\d+)/\d+ "
    r"state:(\w+) attr:.*?usage=(\w+)"
)
SYNTH_RE = re.compile(r"onSynthesizeText:\s?(.*)$")
CJK_RE = re.compile(r"[\u4e00-\u9fff]")


def adb(serial, *args, timeout=25):
    try:
        res = subprocess.run(
            [ADB, "-s", serial] + list(args),
            capture_output=True, text=True, encoding="utf-8",
            errors="replace", timeout=timeout,
        )
        return res.stdout, res.returncode, res.stderr
    except subprocess.TimeoutExpired:
        return "", 124, "timeout"
    except FileNotFoundError:
        return "", 127, "adb not found"


def detect_uid(serial):
    out, _, _ = adb(serial, "shell", "dumpsys", "package", APP_PKG)
    match = re.search(r"userId=(\d+)", out)
    if match:
        return int(match.group(1))
    return 10044


def talkback_bound(serial):
    out, _, _ = adb(serial, "shell", "dumpsys", "accessibility")
    return TB_PKG in out and "Bound services" in out


def parse_synth(logcat_text):
    texts, done = [], 0
    for line in logcat_text.splitlines():
        if "onSynthesizeText:" not in line:
            continue
        match = SYNTH_RE.search(line)
        if not match:
            continue
        payload = match.group(1).strip()
        if payload == "done":
            done += 1
            continue
        if not payload or re.fullmatch(r"\d+", payload):
            continue
        if CJK_RE.search(payload):
            texts.append(payload)
    unique = list(dict.fromkeys(texts))
    return texts, unique, done


def analyze_audio(text, uid, seed=None):
    players = dict(seed or {})
    started = set()
    live = []
    for line in text.splitlines():
        match = NEW_RE.search(line)
        if match:
            piid, u, typ, usage = match.groups()
            players[piid] = {"uid": int(u), "type": typ, "usage": usage}
            continue
        match = STATE_RE.search(line)
        if match:
            piid, state = match.groups()
            info = players.get(piid)
            if (
                state == "started"
                and info
                and info["uid"] == uid
                and info["type"].endswith("AudioTrack")
                and info["usage"] == USAGE
            ):
                started.add(piid)
            continue
        match = LIVE_RE.search(line)
        if match:
            piid, typ, u, state, usage = match.groups()
            if (
                int(u) == uid
                and state == "started"
                and typ.endswith("AudioTrack")
                and usage == USAGE
            ):
                live.append(line.strip())
    return players, started, live


def main():
    parser = argparse.ArgumentParser(description="验证天坦读屏+appletts TTS 真实发声")
    parser.add_argument("--serial", default="127.0.0.1:16512")
    parser.add_argument("--rounds", type=int, default=3)
    parser.add_argument("--wait", type=float, default=1.6)
    parser.add_argument("--uid", type=int, default=None)
    args = parser.parse_args()
    serial = args.serial

    state, _, _ = adb(serial, "get-state")
    if "device" not in state:
        print("FAIL 设备未连接: " + serial)
        sys.exit(1)

    uid = args.uid if args.uid is not None else detect_uid(serial)
    bound = talkback_bound(serial)
    if not bound:
        print("FAIL 天坦读屏未绑定无障碍服务: " + TB_PKG)
        sys.exit(1)

    base_text, _, _ = adb(serial, "shell", "dumpsys", "audio")
    base_players, base_started, _ = analyze_audio(base_text, uid)

    adb(serial, "logcat", "-c")
    time.sleep(0.4)

    live_evidence = []
    for _ in range(max(1, args.rounds)):
        for code, _name in KEYS:
            adb(serial, "shell", "input", "keyevent", code)
            time.sleep(args.wait)
            sample, _, _ = adb(serial, "shell", "dumpsys", "audio")
            _, _, live = analyze_audio(sample, uid, seed=base_players)
            live_evidence.extend(live)

    logcat_text, _, _ = adb(serial, "logcat", "-d")
    all_texts, unique_texts, done = parse_synth(logcat_text)

    after_text, _, _ = adb(serial, "shell", "dumpsys", "audio")
    after_players, after_started, after_live = analyze_audio(
        after_text, uid, seed=base_players
    )
    new_started = sorted(after_started - base_started)
    live_evidence.extend(after_live)
    live_evidence = list(dict.fromkeys(live_evidence))

    audio_ok = bool(live_evidence) or bool(new_started)
    text_ok = len(unique_texts) >= 3
    done_ok = done >= 1
    ok = audio_ok and text_ok and done_ok

    evidence = []
    for piid in new_started:
        evidence.append(f"audio player piid:{piid} uid={uid} state:started usage={USAGE}")
    for line in live_evidence[:5]:
        evidence.append("audio live " + line)

    stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
    os.makedirs(OUT_DIR, exist_ok=True)
    report = os.path.join(OUT_DIR, f"verify-{stamp}.txt")

    lines = [
        f"serial={serial}",
        f"appletts_uid={uid}",
        f"talkback_bound={'yes' if bound else 'no'}",
        f"tts_texts={len(unique_texts)}",
        f"tts_done={done}",
        f"audio_started={'yes' if audio_ok else 'no'}",
        "朗读文本:",
    ]
    for index, text in enumerate(unique_texts, 1):
        lines.append(f"{index} {text}")
    lines.append("证据:")
    lines.extend(evidence if evidence else ["(无 audio started 证据)"])
    lines.append("RESULT " + ("PASS" if ok else "FAIL"))

    with open(report, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")

    print("\n".join(lines))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
