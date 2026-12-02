---
DOC_ID: CVGAI_BRIDGE_SECURITY_REVIEW
VER: 1.0
UPDATED: 2026-12-02
STYLE: 白话
TRIGGER: Bridge 安全复审 / 对照安全审查报告
SUMMARY: 复审 DeepLink/广播/白名单/signature 实现;推翻原报告无 P0 结论;含 P0/P1/P2 与行号
---

# Bridge 安全复审报告

版本：1.0  日期：2026-12-02  性质：只读静态复审

## 1 结论

原《安全审查报告》第 7 行“未发现高危（P0）问题”“Bridge 权限控制已落实”不成立，需修正。

本次发现 **P0 1 项、P1 3 项、P2 3 项**。核心问题：`callback` 完全由 Intent 参数提供，且与调用方真实身份（callingActivity / UID / 签名）不绑定；白名单只是字符串比较，可被任意外部应用用参数伪造绕过。结果广播按伪造的 `caller` 发送，白名单内置的测试包名可被任意安装的 APK 占用，形成结果泄露路径。

四项重点的短答：

| 重点 | 短答 |
|---|---|
| 外部提交能否绕过确认页 | 确认页本身不能编程绕过；但白名单可被参数伪造，未授权应用能诱导用户点“允许”触发执行 |
| 广播能否被任意应用伪造 | 正常安装顺序下不能（signature 权限有效）；存在权限抢占条件风险 P1 |
| 结果是否泄露给未授权包 | 存在条件性泄露：伪造 callback 为可占用测试包名即可接收结果广播 |
| 白名单与 signature 权限是否一致 | 不一致：前者按字符串包名，后者按签名；DeepLink 入口无签名保护 |

## 2 审查范围与方法

- 只读审查，未修改 `app/src` 下任何文件；本次仅新增本报告文件。
- 对照文档：`docs\安全审查报告.md`、`docs\开发者接入说明.md`。
- 路径简写：`core/bridge/X.kt` = `code\converge-mvp\app\src\main\java\com\cvgai\app\core\bridge\X.kt`；`feature/BridgeActivity.kt` = `...\feature\bridge\BridgeActivity.kt`；`Manifest` = `code\converge-mvp\app\src\main\AndroidManifest.xml`。
- 行号均为上述文件的实际行号。另核对了 build 产物 `merged_manifest`（debug/release）与源码 Manifest 一致。

## 3 四项重点逐条结论

### 3.1 外部提交能否绕过确认页

确认页逻辑本身完整：`feature/BridgeActivity.kt:78` 中 `confirmed` 初始为 false；只有 `Allow` 点击（:103-113）才置 true 并调用 `BridgeManager.submit`；`Deny`/`Close`/`Done`（:47、:94、:118-120、:132-134）均 `finish()`。不存在自动执行路径。

但身份校验被绕过：`feature/BridgeActivity.kt:59-62` 按“URI callback → Extra callback → callingActivity.packageName → 空串”的优先级取值，URI/Extra 明文参数**优先于**真实 callingActivity。`feature/BridgeActivity.kt:77` 仅做 `BridgeContract.isAllowed(params.caller)` 字符串匹配（`core/bridge/BridgeContract.kt:27`）。任意外部应用构造 `cvgai://bridge?callback=com.cvgai.app&topic=...` 即可通过校验。 ACTION_VIEW 启动时 `callingActivity` 通常为 null，故 URI/Extra 的 callback 实际是 caller 主要来源。确认页 `:88` 显示伪造包名，用户看到官方包名，点击“允许”后 `:106-111` 以伪造 caller 执行。

结论：确认页未被绕过，但白名单被绕过；未授权应用可诱导执行。见 P0-1。

### 3.2 广播能否被任意应用伪造

`Manifest:6-8` 定义 `com.cvgai.app.permission.BRIDGE`，`protectionLevel="signature"`；`Manifest:39-45` 的 `BridgeReceiver` 虽 `exported="true"`，但设了 `android:permission`。静态 receiver 的 `android:permission` 检查发送方权限，第三方未持有该权限，系统层即拒绝投递。

结论：正常安装顺序下，任意第三方应用**不能**伪造 `BRIDGE_SUBMIT` 广播。这一点原报告结论正确。

但有两个条件风险：权限抢占（P1-2）与同签名调用方仍可伪造 callback（P1-1）。测试未覆盖“未授权应用发广播被系统拒绝”场景（P2-1）。

### 3.3 结果是否泄露给未授权包

`core/bridge/BridgeManager.kt:49-59` 的结果广播只做 `.setPackage(caller)`（`:53`），无权限、无签名校验。`caller` 来自可伪造参数（见 3.1），且白名单 `core/bridge/BridgeContract.kt:21-25` 包含 `com.cvgai.app.test`、`com.cvgai.app.bridge.test` 两个测试包名。Android 允许安装任意包名的 APK；攻击者安装同名测试包后，伪造 `callback=com.cvgai.app.bridge.test` 即可让结果广播投递到自己的应用。

结果内容含摘要（`:42`、`:56`）和异常 `e.message`（`:45`、`:57`），可一并泄露。正常 caller 未被伪造时，`setPackage` 确实阻止任意包监听；泄露来自身份伪造，而非广播本身无目标限制。见 P0-1。

### 3.4 白名单与 signature 权限是否一致

不一致，且是两套互不互推的模型：

- 权限按签名：`Manifest:6-8` 的 signature 只保护广播入口（`Manifest:39-45`）。
- 白名单按包名字符串：`core/bridge/BridgeContract.kt:21-27`，无任何签名/UID 校验。
- DeepLink 入口 `BridgeActivity` 在 `Manifest:26-37` 仅 `exported="true"` + intent-filter（`VIEW`/`BROWSABLE`/`cvgai://bridge`），**没有** `android:permission`，只靠确认页和可伪造白名单。
- 文档自相矛盾：`docs\开发者接入说明.md:31` 称“调用方须与本应用同签名”，但 DeepLink 路径不要求签名；`:54` 白名单不含任何外部包，`:10` 示例 `callback=com.example.myapp` 却不在白名单内；`:55` 要求新接入方改白名单重构建，`:68` 又建议生产叠加签名校验。

结论：广播入口签名保护与 DeepLink 入口字符串白名单强度不同；白名单含可占用测试包，与签名模型冲突。见 P1-1、P1-3、P2-3。

## 4 分级清单

### P0（高危，需修复后再分发）

**P0-1 callback 身份未绑定导致白名单失效 + 结果泄露**

- 证据：`feature/BridgeActivity.kt:59-62`（callback 参数优先于 callingActivity）、`:77`（字符串白名单）、`:103-111`（用伪造 caller 提交）；`core/bridge/BridgeContract.kt:27`（纯字符串匹配）；`core/bridge/BridgeManager.kt:34-36`、`:52-58`（按 caller 校验并 setPackage 广播）；`Manifest:26-37`（DeepLink 无 permission）；`core/bridge/BridgeContract.kt:21-25`（白名单含可占用测试包）。
- 攻击链：任意应用发 `cvgai://bridge?topic=...&callback=com.cvgai.app.bridge.test`；安装同名包；确认页显示可信包名，用户点“允许”；结果广播投递到攻击者应用。
- 影响：未授权应用可触发任务执行；AI 摘要与异常信息泄露；原报告“权限控制已落实”结论失效。
- 修复方向：caller 必须从可信来源取——DeepLink 用 `callingActivity?.packageName`（必要时校验签名），URI 的 `callback` 只作接收声明且需与调用方一致；广播用 `Binder.getCallingUid()` 反查包名并校验签名；移除白名单中的测试包名，或改为按签名指纹授权。

### P1（中高危，正式分发前处理）

**P1-1 BridgeReceiver 不校验真实调用方身份**

- 证据：`core/bridge/BridgeReceiver.kt:16`（caller 完全来自 `EXTRA_CALLBACK`）、`:20`（直传 `BridgeManager.submit`）；`core/bridge/BridgeManager.kt:33-36`（仅字符串白名单）。无 UI 确认。
- 影响：任何能发该广播的同签名应用可伪造 callback 指向任意白名单包（含可占用测试包），无界面执行。签名门槛受 `app\build.gradle.kts:24`、`:26` 密码兜底明文影响而降低。
- 修复方向：从 `getCallingUid()` 取包名并验签；callback 不得覆盖真实调用方。

**P1-2 自定义权限抢占（permission squatting）**

- 证据：`Manifest:6-8`（仅 `<permission protectionLevel="signature">`，无唯一化保障）。
- 影响：若恶意应用先于本设备安装并声明同名 `com.cvgai.app.permission.BRIDGE` 为 `normal`，系统按先定义者生效，signature 保护失效，任意应用可发 `BRIDGE_SUBMIT`。正常安装顺序下不受影响。
- 修复方向：权限名加唯一随机前缀；或弃用自定义权限，改用显式 Intent + 调用方签名校验。

**P1-3 白名单模型与 signature 模型不一致**

- 证据：`core/bridge/BridgeContract.kt:21-27` 对 `Manifest:6-8`、`:26-37`；`docs\开发者接入说明.md:31` 对 `:50`、`:54-55`、`:68`。
- 影响：开发者按文档“同签名”理解接入，实际 DeepLink 只需字符串匹配；两条入口保护强度不同，审计口径混乱。
- 修复方向：统一为单一授权源（建议签名指纹 + 显式包名双向绑定），文档同步改写。

### P2（低危/改进项）

**P2-1 测试缺口**

- 证据：`app\src\androidTest\java\com\cvgai\app\BridgeTest.kt:23-71` 只测直接提交授权/拒绝与自身广播取结果；未测未授权应用广播被系统拒绝、callback 伪造、DeepLink 未点“允许”不执行。
- 影响：原报告 `docs\安全审查报告.md:24` 的“Bridge 授权/拒绝/广播取结果”不足以支撑第 7、17 行结论。
- 修复方向：补 3 类仪器测 + 权限抢占安装顺序测试。

**P2-2 requestId 未回传**

- 证据：`core/bridge/BridgeContract.kt:11` 定义、`feature/BridgeActivity.kt:63-65` 解析，但 `core/bridge/BridgeManager.kt:52-58` 未写入结果广播；`docs\开发者接入说明.md:16` 声称用于对应请求。
- 影响：调用方无法关联请求与结果。

**P2-3 文档示例与白名单冲突**

- 证据：`docs\开发者接入说明.md:10` 示例 `callback=com.example.myapp` 不在 `:54` 白名单；`:31` 称调用方须同签名与 `:55` 改白名单重构建并存。
- 影响：按示例接入会被拒绝，且误导安全认知。

## 5 与原《安全审查报告》对照

| 原报告位置 | 原表述 | 复审意见 |
|---|---|---|
| `:7` | 未发现 P0；Bridge 权限控制已落实 | 推翻。发现 P0-1，白名单可参数伪造 |
| `:17` | signature 保护广播；包名白名单二次校验；DeepLink 带确认页 | 部分成立。广播签名保护成立；白名单校验无效；确认页存在但授权失效 |
| `:24` | 仪器测 14 项，含 Bridge 授权/拒绝/广播取结果 | 覆盖不足，未测身份伪造与系统层广播拒绝 |
| `:30-33` | 明文 HTTP、自签名密钥两项中风险 | 仍成立；自签名密钥密码兜底（`build.gradle.kts:24,26`）放大 P1-1/P1-2 |
| `:38` | 未做渗透测试 | 本次静态复审即在该空白区发现 P0-1，建议正式分发前补动态验证 |

## 6 修复优先级建议

1 先修 P0-1：caller 绑定真实调用方身份；移除可占用测试包名；结果用 PendingIntent 或验签广播。
2 再修 P1-1/P1-3：广播入口同样绑定 UID/签名；统一白名单与权限模型；更新开发者文档。
3 处理 P1-2：权限名唯一化，或改无自定义权限方案。
4 补 P2-1 测试后再更新 `docs\安全审查报告.md` 结论；P2-2/P2-3 随版本修正。

## 7 未覆盖与责任声明

- 本次为静态复审；未动态发送伪造 DeepLink/广播验证，未做真机权限抢占实验。
- 已核对源码 Manifest 与 build 合并 Manifest 一致；未反编译 release APK 逐字节确认。
- 本报告不替代专业渗透测试。P0-1 建议修复后复测再分发。
- 按用户限定，本次仅新增本报告，未改 `docs\索引.md`、`00_总索引\总索引.md`、`00_总索引\变更记录.md`；如需归档登记，另行补录。

