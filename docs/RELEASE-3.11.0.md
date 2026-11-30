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

结果就是滑杆怎么拖、重启多少次都没用，日志里 `deltaPx ... scale=100` 每次都一样。

修复：`CfgChannel` 三处都按 int 项处理 `island_width_scale`，解码时缺键补默认值。

### 根因 2（双重加宽）

同一轮计算里 `params` hook（改 `cutoutWidth`）与 `calculateBigIslandWidth()` 后的
反射改字段**两个都在加宽**，实测 52px 的档位被加了两遍（+104px），左右还会偏。

修复：只保留 `params` 这一层（改「计算用的孔宽」，插件自己重新居中、单岛/双岛共用同一公式），
`calculateBigIslandWidth()` 的 hook 改为**只记录实例 + 打诊断日志**，不再改宽度。

### 根因 3（拖完滑杆不重算）

岛的宽度是「插件认为尺寸失效时才重算」的结果，改配置不会触发重算，用户看到的是旧宽度。
新增 `IslandDpiAdapt.applyNow()`：`applyRealPrefs` 检测到比例变化时，对已知岛实例
直接重算一次并 `requestLayout()`，不需要重启 SystemUI、也不用重新触发岛。

同时补上「&lt; 100% 缩短」分支 —— 过去 `delta <= 0` 一律 return，所以只能加长不能缩短。

### 实测（外屏 1168×1712，密度 350，物理 440，`params.cutoutWidth` 原值 41）

| 比例 | delta | cutoutWidth | 计算出的岛宽 `BigIslandViewWidth` |
| --- | --- | --- | --- |
| 100% | 0 | 41 | 249 |
| 116%（默认） | +17 | 41 → 58 | **266** |
| 140% | +42 | 41 → 83 | 291 |
| 200% | +104 | 41 → 145 | **353** |

`116%` 正好是设置页显示的「外屏约 +17px」，与滑杆文案的公式一致。
高度 `h=134` 全程不变（只加长、不加高）。

## 二、默认值对齐截图

首次安装（或清数据）后的默认状态：

| 项 | 默认 |
| --- | --- |
| 三方主题 / 焦点通知 | 开 / 开 |
| 锁屏密码 | **关**（原为开） |
| 历史通知不折叠 / 亮屏时通知静音 / 所有通知可管理 / 亮屏时取消通知震动 | 开 |
| 锁屏通知下沉 | 关 |
| 解锁后保留通知 / 息屏电量样式同步 | 开 |
| 锁屏指纹图标 | 关 |
| 通知清除按钮 | **关**（原为开） |
| 控制中心「编辑」/ 蓝牙设备解锁提示 | 开 |
| 禁止恢复电池优化白名单 / 重启后保持省电模式 | 开 |
| 加长岛身（避让摄像头） | 开 |
| 岛宽比例 | **116%**（原为 100%） |
| 重要性可调 | 开 |
| 调整通知面板 / 悬浮通知宽度 | 开，竖屏 **77%**、横屏 **71%**（原为 66% / 66%） |
| 接管状态栏通知图标 | 开，最多 **5** 个、圆点 **按隐藏数量**（原为 3 / 系统默认） |
| 日志记录 | 关 |

分组内条目顺序也对齐了截图：「通知行为」里「所有通知可管理」移到「亮屏时取消通知震动」之前；
「锁屏与息屏」里「解锁后保留通知」移到「息屏电量样式同步」之前。

设置页的开关默认值统一改为引用 `Constants.DEFAULT_*`，不再写字面量 —— 以后只改一处。

## 三、安装时的一个坑（LSPosed）

覆盖安装后如果模块「开关是开的、作用域也勾了，但完全不生效」，先查
`/data/adb/lspd/config/modules_config.db` 里 `modules.apk_path` 是否仍指向**旧的**
`/data/app/~~xxx==/...` 路径（本机实测会滞后）。路径失效时 lspd 直接跳过该模块，
连 `OS4THEMER` 日志都不会出现。

临时解法（本次采用）：把新 APK 复制到数据库记录的那个旧路径上，再重启系统界面：

```sh
OLD="/data/app/~~<旧哈希>==/com.abel.hyperosglass.os4-<旧后缀>=="
mkdir -p "$OLD"
cp /data/local/tmp/os4t-3110.apk "$OLD/base.apk"
chmod 644 "$OLD/base.apk"; chcon u:object_r:apk_data_file:s0 "$OLD/base.apk"
killall com.android.systemui
```

彻底解法：重启一次手机让 lspd 重扫模块表，之后可以删掉这个临时目录。

## 四、文件

- APK：`app/release/OS4Themer-v3.11.0.apk`
- 改动：`CfgChannel.java`、`IslandDpiAdapt.java`、`Constants.java`、
  `MainHook.java`、`SettingsActivity.java`、`app/build.gradle`
