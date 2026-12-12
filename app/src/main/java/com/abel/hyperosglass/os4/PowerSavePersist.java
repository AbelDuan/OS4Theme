package com.abel.hyperosglass.os4;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 电池模式（性能 / 均衡 / 省电）重启保持 —— v3.25.0 重写。
 *
 * <h2>要解决的问题（用户 2026-12-13 原话）</h2>
 * 「重启手机后设置什么性能模式都给我换成了省电模式。我要的是避免系统在重启后覆盖我之前
 * 设置的性能模式，不是要你一直强制覆盖。」
 *
 * <h2>v3.24.1 为什么会锁死</h2>
 * 那个版本把「与快照（上次记录）相反的档位写入」一律当成系统复位直接吞掉：
 *
 * <pre>
 * [省电保持] 拦下 com.android.settings 写 POWER_PERFORMANCE_MODE_OPEN=1（意图 0）
 * </pre>
 *
 * 而「谁在写」是靠 {@code powerUiForeground()} 判断的，它要求电池页在前台；可设置进程
 * 里 {@code getRunningTasks} 经常返回 null（没有 REAL_GET_TASKS），于是**用户自己的切换
 * 也被判成系统复位**。只要快照里残留「省电」，之后切什么都写不进去、还会被顶回省电 ——
 * 表现就是「设什么都变省电」。
 *
 * <h2>现在的模型（只管开机那一下，之后完全不干预）</h2>
 * <ol>
 *   <li><b>意图 = 用户最后一次落定的档位</b>，存在 {@code hyperosglass_power_mode_snapshot}。
 *       任何落定后的合法档位变化，只要判定为用户操作（电池页 / 快捷开关在前台，或判不出来）
 *       就更新它。</li>
 *   <li><b>开机窗口</b>（本进程启动后 {@link #BOOT_WINDOW_MS}）内，系统把档位改成与意图不同的值
 *       → 写回意图，并把 {@code low_power} 对齐。这是唯一会「覆盖」的地方。</li>
 *   <li><b>窗口之外完全不写</b>：不看、不顶、不记录「用户没做过的」变化。用户切什么就是什么。</li>
 *   <li>写入守卫只在开机窗口内、且判明是非用户进程的相反写入时生效；判不出前台就当用户，
 *       绝不再吞掉用户的切换。</li>
 * </ol>
 */
final class PowerSavePersist {

    /** 开机保护窗口：本进程启动后的这段时间才算「开机」。窗口一过完全放手。 */
    private static final long BOOT_WINDOW_MS = 180_000L;

    /** 开机窗口内的恢复时刻（相对 install）。PowerManagerService 早期可能没就绪，分几次做。 */
    private static final long[] RESTORE_AT_MS = {8_000L, 25_000L, 50_000L};
    /** 调试模式的恢复时刻：多几次，方便观察系统第几次把它改掉。 */
    private static final long[] RESTORE_AT_MS_DEBUG = {8_000L, 20_000L, 45_000L, 90_000L};

    /** 切档是逐键写入，要等它落定再判，否则会把中间态 0|0|0 / 1|1 当成结果。 */
    private static final long SETTLE_DELAY_MS = 1_200L;

    /** 取 Application 的最多尝试次数：onPackageLoaded 时 Application 未必已经创建。 */
    private static final int CONTEXT_RETRY = 5;
    private static final long CONTEXT_RETRY_MS = 1_000L;

    private static volatile boolean sInstalled = false;
    private static volatile boolean sHooked = false;
    /** 本进程的 Application（省电服务 / 设置 / 系统界面各自一份）。 */
    private static volatile Context sCtx;
    /** 本进程 install 的时刻：界定「开机窗口」。 */
    private static volatile long sInstallAt = 0L;
    /** 当前进程包名，用来区分是哪个进程在写。 */
    private static volatile String sPkg;
    private static volatile XposedModule sModule;
    /** 落定裁决的令牌：每次变化自增，只有最后一次排队的那次才执行。 */
    private static volatile int sSettleToken = 0;
    /** 模块自己写回三键的时刻：这段时间内的变化是我们造成的，不能再拿来裁决/记录。 */
    private static volatile long sSelfWriteAt = 0L;

    private PowerSavePersist() {
    }

    /** 由 {@link MainHook#onPackageLoaded} / {@link MainHook#onSystemServerStarting} 调用。 */
    static void install(XposedModule module, ClassLoader cl, String pkg) {
        if (module == null) {
            return;
        }
        sModule = module;
        if (pkg != null) {
            sPkg = pkg;
        }
        // 钩子本身不做任何判断、也不改行为，只在真正发生 settings 写入时回调一次；
        // 装得越早越好——开机后 1~2 秒内的写入往往发生在配置读出来之前。
        hookSettingsWrites(module, cl);
        hookProviderWrites(module);
        if (sInstalled) {
            return;
        }
        sInstalled = true;
        sInstallAt = android.os.SystemClock.elapsedRealtime();
        Handler main = new Handler(Looper.getMainLooper());
        waitContext(main, CONTEXT_RETRY);
    }

    private static boolean enabled() {
        return MainHook.sPowerSavePersist.get();
    }

    /** 还在开机窗口里吗？ */
    private static boolean inBootWindow() {
        long at = sInstallAt;
        if (at <= 0L) {
            return true;
        }
        return android.os.SystemClock.elapsedRealtime() - at < BOOT_WINDOW_MS;
    }

    // ───────────────────────── 档位读写 ─────────────────────────

    private static final String[] MODE_KEYS = {
            Constants.SETTING_PERF_MODE,
            Constants.SETTING_BALANCED_MODE,
            Constants.SETTING_SAVE_MODE
    };

    /** 三个键的原始字符串（不补默认值）：整行为空时返回 "null|null|null"，用来区分"被写 0"和"被删掉"。 */
    private static String rawMode(ContentResolver cr) {
        return Settings.System.getString(cr, Constants.SETTING_PERF_MODE) + "|"
                + Settings.System.getString(cr, Constants.SETTING_BALANCED_MODE) + "|"
                + Settings.System.getString(cr, Constants.SETTING_SAVE_MODE);
    }

    /** 三个电源模式键的当前值，形如 {@code "1|0|0"}（性能|均衡|省电）。 */
    private static String readMode(ContentResolver cr) {
        return Settings.System.getInt(cr, Constants.SETTING_PERF_MODE, 0) + "|"
                + Settings.System.getInt(cr, Constants.SETTING_BALANCED_MODE, 0) + "|"
                + Settings.System.getInt(cr, Constants.SETTING_SAVE_MODE, 0);
    }

    /**
     * 把一串键值规范成合法档位。
     *
     * <p>HyperOS 的「均衡」= 三个键全 0（电池页点均衡只把 {@code POWER_SAVE_MODE_OPEN} 清掉），
     * 所以合法档位是「全 0」或「恰好一个 1」；{@code 1|1} 这类矛盾态返回 null，等它落定。
     */
    private static String normalizeMode(String now) {
        if (now == null) {
            return null;
        }
        String v = now.trim();
        // 兼容 3.25.0 写坏的历史值（"001" 这种没分隔符的形态）
        if (v.length() == 3 && v.indexOf('|') < 0) {
            v = v.charAt(0) + "|" + v.charAt(1) + "|" + v.charAt(2);
        }
        String[] a = v.split("\\|");
        if (a.length != 3) {
            return null;
        }
        int ones = 0;
        int idx = -1;
        for (int i = 0; i < 3; i++) {
            if ("1".equals(a[i])) {
                ones++;
                idx = i;
            }
        }
        if (ones == 0) {
            return "0|0|0";
        }
        if (ones > 1) {
            return null;
        }
        char[] out = {'0', '0', '0'};
        out[idx] = '1';
        // 注意：必须保留分隔符。3.25.0 这里写成 new String(out) 得到 "001"，
        // 于是 applyMode / snapshot 的 split("|") 全部对不上，恢复永远写不进去。
        return "" + out[0] + "|" + out[1] + "|" + out[2];
    }

    /** 记录下来的档位（用户最后一次选择）；没有记录返回 null。 */
    private static String snapshot(ContentResolver cr) {
        try {
            String s = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
            return normalizeMode(s);
        } catch (Throwable th) {
            return null;
        }
    }

    /** 把档位写进三个键（全量），返回是否真的改过。 */
    private static boolean applyMode(ContentResolver cr, String mode) {
        String norm = normalizeMode(mode);
        if (norm == null) {
            return false;
        }
        String[] parts = norm.split("\\|");
        boolean changed = false;
        for (int i = 0; i < 3; i++) {
            int want = "1".equals(parts[i]) ? 1 : 0;
            if (Settings.System.getInt(cr, MODE_KEYS[i], 0) != want) {
                Settings.System.putInt(cr, MODE_KEYS[i], want);
                changed = true;
            }
        }
        if (changed) {
            // 这三笔是我们自己写的，随后的 ContentObserver 回调不能再拿去裁决或记录，
            // 否则各进程会互相把中间态记成「用户切的」。
            sSelfWriteAt = android.os.SystemClock.elapsedRealtime();
        }
        return changed;
    }

    /**
     * 让 AOSP 省电开关跟档位一致。
     *
     * <p>只调 {@code setPowerSaveModeEnabled} 不落 {@code low_power} 不算数：框架读到
     * {@code low_power=0} 会再把省电关掉，所以写键才是规范入口。
     */
    private static void syncLowPower(ContentResolver cr, String mode) {
        if (cr == null || mode == null) {
            return;
        }
        boolean wantsSave = "0|0|1".equals(mode);
        Context ctx = sCtx;
        PowerManager pm = ctx == null ? null : (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        try {
            int cur = Settings.Global.getInt(cr, Constants.SETTING_LOW_POWER, 0);
            if (wantsSave) {
                if (cur == 0) {
                    Settings.Global.putInt(cr, Constants.SETTING_LOW_POWER, 1);
                }
                if (pm != null && !pm.isPowerSaveMode()) {
                    setPowerSave(pm, true);
                }
            } else {
                if (cur == 1) {
                    Settings.Global.putInt(cr, Constants.SETTING_LOW_POWER, 0);
                }
                if (pm != null && pm.isPowerSaveMode()) {
                    setPowerSave(pm, false);
                }
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 同步省电开关失败: " + th);
        }
    }

    /** 意图记录：档位快照 + 由档位推导出的省电开关意图。 */
    /**
     * 探针记录：追加一行到 Settings.Global 的私有键里（跨重启保留），
     * 格式 {@code HH:mm:ss 内容 @进程 <- 调用栈}。只读观察，不改任何系统状态。
     */
    private static void trace(ContentResolver cr, String what, String from, String stack) {
        if (cr == null) {
            return;
        }
        try {
            String old = Settings.Global.getString(cr, Constants.KEY_POWER_TRACE);
            StringBuilder sb = new StringBuilder(old == null ? "" : old);
            sb.append(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                            .format(new java.util.Date()))
                    .append(' ').append(what)
                    .append(" @").append(from)
                    .append(" <- ").append(stack)
                    .append('\n');
            String s = sb.toString();
            if (s.length() > 6000) {
                s = s.substring(s.length() - 6000);
            }
            Settings.Global.putString(cr, Constants.KEY_POWER_TRACE, s);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电探针] 写入 trace 失败: " + th);
        }
    }

    private static void recordIntent(ContentResolver cr, String mode) {
        String old = snapshot(cr);
        if (mode == null || mode.equals(old)) {
            return;
        }
        try {
            Settings.Global.putString(cr, Constants.KEY_POWER_MODE_SNAPSHOT, mode);
            Settings.Global.putInt(cr, Constants.KEY_POWER_SAVE_WANT, "0|0|1".equals(mode) ? 1 : 0);
            LogUtil.logStartup("[省电保持] 记录档位 " + old + " -> " + mode + "（" + sPkg + "）");
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 记录档位失败: " + th);
        }
    }

    // ───────────────────────── 谁在写 ─────────────────────────

    /** 前台包名；200ms 内复用，避免频繁 IPC。查不到返回 null。 */
    private static volatile String sTopPkg;
    private static volatile long sTopAt = 0L;

    private static String topPackage() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - sTopAt < 200L) {
            return sTopPkg;
        }
        String pkg = null;
        try {
            Context ctx = sCtx;
            if (ctx != null) {
                android.app.ActivityManager am = (android.app.ActivityManager)
                        ctx.getSystemService(Context.ACTIVITY_SERVICE);
                if (am != null) {
                    java.util.List<android.app.ActivityManager.RunningTaskInfo> tasks =
                            am.getRunningTasks(1);
                    if (tasks != null && !tasks.isEmpty() && tasks.get(0).topActivity != null) {
                        pkg = tasks.get(0).topActivity.getPackageName();
                    }
                }
            }
        } catch (Throwable th) {
            LogUtil.logAlwaysOnce("topPkgFailed", "[省电保持] 取前台包名失败: " + th);
        }
        sTopPkg = pkg;
        sTopAt = now;
        return pkg;
    }

    /**
     * 这次修改是用户在做吗？
     *
     * <p>关键约定：**判不出来就当是用户**（返回 true）。上一版把「判不出来」当系统复位，
     * 于是设置进程里 {@code getRunningTasks} 拿不到栈时，用户的切换被当成系统写而吞掉，
     * 这就是「设什么都变省电」的直接原因。宁可少拦一次，也不吞用户的操作。
     */
    private static boolean isUserGesture() {
        String pkg = sPkg;
        // 快捷开关（控制中心）只有用户点才会写这些键
        if ("com.android.systemui".equals(pkg)) {
            return true;
        }
        String top = topPackage();
        if (top == null) {
            return true;
        }
        return "com.miui.securitycenter".equals(top)      // 电池页 PowerMainActivity
                || "com.android.settings".equals(top)
                || "com.android.systemui".equals(top)
                || "miui.systemui.plugin".equals(top);
    }

    /**
     * 开机窗口内的「用户确实在切档」证据。
     *
     * <p>窗口内要保守：只有前台确实是电源相关界面（电池页 / 设置 / 快捷中心），
     * 或者 5 秒内有过一次被守卫记下的用户写入，才认为用户在操作；其它一律当系统复位处理，
     * 这样重启后的第一次档位校正不会被系统悄悄改写。
     */
    /**
     * 「用户确实在切档」的证据 —— 供观察者（settle）使用。
     *
     * <p>只认一个信号：**写入守卫在真正执行 put 的进程里放行用户操作时打的时间戳**
     * （{@link Constants#KEY_POWER_MODE_AT}）。守卫那边能可靠区分「界面点击链路 / 快捷开关 /
     * 电池页在前台」和「系统策略线程」，观察者这边做不到 ——
     * 3.25.2 就是因为拿「当前进程是 systemui」「前台是某一个包」当证据，
     * 把系统写入和中间态记成了用户选择，快照被改成 0|0|0，重启后就恢复错档位。
     */
    private static boolean userEvidence(ContentResolver cr) {
        long at = lastUserWriteAt(cr);
        return at > 0 && System.currentTimeMillis() - at < 10_000L;
    }

    // ───────────────────────── 变化 → 落定 → 裁决 ─────────────────────────

    private static void onModeChanged(ContentResolver cr) {
        try {
            if (!enabled()) {
                return;
            }
            final int token = ++sSettleToken;
            final ContentResolver resolver = cr;
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (token == sSettleToken) {
                        settle(resolver);
                    }
                }
            }, SETTLE_DELAY_MS);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 变化处理失败: " + th);
        }
    }

    /**
     * 落定后的裁决。
     *
     * <pre>
     * 窗口内 + 非用户   → 系统复位：写回上次档位（唯一会覆盖的地方）
     * 用户操作          → 记成新的档位，什么都不写
     * 窗口外 + 判不出   → 静默（不干预、也不改记录）
     * </pre>
     */
    private static void settle(ContentResolver cr) {
        try {
            String cur = readMode(cr);
            String norm = normalizeMode(cur);
            if (norm == null) {
                return;   // 还在中间态，等下一次变化
            }
            String snap = snapshot(cr);
            if (norm.equals(snap)) {
                return;   // 和记录一致，无需处理
            }
            if (snap == null) {
                // 第一次运行还没有记录：把当前档位当成起点
                recordIntent(cr, norm);
                return;
            }
            if (MainHook.sPowerProbe.get()) {
                // 探针模式：只记录，一个字都不写回。
                // raw 用来区分「被写成 0」和「整行被删掉回落默认」——两者读数都是 0，但 raw 一个是 "0"、一个是 "null"。
                trace(cr, "档位 " + snap + " -> " + norm + " raw=" + rawMode(cr), sPkg, "observer");
                return;
            }
            // 正式版：只记录用户的选择，绝不写回。
            // 系统复位只会把 1 清零，不会产生新的 1，所以「出现一个新的 1」可以认定是用户切的；
            // 均衡（全 0）与系统复位同形，只有电池页在前台时才算用户选择。
            if (!"0|0|0".equals(norm)) {
                recordIntent(cr, norm);
                return;
            }
            if (batteryPageForeground()) {
                recordIntent(cr, norm);
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 落定裁决失败: " + th);
        }
    }

    // ───────────────────────── 写入守卫（源头拦截） ─────────────────────────

    /**
     * 这次写入是不是由界面操作引起的？
     *
     * <p>这是「用户 vs 系统」最可靠的一条判据：用户切档一定从 Activity / Fragment / View 的
     * 点击链路进来，系统覆盖则来自策略线程、Receiver、Handler。它不依赖
     * {@code getRunningTasks} 这类需要权限的接口，所以在设置进程里也不会失灵。
     */
    private static boolean uiInStack() {
        try {
            for (StackTraceElement e : new Throwable().getStackTrace()) {
                String c = e.getClassName();
                if (c == null) {
                    continue;
                }
                if (!(c.startsWith("com.miui.powercenter.")
                        || c.startsWith("com.android.settings.")
                        || c.startsWith("com.android.systemui.")
                        || c.startsWith("com.miui.securitycenter."))) {
                    continue;
                }
                String simple = c.substring(c.lastIndexOf('.') + 1);
                if (simple.endsWith("Activity") || simple.endsWith("Fragment")
                        || simple.endsWith("Preference") || simple.endsWith("Controller")
                        || simple.endsWith("View") || simple.endsWith("Adapter")
                        || simple.endsWith("Dialog") || simple.endsWith("Button")
                        || simple.endsWith("Tile") || simple.endsWith("Slider")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 调用栈摘要（归因用）：跳过本类和 Settings 的框架帧，取前 6 帧。 */
    private static String stackSummary() {
        StringBuilder sb = new StringBuilder();
        try {
            String self = PowerSavePersist.class.getName();
            int n = 0;
            for (StackTraceElement e : new Throwable().getStackTrace()) {
                String c = e.getClassName();
                if (c == null || c.equals(self)
                        || c.startsWith("android.provider.Settings")
                        || c.startsWith("android.os.Handler")
                        || c.startsWith("android.os.Looper")) {
                    continue;
                }
                if (n++ >= 6) {
                    break;
                }
                sb.append(c).append('#').append(e.getMethodName()).append(" <- ");
            }
        } catch (Throwable ignored) {
        }
        return sb.toString();
    }

    /** 电池页（安全中心 PowerMainActivity）是否在前台：正式版用来判断「均衡」是不是用户点的。 */
    private static boolean batteryPageForeground() {
        return "com.miui.securitycenter".equals(topPackage());
    }

    /** 电池页 / 设置 / 快捷中心是否在前台（powerkeeper 才有权限拿任务栈）。 */
    private static boolean powerUiForeground() {
        String top = topPackage();
        return "com.miui.securitycenter".equals(top)
                || "com.android.settings".equals(top)
                || "com.android.systemui".equals(top);
    }

    /** 低电量（≤20%）：这时系统自动打开省电是正常行为，不能拦。 */
    private static boolean lowBattery() {
        try {
            Context ctx = sCtx;
            if (ctx == null) {
                return false;
            }
            android.content.Intent it = ctx.registerReceiver(null,
                    new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (it == null) {
                return false;
            }
            int level = it.getIntExtra("level", -1);
            int scale = it.getIntExtra("scale", 100);
            return level >= 0 && scale > 0 && level * 100 / scale <= 20;
        } catch (Throwable th) {
            return false;
        }
    }

    /** 用户刚写过的时间戳（跨进程，读 Settings.Global）。 */
    private static long lastUserWriteAt(ContentResolver cr) {
        try {
            return Settings.Global.getLong(cr, Constants.KEY_POWER_MODE_AT, 0L);
        } catch (Throwable th) {
            return 0L;
        }
    }

    private static void recordUserWrite(ContentResolver cr, String key, int value) {
        try {
            Settings.Global.putLong(cr, Constants.KEY_POWER_MODE_AT, System.currentTimeMillis());
            if (Constants.SETTING_LOW_POWER.equals(key)) {
                Settings.Global.putInt(cr, Constants.KEY_POWER_SAVE_WANT, value != 0 ? 1 : 0);
                return;
            }
            // 档位是逐键写入的，落定前会经过 0|0|0 / 1|1 这类中间态。
            // 等 1.2 秒再读一次当前值记下来 —— 只有守卫（真正执行 put 的那个进程、判明了是界面操作）
            // 才允许写「用户档位」，观察者一律不记录，避免把系统改写或中间态记成用户选择。
            scheduleCapture(cr, SETTLE_DELAY_MS);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 记录用户写入失败: " + th);
        }
    }

    /** 落定后把当前档位记成用户意图。多次写入只留最后一次（token 递增）。 */
    private static void scheduleCapture(final ContentResolver cr, long delay) {
        final int token = ++sCaptureToken;
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (token != sCaptureToken) {
                    return;
                }
                try {
                    String norm = normalizeMode(readMode(cr));
                    if (norm != null) {
                        recordIntent(cr, norm);
                    }
                } catch (Throwable th) {
                    LogUtil.logAlways("[省电保持] 记录档位失败: " + th);
                }
            }
        }, delay);
    }

    private static volatile int sCaptureToken = 0;

    private static boolean isGuardedKey(String key) {
        return Constants.SETTING_PERF_MODE.equals(key)
                || Constants.SETTING_BALANCED_MODE.equals(key)
                || Constants.SETTING_SAVE_MODE.equals(key);
    }

    /** 某个档位键「上次记录的意图值」；-1 = 没有记录。 */
    private static int wantedFor(String key, ContentResolver cr) {
        String snap = snapshot(cr);   // 已经是 "perf|balanced|saver" 形态
        if (snap == null) {
            return -1;
        }
        String[] parts = snap.split("\\|");
        if (parts.length != 3) {
            return -1;
        }
        int idx = Constants.SETTING_PERF_MODE.equals(key) ? 0
                : Constants.SETTING_BALANCED_MODE.equals(key) ? 1 : 2;
        return "1".equals(parts[idx]) ? 1 : 0;
    }

    /**
     * 写入守卫：把「系统自己改档位」的那笔写直接吞掉。
     *
     * <p>这正是用户要的「hook 住系统覆盖点」：不在事后抢，而是在写入发生的这一刻让它不落地，
     * 调用方（省电服务 / 框架）以为写成功了，界面因此不会先变成省电再被改回来。
     *
     * <p>判定顺序：
     * <ol>
     *   <li>界面栈（Activity/Fragment/View 点击链路）、快捷中心、电池页前台 → 用户在切档，
     *       放行并记录为新的档位；</li>
     *   <li>否则视为系统覆盖；写的是与记录档位相反的值 → 直接丢掉；</li>
     *   <li>{@code low_power} 单独处理：电量 ≤20% 时系统自动省电放行，其余与意图相反的
     *       写入也丢掉（这就是「开机后被打开省电」的来源）。</li>
     * </ol>
     */
    /**
     * 调用方是电池页的 PowerSaverProvider 吗？
     *
     * <p>2026-12-13 实测：开机十来秒后 `com.miui.powercenter.powersaver.PowerSaverProvider.q()`
     * 会执行到 "Close power save mode" 分支，直接 `Settings.System.putInt(cr, "POWER_SAVE_MODE_OPEN", 0)`，
     * 三键于是回到 0|0|0（均衡）。这是「开机后档位被重置」的真正写入点。
     */
    private static boolean fromPowerSaverProvider() {
        try {
            for (StackTraceElement e : new Throwable().getStackTrace()) {
                String c = e.getClassName();
                if (c != null && c.contains("powercenter.powersaver.PowerSaverProvider")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static final XposedInterface.Hooker SETTINGS_PUT_PROBE = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) throws Throwable {
            try {
                java.util.List<Object> args = chain.getArgs();
                if (args.size() >= 3
                        && args.get(0) instanceof ContentResolver
                        && args.get(1) instanceof String) {
                    String key = (String) args.get(1);
                    if (Constants.SETTING_LOW_POWER.equals(key) || isGuardedKey(key)) {
                        ContentResolver cr = (ContentResolver) args.get(0);
                        Object raw = args.get(2);
                        if (MainHook.sPowerProbe.get()) {
                            trace(cr, key + "=" + raw, sPkg, stackSummary());
                        }
                        // 定向拦截：PowerSaverProvider 想改档位，且与用户记录的档位相反 → 丢弃。
                        // 它「打开省电」的方向不受影响（那本来就是用户/低电量的合理行为）。
                        if (isGuardedKey(key) && enabled() && fromPowerSaverProvider()) {
                            int value;
                            if (raw instanceof Integer) {
                                value = (Integer) raw;
                            } else if (raw instanceof String) {
                                value = Integer.parseInt(((String) raw).trim());
                            } else {
                                return chain.proceed();
                            }
                            int want = wantedFor(key, cr);
                            if (want >= 0 && want != value) {
                                LogUtil.logStartup("[省电保持] 拦下 PowerSaverProvider 改 " + key
                                        + "=" + value + "（记录 " + want + "）");
                                return raw instanceof Integer ? Boolean.TRUE : String.valueOf(want);
                            }
                        }
                    }
                }
            } catch (Throwable th) {
                LogUtil.logAlways("[省电探针] 处理失败: " + th);
            }
            return chain.proceed();
        }
    };

    /**
     * 探针第二段：`ContentResolver.update/insert/delete`。
     *
     * <p>settings 的写入除了 {@code Settings$System.put*} 这条，还有直接拿 ContentValues
     * 写 {@code content://settings/...} 的路径；后者完全绕开 Settings 类的静态方法，
     * 3.25.7 之前就是这么漏掉的。
     */
    private static final XposedInterface.Hooker PROVIDER_PROBE = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) throws Throwable {
            try {
                if (MainHook.sPowerProbe.get()) {
                    java.util.List<Object> args = chain.getArgs();
                    if (!args.isEmpty() && args.get(0) instanceof Uri) {
                        Uri uri = (Uri) args.get(0);
                        String u = uri == null ? "" : uri.toString();
                        if (u.contains("settings/system") || u.contains("settings/global")) {
                            String vals = args.size() > 1 ? String.valueOf(args.get(1)) : "";
                            Context ctx = sCtx;
                            if (ctx != null) {
                                trace(ctx.getContentResolver(),
                                        "provider " + u + " " + vals, sPkg, stackSummary());
                            }
                        }
                    }
                }
            } catch (Throwable th) {
                LogUtil.logAlways("[省电探针] provider 记录失败: " + th);
            }
            return chain.proceed();
        }
    };

    static void hookProviderWrites(XposedModule module) {
        if (sProviderHooked || module == null) {
            return;
        }
        sProviderHooked = true;
        int n = 0;
        for (Method m : ContentResolver.class.getDeclaredMethods()) {
            String name = m.getName();
            Class<?>[] pt = m.getParameterTypes();
            if (pt.length < 2 || pt[0] != Uri.class) {
                continue;
            }
            if ("update".equals(name) || "insert".equals(name) || "delete".equals(name)) {
                module.hook(m).setId("probeProvider_" + name + "_" + pt.length)
                        .intercept(PROVIDER_PROBE);
                n++;
            }
        }
        LogUtil.logStartup("[省电探针] ContentResolver 写入探针: " + n + " 个入口 (pkg=" + sPkg + ")");
    }

    private static volatile boolean sProviderHooked = false;

    static void hookSettingsWrites(XposedModule module, ClassLoader cl) {
        if (sHooked || module == null) {
            return;
        }
        sHooked = true;
        int n = 0;
        for (String cls : new String[]{"android.provider.Settings$Global",
                "android.provider.Settings$System"}) {
            try {
                Class<?> c = Class.forName(cls, false, cl);
                for (Method m : c.getDeclaredMethods()) {
                    String name = m.getName();
                    Class<?>[] pt = m.getParameterTypes();
                    // 所有写入入口：putInt / putString / putIntForUser / putStringForUser，
                    // 以及 Android 10+ 带 tag 的 putInt(cr, key, value, tag) 这类 4 参重载。
                    // 统一条件：前两个参数是 (ContentResolver, String)，第三个是值。
                    if (!name.startsWith("put") || pt.length < 3
                            || pt[0] != ContentResolver.class || pt[1] != String.class) {
                        continue;
                    }
                    if (pt[2] != int.class && pt[2] != String.class) {
                        continue;   // putLong/putFloat 的值类型不认识，交给其它路径
                    }
                    module.hook(m).setId("guard_" + name + "_" + pt.length + "_" + c.getSimpleName())
                            .intercept(SETTINGS_PUT_PROBE);
                    n++;
                }
            } catch (Throwable th) {
                LogUtil.logAlways("[省电保持] hook " + cls + " 失败: " + th);
            }
        }
        LogUtil.logStartup("[省电保持] settings 写入守卫: " + n + " 个入口 (pkg=" + sPkg + ")");
    }

    // ───────────────────────── 启动与恢复 ─────────────────────────

    private static void waitContext(final Handler main, final int left) {
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                Context ctx = appContext();
                if (ctx == null) {
                    if (left > 0) {
                        waitContext(main, left - 1);
                    } else {
                        LogUtil.logAlways("[省电保持] 拿不到 Application，本次不恢复");
                    }
                    return;
                }
                start(ctx, main);
            }
        }, CONTEXT_RETRY_MS);
    }

    private static void start(Context ctx, final Handler main) {
        sCtx = ctx.getApplicationContext();
        final ContentResolver cr = sCtx.getContentResolver();
        LogUtil.logStartup("[省电保持] 启动 pkg=" + sPkg + " 当前档位=" + readMode(cr)
                + " 记录=" + snapshot(cr) + " 窗口=" + (inBootWindow() ? "开机内" : "已过"));
        try {
            ContentObserver observer = new ContentObserver(main) {
                @Override
                public void onChange(boolean selfChange) {
                    onModeChanged(cr);
                }

                @Override
                public void onChange(boolean selfChange, Uri uri) {
                    onModeChanged(cr);
                }
            };
            for (String key : MODE_KEYS) {
                cr.registerContentObserver(
                        Uri.parse("content://settings/system/" + key), false, observer);
            }
            cr.registerContentObserver(
                    Uri.parse("content://settings/global/" + Constants.SETTING_LOW_POWER),
                    false, observer);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 注册监听失败: " + th);
        }
        // 开机窗口内先对齐一次（此时系统可能已经把省电打开、档位清掉）
        restore(cr);
        scheduleRestore(cr, main, 0);
    }

    /** 开机恢复：窗口内按记录档位校正，窗口外什么都不做。 */
    private static void restore(ContentResolver cr) {
        if (!enabled()) {
            return;
        }
        if (MainHook.sPowerProbe.get()) {
            return;   // 探针模式只观察，不写任何档位
        }
        if (!inBootWindow()) {
            return;
        }
        try {
            String snap = snapshot(cr);
            if (snap == null) {
                return;   // 没有记录就不猜（也不写任何东西）
            }
            String cur = readMode(cr);
            if (!snap.equals(cur)) {
                LogUtil.logStartup("[省电保持] 开机恢复档位 " + cur + " -> " + snap);
                applyMode(cr, snap);
            }
            syncLowPower(cr, snap);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 恢复异常: " + th);
        }
    }

    private static void scheduleRestore(final ContentResolver cr, final Handler main, final int attempt) {
        final long[] plan = MainHook.sPowerProbe.get() ? RESTORE_AT_MS_DEBUG : RESTORE_AT_MS;
        if (attempt >= plan.length) {
            return;
        }
        long delay = plan[attempt] - (attempt == 0 ? 0L : plan[attempt - 1]);
        if (delay < 0L) {
            delay = 0L;
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                restore(cr);
                scheduleRestore(cr, main, attempt + 1);
            }
        }, delay);
    }

    /** 反射调用 {@code PowerManager.setPowerSaveModeEnabled(boolean)}（@SystemApi，需 DEVICE_POWER）。 */
    private static boolean setPowerSave(PowerManager pm, boolean on) {
        try {
            Method m = PowerManager.class.getDeclaredMethod("setPowerSaveModeEnabled", boolean.class);
            m.setAccessible(true);
            m.invoke(pm, on);
            return true;
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] setPowerSaveModeEnabled(" + on + ") 失败: " + th);
            return false;
        }
    }

    /** 反射取当前进程的 Application。 */
    private static Context appContext() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Method cur = at.getDeclaredMethod("currentApplication");
            cur.setAccessible(true);
            Object app = cur.invoke(null);
            if (app instanceof Context) {
                return (Context) app;
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] currentApplication 失败: " + th);
        }
        return null;
    }
}
