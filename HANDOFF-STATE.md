# HANDOFF-STATE · OS4Theme 3.25.0（2026-12-13）

> **一句话**：最新源码就是本目录（3.25.0 / versionCode 593）。省电/性能档位改成
> **只保护开机窗口 180 秒**，其余时间完全不干预用户切档 —— 修复 3.24.1「设什么都变省电」
> 的锁死问题，详见 `NOTES-power-mode-sticky-balanced.md` 的 3.25.0 一节。

## 0.1 3.25.0 要点

- 根因：`isUserProcess()` 依赖 `getRunningTasks`，设置进程拿不到栈 → 用户的档位写入被判成
  系统复位并**直接吞掉**，快照卡在省电后切什么都回弹。
- 现在的规则：窗口外**一律不写不顶**；窗口内只有「前台是电源界面 / 5 秒内有用户写入」才采纳，
  否则才按记录档位写回。
- 删掉了 `selfTest()`（它每次进程启动都会往真实档位键写一笔「验证」，本身就是脏写）。
- 顺带把 `Constants.VERSION` 与 gradle 版本对齐到 3.25.0。

# HANDOFF-STATE · OS4Theme 3.24.1（2026-12-12）

> **一句话**：最新源码就是本目录（3.24.1 / versionCode 592），手机已装；
> 省电档位「被系统顶回均衡」已在 3.24.1 改成**写入拦截 + 前台归因**，详见
> `NOTES-power-mode-sticky-balanced.md`。

## 0. 省电保持（3.24.1，2026-12-12）

- 均衡 = 三键全 0（`POWER_BALANCED_MODE_OPEN` 不是均衡标志）。
- 电池页在 `com.miui.securitycenter/com.miui.powercenter.PowerMainActivity`，不在模块作用域；
  归因用 powerkeeper 的 `REAL_GET_TASKS` 判断「电池页是否前台」。
- 非用户进程写与意图相反的档位键会被 `Settings$*` 写入守卫**直接吞掉**（7 个 hook 点）。
- 自检日志：`[省电保持] 自检 拦下系统写 ... -> 成功`。
- 改完必须 `killall com.android.systemui` + `am force-stop com.miui.powerkeeper`；
  重装 APK 后记得把文件复制回 `modules_config.db` 里的旧 `apk_path`。

# HANDOFF-STATE · OS4Theme 3.15.5（2026-12-05）

> **一句话**：最新可用源码就是本目录（3.15.5 / versionCode 530），手机装的就是这份；
> GitHub `main` 还停在 3.14.0，**落后两个版本**，不要拿仓库当基线。

## 1. 版本与位置

| 对象 | 值 |
| --- | --- |
| 本树 | `versionName 3.15.5` / `versionCode 530` |
| 手机已装 | `com.abel.hyperosglass.os4` 3.15.5（2026-12-05） |
| APK | `/sdcard/Download/DSH-Go/builds/OS4Theme/3.15.5/OS4Themer-v3.15.5.apk` |
| 源码归档 | `/sdcard/Download/DSH-Go/projects/OS4Theme/3.15.5/OS4Theme-3.15.5-src.tar.gz` |
| 仓库 | `github.com/AbelDuan/OS4Theme`，`main` = 3.14.0（524），**未含本次修复** |
| 运行快照 | `/tmp/dsh-work/os4themer314`（临时，重启可能没了；以本目录为准） |

## 2. 构建

```bash
cd /root/workspace/OS4Theme
bash build.sh          # 自动 source /root/.dsh/toolchain/env.sh
# 产物 dist/OS4Themer-v<ver>.apk，签名 alias os4ffx（keystore: toolchain/keystore/lsp-module.jks）
```

- 本机 aarch64，build-tools 经 qemu 包装，单次约 30–60 秒。
- 构建脚本会解析 `app/build.gradle` 的 versionCode/versionName 写进清单。
- 安装：APK 必须先放 `/data/local/tmp/` 再 `pm install -r`，`/sdcard` 上 system_server 读不了（SELinux FUSE）。

## 3. 结构性坑（改之前必读）

1. **双包并存**：dex 里同时有 `com.abel.hyperosglass.*`（旧）和 `com.abel.hyperosglass.os4.*`（现行）。
   入口由 `META-INF/xposed/java_init.list` 指定为 **`com.abel.hyperosglass.os4.MainHook`**，
   Manifest 的设置页也指向 os4 包。**改功能只改 os4 包，改根包不生效**。
2. **日志版本号骗人**：`Constants.VERSION` 仍写着 `"3.14.0"`，banner 永远打印 `v3.14.0`。
   判断实际版本用 `dumpsys package … | grep versionName`，别信日志。
3. **`ALL_PREF_KEYS` 与 `ALL_PREF_DEFAULTS` 必须等长、同序**（`CfgChannel` 按下标遍历）；当前各 22 项。
4. 默认日志走 `LogUtil.logAlways`，受设置页「日志」开关（prefs `enable_log`）控制，**默认关**。
   排查时先打开它，或临时把关键行改成 `logStartup`（无条件 `Log.i`）。
5. **装完不换 dex**：`pm install -r` 后 lspd 可能继续用旧缓存，必须 `am force-stop <目标进程>`
   或整机软重启才加载新代码；`modules_config.db` 的 `apk_path` 也会滞后（用 `pm path` 对比）。
   本次踩过：3.15.2/3.15.3 装了两轮，直到 force-stop 才真正生效。
6. 模块作用域（`scope.list`）：`com.android.systemui`、`com.android.settings`、
   `miui.systemui.plugin`、`com.miui.powerkeeper`。

## 4. 省电保持（本次修复，2026-12-05）

链路：

```
SettingsActivity「重启后保持省电模式」(prefs: power_save_persist，默认 true)
  → CfgChannel 广播 bundle
  → MainHook.sPowerSavePersist
  → powerkeeper 进程 PowerSavePersist.install()
  → 监听 Settings.Global.low_power，变化时写 hyperosglass_power_save_want
  → 进程启动 12s 后：want=1 且 !isPowerSaveMode() → 反射 setPowerSaveModeEnabled(true)
     （失败 8s 后重试一次）
```

改动文件：

- `app/src/main/java/com/abel/hyperosglass/os4/PowerSavePersist.java`（新增，8323 B）
- `Constants.java`：`PREFS_POWER_SAVE_PERSIST` / `DEFAULT_POWER_SAVE_PERSIST` / `KEY_POWER_SAVE_WANT` / `SETTING_LOW_POWER`，`ALL_PREF_*` 各 +1
- `MainHook.java`：`sPowerSavePersist` 字段、powerkeeper 分支 install、偏好加载赋值
- `SettingsActivity.java`：电池卡开关行

验证（约 30 秒，无需重启手机）：

```bash
settings put global low_power 0
settings put global hyperosglass_power_save_want 1
am force-stop com.miui.powerkeeper
sleep 22
dumpsys power | grep mIsPowerSaveModeEnabled   # 期望 true
```

注意：`settings get global low_power` **不会**变回 1 —— 该 API 只改运行时状态，别用它判断。

## 5. 这次为什么丢的（背景）

`v3.14.0`（commit `bb558683`，「大封面媒体通知超级岛」）把 os4 包的
`Constants`（-395/+96）、`MainHook`（-1417/+1043）、`SettingsActivity`（-414/+372）整段换掉，
三处接线消失；`PowerSavePersist.java` 未被删除但成了孤儿。3.15.x 本地构建树连文件都没了，
所以 3.15.1 的 APK 里彻底没有它。

## 6. 下一步

- **推 GitHub**：先拉 `main`（3.14.0），用本树整体覆盖（包目录 + 资源 + gradle），
  bump 到 3.15.5 / 530 再提交；不要只挑单文件提交，否则会再次脱线。
- 顺手统一 `Constants.VERSION`，让日志版本与实际一致。
- 若要继续动省电逻辑，优先读 `PowerSavePersist.java` 的注释（根因与设计都在里面）。

## 7. 3.18.3（2026-12-06 15:05）电池模式保持 + 注入坑

### 7.1 模块「装了但完全没生效」的根因（必读）

`lspd` 进程从开机起就没重启过（本机 12.9 小时），它内存里的模块条目仍是**安装前的旧 APK 路径**。
`pm install -r` 后旧 `/data/app/~~xxx` 目录被删，lspd 打开失败 → **整个模块被静默跳过**：
管理器里开关是开的、作用域全勾、没有任何报错，但 `logcat` 里连模块自己的 banner 都没有。

判据：

```bash
LP=$(pidof lspd); grep -c hyperosglass /proc/$LP/maps      # 0
# modules_config.db 的 apk_path 与 pm path 不一致
```

- 软重启（`ksud soft-reboot`）**不重启 lspd**，所以「勾作用域 + 软重启」永远修不好。
- `module.prop` 已加 `autoHotReload=true`，以后 `pm install` 后 lspd 会尝试自动重载（本轮尚未验证）。
- 兜底仍然是**整机重启**（lspd 随开机重扫包并重建 `modules.apk_path`）。

### 7.2 电池模式（性能 / 均衡 / 省电）重启保持

HyperOS 的「设置-省电与电池-当前模式」四档由三个 `Settings.System` 键表示（UI 直接读）：

| 档位 | 键 |
| --- | --- |
| 性能模式 | `POWER_PERFORMANCE_MODE_OPEN=1` |
| 均衡模式 | 三个键全 0 |
| 省电模式 | `POWER_SAVE_MODE_OPEN=1` |
| 超级省电 | 另走 systemui/settings 的超级省电流程 |

改动（`PowerSavePersist.java`，跑在 powerkeeper / settings / systemui 三个进程）：

1. 监听三个键，开机 5 分钟后的变化写入快照 `Settings.Global.hyperosglass_power_mode_snapshot`（形如 `1|0|0`）；
2. 开机按 `RETRY_DELAYS` 恢复：性能档优先 → 回写三个键并关掉 AOSP 省电（`setPowerSaveModeEnabled(false)`）；
3. 原有 `low_power` 意图（`hyperosglass_power_save_want`）逻辑不变，性能档命中时跳过。

设置页开关文案改为「重启后保持省电 / 性能模式」（复用 `power_save_persist`）。

验证：

```bash
# 预置「性能模式」快照，整机重启后应仍是性能模式且键值仍为 1
settings put system POWER_PERFORMANCE_MODE_OPEN 1
settings put global hyperosglass_power_mode_snapshot "1|0|0"
# 重启后
settings get system POWER_PERFORMANCE_MODE_OPEN          # 期望 1
logcat -d | grep -E "省电保持|模块已加载" | tail
```

### 7.3 内屏全屏 AOD / 锁屏不黑屏

3.17.x 已移植 18FoldAOD 的判断层（`Utils` 三个方法 + `MiuiConfigs.INNER_SCREEN_SUPPORT_FULL_AOD`）
与 `DozeService#setDozeScreenBrightness` 的 `isFullAod()` 提前返回兜底；
3.18.x 补了 system_server 侧 `DozeBrightnessStrategy.updateBrightness` /
`DisplayPowerController.getDozeBrightnessForOffload` 的亮度重映射（`BrightnessConfig`，默认关闭）。

注意：system_server 侧要生效必须在 LSPosed 作用域里勾 `system`，且**必须整机重启**后
新起的 system_server 才会注入。

## 8. 3.19.x（2026-12-06 下午）电池模式真正可保持

### 8.1 判定原则：不看亮屏灭屏，看「谁写的」

- `com.android.systemui`（快捷开关）写 → 用户手动切；
- `com.android.settings` 写 → 只有电池/省电设置页在最前（`getRunningTasks(1).topActivity`）才算用户，否则是开机校正；
- 其它进程（system_server / 省电服务 / shell）写 → 系统想改，按 `hyperosglass_power_mode_snapshot`
  与 `hyperosglass_power_save_want` 顶回。

用户意图只在「用户进程写入」时更新；observer 收到与意图不符的变化时立即回写（事件驱动，不轮询）。
实测：`settings put system POWER_SAVE_MODE_OPEN 1`（shell，非用户）会被顶回 0。

### 8.2 AOD 回到 18FoldAOD 原样（重要）

`AbelDuan/18FoldAOD` 的 README 明确写了两件事：

1. 内屏「黑闪 → 才进 AOD」的根因是 `MiuiFullAodAdapter.setDozeScreenBrightness()` 在全屏 AOD 下
   直接 skip，面板先掉到 0；修法是**在 `setDozeScreenBrightness` 调用期间让 `DozeHost.isFullAod()`
   返回 false**（对应 `AodFix.hookAodBrightness`）。
2. **不要碰 `DisplayPowerState.setScreenState()`**：历史版本延迟/改写 `state=OFF` 会导致触控失效、
   状态来回切换、系统卡顿，v2.2 起全部移除。

3.18.4~3.18.7 曾在 system_server 里挂 `setScreenState` 挂起与 `ScreenOffBrightnessStrategy` 亮度替换，
已全部删除；`DozeService#setDozeScreenBrightness` 那层自创兜底也删了。现在与上游一致。

### 8.3 生效流程（配合第 7 节）

1. `pm install -r` 之后 lspd 的 `modules.apk_path` 不会跟着变（实测多次），KV 库也没有 sqlite3，
   需要把 db 拉到 `/sdcard`、用本地 python3 改 `modules` 表那一行、再推回去（备份在
   `/sdcard/Download/DSH-Go/tmp/mc_backup_*.db`）。
2. 然后用 **KSU 管理器首页 → 重启 → 软重启**（不是 `ksud soft-reboot`，实测无效）：lspd 与
   system_server 都会换新 pid，模块重新扫描并加载。

## 9. 正式版 3.21.0（2026-12-06）

- 版本：`versionName 3.21.0` / `versionCode 573`，`Constants.VERSION` 同步成 3.21.0（banner 不再骗人）。
- GitHub：`AbelDuan/OS4Theme` main 已整体覆盖（73 个文件，commit `19d004a6a3`），
  release `v3.21.0` + `OS4Themer-v3.21.0.apk` 已上传。
- 本机：已安装 3.21.0 并验证注入（settings / powerkeeper 的 banner 是 3.21.0）。

### 3.21.0 的最终行为

| 功能 | 状态 |
| --- | --- |
| 省电 / 性能模式重启保持 | 生效。只有唯一档位（恰好一个键为 1）才记录；开机 10/20/30 秒各核对一次后放手 |
| 内屏全屏 AOD（竖屏） | 平滑，`[AODProbe]` 实测无背光归零 |
| 内屏全屏 AOD（横屏） | 仍有约 350ms 面板断电：`DisplayPowerController` 的 `screen_off`，属 system_server 层 |

### 已知限制（重要）

本机 LSPosed **不把本模块注入 system_server**（同机 `OS4FreeFromX`、`XMillet`、`Eta` 等都注入成功）。
已验证：最小 scope（仅 `system` + `com.android.systemui`）、对齐官方 `module.prop`、无条件加载 banner
都看不到 `进程=android`。因此所有 system_server 侧的 hook（屏态、亮度重映射）在本机不会执行。

### 软重启后 lspd 可能不启动

`ksud soft-reboot` 不会重启 lspd；若 lspd 本身已经缺失，LSPosed 会处于「装了但没守护进程」的状态，
模块全部失效，系统还可能报错。恢复方式（已验证）：

```bash
Z=$(pidof zygote64)
for n in BOOTCLASSPATH DEX2OATBOOTCLASSPATH SYSTEMSERVERCLASSPATH ANDROID_ROOT ANDROID_DATA \
         ANDROID_ART_ROOT ANDROID_I18N_ROOT ANDROID_TZDATA_ROOT; do
  v=$(tr "\0" "\n" < /proc/$Z/environ | grep -m1 "^$n=" | cut -d= -f2-); export "$n=$v"
done
cd /data/adb/modules/zygisk_lsposed && setsid ./lspd >/data/local/tmp/lspd.log 2>&1 &
```

## 10. 3.22.x（2026-12-11）锁屏快捷方式玻璃 + 密码滑动输入

### 10.1 新增功能

| 功能 | 实现 | 开关（设置页） |
| --- | --- | --- |
| 锁屏快捷方式柔光玻璃 | `LockShortcutGlass.java`：hook `View.onAttachedToWindow`，按 `keyguard_bottom_area` id / `KeyguardBottomArea` 类名过滤目标；在按钮的 238×238 宿主里垫一个圆形 ImageView，材质与密码键同款（`setMiBackgroundBlurRadius` + `MiGlassCompat`） | 「快捷方式玻璃」`shortcut_glass`，默认开 |
| 数字密码滑动输入 | `PinSwipeInput.java`：hook `KeyguardPINView` 的 `dispatchTouchEvent`（声明类实为 View，按实例过滤），把手指划过的 `key0`…`key9` 依次翻译成 `performClick()`；同键不重复，手指回滑可重复触发，所以 0↔8 来回能打出 080808 | 「密码滑动输入」`pin_swipe`，默认开 |

- `Constants`：`ALL_PREF_KEYS` / `ALL_PREF_DEFAULTS` 由 23 项增到 25 项，仍等长同序。
- `MainHook`：`sShortcutGlassFlag` / `sPinSwipeFlag` 两个原子开关，`applyRealPrefs` 同步，日志行带出。
- 快捷方式玻璃的直径 = 图标 drawable intrinsic 尺寸 + 32dp，上限不超过触摸区，圆心对准图标中心（图标因此天然居中）。

### 10.2 实测的锁屏视图结构（HyperOS 4.0.32 / Android 17）

`cmd window dump-visible-window-views` 拿到（比 uiautomator 可靠，后者在锁屏下直接 `Aborted`）：

```
NotificationShade
  keyguard_bottom_area(238 高)
    keyguard_shortcut_container 1168×238
      keyguard_shortcut_layout 1168×238
        shortcut_view_left_layout 238×238
          shortcut_view_left  (ImageView, clickable, 238×238)
        shortcut_view_right_layout 238×238
          shortcut_view_right (ImageView, clickable, 238×238)
密码页：keyguard_pin_view / pin_container / key0…key9 / key_enter / pinEntry
```

注意：早期 dump 里还能看到 `keyguard_electric_torch`、`icon_camera`，这两个是别的主题/布局；
代码里两套 id 都保留。

### 10.3 生效方式（比软重启快）

**`pm install -r` 之后不需要软重启**：`kill -9 $(pidof com.android.systemui)` 让系统界面重新起进程，
lspd 会在新进程注入时读最新 APK（实测 3.22.1 立刻生效）。软重启只在 lspd 自身缓存了失效旧路径时才需要。

### 10.4 排查用：打开模块日志

模块日志默认关（`enable_log`）。临时打开：

```bash
V=$(settings get system hsg_cfg)
settings put system hsg_cfg "$(printf '%s' "$V" | sed 's/enable_log=0/enable_log=1/')"
am broadcast -a com.abel.hyperosglass.os4.action.RELOAD_PREFS
logcat -d -s "[HyperOSGlass]"
```

### 10.5 踩过的坑

- `KeyguardBottomAreaView` **没有** 重写 `onAttachedToWindow`，`findMethod` 会拿到 `View` 的方法；
  直接 hook 后必须按 `keyguard_bottom_area` / 类名过滤，否则会对整棵视图树跑一遍（日志刷屏、白耗性能）。
- `KeyguardPINView` 同理，`dispatchTouchEvent` 声明在 `View` 上，hook 里要 `instanceof KeyguardPINView` 过滤。
- 构建产物里的 `META-INF/xposed/module.prop` 版本号要跟 `app/build.gradle` 同步，否则 LSPosed 记录会滞后。

### 10.6 3.22.7：两处返工

1. **玻璃圆太大** → 直径从「图标 + 32dp」缩到「图标 + 12dp」（`LockShortcutGlass.applyOne` 里的 `dp * 6f`）。
   图标 intrinsic 约 90px，圆约 116px；再小就会露出图标描边的锯齿。
2. **滑动输入原本不生效** → 根因是**锁屏手势层**：手指从数字键区往上滑时，
   `NotificationShadeWindowView` 先把手势吃掉（识别成上滑返回），`KeyguardPINView` 根本收不到
   MOVE，所以在 PINView 上挂 `dispatchTouchEvent` 永远等不到滑动。
   现在改成在 `NotificationShadeWindowView.dispatchTouchEvent` 也接管：
   DOWN 落在数字键上才消费事件（阻止系统手势），落在删除/紧急呼叫/空白则原样放行。
   另外 HyperOS 每输入一位会重建密码视图，缓存的 PIN 视图可能失效，
   所以 DOWN 时用 `resolvePin()` 现场重找一次。

实测（2026-12-11）：`input swipe` 0→8 打出 key0、key8；逐个点按 080808 能正常解锁。

### 10.7 密码键盘的真实坐标（内屏 1672×2364）

```
key1[242,745,469,892]   key2[469,745,697,892]   key3[697,745,925,892]
key4[242,939,469,1086]  key5[469,939,697,1086]  key6[697,939,925,1086]
key7[242,1133,469,1281] key8[469,1133,697,1281] key9[697,1133,925,1281]
key0[469,1328,697,1476]
```
（外屏 1168×1712 时缩放比例相同；密码键盘页是 secure 窗口，`screencap` 只能拿到黑图。）

## 11. 3.23.x（2026-12-11 晚）省电/性能模式重启后丢失 + 通知宽度边界

### 11.1 现象与实测

重启后用一阵，省电/性能档位丢失。现场读数（3.22.7，19:09）：

```
hyperosglass_power_mode_snapshot = 0|0|1   ← 意图记录在
hyperosglass_power_save_want     = 1
POWER_SAVE_MODE_OPEN             = 0       ← 三个键被系统清 0
low_power = 0
```

模块注入正常（systemui / settings 都有 `[HyperOSGlass]` 与设置同步），powerkeeper 进程在跑。

### 11.2 根因

`PowerSavePersist.restore()` 只在进程启动后 10/20/30 秒各回写一次，之后完全放手；
`SETTINGS_PUT_GUARD` 是空壳（只 `chain.proceed()`），3.19 里「事件驱动顶回」那层不存在了。
HyperOS 的省电服务会在开机更晚、以及后续每次策略刷新时把三键清零 → 窗口一过就丢。

### 11.3 修法

`PowerSavePersist.enforceIntent()`：observer 每次变化时检查，**只在「意图=开、当前=关」时写回**，
1.5 秒冷却防自激。低电量自动省电（0→1）与用户手动关闭（意图=0）都不会被顶掉。

验证（30 秒内可见）：

```bash
settings put system POWER_SAVE_MODE_OPEN 0   # 模拟系统复位
sleep 3
settings get system POWER_SAVE_MODE_OPEN     # 期望 1
settings get global low_power                # 期望 1
```

### 11.4 通知宽度：同名子资源被误伤

`isTargetName()` 用 `startsWith(name + "_")`，3.22.x 实际把两个语义独立的资源也改了：

| 资源 | 原值 | 被改成 | 后果 |
| --- | --- | --- | --- |
| `notification_panel_width_lockscreen` | 991 | 1678 | 锁屏状态栏（时钟/日期）跟着错位 |
| `notification_panel_width_outer_port` | 870 | 1678 | 外屏只有 1168 宽，直接溢出 |

3.23.1 起 `WIDTH_RES_EXCLUDED` 把这两个排除，只改 `notification_panel_width` 与 `qs_panel_width`。
实测内屏横屏：`notification_panel_width 原=991 新=1678`，SystemUI dump 里
`notification_stack_scroller` 的 bounds = `343,0-2021,1672`（宽 1678），悬浮通知是该容器的子 View，
宽度同源；`notification_side_paddings=0`，所以 HUN 卡片与下拉卡片等宽。

### 11.5 生效方式（比软重启快，已实测）

```bash
cp <apk> /data/local/tmp/os4.apk && pm install -r /data/local/tmp/os4.apk   # 走 rsh
kill -9 $(pidof com.android.systemui)                                       # 等 8 秒
logcat -d | grep "HyperOSGlass"                                             # 看到 banner 新版本即注入
```

`modules_config.db` 的 `apk_path` 这次由 lspd 自己更新成了新路径，不需要手改 db、也不需要软重启。
`android_shell` 会拒 `pm install`（invalidArguments），改用 `~/.dsh/root-relay/rsh`。

## 12. 3.24.0（2026-12-11 晚）悬浮通知宽度：换到 getter 层

### 12.1 结论

- 资源层 `notification_panel_width` / `_lockscreen` / `qs_panel_width` 照旧按比例改（3.24.0 撤掉了 3.23.1~3.23.8 的排除与行级 hook，回到 3.21/3.22 的原始逻辑）。
- **外屏悬浮通知**的宽度来自 `NotificationConfigManager.getOuterScreenPortraitDimension()`，值在 SystemUI 启动早期就缓存了（原值 870），改资源追不上、在 `ExpandableNotificationRow.onMeasure` 上挂钩也经常打不中（复用已测量结果）。
  3.24.0 直接 hook 这个 getter，返回 `NotificationStackScrollLayout` 的实测宽度（onLayout 记录到 `NotifWidth.sPanelWidthPx`）。
- 结果：悬浮通知宽度 == 通知列表容器宽度 == 下拉卡片宽度；内屏时容器宽度本来就是「屏宽 × 设置比例」。

实测日志（内屏 1672×2364，77%）：

```
[悬浮通知] 已挂钩 NotificationStackScrollLayout.onLayout（记录面板宽）
[悬浮通知] outer 尺寸改用面板宽 1287px     # 1672 × 77%
```

### 12.2 已知边界

- 外屏（1168×1712）的通知面板容器本身是系统固定宽度（实测 1087，不随滑杆变化），所以外屏「跟下拉一样」成立、「跟设置比例一样」不成立；要后者必须改容器约束，属于系统层。
- 锁屏宽度跟随设置（`_lockscreen` 已恢复按比例）。

### 12.3 生效方式

`pm install -r` + `kill -9 $(pidof com.android.systemui)` 即可（本轮验证有效，lspd 会自己更新 apk_path）。

### 12.4 发布状态（2026-12-11 21:15）

- 正式版 `3.24.0 / 591`，`module.prop` 同步；本机已安装，`base.apk` 的 sha256 与
  `dist/OS4Themer-v3.24.0.apk` 一致（`c21228bf…11eea`）。
- GitHub `AbelDuan/OS4Theme` main 已整体同步（commit `6e0a602a9d`），
  release `v3.24.0` 含 `OS4Themer-v3.24.0.apk`。
- 归档：APK `builds/OS4Theme/3.24.0/`，源码 `projects/OS4Theme/3.24.0/`。

---

# 3.26.0（2026-12-13）正式版：开机档位被重置的根因与拦截

## 根因（探针实测，非推测）

开机十来秒，`com.miui.powercenter.powersaver.PowerSaverProvider.q()` 走到
"Close power save mode" 分支，直接：

```smali
invoke-static {v1, v6, v7}, Landroid/provider/Settings$System;.putInt:(...)
const-string v6, "POWER_SAVE_MODE_OPEN"
```

三键于是从 `0|0|1` 变成 `0|0|0`，UI 显示「均衡」。
探针栈（`hyperosglass_power_trace`）原样：

```
POWER_SAVE_MODE_OPEN=0 @com.miui.securitycenter <- PowerSaverProvider#q <- PowerSaverProvider#p
```

`system_server` 里没有这条写入（`services.jar` / `miui-services.jar` / `miui-framework.jar` /
`SettingsProvider.apk` 全量扫描均无「引用档位键 + `Settings$System.put`」的方法）。

## 正式版的拦截

- 在注入进程里 hook `Settings$System/$Global` 的 put 入口（含 4 参 tag 重载）与
  `ContentResolver.update/insert/delete`；
- 只有「调用栈来自 `PowerSaverProvider` 且与记录档位相反」才丢弃，其它一律 `proceed()`；
- 打开省电的方向不拦（低电量自动省电照常）；
- 不轮询、不常驻线程，开关关时钩子只多一次判断。

## 探针（调试用，默认关）

设置页「电池与省电」→「调试：探针（记录谁在改档位，不改写）」。
打开后把每次档位写入/变化写进 `Settings.Global.hyperosglass_power_trace`（跨重启保留），
用于以后定位类似问题；正式版保持关闭。

## 发布

- `main` 提交 `de5ff64`，release `v3.26.0` + `OS4Themer-v3.26.0.apk`
- 本机已安装并验证：`拦下 PowerSaverProvider 改 POWER_SAVE_MODE_OPEN=0（记录 1）`

---

# 3.28.0（2026-12-13）只保留拦截，删掉一切主动写入与调试探针

## 行为

- **不再主动写任何系统档位**：`restore()` / `applyMode()` / `syncLowPower()` /
  `setPowerSaveModeEnabled()` 全部删除，模块不会去"设成性能模式"，只阻止系统改。
- 唯一的系统级动作是**丢弃**：`Settings$System/$Global` 的 put 入口里，
  非用户来源且与记录档位不同的写入直接吞掉（返回成功，settings 不变）。
- 用户来源判定：界面点击链路（Activity/Fragment/View）、`com.android.systemui` 进程、电池页在前台。

## 删掉的调试代码

- `PREFS_POWER_DEBUG_GUARD` / `sPowerProbe` / 设置页「调试：探针」开关；
- `trace()` / `rawMode()` / `stackSummary()` / `KEY_POWER_TRACE`；
- `ContentResolver.update/insert/delete` 探针与 `hookProviderWrites()`。

## 默认配置固化为本机当前值

`ALL_PREF_DEFAULTS` 按设备实测值更新（`pin_glass=false` 等），
`ALL_PREF_KEYS` 同步减到 25 项（去掉 `power_debug_guard`）。

## 验证

```
[省电保持] 拦下系统改 POWER_SAVE_MODE_OPEN=0（记录 1，来源 com.miui.securitycenter）
```

重启后省电模式（`0|0|1`）保持不变，全程无写回兜底。
