---
DOC_ID: COMPOSE_A11Y
VER: 1.0
UPDATED: 2026-12-02
STYLE: TGS
TRIGGER: 写 Composable / 审查语义 / 焦点
SUMMARY: Compose 语义与焦点硬规则
---
# Compose 语义规范

## 1 必带语义的控件
1 按钮=可见文字 或 `contentDescription`；二者皆无=不合格
2 图标按钮=`IconButton` + modifier.semantics{ contentDescription = 资源字符串 }
3 图片=有信息才给 contentDescription；纯装饰 `contentDescription = null`
4 可点击卡片=用 `Modifier.clickable(onClickLabel = "打开…")`，禁只用 pointerInput
5 开关/滑块=`stateDescription`（如"已开启"/"音量 60%"）
6 进度=`progressBarRangeInfo`；禁只画进度条

## 2 静态信息行（本项目的核心盲区解法）
列表项/属性行必须整行可读：
```
Row(
  Modifier
    .fillMaxWidth()
    .semantics(mergeDescendants = true) { }
    .focusable()
) { Text(name); Text(value); Text(status) }
```
- !禁把关键数值拆成多个不可聚焦的 Text
- !一行一条语义；禁把整页合并成一个节点（无法逐条读）

## 3 标题与分组
1 页面标题 + 分区标题用 `Modifier.semantics { heading() }`
2 分组用 `traversalIndex` 显式定序仅当自然顺序错乱时
3 `mergeDescendants` 只在"一条信息"范围内使用

## 4 焦点
1 进页：`FocusRequester` 请求标题或首项；用 `LaunchedEffect` 延迟一帧
2 弹窗：`Dialog` 自带陷阱；关闭后 `FocusRequester` 回来源控件
3 页面切换：进页落标题，返回落来源；禁落空
4 焦点可见：`focusable()` 组件必须有 focus indicator 或至少不遮挡
5 **禁用的按钮必须仍可聚焦**：`Button(enabled=false)` 会连带 `focusable=false`，读屏 tab 直接跳过，用户无法先聚焦再输入。改法：按钮恒 `enabled`，判空放到 `onClick` 内部；必要时显式 `.focusable(true)`
6 按钮要有 `contentDescription`：读屏读的是描述不是内部 Text；用 `Modifier.semantics { contentDescription = label }`，**禁加 `mergeDescendants = true`**（会把 clickable 语义合并掉，uiautomator/读屏看到 clickable=false）

## 5 输入与键盘
1 输入框回车要能触发动作：加 `keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send)` + `keyboardActions.onSend`
2 **禁对输入框用 `singleLine = true`**：Compose 会强制加 `IME_FLAG_NO_ENTER_ACTION`，软键盘回车键变成"换行"而不是执行 IME 动作，用户按回车没反应。要单行视觉改用 `singleLine = false` + `maxLines = 1`
3 物理键盘回车兜底：`Modifier.onKeyEvent` 判 `nativeKeyEvent.keyCode == KEYCODE_ENTER`，不依赖输入法是否派发 IME action
4 禁用状态别用在需要用户感知的动作上；改用点击后提示

## 6 动态状态
1 状态播报优先用 `liveRegion = LiveRegionMode.Polite`
2 同一事件禁同时 liveRegion + `announceForAccessibility`
3 流式回复只播报开始/结束/失败；正文由用户操作触发逐段读
4 重要错误用 `LiveRegionMode.Assertive`，且文案 ≤ 10 字

## 7 大字体与点击区
1 全部文字用 `MaterialTheme.typography` 的 sp；禁固定 px 字号
2 触控目标 ≥ 48dp；`minimumInteractiveComponentSize` 不得被覆盖
3 布局用 `FlowRow`/可滚动容器，禁固定高度裁字

## 8 自检清单（每个 Screen 提交前）
- [ ] 所有 IconButton 有 contentDescription
- [ ] 所有 ActionButton 有 contentDescription
- [ ] 禁用态按钮仍可聚焦（tab 能到达），且用 stateDescription 标注不可用
- [ ] 输入框回车可触发动作，且不是 singleLine=true
- [ ] 输入框 contentDescription 带上已输入内容（读屏优先读描述，用户要听到自己输了什么）
- [ ] 动作被拦截时有播报提示，不静默失败（如"请先输入消息"）
- [ ] 弹窗关闭后焦点回触发按钮
- [ ] 同一动作的多条触发路径共用一个入口函数，不靠副作用防重复
- [ ] 所有列表项整行可读
- [ ] 有 heading 语义的标题
- [ ] 弹窗焦点进入/退出正确
- [ ] 200% 字体不裁字
- [ ] 文案全在 strings.xml

## 9 读屏实测必查项（用户反馈过的坑）

1 回车能不能发送：软键盘回车是否被 IME 吞成换行；物理回车走 `onKeyEvent` 兜底
2 tab 能不能到达发送按钮：禁用态按钮会被跳过
3 输入了内容能不能读出来：contentDescription 是否盖掉了 text
4 点了没反应时有没有播报：静默失败会让读屏用户以为坏了
5 弹窗关掉后焦点去哪：不该从页首重新 Tab
6 一次操作会不会发两条：多路径触发要用统一入口，别靠清空副作用
