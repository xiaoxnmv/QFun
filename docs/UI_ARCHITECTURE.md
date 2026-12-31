# QFun UI 架构与开发指南

面向开发者的 QFun Compose UI 速查参考，描述当前目录结构、120Hz 零离屏 iOS 渲染体系、组件清单与扩展方式。具体色值、参数与尺寸以对应源码为准。

---

## 1. 目录结构与分层边界

根目录：`app/src/main/java/me/yxp/qfun/`

| 目录 / 文件 | 职责 |
| --- | --- |
| `activity/BaseComposeActivity.kt` | Compose 页面统一基类（Edge-to-Edge、稳定 Density、主题/背景/`UiStyleConfig` 同步与写入防抖） |
| `utils/ui/` | 公共 UI 偏好与辅助：`UiPreferences`、`ThemeHelper`、`BackgroundHelper`、`HighlightUtils` |
| `ui/designsystem/theme/` | iOS 系统主题令牌与零开销 `Modifier.Node` 交互：`QFunColors`、`QFunTypography`、`QFunShapes`、`QFunSpacing`、`QFunMotion`、`QFunInteractions`、`UiStyleConfig`、`QFunTheme` |
| `ui/designsystem/glass/` | 渲染层级与宿主光学桥接：`GlassBackdrop`、`GlassCapability`、`GlassTokens`、`GlassSurface` |
| `ui/designsystem/components/` | 通用组件：`primitives/`、`lists/`、`chrome/`、`overlay/`、`templates/` |
| `ui/navigation/QFunNavigator.kt` | 轻量状态栈导航（`QFunNavigator` / `QFunNavHost`，含 iOS 视差推拉与左滑返回手势） |
| `ui/host/` | 宿主弹窗桥接与参数契约：`HostUiBridge`、`QFunHostDialog`、`HostWindowBackdrop`、`HostDialogTemplates` |
| `ui/feature/` | 业务页面：`home/`、`settings/`、`plugin/`、`storage/`、`crash/`、`appearance/`、`hostui/`、`config/{ConfigCatalog,pages,overlays}` |

**硬性边界：**
- `hook/**` 与 `plugin/**` 仅通过 `ui/host/*`（`HostUiBridge`、`ProgressDialogHandle`、`TroopManagementParams`、`PluginMenuActionUi`、`PluginMenuBlockUi`）与 `ConfigCatalog` 交互，不直接依赖 `ui/feature/**`。
- `conf/**` 不依赖 Compose 或 UI；`conf.*`、`ObjectStore` / `SharedPreferences` 键及备份格式只增不减。
- `ui/designsystem/**` 不反向导入 `hook/**`、`conf/**` 或 `ui/feature/**`。
- 保持资源包 ID `0x44`、现有 Activity 全限定类名、`LiquidBottomTabs.kt` 与 `LiquidGlassTabBar` 入口不变。

---

## 2. 120Hz 零离屏渲染与分层体系

- **三层画布（`GlassBackdrop.kt`）**：`QFunBackdropContainer` 划分为 Layer 0（背景：默认纯正 iOS System Grouped 画布，浅色 `#F2F2F7` / 深色 `#000000`，零位图加载、零后台无限帧重绘）、Layer 1（页面内容，`LocalQFunBackdrop = null`）、Layer 2（固定顶底栏、FAB 与浮层）。`captureContentBackdrop` 默认 `false`，避免滚动时逐帧重采全屏 `layerBackdrop(contentBackdrop)`；`LocalIsGroupedCanvas` 告知子组件是否位于标准系统分组画布。动态极光仅在用户主动切换且 `motionSpeed != Off` 时运行动画。
- **零离屏滚动卡片（`GlassSurface.kt`）**：`GlassTier.Panel` 与 `GlassTier.StatusCard`（`QFunCard`、`QFunSection`、`QFunStatusCard`、`QFunGlassSurface`）在滚动层始终走原生轻量 iOS 分组卡片表面，已彻底移除滚动中的实时 `drawBackdrop`（AGSL `lens` / `blur` / `colorControls` / `Shadow`）、`TallGlassBackdropSlice`、`onGloballyPositioned` 滚动死循环与 `key(sliceShape)` 节点重建。固定顶底栏/浮层在无 live backdrop 时渲染轻量半透明 iOS 表面（0 着色器开销）。
- **光学能力分级（`GlassCapability.kt`）**：`FULL_REFRACTION`（API 33+）/ `BLUR_ONLY`（API 31–32）/ `TRANSLUCENT_FALLBACK`（API 26–30 或用户关闭液态玻璃），主要服务于宿主弹窗实时 `PixelCopy` 背景与可调校的 `GlassTokens.specFor(...)`。
- **延迟读取滚动进度（`QFunLargeTitle.kt` / `QFunScaffolds.kt`）**：`QFunLargeTitleScaffold`、`QFunCollapsibleNavBar` 与 `QFunLargeTitleHeader` 统一接收 `collapseProgressProvider: () -> Float`，仅在 `drawBehind` 与 `graphicsLayer` 中读取，滑动时 0 像素触发整页或 `LazyColumn` 重组。
- **宿主弹窗实时采样（`ui/host/`）**：`QFunHostCenterDialog` / `QFunHostBottomSheetDialog` 通过 `HostWindowBackdropController` 使用事件驱动（`OnDrawListener`）的后台双缓冲 `0.35×` `PixelCopy`（限频约 20fps、空闲零开销），直接复用 `QFunGlassDialog` / `QFunGlassBottomSheet` 动效与手势；降级模式下跳过 `PixelCopy`。

---

## 3. 主题、排版、圆角与界面调校

- **iOS 系统配色（`QFunColors.kt`）**：浅色 System Grouped `#F2F2F7` / Elevated Card `#FFFFFF` / Secondary `#E5E5EA` / Separator `0.5dp` `#3C3C433D` / Blue `#007AFF`；深色 OLED `#000000` / Elevated Card `#1C1C1E` / Secondary `#2C2C2E` / Separator `#54545852` / Blue `#0A84FF`。暗色强调前景色读取 `colors.accentContent`，数值文本使用 `tnum` 等宽特性。
- **iOS 排版（`QFunTypography.kt`）**：34sp Bold 大标题随滚动丝滑折叠为 44dp 居中 17sp SemiBold 导航栏标题 + 轻薄半透明底与 `0.5dp` 底部分割线；行标题 16sp、脚注 13sp。
- **统一圆角（`QFunShapes.kt`）**：全站圆角收敛至 `com.kyant.shapes`（`RoundedRectangle` / `Capsule` / `UnevenRoundedRectangle`），支持连续曲率与标准圆弧及同心缩放（`QFunShapes.from` / `scaled()` / `uneven()`）。`ui/` 下禁用 Material `RoundedCornerShape`。
- **界面调校与持久化**：`UiStyleConfig` / `LocalUiStyleConfig` 收口液态玻璃开关、光学倍率、圆角风格与大小、7 档强调色预设及 4 档动画节奏。`BaseComposeActivity` 对滑动调参写入做 `220ms` 防抖，并在 `onPause` / `onDestroy` 补刷落盘。自定义背景图位于宿主 `global/ui/custom_bg.jpg`（独立进程 `<filesDir>/ui/custom_bg.jpg`）。

---

## 4. 视觉与交互规范

- **零开销 `Modifier.Node` 按压反馈（`QFunInteractions.kt`）**：`ui/` 下禁用 Material `ripple(...)`，并已消除热路径 `Modifier.composed` 与空闲态动画协程。卡片/按钮/胶囊使用 `Modifier.qfunSpatialPress(shape = ...)`，列表行使用 `Modifier.qfunRowGleam()`（模拟 iOS `UITableViewCell` 按压高亮，拖动超过 `touchSlop` 立即取消）；普通点击调 `QFunHaptics.tick`，确认/错误调 `QFunHaptics.confirm`。
- **iOS 分组列表与虚拟化（`SettingRows.kt`）**：静态短分组使用 `QFunSection`；长动态列表（功能详情页、搜索结果、存储目录、多选列表）统一使用 `LazyListScope.iosGroupedItems(...)` + `QFunGroupedRowContainer` + 稳定 `key` 与 `contentType`，在保持无缝内嵌分组视觉的同时完整保留行级回收复用。
- **图标徽章与控件**：分类与工具入口使用饱满的 iOS 连续圆角纯色图标徽章 `QFunSquircleBadge` / `QFunDrawableBadge`（白描边线性矢量 XML），宿主悬浮球图标 `ic_float_ball.xml` 保持独立原样。`QFunSwitch` 采用标准 `51×31dp` iOS 绿轨开关（`#34C759` / `#30D158`），全程零离屏开销。`QFunSegmentedControl` 采用原生轻量 iOS 滑块分段控件。
- **浮层与弹窗**：`QFunDialogSurface`（居中圆角弹窗）与 `QFunSheetSurface`（底部停靠表单，含顶部抓手条与下拉橡皮筋关闭）提供 `LocalInGlassOverlay provides true`，内部卡片自动切换为轻量内凹分组色调。

---

## 5. 组件与模板速查

| 类别 | 组件 | 层级 / 备注 |
| --- | --- | --- |
| **Primitives** | `QFunButton`、`QFunCompactButton`、`QFunSwitch`、`QFunSlider`、`QFunSegmentedControl`、`QFunChip`、`QFunCountPill`、`QFunDivider`、`QFunSpinner`、`QFunCard`、`QFunStatusCard`、`QFunTextField`、`QFunSquircleBadge`、`QFunDrawableBadge` | Layer 1 或浮层内；全部零离屏开销 |
| **Lists** | `QFunSection`、`QFunSectionHeader`、`QFunSectionFooter`、`QFunGroupedRowContainer`、`iosGroupedItems`、`SettingRow`、`SwitchRow`、`ActionRow`、`GroupedFeatureRow`、`SelectionRow`、`InputRow`、`DropdownRow`、`QFunAppearanceSection` | 长列表优先 `iosGroupedItems` |
| **Chrome** | `QFunCollapsibleNavBar`、`QFunLargeTitleHeader`、`QFunGlassCircleAction`、`FloatingLiquidTabBar`、`ScrollToTopFab`、`QFunEmptyState`、`QFunLoadingState`、`QFunPullRefreshBox` | 顶栏与底栏在 Layer 2；传入 `collapseProgressProvider` |
| **Overlays** | `QFunDialogSurface`、`QFunSheetSurface`、`LocalInGlassOverlay`、`QFunGlassDialogHost`、`QFunGlassSheetHost`、`QFunGlassDialog`、`QFunGlassBottomSheet`、`QFunConfirmDialog`、`QFunTextInputDialog`、`QFunMultiSelectorBody` | Host / Dialog / Sheet 位于 Layer 2 |
| **Templates & Nav** | `QFunLargeTitleScaffold`、`ConfigPageScaffold`、`ConfigSheetScaffold`、`ConfigDialogScaffold`、`QFunNavigator` / `QFunNavHost` | 页面骨架与 iOS 推拉转场 |

---

## 6. 常见扩展做法

### 新增页面模板

```kotlin
val listState = rememberLazyListState()
val collapseProgress = rememberCollapseProgress(listState)
val collapseProvider: () -> Float = remember(collapseProgress) { { collapseProgress.value } }

QFunLargeTitleScaffold(
    title = "页面标题",
    collapseProgressProvider = collapseProvider,
    showBackButton = true,
    onBackClick = onBack,
    floatingBottomContent = { /* 底栏 / FAB（Layer 2） */ },
    overlays = { /* 弹窗 / 抽屉（Layer 2） */ }
) { contentPadding ->
    LazyColumn(state = listState, contentPadding = contentPadding) {
        item(key = "title", contentType = "large_title") {
            QFunLargeTitleHeader(
                title = "页面标题",
                badgeText = "4/12",
                collapseProgressProvider = collapseProvider
            )
        }
        iosGroupedItems(
            items = rows,
            key = { _, item -> item.id },
            contentType = "row",
            dividerStartIndent = 16.dp
        ) { _, item, _ ->
            ActionRow(title = item.title, onClick = { onItemClick(item.id) })
        }
    }
}
```

### 新增 Hook 配置

按复杂度声明 `configPresentation`：`DIALOG`（`ConfigDialogScaffold`）、`SHEET`（`ConfigSheetScaffold`）、`PAGE`（`ConfigPageScaffold`）。页面放 `ui/feature/config/pages/`，抽屉与弹窗放 `ui/feature/config/overlays/`，在 `ConfigCatalog.kt` 注册。

### 拉起宿主弹窗

统一调用 `HostUiBridge`：`showSingleChoice`、`showTextInput`、`showNumberInput`、`showMuteDurationInput`、`showMultiTextEdit`、`showProgress`、`showTroopManagement`、`showPluginMenuSheet`。

---

## 7. 提交前校验

- [ ] `ui/` 下无 `ripple(`、无 `RoundedCornerShape`、无硬编码 `#66B2FF` / `#70B8FF`（仅 `UiStyleConfig` / `QFunColors` 允许定义预设）。
- [ ] `hook/`、`plugin/` 无 `ui.feature` 依赖；`ui/designsystem/` 无 `hook` / `conf` / `ui.feature` 依赖；浮层与悬浮底栏/FAB 位于 Layer 2。
- [ ] `ui/` 下热路径无 `Modifier.composed`、无 `TallGlassBackdropSlice`、无 scrolling card 上的实时 `drawBackdrop`。
- [ ] 所有修改的 UI 文件 0 Kotlin 编译警告，构建与单元测试通过：
  ```powershell
  $env:JAVA_HOME = "C:\Settings\Environment\JAVA\java21.0.12"
  $env:GRADLE_USER_HOME = "E:\Cache\gradle"
  .\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest :app:assembleDebug --no-watch-fs --offline
  ```
- [ ] 如打包 Release：`app/build/outputs/apk/release/app-release.apk` 经 `apksigner verify` 确认 v2 签名有效，经 `aapt2 dump resources` 确认 `Package name=me.yxp.qfun id=44`。
