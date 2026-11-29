# OS4 Themer v3.9.10 · 超级岛 DPI 适配（正式版）

发布：2026-11-29 · 包名 `com.abel.hyperosglass.os4` · versionCode 493

## 这次做了什么

超级岛在系统密度被调低后会被前置挖孔挡住内容。v3.9.10 只把**岛的宽度**按密度差补回来，
高度、字号、图标全部保持系统原样，左右对称，单岛与多岛一起生效。

实测（外屏 1168×1712，密度 350，物理 440，挖孔 557–611）：

| | 原版 | v3.9.10 |
| --- | --- | --- |
| 岛左右边界 | 439 – 728 | **405 – 799** |
| 宽度 | 289 px | **394 px** |
| 高度 | 86 px | **86 px（未变）** |
| 中心 | 583.5 | **602**（沿用插件自身居中） |

## 实现要点（为什么只能这样写）

岛宽的唯一来源是 `DynamicIslandContentView.calculateBigIslandWidth()` 里
`setBigIslandViewWidth(result.getBigIslandViewWidth())`。以下路线都在真机上试过并排除了：

| 做法 | 结果 |
| --- | --- |
| hook 8 个 `setBigIsland*` | 装上了但触发 0 次 —— 方法体只有一个字段赋值，被 R8 内联 |
| hook `get*Width` | 返回值同样内联，布局读的是字段本身 |
| hook `onMeasure` 加宽 | 被父容器下一次布局覆盖 |
| 放大 `island_space` 等资源 | 岛不是 wrap_content，只会挤压内容（时间被截断成 “09:”） |
| 放大全部 `island_*` | 有效但高度跟着变（86→109），已否决 |

最终做法：hook `calculateBigIslandWidth()`（方法体大、未内联），返回后用**反射**读写
getter/setter 把增量写回字段。每个岛实例只补一次 —— 插件会把当前字段值当作重算输入，
反复补会越拉越长（实测 289 → 532）。

增量公式：`孔宽 54px × 7.5 × (物理密度 / 当前密度 − 1)`，外屏 350 下约 +104px。
系数经过实机验收：更小会重新贴到孔边缘。

## 文件

- APK：`builds/OS4Theme/3.9.10/OS4Themer-v3.9.10.apk`
- 源码：`projects/OS4Theme/3.9.10/`
- 配置备份：`backups/os4themer-3.9.10-20261129/`（模块 prefs + LSPosed 数据库）

## 安装

1. 覆盖安装 APK
2. LSPosed 里启用 `OS4 Themer`（四个作用域按静态声明自动勾选）
3. 重启系统界面

## 已知限制

- 增量按当前密度算一次并缓存，切换内外屏后需要重启系统界面才会按新密度重算
- 岛的具体宽度仍以插件自身计算为准，本模块只做等比补宽，不改变内容与状态机

---

## 附：LSPosed 记录路径不同步（2026-11-29 排查记录）

现象：`pm install` 成功后模块长期不注入，logcat 里连 `install` 都没有。

原因：
```
实际 APK 路径    /data/app/~~OqgzEo59FLiKXLWkjQZ4eQ==/…/base.apk
LSPosed 记录     /data/app/~~-wsTVFRLB9BoEKEWxlA3bg==/…/base.apk   ← 两个版本前的旧路径
```
`modules.apk_path` 没有随安装更新，lspd 打开旧路径失败就静默跳过该模块（不报错、不写日志）。
卸载重装也**不会**重建这一行，`enabled` 与 `scope` 会保留，但路径依旧是旧的。

可行处置：
1. 重启手机，让 lspd 启动时重扫（最可靠）
2. 或在 LSPosed 里把模块「禁用 → 启用」，再用管理器刷新
3. 应急：把当前 APK 复制到 `modules.apk_path` 指向的旧目录（本会话用过，能立刻恢复注入，但会让下一次 `pm install` 报 Binder 异常）

**结论：这个模块每次更新 APK 后，都需要确认 LSPosed 的 apk_path 与实际 `pm path` 一致**，
否则会出现「装了但完全不生效」的假象。

## 附二：模块加载的真正门槛 —— APK 的 SDK 版本（2026-11-29 实测定论）

同一份代码、同一路径、同一 LSPosed 配置，仅把 APK 的 SDK 声明改掉，注入行为完全不同：

| APK 声明 | 结果 |
| --- | --- |
| minSdk 33 / targetSdk 36 | 模块被静默跳过，logcat 里连 `install` 都没有 |
| **minSdk 35 / targetSdk 37** | 立刻加载：`classload watcher installed` → `install ok` → `params hook installed` |

对照同机可正常工作的模块：`com.leon.superisland` minSdk 33/35、`io.github.z1812.hyperdock` minSdk 35 / targetSdk 37。
这台设备是 Android 17（API 37），本模块原先的 targetSdk 36 与系统的模块加载检查不匹配。

**结论：这个模块的 AndroidManifest 必须保持 `minSdkVersion 35` + `targetSdkVersion 37`**，
build.sh 的 aapt2 参数也要同步（`--min-sdk-version 35 --target-sdk-version 37`）。
之前所有「覆盖安装不生效」的现象，主因就是这一条，加上 LSPosed 的 apk_path 记录滞后。

## 附三：岛宽三条链路与最后一公里（2026-11-29 深夜）

### 已验证可用的三条链

1. **配置链**：设置页滑杆 → SharedPreferences → `StatusProvider`（putInt）→ `MainHook.sIslandWidthScale`。
   实测 `100%` 能把岛拉回官方 439–728（289px），说明这条链是通的。
2. **触发链**：`DynamicIslandBaseContentView.setVisibility(VISIBLE)`（注意它是从 View 继承的，
   必须用 `baseCls.isInstance(self)` 过滤，否则全局 View 都会命中并刷异常）→ post 一次
   `calculateBigIslandWidth()`。日志 `attach -> calc invoked` 证明这条链能跑起来。
3. **hook 链**：`calculateBigIslandWidth()`（未内联）、`DynamicIslandContentViewPhoneHelper
   .calculateBigIslandWidth(params)`、`IslandContentViewCalculationResult` 构造函数，
   三个都装上了（`calc hook installed` / `params hook installed` / `result hook installed ctor=1`）。

### 卡住的最后一公里

`deltaPx` 诊断日志显示密度判定已正确：

```
deltaPx phys=440 cur=350 scale=100
```

`phys`(440) 与 `cur`(350) 都对了，问题只剩 `scale` 读到的是 **100** 而不是设置里的 200 ——
因为 `StatusProvider` 跑在模块 App 进程里，改 prefs 文件不会让它的
SharedPreferences 缓存失效，必须 `am force-stop com.abel.hyperosglass.os4` 或从设置页正常写入。

下次接手顺序：
1. 通过设置页滑杆写入（不要直接 sed XML），或写完 force-stop 模块 App
2. 触发岛，确认 `deltaPx ... scale=200` 与 `calc widened d=104` 同时出现
3. 再看 `touchableRegion` 是否从 439–728 变成约 387–780

### 关键坑记录

- 插件 Context 的 `Resources.getDisplayMetrics().densityDpi` 是**物理 440**，
  系统 density override（350）只反映在 `Resources.getSystem()` 上 —— 密度必须从后者取。
- `calculateBigIslandWidth()` 在稳定态不会自己触发，宽度读的是早先缓存的字段值。
