# OS4 Themer (HyperOSGlass)

澎湃OS 4 / HyperOS 4 主题增强 **LSPosed 模块**。应用第三方主题后保留系统界面的「柔光玻璃」模糊，并提供通知、锁屏等多项体验增强。

- 当前版本：**v3.14.0**（`versionCode` 524）
- 包名：`com.abel.hyperosglass.os4`
- 框架：LibXposed API **102**（`minApiVersion=100`、`targetApiVersion=102`）

## v3.14.0 新增

- **大封面媒体通知（超级岛）**：参考 HyperModifier 的 large-cover 版式，重写超级岛展开态与
  通知中心媒体卡的 ConstraintSet —— 108dp 正方形封面（上下居中）、右侧歌名/歌手/投放、
  底排三键、底部进度；封面/文字/按钮内边距统一由约束控制，开关默认开启
  （设置 → 超级岛 → 大封面媒体通知）。
- **全局背景模糊**：Hook `View.setMiBackgroundBlurRadius(int)`，按百分比缩放系统模糊半径，
  滑动条 0–200%，默认 100%（等于系统原值），覆盖 SystemUI 与插件进程。
- **岛宽比例修复**：`IslandDpiAdapt` 原先用 `Resources.getSystem()` 的密度（440）当逻辑密度，
  与物理密度相同导致补偿恒为 0，滑动条失效；改用当前显示逻辑密度（`wm density` 350）后恢复。
- 反编译基线补齐：`NotifWidth.isTargetName` 前缀匹配、`LogStore`、`MainHook` 诊断、`PowerWhitelistGuard` 等。

## 适配环境

| 项 | 要求 |
| --- | --- |
| 系统 | 澎湃OS 4 / HyperOS 4（Android 17，API 37） |
| 框架 | LSPosed（LibXposed 102，最低框架版本 100） |
| 作用域 | `com.android.systemui`（系统界面）、`com.android.settings`（设置）、`miui.systemui.plugin`（控制中心插件）、`com.miui.powerkeeper`（省电与电池） |
| 安装 | 最低 `minSdk 33`（Android 13+ 可装），功能针对 HyperOS 4 验证 |
| 权限 | 设备需 root（KernelSU / Magisk）以重启 SystemUI（设置内提供按钮） |

## 功能

### 可配置功能（设置页开关，默认全部开启）

1. **三方主题柔光玻璃** — 核心功能。应用第三方主题后，强制保留状态栏 / 控制中心 / 通知面板的柔光玻璃模糊效果。
2. **焦点通知柔光玻璃** — 焦点通知（如正在播放、通话）改用普通通知的玻璃模糊与玻璃参数，统一视觉。
3. **通知下沉** — 关闭锁屏「指纹让位」额外 shelf 空间，通知铺满下沉，不再被指纹图标顶到上方。
4. **锁屏指纹图标 / 动画隐藏** — 仅锁屏（解锁）场景生效；支付、应用内指纹完全不受影响。
5. **通知清除按钮隐藏** — 隐藏通知面板的「清除通知」按钮（图标置不可见 + 容器移出屏外，不拦截触摸）。
6. **息屏电池状态同步**（v3.4）— AOD / 息屏场景下，状态栏电池完全同步系统状态栏：图标与百分比均按系统设置显示，模块零干预。
7. **锁屏密码柔光玻璃**（v3.5）— 锁屏数字键盘圆形柔光玻璃：hook `KeyguardPINView.onFinishInflate`，调用系统 `MiGlassCompat` 接口（`setMiGlassBlurRadius` / `setMiViewMaterialTypeCompat(type=1)` / `setMiGlassCompat`）为 `key0..key9` 插入柔光材质层；仅用系统开放接口，非私有实现。
10. **通知优先级 / 重要性**（v3.40）— 移植自 HyperCeiler：放开系统设置里被 MIUI 隐藏的「重要性」选项，并把改动写回通知通道（`NotificationChannel.setImportance` + `lockFields` + `NotificationBackend.updateChannel`）；同时在系统界面侧按 `Ranking.getImportance() <= 1` 过滤掉「已关闭 / 最低」的通知，让设置真正生效。作用域因此新增 `com.android.settings`。
8. **手势导航白条**（v3.6）— 手势导航提示线（底部小白条）不可见，但底栏抬高与手势区照常保留：hook `NavigationHandle.onDraw` 与 `QuickswitchOrientedNavHandle.onDraw`（`com.android.systemui.navigationbar.gestural`），开启时直接跳过绘制 → 小白条不画，视图仍占位。
9. **控制中心编辑**（v3.7 / 修复于 v3.8）— 下拉控制中心底栏的「编辑」按钮视觉隐藏，但点击区域与编辑入口保留：hook `miui.systemui.controlcenter.panel.main.qs.EditButtonController.onBindViewHolder`（位于 `MIUISystemUIPlugin` 插件 APK 的独立 ClassLoader，经 `PluginFactory.createClassLoader` 拿到插件 loader 后补挂）。`onBindViewHolder` 内已把编辑点击设到 `binding.touchContainer`（LinearLayout），故执行原绑定后对该 View `setAlpha(0f)`——alpha 只影响绘制、不改 `VISIBILITY` 标志位，View 仍是 `VISIBLE`、仍接收触摸事件，因此「完全透明但点击命中保留」（v3.7 初版误用 `INVISIBLE`，框架 `canViewReceivePointerEvents` 要求 `VISIBILITY==VISIBLE` 才派发触摸，导致按钮隐了但点不动，v3.8 修正），其余按钮不受影响。

11. **禁止恢复电池优化白名单**（v3.291.0）— 移植自 HyperCeiler：hook 省电服务的 `com.miui.powerkeeper.utils.CommonAdapter#addPowerSaveWhitelistApps(String[])`，只拦**批量写入**（数组长度 > 1，即系统定期/开机把名单回写），用户在「省电策略」里手动改「无限制」的单包写入照常放行。作用域因此新增 `com.miui.powerkeeper`（旧版升级需在 LSPosed 里手动勾选一次）。



### 内置功能（无独立开关）

8. **通知展开按钮白透** — 跟随「三方主题柔光玻璃」开关。把展开按钮的染色替换为白透药丸 / 清 tint，避免第三方主题把按钮染成深色。
9. **媒体岛崩溃防御** — 无开关，系统 bug 必要保护。捕获播放媒体时 `MiPalette` 加载库失败导致的 `UnsatisfiedLinkError`，避免 SystemUI 主线程崩溃循环（系统原版即崩，与模块功能无关）。

## 工作原理（简要）

**柔光玻璃根因**：应用第三方主题时，系统会在 `/data/system/theme/<pkg>` 下生成包名文件。`ThemeUtils.updateDefaultSysUiTheme/PluginTheme()` 据此把 `defaultSysUiTheme`/`defaultPluginTheme` 两个静态字段置为 `false` → 玻璃关闭。

**模块的修复手段**（目标类 `miui.systemui.util.ThemeUtils`，位于 MIUISystemUIPlugin 插件的**独立 ClassLoader**）：

- 强制 `getDefaultSysUiTheme()` / `getDefaultPluginTheme()` 返回 `true`；
- 强制 `setDefaultSysUiTheme/PluginTheme(true)` 写入 `true`；
- 跳过 `updateDefault*Theme()`（从源头阻断 `false` 写入）；
- 主动把两个静态字段写成 `true`（防御 ART 把 3-code-unit 的 getter **内联**进调用方、直接读字段而绕过 hook）；
- **v3.3.9 追加**：hook `MiBlurCompat.getBackgroundMaterialOpenedInDefaultTheme`（玻璃总闸门），**仅当系统 `material_style == 1`（柔光玻璃模式）时**强制返回 `true`，关闭 / 磨砂模式走原逻辑，避免磁贴形状与背景错乱。
- **v3.3.10 / v3.3.11 功耗纪律**：全模块无定时器 / 轮询 / 广播 / ContentObserver，待机开销≈0。热路径判定回调只读 volatile 布尔或 O(1) 缓存，绝不写日志；日志统一「once 语义」（同 key 全进程仅记 1 条，命中事件零字符串分配）+ Xposed 日志 300 行总量上限；`material_style` 读取带 2s TTL 缓存（原实现每次 Binder 到 SettingsProvider）。「重启系统界面」用 `killall com.android.systemui`（SIGTERM，失败自动 SIGKILL 兜底）替代 `am crash`——不产生 dropbox 崩溃记录、logcat 无崩溃栈，SystemUI 为 persistent 进程，死亡后由 AMS 立即拉起。

**关键修复（v3.0）**：`ThemeUtils` 在插件独立 ClassLoader 中，宿主 `onPackageLoaded` 的 `Class.forName` 必然失败（v2.1.x 移除 loadClass 拦截后玻璃 hook 从未挂上）。改为 hook 宿主侧 `PluginInstance$PluginFactory.createClassLoader()`——宿主加载插件 APK 时创建 ClassLoader 的唯一入口，在其回调中拿到插件 ClassLoader 后补挂。多 ClassLoader 副本用 `WeakHashMap` 按 **Class 对象身份**去重（旧版按类名字符串去重会漏挂控制中心所在的插件副本）。

**设置同步**：开关由 LSPosed `getRemotePreferences` 直供（开机即生效）；模块 App 与 SystemUI 通过 DE + CE 双写 + `StatusProvider`（ContentProvider）同步真实值，解决旧版「所有开关失效」问题。

**稳定性纪律**：所有回调整体 `try/catch` + `ExceptionMode.PROTECTIVE`；只 hook 具体目标类的具体方法，不 hook 全局 `ClassLoader.loadClass`、不轮询，避免批量命中导致的崩溃 / 卡顿。

## 安装与使用

1. 在 LSPosed 中启用本模块，**作用域已默认选中 `com.android.systemui`**（不要取消，否则功能不生效）。
2. 打开模块设置，按需开关各项功能（默认全开）。
3. 重启「系统界面 (SystemUI)」使设置生效——设置页提供「重启系统界面」按钮（需 root）。

> 下载已签名 APK：`app/build/outputs/apk/release/app-release.apk`；GitHub Releases 提供按版本命名的产物（如 `OS4Themer-v3.8.apk`）：<https://github.com/AbelDuan/OS4Theme/releases>

## 设置说明

- **功能启用**：三方主题柔光玻璃 / 焦点通知柔光玻璃 / 通知下沉
- **功能隐藏**：锁屏指纹图标 / 通知清除按钮 / 控制中心编辑 / 手势导航白条
- **应用工具**：日志记录 / 重启系统界面 / 清空日志 / 分享日志

关闭任意功能即恢复系统原行为。各开关默认开启。

## 构建（开发者）

- **环境**：JDK 17 + Android SDK（含 `android-37` 平台与 build-tools `37.0.0`）
- **依赖**：`app/libs/libxposed-api-102.jar`（已内置，零联网传递依赖，运行时由 LSPosed 提供）
- **配置**：项目根创建 `local.properties`，写入 `sdk.dir=<你的 Android SDK 路径>`
- **命令**：
  ```bash
  ./gradlew assembleRelease
  ```
  （调试可用 `./gradlew assembleDebug`；release 用 `~/.android/debug.keystore` 签名，可与历史版本覆盖安装）
- **产物**：`app/build/outputs/apk/release/app-release.apk`
- **模块声明**：`app/src/main/resources/META-INF/xposed/`
  - `module.prop` — 模块元信息（id=`os4_themer`、版本、框架版本）
  - `java_init.list` — 入口类 `com.abel.hyperosglass.MainHook`
  - `scope.list` — 作用域 `com.android.systemui`

## 调试日志

1. 设置页开启「日志记录」；
2. 重启 SystemUI 并复现问题（锁屏、切换材质等）；
3. 点「分享日志」导出 `hyperos_glass.log`（存于模块私有目录，无需 sdcard 权限）。

## 免责声明

仅用于学习与个人设备调试。修改系统界面组件存在风险，请自行备份重要数据。
