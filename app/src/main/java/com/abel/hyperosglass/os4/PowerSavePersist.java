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
    /** 本进程里 install 的时刻：用来界定「开机早期」，软重启时 elapsedRealtime 不会归零。 */
    private static volatile long sInstallAt = 0L;

    private PowerSavePersist() {
    }

    /** 由 {@link MainHook#onPackageLoaded} 在 {@code com.miui.powerkeeper} 进程里调用。 */
    static void install(XposedModule module, ClassLoader cl) {
        if (sInstalled) {
            return;
        }
        sInstalled = true;
        sInstallAt = android.os.SystemClock.elapsedRealtime();
        Handler main = new Handler(Looper.getMainLooper());
        waitContext(main, CONTEXT_RETRY);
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
        final ContentResolver cr = ctx.getContentResolver();
        try {
            // 记录「用户意图」：low_power 一变就落盘
            cr.registerContentObserver(
                    Uri.parse("content://settings/global/" + Constants.SETTING_LOW_POWER),
                    false,
                    new ContentObserver(main) {
                        @Override
                        public void onChange(boolean selfChange) {
                            record(cr);
                            // 系统可能开机很久之后才把省电清掉：一有变化就尝试拉回
                            if (MainHook.sPowerSavePersist.get()
                                    && Settings.Global.getInt(cr,
                                            Constants.KEY_POWER_SAVE_WANT, 0) == 1) {
                                restore(ctx, cr);
                            }
                        }
                    });
            LogUtil.logAlways("[省电保持] 已监听 " + Constants.SETTING_LOW_POWER
                    + "，当前 want=" + Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, -1));
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 注册监听失败: " + th);
        }
        scheduleRestore(ctx, cr, main, 0);
    }

    /** 按 {@link #RETRY_DELAYS} 依次尝试恢复，成功或不需要做就停。 */
    /** 看护上限：约 2 小时（前几次密、之后每 60 秒一次）。 */
    private static final int MAX_ATTEMPTS = 200;
    private static final long WATCH_INTERVAL_MS = 60_000L;

    private static void scheduleRestore(final Context ctx, final ContentResolver cr,
                                        final Handler main, final int attempt) {
        long delay = attempt < RETRY_DELAYS.length ? RETRY_DELAYS[attempt] : WATCH_INTERVAL_MS;
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (restore(ctx, cr)) {
                    return;
                }
                if (attempt + 1 < MAX_ATTEMPTS) {
                    scheduleRestore(ctx, cr, main, attempt + 1);
                } else {
                    LogUtil.logAlways("[省电保持] 看护窗口结束，本次放弃");
                }
            }
        }, delay);
    }

    /**
     * 把当前 low_power 值写入「意图」键。
     *
     * <p>开机时 PowerManagerService 会把 low_power 复位成 0，这也会触发 observer；
     * 若此时照写，会把用户「上次开着省电」的意图覆盖成 0，导致重启后不再恢复。
     * 进程启动后 60 分钟内的变化一律视为系统重置，不改写意图（HyperOS 会在开机后一段时间才把状态清掉）。
     */
    private static void record(ContentResolver cr) {
        try {
            if (sInstallAt > 0 && android.os.SystemClock.elapsedRealtime() - sInstallAt < 3_600_000L) {
                LogUtil.logAlways("[省电保持] 开机早期 low_power 变化视为系统重置，保留意图");
                return;
            }
            int low = Settings.Global.getInt(cr, Constants.SETTING_LOW_POWER, 0);
            int want = low == 1 ? 1 : 0;
            if (Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, -1) != want) {
                Settings.Global.putInt(cr, Constants.KEY_POWER_SAVE_WANT, want);
                LogUtil.logAlways("[省电保持] 记录意图 want=" + want);
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[省电保持] 记录意图失败: " + th);
        }
    }

    /**
     * 开机后恢复。返回 true 表示「不需要做」或「已经做成」，false 表示值得重试一次。
     */
    private static boolean restore(Context ctx, ContentResolver cr) {
        if (!MainHook.sPowerSavePersist.get()) {
            LogUtil.logAlways("[省电保持] 开关关闭，跳过");
            return true;
        }
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm == null) {
                return false;
            }
            if (pm.isPowerSaveMode()) {
                // 已经是省电（例如进程被系统重启而不是整机重启），无需动作
                return true;
            }
            int want = Settings.Global.getInt(cr, Constants.KEY_POWER_SAVE_WANT, 0);
            if (want != 1) {
                LogUtil.logAlways("[省电保持] 上次未开启省电，保持普通模式");
                return true;
            }
            boolean ok = setPowerSave(pm, true);
            LogUtil.logAlways("[省电保持] 恢复省电模式 " + (ok ? "成功" : "失败（API 拒绝）"));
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
