# -*- coding: utf-8 -*-
"""CVGAI 九页无障碍语义快照与基线比对工具。

用法（Windows PowerShell，务必用 E:\\py\\python.exe 运行）：
  1 生成/更新基线（会清空应用数据并逐页按文本点按采集）：
      E:\\py\\python.exe E:\\youxi\\CVGAI\\tools\\a11y\\snapshot.py
      E:\\py\\python.exe E:\\youxi\\CVGAI\\tools\\a11y\\snapshot.py --serial 127.0.0.1:16448
  2 与基线比对（输出新增/删除节点、无标签可点击节点，有缺陷返回码 1）：
      E:\\py\\python.exe E:\\youxi\\CVGAI\\tools\\a11y\\snapshot.py --check
      E:\\py\\python.exe E:\\youxi\\CVGAI\\tools\\a11y\\snapshot.py --check --serial 127.0.0.1:16448

说明：
  - 依赖 E:\\B\\MuMu\\nx_main\\adb.exe，默认目标模拟器 127.0.0.1:16448。
  - 每页抽取所有 node 的 (text, content-desc, clickable, bounds, class)，
    排序后写入 E:\\youxi\\CVGAI\\tools\\a11y\\baseline\\<页面名>.json。
  - 页面清单（九页）：onboarding workbench workspace providers debate_setup
    debate_run report compare settings。
  - --check 逐页读取基线并比对当前语义树，输出新增节点、删除节点、
    无标签可点击节点（clickable=true 且 text/content-desc 均为空）；
    任一页面存在差异或无标签可点击节点即视为缺陷，进程返回 1。
  - 页面切换全部按可见文本点按，导航顺序参考 tools\\a11y\\walk.py。
  - 复用 tools\\a11y\\audit.py 的 ADB 常量与 dump 函数；只读采集，
    不修改 code\\ 下任何源码。
退出码：
  0 全部通过 / 基线生成成功；1 存在缺陷或采集、比对失败。
"""
import argparse
import json
import os
import re
import subprocess
import sys
import tempfile
import time
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from audit import ADB, dump  # noqa: E402

BASE_DIR = os.path.join(HERE, "baseline")
TMP_DUMP = os.path.join(tempfile.gettempdir(), "cvgai_a11y_current.xml")

PAGES = [
    "onboarding",
    "workbench",
    "workspace",
    "providers",
    "debate_setup",
    "debate_run",
    "report",
    "compare",
    "settings",
]

SIG_KEYS = ("text", "content-desc", "clickable", "bounds", "class")


def shell(serial, *args):
    return subprocess.run(
        [ADB, "-s", serial] + list(args),
        capture_output=True, text=True, encoding="utf-8", errors="replace"
    ).stdout.strip()


def dump_tree(serial, attempts=3):
    last = None
    for _ in range(attempts):
        try:
            return dump(serial, TMP_DUMP)
        except SystemExit as exc:
            last = exc
            time.sleep(1.0)
    raise last


def find_text(root, target):
    for node in root.iter("node"):
        if (node.get("text") or "").strip() == target:
            return node
    for node in root.iter("node"):
        if target in (node.get("text") or ""):
            return node
    return None


def tap_text(serial, target, attempts=8):
    for attempt in range(attempts):
        root = dump_tree(serial)
        node = find_text(root, target)
        if node is not None:
            nums = [int(v) for v in re.findall(r"-?\d+", node.get("bounds", ""))]
            if len(nums) == 4:
                x = (nums[0] + nums[2]) // 2
                y = (nums[1] + nums[3]) // 2
                shell(serial, "shell", "input", "tap", str(x), str(y))
                time.sleep(1.2)
                return
        # 页面可能滚动位置不对：交替上下滚动后再找，消除偶发"未找到"失败。
        if attempt % 2 == 0:
            shell(serial, "shell", "input", "swipe", "450", "850", "450", "250", "300")
        else:
            shell(serial, "shell", "input", "swipe", "450", "250", "450", "850", "300")
        time.sleep(0.8)
    raise SystemExit("未找到可点按文本: " + target)


def node_record(node):
    return {
        "text": (node.get("text") or "").strip(),
        "content-desc": (node.get("content-desc") or "").strip(),
        "clickable": node.get("clickable") == "true",
        "bounds": (node.get("bounds") or "").strip(),
        "class": (node.get("class") or "").strip(),
    }


def sort_key(record):
    return tuple(record[key] for key in SIG_KEYS)


def signature(record):
    return tuple(record[key] for key in SIG_KEYS)


def extract(root):
    records = []
    for node in root.iter("node"):
        record = node_record(node)
        parts = []
        for item in node.iter("node"):
            text = (item.get("text") or "").strip()
            desc = (item.get("content-desc") or "").strip()
            if text:
                parts.append(text)
            if desc:
                parts.append(desc)
        record["subtree"] = " ".join(parts).strip()
        records.append(record)
    records.sort(key=sort_key)
    return records


def capture(serial):
    return extract(dump_tree(serial))


def save_baseline(page, serial, records):
    payload = {
        "page": page,
        "serial": serial,
        "node_count": len(records),
        "nodes": records,
    }
    path = os.path.join(BASE_DIR, page + ".json")
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(payload, handle, ensure_ascii=False, indent=2)
    return path


def format_sig(sig, count):
    text, desc, clickable, bounds, cls = sig
    prefix = "" if count == 1 else "x%d " % count
    return "%s%s text=%r desc=%r clickable=%s bounds=%s" % (
        prefix, cls, text, desc, clickable, bounds
    )


def check_page(page, records):
    path = os.path.join(BASE_DIR, page + ".json")
    if not os.path.exists(path):
        return ["%s: 缺少基线文件 %s" % (page, path)], True

    with open(path, "r", encoding="utf-8") as handle:
        baseline = json.load(handle)

    base_counter = Counter(signature(item) for item in baseline.get("nodes", []))
    cur_counter = Counter(signature(item) for item in records)
    added = cur_counter - base_counter
    deleted = base_counter - cur_counter

    lines = []
    defect = False

    if added:
        defect = True
        lines.append("%s: 新增节点 %d" % (page, sum(added.values())))
        for sig, count in sorted(added.items()):
            lines.append("  + " + format_sig(sig, count))

    if deleted:
        defect = True
        lines.append("%s: 删除节点 %d" % (page, sum(deleted.values())))
        for sig, count in sorted(deleted.items()):
            lines.append("  - " + format_sig(sig, count))

    unlabeled = [
        item for item in records
        if item["clickable"] and not item["text"] and not item["content-desc"] and not item.get("subtree")
    ]
    if unlabeled:
        defect = True
        lines.append("%s: 无标签可点击节点 %d" % (page, len(unlabeled)))
        for item in unlabeled:
            lines.append("  ! %s bounds=%s" % (item["class"], item["bounds"]))

    if not lines:
        lines.append("%s: OK" % page)
    return lines, defect


def walk(serial):
    os.makedirs(BASE_DIR, exist_ok=True)

    shell(serial, "shell", "pm", "clear", "com.cvgai.app")
    shell(serial, "shell", "am", "start", "-n", "com.cvgai.app/.MainActivity")
    time.sleep(2.5)

    pages = {}
    pages["onboarding"] = capture(serial)

    tap_text(serial, "开始使用")
    pages["workbench"] = capture(serial)

    tap_text(serial, "新任务")
    pages["workspace"] = capture(serial)
    tap_text(serial, "返回")

    tap_text(serial, "服务管理")
    pages["providers"] = capture(serial)
    tap_text(serial, "返回")

    tap_text(serial, "发起讨论")
    pages["debate_setup"] = capture(serial)
    tap_text(serial, "开始讨论")
    pages["debate_run"] = capture(serial)
    tap_text(serial, "生成报告")
    pages["report"] = capture(serial)
    tap_text(serial, "返回")
    tap_text(serial, "返回")
    tap_text(serial, "返回")

    tap_text(serial, "比较中心")
    pages["compare"] = capture(serial)
    tap_text(serial, "返回")

    tap_text(serial, "设置")
    pages["settings"] = capture(serial)
    tap_text(serial, "返回")

    missing = [page for page in PAGES if page not in pages]
    if missing:
        raise SystemExit("未采集到页面: " + ", ".join(missing))
    return pages


def main():
    parser = argparse.ArgumentParser(description="CVGAI 九页语义快照/基线比对")
    parser.add_argument("--serial", default="127.0.0.1:16448")
    parser.add_argument("--check", action="store_true", help="与基线比对，不写入基线")
    args = parser.parse_args()

    pages = walk(args.serial)

    if not args.check:
        total = 0
        for page in PAGES:
            path = save_baseline(page, args.serial, pages[page])
            total += len(pages[page])
            print("baseline %s: %d nodes -> %s" % (page, len(pages[page]), path))
        print("BASELINE OK %d pages / %d nodes" % (len(PAGES), total))
        sys.exit(0)

    all_lines = []
    defect = False
    for page in PAGES:
        lines, bad = check_page(page, pages[page])
        all_lines.extend(lines)
        defect = defect or bad

    print("\n".join(all_lines))
    print("RESULT " + ("FAIL" if defect else "PASS"))
    sys.exit(1 if defect else 0)


if __name__ == "__main__":
    main()
