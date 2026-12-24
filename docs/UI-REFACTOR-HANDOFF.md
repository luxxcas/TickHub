# TickHub UI 重构交接说明

> 当前状态：`1.2.0-beta17 / versionCode 1020017`，已用与线上一致的正式签名构建并安装在真机验证。未发布正式版。

> 每次改动后按 `docs/tickhub-ui-verification.md`（工作区）逐项完成规范比对与真机验收。

## 0. 信息架构（beta10 重构）

一级导航为 **仓库 / 任务 / 记录 / 设置**：

- 首页即「仓库与工作流」，不再保留概览页。
- 设置页只有「后台运行」「其他设置」「关于项目」三个分区；节假日、调试日志、恢复机制并入其他设置；「精确闹钟」在「自启动设置」之上；语言用 `GlassDropdownPreference` 下拉浮窗；「给作者打Call」用 `bottomAction` 展示 NotiLab 风格文案。

## 0.1 Miuix 玻璃规范（beta10 修正）

- **玻璃是 chrome 材质**：只用于顶栏、底栏、对话框、浮层、按钮。页面内容卡片用官方 `Card`（`surfaceContainer`），不再自造玻璃面板。
- **背景不加大片色块**：记录层为不透明官方色板角色（`pageSurface()`：浅色 `surfaceContainerHigh` #F0F0F0 与卡片 `surfaceContainer` #FFFFFF 拉开灰白对比，深色 `surface` #000000 与卡片 #242424），玻璃组件采样真实页面内容而非人为绘制的光晕。
- **backdrop 记录整页**：`layerBackdrop` 放在承载页面内容的全屏 Box 上，页面在自身 LazyColumn 内应用 `contentPadding`；玻璃栏在 Scaffold 中、位于记录区之外，不采样自身。滚动时顶栏 `progressiveBlur` 背景带渐显，底栏玻璃折射其后的卡片。
- **渐进透明**：`GlassTopAppBar` 用 `expandable + progressiveBlur + scrollBehavior`，由各页 `nestedScroll` 驱动折叠与背景带。
- **图标空心线性**：Miuix Symbol 是空心与实心混合的符号集，必须逐个挑选空心无填充字形。当前导航用 `Folder / Notes / Waiting / Settings`，主题切换用 `Background`；字重保持默认 Regular。
- **多选态**：移除所有左滑删除，统一右上角选择按钮进入；`SelectableCard` 勾选框在卡片右侧，卡片只缩短右侧、不缩放，标题单行省略，开关与蓝字入口保留并随缩短左移；官方 `Checkbox` 保持 26.dp（不要缩放），顶栏圆钮保留 3.dp 间距。
- **数字轮盘**：`HapticNumberPicker`（移植自 NotiLab，基于官方 NumberPicker 视觉与手势结构，按原始手势位移逐格触发 TEXT_HANDLE_MOVE 触感，惯性/拖动偏移限制在合法区间，避免快速滑动出现空白或数字飞出）；`title1` SemiBold 加粗。新建规则起始日期年份范围 `今年..今年+4`（5 年），查看/编辑已建规则时年份范围扩展包含原设置年份，显示不受影响。
- **复选框尺寸（自主设计）**：官方 `Checkbox` 为 26.dp 圆形，项目统一 `graphicsLayer(scale = 20f / 26f)` 缩至 20.dp，与 Miuix `Switch` 内 20.dp 白色圆点完全一致；一级页选择态与二级页 `BasicComponent + AppCheckbox` 保持一致。
- **页面底色 #F3F3F3（自主设计）**：取色器从原版 HyperOS 设置页截图提取：页面底 #F3F3F3、卡片 #FFFFFF、分区标题 #909CAC、蓝色 #4980F7、OFF 开关 #E5E5E5。将 Miuix `surface` 角色与页面底色统一为 `HyperOsLightPageSurface`，使渐进模糊带、scrim、backdrop、页面底色完全同色连续；卡片 `surfaceContainer` 仍为 #FFFFFF；深色沿用 Miuix 默认。
- **主题切换**：移除顶栏图标与 MD3 元素，改在「其他设置」语言上方以 `GlassDropdownPreference`「主题」展开「跟随系统 / 浅色 / 深色」三选项；模式值 2=跟随系统、0=浅色、1=深色。
- **圆角点击反馈（规范修正）**：`TickHubCard` 与 `SelectableCard` 在点击层应用 `Modifier.clip(RoundedCornerShape(16.dp))`，与 `CardDefaults.CornerRadius` 一致，消除默认矩形涟漪在圆角处露出的灰色方角。
- **开关行交互（规范修正）**：不使用 `SwitchPreference`（整行点击会拨动开关），改用 `BasicComponent + AppSwitch` 仅开关本身触发；「启用 / 纳管」标签放开关左侧、`body2` 字号、`align(CenterVertically)` 与开关重心水平对齐。
- **页面灰白配色（自主设计，取自原版 HyperOS 截图）**：浅色页面底 `#F3F3F3`、卡片 `#FFFFFF`、分区标题 `#909CAC`、蓝色 `#4980F7`、OFF 开关 `#E5E5E5`；仅覆盖页面底色，其余沿用 Miuix 官方色板。深色沿用 `surface #000000` / Card `#242424`。
- **主题切换图标**：借用 MD3 `brightness_medium`（见上）。
- **检查更新**：仅提供正式版（`prerelease == true` 过滤），测试版不推送给用户。
- **节假日开关反馈与数据源**：点击即刻 Toast「正在拉取节假日数据…」，专用 6s/8s 超时客户端 + 当年/次年并行请求；数据源优先 `fastly.jsdelivr.net/gh/NateScarlet/holiday-cn@master/{year}.json`，回退 `raw.githubusercontent.com` 与 `gh.geekertao.top`；反馈一次性消费（`consumeHolidayFeedback()`），切换标签不会重播旧提示。
- **分区小标题（沿用 NotiLab 自主设计标准）**：页面不设水平 padding，卡片各自 `12.dp` 水平边距，卡片内文字在 `28.dp`；`SectionTitle` 用 Miuix `SmallTitle` 字号/颜色，`insideMargin = PaddingValues(start = 28.dp, top = 20.dp, end = 28.dp, bottom = 8.dp)`，与卡片内文字左对齐、标题到卡片间距 8.dp、功能区之间由 top 20.dp 拉开。规则页仓库名小标题同样使用该标准。
- **下拉刷新**：`PullToRefresh(contentPadding = contentPadding, topAppBarScrollBehavior = scrollBehavior, refreshTexts = ...)`，指示器落在顶栏与内容之间；文案「下拉刷新工作流」。
- **检查更新**：`/releases/latest` 会忽略预发布并停在旧稳定版，必须用 `/releases?per_page=30` 选最高版本并带 prerelease 比较。

## 1. 项目是什么

TickHub 是一个 Android 13+ 的 GitHub Actions 定时调度器。核心功能：

- GitHub Device Flow 登录，保存 token。
- 扫描仓库与工作流，选择需要纳管的工作流。
- 创建规则：每天 / 每周 / 法定工作日 / 法定节假日 / 每隔 N 天 / 单次，支持多个触发时间、起止日期和漂移分钟。
- 到点通过 GitHub Actions `workflow_dispatch` 触发工作流，记录计划时间、实际时间、状态、耗时和错误信息。
- 支持补跑、网络等待、执行结果通知、日志查看/导出、主题/语言切换。
- 中国法定节假日日历，按年刷新并缓存。

业务代码（ViewModel / Repository / scheduler / data / domain / network）必须保留；新的任务可以重写 UI，但不要改掉调度语义。

## 2. 当前架构分层

```
app/src/main/java/com/luxxcas/tickhub
├── MainActivity.kt             单 Activity 宿主：NavDisplay + 单一 Scaffold + 玻璃顶/底栏 + backdrop 兄弟层
├── ui/NavRoutes.kt             NavKey 路由定义
├── ui/GlassBackdrop.kt         共享 LayerBackdrop 记录层（玻璃仅用于 chrome）
├── ui/{Repos,Rules,History,Settings}Screen.kt
│                               每页一个 PageController：UI 状态 + 顶栏 actions + 内容 composable
├── ui/RuleEditScreen.kt        规则编辑子页（NavDisplay push）
├── ui/LogScreen.kt             调试日志子页
├── ui/MiuixWidgets.kt          薄适配层：震动、玻璃对话框、共享按钮样式
├── ui/theme/Theme.kt           Miuix 官方配色/排版 + 全局震动路由
├── scheduler/                  DispatchEngine / AlarmScheduler / Worker / 启动维护
├── repository/                 规则、仓库、历史、节假日持久化
└── domain/                     规则展开、节假日判断、纯函数
```

设计原则：

1. **壳层只路由**：`MainScreen` 不持有各页面的 UI 状态；状态与动作在各自的 `PageController`。
2. **backdrop 只记录不透明兄弟层**：玻璃顶栏、底栏、卡片、弹窗都在记录区之外，避免自采样。
3. **玻璃只用于 chrome**：顶栏/底栏/弹层/按钮用官方玻璃组件；内容卡片用官方 `Card`。
4. **Miuix 官方资源**：图标必须用 `MiuixIcons.Symbol.*`；排版用 `MiuixTheme.textStyles`；颜色用 `MiuixTheme.colorScheme`。
5. **业务与 UI 分离**：调度、持久化、网络层不依赖 Compose UI。

## 3. 关键功能代码入口

| 功能 | 入口 |
| --- | --- |
| 登录 | `ui/LoginScreen.kt`, `ui/AuthViewModel.kt`, `network/GitHubApi.kt` |
| 仓库扫描/纳管 | `ui/ReposScreen.kt`, `ui/RepoViewModel.kt`, `repository/AppRepository.kt` |
| 规则编辑 | `ui/RuleEditScreen.kt`, `domain/RuleEngine.kt` |
| 规则列表/触发 | `ui/RulesScreen.kt`, `scheduler/DispatchEngine.kt` |
| 下次时间计算 | `scheduler/DispatchPolicy.kt`, `domain/RuleEngine.kt` |
| 闹钟注册/自愈 | `scheduler/AlarmScheduler.kt`, `scheduler/StartupMaintenance.kt` |
| 补跑上限 | `DispatchEngine.rescheduleFromNow` / `needsStuckReschedule` |
| 节假日 | `repository/HolidayCalendar.kt`, `domain/HolidayRules.kt` |
| 历史记录 | `ui/HistoryScreen.kt`, `repository/DispatchSnapshot.kt` |
| 日志 | `ui/LogScreen.kt`, `util/AppLogger.kt` |

特别注意：`DispatchPolicy.kt` 中曾有“补跑链达到上限后 `nextFireAt` 停在过去，后续永不触发”的 bug，已通过 `rescheduleFromNow / needsStuckReschedule` 修复并有单测。重写 UI 时不要破坏这条链路。

## 4. 当前 UI 规范（Miuix 0.9.5-rc06）

- 顶栏：`GlassTopAppBar`，`expandable = true`，`progressiveBlur = true`，共享 backdrop。
- 底栏：`GlassNavigationBar`，`Modifier.padding(horizontal = 24.dp)`，rc06 自己处理底部 safe area。
- 内容卡片：官方 `Card`（`surfaceContainer`），不使用玻璃材质。
- 行结构：`BasicComponent` / `ArrowPreference` / `SwitchPreference` / `CheckboxPreference`。
- 分区标题：`SmallTitle`，`insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp)`，与 BasicComponent 行左边缘对齐。
- 弹窗：`GlassDialog + GlassDialogButton`，由 `show` 驱动保留退场动画。
- 选择态：顶栏 `MultiSelect` 官方图标进入；进入后 `SelectAll / Delete / Close1`；不使用右滑进入选择态。
- 图标：`MiuixIcons.Symbol.*`；不要再用 `R.drawable` 或文字符号。
- 排版：`defaultTextStyles()`，不做局部或全局缩放。

## 5. 构建与验证

本机可用构建环境（当时验证通过）：

- JDK 21：`D:/VibeCoding/Vibe-WB/.local/jdk21/jdk-21.0.13.1+2`
- Android SDK：`C:/Users/Lucas.Lu/.workbuddy/tools/android-sdk`
- Gradle 命令示例：

```bash
export JAVA_HOME="D:/VibeCoding/Vibe-WB/.local/jdk21/jdk-21.0.13.1+2"
export ANDROID_HOME="C:/Users/Lucas.Lu/.workbuddy/tools/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
cd projects/tickhub
./gradlew :app:assembleRelease -PversionCode=1020012 -PversionName=1.2.0-beta12
```

正式签名使用环境变量 `KEYSTORE_BASE64 / KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD / KEYSTORE_TYPE`，不要硬编码到仓库。

无线调试已验证可用；安装时用与线上一致的正式签名覆盖安装可保留数据。

## 6. 已知取舍与未完成

- 左滑删除仍保留为业务快捷操作；它不是 Miuix 官方组件，但用户已接受，且没有与选择态冲突。
- 规则页在选择态会隐藏开关和“立即触发/编辑”，保证长标题不折行；退出选择态恢复。
- 二级页（规则编辑、调试日志）顶栏已接入 `GlassTopAppBar` + 自有 backdrop 采样层，与主页面一致；登录/规则编辑/日志各自持有 backdrop，避免采样主页面残留内容。
- 「给作者打Call」入口在设置-关于，使用 `ArrowPreference` + `Gift` Symbol 图标，点开为 `GlassDialog` 展示 `R.drawable.author_reward_code` 赞赏码，中英双语。
- `docs/TickHub-开发需求文档.md` 是产品需求源，UI 方案文档在工作区 `docs/` 下，未全部复制到本仓库；本文件是当前交接摘要。
- 正式版尚未发布，当前只到 beta12。

## 0.2 滚动与层次硬约束（beta12）

- 页面画布用 `surface`（浅色 #F7F7F7），默认 `Card` 用 `surfaceContainer`（白色）；**不要把画布渐变到 `surfaceContainer`**，否则卡片与背景同色、层次消失。
- Scaffold 的 `contentPadding` **只能传给 `LazyColumn` 的 `contentPadding` 参数**，绝不能再叠加在外层 `Column`/`LazyColumn` 的 `modifier.padding` 上（HistoryScreen 曾双重 padding 导致顶部大空白）。横向留白单独用 `modifier.padding(horizontal = X.dp)`。
- 一级页顶栏用 `CollapsingTopBar`（`expandable = true`），各页把 `listState.canScrollBackward` 经 `onScrolled` 回报给壳层，驱动官方 `GlassTopAppBar(isContentScrolled = ...)` 显式重载；二级页用 `SubPageTopBar`（`expandable = false`）+ `scrollState.value > 0`。
- 二级页必须 `rememberAppGlassBackdrop()` **自建 backdrop 并用 CompositionLocalProvider 局部提供**，不得复用主壳的 `LocalGlassBackdrop.current`，否则 NavDisplay 转场期间两个页面记录同一 backdrop，出现画面重叠/卡死。
