---
DOC_ID: TOOL_MEBAT
VER: 1.0
UPDATED: 2026-12-02
STYLE: 电报体
TRIGGER: 双击哪个 bat / 脚本干什么
SUMMARY: mebat 一键脚本说明与使用顺序
---
# mebat 说明

> 编码：全部 bat 为 **GBK(936) + CRLF**，含 `chcp 936`，禁转 UTF-8（转则中文乱码）。
> 路径：全部绝对路径，不依赖当前目录。

## 1 脚本清单
| 文件 | 作用 | 依赖 |
|---|---|---|
| `1_开模拟器并启动APP.bat` | 起 vm2 + 开窗口 + 验 root + 开 TalkBack + 装包启动 | MuMu、adb、APK 已构建 |
| `2_编译APK.bat` | 调 `gradlew.bat assembleDebug`（显式 JDK17） | JDK17、SDK |
| `3_热编译.bat` | 起 hotbuild watch，改源码自动编译装包 | hotbuild、vm2 在线 |
| `4_只装APK.bat` | 不清数据，`adb install -r` + 启动 | APK 已存在 |
| `5_环境自检.bat` | 跑 `env-check.ps1`，落 `05_工具索引\环境自检输出.txt` | 无（只读） |
| `open-cvgai-mumu.ps1` | 主流程脚本（起/连/验/装/启） | 参数见内注释 |
| `env-check.ps1` | 环境打印，只读，不装不改 | 无 |

## 2 使用顺序
1 首次：`2_编译APK.bat` → `1_开模拟器并启动APP.bat`。
2 日常：模拟器常开，改码后 `3_热编译.bat`。
3 只想看效果：`4_只装APK.bat`。
4 换机/怀疑环境：`5_环境自检.bat`。

## 3 关键参数
- `open-cvgai-mumu.ps1`：`-VmIndex 2`（默认）、`-Install`（重装）、`-Scrcpy`（投屏）。
- 包名 `com.cvgai.app`，Activity `com.cvgai.app/.MainActivity`。
- APK 路径 `code\converge-mvp\app\build\outputs\apk\debug\app-debug.apk`。

## 4 禁忌
1 禁改 bat 编码。
2 禁把 adb 口写死进 bat；脚本内部已动态读 + 回退扫描。
3 禁在中文路径放工程。
4 脚本只做本机操作，不联网、不改系统设置（除模拟器内 TalkBack/音量）。

## 5 实测
2026-12-02：`1` 一次通过（起 vm2 16448 / root uid=0 / TalkBack 绑定 / 装包启动）；`5` 输出全字段正常。
