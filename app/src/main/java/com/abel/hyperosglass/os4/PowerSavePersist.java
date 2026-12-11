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
 * 让系统官方「省电模式」在重启后继续保持（v3.9.9）。
 *
 * <h2>现象</h2>
 * 用户重启前开着省电模式，重启完成后系统回到普通模式。
 *
 * <h2>根因</h2>
 * AOSP 的省电模式（BatterySaver）状态<b>不持久化</b>：它存在
 * {@code Settings.Global.low_power} 里，而 {@code PowerManagerService} 每次开机初始化都会把它
 * 复位成 0。MIUI / HyperOS 的省电服务（{@code com.miui.powerkeeper}）只保存「策略配置」，
 * 不保存「用户是否开着省电」这个瞬时状态。所以这是系统行为，不是配置丢失。
 *
 * <h2>解法</h2>
 * 自己记「用户的意图」，开机后由省电服务进程还原：
 * <ol>
 *   <li>在 {@code com.miui.powerkeeper} 进程里监听 {@code Settings.Global.low_power}；
 *       用户每次开/关省电，都把最终值写进私有键
 *       {@link Constants#KEY_POWER_SAVE_WANT}（同样放在 Settings.Global，跨重启可靠）；</li>
 *   <li>进程启动（= 开机）后延时恢复：若「意图 = 开」而当前 {@code isPowerSaveMode() = false}，
 *       反射调用 {@code PowerManager.setPowerSaveModeEnabled(true)} 重新打开。</li>
 * </ol>
 *
 * <p>为什么进程重启（非开机）不会误触发：那时 {@code low_power} 仍是 1、
 * {@code isPowerSaveMode()} 为 true，第 2 步直接返回。
 *
 * <p>为什么放在省电服务进程：它持有 {@code android.permission.DEVICE_POWER}
 * （{@code aapt dump badging PowerKeeper.apk} 已确认），是除 system_server 外唯一能直接
 * 调用该 API 的常驻进程；模块的 LSPosed 作用域本来就包含它。
 */
final class PowerSavePersist {

    /**
     * 恢复尝试时刻（毫秒，相对注册 observer 之后）。
     *
     * <p>开机早期 PowerManagerService 可能还没就绪，一次失败就放弃会让功能在整机重启后失效；
     * 这里按 0/12s/20s/40s/80s 连续尝试，覆盖「系统启动较慢」的情况。
     */
    private static final long[] RETRY_DELAYS = {0L, 12000L, 20000L, 40000L, 80000L, 160000L, 300000L, 600000L};
    /** 取 Application 的最多尝试次数：onPackageLoaded 时 Application 未必已经创建。 */
    private static final int CONTEXT_RETRY = 5;
    private static final long CONTEXT_RETRY_MS = 1000L;

    private static volatile boolean sInstalled = false;
    /** 省电服务进程的 Application，用来判断「变化发生时屏幕是否亮着」。 */
    private static volatile Context sCtx;
    /** 本进程里 install 的时刻：用来界定「开机早期」，软重启时 elapsedRealtime 不会归零。 */
    private static volatile long sInstallAt = 0L;

    private PowerSavePersist() {
    }

    /** 由 {@link MainHook#onPackageLoaded} 在 {@code com.miui.powerkeeper} 进程里调用。 */
    /**
     * 这次写入是不是从设置界面发出的。
     *
     * <p>开机时系统复位来自设置进程里的后台组件（栈里没有界面类），
     * 用户切档一定经过电池/省电页面，栈里能看到对应 Fragment/Activity。
     */
    private static boolean settingsUiInStack() {
        try {
            for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
                String c = e.getClassName();
                if (c == null || !c.startsWith("com.android.settings.")) {
                    continue;
                }
                String simple = c.substring(c.lastIndexOf('.') + 1);
                if (simple.endsWith("Fragment") || simple.endsWith("Activity")
                        || simple.endsWith("Preference") || simple.endsWith("Controller")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 变化处理（事件驱动，无轮询）。
     *
     * <p>核心约定：**只有「某个键从 0 变成 1」才更新意图**。
     * 系统复位永远是把 1 清零，不会产生新的 1，所以复位改不掉用户的选择；
     * 用户切到省电/性能时会写出新的 1，那一瞬间就是他的新意图。
     */
    private static void onGuardedChange(Context ctx, ContentResolver cr) {
        try {
            if (!MainHook.sPowerSavePersist.get()) {
                return;
            }
            String now = readMode(cr);
            String snap = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
            String normalized = normalizeMode(now);
            if (normalized != null && !normalized.equals(snap)) {
                Settings.Global.putString(cr, Constants.KEY_POWER_MODE_SNAPSHOT, normalized);
                LogUtil.logStartup("[省电保持] 记录电源模式 " + snap + " -> " + normalized);
            }
            int low = Settings.Global.getInt(cr, Constants.SETTING_LOW_POWER, 0);
            if (low == 1 && Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, -1) != 1) {
                Settings.Global.putInt(cr, Constants.KEY_POWER_SAVE_WANT, 1);
                LogUtil.logStartup("[省电保持] 记录省电意图 1");
            }
            enforceIntent(ctx, cr);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 变化处理失败: " + th);
        }
    }

    /** 上一次回写意图的时刻：回写自身会再触发一次 observer，用它避免自激。 */
    private static volatile long sLastEnforceAt = 0L;

    /**
     * 事件驱动地守住用户意图。
     *
     * <p>2026-12-11 定位：开机 10/20/30 秒恢复本身是成功的，但 HyperOS 的省电服务在开机之后
     * （以及之后每次策略刷新）会再把 {@code POWER_*_MODE_OPEN} / {@code low_power} 清零，
     * 30 秒窗口一过就没有任何兜底，用户重启后用一会儿就发现档位丢了。
     *
     * <p>这里只做一个方向：**意图为「开」而当前是「关」时写回**。
     * 系统自动省电（低电量时 0→1）不会被我们顶掉，用户手动关掉的那一档也不会被强行打开，
     * 因为那两种情况下意图本身已经是 0 / 1。
     */
    private static void enforceIntent(Context ctx, ContentResolver cr) {
        if (!MainHook.sPowerSavePersist.get()) {
            return;
        }
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - sLastEnforceAt < 1500L) {
            return;
        }
        boolean wrote = false;
        try {
            String snap = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
            if (snap != null) {
                String[] parts = snap.split("\\|");
                if (parts.length == 3) {
                    String[] keys = {Constants.SETTING_PERF_MODE,
                            Constants.SETTING_BALANCED_MODE, Constants.SETTING_SAVE_MODE};
                    for (int i = 0; i < 3; i++) {
                        if (!"1".equals(parts[i])) {
                            continue;
                        }
                        if (Settings.System.getInt(cr, keys[i], 0) != 1) {
                            Settings.System.putInt(cr, keys[i], 1);
                            wrote = true;
                            LogUtil.logStartup("[省电保持] 电源模式被复位，写回 " + keys[i] + "=1（快照 "
                                    + snap + "）");
                        }
                    }
                }
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 回写电源模式失败: " + th);
        }
        try {
            if (Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, 0) == 1
                    && Settings.Global.getInt(cr, Constants.SETTING_LOW_POWER, 0) == 0) {
                PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isPowerSaveMode() && setPowerSave(pm, true)) {
                    wrote = true;
                    LogUtil.logStartup("[省电保持] 省电被系统复位，重新打开");
                }
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 回写省电失败: " + th);
        }
        if (wrote) {
            sLastEnforceAt = now;
        }
    }

    /**
     * 把当前三键规范成「互斥的唯一档位」。
     *
     * <p>HyperOS 会写出 {@code 1|1|0} 这种互相矛盾的状态（系统自己也没守住），
     * 只有「恰好一个键为 1」才是一个真实的档位；全 0 是均衡，不记录。
     */
    private static String normalizeMode(String now) {
        if (now == null) {
            return null;
        }
        String[] a = now.split("\\|");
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
        if (ones != 1) {
            return null;
        }
        char[] out = {'0', '0', '0'};
        out[idx] = '1';
        return "" + out[0] + "|" + out[1] + "|" + out[2];
    }

    /** now 里是否出现了 snap 里没有的「1」（= 用户新开启的档位）。 */
    private static boolean hasNewOne(String now, String snap) {
        if (now == null) {
            return false;
        }
        String[] a = now.split("\\|");
        if (a.length != 3) {
            return false;
        }
        String[] b = snap == null || snap.split("\\|").length != 3
                ? new String[]{"0", "0", "0"} : snap.split("\\|");
        for (int i = 0; i < 3; i++) {
            if ("1".equals(a[i]) && !"1".equals(b[i])) {
                return true;
            }
        }
        return false;
    }

    /** 开机后这段时间内不做记录：此时 settings 进程自己也会校正这些键。 */
    private static final long RECORD_QUIET_MS = 180_000L;

    private static boolean pastBootWindow() {
        return sInstallAt > 0
                && android.os.SystemClock.elapsedRealtime() - sInstallAt > RECORD_QUIET_MS;
    }

    /** 当前进程名，用来区分「用户自己切的」和「系统后台改的」。 */
    private static volatile String sPkg;
    /** 用户刚刚手动写过：这段时间内的 observer 回调不再顶回，避免和我们自己的记录打架。 */
    private static volatile long sLastUserWriteAt = 0L;

    static void install(XposedModule module, ClassLoader cl, String pkg) {
        sModule = module;
        sPkg = pkg;
        hookSettingsWrites(module, cl);
        if (sInstalled) {
            return;
        }
        sInstalled = true;
        sInstallAt = android.os.SystemClock.elapsedRealtime();
        Handler main = new Handler(Looper.getMainLooper());
        waitContext(main, CONTEXT_RETRY);
    }

    private static volatile XposedModule sModule;

    /**
     * 这次写入是不是用户手动切档？
     *
     * <p>系统界面（快捷开关）只有用户点才会写这几个键，直接算用户；
     * 设置进程不行——它开机时自己也会校正这些键，所以还要求「设置页真的在前台」。
     */
    private static boolean isUserProcess() {
        String pkg = sPkg;
        if ("com.android.systemui".equals(pkg)) {
            return true;
        }
        if (!"com.android.settings".equals(pkg)) {
            return false;
        }
        return selfForeground();
    }

    /**
     * 设置页是不是真的在最前面。
     *
     * <p>开机时 settings 进程自己也会校正这些键（每次只写一个 0），那不是用户操作；
     * 用户切档时电池设置页一定在最前，用 topActivity 判断最准。
     */
    private static boolean selfForeground() {
        try {
            Context ctx = sCtx;
            if (ctx == null) {
                return false;
            }
            android.app.ActivityManager am = (android.app.ActivityManager)
                    ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) {
                return false;
            }
            java.util.List<android.app.ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(1);
            if (tasks != null && !tasks.isEmpty()) {
                android.content.ComponentName top = tasks.get(0).topActivity;
                return top != null && "com.android.settings".equals(top.getPackageName());
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 前台判定失败: " + th);
        }
        return false;
    }

    private static boolean isGuardedKey(String key) {
        return Constants.SETTING_LOW_POWER.equals(key)
                || Constants.SETTING_PERF_MODE.equals(key)
                || Constants.SETTING_BALANCED_MODE.equals(key)
                || Constants.SETTING_SAVE_MODE.equals(key);
    }

    /** 用户手动写进来的值 → 记成新的意图。 */
    private static void recordFromUser(ContentResolver cr, String key, int value) {
        try {
            sLastUserWriteAt = android.os.SystemClock.elapsedRealtime();
            boolean v = value != 0;
            if (Constants.SETTING_LOW_POWER.equals(key)) {
                Settings.Global.putInt(cr, Constants.KEY_POWER_SAVE_WANT, v ? 1 : 0);
            } else {
                int idx = Constants.SETTING_PERF_MODE.equals(key) ? 0
                        : Constants.SETTING_BALANCED_MODE.equals(key) ? 1 : 2;
                String snap = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
                char[] bits = {'0', '0', '0'};
                if (snap != null && snap.split("\\|").length == 3) {
                    String[] parts = snap.split("\\|");
                    bits[0] = parts[0].charAt(0);
                    bits[1] = parts[1].charAt(0);
                    bits[2] = parts[2].charAt(0);
                }
                bits[idx] = v ? '1' : '0';
                String next = "" + bits[0] + "|" + bits[1] + "|" + bits[2];
                Settings.Global.putString(cr, Constants.KEY_POWER_MODE_SNAPSHOT, next);
            }
            LogUtil.logStartup("[省电保持] 记录用户设置 " + key + "=" + value);
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 记录用户设置失败: " + th);
        }
    }

    /** 用户意图值；-1 = 没有记录。 */
    private static int wantedFor(String key, ContentResolver cr) {
        try {
            if (Constants.SETTING_LOW_POWER.equals(key)) {
                return Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, -1);
            }
            String snap = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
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
        } catch (Throwable th) {
            return -1;
        }
    }

    /**
     * 拦截写入：用户进程（设置 / 系统界面）写 = 手动切档，放行并记成意图；
     * 其它进程（system_server / 省电服务）写 = 系统想改，顶回用户意图。
     */
    private static final XposedInterface.Hooker SETTINGS_PUT_GUARD = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) throws Throwable {
            java.util.List<Object> args = chain.getArgs();
            if (args.size() < 3 || !(args.get(1) instanceof String) || !(args.get(2) instanceof Integer)) {
                return chain.proceed();
            }
            String key = (String) args.get(1);
            if (!isGuardedKey(key)) {
                return chain.proceed();
            }
            ContentResolver cr = args.get(0) instanceof ContentResolver
                    ? (ContentResolver) args.get(0) : null;
            if (cr == null) {
                return chain.proceed();
            }
            return chain.proceed();
        }
    };

    private static volatile boolean sHooked;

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
                    if ("putInt".equals(m.getName()) && m.getParameterCount() == 3
                            && m.getParameterTypes()[0] == ContentResolver.class
                            && m.getParameterTypes()[1] == String.class
                            && m.getParameterTypes()[2] == int.class) {
                        module.hook(m).setId("guardPutInt_" + c.getSimpleName())
                                .intercept(SETTINGS_PUT_GUARD);
                        n++;
                    }
                }
            } catch (Throwable th) {
                LogUtil.logAlways("[省电保持] hook " + cls + " 失败: " + th);
            }
        }
        LogUtil.logStartup("[省电保持] settings 写入守卫: " + n + " (pkg=" + sPkg + ")");
    }

    /**
     * 等 Application 就绪。省电服务在开机早期就被 system_server 拉起，
     * {@code onPackageLoaded} 那一刻 {@code currentApplication()} 可能还是 null。
     */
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

    private static void start(final Context ctx, final Handler main) {
        sCtx = ctx.getApplicationContext();
        final ContentResolver cr = ctx.getContentResolver();
        try {
            // 记录「用户意图」：low_power 一变就落盘
            cr.registerContentObserver(
                    Uri.parse("content://settings/global/" + Constants.SETTING_LOW_POWER),
                    false,
                    new ContentObserver(main) {
                        @Override
                        public void onChange(boolean selfChange) {
                            onGuardedChange(ctx, cr);
                        }
                    });
            LogUtil.logAlways("[省电保持] 已监听 " + Constants.SETTING_LOW_POWER
                    + "，当前 want=" + Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, -1));
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 注册监听失败: " + th);
        }
        try {
            // 电池模式（性能 / 均衡 / 省电）快照：设置页切档时这三个键一起变
            ContentObserver modeObserver = new ContentObserver(main) {
                @Override
                public void onChange(boolean selfChange) {
                    onGuardedChange(ctx, cr);
                }
            };
            for (String key : new String[]{Constants.SETTING_PERF_MODE,
                    Constants.SETTING_BALANCED_MODE, Constants.SETTING_SAVE_MODE}) {
                cr.registerContentObserver(
                        Uri.parse("content://settings/system/" + key), false, modeObserver);
            }
            LogUtil.logAlways("[省电保持] 已监听电源模式键，当前快照=" + readMode(cr)
                    + "，上次记录=" + Settings.Global.getString(
                            cr, Constants.KEY_POWER_MODE_SNAPSHOT));
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 注册模式监听失败: " + th);
        }
        scheduleRestore(ctx, cr, main, 0);
    }

    /** 三个电源模式键的当前值，形如 {@code "1|0|0"}。 */
    private static String readMode(ContentResolver cr) {
        return Settings.System.getInt(cr, Constants.SETTING_PERF_MODE, 0) + "|"
                + Settings.System.getInt(cr, Constants.SETTING_BALANCED_MODE, 0) + "|"
                + Settings.System.getInt(cr, Constants.SETTING_SAVE_MODE, 0);
    }

    /** 快照里是否选了性能模式。 */
    private static boolean snapshotIsPerformance(ContentResolver cr) {
        String snap = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
        if (snap == null) {
            return false;
        }
        String[] parts = snap.split("\\|");
        return parts.length == 3 && "1".equals(parts[0]);
    }

    /** 把快照写回三个键；返回是否真的改过。 */
    private static boolean applyModeSnapshot(ContentResolver cr) {
        String snap = Settings.Global.getString(cr, Constants.KEY_POWER_MODE_SNAPSHOT);
        if (snap == null) {
            return false;
        }
        String[] parts = snap.split("\\|");
        if (parts.length != 3) {
            return false;
        }
        String[] keys = {Constants.SETTING_PERF_MODE, Constants.SETTING_BALANCED_MODE,
                Constants.SETTING_SAVE_MODE};
        boolean changed = false;
        for (int i = 0; i < 3; i++) {
            int want = "1".equals(parts[i]) ? 1 : 0;
            if (Settings.System.getInt(cr, keys[i], 0) != want) {
                Settings.System.putInt(cr, keys[i], want);
                changed = true;
            }
        }
        if (changed) {
            LogUtil.logStartup("[省电保持] 回写电源模式 " + snap);
        }
        return changed;
    }

    /**
     * 开机恢复：只在进程启动后按 {@link #RETRY_DELAYS} 尝试几次，不做轮询。
     *
     * <p>之后靠 settings 监听：系统灭屏复位时会触发 onChange，当场按用户意图写回去（事件驱动）。
     */
    /** 开机后只在这几个时刻把意图写回去（覆盖系统复位），之后完全放手。 */
    private static final long[] RESTORE_AT_MS = {10_000L, 20_000L, 30_000L};

    private static void scheduleRestore(final Context ctx, final ContentResolver cr,
                                        final Handler main, final int attempt) {
        long delay = attempt < RESTORE_AT_MS.length
                ? RESTORE_AT_MS[attempt] - (attempt == 0 ? 0 : RESTORE_AT_MS[attempt - 1])
                : -1L;
        if (delay < 0) {
            return;
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    restore(ctx, cr);
                } catch (Throwable ignored) {
                }
                scheduleRestore(ctx, cr, main, attempt + 1);
            }
        }, delay);
    }

    /**
     * 开机后恢复。返回 true 表示「不需要做」或「已经做成」，false 表示值得重试一次。
     */
    private static boolean restore(Context ctx, ContentResolver cr) {
        if (!MainHook.sPowerSavePersist.get()) {
            LogUtil.logAlways("[省电保持] 开关关闭，跳过");
            return true;
        }
        if (android.os.SystemClock.elapsedRealtime() - sLastUserWriteAt < 60_000L) {
            return true;
        }
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm == null) {
                return false;
            }
            if (pm.isPowerSaveMode()) {
                // 已经是省电（例如进程被系统重启而不是整机重启）：只补写模式键
                applyModeSnapshot(cr);
                return true;
            }
            // 电池模式：性能档优先于省电档（两者互斥，UI 上一次只能选一个）
            boolean perf = snapshotIsPerformance(cr);
            boolean wrote = applyModeSnapshot(cr);
            if (perf) {
                boolean ok = !pm.isPowerSaveMode() || setPowerSave(pm, false);
                LogUtil.logStartup("[省电保持] 恢复性能模式"
                        + (wrote ? "（已回写模式键）" : "") + (ok ? " 成功" : " 关闭省电失败"));
                return ok;
            }
            int want = Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, 0);
            if (want != 1) {
                return true;
            }
            boolean ok = setPowerSave(pm, true);
            LogUtil.logStartup("[省电保持] 恢复省电模式 " + (ok ? "成功" : "失败（API 拒绝）"));
            return ok;
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 恢复异常: " + th);
            return false;
        }
    }

    /** 反射调用 {@code PowerManager.setPowerSaveModeEnabled(boolean)}（@SystemApi，需 DEVICE_POWER）。 */
    private static boolean setPowerSave(PowerManager pm, boolean on) {
        try {
            Method m = PowerManager.class.getDeclaredMethod("setPowerSaveModeEnabled", boolean.class);
            m.setAccessible(true);
            m.invoke(pm, on);
            return true;
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] setPowerSaveModeEnabled 调用失败: " + th);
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
