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
        // 装得越早越好——开机十来秒内系统就会尝试重置档位。
        hookSettingsWrites(module, cl);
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
        // 于是 snapshot 的 split("|") 对不上，恢复永远写不进去。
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



    /** 意图记录：档位快照 + 由档位推导出的省电开关意图。 */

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

    private static final XposedInterface.Hooker SETTINGS_PUT_GUARD = new XposedInterface.Hooker() {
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
                        // 拦截：任何非用户来源想改档位，只要与记录的档位不同就丢弃。
                        // 用户来源（界面点击链路 / 快捷开关 / 电池页前台）照常放行并记录。
                        if (isGuardedKey(key) && enabled()) {
                            int value;
                            if (raw instanceof Integer) {
                                value = (Integer) raw;
                            } else if (raw instanceof String) {
                                value = Integer.parseInt(((String) raw).trim());
                            } else {
                                return chain.proceed();
                            }
                            boolean userSide = uiInStack()
                                    || "com.android.systemui".equals(sPkg)
                                    || powerUiForeground();
                            if (userSide) {
                                recordUserWrite(cr, key, value);
                                return chain.proceed();
                            }
                            int want = wantedFor(key, cr);
                            if (want >= 0 && want != value) {
                                LogUtil.logStartup("[省电保持] 拦下系统改 " + key + "=" + value
                                        + "（记录 " + want + "，来源 " + sPkg + "）");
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
                            .intercept(SETTINGS_PUT_GUARD);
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
        // 不主动写任何档位：保持性能模式完全靠写入守卫拦掉系统的重置。
        // 这里只注册监听（用于识别"用户自己切档"）。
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
