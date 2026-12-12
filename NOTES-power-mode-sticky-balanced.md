# 省电档位被系统顶回均衡：拦截式修法（3.24.1，2026-12-12 实测）

## 用户要求

「开机保持上次的省电 / 性能，过一会儿被系统重置 —— 要做的不是追着写回去，而是阻止系统重置。」

## 关键事实（真机实测，非推测）

1. **均衡没有自己的键**：电池页点「均衡」只把 `POWER_SAVE_MODE_OPEN` 清 0，
   三个键变成 `0|0|0`。`POWER_BALANCED_MODE_OPEN` 不是均衡的标志。
2. **电池页在 `com.miui.securitycenter`**：
   `topResumedActivity=com.miui.securitycenter/com.miui.powercenter.PowerMainActivity`，
   它不在模块作用域，用户切档的那笔写入从模块钩子里看不见。
3. **`com.miui.powerkeeper` 持有 `REAL_GET_TASKS`**（`dumpsys package` 已确认），
   可以判断电池页是否在前台 —— 这是区分「人在切档」和「系统在复位」的可靠信号。

## 旧逻辑为什么必然回弹

| 缺陷 | 后果 |
| --- | --- |
| `normalizeMode()` 把 `0|0|0` 当无效态丢掉 | 用户的「均衡」识别不到，按旧意图顶回省电；也解释了早先快照怎么会是 `0|1|0` |
| `onGuardedChange()` 把任何来源的变化记成用户意图 | 系统写出的档位被锁成"用户选择" |
| `enforceIntent()` 只补 1、不清别人 | 状态变 `1|1`，界面按均衡渲染 |
| `SETTINGS_PUT_GUARD` 是空壳（三个分支全 `proceed()`） | 系统那笔复位照样落地，模块只能事后抢 |
| `isUserProcess/recordFromUser/hasNewOne/pastBootWindow/wantedFor` | 定义了没人调用 |

## 3.24.1 的改法

1. **写入守卫真正生效**：hook `Settings$Global/$System` 的
   `putInt / putIntForUser / putString / putStringForUser`（7 个点）；
   非用户进程写与意图相反的档位键 → **直接吞掉**（返回成功但 settings 不变）。
   `low_power` 不拦（低电量自动省电是正常行为）。
2. **均衡 = `0|0|0`** 认作合法档位，`normalizeMode` 返回它。
3. **归因靠前台**：`isUserProcess()` = systemui 恒真；settings / powerkeeper 需
   `powerUiForeground()`（前台是 `com.miui.securitycenter` 或 `com.android.settings`）。
4. **落定再判**：观察者看到变化后等 1.5s（`SETTLE_DELAY_MS`），
   电池页在前台 → 采纳为新意图；否则按意图**全量三元组**写回。
5. **档位是主、省电开关是从**：采纳非省电档位同步 `want=0`；
   启动与恢复时若档位不是省电，把遗留的省电关掉。
6. 删掉死代码（`hasNewOne` / `pastBootWindow` / `RECORD_QUIET_MS`）。

## 自检（每次进程启动跑一次，非用户进程）

```
[省电保持] settings 写入守卫: 7 (pkg=com.miui.powerkeeper)
[省电保持] 拦下 com.miui.powerkeeper 写 POWER_PERFORMANCE_MODE_OPEN=1（意图 0）
[省电保持] 自检 拦下系统写 POWER_PERFORMANCE_MODE_OPEN=1 -> 成功
```

## 实测验收

- 电池页点「均衡」→ `0|0|0`，快照 `0|0|1 -> 0|0|0`，界面停在均衡、不再回弹。
- 写一笔偏离意图的键 → 1.5s 后 `档位偏离意图 0|0|0 -> 0|0|1（全量写回）`。
- 60 秒观测稳定，无自发回弹。

## 注意

- 模块**没有注入 system_server**（`/proc/<ss>/maps` 无痕迹，`(system)` 日志里也没有本模块），
  所以 `BatterySaverStateMachine` 在 system_server 里改 `low_power` 拦不住，只走单向恢复。
  若要拦，需要先解决 system_server 注入，再在 `SettingsProvider` 层拦截。
- 装完必须重启 `com.miui.powerkeeper` + `com.android.systemui`（`killall`）才换 dex；
  改 APK 后还要把文件复制回 `modules_config.db` 里的旧 `apk_path`，否则 lspd 静默跳过。
- 超级省电（`超级省电`）是否复用这三个键未验证。

## 补一条（重启后实测，2026-12-12 14:17）

**只调 `PowerManager.setPowerSaveModeEnabled(true)` 不算数**：它只改运行时状态，不写
`Settings.Global.low_power`；框架读到 `low_power=0` 会把省电再关掉
（`dumpsys power` 显示 `Battery Saver is currently: OFF`）。这就是「开机恢复成功、
过一会儿又没了」的另一半原因。

3.24.1 改成写 `Settings.Global.low_power=1`（框架的规范入口）再补一次 API 调用；
关闭方向同理写 0。实测：`settings put global low_power 0` 之后 4 秒，
`low_power=1` 且 `Battery Saver is currently: ON`。

---

# 3.25.0（2026-12-13）：「设什么都变省电」的真根因与修法

## 现象

用户原话：「重启手机后设置什么性能模式都给我换成了省电模式。我要的是避免系统在重启后
覆盖我之前设置的性能模式，不是要你一直强制覆盖。」

## 真根因（logcat 实测）

```
12-13 02:43:58 I/[HyperOSGlass](20410): [省电保持] settings 写入守卫: 7 (pkg=com.android.settings)
12-13 02:43:58 I/[HyperOSGlass](20410): [省电保持] 拦下 com.android.settings 写 POWER_PERFORMANCE_MODE_OPEN=1（意图 0）
```

3.24.1 的写入守卫判「谁在写」靠 `powerUiForeground()`（`getRunningTasks(1)` 是否电池页）。
设置进程里这个调用经常拿不到栈（没有 REAL_GET_TASKS），返回 null →
`isUserProcess()` 恒 false → **用户的切换被当成系统复位直接吞掉**。
只要快照里残留 `0|0|1`（省电），之后切什么都被拦/被顶回，表现就是「设什么都变省电」。

第二个缺陷：`settle()` 窗口外也按「非电池页前台 = 系统」写回，等于全时段都在覆盖用户。

## 3.25.0 的模型

| 场景 | 行为 |
| --- | --- |
| 用户切档（电池页 / 控制中心 / 设置进程） | 落定 1.2s 后**记录为新档位**，不写回 |
| 开机窗口（本进程启动后 180s）内系统改写档位 | 有用户证据 → 记录；没有 → **写回上次档位**（唯一会覆盖的地方） |
| 开机窗口之外 | **完全不干预**：不写、不改记录 |
| 写入守卫 | 只在开机窗口内、非用户、且写入与记录相反时吞掉；判不出前台一律当用户放行 |

关键改动：
- `isUserGesture()`：**取不到前台包名时返回 true**（宁可少拦，绝不吞用户的切换）。
- 新增 `userEvidence()`：窗口内要「前台是电源界面 / 5s 内有用户写入」才算用户。
- 删除 `selfTest()`：它会主动往真实档位键写一笔做「验证」，本身就是一次脏写。
- 恢复只在窗口内做（8/20/45/90 秒），窗口后放手。

## 验收（不需要重启手机）

```bash
# 1. 窗口外切性能：必须保持，不再被顶回省电
settings put system POWER_PERFORMANCE_MODE_OPEN 1
sleep 3; settings get system POWER_PERFORMANCE_MODE_OPEN        # 期望 1
settings get global hyperosglass_power_mode_snapshot            # 期望 1|0|0

# 2. 模拟「重启后系统把档位清成均衡」：应当写回性能
settings put system POWER_PERFORMANCE_MODE_OPEN 0
am force-stop com.miui.powerkeeper    # 进程重启 → 进 180s 开机窗口
sleep 30
settings get system POWER_PERFORMANCE_MODE_OPEN                 # 期望 1

# 3. 档位记录进快照后，hard reboot 起来仍是性能
```

---

# 3.25.1（2026-12-13）：在系统覆盖点拦截，而不是事后抢

## 系统覆盖落在哪

HyperOS 的四档（性能/均衡/省电）在 UI 上就是三个 `Settings.System` 键，
省电再叠加 `Settings.Global.low_power`：

```
POWER_PERFORMANCE_MODE_OPEN
POWER_BALANCED_MODE_OPEN     ← 均衡其实不用它（全 0 即均衡）
POWER_SAVE_MODE_OPEN
Settings.Global.low_power
```

系统（powerkeeper 的策略刷新 / 开机校正 / settings 进程回填）改档位，最终都从
`android.provider.Settings$System/$Global` 的静态写入方法落地。这就是唯一的收口点。

## 现在的 hook（源头丢弃，不再事后抢）

在 **powerkeeper / settings / systemui / securitycenter** 四个进程里 hook：

```
Settings$System.put* / Settings$Global.put*
  putInt / putString / putIntForUser / putStringForUser
  以及 Android 10+ 带 tag 的 4 参重载 putInt(cr, key, value, tag)
```

判定：

| 条件 | 动作 |
| --- | --- |
| 调用栈里有 Activity/Fragment/View/Preference/Controller/Tile/Slider 等界面帧 | 用户在切档 → 放行并记录 |
| 当前进程是 `com.android.systemui`（快捷开关） | 用户在切档 → 放行并记录 |
| 电池页 / 设置 / 快捷中心在前台 | 用户在切档 → 放行并记录 |
| 以上都不是，且写入值与该键的记录相反 | **直接丢弃**（返回成功，settings 不变） |
| `low_power` 且电量 ≤20% | 放行（低电量自动省电是正常行为） |

日志会带出来源与调用栈，用来指认到底是谁在覆盖：

```
[省电保持] 拦下系统覆盖 POWER_SAVE_MODE_OPEN=1（记录 0，来源 com.miui.powerkeeper，栈 com.miui.powerkeeper.xxx#yyy <- ...）
```

## 作用域

`META-INF/xposed/scope.list` 增加 `com.miui.securitycenter`（电池页 PowerMainActivity 在这里），
安装后要在 LSPosed 里把「安全中心」也勾上，否则那个进程不会注入。

## 验收

```bash
# 1. 窗口外切性能：保持，不再回弹
settings put system POWER_PERFORMANCE_MODE_OPEN 1
sleep 3; settings get system POWER_PERFORMANCE_MODE_OPEN     # 1
settings get global hyperosglass_power_mode_snapshot          # 1|0|0

# 2. 模拟系统覆盖（shell 不算用户）：应被丢弃并打日志
settings put system POWER_SAVE_MODE_OPEN 1
sleep 1; settings get system POWER_SAVE_MODE_OPEN             # 期望 0
logcat -d | grep "拦下系统覆盖" | tail

# 3. 重启后仍按记录恢复（开机窗口内）
am force-stop com.miui.powerkeeper; sleep 30
settings get system POWER_PERFORMANCE_MODE_OPEN               # 期望 1
```

---

# 3.25.2（2026-12-13）：恢复写不进去的格式 bug（实测抓到）

## 现场日志（3.25.1 装上去之后）

```
[省电保持] 启动 pkg=com.miui.powerkeeper 当前档位=0|0|0 记录=001 窗口=开机内
[省电保持] 开机恢复档位 0|0|0 -> 001
[省电保持] 开机恢复档位 0|0|0 -> 001
```

恢复一直在跑、却始终没落地。原因是我重写 `normalizeMode()` 时把
`"" + a + "|" + b + "|" + c` 写成了 `new String(char[])`，得到 `"001"`：
`applyMode()` 里 `split("\\|")` 长度 1 → 直接 return false，一个键都没写。

## 修法

- `normalizeMode()` 恢复带分隔符的输出；
- 对历史脏值 `"001"` 做兼容（无分隔符的三字符自动补 `|`）；
- `wantedFor()` 补 `parts.length != 3` 保护。

## 同时确认到的事实

- 开机后三键就是 `0|0|0`（标准/均衡 = 全 0 = Settings 默认值），
  说明**有人显式把它们清了**，不是 UI 算错。
- 3.25.1 的守卫没打出「拦下系统覆盖」，是因为 `wantedFor()` 在 `"001"` 上越界/返回 -1，
  全部走了放行分支——所以还没抓到具体写入者。
- 3.25.2 里 `wantedFor()` 正常，守卫会打印 `拦下系统覆盖 <key>=<value>（来源 <pkg>，栈 <类#方法>）`，
  这就是「谁在重置」的直接证据。
