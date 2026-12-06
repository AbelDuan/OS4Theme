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
