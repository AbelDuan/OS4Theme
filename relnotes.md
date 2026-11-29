# v3.9.10（2026-11-29）

## 超级岛：按 DPI 补宽 + 可调宽度
- 系统密度调低后，岛比前置挖孔还窄，内容被摄像头压住。本版按「物理密度 / 当前密度」的差值把岛加长，高度、字号、图标全部不动。
- 设置页新增滑杆：100% = 系统官方宽度，往上加长、往下缩短（外屏 350dpi 下 200% 约 +104px）。
- 单岛与双岛同一套逻辑（bigIslandViewWidth 与 HasSmallIsland 两组字段一起处理）。

## 省电模式重启保持
- 监听 Settings.Global.low_power，记录用户意图；powerkeeper 重启后自动恢复。

## 修复
- 模块 APK 的 SDK 声明改为 minSdk 35 / targetSdk 37 —— 这是 LSPosed 在 Android 17 上加载模块的硬门槛，之前写成 33/36 会被静默跳过。
- 密度判定改用 Resources.getSystem()：插件 Context 的 Resources 反映的是物理密度（440），不是系统 override 后的值（350）。

## 包名
- 迁移到 com.abel.hyperosglass.os4。

# v3.9.10（2026-11-29）

## 超级岛：按 DPI 补宽 + 可调宽度
- 系统密度调低后，岛比前置挖孔还窄，内容被摄像头压住。本版按「物理密度 / 当前密度」的差值把岛**加长**，高度、字号、图标全部不动。
- 设置页新增滑杆：**100% = 系统官方宽度**，往上加长、往下缩短（外屏 350dpi 下 200% 约 +104px）。
- 单岛与双岛同一套逻辑（ 与  两组字段一起处理）。

## 省电模式重启保持
- 监听 ，记录用户意图；powerkeeper 重启后自动恢复。

## 修复
- 模块 APK 的 SDK 声明改为  —— 这是 LSPosed 在 Android 17 上加载模块的硬门槛，之前写成 33/36 会被静默跳过。
- 密度判定改用 ：插件 Context 的 Resources 反映的是物理密度（440），不是系统 override 后的值（350）。

## 包名
- 迁移到 。

## v3.9.8 修复：开机后时钟再错位 / 模块 App 被反复唤醒

### 一、开机后时钟又错位

v3.9.7 的 onMeasure 钩子**其实没挂上**：`MiuiNotificationHeaderView` 没有自己声明
`onMeasure(int,int)`，`getDeclaredMethod` 直接抛 `NoSuchMethodException`，
日志里只有一行「onMeasure 挂钩失败」。所以只在「比例变化」时靠 requestLayout 碰巧
修好，开机后没有任何东西触发重排，时钟就停在旧 x 上，直到重启 SystemUI。

现在改成**事件驱动 + 写死几何**（按「不要重算」的思路）：

1. 抓 `normal_notification_header_view` 与 `notification_stack_scroller` 实例，
   给两个 View 挂 `addOnLayoutChangeListener`：列表宽度一变，就把顶部容器宽度
   对齐到**实测**值；容器自己布局完也再校一次。没有每帧开销，也不依赖钩子是否
   命中某个方法。
2. 每次实测到宽度，写进 `Settings.System` 的 `hsg_geom`（`w` 竖屏 / `wl` 横屏 /
   `inset` 内边距）。开机后第一次布局先用上次写死的值，随后被实测值纠正 ——
   这就是「调节时固定写入位置」，不再依赖运行时推算。
3. 进程首次成功读到配置后主动 `refresh()` 一次，兜住「先按默认宽度量过一轮」的时序。

### 二、OS4 Themer 后台唤醒 50+ 次

根因是**每次作用域进程加载都会把模块 App 拉起来一次**，两条路：

| 路径 | 说明 |
| --- | --- |
| `LogUtil.logStartup` → `writeAlways` → `enqueue` → `contentResolver.call(append_log)` | 每开一个 SystemUI/设置/插件/省电服务进程就推一条启动日志给 App |
| `get_prefs` 走 `ContentResolver.call(StatusProvider, ...)` | 这是配置主通道，provider 空闲 5 秒还会自杀，下次再拉起 |

改法：

1. 启动里程碑只进 logcat；只有「日志开关打开」时才推给 App。
2. 配置通道换成 `Settings.System`（`hsg_cfg`，一行 `k=v;` 文本）：
   - 读它不会启动任何应用进程；
   - 模块 App 改设置时把配置**随重载广播一起发**（`cfg` extra），SystemUI 直接套用；
   - 首次升级时若 `hsg_cfg` 还不存在，才回调一次 provider 做迁移，随后写回
     `Settings.System`，之后再也不碰 App。
3. 配置文本带版本前缀 `v=1;`，避免把同名外来键当成配置。

### 验证（真机）

| 项 | 结果 |
| --- | --- |
| 冷启 SystemUI 后直接下拉（不重启、不调比例） | 时钟左缘 ≈ 卡片左缘（卡片 1489px 宽，内边距 26px） |
| 冷启 SystemUI 的模块 App 进程拉起次数 | 0（`am_proc_start` 计数） |
| 打开系统设置页（另一个作用域进程） | 依然 0 |
| `Settings.System` 几何 | `w` / `wl` / `inset` 已写入 |

## v3.9.7 修复：调整通知宽度后，顶部时钟不跟着移动

### 现象

在设置里把「通知宽度」比例调小/调大后，通知卡片会立刻变窄/变宽，但下拉通知栏顶部
那一行（大时钟 + 日期）不跟着动 —— 卡片左边界已经右移了，时钟还停在原来的 x 上。

### 根因

顶部这一行是独立容器 `normal_notification_header_view`
（`com.android.systemui.qs.MiuiNotificationHeaderView`），它和通知卡片不在同一棵
测量树里：

- 通知卡片由 `notification_stack_scroller` 承载，宽度来自 `qs_panel_width`
  资源，比例变化后会重新测量；
- 顶部容器只在自身 **onMeasure** 时读一次布局宽度，比例变化不会触发它重新测量，
  于是宽度停留在旧值，里面的 `big_time` 也就停在旧的 x 上。

### 修了什么（新增 `NotifHeaderAlign`）

- 抓住顶部容器与 `notification_stack_scroller` 的实例；
- 在容器的 `onMeasure` 里把宽度对齐到**通知列表的实测宽度**（不用按比例反算，
  这样比例在某种屏上没生效时也不会被强行拉宽）；
- 比例变化时（`applyRealPrefs` 检测到 ratio/enable 变动）主动 `requestLayout()`
  一次，立即重排，不必收起通知栏再拉开。

容器在父布局里本来就按卡片宽度居中，宽度对齐后时钟左边缘自然落在卡片左边界上
（只剩容器自身 24px 的原始内边距）。

### 验证

横屏 2364 宽：比例 66% 时卡片 x=402/宽 1560、时钟 x=428；比例改到 50% 后卡片变窄，
时钟跟着右移到新的卡片左边界 +24。改比例不需要重启 SystemUI。

## v3.9.6 修复：关了「通知清除按钮」也照样被隐藏

### 现象

设置里把「通知清除按钮」关掉，通知栏的清除按钮（✕）依旧不出现；重启 SystemUI
后偶尔正常，改一次设置又会消失。

### 根因（两条链，都指向同一件事：目标进程拿不到真实配置）

1. `onModuleLoaded` / 重载广播走 `reloadPrefs()`，它用 `getRemotePreferences()`
   拼 Bundle。SystemUI 进程读不到模块 App 的私有 prefs，`getBoolean` 全部返回
   **默认值**，而默认值里 `hide_dismiss_btn=true`。于是「设置页一改开关 → 发重载
   广播 → 默认值把真实配置覆盖成 true → 清除按钮继续隐藏」，开关形同废纸。
2. 启动瞬间 provider 还没起来（首次 `getContentResolver().call` 通常 1~2 秒后才
   成功），这段时间 `sHideDismissFlag` 还是字段初值 `true`。钩子把按钮移出屏外并
   设成 INVISIBLE，之后再拿到 `false` 也没有任何还原路径 —— 隐藏是不可逆的。

实测日志（v3.9.5）：

```
applyRealPrefs in hideDismiss=true log=false      ← 远程 prefs 只给了默认值
syncRealPrefs BAD result=null                    ← provider 首次调用返回 null
attach flag hideDismiss=true                     ← 这段窗口里按钮被隐藏
syncRealPrefs OK hideDismiss=false log=false     ← 真值到得太晚，已无法还原
```

### 修了什么

- `reloadPrefs()` 只信 provider 的 `get_prefs`：取不到就保留上次已知状态并记一条
  日志，**不再拿默认值当真实配置**。
- 新增 `sPrefsLoaded`：配置没到手之前，清除按钮钩子一律不动视图，杜绝「按默认值
  先隐藏、之后再无法还原」。
- 隐藏时把 icon 与容器记进 `sHiddenDismissViews`；开关关掉时在主线程成对还原
  （`setVisibility(VISIBLE)` + `translationY=0`），不必重启 SystemUI。

### 验证

| 场景 | 结果 |
| --- | --- |
| `hide_dismiss_btn=false` 重启 SystemUI | 清除按钮显示 |
| `hide_dismiss_btn=true` 重启 SystemUI | 日志 `[清除按钮] 已隐藏：图标 INVISIBLE + 容器下移…` |
| 隐藏状态下关掉开关 + 重载广播（不重启） | 日志 `[清除按钮] 开关已关闭，已还原 1 个被隐藏的按钮` |

## v3.9.3 干净重建（正式版）

v3.9.2 发布时构建环境被误清，只能借用旧的 `Constants.class` 合并生成 dex，
导致字符串池里残留一个已删除的字段名 `UNFOLD_PIN_SETTLE_MS`。
本版把编译桩补齐、**从零全量重建**，彻底消除该残留。

### 做了什么

- 补齐缺失的编译桩（View / ViewGroup / Context / SharedPreferences /
  Notification / Window / ParcelFileDescriptor 等），使全量 `javac` 可以零错误通过
- 全部 139 个 class 从源码重新编译，不再混用任何旧产物
- dex 由这份干净的 class 重新生成

### 验证

| 项 | 结果 |
| --- | --- |
| 全量编译 | 139 个 class，零错误 |
| 残留 `UNFOLD_PIN_SETTLE_MS` | 已消失 |
| `合上：内屏方向已预置为` | 在 |
| `亮屏：伴随展开` | 在 |
| `占用已被用户操作清零` | 在 |
| `解锁：已解除方向锁定` | 在 |
| `按下即触发旋转` | 在 |
| `熄屏期间，跳过展开` | 在 |
| 已删除的 `enterUnfoldSettle` | 确认不在 |
| 已删除的 `展开：先钉` | 确认不在 |

功能行为与 v3.9.2 完全一致：**合上时预置 270°，展开第一帧即 270°，
随后解除方向锁定按传感器跟随**。

### 同时清理

误发到 GitHub 的 `v3.295.10` Release 及其 tag 已删除。

---

版本 v3.9.3 / versionCode 473；无新增开关，作用域无变化。
## v3.9.2 展开方向：改为「合上时预置 270°」

### 现象

竖着拿（0°）合上外屏，保持竖拿展开内屏 —— 内屏先到 270°，约 0.5 秒后又自己转回 0°，
视觉上是「转过去又转回来」。

**日志实证**：
```
24.865  展开：先钉 3°（此刻屏幕方向=0）
25.463  屏幕已到达 270°（等待 584ms），解除锁定
25.465  setRotationLockForFold(false, -1, false)
25.939  屏幕方向=0          ← 474ms 后自己转回来了
```

### 根因

原来在**展开时**钉 270°，钉完立刻解除锁定。而解除锁定用的是
`setRotationLockForFold(false, -1, false)`，其中 `-1` 的语义是
「以当前方向为准」—— 解除的同一瞬间系统就按传感器把屏幕拉回手机实际朝向。

所以「钉 270」和「解除锁定」这两个动作是互相抵消的，270° 只是一个过渡动画。

### 修复

按「合上时就设好」的思路重做：

- **合上内屏时**：`pinInnerRotation(270)`，把内屏方向预置为 270°。
  此时内屏不面向用户，改它没有副作用。
- **展开内屏时**：不再钉 270°，直接解除锁定跟随传感器。
  因为方向在合上时已经设好，展开第一帧就是 270°。

这样没有「先转过去再转回来」的动作，展开瞬间即是 270°，随后按传感器走。

### 顺带删除的死代码

`enterUnfoldSettle()`（126 行整套轮询等 270 的逻辑）已无调用者，一并删除；
`UNFOLD_PIN_POLL_MS`、`UNFOLD_PIN_MAX_WAIT_MS`、`UNFOLD_PIN_SETTLE_MS`
三个常量也随之失效删除。`MainHook.java` 从 4614 行降到 4492 行。

> 注：`UNFOLD_PIN_SETTLE_MS` 的字段名在 dex 字符串池里还残留一个未被引用的条目
> （构建时用了旧 `Constants.class` 所致），不占运行时资源，下次完整重建自然消失。

---

版本 v3.9.2 / versionCode 472；无新增开关，作用域无变化。

## v3.9.1 代码审查修正

v3.9 发布后做了一次针对性代码审查，修掉三处问题（前两条是真 bug，第三条是冗余）。

### 1. 「遗留占用」被误判，会在放行用户选择后立刻回锁

```java
if (sOccupyUntil > 0L) {                    // ❌ 只判非零
    relockInner(cr, "检测到上次跟随的遗留占用，已恢复锁定（自愈）");
    return;
}
```

`sOccupyUntil` 的值是 `now + 5000 + 3000`（8 秒），而跟随窗口本身就是 5 秒 ——
**窗口内它必然 > 0**。于是在「你先手动开自由旋转、模块已判定为用户意志放行」
之后，下一次进入展开/解锁路径时又会立刻回锁。

这与 v3.9 第 5 条里修的回锁判据是**同一个错误**，当时只改了 `scheduleRelock`，
漏了展开和解锁这两处。

**修复**：两处都改成判「已过期」：

```java
if (sOccupyUntil > 0L && sOccupyUntil < System.currentTimeMillis()) { ... }
```

### 2. 亮屏窗口用了 `currentTimeMillis`，会被对时打断

```java
sScreenOnUntil = System.currentTimeMillis() + SCREEN_ON_WINDOW_MS;   // ❌
```

`currentTimeMillis` 受 NTP 对时和用户改系统时间影响。如果熄屏期间正好对时跳了几秒，
这个 1.5 秒的「亮屏窗口」会瞬间失效或异常延长 —— 而它决定的正是
「这次亮屏要不要钉回熄屏方向」，判错就会重现「展开后是 0°」。

旁边的 `sLastUnfoldAt` 用的已经是 `uptimeMillis`，两者不一致。

**修复**：`sScreenOnUntil` 与 `inScreenOnWindow()` 一并改用 `uptimeMillis`。

### 3. 抽取重复逻辑

| 原位置 | 内容 | 处理 |
| --- | --- | --- |
| 展开路径 / 解锁路径 | `selfWritten` 判定（4 行，一字不差） | 抽成 `isUserOpenedAutoRotate()` |
| 三处 | `sOccupyUntil = now + 5000 + 3000` | 抽成 `markOccupy()` |

行为不变，只是把复制粘贴收敛到一处，避免以后改一处漏一处。

---

版本 v3.9.1 / versionCode 471；无新增开关，作用域无变化。

## v3.9 内屏联动方向与用户意志修复

这一版把「旋转旋钮」与「内屏联动」两个功能的一批顽固问题一次性修完。
所有结论都来自 logcat 实测，不是推测。

### 1. 旋转旋钮点一次不生效、图标闪一下

**日志实证**：
```
13.456  ACTION_DOWN 收到 (57,51)        ← 手指按下
13.472  使用系统图标资源 id=...          ← 16ms 后视图被销毁重建
13.486  已添加窗口 corner=2             ← 新窗口盖上来
        （之后没有 ACTION_UP、没有 onClick）
```
`DisplayListener.onDisplayChanged` 在屏幕尺寸/状态**任何**变化时都无条件调
`RotationButtonOverlay.reset()` 销毁重建窗口。手指还按在旧窗口上，
`ACTION_UP` 永远送不到，点击被整段丢弃。

**修复**：`reset()` 加尺寸判定（只有真换屏才重建）；改为**按下即触发**，
不等 `ACTION_UP`（旋转按钮误触代价极低）。

### 2. 转向后马上又蹦出指向别处的旋钮

转屏的 300~600ms 里传感器连续报中间角度，每跳一次就收起又被按新方向弹出。

**修复**：统一 `isClickQuiet()` 三入口 + `rotateSuggestionUntilIdle()`，
按钮保留到转到位才收起。

### 3. 内屏熄屏唤醒后变成横屏（AOD 一亮就是横的）

三个叠加原因：熄屏后回调仍把它误判成「刚展开」跑了整套流程；
先 `pinInnerRotation(记录方向)` 又 `relockInner` 内部 `setRotationLockForFold(-1)`
把方向覆盖；`readScreenRotationNow()` 挑「第一个 STATE_ON 的屏」在熄屏瞬间读不到。

**修复**：熄屏期间用 `isInteractive()` 挡住展开判定；只锁一次且显式锁记录方向；
改用 `rotationByFoldState()` 按折叠状态指认内屏。

### 4. 展开时不是 270° 而是 0°

先钉 3° 后只等 700ms 就解除锁定，而屏幕从 0 转到 3 实际要 900ms+，
解除时还没转完，系统按当时方向 0 处理。

**修复**：改为每 60ms 轮询，**等屏幕真的到达 270°** 才解除锁定（最多 2000ms）。

### 5. 手动设置的「自由旋转」被覆盖

展开/解锁路径见到开关是 1 就无条件记成用户意志并落盘——而那个 1 往往是模块自己刚写的；
跟随窗口内用户操作被当噪声丢弃；计时结束无条件回锁写 0；
回锁判据 `sOccupyUntil` 是 8 秒而回锁在 5 秒，到点永远没过期，等于没判。

**修复**：加 `selfWritten` 判定（模块写的 1 不算用户意志）；窗口内变化按方向区分
（只有变 0 算回推，变 1 一定是用户）；回锁前用双重放行判据。

### 6. 解锁后没有回到可旋转状态

亮屏分支绕过 `enterUnfoldSettle`，导致 `sUnfoldSettling` 永久卡 true，解锁被永久挡住。

**修复**：亮屏进入时作废遗留标志并 `sUnfoldGen++`。

### 7. 展开后变成锁屏前的角度（v3.9 修正）

```
22.556  展开：先钉 3°（此刻屏幕方向=0）
22.885  屏幕已到达 270°，解除锁定          ← 已经钉好 270
23.003  setRotationLockForFold(true, 0)    ← 100ms 后被改回 0
23.004  亮屏：先钉回熄屏时的方向=0          ← 罪魁祸首
```
展开和 `ACTION_SCREEN_ON` 几乎同时到达（相差 450ms）。「亮屏先钉回熄屏方向」
在展开流程钉好 270° 之后又把它覆盖成 0°。

**修复**：记录 `sLastUnfoldAt`，亮屏时若 2 秒内刚发生过展开，
就不钉回熄屏方向，交给展开流程定 270°。

### 8. 唤醒时没马上解锁，进桌面后才解（v3.9 修正）

```
30.408  内屏亮屏唤醒：不钉 270°，直接按当前方向解除锁定
30.408  距上次跟随仅 2499ms，冷却中，本次不重复解锁   ← 被冷却挡住
33.915  解锁：已解除方向锁定                         ← 3.5 秒后才生效
```
`INNER_WINDOW_COOLDOWN_MS=4000ms` 的冷却本意是防同一次折叠动作重复触发，
但亮屏是用户重新发起的独立事件。

**修复**：亮屏场景跳过冷却判定。

## 新增功能

**解锁也成为触发器**：在「展开」「亮屏」之外增加内屏解锁这一触发点，
解除方向锁定、按当前传感器自由旋转 `INNER_FOLLOW_DURATION_MS` 后恢复锁定。

---

版本 v3.9 / versionCode 470；无新增开关，作用域无变化。

## v3.295.10 内屏联动的方向与用户意志修复（正式版）

这一轮从「旋钮点击失效」一路挖到「内屏锁屏唤醒方向错乱」「手动旋转开关被覆盖」，
根因都在同一套内屏联动状态机上。下面是按发现顺序整理的全部修复。

### 1. 旋转旋钮点一次不生效、图标闪一下

**日志实证**：
```
13.456  ACTION_DOWN 收到 (57,51)        ← 手指按下
13.472  使用系统图标资源 id=...          ← 16ms 后视图被销毁重建
13.486  已添加窗口 corner=2             ← 新窗口盖上来
        （之后没有 ACTION_UP、没有 onClick）
```

`MainHook` 的 `DisplayListener.onDisplayChanged` 在屏幕尺寸/状态**任何**变化时
都无条件调 `RotationButtonOverlay.reset()`，而 `reset()` 会销毁并重建整个窗口。
手指还按在旧窗口上，`ACTION_UP` 永远送不到，点击被整段丢弃。

**修复**：
- `reset()` 增加尺寸判定，只有屏幕**真的换了尺寸**（内屏↔外屏）才重建窗口；
- 改为**按下即触发**：`ACTION_DOWN` 里直接派发旋转，不再等 `ACTION_UP`
  （旋转按钮误触代价极低，按下即执行是合理交互）。

### 2. 转向后马上又蹦出指向别处的旋钮

点击后只清了显示状态，没管「后续该不该重新弹」。转屏的 300~600ms 里传感器
连续报中间角度，每跳一次就收起又被按新方向弹出。

**修复**：新增统一 `isClickQuiet()`（`showNow` / `reconcileRotationHint` /
`onOrientationDegrees` 三入口都走它）+ `rotateSuggestionUntilIdle()`，
点击后按钮保留到转到位才收起。

### 3. 内屏熄屏唤醒后变成横屏（AOD 一亮就是横的）

**日志实证**：
```
21.988  熄屏：记录方向=-1                    ← 读不到方向
22.118  检测到展开                            ← 熄屏后 130ms 还在跑"展开"
30.467  setRotationLockForFold(true, -1)     ← 5秒后锁在"当前方向"
```

**根因三层**：
1. 熄屏分支把 `sIsInnerNow` 清成 false，熄屏后回调把它误判成「刚展开」，
   跑了整套「钉 270° → 解除锁定 → 跟随 5 秒 → 锁在当前方向」；
2. 锁定顺序错：先 `pinInnerRotation(记录方向)`，紧接着 `relockInner()` 内部
   又调 `setRotationLockForFold(true, **-1**)`，把刚钉好的方向覆盖掉；
3. `readScreenRotationNow()` 挑「第一个 STATE_ON 的屏」，熄屏瞬间读不到。

**修复**：
- 熄屏期间用 `PowerManager.isInteractive()` 挡住所有展开判定；
- 钉 270° 的等待回调加熄屏保护；
- 只锁一次，显式锁在记录的方向上，不再走 `relockInner` 的 -1 版；
- 方向读取改用 `rotationByFoldState()`（按折叠状态明确指认内屏）；
- 外屏熄屏清掉 `sScreenOffRotation`，避免残留串到内屏。

### 4. 展开时不是 270° 而是 0°

**日志实证**：
```
展开：先钉 3°（此刻屏幕方向=0）   ← 展开瞬间屏幕还是竖的
setRotationLockForFold(true, 3)
[700ms 后]
setRotationLockForFold(false,-1)  ← 立刻解除锁定
```
屏幕从 0 转到 3 实际要 **900ms+**，700ms 时还没转完，一解除锁定系统就按
「当时实际方向 0」处理 → 展开后是竖屏。

**修复**：不再固定等 700ms，改为**每 60ms 轮询，等屏幕真的到达 270°**
才解除锁定（最多等 2000ms 兜底）。日志会显示实际等待时长。

### 5. 手动设置的「自由旋转」被覆盖

**日志实证**：
```
19.889  已回写 accelerometer_rotation=0   ← 5秒到点，模块把开关关了
20.371  检测到展开
20.373  已回写 accelerometer_rotation=1   ← 又打开
```

**根因**：
1. 展开/解锁路径见到「开关是 1」就无条件记成用户意志并**永久落盘** ——
   而那个 1 往往是模块自己刚写的；
2. 跟随窗口内（5 秒）的用户手动操作被 `occupying` 分支当噪声丢弃；
3. 计时结束无条件回锁写 0；
4. **回锁判据用错了**：`sOccupyUntil` 是「窗口 + 3000ms 自愈余量」= 8 秒，
   而回锁发生在 5 秒 → 到点这一刻它永远没过期，拿它判断等于没判。

**修复**：
- 新增 `selfWritten` 判定：模块刚写的 1 **不算**用户意志；
- 窗口内的变化按方向区分：只有变成 0 才算系统回推，**变成 1 一定是用户开的**；
- 回锁前判据改为 `sOccupyUntil <= 0`（用户操作会清零）+ `sUserIntent == 1` 双重放行。

### 6. 解锁后没有回到可旋转状态

解锁后 `onInnerUnlocked()` 被 `if (sUnfoldSettling) return;` 永久挡住。

**日志实证**：
```
展开：先钉 3°，等 700ms...   ← sUnfoldSettling = true
内屏亮屏唤醒：不钉 270°...    ← 绕过了 enterUnfoldSettle
展开：已放开旋转锁，5000ms    ← 标志位从未复位
解锁：正在展开钉 270° 窗口内   ← 解锁被永久挡住
```
钉住窗口的回调只在 `enterUnfoldSettle` 里注册，亮屏这条路没进去 →
回调不存在 → 标志位永久停在 true。

**修复**：亮屏分支进入时作废遗留的 `sUnfoldSettling`，并 `sUnfoldGen++`
让旧回调失效。

### 新增功能：解锁也成为触发器

在「展开」「亮屏」之外，增加**内屏解锁**这一触发点：解除方向锁定、
按当前传感器自由旋转 `INNER_FOLLOW_DURATION_MS` 后恢复锁定。
单独开 `onInnerUnlocked()` 而不复用 `applyInnerFixedLandscape`，
因为后者有「已是内屏就 return」的守卫，解锁时必然被挡。

版本 3.295.10 / versionCode 468；无新增开关，作用域无变化。

## v3.295.5 内屏熄屏唤醒方向修复（收尾正式版）

这一版把 v3.295.3 / v3.295.4 的测试修复整理成正式版，核心是三件事：
**熄屏时把方向钉死在当时的朝向、亮屏时先回到那个朝向、熄屏期间不再跑展开流程。**

### 问题：竖屏锁屏，AOD 亮起时已经是横屏

**日志实证**：
```
22:31:21.988  熄屏：记录方向=-1                     ← 读不到方向
22:31:22.118  检测到展开                             ← 熄屏后 130ms 还在跑"展开"
22:31:22.119  展开：先钉 3°...
22:31:30.467  setRotationLockForFold(true, -1, false) ← 5秒后锁在"当前方向"
```

**根因有三层**：

1. **熄屏分支把 `sIsInnerNow` 清成 false**，熄屏后 `DisplayListener` / 延迟判定
   仍会回调，看到「当前是内屏 + sIsInnerNow==false」就误判成「刚展开」，
   执行了一整套「钉 270° → 700ms 解除锁定 → 跟随 5 秒 → 锁在当前方向」。
   手机横着的时候，这一套直接把竖屏改成了横屏。

2. **锁定顺序错**：熄屏时先 `pinInnerRotation(记录方向)`，紧接着
   `relockInner()` 内部又调 `setRotationLockForFold(true, **-1**, false)`，
   而 -1 的语义是「以**当前**方向为准锁定」—— 把刚钉好的方向覆盖掉了。

3. **读不到方向**：`readScreenRotationNow()` 挑「第一个 STATE_ON 的屏」，
   熄屏瞬间内屏可能已是 OFF/DOZE，于是读到 -1。

### 修复

| 修复 | 作用 |
| --- | --- |
| 熄屏期间跳过展开判定 | 用 `PowerManager.isInteractive()` 挡住熄屏后的 DisplayListener / 延迟判定回调，不再误改方向 |
| 钉 270° 的 700ms 回调加熄屏保护 | 等待期间若熄屏，本次钉住作废，不会在熄屏后继续「解除锁定 5 秒」 |
| 只锁一次，锁在记录的方向上 | 不再调 `relockInner` 的 -1 版锁定；显式 `setRotationLockForFold(true, 记录方向, false)` |
| 方向读取改用 `rotationByFoldState()` | 按折叠状态明确指认内屏（Display 0），不受 STATE_ON 影响 |
| 亮屏先钉回熄屏时的方向 | 避免点亮过程中被旧状态带偏，随后再临时解锁跟随 |
| 外屏熄屏清掉 `sScreenOffRotation` | 防止之后内屏亮屏误用「上次内屏熄屏」残留的方向 |

### 亮屏行为（用户 2026-11-12 要求）

- 内屏熄屏 → 亮屏：**保持熄屏时的方向**，并像展开一样临时解除锁定几秒，
  方向可跟随此刻的传感器，5 秒后自动恢复锁定；
- 真展开（外屏→内屏）：仍走「钉 270°」流程，保留原有的防竖屏保护。

版本 3.295.5 / versionCode 463；无新增开关，作用域无变化。

## v3.295.2 修复旋钮「转完又蹦」与「点击要两次」

本轮修的是同一个旋钮的两个独立缺陷，都是「多点几次、多转几圈才暴露」的类型。

### 问题 1：点击旋钮无效、图标闪一下、要点两次

**现象**：按下旋钮，图标闪一下就没反应，屏幕不转；再点一次才生效，而且转得越多越容易出现。

**根因**（日志实测）：
```
13.456  ACTION_DOWN 收到 (57,51)        ← 手指按下
13.472  使用系统图标资源 id=...          ← 16ms 后视图被销毁重建
13.486  已添加窗口 corner=2 parent=true  ← 新窗口盖上来
        （之后没有 ACTION_UP、没有 onClick）
```
`MainHook` 的 `DisplayListener.onDisplayChanged` 只要屏幕尺寸/状态有**任何**变化就无条件调
`RotationButtonOverlay.reset()`，而 `reset()` 会把 `mView` 置空、整个窗口摧毁重建。
转屏过程中这个回调高频触发 → 手指按在旧窗口上，`ACTION_UP` 永远送不到新窗口，点击被整段丢弃。

**修复**：
- `reset()` 增加尺寸判定，只有屏幕**真的换了尺寸**（内屏↔外屏切换）才重建窗口，
  单纯 `onDisplayChanged` 只记录一行日志就返回，手势不再被打断；
- 改为**按下即触发**：在 `ACTION_DOWN` 里直接派发旋转，不再等 `ACTION_UP`。
  旋转按钮误触代价极低（最多转个屏，再点一次就回去），按下即执行是合理交互。

### 问题 2：转向后马上转到别的方向、旋钮乱蹦

**根因**：点击后只清了显示状态，没有管「后续该不该重新弹」。
转屏的 300~600ms 里传感器连续报中间角度（2→3→0），每跳一次就走
`onOrientationDegrees → hideButtonNow()` 再被 `reconcileRotationHint` 按新方向弹出来。

**修复**：
- 新增统一的 `isClickQuiet()`，`showNow` / `reconcileRotationHint` / `onOrientationDegrees`
  三个入口都走它，静默期内既不显示也不收起；
- 新增 `rotateSuggestionUntilIdle(target)`：点击后按钮**保留不消失**，
  每 60ms 检查一次屏幕方向，转到目标方向才收起，静默期到点仍未到位也收起；
- 静默期内方向回调同步更新稳态基准（`sStableTarget` / `sStableSince`），
  避免静默期结束后「方向明明稳定却判定不稳定」。

### 顺带清理

- `hideButtonNow()` 一并清掉 `sShownForAt` 方向快照：改成按下即触发后，
  第一次点击若因应用锁死方向没转过去，按钮仍在屏上，
  快照不清会让第二次点击用旧方向下发，而不是用户此刻看到的方向；
- 删除已无人调用的 `hideOverlayKeepIntent()`；
- 「保留窗口（不重建）」日志按状态切换去重，避免转屏时刷屏。

版本 3.295.2 / versionCode 460；无新增开关，作用域无变化。

## v3.293.0 外屏桌面不弹旋钮（与锁屏同等屏蔽）

**现象**：在外屏桌面上左右转手机，旋钮会弹出来，正好压在图标 / 图标长按菜单上。

**做法**：把「外屏桌面」加进旋钮的硬屏蔽名单，和锁屏一个待遇 ——
`RotationHint#isOuterLauncherForeground()`：`current_device_state != 3`（外屏）
且前台包名是桌面（`com.miui.home` 及其子包）时直接不显示。

判定放在两处，覆盖「弹出」和「残留」两种时机：
- `showNow()`：最前面就拦，连「自动旋转下的延迟判定」都不进，
  桌面上一转身不会安排一次无意义的 reconcile；
- `reconcileRotationHint()`：应用里旋钮正显示着、用户按 Home 回桌面时，
  上一条方向变化/亮屏/切屏事件会把它收起，不会再弹。

判定拿不到前台包名（过渡动画、锁屏壳等）时返回 false，保持原行为，
不会误伤应用内的提示。旋钮的「点击强制旋转」逻辑不受影响，只是桌面上不再提供入口。

版本 3.293.0 / versionCode 448；无新增开关（与锁屏屏蔽一样是固定行为），作用域无变化。

## v3.292.0 旋钮点击 = 强制旋转（含「应用锁死方向」场景）

**现象**：外屏上很多应用，开不开自动旋转都不跟着转；旋钮弹出来了、点下去也毫无反应。

**根因**（咱们自己的旋钮，与 HyperCeiler 无关）：
`RotationHint#applyRotationSuggestion()` 原来只调
`IWindowManager#freezeRotation(rotation, pkg)`。它改的是「用户旋转」（`mUserRotation`），
而 WMS 决定屏幕朝向的优先级是 **应用请求的固定方向 > 用户旋转 / 旋转锁**。
外屏上大量应用在清单里把 `screenOrientation` 写死成 `portrait`，于是用户旋转永远被应用盖掉 ——
点击旋钮看起来完全没反应（日志里 freezeRotation 还是「成功」的，所以特别迷惑）。

**做法**：新增 `OrientationForcer`，把「锁定方向」升级成「强制方向」。本机逐条实测过两条系统开关：
- `wm set-ignore-orientation-request true`（`setIgnoreOrientationRequest`）**是空转**：
  命令返回成功、`get` 也读得到 true，但「强制竖屏窗口 + 用户旋转锁到 1」实测仍是 0
  （WMS 里被 `config_ignoreOrientationRequest` 挡着）；
- `wm fixed-to-user-rotation enabled`（`setFixedToUserRotation(displayId, 2)`）**真正生效**：
  同一个窗口立刻 0 → 1，关掉又回 0。

所以按「前一级验证失败才升级」做三级自适应：
1. 先按老路径 `setRotationLockForFold(true, target, isFold) + freezeRotation(target)` 锁方向 ——
   对本身支持该方向的应用，一步就够，全局开关都不碰；
2. 700ms 后校验屏幕有没有真的转过去。没转 → 说明应用锁死了方向 →
   打开 **`fixed-to-user-rotation`**（`DisplayContent#mFixedToUserRotation`，打开期间
   WMS 算方向只认用户旋转/传感器），再锁一次；
3. 仍不行 → 再打开 `ignore-orientation-request`，并用 `thawRotation + freezeRotation`
   顶一下（有些 ROM 只在「用户旋转值变化」时才走 updateOrientation）。

**边界处理**（全局开关不能常开，否则相机这类自己管方向的应用会乱）：
- 只在「点旋钮」到「离开该应用」之间保持；前台包名连续两次（≈2.4s）变化才释放，
  避免 `getRunningTasks` 抖动导致刚点完就失效；
- 熄屏、把「强制旋转 / 旋转提示」关掉、兜底 10 分钟，都会释放；
- SystemUI 每次进程启动会主动把该开关清一次（它在系统进程里，不随我们退出复位）；
- 点击时探不到真实前台（过渡态 / 探到自己）会自动用第一次探到的应用做基线，不会误释放。

**顺带补的一个洞**：`sSensorTargetRotation < 0` 时原来直接 `return`，
连日志都没有 —— 现在会记录「点击失败：还没有传感器方向」，不再出现「点了没反应也没痕迹」。

**「自动旋转开着但应用不转」也有入口了**：原来 `showNow()` 在旋转锁关闭时直接不显示旋钮，
这两类场景用户完全没辙。现在只要方向稳定超过 800ms 屏幕仍没跟上（说明是应用拒绝旋转，
而不是系统还在转），就把旋钮弹出来，点一下即可强制。

设置页「旋转提示」卡片新增开关 **「点击旋钮强制旋转」**（`force_rotate`，**默认开启**，
追加在 `ALL_PREF_KEYS` / `ALL_PREF_DEFAULTS` 末尾，两数组同序同长 22 项；
老用户键不存在即按 true 落盘）。关掉后完全退回 v3.291.0 的老行为。

版本 3.292.0 / versionCode 447；作用域无变化（仍然只依赖 SystemUI 自身的
`INTERNAL_SYSTEM_WINDOW` / `MANAGE_ACTIVITY_TASKS` / `REAL_GET_TASKS`，本机已确认全部 granted）。

## v3.291.0 移植 HyperCeiler「禁止恢复电池优化白名单」（默认开）

- 现象：在「设置 → 应用 → 省电策略」里把应用从「无限制」改成「优化 / 限制」，
  过一阵（开机、插电、定期巡检）又被系统写回白名单 —— 省电服务拿自己存的名单批量回写。
- HyperCeiler 的做法（`rules/powerkeeper/PreventBatteryWitelist.java`）：
  hook `com.miui.powerkeeper.utils.CommonAdapter#addPowerSaveWhitelistApps(String[])`，
  **数组长度 > 1 才 `setResult(null)`** 拦掉；长度 = 1（用户自己改「无限制」）放行。
  早期版本写死类名反射挂钩，新版本改用 DexKit 按字符串常量 `addPowerSaveWhitelistApps: ` 定位。
- 本模块（无 DexKit 依赖）分两级：
  1. 直连 `com.miui.powerkeeper.utils.CommonAdapter` 的 `addPowerSaveWhitelistApps`（首参 `String[]`）；
  2. 直连失败时，延迟 10s 在后台枚举本进程 dex 类名，找同名方法补挂（给改类名的版本留退路）。
  开关判定在回调里实时读 `MainHook.sPreventBatteryWhitelist`，关了立刻放行，无需重启省电服务。
- 作用域新增 **`com.miui.powerkeeper`**（`scope.list` / `module.prop` 已加）。
  ⚠️ 已装旧版升级的情况：LSPosed 不会自动补新作用域，需要到 LSPosed → 模块 → 作用域里
  **手动勾选「省电与电池」**，否则省电进程根本不注入、开关无效（全新安装会自动带上）。
- 设置页新增卡片「电池与省电」，开关 `prevent_battery_whitelist`，**默认开启**
  （追加在 `ALL_PREF_KEYS` / `ALL_PREF_DEFAULTS` 末尾，两数组仍同序同长 21 项；
  老用户键不存在 → 取默认 true 并落盘，等价于默认打开）。
- 版本 3.291.0 / versionCode 446；与历史版本同签名，可直接覆盖安装。

## v3.41 修 v3.40 的重要性写回无效（改成「低」会弹回）

- 根因：AOSP 的 `mChannel` / `mBackend` / `mPkg` / `mUid` / `mBackupImportance` 声明在父类
  `NotificationSettingsBase`（本机为 `com.android.settings.notification.*` 体系），
  v3.40 的 `getField/setField` 只查**本类 declared 字段** → 全部取到 null →
  listener 里「mChannel 为空，写回中止」→ 界面重新读回真实值，表现为「改成低又弹回紧急」
- 修法：字段查找改为**递归父类**（`findField`），写回链路恢复：
  `NotificationChannel.setImportance` + `lockFields(4)` + `NotificationBackend.updateChannel` + `updateDependents`
- 实机验证（OS4.0.21）：`[通知重要性] 已写回通道重要性: N`，`channel.getImportance()` 与选择一致，不再回弹
- 版本 3.41 / versionCode 112

## v3.40 移植 HyperCeiler「通知优先级 / 重要性」

- 设置侧（需作用域 `com.android.settings`）：hook `BaseNotificationSettings.setPrefVisible`，
  让被 MIUI 藏起的 `importance` / `badge` / `allow_keyguard` 重新可见；hook
  `ChannelNotificationSettings.setupChannelDefaultPrefs`，把「重要性」选择写回通道
  （`setImportance` + `lockFields(4)` + `NotificationBackend.updateChannel`），并还原上次选择
- 系统界面侧：hook `StackCoordinator$attach$1.onAfterRenderList`，把 `Ranking.getImportance() <= 1`
  （已关闭 / 最低）的通知从渲染列表剔除，让「重要性」设置真正生效
- 设置页新增卡片「通知优先级 / 重要性」，开关 `notif_importance` 默认开
- 版本 3.40 / versionCode 111；细节与「未完成实机验证」的原因见 NOTES-v3.40-notification-importance.md

## v3.4 息屏电池状态同步

基于 v3.3.11 集成「锁屏状态栏调整」任务的 AOD 电池能力：

- 新增「息屏电池状态同步」开关（默认开）：AOD 息屏下电池完全跟随系统状态栏样式（toggleAodMode(false) 驱动系统同款内显样式），图标与百分比均按系统设置渲染，模块零干预
- v3.4（code 74）修正：取消锁屏/AOD 状态栏对运营商 / 信号 / WiFi 的隐藏，状态栏完全跟随系统原生；模块仅驱动电池为系统状态栏同款样式，不再隐藏任何图标
- 设置界面：息屏电池状态同步与锁屏通知下沉交换位置；「通知下沉」改名「锁屏通知下沉」（pref key 不变）
- 锁屏（亮屏）状态栏所有图标保持系统原生，模块不触碰
- 全部受「息屏电池状态同步」开关门控，关闭即完全透传
- 正式版 versionCode 74（取消状态栏隐藏；与历史版本同签名可覆盖安装）
- 优化：删除 ThemeUtils 重复 skip 日志，消除跨进程推送日志风暴，降低耗电与日志体积
- 排障：AOD 4 个 hook 增加运行时诊断日志（受「日志记录」开关门控，默认不打、零性能影响），便于后续真机定位
