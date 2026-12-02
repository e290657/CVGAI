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

## 5 动态状态
1 状态播报优先用 `liveRegion = LiveRegionMode.Polite`
2 同一事件禁同时 liveRegion + `announceForAccessibility`
3 流式回复只播报开始/结束/失败；正文由用户操作触发逐段读
4 重要错误用 `LiveRegionMode.Assertive`，且文案 ≤ 10 字

## 6 大字体与点击区
1 全部文字用 `MaterialTheme.typography` 的 sp；禁固定 px 字号
2 触控目标 ≥ 48dp；`minimumInteractiveComponentSize` 不得被覆盖
3 布局用 `FlowRow`/可滚动容器，禁固定高度裁字

## 7 自检清单（每个 Screen 提交前）
- [ ] 所有 IconButton 有 contentDescription
- [ ] 所有列表项整行可读
- [ ] 有 heading 语义的标题
- [ ] 弹窗焦点进入/退出正确
- [ ] 200% 字体不裁字
- [ ] 文案全在 strings.xml
