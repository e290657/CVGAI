"""CVGAI 九页自动巡检：按文本点按，逐页落 dump 并做无障碍检查。

用法：
  E:\\py\\python.exe tools\\a11y\\walk.py --serial 127.0.0.1:16448
输出：
  docs\\a11y\\<页面>.xml  每页语义树
  docs\\a11y\\walk-report.txt 巡检结论
退出码：0 全过；1 有缺陷。
"""
import argparse
import os
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from audit import ADB, audit, density, dump  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT_DIR = os.path.join(ROOT, "docs", "a11y")


def shell(serial, *args):
    return subprocess.run(
        [ADB, "-s", serial] + list(args),
        capture_output=True, text=True, encoding="utf-8", errors="replace"
    ).stdout.strip()


def find_text(root, target):
    for node in root.iter("node"):
        if (node.get("text") or "").strip() == target:
            return node
    for node in root.iter("node"):
        if target in (node.get("text") or ""):
            return node
    return None


def tap_text(serial, target, dpi, tries=8):
    for attempt in range(tries):
        root = dump(serial, os.path.join(OUT_DIR, "_tmp.xml"))
        node = find_text(root, target)
        if node is not None:
            nums = [int(v) for v in __import__("re").findall(r"-?\d+", node.get("bounds", ""))]
            if len(nums) != 4:
                raise SystemExit(f"bad bounds for: {target}")
            x = (nums[0] + nums[2]) // 2
            y = (nums[1] + nums[3]) // 2
            shell(serial, "shell", "input", "tap", str(x), str(y))
            time.sleep(1.2)
            return
        if attempt % 2 == 0:
            shell(serial, "shell", "input", "swipe", "450", "850", "450", "250", "300")
        else:
            shell(serial, "shell", "input", "swipe", "450", "250", "450", "850", "300")
        time.sleep(0.7)
    raise SystemExit(f"text not found after scroll: {target}")


def check_page(serial, name, dpi, report):
    root = dump(serial, os.path.join(OUT_DIR, f"{name}.xml"))
    result = audit(root, dpi)
    ok = not result["no_label"] and not result["small"] and bool(result["texts"])
    report.append(f"{name}: clickable={result['clickable']} texts={len(result['texts'])} "
                  f"no_label={len(result['no_label'])} small={len(result['small'])} -> "
                  f"{'PASS' if ok else 'FAIL'}")
    for item in result["no_label"]:
        report.append(f"  no_label {name}: {item}")
    for item in result["small"]:
        report.append(f"  small {name}: {item}")
    return ok


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--serial", default="127.0.0.1:16448")
    args = parser.parse_args()
    serial = args.serial
    dpi = density(serial)
    os.makedirs(OUT_DIR, exist_ok=True)

    report = []
    all_ok = True

    old_a11y = shell(serial, "shell", "settings", "get", "secure", "enabled_accessibility_services")
    old_enabled = shell(serial, "shell", "settings", "get", "secure", "accessibility_enabled")
    shell(serial, "shell", "settings", "put", "secure", "enabled_accessibility_services", "null")
    shell(serial, "shell", "settings", "put", "secure", "accessibility_enabled", "0")
    time.sleep(1.0)

    shell(serial, "shell", "pm", "clear", "com.cvgai.app")
    shell(serial, "shell", "am", "start", "-n", "com.cvgai.app/.MainActivity")
    time.sleep(2.5)

    all_ok &= check_page(serial, "01_onboarding", dpi, report)
    tap_text(serial, "开始使用", dpi)
    all_ok &= check_page(serial, "02_workbench", dpi, report)

    tap_text(serial, "服务管理", dpi)
    all_ok &= check_page(serial, "03_providers", dpi, report)
    tap_text(serial, "添加服务", dpi)
    all_ok &= check_page(serial, "03b_provider_dialog", dpi, report)
    tap_text(serial, "取消", dpi)
    tap_text(serial, "返回上级", dpi)

    tap_text(serial, "发起讨论", dpi)
    all_ok &= check_page(serial, "04_debate_setup", dpi, report)
    tap_text(serial, "开始讨论", dpi)
    all_ok &= check_page(serial, "05_debate_run", dpi, report)
    tap_text(serial, "生成报告", dpi)
    all_ok &= check_page(serial, "06_report", dpi, report)
    tap_text(serial, "返回", dpi)
    tap_text(serial, "返回", dpi)
    tap_text(serial, "返回", dpi)

    tap_text(serial, "比较中心", dpi)
    all_ok &= check_page(serial, "07_compare", dpi, report)
    tap_text(serial, "导出比较", dpi)
    all_ok &= check_page(serial, "07b_compare_exported", dpi, report)
    tap_text(serial, "返回", dpi)

    tap_text(serial, "设置", dpi)
    all_ok &= check_page(serial, "08_settings", dpi, report)
    tap_text(serial, "最大", dpi)
    all_ok &= check_page(serial, "08b_settings_largest", dpi, report)
    tap_text(serial, "返回", dpi)

    tap_text(serial, "新任务", dpi)
    all_ok &= check_page(serial, "09_workspace", dpi, report)
    tap_text(serial, "返回", dpi)

    restore = old_a11y if old_a11y and "null" not in old_a11y else "com.google.android.marvin.talkback/.TalkBackService"
    shell(serial, "shell", "settings", "put", "secure", "enabled_accessibility_services", restore)
    shell(serial, "shell", "settings", "put", "secure", "accessibility_enabled", old_enabled or "1")
    time.sleep(1.0)

    report.append("RESULT " + ("PASS" if all_ok else "FAIL"))
    text = "\n".join(report)
    with open(os.path.join(OUT_DIR, "walk-report.txt"), "w", encoding="utf-8") as handle:
        handle.write(text + "\n")
    print(text)
    sys.exit(0 if all_ok else 1)


if __name__ == "__main__":
    main()
