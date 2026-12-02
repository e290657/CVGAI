"""CVGAI 无障碍自动审计：uiautomator 语义树检查。

用法：
  E:\\py\\python.exe tools\\a11y\\audit.py --serial 127.0.0.1:16448
  E:\\py\\python.exe tools\\a11y\\audit.py --serial 127.0.0.1:16448 --dump docs\\a11y\\workbench.xml

检查项：
  1 可点击节点必须有 text 或 content-desc
  2 可点击节点触控尺寸 >= 48dp
  3 页面必须有标题类节点（非空 text 数量 > 0）
退出码：0 全过；1 有缺陷。
"""
import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

ADB = r"E:\B\MuMu\nx_main\adb.exe"


def run(args, serial):
    cmd = [ADB, "-s", serial] + args
    out = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    return out.returncode, out.stdout.strip()


def density(serial):
    _, out = run(["shell", "wm", "density"], serial)
    match = re.search(r"(\d+)", out)
    return int(match.group(1)) if match else 160


def dump(serial, dest):
    run(["shell", "uiautomator", "dump", "/sdcard/cvgai_dump.xml"], serial)
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    run(["pull", "/sdcard/cvgai_dump.xml", dest], serial)
    if not os.path.exists(dest):
        raise SystemExit("dump failed: " + dest)
    return ET.parse(dest).getroot()


def bounds(node):
    raw = node.get("bounds", "")
    nums = [int(v) for v in re.findall(r"-?\d+", raw)]
    if len(nums) != 4:
        return 0, 0
    return nums[2] - nums[0], nums[3] - nums[1]


def subtree_label(node):
    parts = []
    for item in node.iter("node"):
        text = (item.get("text") or "").strip()
        desc = (item.get("content-desc") or "").strip()
        if text:
            parts.append(text)
        if desc:
            parts.append(desc)
    return " ".join(parts).strip()


def audit(root, dpi):
    min_px = int(48 * dpi / 160)
    screen_h = 0
    for first in root.iter("node"):
        nums = [int(v) for v in re.findall(r"-?\d+", first.get("bounds", ""))]
        if len(nums) == 4:
            screen_h = nums[3]
            break
    clickable = 0
    no_label = []
    small = []
    texts = []
    for node in root.iter("node"):
        text = (node.get("text") or "").strip()
        desc = (node.get("content-desc") or "").strip()
        if text:
            texts.append(text)
        if node.get("clickable") == "true":
            clickable += 1
            label = (text + " " + desc).strip() or subtree_label(node)
            if not label:
                no_label.append(node.get("class", "?"))
            w, h = bounds(node)
            nums = [int(v) for v in re.findall(r"-?\d+", node.get("bounds", ""))]
            clipped = len(nums) == 4 and (nums[1] <= 0 or nums[3] >= screen_h)
            if not clipped and (w < min_px or h < min_px):
                small.append(f"{node.get('class','?')} {w}x{h}px < {min_px}px ({label})")
    return {
        "clickable": clickable,
        "no_label": no_label,
        "small": small,
        "texts": texts,
        "min_px": min_px,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--serial", default="127.0.0.1:16448")
    parser.add_argument("--dump", default="docs/a11y/current.xml")
    args = parser.parse_args()

    dpi = density(args.serial)
    root = dump(args.serial, args.dump)
    result = audit(root, dpi)

    print(f"serial={args.serial} density={dpi} min_touch={result['min_px']}px")
    print(f"clickable={result['clickable']} texts={len(result['texts'])}")
    print("texts: " + " | ".join(result["texts"][:20]))
    if result["no_label"]:
        print("FAIL clickable without label:")
        for item in result["no_label"]:
            print("  " + item)
    if result["small"]:
        print("FAIL touch target too small:")
        for item in result["small"]:
            print("  " + item)
    if not result["texts"]:
        print("FAIL page has no readable text")
    ok = not result["no_label"] and not result["small"] and result["texts"]
    print("RESULT " + ("PASS" if ok else "FAIL"))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
