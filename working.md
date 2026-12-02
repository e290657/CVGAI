# 工作交接 · CVGAI（Converge AI）

> 本文件 = **本项目开工/交接唯一入口**。新会话先读本页，再按需跳项目内文档。
> 最后更新：2026-12-02　阶段：**M0–M8 全部完成 + 主对话真实后端链路补齐**。公开仓库与正式签名已落；NO2 真机 12 页面 PASS、腾讯真实回复 `OK`；流式结束误报“网络不可用”已修复并复验；设置页新增可点开的 VPN 分流帮助。

## 0 一句话现状

CVGAI（开源多 AI 协作 Android 平台）M0–M8 全部开发完成并通过自动回归：**九页 UI、双语、主题字号、无障碍组件、本地持久化（Room+DataStore+Keystore）、真实 Provider 调用、多模型讨论与独立报告、外部 Bridge 接入、签名 release APK**。用户已真人听测通过无障碍与朗读、输入框回车发送。

2026-12-02 晚补齐**主对话真实后端链路**（原主对话走 mock 假数据）：有 Key 走真实 SSE 流式 + 多轮上下文 + 回复落库；无 Key 回退 mock 并标注测试数据；取消真断连；错误归一不泄 Key。新增 `RealChatFlowTest` 7 项。回归全绿：仪器测 30/30、九页巡检 PASS、语义快照 9 页 PASS、发声 PASS；release APK 已重建（10.3MB，v2 签名有效）。

需求原文 `E:\YOUXI\CVGAI\1.MD`（禁改）。

**本轮已修复并复验**：流式已收到正文后，收尾阶段的空帧、非标准帧或断流不再把成功判为失败（`OpenAiCompatibleAdapter` 跳过空/坏帧并吞掉“已有正文”的尾错；`AppState` 以已收内容优先显示“回复完成”）。NO2 复验：出现“回复完成”，全程无“网络不可用”。VPN 分流说明已进设置页，仅帮助文本，不接管代理。

## 1 开工五条命令

1 编译：`E:\youxi\CVGAI\mebat\2_编译APK.bat`（release 用 `gradlew.bat :app:assembleRelease`）
2 起模拟器+装包+开读屏：`E:\youxi\CVGAI\mebat\1_开模拟器并启动APP.bat`
3 只装 APK：`E:\youXI\CVGAI\mebat\4_只装APK.bat`
4 热编译：`E:\youXI\CVGAI\mebat\3_热编译.bat`
5 环境自检：`E:\youXI\CVGAI\mebat\5_环境自检.bat`

**构建必用 JDK17**：所有 gradle 命令前设 `JAVA_HOME=E:\androidsdk\jdk-17.0.20.1+1`。系统默认 java 指向 jadx 的精简 JRE，缺 `java.management` 模块，会报 daemon disappeared。

## 2 环境三件套（禁改路径）

| 件 | 值 |
|---|---|
| JDK | `E:\androidsdk\jdk-17.0.20.1+1` |
| SDK | `E:\androidsdk`（compileSdk 36 / build-tools 36.0.0） |
| 工程 | `E:\youxi\CVGAI\code\converge-mvp`（**必须 ASCII 路径**，AGP 硬限制） |

版本：AGP 8.13.1 + Kotlin 2.2.20 + Compose BOM 2026.06.01 + Gradle 8.13。
禁升 BOM 2026.09.00+（要求 compileSdk 37）。详见 `02_架构设计\02_技术栈与版本.md`。

## 3 模拟器与读屏（关键）

- **只用自己的 vm2**（`CVGAI-Test`），adb 端口动态读，当前 `127.0.0.1:16448`。
- **禁动 vm0 / vm3 / vm4**。vm4 是 KUL/YYDS 共用听测实例，只读参考配置，不占用、不装本项目 APK（2026-12-02 教训）。
- 必须图形窗口启动：headless 无音频，发声验证不了。
- **读屏用天坦读屏**，服务全名必须带 `_huawei` 后缀，写错绑定失败：
  `com.bjbyhd.screenreader_huawei/com.bjbyhd.screenreader_huawei.ScreenReaderService`
- **TTS 引擎 `com.android.appletts`**。四项 secure 设置 + `STREAM_MUSIC` 音量 100，少一项就"绑定但不发声"。
- APK 已放项目内 `tools\mumu\apks\`（appletts.apk、tiantan-screenreader.apk），项目自包含。
- 专用脚本：`tools\mumu\start_cvgai_mumu.ps1`（动态读端口 + 幂等配置读屏与 TTS + 可选装 App）。
- **实例重启坑**：`mumu-cli control --vmindex 2 restart` 会触发 `VERR_NEED_NO_ADMIN_ERROR`（VBox 驱动权限），实例起不来。改用 `shutdown` 再 `launch`，可正常恢复。重启后读屏会自启并自动绑定。

## 4 文档入口与读序

`README.md`（门面）→ `AGENTS.md`（AI 必读序）→ `00_总索引\总索引.md`（三层索引）→ `00_总索引\协同工作.md`（派工规程）。

| 查什么 | 去哪 |
|---|---|
| 当前状态与待办 | `03_开发计划\03_当前任务清单.md` |
| 阶段计划 M0–M8 | `03_开发计划\01_M0-M8阶段计划.md` |
| 规范（代码/文档/无障碍/Compose语义/密钥） | `04_规范\` |
| 缺工具与外派规格 G1–G6 | `05_工具索引\06_外部工具缺口与代办.md` |
| 架构设计（含 M4 数据层设计） | `02_架构设计\` |
| 代码审查报告 | `06_代码库\` |
| 发布文档（安装/TalkBack/开发者接入/许可/安全） | `docs\` |
| 用户可读说明 | `使用说明.md` |
| 本机工具总索引 | `E:\B\README.MD` |
| 密码/Key | `E:\UZML\WYZV.MD`（只记路径，禁进 Git） |

## 5 目录与文档规矩

1 项目除 `使用说明.md` 外，文档一律**电报体**：短句、动词开头、去虚词、事实优先、禁抒情。
2 必须有 `mebat`（人手动执行脚本）与本 `working.md`（交接）。
3 目录编号前缀 `00_总索引`…`07_风险预案`，每目录一份 `索引.md`。
4 源码与文档分离：文档可中文目录，**源码工程必须纯 ASCII**。
5 禁伪造构建成功；未实测禁写"通过"；密钥只记路径。
6 新增文档要进 `00_总索引\总索引.md` + 对应目录 `索引.md` + `00_总索引\变更记录.md`。

## 6 自动测试怎么跑（主控必须自测，不麻烦风影）

| 项 | 命令 |
|---|---|
| JVM 单测 | `gradlew.bat :app:testDebugUnitTest` |
| 仪器测（30 项）推荐 | `E:\py\python.exe tools\a11y\run_instrumented.py --serial 127.0.0.1:16448`（自动停/恢复读屏，避"Process crashed"误报） |
| 仪器测（原始命令） | `adb -s 127.0.0.1:16448 shell am instrument -w com.cvgai.app.test/androidx.test.runner.AndroidJUnitRunner`（读屏前台时易假崩） |
| 九页无障碍巡检 | `E:\py\python.exe tools\a11y\walk.py --serial 127.0.0.1:16448` |
| 语义快照 diff | `E:\py\python.exe tools\a11y\snapshot.py --check --serial 127.0.0.1:16448` |
| 真实发声验证 | `E:\py\python.exe tools\talkback\verify_voice.py --serial 127.0.0.1:16448` |
| 本地 mock Provider | `E:\py\python.exe tools\mockprovider\server.py --port 18991`（模拟器内用 `10.0.2.2:18991`） |

基线：`tools\a11y\baseline\*.json`，功能变更后用 `snapshot.py --serial ...`（不带 `--check`）更新，再 `--check` 复查。

**已知脚本坑**：
- `uiautomator dump` 在读屏运行时经常返回空。调试时先 `adb shell am force-stop com.bjbyhd.screenreader_huawei`，测完用 `settings put secure enabled_accessibility_services <服务全名>` + `accessibility_enabled 1` 恢复。
- `snapshot.py` / `walk.py` 的 `tap_text` 已加滚动查找，但连续跑仍可能偶发"未找到"，单独重跑即可。
- `snapshot.py` 里的 `adb shell cat /sdcard/w.xml` 必须整体加引号，否则 Git Bash 会把路径转成本地路径而报错。
- **读屏抢语义树**：天坦读屏前台时跑仪器测，会与 Compose 抢语义树焦点，am instrument 报"Process crashed"或"signal 9 Killed"（测试本身 30/30 全过）。用 `tools\a11y\run_instrumented.py` 跑，它自动停读屏→测→恢复。分类单跑也会因读屏状态不同而偶发假崩。

## 7 待拍板三件事（均已处理）

1 **GitHub 公开仓库**：✅ 已创建并推送 → `https://github.com/e290657/CVGAI`（public，Apache-2.0）。推送前已清库：无 jks/apk/密钥入库，`build.gradle.kts` 硬编码口令已移除。
2 **真机回归**：已在 NO2（荣耀 30S / Android 10 / `QKX4C20416003830`）跑两轮。新签名 release 安装成功；12 页面状态全部 PASS（0 缺标签、0 小触控目标）；腾讯 `/models` 真机成功，发送 `Reply only: OK` 收到 AI `OK`。首轮发现的“结束后误报网络不可用”已修复，第二轮复验为“回复完成”且无网络错误。原 `walk.py` 在大字体真机上需持续同向滚动与零尺寸节点过滤；本轮仅临时运行器适配，未改巡检脚本。
3 **正式签名密钥**：✅ 已处理。重建 `code\converge-mvp\app\cvgai-release.jks`（RSA 2048、有效期 10000 天、别名 `cvgai`，SHA-256 `0B:AA:AE:ED:76:2B:A5:88:89:D7:AF:49:E6:C4:A6:BA:97:D9:E3:DB:CF:2E:89:D3:B6:F2:69:E0:66:74:B8:B7`）；口令 32 位随机，存根目录 `keystore.properties`（已 `.gitignore`，禁入库）并登记 `E:\UZML\WYZV.MD`；`build.gradle.kts` 改为读 properties / 环境变量 `CVGAI_STORE_*` / `CVGAI_KEY_*`，无硬编码回退。release APK 已用新密钥重签，apksigner 验证 v2 通过（9.9 MB）。明文 HTTP 收紧仍留待后续（仅本地 mock 用，见安全审查中风险）。

## 8 仍未覆盖

- NO2 已跑两轮（含修复复验）；其余真机未跑。
- Accessibility Scanner APK 本机无（G1）。
- 模拟器有 TTS，真机若缺 TTS 引擎同样"绑定不发声"，需按 `docs\TalkBack使用说明.md` 排查。
- 输入框在真机软键盘（尤其中文输入法）下的回车行为待真机验证——模拟器实测已通过。

## 9 无障碍铁律（踩过的坑，详见 `04_规范\05_Compose语义规范.md` 第 4/5/8/9 节）

1 输入框**禁 `singleLine = true`**：Compose 强制加 `IME_FLAG_NO_ENTER_ACTION`，软键盘回车变成"换行"而不是发送。用 `singleLine=false` + `maxLines=1`。
2 物理键盘回车兜底：`Modifier.onKeyEvent` 判 `nativeKeyEvent.keyCode == KEYCODE_ENTER`，不依赖输入法派发。
3 按钮**禁 `enabled=false`**：会连带 `focusable=false`，读屏 tab 直接跳过。恒 enabled，判空挪进 `onClick`，并播报原因。
4 按钮要有 `contentDescription`，且**禁加 `mergeDescendants = true`**（会把 clickable 语义合并掉）。
5 输入框 `contentDescription` 要带上已输入内容，否则用户听不到自己输了什么。
6 弹窗关闭后焦点回触发按钮。
7 多路径触发同一动作要抽统一入口函数，别靠"清空副作用"防双发。
8 全部按钮文字用 `strings.xml`，禁硬编码。

## 10 多 AI 协同（团队工作方式）

规程见 `00_总索引\协同工作.md`（源 `E:\LLL\LOOKME\使用文档.md`）与 `e:\lll\work\agent orchestration.md`。

- 派工队列：`E:\py\python.exe E:\uzml\自动化队列\queue.py add --worker qoder|codex|opencode --title "任务名" --prompt "干啥" --cwd E:\YOUXI\CVGAI`
- 跑：`queue.py run --id 编号 --timeout 600`；列表 `queue.py list`；重试 `queue.py retry --id 编号`
- 分工：WorkBuddy 主控 / Qoder 后端架构重构 / Codex 算法与代码审查 / OpenCode 测试脚本与批量小任务。
- 铁律：**同一文件同一时间只允许一个执行者**；派工必写清允许改的路径与验收命令。
- OpenCode 正在跑时不停止不 kill，只加新任务。

## 11 交接记录

| 日期 | 动作 | 结果 |
|---|---|---|
| 2026-12-02 | M0–M8 全部完成，团队三路派工产出落地 | 见 `00_总索引\变更记录.md` |
| 2026-12-02 | 引入专用 MuMu 实例与天坦读屏+TTS，真实发声落地 | vm2 发声验证 PASS |
| 2026-12-02 | 用户听测反馈"回车变换行、tab 切不到发送按钮"，定位两个 Compose 根因并修复 | 端到端实测：回车发送恰好 1 条、空输入播报提示、弹窗焦点回退 |
| 2026-12-02 | Codex 专项复审输入框无障碍（P1 3 项已全部落实） | 报告 `06_代码库\复审-输入框无障碍-20261202.md` |
| 2026-12-02 | 用户复测通过 | 输入框回车与发送按钮均可用 |
| 2026-12-02 晚 | 三路派工补主对话真实后端：Qoder 改主链路、OpenCode 强化 mock server、Codex/OpenCode 复审补测 | 队列 45/46 done，47 failed 但产品修复落地，48 cancelled |
| 2026-12-02 晚 | 主对话从 `sendMockMessage` 假数据改真实 Provider：有 Key 走 SSE 流式、多轮上下文、回复落库；无 Key 回退 mock 标注 | `AppState.kt`/`WorkspaceScreen.kt`/双语文案 |
| 2026-12-02 晚 | Codex 审计发现并修 3 真缺陷：mock 种子泄漏进真实上下文、取消不真断连、错误归一泄 Key 风险 | `AppState` 过滤 `sample` + `MockData` 标记 + `Adapter` 断连表 + 错误归一 |
| 2026-12-02 晚 | 新增 `RealChatFlowTest` 7 项 + `tools\a11y\run_instrumented.py`（停读屏跑测避假崩） | 7/7 PASS |
| 2026-12-02 晚 | 全量回归：仪器测 30/30、九页巡检 11 页 PASS、语义快照 9 页 PASS、发声 PASS；release APK 重建 | BUILD SUCCESSFUL，v2 签名有效 |
| 2026-12-02 晚 | 本轮全部改动本地提交 | `b699a0f`，13 文件，工作区干净；GitHub 未推（待风影点头） |
| 2026-12-02 晚 | 风影拍板三件事落地：创建并推送 GitHub 公开仓库、重建正式签名密钥并移除源码硬编码口令、真机回归按决定跳过 | 公开仓库 https://github.com/e290657/CVGAI；release APK 用新密钥 v2 签名 apksigner 验证通过（9.9 MB） |
| 2026-12-02 深夜 | NO2 真机 + 小额 API 测试 | 12 页面状态 PASS；腾讯真机 `/models` 成功、真实回复 `OK`；AMD 4 token HTTP 200，成本 `$0.00000224`；发现流式结束误报“网络不可用” |
| 2026-12-02 深夜 | 修复流式结束误报 + 设置页 VPN 分流帮助 | `OpenAiCompatibleAdapter` 跳过空/坏 SSE 帧、已有正文不判失败；`AppState` 成功优先；NO2 复验“回复完成”无网络错误；构建与 JVM 单测通过 |
