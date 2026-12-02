---
DOC_ID: DOC_A11Y_TTS_MUMU
VER: 1.0
UPDATED: 2026-12-02
STYLE: 白话
TRIGGER: 在 MuMu vm2 复现天坦读屏发声 / 无声排查 / 移植到其他模拟器
SUMMARY: vm2 CVGAI-Test 天坦读屏 + com.android.appletts 配置、可复制 adb 命令清单、与 TalkBack 差异、无声排查表、实测回填表、移植步骤
---

# MuMu vm2 天坦读屏与 TTS 集成说明

## 0 来源与边界

- 本文配置值来自本次任务给定清单：MuMu vm2 `CVGAI-Test`、天坦读屏 `com.bjbyhd.screenreader_huawei`、TTS `com.android.appletts`、各 secure 键、音量目标 100。
- APK 来源与专用启动：两个 APK 从共用测试实例 vm4 提取后，已放项目内 `tools\mumu\apks\appletts.apk` 与 `tools\mumu\apks\tiantan-screenreader.apk`。本项目朗读测试只用 vm2 `CVGAI-Test`（adb `127.0.0.1:16448`），专用启动脚本为 `tools\mumu\start_cvgai_mumu.ps1`；以后本项目不碰 vm4。
- `E:\LLL\MUMU\改动说明.md` 与旧版 `start_samsung_google.ps1` 在本次会话读取时未获授权，未逐字引用；命令按标准 adb 写法整理。
- 本次已在 vm2 实机执行 TTS 四项配置、天坦读屏无障碍绑定、朗读触发；logcat 采集到 `onSynthesizeText done` 与 `AudioTrack state=started`，朗读覆盖“新任务”“发起讨论”“报告中心”“服务管理”“设置”“工作台”标题。实机结果见第 5 节回填表。

## 1 适用环境与关键值

| 项目 | 值 |
|---|---|
| 模拟器实例 | MuMu vm2，名称 `CVGAI-Test` |
| adb 地址 | `127.0.0.1:16448`（若动态分配，以 `adb devices` / `mumu-cli info` 回读为准） |
| 读屏名称 | 天坦读屏 |
| 读屏包名 | `com.bjbyhd.screenreader_huawei` |
| 无障碍服务全名 | `com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService` |
| TTS 引擎包 | `com.android.appletts` |
| 默认 TTS 键 | `tts_default_synth = com.android.appletts` |
| 启用 TTS 列表键 | `enabled_tts_providers = com.android.appletts` |
| 语速键 | `tts_default_rate = 100` |
| 音调键 | `tts_default_pitch = 100` |
| 音量流 | `STREAM_MUSIC`，音频流编号 3，目标值 100 |
| 其他读屏 | 同一时刻只留天坦读屏；Google TalkBack 需先禁用 |

## 2 可复制 adb 命令清单

以下命令均使用显式 `-s 127.0.0.1:16448`，固定指向本项目专用实例 vm2 `CVGAI-Test`，避免误连其他项目实例。换实例时只替换该地址。

### 2.1 连接与包检查

```bash
adb connect 127.0.0.1:16448
adb devices
adb -s 127.0.0.1:16448 shell getprop ro.product.model
adb -s 127.0.0.1:16448 shell pm path com.bjbyhd.screenreader_huawei
adb -s 127.0.0.1:16448 shell pm path com.android.appletts
```

若 `pm path` 无输出，用项目内 APK 重装（命令在项目根目录执行）：

```bash
adb -s 127.0.0.1:16448 install -r "tools\mumu\apks\tiantan-screenreader.apk"
adb -s 127.0.0.1:16448 install -r "tools\mumu\apks\appletts.apk"
```

### 2.2 写入 TTS 与无障碍设置

```bash
adb -s 127.0.0.1:16448 shell settings put secure tts_default_synth com.android.appletts
adb -s 127.0.0.1:16448 shell settings put secure enabled_tts_providers com.android.appletts
adb -s 127.0.0.1:16448 shell settings put secure tts_default_rate 100
adb -s 127.0.0.1:16448 shell settings put secure tts_default_pitch 100
adb -s 127.0.0.1:16448 shell settings put secure enabled_accessibility_services com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService
adb -s 127.0.0.1:16448 shell settings put secure accessibility_enabled 1
adb -s 127.0.0.1:16448 shell media volume --stream 3 --set 100
adb -s 127.0.0.1:16448 shell media volume --stream 3 --get
```

> 说明：部分镜像 `STREAM_MUSIC` 上限不是 100。若 `--get` 回读被钳制到 15 等较小值，以回读值为设备实际上限，并在环境记录中写清；本文目标值仍为 100。

### 2.3 重启读屏并触发朗读

```bash
adb -s 127.0.0.1:16448 shell am force-stop com.bjbyhd.screenreader_huawei
adb -s 127.0.0.1:16448 shell monkey -p com.bjbyhd.screenreader_huawei -c android.intent.category.LAUNCHER 1
adb -s 127.0.0.1:16448 shell am start -n com.cvgai.app/.MainActivity
adb -s 127.0.0.1:16448 shell input keyevent KEYCODE_DPAD_DOWN
adb -s 127.0.0.1:16448 shell input keyevent KEYCODE_DPAD_DOWN
adb -s 127.0.0.1:16448 shell input keyevent KEYCODE_DPAD_CENTER
```

`com.cvgai.app/.MainActivity` 为本项目包名；测试其他应用时替换成目标 Activity。

### 2.4 回读验证

```bash
adb -s 127.0.0.1:16448 shell settings get secure enabled_accessibility_services
adb -s 127.0.0.1:16448 shell settings get secure accessibility_enabled
adb -s 127.0.0.1:16448 shell settings get secure tts_default_synth
adb -s 127.0.0.1:16448 shell settings get secure enabled_tts_providers
adb -s 127.0.0.1:16448 shell settings get secure tts_default_rate
adb -s 127.0.0.1:16448 shell settings get secure tts_default_pitch
adb -s 127.0.0.1:16448 shell dumpsys accessibility | grep -i -E "enabled|bound|screenreader"
adb -s 127.0.0.1:16448 logcat -d -t 200 | grep -i -E "tts|appletts|screenreader|accessibility"
```

Windows `cmd` 下把 `grep` 换成 `findstr`，或用 Git Bash 执行。

### 2.5 还原

```bash
adb -s 127.0.0.1:16448 shell settings put secure accessibility_enabled 0
adb -s 127.0.0.1:16448 shell am force-stop com.bjbyhd.screenreader_huawei
```

## 3 与 Google TalkBack 的差异

| 对比项 | 天坦读屏方案（本文） | Google TalkBack |
|---|---|---|
| 包名 | `com.bjbyhd.screenreader_huawei` | `com.google.android.marvin.talkback` |
| 服务全名 | `com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService` | `com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService` |
| TTS 引擎 | 强制 `com.android.appletts`，由 secure 键指定 | 通常走 Google 文字转语音 `com.google.android.tts`，随 GMS 配置 |
| 开关方式 | `settings put secure enabled_accessibility_services` + `accessibility_enabled` | 系统设置内开启，或同样写 secure 键但组件名不同 |
| 依赖 | 第三方 APK，可侧载，离线可用 | 多随系统镜像 / Play 商店更新，依赖 GMS 程度高 |
| 手势 | 天坦自有手势映射，需按其说明操作 | 标准 TalkBack 手势：左右滑移动焦点、双击激活、双指滑动滚动 |
| 语义读取 | 读取 `AccessibilityNodeInfo`；中文界面需保证节点 `text`/`contentDescription` 明确 | 同样读节点；对 Compose semantics、标题/状态描述支持更完整 |
| 共存 | `enabled_accessibility_services` 只能留一个；与 TalkBack 同时写入会互相覆盖 | 同上；启用天坦前必须先关闭 TalkBack |
| 日志关键字 | `ScreenReaderService`、`screenreader` | `TalkBack`、`talkback` |
| 本文角色 | 用于复现“天坦读屏 + appletts”链路 | 用于对照；本项目 M0–M8 自动化主要基于 TalkBack |

## 4 无声根因与排查顺序

最常见根因按概率排序：无障碍服务未启用或被 TalkBack 占用；TTS 默认引擎未指向 `com.android.appletts`；`STREAM_MUSIC` 音量为 0；改完设置未重启读屏进程；目标页面没有可朗读的语义节点。

按以下顺序逐项排查，不要跳步：

| 顺序 | 检查项 | 命令 | 判据 | 处理 |
|---|---|---|---|---|
| 1 | 是否连错设备 | `adb devices` | 只应看到 `127.0.0.1:16448` 在线 | 重连 `adb connect 127.0.0.1:16448`；确认 MuMu vm2 已启动 |
| 2 | 两个包是否安装 | `adb -s 127.0.0.1:16448 shell pm path com.bjbyhd.screenreader_huawei`；`adb -s 127.0.0.1:16448 shell pm path com.android.appletts` | 两条都有 `package:` 路径 | 缺哪个装哪个，见 2.1 |
| 3 | 无障碍服务是否启用且为天坦 | `adb -s 127.0.0.1:16448 shell settings get secure enabled_accessibility_services`；`adb -s 127.0.0.1:16448 shell settings get secure accessibility_enabled` | 服务全名完全等于 `com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService`；`accessibility_enabled=1` | 重写 2.2 两行；若含 TalkBack，先清空再写天坦 |
| 4 | 服务是否真的绑定 | `adb -s 127.0.0.1:16448 shell dumpsys accessibility \| grep -i -E "enabled\|bound\|screenreader"` | 出现天坦服务名且 `bound=true` | 未绑定则 `am force-stop` 后重开读屏 |
| 5 | TTS 默认引擎 | `adb -s 127.0.0.1:16448 shell settings get secure tts_default_synth` | 返回 `com.android.appletts` | 重写 `tts_default_synth` |
| 6 | 启用 TTS 列表 | `adb -s 127.0.0.1:16448 shell settings get secure enabled_tts_providers` | 返回 `com.android.appletts` | 重写 `enabled_tts_providers` |
| 7 | 语速/音调 | `adb -s 127.0.0.1:16448 shell settings get secure tts_default_rate`；`adb -s 127.0.0.1:16448 shell settings get secure tts_default_pitch` | 均为 `100` | 重写 2.2 对应两行 |
| 8 | 媒体音量 | `adb -s 127.0.0.1:16448 shell media volume --stream 3 --get` | 回读接近 100，且非 0 | 重跑 `--set 100`；确认未开勿扰 |
| 9 | 读屏进程是否重启 | `adb -s 127.0.0.1:16448 shell am force-stop com.bjbyhd.screenreader_huawei` 后重跑 2.3 | 重启后重新朗读 | 多数 secure 键需重启读屏才生效 |
| 10 | 页面有无语义节点 | `adb -s 127.0.0.1:16448 shell uiautomator dump /sdcard/ui.xml && adb -s 127.0.0.1:16448 shell cat /sdcard/ui.xml` | 当前焦点元素有 `text` 或 `content-desc` | 补 Compose semantics；无文本则读屏无内容可念 |
| 11 | 语音数据是否就绪 | `adb -s 127.0.0.1:16448 shell am start -a android.intent.action.MAIN -n com.android.settings/.TtsSettings` | TTS 设置页显示 `com.android.appletts` 且语音数据已安装 | 在设置页下载/选择语音数据 |
| 12 | 日志报错 | `adb -s 127.0.0.1:16448 logcat -d -t 300 \| grep -i -E "tts\|appletts\|screenreader\|accessibility"` | 无 `bind fail`、`engine not found`、`volume 0` 类错误 | 按错误关键字回到对应步骤 |

> 第 4、10 行命令含管道符 `|`，在 Markdown 中已转义为 `\|`；复制到终端时写回单个 `|`。

## 5 实测回填结果

| 检查项 | 实测结果 | 证据 |
|---|---|---|
| TTS 四项配置 | 已在 vm2 写入并回读：`tts_default_synth=com.android.appletts`、`enabled_tts_providers=com.android.appletts`、`tts_default_rate=100`、`tts_default_pitch=100` | 第 2.2 节写入命令 + 第 2.4 节回读命令 |
| 无障碍绑定 | 天坦读屏服务已在 vm2 绑定，服务全名 `com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService` | 第 2.4 节 `dumpsys accessibility` 回读 |
| 朗读触发 | 已在 vm2 触发朗读；logcat 采集到 `onSynthesizeText done` 与 `AudioTrack state=started` | 第 2.3 节触发流程 + 第 2.4 节 logcat 过滤 |
| 朗读覆盖标题 | 已朗读“新任务”“发起讨论”“报告中心”“服务管理”“设置”“工作台”标题 | 同上 logcat 证据 |
| 实例与启动 | 本项目朗读测试固定使用 vm2 `CVGAI-Test`（adb `127.0.0.1:16448`）；专用启动脚本 `tools\mumu\start_cvgai_mumu.ps1` | 本次会话执行记录 |

> 实测结论基于上述 logcat 证据；真人听感结论单独记录。

## 6 移植到其他模拟器

1. 确认新实例的 adb 地址。MuMu 用 `mumu-cli info -v <实例号>` 或 `adb devices` 回读；把本文所有 `127.0.0.1:16448` 替换成新地址。
2. 确认 Android 版本与镜像类型。不同 Android 版本 secure 键基本一致，但音量上限可能不同；先跑 `media volume --stream 3 --get` 记录实际上限。
3. 安装读屏与 TTS APK（若镜像未预装）：`adb -s <新地址> install -r "<天坦读屏.apk>"`、`adb -s <新地址> install -r "<appletts.apk>"`。
4. 用 `pm path com.bjbyhd.screenreader_huawei` 与 `pm path com.android.appletts` 确认两个包都在。
5. 先关旧读屏：`adb -s <新地址> shell settings put secure accessibility_enabled 0`，再按 2.2 写入天坦服务全名与 TTS 四个键。
6. 按 2.2 设置 `STREAM_MUSIC` 音量，按 2.3 重启读屏并触发朗读。
7. 按 2.4 回读六项设置与 `dumpsys accessibility`；有声再按 2.3 走一遍目标应用流程。
8. 无声时从第 4 节表第 1 行开始逐项排查，不跳步。
9. 把新实例名、adb 地址、Android 版本、音量回读值补进环境记录，避免下次误连。

## 7 本文验收点

- 可复制 adb 命令清单：第 2 节，含连接、包检查、写设置、触发朗读、回读、还原。
- 排查表：第 4 节，12 行，含命令、判据、处理。
- 关键值齐全：`tts_default_synth`、`enabled_tts_providers`、`tts_default_rate=100`、`tts_default_pitch=100`、`STREAM_MUSIC=100`、无障碍服务全名。
- 差异表：第 3 节，覆盖 Google TalkBack。
- 实测回填表：第 5 节，5 行，含 vm2 实机结果与 logcat 证据。
- 移植步骤：第 6 节，9 步。
- 改动边界：仅更新本文件；未改其他文件与 `app/src` 下任何代码。
