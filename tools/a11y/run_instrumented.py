"""CVGAI 仪器测执行器：停读屏 -> 跑测 -> 恢复读屏。

为什么需要它：
  天坦读屏（com.bjbyhd.screenreader_huawei）在前台时会接管无障碍焦点，
  与 Compose 仪器测的语义树抢占同一套节点，导致 allNinePagesAreReachable
  这类翻页用例出现 "Process crashed"（进程被 signal 9 杀掉）。
  实测：停读屏后同一用例 OK (1 test)，开读屏必崩。
  读屏是产品的一部分，但跑仪器测时必须让位；测完必须恢复，
  否则真实用户侧的无障碍验证会失效。

用法：
  E:\\py\\python.exe tools\\a11y\\run_instrumented.py --serial 127.0.0.1:16448
  E:\\py\\python.exe tools\\a11y\\run_instrumented.py --serial 127.0.0.1:16448 \
      --class com.cvgai.app.RealChatFlowAuditTest

退出码：0 全过；1 有失败；2 环境异常（设备不在线等）。
"""
import argparse
import re
import subprocess
import sys
import threading

ADB = r"E:\B\MuMu\nx_main\adb.exe"
READER_SERVICE = "com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService"
READER_PKG = "com.bjbyhd.screenreader_huawei"
INSTRUMENTATION = "com.cvgai.app.test/androidx.test.runner.AndroidJUnitRunner"


def adb(serial, *args, timeout=180):
    cmd = [ADB, "-s", serial] + list(args)
    try:
        return subprocess.run(
            cmd, capture_output=True, text=True, timeout=timeout, check=False
        )
    except subprocess.TimeoutExpired:
        print("[FAIL] adb 命令超时: " + " ".join(args))
        return None


def reader_state(serial):
    """返回读屏当前是否绑定。"""
    res = adb(serial, "shell", "settings", "get", "secure", "enabled_accessibility_services")
    if res is None:
        return False
    return READER_SERVICE in (res.stdout or "")


def set_reader(serial, enabled):
    if enabled:
        adb(serial, "shell", "settings", "put", "secure",
            "enabled_accessibility_services", READER_SERVICE)
        adb(serial, "shell", "settings", "put", "secure", "accessibility_enabled", "1")
    else:
        # 一律用 delete 摘服务：一步 put 空串会被 shell 吞成 Bad arguments。
        adb(serial, "shell", "settings", "delete", "secure",
            "enabled_accessibility_services")
        adb(serial, "shell", "settings", "put", "secure", "accessibility_enabled", "0")


def reader_alive(serial):
    """读屏服务是否又被系统拉起（测试期间会被重新绑定）。"""
    res = adb(serial, "shell", "settings", "get", "secure",
              "enabled_accessibility_services")
    if res is None:
        return False
    return READER_SERVICE in (res.stdout or "")


def kill_reader(serial):
    """强杀读屏进程。

    比反复改 settings 更可靠：系统会在 Activity 启动时把读屏重新拉起并重新绑定，
    而每次 adb shell settings 调用都会唤起 ActivityManager，与 Compose 测试抢主线程，
    反而把测试搞崩（实测 AppFlowTest 单独跑 11/11 通过，加轮询后第 1 项就崩）。
    杀进程不触碰系统服务调度，对测试无干扰。
    """
    adb(serial, "shell", "am", "force-stop", READER_PKG)
    adb(serial, "shell", "pkill", "-f", READER_PKG)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--serial", default="127.0.0.1:16448")
    parser.add_argument("--class", dest="klass", default="")
    parser.add_argument("--keep-reader", action="store_true",
                        help="跑测期间保持读屏开启（默认关闭，测完恢复）")
    args = parser.parse_args()

    state = adb(args.serial, "get-state")
    if state is None or "device" not in (state.stdout or ""):
        print("[FAIL] 设备不在线: " + args.serial)
        return 2

    was_on = reader_state(args.serial)
    print("[INFO] 跑测前读屏状态: " + ("开启" if was_on else "关闭"))

    if was_on and not args.keep_reader:
        print("[INFO] 关闭读屏，避免与 Compose 语义树抢焦点")
        set_reader(args.serial, False)
    else:
        was_on = False

    # 守护：系统会在 Activity 启动时把读屏重新拉起（如 BridgeActivity 深链），
    # 一旦拉起就会抢走无障碍焦点，Compose 语义树随即失效，进程被 signal 9 杀掉。
    # 跑测期间持续按压关闭状态。
    stop_guard = threading.Event()

    def guard():
        while not stop_guard.wait(3):
            if reader_alive(args.serial):
                set_reader(args.serial, False)

    guard_thread = None
    if was_on:
        guard_thread = threading.Thread(target=guard, daemon=True)
        guard_thread.start()

    extra = []
    if args.klass:
        extra = ["-e", "class", args.klass]

    try:
        print("[INFO] 开始跑仪器测" + ("：" + args.klass if args.klass else ""))
        res = adb(args.serial, "shell", "am", "instrument", "-w", *extra,
                  INSTRUMENTATION, timeout=1800)
        output = (res.stdout or "") + (res.stderr or "")
        print(output.strip())

        if "OK (" in output:
            result = 0
        elif re.search(r"FAILURES!!!|Process crashed", output):
            result = 1
        else:
            result = 1
        return result
    finally:
        stop_guard.set()
        if was_on:
            print("[INFO] 恢复读屏绑定")
            set_reader(args.serial, True)
        else:
            print("[INFO] 跑测前读屏本就是关闭状态，不做恢复")


if __name__ == "__main__":
    sys.exit(main())
