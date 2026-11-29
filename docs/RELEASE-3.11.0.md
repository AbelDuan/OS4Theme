# OS4 Themer v3.11.0 · 超级岛宽度调节修复 + 默认值对齐

发布：2026-11-29 · 包名 `com.abel.hyperosglass.os4` · versionCode 508

## 一、修掉的问题：岛宽比例「拖了没反应」

### 根因 1（配置根本没送到 SystemUI）

v3.9.8 起主配置通道换成了 `Settings.System` 里的一行文本 `hsg_cfg`，由 `CfgChannel`
负责编解码。但 `island_width_scale` 是后来（v3.9.10）才加的 **int** 类型项，
`CfgChannel` 的 `encode` / `decode` / `fromPrefs` 三处都没带上它：

- 设置页写 `hsg_cfg` 时没有这个键；
- SystemUI 侧 `decode` 拿不到键 → `bundle.getInt(..., DEFAULT)` 回落到 **100**；
- `deltaPx()` 见 `scale == 100` 直接返回 0 → **永远不加宽**。

日志里每次都是 `deltaPx ... scale=100`，滑杆怎么拖、重启多少次都一样。

修复：`CfgChannel` 三处都按 int 项处理 `island_width_scale`，解码时缺键补默认值。

### 根因 2（双重加宽）

同一轮计算里 `params` hook（改 `cutoutWidth`）与 `calculateBigIslandWidth()` 后的
反射改字段**两个都在加宽**，实测 52px 的档位被加了两遍（+104px），左右还会偏。

修复：只保留 `params` 这一层 —— 改「计算用的孔宽」，插件自己重新居中，单岛/双岛共用同一公式。
`calculateBigIslandWidth()` 的 hook 整个删掉。

### 根因 3（&lt; 100% 缩不短）

过去 `delta <= 0` 一律 return，只能加长。现在 0 才是「不做事」，负增量会真的缩短。

### 实测（外屏 1168×1712，密度 350 / 物理 440，`params.cutoutWidth` 原值 41）

| 比例 | delta | cutoutWidth | 计算出的岛宽 `BigIslandViewWidth` |
| --- | --- | --- | --- |
| 100% | 0 | 41 | 249 |
| 116%（默认） | **+17** | **41 → 58** | **266** |
| 140% | +42 | 41 → 83 | 291 |
| 200% | +104 | 41 → 145 | 353 |

`116%` 正好是设置页显示的「约 +17px」，与滑杆预览用的是同一个公式。高度 `h=134` 全程不变。

## 二、按「极简 / 零后台」重做

岛宽这条链路只保留 **一个** hook：

- 没有线程、Handler、定时器、AlarmManager、WakeLock —— 不唤醒设备；
- 没有实例缓存、不监听布局、不主动触发重算 —— 不留跨帧状态；
- 没有 `setVisibility` / `onMeasure` 这类全局热路径 hook。

计算入口里只有「读一个 AtomicInteger + 一次浮点运算 + 写一个 int 字段」，
`cutoutWidth` 的反射句柄也只解析一次后复用。**改完比例点模块设置页右上角「重启系统界面」生效**，
与模块其它功能一致。

`ClassLoader.loadClass` 监听器加了 `sInstalling` 重入保护：`install()` 内部要
`Class.forName(...)`，而 forName 会再次走被 hook 的 `loadClass` —— 没有保护时会在
install ↔ loadClass 之间递归（StackOverflowError 被吞掉但白烧 CPU）。

## 三、默认值对齐截图

| 项 | 默认 |
| --- | --- |
| 三方主题 / 焦点通知 | 开 / 开 |
| 锁屏密码 | **关**（原为开） |
| 历史通知不折叠 / 亮屏时通知静音 / 所有通知可管理 / 亮屏时取消通知震动 | 开 |
| 锁屏通知下沉 | 关 |
| 解锁后保留通知 / 息屏电量样式同步 | 开 |
| 锁屏指纹图标 / 通知清除按钮 | 关 / **关**（后者原为开） |
| 控制中心「编辑」/ 蓝牙设备解锁提示 | 开 |
| 禁止恢复电池优化白名单 / 重启后保持省电模式 | 开 |
| 加长岛身（避让摄像头） | 开 |
| 岛宽比例 | **116%**（原为 100%） |
| 重要性可调 | 开 |
| 调整通知面板 / 悬浮通知宽度 | 开，竖屏 **77%**、横屏 **71%**（原为 66% / 66%） |
| 接管状态栏通知图标 | 开，最多 **5** 个、圆点 **按隐藏数量**（原为 3 / 系统默认） |
| 日志记录 | 关 |

分组内条目顺序也对齐截图：「通知行为」里「所有通知可管理」放到「亮屏时取消通知震动」之前；
「锁屏与息屏」里「解锁后保留通知」放到「息屏电量样式同步」之前。

设置页开关默认值统一改为引用 `Constants.DEFAULT_*`，不再写字面量。

## 四、两个装/调时容易踩的坑

**1. LSPosed 的 `modules.apk_path` 会滞后。** 覆盖安装后如果模块「开关是开的、作用域也勾了，
但完全不生效」，先看 `/data/adb/lspd/config/modules_config.db` 里的 `apk_path` 是否还指着旧的
`/data/app/~~xxx==/...`。路径失效时 lspd 直接跳过该模块，连 `OS4THEMER` 日志都不会有。
临时解法是把新 APK 复制到数据库记录的那个路径；彻底解法是重启一次设备让 lspd 重扫。

**2. 短时间内重启 SystemUI 三次以上，LSPosed 会进安全模式**，把所有模块对 SystemUI 的注入
一起停掉（日志 `LSPosedService-SafeMode: System UI crashed too many times`）。这个状态只在
lspd 内存里，没有配置文件可删，只能重启 system_server / 设备恢复。排查时别反复 killall。

## 五、文件

- APK：`app/release/OS4Themer-v3.11.0.apk`
- 改动：`CfgChannel.java`、`IslandDpiAdapt.java`、`MainHook.java`、`Constants.java`、
  `SettingsActivity.java`、`app/build.gradle`
