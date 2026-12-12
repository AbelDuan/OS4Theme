package com.abel.hyperosglass.os4;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserHandle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/* JADX INFO: loaded from: classes.dex */
public class MainHook extends XposedModule {
    private volatile SharedPreferences sPrefs;
    public static final AtomicBoolean sNotifImportanceFlag = new AtomicBoolean(true);
    private static final String[] NOTIF_VISIBLE_PREF_KEYS = {"importance", "badge", "allow_keyguard"};
    private static final Set<String> sinkHooked = new HashSet();
    private static final Set<Class<?>> qsEditHooked = Collections.newSetFromMap(new WeakHashMap());
    private static final Set<ClassLoader> sGlassLoaders = Collections.newSetFromMap(new WeakHashMap());
    private static volatile Class<?> sPluginThemeUtilsClass = null;
    private static volatile boolean sClassLoadGuardInstalled = false;
    private static final AtomicBoolean sHideLockFodFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sHideDismissFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sPrefsLoaded = new AtomicBoolean(false);
    private static final Map<View, View> sHiddenDismissViews = Collections.synchronizedMap(new WeakHashMap());
    private static final AtomicBoolean sFocusGlassFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sAodBatterySyncFlag = new AtomicBoolean(true);
    private static volatile boolean sAodDozing = false;
    private static final AtomicBoolean sPinGlassFlag = new AtomicBoolean(true);
    /** 锁屏快捷方式柔光玻璃（手电筒 / 相机），默认开。 */
    public static final AtomicBoolean sShortcutGlassFlag =
            new AtomicBoolean(Constants.DEFAULT_SHORTCUT_GLASS);
    /** 数字密码滑动输入，默认开。 */
    public static final AtomicBoolean sPinSwipeFlag =
            new AtomicBoolean(Constants.DEFAULT_PIN_SWIPE);
    private static final AtomicBoolean sQsEditHideFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sNoFoldHistoryFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sKeepNotifFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sHideBtUnlockFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sMuteScreenOnFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sCancelVibrateScreenOnFlag = new AtomicBoolean(true);
    private static final AtomicBoolean sAllowManageAllFlag = new AtomicBoolean(true);
    public static final AtomicBoolean sPreventBatteryWhitelist = new AtomicBoolean(true);
    /** 省电模式重启保持（v3.9.9）：只被 PowerSavePersist 在恢复时读取。 */
    public static final AtomicBoolean sPowerSavePersist = new AtomicBoolean(Constants.DEFAULT_POWER_SAVE_PERSIST);
    /**
     * 调试开关：写入守卫 + 反复校正。
     *
     * <p><b>正式版默认关</b>：只做「开机恢复一次上次档位」，不 hook Settings 写入、
     * 不反复顶回。打开后才安装写入守卫，用日志点名「谁在改档位」。
     */
    public static final AtomicBoolean sPowerProbe = new AtomicBoolean(Constants.DEFAULT_POWER_DEBUG_GUARD);
    /** 全屏息屏修复开关（默认开）。 */
    public static final AtomicBoolean sAodFullFix = new AtomicBoolean(true);
    public static final AtomicBoolean sIslandDpiFix = new AtomicBoolean(true);
    public static final AtomicInteger sIslandWidthScale = new AtomicInteger(Constants.DEFAULT_ISLAND_WIDTH_SCALE);
    /** 大封面媒体岛开关（默认开，移植自 HyperModifier 1.6.0）。 */
    public static final AtomicBoolean sBigCoverIsland = new AtomicBoolean(Constants.DEFAULT_BIG_COVER_ISLAND);
    /** 全局背景模糊百分比（0–200，100 = 系统默认）。热路径只读这个原子量。 */
    public static final AtomicInteger sGlobalBlurPercent = new AtomicInteger(Constants.DEFAULT_GLOBAL_BLUR_PERCENT);
    public static final AtomicBoolean sNotifWidthEnable = new AtomicBoolean(false);
    public static final AtomicInteger sNotifWidthRatio = new AtomicInteger(77);
    public static final AtomicInteger sNotifWidthRatioLand = new AtomicInteger(71);
    public static final AtomicInteger sNotifWidthCardPx = new AtomicInteger(0);
    private static final Set<Object> sBleUnlockToasts = Collections.newSetFromMap(new WeakHashMap());
    private static final ThreadLocal<Boolean> sInBleUnlock = new ThreadLocal<Boolean>() { // from class: com.abel.hyperosglass.os4.MainHook.1
        /* JADX WARN: Can't rename method to resolve collision */
        @Override // java.lang.ThreadLocal
        public Boolean initialValue() {
            return Boolean.FALSE;
        }
    };
    private static volatile boolean sReloadReceiverRegistered = false;
    private static final AtomicBoolean sSyncRunning = new AtomicBoolean(false);
    private static volatile boolean sSyncDirty = false;
    private static volatile Field sFodAuthenField = null;
    private static volatile Field sFodAnimMapField = null;
    private static volatile Field sFodCtxField = null;
    private static volatile Boolean sHideResValid = null;
    private static volatile Field sFlow2Field = null;
    public static final AtomicBoolean sStatusIconLimitEnable = new AtomicBoolean(false);
    public static final AtomicInteger sStatusIconMax = new AtomicInteger(5);
    public static final AtomicInteger sStatusIconDotMode = new AtomicInteger(1);
    private static final Map<View, Integer> pinGlassRowMargins = Collections.synchronizedMap(new WeakHashMap());
    private static final Map<View, Integer> pinGlassContainerHeights = Collections.synchronizedMap(new WeakHashMap());
    private static final Map<String, Long> sDiagLast = Collections.synchronizedMap(new HashMap());
    private static final Map<String, Integer> sDiagHits = Collections.synchronizedMap(new HashMap());
    private static final Set<ClassLoader> sDiagLoaders = Collections.newSetFromMap(new WeakHashMap());
    private static final Set<Object> sImportanceBound = Collections.newSetFromMap(new WeakHashMap());
    private static final ThreadLocal<Boolean> sSyncingImportance = new ThreadLocal<>();
    private static final Map<Object, Object> sPrefOwner = Collections.synchronizedMap(new WeakHashMap());
    private static final ThreadLocal<Boolean> sApplyingImportance = new ThreadLocal<>();
    private static volatile boolean sLastImportanceApplyFailed = false;
    public volatile boolean sNotifImportance = true;
    private volatile boolean sSinkEnabled = true;
    private volatile boolean sGlassEnabled = true;
    private volatile boolean sHideLockFod = true;
    private volatile boolean sHideDismissBtn = true;
    private volatile boolean sFocusGlass = true;

    private static int clampRatio(int i) {
        if (i < 38) {
            return 38;
        }
        if (i > 98) {
            return 98;
        }
        return i;
    }

    public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam moduleLoadedParam) {
        try {
            this.sPrefs = getRemotePreferences("hyperosglass");
            LogUtil.attach(this);
            reloadPrefs();
            syncRealPrefsAsync();
            LogUtil.logStartup("==== 模块已加载 v" + Constants.VERSION + "（LibXposed API " + getApiVersion() + "，进程=" + moduleLoadedParam.getProcessName() + "）====");
            AodFix.onModuleLoaded(this, moduleLoadedParam.getProcessName());
        } catch (Throwable th) {
            LogUtil.logAlways("onModuleLoaded 异常: " + String.valueOf(th));
        }
    }

    public void onSystemServerStarting(XposedModuleInterface.SystemServerStartingParam param) {
        try {
            LogUtil.logStartup("system_server callback entered");
            AodFix.installSystemServer(this, param.getClassLoader());
            if (sPowerProbe.get()) {
                PowerSavePersist.hookSettingsWrites(this, param.getClassLoader());
            }
            PowerSaveTrace.install(this, param.getClassLoader());
        } catch (Throwable th) {
            LogUtil.logStartup("AodFix.installSystemServer 异常: " + th);
        }
    }

    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam packageLoadedParam) {
        try {
            String packageName = packageLoadedParam.getPackageName();
            ClassLoader defaultClassLoader = packageLoadedParam.getDefaultClassLoader();
            LogUtil.logAlways("onPackageLoaded: " + packageName);
            try {
                AodFix.install(this, defaultClassLoader, packageName);
            } catch (Throwable th) {
                LogUtil.logAlways("AodFix.install 异常: " + th);
            }
            reloadPrefs();
            syncRealPrefsAsync();
            registerPrefsReloadReceiver();
            if ("com.android.systemui".equals(packageName)) {
                installNotificationSinkHooks(defaultClassLoader);
                installPluginClassLoaderHooks(defaultClassLoader);
                installPluginClassLoadGuard();
                installMediaIslandDefense(defaultClassLoader);
                installLockFodHooks(defaultClassLoader);
                installHideDismissButtonHook(defaultClassLoader);
                installFocusGlassHooks(defaultClassLoader);
                installAodBatteryHooks(defaultClassLoader);
                installPinGlassHook(defaultClassLoader);
                installLockShortcutGlassHook(defaultClassLoader);
                installPinSwipeHook(defaultClassLoader);
                installQsEditHideHook(defaultClassLoader);
                installNotifEnhanceHooks(defaultClassLoader);
                LogUtil.logAlways("[诊断] 即将安装通知宽度 hooks");
                installNotifWidthHooks(defaultClassLoader);
                LogUtil.logAlways("[诊断] 通知宽度 hooks 安装返回");
                installStatusIconLimitHooks(defaultClassLoader);
                installThirdPartyThemeGlassHooks(defaultClassLoader);
                IslandDpiAdapt.install(this, defaultClassLoader);
                IslandDpiAdapt.watchPluginClassLoad(this);
                // ★ v3.14.0：大封面媒体岛 + 全局背景模糊（移植自 HyperModifier 1.6.0）
                BigCoverIsland.install(this, defaultClassLoader);
                GlobalBlur.install(this);
                // 开机早期 powerkeeper 可能早于 lspd 就绪而漏注入；SystemUI 有 DEVICE_POWER，
                // 这里再兜一份省电恢复（install 幂等，两个进程各自独立执行一次）。
                PowerSavePersist.install(this, defaultClassLoader, packageName);
            } else if ("com.android.settings".equals(packageName)) {
                installNotificationImportanceSettingsHooks(defaultClassLoader);
                // 设置进程持有 DEVICE_POWER，且开机后通常会被系统拉起；这里挂一份省电恢复兜底
                PowerSavePersist.install(this, defaultClassLoader, packageName);
            } else if ("miui.systemui.plugin".equals(packageName)) {
                installThirdPartyThemeGlassHooks(defaultClassLoader);
                // 控制中心的整页背景模糊同样走 View 原生入口，插件进程也要挂一份
                GlobalBlur.install(this);
            } else if ("com.miui.powerkeeper".equals(packageName)) {
                PowerWhitelistGuard.install(this, defaultClassLoader);
                // ★ v3.9.9 省电模式重启保持：记录用户意图，开机后由本进程还原
                PowerSavePersist.install(this, defaultClassLoader, packageName);
            } else if ("com.miui.securitycenter".equals(packageName)) {
                // ★ v3.25.1 电池页（PowerMainActivity）就在安全中心里：在这里挂一份，
                // 用户切档的写入能看到，系统在这个进程里改档位也能在源头拦住。
                PowerSavePersist.install(this, defaultClassLoader, packageName);
            }
        } catch (Throwable th) {
            LogUtil.logAlways("onPackageLoaded 异常: " + String.valueOf(th));
        }
    }

    private void registerPrefsReloadReceiver() {
        if (sReloadReceiverRegistered) {
            return;
        }
        try {
            Object objCurrentApplication = currentApplication();
            if (objCurrentApplication instanceof Context) {
                ((Context) objCurrentApplication).registerReceiver(new BroadcastReceiver() { // from class: com.abel.hyperosglass.os4.MainHook.2
                    @Override // android.content.BroadcastReceiver
                    public void onReceive(Context context, Intent intent) {
                        String stringExtra = null;
                        Bundle bundleDecode;
                        if (intent == null) {
                            stringExtra = null;
                        } else {
                            try {
                                stringExtra = intent.getStringExtra("cfg");
                            } catch (Throwable unused) {
                            }
                        }
                        bundleDecode = CfgChannel.decode(stringExtra);
                        try {
                            if (bundleDecode != null) {
                                MainHook.this.applyRealPrefs(bundleDecode);
                                try {
                                    CfgChannel.writeCfg(context, CfgChannel.encode(bundleDecode));
                                } catch (Throwable unused2) {
                                }
                            } else {
                                MainHook.this.reloadPrefs();
                            }
                            LogUtil.logAlways("收到重载广播，设置已刷新");
                        } catch (Throwable unused3) {
                        }
                    }
                }, new IntentFilter(Constants.ACTION_RELOAD_PREFS), 2);
                sReloadReceiverRegistered = true;
                LogUtil.logAlways("[重载] 已注册实时重载广播接收器");
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[重载] 注册失败: " + String.valueOf(th));
        }
    }

    /** 锁屏快捷方式（手电筒 / 相机）柔光玻璃背景。 */
    private void installLockShortcutGlassHook(ClassLoader classLoader) {
        try {
            LockShortcutGlass.install(this, classLoader);
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] 挂载失败: " + th);
        }
    }

    /** 数字密码滑动输入。 */
    private void installPinSwipeHook(ClassLoader classLoader) {
        try {
            PinSwipeInput.install(this, classLoader);
        } catch (Throwable th) {
            LogUtil.logAlways("[密码滑动] 挂载失败: " + th);
        }
    }

    private void installPinGlassHook(final ClassLoader classLoader) {
        try {
            Method declaredMethod = Class.forName("com.android.keyguard.KeyguardPINView", false, classLoader).getDeclaredMethod("onFinishInflate", new Class[0]);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("pin-glass").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.3
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.this.lambda$installPinGlassHook$1(classLoader, chain);
                }
            });
            LogUtil.logAlways("[密码玻璃] 已挂钩 com.android.keyguard.KeyguardPINView.onFinishInflate");
        } catch (Throwable th) {
            LogUtil.logAlways("[密码玻璃] 挂钩失败: " + String.valueOf(th));
        }
    }

    public Object lambda$installPinGlassHook$1(final ClassLoader classLoader, XposedInterface.Chain chain) throws Throwable {
        Object objProceed = chain.proceed();
        if (sPinGlassFlag.get() && (chain.getThisObject() instanceof View)) {
            final View view = (View) chain.getThisObject();
            view.post(new Runnable() { // from class: com.abel.hyperosglass.os4.MainHook.4
                @Override // java.lang.Runnable
                public final void run() {
                    MainHook.this.lambda$installPinGlassHook$0(view, classLoader);
                }
            });
        }
        return objProceed;
    }

    private void installNotifEnhanceHooks(ClassLoader classLoader) {
        installKeepNotifHook(classLoader);
        installHideBtUnlockHook(classLoader);
        installMuteScreenOnHook(classLoader);
        installAllowManageAllHook(classLoader);
        installFoldNotifHook(classLoader);
    }

    private void installNotifWidthHooks(ClassLoader classLoader) {
        try {
            NotifWidth.install(this, classLoader);
        } catch (Throwable th) {
            LogUtil.logAlways("[通知宽度] 挂载失败: " + String.valueOf(th));
        }
        try {
            NotifHeaderAlign.install(this, classLoader);
        } catch (Throwable th2) {
            LogUtil.logAlways("[顶部对齐] 挂载失败: " + String.valueOf(th2));
        }
    }

    private void installStatusIconLimitHooks(ClassLoader classLoader) {
        LogUtil.logAlways("[诊断] >>> 进入 installStatusIconLimitHooks");
        try {
            StatusIconLimit.install(this, classLoader);
            LogUtil.logAlways("[诊断] 状态栏通知图标 hooks 安装返回");
        } catch (Throwable th) {
            LogUtil.logAlways("[状态栏图标] 挂载失败: " + String.valueOf(th));
        }
        LogUtil.logAlways("[诊断] >>> 即将 NotifIconBlock.install");
        try {
            NotifIconBlock.install(this, classLoader);
            LogUtil.logAlways("[诊断] NotifIconBlock 安装返回");
        } catch (Throwable th2) {
            LogUtil.logAlways("[图标屏蔽] 挂载失败: " + String.valueOf(th2));
        }
        try {
            NotifSuppressHook.install(this, classLoader);
            LogUtil.logAlways("[诊断] 源头抑制 hooks 安装返回");
        } catch (Throwable th3) {
            LogUtil.logAlways("[源头抑制] 挂载失败: " + String.valueOf(th3));
        }
    }

    private static Field findField(Class<?> cls, String str) {
        while (cls != null) {
            try {
                Field declaredField = cls.getDeclaredField(str);
                declaredField.setAccessible(true);
                return declaredField;
            } catch (Throwable unused) {
                cls = cls.getSuperclass();
            }
        }
        return null;
    }

    private static Object entrySbn(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            Field fieldFindField = findField(obj.getClass(), "mSbn");
            if (fieldFindField == null) {
                return null;
            }
            return fieldFindField.get(obj);
        } catch (Throwable unused) {
            return null;
        }
    }

    private void installKeepNotifHook(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.statusbar.notification.interruption.KeyguardNotificationVisibilityProviderImpl", false, classLoader);
            Class<?> cls2 = Class.forName("com.android.systemui.statusbar.notification.collection.NotificationEntry", false, classLoader);
            int i = 0;
            for (Method method : cls.getDeclaredMethods()) {
                if ("shouldHideNotification".equals(method.getName()) && method.getParameterCount() == 1 && method.getParameterTypes()[0] == cls2) {
                    method.setAccessible(true);
                    hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("keep-notif").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.5
                        public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                            return MainHook.lambda$installKeepNotifHook$4(chain);
                        }
                    });
                    i++;
                }
            }
            LogUtil.logAlways("[解锁保留通知] 已挂钩 shouldHideNotification ×" + i);
        } catch (Throwable th) {
            LogUtil.logAlways("[解锁保留通知] 挂载失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installKeepNotifHook$4(XposedInterface.Chain chain) throws Throwable {
        if (sKeepNotifFlag.get()) {
            forceNotShownAfterUnlock(chain.getArg(0));
        }
        return chain.proceed();
    }

    private static Object entryNotification(Object obj) {
        Field fieldFindField;
        try {
            Object objEntrySbn = entrySbn(obj);
            if (objEntrySbn != null && (fieldFindField = findField(objEntrySbn.getClass(), "mNotification")) != null) {
                return fieldFindField.get(objEntrySbn);
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    private static void forceNotShownAfterUnlock(Object obj) {
        Field fieldFindField;
        try {
            Object objEntrySbn = entrySbn(obj);
            if (objEntrySbn != null && (fieldFindField = findField(objEntrySbn.getClass(), "mHasShownAfterUnlock")) != null) {
                fieldFindField.setBoolean(objEntrySbn, false);
            }
        } catch (Throwable unused) {
        }
    }

    private void installHideBtUnlockHook(ClassLoader classLoader) {
        installBleUnlockSourceHook(classLoader);
        installBleUnlockViewHide();
        installBleUnlockToastHide();
    }

    private void installBleUnlockSourceHook(ClassLoader classLoader) {
        try {
            Method declaredMethod = Class.forName("com.android.keyguard.MiuiBleUnlockHelper", false, classLoader).getDeclaredMethod("tryUnlockByBle", new Class[0]);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("ble-unlock-source").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.6
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installBleUnlockSourceHook$5(chain);
                }
            });
            LogUtil.logAlways("[蓝牙解锁提示] 已挂钩 com.android.keyguard.MiuiBleUnlockHelper.tryUnlockByBle");
        } catch (Throwable th) {
            LogUtil.logAlways("[蓝牙解锁提示] tryUnlockByBle 未命中: " + String.valueOf(th));
        }
    }

    static Object lambda$installBleUnlockSourceHook$5(XposedInterface.Chain chain) throws Throwable {
        sInBleUnlock.set(Boolean.TRUE);
        try {
            return chain.proceed();
        } finally {
            sInBleUnlock.set(Boolean.FALSE);
        }
    }

    private void installBleUnlockViewHide() {
        try {
            int i = 0;
            for (Method method : TextView.class.getDeclaredMethods()) {
                if ("setText".equals(method.getName())) {
                    Class<?>[] parameterTypes = method.getParameterTypes();
                    if (parameterTypes.length != 0 && parameterTypes[0] == CharSequence.class) {
                        method.setAccessible(true);
                        hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("ble-unlock-text").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.7
                            public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                                return MainHook.this.lambda$installBleUnlockViewHide$6(chain);
                            }
                        });
                        i++;
                    }
                }
            }
            LogUtil.logAlways("[蓝牙解锁提示] 已挂钩 TextView.setText ×" + i);
        } catch (Throwable th) {
            LogUtil.logAlways("[蓝牙解锁提示] 挂载失败: " + String.valueOf(th));
        }
    }

    public Object lambda$installBleUnlockViewHide$6(XposedInterface.Chain chain) throws Throwable {
        Object objProceed = chain.proceed();
        try {
            if (sHideBtUnlockFlag.get()) {
                Object thisObject = chain.getThisObject();
                if ((thisObject instanceof View) && isBluetoothUnlockText((CharSequence) chain.getArg(0))) {
                    final View view = (View) thisObject;
                    view.setVisibility(8);
                    view.post(new Runnable() { // from class: com.abel.hyperosglass.os4.MainHook.8
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                view.setVisibility(8);
                            } catch (Throwable unused) {
                            }
                        }
                    });
                }
            }
        } catch (Throwable unused) {
        }
        return objProceed;
    }

    private void installBleUnlockToastHide() {
        try {
            Method declaredMethod = Toast.class.getDeclaredMethod("makeText", Context.class, Integer.TYPE, Integer.TYPE);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("ble-toast-make").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.9
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installBleUnlockToastHide$7(chain);
                }
            });
            Method declaredMethod2 = Toast.class.getDeclaredMethod("show", new Class[0]);
            declaredMethod2.setAccessible(true);
            hook(declaredMethod2).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("ble-toast-show").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.10
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installBleUnlockToastHide$8(chain);
                }
            });
            LogUtil.logAlways("[蓝牙解锁Toast] 已挂钩 Toast.makeText/show");
        } catch (Throwable th) {
            LogUtil.logAlways("[蓝牙解锁Toast] 挂载失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installBleUnlockToastHide$7(XposedInterface.Chain chain) throws Throwable {
        Object objProceed = chain.proceed();
        try {
            if (sHideBtUnlockFlag.get() && objProceed != null && isBleUnlockRes(chain.getArg(0), ((Integer) chain.getArg(1)).intValue())) {
                sBleUnlockToasts.add(objProceed);
            }
        } catch (Throwable unused) {
        }
        return objProceed;
    }

    static Object lambda$installBleUnlockToastHide$8(XposedInterface.Chain chain) throws Throwable {
        try {
            if (sHideBtUnlockFlag.get()) {
                if (sInBleUnlock.get().booleanValue()) {
                    return null;
                }
                Object thisObject = chain.getThisObject();
                if (sBleUnlockToasts.remove(thisObject)) {
                    return null;
                }
                if ((thisObject instanceof Toast) && isBluetoothUnlockText(toastText(((Toast) thisObject).getView()))) {
                    return null;
                }
            }
        } catch (Throwable unused) {
        }
        return chain.proceed();
    }

    private static boolean isBleUnlockRes(Object obj, int i) {
        try {
            if (!(obj instanceof Context)) {
                return false;
            }
            Resources resources = ((Context) obj).getResources();
            if ("miui_keyguard_ble_unlock_succeed_msg".equals(resources.getResourceEntryName(i))) {
                return true;
            }
            return matchBluetoothUnlock(String.valueOf(resources.getText(i)).toLowerCase());
        } catch (Throwable unused) {
            return false;
        }
    }

    private static boolean isBluetoothUnlockText(CharSequence charSequence) {
        if (charSequence == null) {
            return false;
        }
        return matchBluetoothUnlock(charSequence.toString().toLowerCase());
    }

    private static boolean matchBluetoothUnlock(String str) {
        if (str != null && str.length() != 0) {
            for (String str2 : Constants.BLE_UNLOCK_TEXT_BT) {
                if (str.contains(str2)) {
                    for (String str3 : Constants.BLE_UNLOCK_TEXT_UNLOCK) {
                        if (str.contains(str3)) {
                            return true;
                        }
                    }
                    return false;
                }
            }
        }
        return false;
    }

    private static String toastText(View view) {
        StringBuilder sb = new StringBuilder();
        collectText(view, sb);
        return sb.toString();
    }

    private static void collectText(View view, StringBuilder sb) {
        if (view == null) {
            return;
        }
        try {
            if (view instanceof TextView) {
                sb.append(((TextView) view).getText());
                sb.append(' ');
            }
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) view;
                for (int i = 0; i < viewGroup.getChildCount(); i++) {
                    collectText(viewGroup.getChildAt(i), sb);
                }
            }
        } catch (Throwable unused) {
        }
    }

    private void installMuteScreenOnHook(ClassLoader classLoader) {
        try {
            Method declaredMethod = Class.forName("com.android.systemui.statusbar.notification.policy.MiuiAlertManager", false, classLoader).getDeclaredMethod("buzzBeepBlink", Class.forName("com.android.systemui.statusbar.notification.collection.NotificationEntry", false, classLoader));
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("mute-screen-on").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.11
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installMuteScreenOnHook$9(chain);
                }
            });
            LogUtil.logAlways("[亮屏静音] 已挂钩 com.android.systemui.statusbar.notification.policy.MiuiAlertManager.buzzBeepBlink");
        } catch (Throwable th) {
            LogUtil.logAlways("[亮屏静音] 挂载失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installMuteScreenOnHook$9(XposedInterface.Chain chain) throws Throwable {
        int i = 0;
        Object obj = null;
        int i2 = 0;
        int i3 = 0;
        int i4 = 0;
        if (!isScreenInteractive(chain.getThisObject())) {
            return chain.proceed();
        }
        Object obj2 = null;
        if (sMuteScreenOnFlag.get()) {
            return null;
        }
        if (sCancelVibrateScreenOnFlag.get()) {
            int i5 = 0;
            Object arg = chain.getArg(0);
            Object objEntryNotification = arg == null ? null : entryNotification(arg);
            Field fieldFindField = objEntryNotification == null ? null : findField(objEntryNotification.getClass(), "vibrate");
            Field fieldFindField2 = objEntryNotification == null ? null : findField(objEntryNotification.getClass(), "defaults");
            int i6 = 1;
            if (fieldFindField != null) {
                try {
                    obj = fieldFindField.get(objEntryNotification);
                    if (obj != null) {
                        try {
                            fieldFindField.set(objEntryNotification, null);
                            if (fieldFindField2 != null) {
                                try {
                                    int i7 = fieldFindField2.getInt(objEntryNotification);
                                    if ((i7 & 2) != 0) {
                                        fieldFindField2.setInt(objEntryNotification, i7 & (-3));
                                        i5 = 1;
                                    }
                                    i2 = i5;
                                    i5 = i7;
                                } catch (Throwable unused) {
                                    i2 = 1;
                                }
                            } else {
                                i2 = 0;
                            }
                            i = i5;
                            i5 = 1;
                        } catch (Throwable unused2) {
                            i2 = 0;
                            i = 0;
                        }
                    } else {
                        if (fieldFindField2 != null) {
                            try {
                                i3 = fieldFindField2.getInt(objEntryNotification);
                                if ((i3 & 2) != 0) {
                                    fieldFindField2.setInt(objEntryNotification, i3 & (-3));
                                } else {
                                    i6 = 0;
                                }
                            } catch (Throwable unused3) {
                                obj2 = obj;
                                i = 0;
                                obj = obj2;
                                i2 = 0;
                            }
                        } else {
                            i3 = 0;
                            i6 = 0;
                        }
                        int i8 = i6;
                        i = i3;
                        i2 = i8;
                    }
                } catch (Throwable unused4) {
                }
            } else {
                if (fieldFindField2 != null) {
                    i4 = fieldFindField2.getInt(objEntryNotification);
                    if ((i4 & 2) != 0) {
                        fieldFindField2.setInt(objEntryNotification, i4 & (-3));
                    } else {
                        i6 = 0;
                    }
                } else {
                    i6 = 0;
                    i4 = 0;
                }
                int i9 = i4;
                obj = null;
                i2 = i6;
                i = i9;
            }
            try {
                Object objProceed = chain.proceed();
                if (i5 != 0 && fieldFindField != null) {
                    try {
                        fieldFindField.set(objEntryNotification, obj);
                    } catch (Throwable unused5) {
                    }
                }
                return objProceed;
            } finally {
                if (i5 != 0 && fieldFindField != null) {
                    try {
                        fieldFindField.set(objEntryNotification, obj);
                        if (i2 != 0) {
                            fieldFindField2.setInt(objEntryNotification, i);
                        }
                    } catch (Throwable unused6) {
                    }
                } else if (i2 != 0 && fieldFindField2 != null) {
                    fieldFindField2.setInt(objEntryNotification, i);
                }
            }
        }
        return chain.proceed();
    }

    private static boolean isScreenInteractive(Object obj) {
        PowerManager powerManager;
        try {
            Field fieldFindField = findField(obj.getClass(), "mContext");
            if (fieldFindField == null) {
                return true;
            }
            Object obj2 = fieldFindField.get(obj);
            if ((obj2 instanceof Context) && (powerManager = (PowerManager) ((Context) obj2).getSystemService("power")) != null) {
                return powerManager.isInteractive();
            }
        } catch (Throwable unused) {
        }
        return true;
    }

    private void installAllowManageAllHook(ClassLoader classLoader) {
        try {
            final Class<?> cls = Class.forName("android.app.NotificationChannel", false, classLoader);
            Method declaredMethod = cls.getDeclaredMethod("isBlockable", new Class[0]);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("allow-manage-all-is").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.12
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installAllowManageAllHook$10(chain);
                }
            });
            Method declaredMethod2 = cls.getDeclaredMethod("setBlockable", Boolean.TYPE);
            declaredMethod2.setAccessible(true);
            hook(declaredMethod2).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("allow-manage-all-set").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.13
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installAllowManageAllHook$11(cls, chain);
                }
            });
            LogUtil.logAlways("[允许管理所有通知] 已挂钩 NotificationChannel.is/setBlockable");
        } catch (Throwable th) {
            LogUtil.logAlways("[允许管理所有通知] 挂载失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installAllowManageAllHook$10(XposedInterface.Chain chain) throws Throwable {
        return sAllowManageAllFlag.get() ? Boolean.TRUE : chain.proceed();
    }

    static Object lambda$installAllowManageAllHook$11(Class cls, XposedInterface.Chain chain) throws Throwable {
        Object objProceed = chain.proceed();
        try {
            if (sAllowManageAllFlag.get()) {
                Field declaredField = cls.getDeclaredField("mBlockable");
                declaredField.setAccessible(true);
                declaredField.setBoolean(chain.getThisObject(), true);
            }
        } catch (Throwable unused) {
        }
        return objProceed;
    }

    private void installFoldNotifHook(ClassLoader classLoader) {
        try {
            Method declaredMethod = Class.forName("com.android.systemui.statusbar.notification.history.FoldNotifControllerImpl", false, classLoader).getDeclaredMethod("sendFoldNotification", UserHandle.class, Class.forName("com.android.systemui.statusbar.notification.history.FoldNotifControllerImpl$CreateFoldNotifReason", false, classLoader));
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("no-fold-history").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.14
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installFoldNotifHook$12(chain);
                }
            });
            LogUtil.logAlways("[禁止折叠历史] 已挂钩 com.android.systemui.statusbar.notification.history.FoldNotifControllerImpl.sendFoldNotification");
        } catch (Throwable th) {
            LogUtil.logAlways("[禁止折叠历史] 挂载失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installFoldNotifHook$12(XposedInterface.Chain chain) throws Throwable {
        if (sNoFoldHistoryFlag.get()) {
            return null;
        }
        return chain.proceed();
    }

    private void installQsEditHideHook(ClassLoader classLoader) {
        tryHookQsEditIn(classLoader);
    }

    public void tryHookQsEditIn(ClassLoader classLoader) {
        if (classLoader == null) {
            return;
        }
        installThirdPartyThemeGlassHooks(classLoader);
        try {
            final Class<?> cls = Class.forName("miui.systemui.controlcenter.panel.main.qs.EditButtonController", false, classLoader);
            if (cls == null) {
                return;
            }
            Set<Class<?>> set = qsEditHooked;
            synchronized (set) {
                if (set.contains(cls)) {
                    return;
                }
                set.add(cls);
                Method declaredMethod = cls.getDeclaredMethod("onBindViewHolder", new Class[0]);
                declaredMethod.setAccessible(true);
                hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("qs-edit-hide").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.15
                    public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                        return MainHook.lambda$tryHookQsEditIn$13(cls, chain);
                    }
                });
                LogUtil.logAlways("[控制中心编辑] 已挂钩 EditButtonController.onBindViewHolder（插件 loader）");
            }
        } catch (Throwable th) {
            if (th instanceof ClassNotFoundException) {
                return;
            }
            LogUtil.logAlways("[控制中心编辑] 挂钩失败: " + String.valueOf(th));
        }
    }

    static Object lambda$tryHookQsEditIn$13(Class cls, XposedInterface.Chain chain) throws Throwable {
        chain.proceed();
        if (!sQsEditHideFlag.get()) {
            return null;
        }
        try {
            Object thisObject = chain.getThisObject();
            Method declaredMethod = cls.getDeclaredMethod("getEditButton", new Class[0]);
            declaredMethod.setAccessible(true);
            View view = (View) declaredMethod.invoke(thisObject, new Object[0]);
            if (view != null && view.getAlpha() != 0.0f) {
                view.setAlpha(0.0f);
                LogUtil.logAlwaysOnce("qs-edit-hide", "[控制中心编辑] 已对「编辑」按钮设 alpha(0f)（完全透明但保留点击）");
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[控制中心编辑] 命中处理异常: " + String.valueOf(th));
        }
        return null;
    }

    public void lambda$installPinGlassHook$0(View view, final ClassLoader classLoader) {
        try {
            applyPinGlassLayout(view);
            ArrayList<View> arrayList = new ArrayList(Constants.PIN_KEY_IDS.length);
            collectPinKeys(view, arrayList);
            for (final View view2 : arrayList) {
                view2.post(new Runnable() { // from class: com.abel.hyperosglass.os4.MainHook.16
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainHook.this.lambda$applyPinGlass$14(view2, classLoader);
                    }
                });
            }
            LogUtil.logAlways("[密码玻璃] 数字键匹配 " + arrayList.size() + "/" + Constants.PIN_KEY_IDS.length);
        } catch (Throwable th) {
            LogUtil.logAlways("[密码玻璃] 应用失败: " + String.valueOf(th));
        }
    }

    private void collectPinKeys(View view, List<View> list) {
        String strResName = resName(view);
        if (strResName != null && Arrays.asList(Constants.PIN_KEY_IDS).contains(strResName)) {
            list.add(view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                collectPinKeys(viewGroup.getChildAt(i), list);
            }
        }
    }

    private String resName(View view) {
        try {
            int id = view.getId();
            if (id != -1 && id != -1) {
                return view.getResources().getResourceEntryName(id);
            }
            return null;
        } catch (Throwable unused) {
            return null;
        }
    }

    public void lambda$applyPinGlass$14(final View view, ClassLoader classLoader) {
        try {
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup = (ViewGroup) view;
                int iMin = Math.min(view.getWidth(), view.getHeight());
                if (iMin <= 0) {
                    return;
                }
                int i = iMin + (((int) (view.getContext().getResources().getDisplayMetrics().density * 6.0f)) * 2);
                for (int childCount = viewGroup.getChildCount() - 1; childCount >= 0; childCount--) {
                    if ("hyperosglass.lockscreen.pin.material".equals(viewGroup.getChildAt(childCount).getTag())) {
                        viewGroup.removeViewAt(childCount);
                    }
                }
                final ImageView imageView = new ImageView(view.getContext());
                imageView.setTag("hyperosglass.lockscreen.pin.material");
                imageView.setClickable(false);
                imageView.setFocusable(false);
                imageView.setImportantForAccessibility(2);
                imageView.setDuplicateParentStateEnabled(true);
                GradientDrawable gradientDrawable = new GradientDrawable();
                gradientDrawable.setColor(Color.argb(1, 255, 255, 255));
                imageView.setImageDrawable(gradientDrawable);
                GradientDrawable gradientDrawable2 = new GradientDrawable();
                gradientDrawable2.setShape(1);
                gradientDrawable2.setColor(-1);
                imageView.setForeground(new RippleDrawable(ColorStateList.valueOf(1090519039), null, gradientDrawable2));
                imageView.setClipToOutline(true);
                imageView.setOutlineProvider(new ViewOutlineProvider() { // from class: com.abel.hyperosglass.os4.MainHook.17
                    @Override // android.view.ViewOutlineProvider
                    public void getOutline(View view2, Outline outline) {
                        outline.setOval(0, 0, view2.getWidth(), view2.getHeight());
                    }
                });
                viewGroup.setClipChildren(false);
                viewGroup.setClipToPadding(false);
                viewGroup.addView(imageView, 0, new ViewGroup.LayoutParams(i, i));
                view.setBackground(null);
                placePinMaterial(view, imageView);
                view.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: com.abel.hyperosglass.os4.MainHook.18
                    @Override // android.view.View.OnLayoutChangeListener
                    public final void onLayoutChange(View view2, int i2, int i3, int i4, int i5, int i6, int i7, int i8, int i9) {
                        MainHook.this.lambda$applyPinKeyMaterial$15(view, imageView, view2, i2, i3, i4, i5, i6, i7, i8, i9);
                    }
                });
                view.setOnTouchListener(new View.OnTouchListener() { // from class: com.abel.hyperosglass.os4.MainHook.19
                    @Override // android.view.View.OnTouchListener
                    public final boolean onTouch(View view2, MotionEvent motionEvent) {
                        return MainHook.lambda$applyPinKeyMaterial$16(imageView, view2, motionEvent);
                    }
                });
                configurePinLabel(viewGroup);
                applyPinBackdropMaterial(imageView, 10, 80, -1);
                applyPinGlassMaterial(imageView, classLoader, 36, 0.14f);
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[密码玻璃] 单键材质失败: " + String.valueOf(th));
        }
    }

    public void lambda$applyPinKeyMaterial$15(View view, ImageView imageView, View view2, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
        placePinMaterial(view, imageView);
    }

    static boolean lambda$applyPinKeyMaterial$16(ImageView imageView, View view, MotionEvent motionEvent) {
        imageView.setPressed(motionEvent.getActionMasked() == 0 || motionEvent.getActionMasked() == 2);
        return false;
    }

    private void placePinMaterial(View view, View view2) {
        int iMin = Math.min(view.getWidth(), view.getHeight());
        if (iMin <= 0) {
            return;
        }
        int i = iMin + (((int) (view.getContext().getResources().getDisplayMetrics().density * 6.0f)) * 2);
        ViewGroup.LayoutParams layoutParams = view2.getLayoutParams();
        layoutParams.width = i;
        layoutParams.height = i;
        view2.setLayoutParams(layoutParams);
        int width = (view.getWidth() - i) / 2;
        int height = (view.getHeight() - i) / 2;
        view2.layout(width, height, width + i, i + height);
        view2.invalidateOutline();
    }

    private void applyPinGlassLayout(View view) {
        int i = (int) (view.getContext().getResources().getDisplayMetrics().density * 16.0f);
        int i2 = 0;
        for (View view2 : collectDescendantsNamed(view, "row1", "row2", "row3")) {
            ViewGroup.LayoutParams layoutParams = view2.getLayoutParams();
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
                Map<View, Integer> map = pinGlassRowMargins;
                Integer numValueOf = map.get(view2);
                if (numValueOf == null) {
                    numValueOf = Integer.valueOf(marginLayoutParams.bottomMargin);
                    map.put(view2, numValueOf);
                }
                marginLayoutParams.bottomMargin = numValueOf.intValue() + i;
                view2.setLayoutParams(marginLayoutParams);
                i2++;
            }
        }
        if (i2 == 0) {
            return;
        }
        for (View view3 : collectDescendantsNamed(view, "pin_container")) {
            ViewGroup.LayoutParams layoutParams2 = view3.getLayoutParams();
            if (layoutParams2 != null && layoutParams2.height > 0) {
                Map<View, Integer> map2 = pinGlassContainerHeights;
                Integer numValueOf2 = map2.get(view3);
                if (numValueOf2 == null) {
                    numValueOf2 = Integer.valueOf(layoutParams2.height);
                    map2.put(view3, numValueOf2);
                }
                layoutParams2.height = numValueOf2.intValue() + (i * i2);
                view3.setLayoutParams(layoutParams2);
            }
        }
    }

    private List<View> collectDescendantsNamed(View view, String... strArr) {
        ArrayList arrayList = new ArrayList();
        collectDescendantsNamed(view, arrayList, strArr);
        return arrayList;
    }

    private void collectDescendantsNamed(View view, List<View> list, String... strArr) {
        try {
            String resourceEntryName = view.getResources().getResourceEntryName(view.getId());
            for (String str : strArr) {
                if (str.equals(resourceEntryName)) {
                    list.add(view);
                    break;
                }
            }
        } catch (Resources.NotFoundException unused) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                collectDescendantsNamed(viewGroup.getChildAt(i), list, strArr);
            }
        }
    }

    private void configurePinLabel(View view) {
        if ((view instanceof TextView) && "klondike_text".equals(resName(view))) {
            TextView textView = (TextView) view;
            textView.setEllipsize(null);
            textView.setSingleLine(false);
            textView.setMaxLines(1);
            textView.setHorizontallyScrolling(false);
            textView.setTextScaleX(0.86f);
            textView.setIncludeFontPadding(false);
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                configurePinLabel(viewGroup.getChildAt(i));
            }
        }
    }

    private void applyPinBackdropMaterial(View view, int i, int i2, int i3) {
        try {
            View.class.getMethod("clearMiBackgroundBlendColor", new Class[0]).invoke(view, new Object[0]);
            View.class.getMethod("setPassWindowBlurEnabled", Boolean.TYPE).invoke(view, true);
            View.class.getMethod("setMiViewBlurMode", Integer.TYPE).invoke(view, 1);
            View.class.getMethod("setMiBackgroundBlurMode", Integer.TYPE).invoke(view, 1);
            View.class.getMethod("setMiBackgroundBlurRadius", Integer.TYPE).invoke(view, Integer.valueOf(Math.min(i2, 120)));
            View.class.getMethod("addMiBackgroundBlendColor", Integer.TYPE, Integer.TYPE).invoke(view, Integer.valueOf(Color.argb((i * 255) / 100, Color.red(i3), Color.green(i3), Color.blue(i3))), 101);
        } catch (Throwable th) {
            LogUtil.logAlways("[密码玻璃] backdrop 材质失败: " + String.valueOf(th));
        }
    }

    private void applyPinGlassMaterial(View view, ClassLoader classLoader, int i, float f) {
        try {
            Class<?> cls = Class.forName("com.miui.systemui.util.MiGlassCompat", false, classLoader);
            int iMax = Math.max(0, Math.min(i, 100));
            float[] fArr = (float[]) Constants.PIN_GLASS_PARAMS.clone();
            fArr[4] = Math.max(0.0f, Math.min(f, 0.4f));
            cls.getMethod("setMiGlassBlurRadius", View.class, Integer.TYPE, Integer.TYPE).invoke(null, view, Integer.valueOf(iMax), Integer.valueOf(Math.min(iMax * 2, 500)));
            cls.getMethod("setMiViewMaterialTypeCompat", Integer.TYPE, View.class).invoke(null, 1, view);
            cls.getMethod("setMiGlassCompat", View.class, float[].class).invoke(null, view, fArr);
        } catch (Throwable th) {
            LogUtil.logAlways("[密码玻璃] 柔光材质失败: " + String.valueOf(th));
        }
    }

    public void onHotReloaded(XposedModuleInterface.HotReloadedParam hotReloadedParam) {
        try {
            reloadPrefs();
            LogUtil.logAlways("热重载完成，设置已刷新");
        } catch (Throwable unused) {
        }
    }

    public void reloadPrefs() {
        if (trySyncRealPrefsOnce()) {
            try {
                StatusIconLimit.onPrefsChanged();
            } catch (Throwable unused) {
            }
        } else {
            LogUtil.logAlways("重载设置失败：模块 App 未响应，保留上次已知配置（不套用默认值）");
        }
    }

    public boolean trySyncRealPrefsOnce() {
        Object objCurrentApplication = currentApplication();
        if (!(objCurrentApplication instanceof Context)) {
            return false;
        }
        Context context = (Context) objCurrentApplication;
        Bundle bundleDecode = CfgChannel.decode(CfgChannel.readCfg(context));
        if (bundleDecode != null) {
            applyRealPrefs(bundleDecode);
            return true;
        }
        try {
            Bundle bundleCall = context.getContentResolver().call(Uri.parse(Constants.STATUS_URI), "get_prefs", (String) null, (Bundle) null);
            if (bundleCall != null && bundleCall.getBoolean("ok", false)) {
                applyRealPrefs(bundleCall);
                CfgChannel.writeCfg(context, CfgChannel.encode(bundleCall));
                LogUtil.logAlways("配置已迁移到 Settings.System，之后不再拉起模块 App");
                return true;
            }
        } catch (Throwable unused) {
        }
        return false;
    }

    private void syncRealPrefsAsync() {
        if (!sSyncRunning.compareAndSet(false, true)) {
            sSyncDirty = true;
            return;
        }
        Thread thread = new Thread(new Runnable() { // from class: com.abel.hyperosglass.os4.MainHook.20
            @Override // java.lang.Runnable
            public void run() {
                do {
                    try {
                        MainHook.sSyncDirty = false;
                        int i = 0;
                        while (true) {
                            if (i < 40) {
                                if (MainHook.this.trySyncRealPrefsOnce()) {
                                    break;
                                }
                                try {
                                    Thread.sleep(800L);
                                } catch (Throwable unused) {
                                }
                                i++;
                            } else {
                                LogUtil.logAlways("设置(真实值同步) 模块 App 不可达，本轮放弃（最多 40 次）");
                                break;
                            }
                        }
                    } catch (Throwable th) {
                        MainHook.sSyncRunning.set(false);
                        throw th;
                    }
                } while (MainHook.sSyncDirty);
                MainHook.sSyncRunning.set(false);
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyRealPrefs(Bundle bundle) {
        try {
            boolean z = bundle.getBoolean("sink_enabled", true);
            boolean z2 = bundle.getBoolean("glass_enabled", true);
            boolean z3 = bundle.getBoolean("hide_lock_fod", true);
            boolean z4 = bundle.getBoolean("hide_dismiss_btn", true);
            boolean z5 = bundle.getBoolean("focus_glass", true);
            boolean z6 = bundle.getBoolean("aod_battery_sync", true);
            boolean z7 = bundle.getBoolean("pin_glass", true);
            boolean z8 = bundle.getBoolean("qs_edit_hide", true);
            boolean z9 = bundle.getBoolean("no_fold_history", true);
            boolean z10 = bundle.getBoolean("keep_notif", true);
            boolean z11 = bundle.getBoolean("hide_bt_unlock", true);
            boolean z12 = bundle.getBoolean("mute_screen_on", true);
            boolean z13 = bundle.getBoolean("cancel_vibrate_screen_on", true);
            boolean z14 = bundle.getBoolean("allow_manage_all", true);
            boolean z15 = bundle.getBoolean("enable_log", false);
            boolean z16 = bundle.getBoolean("notif_importance", true);
            boolean z17 = bundle.getBoolean("notif_width_enable", true);
            int i = bundle.getInt("notif_width_ratio", 77);
            int i2 = bundle.getInt("notif_width_ratio_land", 71);
            int iClampRatio = clampRatio(i);
            int iClampRatio2 = clampRatio(i2);
            AtomicBoolean atomicBoolean = sNotifWidthEnable;
            boolean z18 = (atomicBoolean.get() == z17 && sNotifWidthRatio.get() == iClampRatio && sNotifWidthRatioLand.get() == iClampRatio2) ? false : true;
            atomicBoolean.set(z17);
            sNotifWidthRatio.set(iClampRatio);
            sNotifWidthRatioLand.set(iClampRatio2);
            if (z18) {
                NotifHeaderAlign.refresh();
            }
            sStatusIconLimitEnable.set(bundle.getBoolean("status_icon_limit_enable", true));
            int i3 = bundle.getInt("status_icon_max", 5);
            if (i3 < 1) {
                i3 = 1;
            }
            if (i3 > 7) {
                i3 = 7;
            }
            sStatusIconMax.set(i3);
            int i4 = bundle.getInt("status_icon_dot_mode", 1);
            if (i4 < 0) {
                i4 = 0;
            }
            if (i4 > 3) {
                i4 = 3;
            }
            sStatusIconDotMode.set(i4);
            AtomicBoolean atomicBoolean2 = sPreventBatteryWhitelist;
            atomicBoolean2.set(bundle.getBoolean("prevent_battery_whitelist", true));
            sPowerSavePersist.set(bundle.getBoolean(Constants.PREFS_POWER_SAVE_PERSIST,
                    Constants.DEFAULT_POWER_SAVE_PERSIST));
            sPowerProbe.set(bundle.getBoolean(Constants.PREFS_POWER_DEBUG_GUARD,
                    Constants.DEFAULT_POWER_DEBUG_GUARD));
            sAodFullFix.set(bundle.getBoolean(Constants.PREFS_AOD_FIX, true));
            sIslandDpiFix.set(bundle.getBoolean(Constants.PREFS_ISLAND_DPI_FIX, true));
            sIslandWidthScale.set(bundle.getInt(Constants.PREFS_ISLAND_WIDTH_SCALE, Constants.DEFAULT_ISLAND_WIDTH_SCALE));
            // 大封面媒体岛：开关变化时立刻刷新已显示的岛（关闭则恢复原布局属性）。
            boolean bigCover = bundle.getBoolean(Constants.PREFS_BIG_COVER_ISLAND,
                    Constants.DEFAULT_BIG_COVER_ISLAND);
            if (sBigCoverIsland.getAndSet(bigCover) != bigCover) {
                try {
                    BigCoverIsland.onPrefsChanged();
                } catch (Throwable unused) {
                }
            }
            // 全局背景模糊：越界值一律夹回 0–200。
            int blur = bundle.getInt(Constants.PREFS_GLOBAL_BLUR_PERCENT,
                    Constants.DEFAULT_GLOBAL_BLUR_PERCENT);
            if (blur < Constants.MIN_GLOBAL_BLUR_PERCENT) {
                blur = Constants.MIN_GLOBAL_BLUR_PERCENT;
            }
            if (blur > Constants.MAX_GLOBAL_BLUR_PERCENT) {
                blur = Constants.MAX_GLOBAL_BLUR_PERCENT;
            }
            sGlobalBlurPercent.set(blur);
            this.sSinkEnabled = z;
            this.sGlassEnabled = z2;
            this.sNotifImportance = z16;
            sNotifImportanceFlag.set(z16);
            this.sHideLockFod = z3;
            sHideLockFodFlag.set(z3);
            this.sHideDismissBtn = z4;
            boolean andSet = sHideDismissFlag.getAndSet(z4);
            if (sPrefsLoaded.compareAndSet(false, true)) {
                NotifHeaderAlign.refresh();
            }
            if (andSet && !z4) {
                restoreHiddenDismissViews();
            }
            this.sFocusGlass = z5;
            sFocusGlassFlag.set(z5);
            sAodBatterySyncFlag.set(z6);
            sPinGlassFlag.set(z7);
            boolean shortcutGlass = bundle.getBoolean(Constants.PREFS_SHORTCUT_GLASS,
                    Constants.DEFAULT_SHORTCUT_GLASS);
            sShortcutGlassFlag.set(shortcutGlass);
            boolean pinSwipe = bundle.getBoolean(Constants.PREFS_PIN_SWIPE,
                    Constants.DEFAULT_PIN_SWIPE);
            sPinSwipeFlag.set(pinSwipe);
            sQsEditHideFlag.set(z8);
            sNoFoldHistoryFlag.set(z9);
            sKeepNotifFlag.set(z10);
            sHideBtUnlockFlag.set(z11);
            sMuteScreenOnFlag.set(z12);
            sCancelVibrateScreenOnFlag.set(z13);
            sAllowManageAllFlag.set(z14);
            LogUtil.setEnabled(z15);
            LogUtil.logAlways("设置(真实值同步)：sink=" + z + "，glass=" + z2 + "，hideLockFod=" + z3 + "，hideDismiss=" + z4 + "，focusGlass=" + z5 + "，aodBattery=" + z6 + "，qsEditHide=" + z8 + "，noFoldHistory=" + z9 + "，keepNotif=" + z10 + "，hideBtUnlock=" + z11 + "，muteScreenOn=" + z12 + "，allowManageAll=" + z14 + "，日志=" + z15 + "，通知宽度=" + z17 + "，电池白名单=" + atomicBoolean2.get() + "，快捷方式玻璃=" + shortcutGlass + "，密码滑动=" + pinSwipe);
        } catch (Throwable th) {
            LogUtil.logAlways("设置(真实值同步) 应用失败: " + String.valueOf(th));
        }
    }

    private static Object currentApplication() {
        try {
            return Class.forName("android.app.ActivityThread").getMethod("currentApplication", new Class[0]).invoke(null, new Object[0]);
        } catch (Throwable unused) {
            return null;
        }
    }

    static Context currentSystemUiContext() {
        Object objCurrentApplication = currentApplication();
        if (objCurrentApplication instanceof Context) {
            return (Context) objCurrentApplication;
        }
        return null;
    }

    private void installPluginClassLoaderHooks(ClassLoader classLoader) {
        if (classLoader == null) {
            return;
        }
        try {
            Method declaredMethod = Class.forName("com.android.systemui.shared.plugins.PluginInstance$PluginFactory", false, classLoader).getDeclaredMethod("createClassLoader", new Class[0]);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("plugin-classloader").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.21
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    if (objProceed instanceof ClassLoader) {
                        ClassLoader classLoader2 = (ClassLoader) objProceed;
                        MainHook.this.tryHookQsEditIn(classLoader2);
                        if (MainHook.sGlassLoaders.add(classLoader2)) {
                            MainHook.this.installThirdPartyThemeGlassHooks(classLoader2);
                        }
                        IslandDpiAdapt.install(MainHook.this, classLoader2);
                    }
                    return objProceed;
                }
            });
            LogUtil.logAlways("[QS编辑] 已挂钩 PluginFactory.createClassLoader（插件加载时补挂）");
        } catch (Throwable th) {
            LogUtil.logAlways("[QS编辑] 插件工厂挂钩失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void installThirdPartyThemeGlassHooks(final ClassLoader classLoader) {
        if (classLoader == null) {
            return;
        }
        try {
            final Class<?> cls = Class.forName("miui.systemui.util.ThemeUtils", false, classLoader);
            sPluginThemeUtilsClass = cls;
            if (this.sGlassEnabled) {
                forceThemeUtilsFlags(cls);
            }
            String[] strArr = {"getDefaultPluginTheme", "getDefaultSysUiTheme"};
            for (int i = 0; i < 2; i++) {
                String str = strArr[i];
                try {
                    hook(cls.getMethod(str, new Class[0])).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-getter-" + str).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.22
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            if (MainHook.this.sGlassEnabled) {
                                Class cls2 = MainHook.sPluginThemeUtilsClass;
                                if (cls2 != null) {
                                    MainHook.forceThemeUtilsFlags(cls2);
                                }
                                return true;
                            }
                            return chain.proceed();
                        }
                    });
                } catch (Throwable unused) {
                }
            }
            String[] strArr2 = {"updateDefaultPluginTheme", "updateDefaultSysUiTheme"};
            for (int i2 = 0; i2 < 2; i2++) {
                String str2 = strArr2[i2];
                try {
                    hook(cls.getMethod(str2, new Class[0])).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-update-" + str2).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.23
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object objProceed = chain.proceed();
                            if (MainHook.this.sGlassEnabled) {
                                MainHook.forceThemeUtilsFlags(cls);
                            }
                            return objProceed;
                        }
                    });
                } catch (Throwable unused2) {
                }
            }
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 ThemeUtils getter/updater");
        } catch (Throwable th) {
            LogUtil.log("[三方主题玻璃] ThemeUtils 挂钩失败(本 loader 无此类): " + String.valueOf(th));
        }
        try {
            hook(Class.forName("com.miui.systemui.controlcenter.utils.MiuiMaterialUtils", false, classLoader).getMethod("onDefaultThemeChanged", Boolean.TYPE)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-onDefaultThemeChanged").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.24
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    if (MainHook.this.sGlassEnabled) {
                        return chain.proceed(new Object[]{Boolean.TRUE});
                    }
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 MiuiMaterialUtils.onDefaultThemeChanged");
        } catch (Throwable th2) {
            LogUtil.log("[三方主题玻璃] MiuiMaterialUtils 挂钩失败(本 loader 无此类): " + String.valueOf(th2));
        }
        try {
            hook(Class.forName("miui.systemui.util.MiBlurCompat", false, classLoader).getMethod("getBackgroundMaterialOpenedInDefaultTheme", Context.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-getBgMaterialOpenedInDefaultTheme").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.25
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    if (MainHook.this.sGlassEnabled) {
                        MainHook.forceThemeUtilsFlagsIn(classLoader);
                        return true;
                    }
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 MiBlurCompat.getBackgroundMaterialOpenedInDefaultTheme（强制 true）");
        } catch (Throwable th3) {
            LogUtil.log("[三方主题玻璃] MiBlurCompat 挂钩失败(本 loader 无此类): " + String.valueOf(th3));
        }
        try {
            Class<?> cls2 = Class.forName("miui.systemui.util.ThemeUtils", false, classLoader);
            hook(cls2.getMethod("dispatchConfigurationChanged", Context.class, Configuration.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-dispatchConfigChanged").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.26
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    if (MainHook.this.sGlassEnabled) {
                        MainHook.forceThemeUtilsFlagsIn(classLoader);
                    }
                    return objProceed;
                }
            });
            String[] strArr3 = {"setDefaultPluginTheme", "setDefaultSysUiTheme"};
            for (int i3 = 0; i3 < 2; i3++) {
                String str3 = strArr3[i3];
                try {
                    Method declaredMethod = cls2.getDeclaredMethod(str3, Boolean.TYPE);
                    declaredMethod.setAccessible(true);
                    hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-setter-" + str3).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.27
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object objProceed = chain.proceed();
                            if (MainHook.this.sGlassEnabled) {
                                MainHook.forceThemeUtilsFlagsIn(classLoader);
                            }
                            return objProceed;
                        }
                    });
                } catch (Throwable unused3) {
                }
            }
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 ThemeUtils.dispatchConfigurationChanged + 私有 setter（改完按回 true）");
        } catch (Throwable th4) {
            LogUtil.log("[三方主题玻璃] ThemeUtils 配置/ setter 挂钩失败(本 loader 无此类): " + String.valueOf(th4));
        }
        try {
            hook(Class.forName("miui.systemui.controlcenter.windowview.MiuiDefaultThemeControllerImpl", false, classLoader).getMethod("isDefaultTheme", new Class[0])).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-isDefaultTheme").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.28
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    if (MainHook.this.sGlassEnabled) {
                        Class cls3 = MainHook.sPluginThemeUtilsClass;
                        if (cls3 != null) {
                            MainHook.forceThemeUtilsFlags(cls3);
                        }
                        return true;
                    }
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 MiuiDefaultThemeControllerImpl.isDefaultTheme");
        } catch (Throwable th5) {
            LogUtil.log("[三方主题玻璃] MiuiDefaultThemeControllerImpl 挂钩失败(本 loader 无此类): " + String.valueOf(th5));
        }
        try {
            Class<?> cls3 = Class.forName("com.android.systemui.statusbar.phone.ConfigurationControllerImpl", false, classLoader);
            final Field declaredField = Class.forName("com.miui.utils.MiuiThemeUtils", false, classLoader).getDeclaredField("sDefaultSysUiTheme");
            declaredField.setAccessible(true);
            hook(cls3.getMethod("onConfigurationChanged", Configuration.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-configChanged").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.29
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    if (MainHook.this.sGlassEnabled) {
                        declaredField.setBoolean(null, true);
                    }
                    return objProceed;
                }
            });
            if (this.sGlassEnabled) {
                declaredField.setBoolean(null, true);
            }
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 ConfigurationControllerImpl.onConfigurationChanged");
        } catch (Throwable th6) {
            LogUtil.log("[三方主题玻璃] ConfigurationControllerImpl 挂钩失败(本 loader 无此类): " + String.valueOf(th6));
        }
        installMaterialDiagnostics(classLoader);
    }

    private void installPluginClassLoadGuard() {
        if (sClassLoadGuardInstalled) {
            return;
        }
        try {
            hook(ClassLoader.class.getMethod("loadClass", String.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("tpg-plugin-classload").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.30
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    ClassLoader classLoader;
                    Object arg = chain.getArg(0);
                    if (!(arg instanceof String) || !"miui.systemui.util.ThemeUtils".equals(arg)) {
                        return chain.proceed();
                    }
                    Object objProceed = chain.proceed();
                    if ((objProceed instanceof Class) && (classLoader = ((Class) objProceed).getClassLoader()) != null && MainHook.sGlassLoaders.add(classLoader)) {
                        MainHook.this.installThirdPartyThemeGlassHooks(classLoader);
                    }
                    return objProceed;
                }
            });
            sClassLoadGuardInstalled = true;
            LogUtil.logAlways("[三方主题玻璃] 已挂钩 ClassLoader.loadClass（插件类加载即补挂）");
        } catch (Throwable th) {
            LogUtil.logAlways("[三方主题玻璃] 类加载 guard 挂钩失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void forceThemeUtilsFlags(Class<?> cls) {
        try {
            Field declaredField = cls.getDeclaredField("defaultPluginTheme");
            declaredField.setAccessible(true);
            declaredField.setBoolean(null, true);
            Field declaredField2 = cls.getDeclaredField("defaultSysUiTheme");
            declaredField2.setAccessible(true);
            declaredField2.setBoolean(null, true);
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void diagCount(String str) {
        Map<String, Integer> map = sDiagHits;
        Integer num = map.get(str);
        map.put(str, Integer.valueOf(num != null ? 1 + num.intValue() : 1));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void diag(String str, String str2) {
        if (LogUtil.isEnabled()) {
            long jElapsedRealtime = SystemClock.elapsedRealtime();
            Map<String, Long> map = sDiagLast;
            Long l = map.get(str);
            if (l == null || jElapsedRealtime - l.longValue() >= 3000) {
                map.put(str, Long.valueOf(jElapsedRealtime));
                LogUtil.logAlways("[CC材质诊断] " + str2 + "（累计命中 " + sDiagHits.get(str) + " 次）");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void forceThemeUtilsFlagsIn(ClassLoader classLoader) {
        try {
            forceThemeUtilsFlags(Class.forName("miui.systemui.util.ThemeUtils", false, classLoader));
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String rawThemeFlag(String str) {
        try {
            Class<?> cls = sPluginThemeUtilsClass;
            if (cls == null) {
                return "no-class";
            }
            Field declaredField = cls.getDeclaredField(str);
            declaredField.setAccessible(true);
            return String.valueOf(declaredField.get(null));
        } catch (Throwable th) {
            return "err:" + String.valueOf(th);
        }
    }

    private void installMaterialDiagnostics(ClassLoader classLoader) {
        Field declaredField = null;
        Field declaredField2 = null;
        Method method = null;
        Method method2 = null;
        Object instance = null;
        if (classLoader == null || !sDiagLoaders.add(classLoader)) {
            return;
        }
        try {
            Class<?> cls = Class.forName("miui.systemui.util.ThemeUtils", false, classLoader);
            declaredField = cls.getDeclaredField("defaultPluginTheme");
            declaredField.setAccessible(true);
            declaredField2 = cls.getDeclaredField("defaultSysUiTheme");
            declaredField2.setAccessible(true);
            method = cls.getMethod("getDefaultPluginTheme", new Class[0]);
            method2 = cls.getMethod("getDefaultSysUiTheme", new Class[0]);
            instance = cls.getField("INSTANCE").get(null);
        } catch (Throwable unused) {
        }
        final Object obj = instance;
        final Method method6 = method;
        final Method method7 = method2;
        final Field field3 = declaredField;
        final Field field4 = declaredField2;
        try {
            Class<?> cls3 = Class.forName("miui.systemui.util.MiBlurCompat", false, classLoader);
            final Field declaredField4 = cls3.getDeclaredField("MATERIAL_SUPPORTED");
            declaredField4.setAccessible(true);
            final Method method8 = cls3.getMethod("getBlurCompat", Configuration.class);
            hook(cls3.getMethod("getBackgroundMaterialOpenedInDefaultTheme", Context.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("diag-bgmaterial").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.31
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    String str;
                    String str2 = "?";
                    Object objProceed = chain.proceed();
                    MainHook.diagCount("bgmaterial");
                    int iIntValue = -99;
                    try {
                        Object arg = chain.getArg(0);
                        if (arg instanceof Context) {
                            Object objInvoke = method8.invoke(null, ((Context) arg).getResources().getConfiguration());
                            if (objInvoke instanceof Integer) {
                                iIntValue = ((Integer) objInvoke).intValue();
                            }
                        }
                    } catch (Throwable unused6) {
                    }
                    try {
                        str = "plugin=" + String.valueOf(field3.get(null)) + " sysui=" + String.valueOf(field4.get(null));
                    } catch (Throwable unused7) {
                        str = "?";
                    }
                    try {
                        str2 = "getter(反射调用) plugin=" + String.valueOf(method6.invoke(obj, new Object[0])) + " sysui=" + String.valueOf(method7.invoke(obj, new Object[0]));
                    } catch (Throwable unused8) {
                    }
                    MainHook.diag("bgmaterial", "getBackgroundMaterialOpenedInDefaultTheme=" + String.valueOf(objProceed) + " ┃ MATERIAL_SUPPORTED=" + String.valueOf(declaredField4.get(null)) + " ┃ getBlurCompat(configuration)=" + iIntValue + " ┃ ThemeUtils同loader原始字段 " + str + " ┃ " + str2 + " ┃ （sPluginThemeUtilsClass 那份: " + MainHook.rawThemeFlag("defaultPluginTheme") + "/" + MainHook.rawThemeFlag("defaultSysUiTheme") + "） ┃ glass开关=" + MainHook.this.sGlassEnabled);
                    return objProceed;
                }
            });
            LogUtil.logAlways("[CC材质诊断] 已挂：MiBlurCompat.getBackgroundMaterialOpenedInDefaultTheme（只读）");
        } catch (Throwable th) {
            LogUtil.log("[CC材质诊断] MiBlurCompat 探测未挂: " + String.valueOf(th));
        }
        try {
            hook(Class.forName("miui.systemui.util.MiBackgroundStyle", false, classLoader).getMethod("getMaterialMode", new Class[0])).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("diag-materialmode").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.32
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    MainHook.diagCount("materialmode");
                    MainHook.diag("materialmode", "MiBackgroundStyle.getMaterialMode()=" + String.valueOf(objProceed));
                    return objProceed;
                }
            });
            LogUtil.logAlways("[CC材质诊断] 已挂：MiBackgroundStyle.getMaterialMode（只读）");
        } catch (Throwable th2) {
            LogUtil.log("[CC材质诊断] MiBackgroundStyle 探测未挂: " + String.valueOf(th2));
        }
        try {
            Method declaredMethod2 = Class.forName("miui.systemui.ui.material.MaterialBackgroundExt", false, classLoader).getDeclaredMethod("setMaterialBackground", View.class, Class.forName("miui.systemui.ui.material.MaterialToken", false, classLoader), Boolean.TYPE);
            declaredMethod2.setAccessible(true);
            hook(declaredMethod2).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("diag-setmaterialbg").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.33
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    MainHook.diagCount("setmaterialbg");
                    MainHook.diag("setmaterialbg", "MaterialBackgroundExt.setMaterialBackground 命中（控制中心背景绘制出口）");
                    return objProceed;
                }
            });
            LogUtil.logAlways("[CC材质诊断] 已挂：MaterialBackgroundExt.setMaterialBackground（只读）");
        } catch (Throwable th3) {
            LogUtil.log("[CC材质诊断] MaterialBackgroundExt 探测未挂: " + String.valueOf(th3));
        }
    }

    private void installMediaIslandDefense(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewBinderImpl", false, classLoader);
            Class<?> cls2 = Class.forName("com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewHolder", false, classLoader);
            try {
                hook(cls.getDeclaredMethod("attach", cls2, cls2)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("media-island-attach-guard").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.34
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        try {
                            return chain.proceed();
                        } catch (Throwable th) {
                            if (!LogUtil.hitOnce("island-attach")) {
                                return null;
                            }
                            LogUtil.logAlways("[防御] attach 内崩溃已吞掉（MiPalette）: " + String.valueOf(th));
                            return null;
                        }
                    }
                });
                LogUtil.logAlways("[防御] 已挂钩 attach（吞异常版）");
            } catch (Throwable th) {
                LogUtil.logAlways("[防御] attach 挂钩失败: " + String.valueOf(th));
            }
            try {
                Method methodFindTwoArgMethod = findTwoArgMethod(cls, "setMusicBgShader");
                if (methodFindTwoArgMethod == null) {
                    LogUtil.log("[防御] setMusicBgShader 未找到（跳过）");
                } else {
                    methodFindTwoArgMethod.setAccessible(true);
                    hook(methodFindTwoArgMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("media-island-shader-guard").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.35
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            try {
                                return chain.proceed();
                            } catch (Throwable th2) {
                                if (!LogUtil.hitOnce("island-shader")) {
                                    return null;
                                }
                                LogUtil.logAlways("[防御] setMusicBgShader 内崩溃已吞掉（MiPalette）: " + String.valueOf(th2));
                                return null;
                            }
                        }
                    });
                    LogUtil.logAlways("[防御] 已挂钩 setMusicBgShader（吞异常版）");
                }
            } catch (Throwable th2) {
                LogUtil.logAlways("[防御] setMusicBgShader 挂钩失败: " + String.valueOf(th2));
            }
        } catch (Throwable th3) {
            LogUtil.logAlways("[防御] 媒体岛防御挂钩失败（类未加载等）: " + String.valueOf(th3));
        }
    }

    private static Method findTwoArgMethod(Class<?> cls, String str) {
        for (Method method : cls.getDeclaredMethods()) {
            if (method.getName().equals(str) && method.getParameterCount() == 2) {
                return method;
            }
        }
        return null;
    }

    private void installNotificationImportanceSettingsHooks(ClassLoader classLoader) {
        if (classLoader == null) {
            return;
        }
        try {
            for (Method method : Class.forName("com.android.settings.notification.BaseNotificationSettings", false, classLoader).getDeclaredMethods()) {
                Class<?>[] parameterTypes = method.getParameterTypes();
                if ("setPrefVisible".equals(method.getName()) && parameterTypes.length == 2 && parameterTypes[0].getName().endsWith("Preference") && parameterTypes[1] == Boolean.TYPE) {
                    method.setAccessible(true);
                    hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-pref-visible").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.36
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            if (!MainHook.this.sNotifImportance) {
                                return chain.proceed();
                            }
                            try {
                                Object arg = chain.getArg(0);
                                if (arg != null) {
                                    Object objInvoke = arg.getClass().getMethod("getKey", new Class[0]).invoke(arg, new Object[0]);
                                    for (String str : MainHook.NOTIF_VISIBLE_PREF_KEYS) {
                                        if (str.equals(objInvoke)) {
                                            Object[] array = chain.getArgs().toArray();
                                            array[1] = Boolean.TRUE;
                                            return chain.proceed(array);
                                        }
                                    }
                                }
                            } catch (Throwable unused) {
                            }
                            return chain.proceed();
                        }
                    });
                    LogUtil.logAlways("[通知重要性] 已挂钩 setPrefVisible（放开被隐藏的设置项）");
                    break;
                }
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[通知重要性] 设置项可见性挂钩失败: " + String.valueOf(th));
        }
        try {
            Method declaredMethod = Class.forName("com.android.settings.notification.BaseNotificationSettings", false, classLoader).getDeclaredMethod("isIncludedInFilter", String.class);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-importance-included").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.37
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    return (MainHook.this.sNotifImportance && Boolean.FALSE.equals(objProceed) && "importance".equals(chain.getArg(0))) ? Boolean.TRUE : objProceed;
                }
            });
            LogUtil.logAlways("[通知重要性] 已挂钩 isIncludedInFilter（importance 视为已包含）");
        } catch (Throwable th2) {
            LogUtil.log("[通知重要性] isIncludedInFilter 挂钩失败: " + String.valueOf(th2));
        }
        try {
            Method declaredMethod2 = Class.forName("androidx.preference.Preference", false, classLoader).getDeclaredMethod("callChangeListener", Object.class);
            declaredMethod2.setAccessible(true);
            hook(declaredMethod2).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-importance-ccl").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.38
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    String strAsString = MainHook.asString(MainHook.invokeSafe(chain.getThisObject(), "getKey"));
                    Object objProceed = chain.proceed();
                    if ("importance".equals(strAsString)) {
                        LogUtil.logAlways("[通知重要性] callChangeListener 命中：new=" + String.valueOf(chain.getArg(0)) + " 放行=" + String.valueOf(objProceed));
                    }
                    return objProceed;
                }
            });
            LogUtil.logAlways("[通知重要性] 已挂钩 Preference.callChangeListener（诊断）");
        } catch (Throwable th3) {
            LogUtil.logAlways("[通知重要性] callChangeListener 诊断挂钩失败: " + String.valueOf(th3));
        }
        try {
            Method declaredMethod3 = Class.forName("androidx.preference.Preference", false, classLoader).getDeclaredMethod("persistString", String.class);
            declaredMethod3.setAccessible(true);
            hook(declaredMethod3).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-importance-persist").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.39
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object obj;
                    Object thisObject = chain.getThisObject();
                    Object objProceed = chain.proceed();
                    if (MainHook.this.sNotifImportance && "importance".equals(MainHook.asString(MainHook.invokeSafe(thisObject, "getKey")))) {
                        synchronized (MainHook.sPrefOwner) {
                            obj = MainHook.sPrefOwner.get(thisObject);
                        }
                        Object arg = chain.getArg(0);
                        LogUtil.logAlways("[通知重要性] persistString 命中 value=" + String.valueOf(arg) + " owner=" + (obj == null ? "null" : obj.getClass().getSimpleName()));
                        if (obj != null) {
                            MainHook.applyImportanceChange(obj, arg);
                        }
                    }
                    return objProceed;
                }
            });
            LogUtil.logAlways("[通知重要性] 已挂钩 Preference.persistString（真实触发点）");
        } catch (Throwable th4) {
            LogUtil.logAlways("[通知重要性] persistString 挂钩失败: " + String.valueOf(th4));
        }
        for (String str : Constants.CHANNEL_NOTIF_SETTINGS_CLASSES) {
            Class<?> clsLoadClassQuietly = loadClassQuietly(str, classLoader);
            if (clsLoadClassQuietly == null) {
                LogUtil.log("[通知重要性] 类不存在，跳过: " + str);
            } else {
                String simpleName = clsLoadClassQuietly.getSimpleName();
                hookFragmentLifecycle(clsLoadClassQuietly, "notif-importance-setup-" + simpleName, "setupChannelDefaultPrefs");
                hookFragmentLifecycle(clsLoadClassQuietly, "notif-importance-dependents-" + simpleName, "updateDependents", 1);
                hookFragmentLifecycle(clsLoadClassQuietly, "notif-importance-dependents0-" + simpleName, "updateDependents", 0);
                LogUtil.logAlways("[通知重要性] 已接入 " + str);
            }
        }
        hookFragmentLifecycle(loadClassQuietly("com.android.settings.notification.BaseNotificationSettings", classLoader), "notif-importance-resume", "onResume");
    }

    private static Class<?> loadClassQuietly(String str, ClassLoader classLoader) {
        try {
            return Class.forName(str, false, classLoader);
        } catch (Throwable unused) {
            return null;
        }
    }

    private void hookFragmentLifecycle(Class<?> cls, String str, String str2) {
        hookFragmentLifecycle(cls, str, str2, 0);
    }

    private void hookFragmentLifecycle(Class<?> cls, String str, String str2, int i) {
        Method method;
        if (cls == null) {
            return;
        }
        try {
            Method[] declaredMethods = cls.getDeclaredMethods();
            int length = declaredMethods.length;
            int i2 = 0;
            while (true) {
                if (i2 >= length) {
                    method = null;
                    break;
                }
                method = declaredMethods[i2];
                if (str2.equals(method.getName()) && method.getParameterCount() == i) {
                    break;
                } else {
                    i2++;
                }
            }
            if (method == null) {
                LogUtil.log("[通知重要性] 未找到 " + str2 + "，跳过");
                return;
            }
            method.setAccessible(true);
            hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId(str).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.40
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    if (MainHook.this.sNotifImportance) {
                        MainHook.syncImportancePref(chain.getThisObject());
                    }
                    return objProceed;
                }
            });
            LogUtil.logAlways("[通知重要性] 已挂钩 ChannelNotificationSettings." + str2);
        } catch (Throwable th) {
            LogUtil.logAlways("[通知重要性] " + str2 + " 挂钩失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void syncImportancePref(Object obj) {
        int iAsInt;
        if (obj != null) {
            Boolean bool = Boolean.TRUE;
            ThreadLocal<Boolean> threadLocal = sSyncingImportance;
            if (bool.equals(threadLocal.get())) {
                return;
            }
            threadLocal.set(Boolean.TRUE);
            try {
                if (LogUtil.hitOnce("imp-sync-called")) {
                    LogUtil.logAlways("[通知重要性] sync 触发，settings=" + obj.getClass().getName());
                }
                Object objInvoke = invoke(obj, "findPreference", new Class[]{CharSequence.class}, new Object[]{"importance"});
                if (objInvoke == null) {
                    if (LogUtil.hitOnce("imp-sync-null")) {
                        LogUtil.logAlways("[通知重要性] findPreference(importance) 返回 null（这一页没有该控件）");
                    }
                    threadLocal.remove();
                    return;
                }
                if (LogUtil.hitOnce("imp-sync-found")) {
                    LogUtil.logAlways("[通知重要性] findPreference(importance) 命中: " + objInvoke.getClass().getName());
                }
                invoke(objInvoke, "setVisible", new Class[]{Boolean.TYPE}, new Object[]{Boolean.TRUE});
                Object field = getField(obj, "mChannel");
                if (field != null) {
                    Object objInvoke2 = invoke(field, "getImportance", new Class[0], new Object[0]);
                    if (LogUtil.hitOnce("imp-sync-value")) {
                        LogUtil.logAlways("[通知重要性] 通道当前 importance=" + String.valueOf(objInvoke2));
                    }
                    if ((objInvoke2 instanceof Integer) && ((Integer) objInvoke2).intValue() >= 1) {
                        String strValueOf = String.valueOf(objInvoke2);
                        invoke(objInvoke, "setValue", new Class[]{String.class}, new Object[]{strValueOf});
                        Object field2 = getField(objInvoke, "mSpinner");
                        if (field2 != null && (iAsInt = asInt(invokeSafe(objInvoke, "getValueIndex"), -1)) >= 0) {
                            invoke(field2, "setSelection", new Class[]{Integer.TYPE}, new Object[]{Integer.valueOf(iAsInt)});
                            LogUtil.logAlways("[通知重要性] 显示已对齐：真实值=" + strValueOf + " 选中项=" + iAsInt);
                        }
                    }
                }
                sPrefOwner.put(objInvoke, obj);
                if (sImportanceBound.add(objInvoke)) {
                    bindImportanceListener(obj, objInvoke);
                    LogUtil.logAlways("[通知重要性] importance 下拉已接管（可见 + 回填 + 写回监听）");
                }
                threadLocal.remove();
            } catch (Throwable th) {
                try {
                    LogUtil.logAlways("[通知重要性] 同步 importance 失败: " + String.valueOf(th));
                } finally {
                    sSyncingImportance.remove();
                }
            }
        }
    }

    private static void bindImportanceListener(final Object obj, Object obj2) {
        try {
            ClassLoader classLoader = obj2.getClass().getClassLoader();
            Class<?> cls = Class.forName("androidx.preference.Preference$OnPreferenceChangeListener", false, classLoader);
            invoke(obj2, "setOnPreferenceChangeListener", new Class[]{cls}, new Object[]{Proxy.newProxyInstance(classLoader, new Class[]{cls}, new InvocationHandler() { // from class: com.abel.hyperosglass.os4.MainHook.41
                @Override // java.lang.reflect.InvocationHandler
                public Object invoke(Object obj3, Method method, Object[] objArr) {
                    String name = method.getName();
                    Object obj4 = null;
                    if ("onPreferenceChange".equals(name)) {
                        try {
                            Object obj5 = obj;
                            if (objArr != null && objArr.length >= 2) {
                                obj4 = objArr[1];
                            }
                            MainHook.applyImportanceChange(obj5, obj4);
                        } catch (Throwable unused) {
                        }
                        return Boolean.TRUE;
                    }
                    if ("equals".equals(name)) {
                        return Boolean.valueOf(obj3 == objArr[0]);
                    }
                    if ("hashCode".equals(name)) {
                        return Integer.valueOf(System.identityHashCode(obj3));
                    }
                    return null;
                }
            })});
        } catch (Throwable th) {
            LogUtil.logAlways("[通知重要性] 挂监听失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void applyImportanceChange(Object obj, Object obj2) {
        Object field;
        boolean zUpdateChannelViaCompat;
        if (obj == null || obj2 == null) {
            LogUtil.logAlways("[通知重要性] 写回被跳过（settings 或 value 为空）");
            return;
        }
        try {
            int i = Integer.parseInt(String.valueOf(obj2));
            Boolean bool = Boolean.TRUE;
            ThreadLocal<Boolean> threadLocal = sApplyingImportance;
            if (bool.equals(threadLocal.get())) {
                return;
            }
            Object field2 = getField(obj, "mChannel");
            if (field2 == null) {
                LogUtil.logAlways("[通知重要性] mChannel 为空，放弃写回");
                return;
            }
            int iAsInt = asInt(invokeSafe(field2, "getImportance"), -1);
            if (iAsInt == i && !sLastImportanceApplyFailed) {
                LogUtil.logAlways("[通知重要性] 值未变化(" + i + ")，跳过落盘");
                return;
            }
            threadLocal.set(Boolean.TRUE);
            try {
                setField(obj, "mBackupImportance", Integer.valueOf(i));
                try {
                    boolean z = true;
                    field2.getClass().getMethod("setImportance", Integer.TYPE).invoke(field2, Integer.valueOf(i));
                    try {
                        Method declaredMethod = field2.getClass().getDeclaredMethod("lockFields", Integer.TYPE);
                        declaredMethod.setAccessible(true);
                        declaredMethod.invoke(field2, 4);
                    } catch (Throwable unused) {
                    }
                    Object field3 = getField(obj, "mBackend");
                    String strFirstNonEmpty = firstNonEmpty(asString(getField(obj, "mPkg")), asString(getField(obj, "mTargetPkg")));
                    int iAsInt2 = asInt(getField(obj, "mUid"), -1);
                    if ((strFirstNonEmpty == null || iAsInt2 < 0) && (field = getField(obj, "mAppRow")) != null) {
                        if (strFirstNonEmpty == null) {
                            strFirstNonEmpty = firstNonEmpty(asString(getField(field, "pkg")), asString(getField(field, "mPkg")));
                        }
                        if (iAsInt2 < 0) {
                            iAsInt2 = asInt(getField(field, "uid"), asInt(getField(field, "mUid"), -1));
                        }
                    }
                    LogUtil.logAlways("[通知重要性] 准备落盘 importance=" + i + " prev=" + iAsInt + " pkg=" + strFirstNonEmpty + " uid=" + iAsInt2 + " backend=" + (field3 == null ? "null" : field3.getClass().getSimpleName()));
                    if (field3 == null || strFirstNonEmpty == null || iAsInt2 < 0) {
                        zUpdateChannelViaCompat = false;
                    } else {
                        Method methodFindMethod = findMethod(field3.getClass(), "updateChannel", 3);
                        if (methodFindMethod != null) {
                            try {
                                methodFindMethod.invoke(field3, strFirstNonEmpty, Integer.valueOf(iAsInt2), field2);
                                zUpdateChannelViaCompat = true;
                            } catch (Throwable th) {
                                LogUtil.logAlways("[通知重要性] backend.updateChannel 失败: " + String.valueOf(th));
                                zUpdateChannelViaCompat = false;
                            }
                        } else {
                            LogUtil.logAlways("[通知重要性] backend 上没有 updateChannel(String,int,NotificationChannel)");
                        }
                        zUpdateChannelViaCompat = false;
                    }
                    if (!zUpdateChannelViaCompat && strFirstNonEmpty != null && iAsInt2 >= 0) {
                        zUpdateChannelViaCompat = updateChannelViaCompat(strFirstNonEmpty, iAsInt2, field2);
                    }
                    LogUtil.logAlways("[通知重要性] 落盘结果 ok=" + zUpdateChannelViaCompat + "（setImportance ok=true）");
                    verifyChannelImportance(obj, strFirstNonEmpty, iAsInt2, field2, i);
                    if (zUpdateChannelViaCompat) {
                        z = false;
                    }
                    sLastImportanceApplyFailed = z;
                    refreshDependents(obj);
                    sApplyingImportance.remove();
                } catch (Throwable th2) {
                    LogUtil.logAlways("[通知重要性] setImportance 失败: " + String.valueOf(th2));
                    sApplyingImportance.remove();
                }
            } catch (Throwable th3) {
                sApplyingImportance.remove();
                throw th3;
            }
        } catch (Throwable unused2) {
            LogUtil.logAlways("[通知重要性] 值不是数字，放弃: " + String.valueOf(obj2));
        }
    }

    private static boolean updateChannelViaCompat(String str, int i, Object obj) {
        try {
            for (Method method : Class.forName("com.android.server.notification.NotificationManagerServiceCompat").getDeclaredMethods()) {
                if ("updateNotificationChannelForPackage".equals(method.getName()) && method.getParameterCount() == 3) {
                    method.setAccessible(true);
                    method.invoke(null, str, Integer.valueOf(i), obj);
                    LogUtil.logAlways("[通知重要性] 落盘改走 NotificationManagerServiceCompat ✓");
                    return true;
                }
            }
            LogUtil.logAlways("[通知重要性] compat 类里没有 updateNotificationChannelForPackage");
        } catch (Throwable th) {
            LogUtil.logAlways("[通知重要性] compat 落盘失败: " + String.valueOf(th));
        }
        return false;
    }

    private static void verifyChannelImportance(Object obj, String str, int i, Object obj2, int i2) {
        try {
            String strAsString = asString(invokeSafe(obj2, "getId"));
            Object field = getField(obj, "mNm");
            if (field != null && str != null && strAsString != null) {
                Object objInvoke = null;
                for (Method method : field.getClass().getMethods()) {
                    if ("getNotificationChannelForPackage".equals(method.getName()) || "getNotificationChannel".equals(method.getName())) {
                        Class<?>[] parameterTypes = method.getParameterTypes();
                        try {
                            if (parameterTypes.length == 3 && parameterTypes[0] == String.class && parameterTypes[1] == Integer.TYPE && parameterTypes[2] == String.class) {
                                objInvoke = method.invoke(field, str, Integer.valueOf(i), strAsString);
                            } else if (parameterTypes.length == 1 && parameterTypes[0] == String.class) {
                                objInvoke = method.invoke(field, strAsString);
                            }
                            if (objInvoke != null) {
                                break;
                            }
                        } catch (Throwable unused) {
                            continue;
                        }
                    }
                }
                if (objInvoke == null) {
                    LogUtil.logAlways("[通知重要性] 读回校验：拿不到服务端通道对象，无法确认");
                    return;
                }
                int iAsInt = asInt(invokeSafe(objInvoke, "getImportance"), -1);
                LogUtil.logAlways("[通知重要性] 读回校验：目标=" + i2 + " 服务端=" + iAsInt + (iAsInt == i2 ? " ✓ 已生效" : " ✗ 未被接受"));
                return;
            }
            LogUtil.logAlways("[通知重要性] 读回校验跳过（nm/pkg/id 缺失）");
        } catch (Throwable th) {
            LogUtil.logAlways("[通知重要性] 读回校验异常: " + String.valueOf(th));
        }
    }

    private static void refreshDependents(Object obj) {
        try {
            Method methodFindMethod = findMethod(obj.getClass(), "updateDependents", 1);
            if (methodFindMethod != null) {
                methodFindMethod.invoke(obj, Boolean.TRUE);
                return;
            }
            Method methodFindMethod2 = findMethod(obj.getClass(), "updateDependents", 0);
            if (methodFindMethod2 != null) {
                methodFindMethod2.invoke(obj, new Object[0]);
            }
        } catch (Throwable th) {
            LogUtil.log("[通知重要性] 刷新依赖项失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Object invokeSafe(Object obj, String str) {
        if (obj == null) {
            return null;
        }
        try {
            Method method = obj.getClass().getMethod(str, new Class[0]);
            method.setAccessible(true);
            return method.invoke(obj, new Object[0]);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static int asInt(Object obj, int i) {
        return obj instanceof Integer ? ((Integer) obj).intValue() : i;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String asString(Object obj) {
        if (obj instanceof String) {
            return (String) obj;
        }
        return null;
    }

    private static String firstNonEmpty(String str, String str2) {
        if (str != null && str.length() > 0) {
            return str;
        }
        if (str2 == null || str2.length() <= 0) {
            return null;
        }
        return str2;
    }

    private static Object invoke(Object obj, String str, Class<?>[] clsArr, Object[] objArr) {
        try {
            Method method = obj.getClass().getMethod(str, clsArr);
            method.setAccessible(true);
            return method.invoke(obj, objArr);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static Method findMethod(Class<?> cls, String str, int i) {
        while (cls != null) {
            for (Method method : cls.getDeclaredMethods()) {
                if (str.equals(method.getName()) && method.getParameterCount() == i) {
                    method.setAccessible(true);
                    return method;
                }
            }
            cls = cls.getSuperclass();
        }
        return null;
    }

    private static Field findField(Object obj, String str) {
        for (Class<?> superclass = obj.getClass(); superclass != null && superclass != Object.class; superclass = superclass.getSuperclass()) {
            try {
                Field declaredField = superclass.getDeclaredField(str);
                declaredField.setAccessible(true);
                return declaredField;
            } catch (Throwable unused) {
            }
        }
        return null;
    }

    private static Object getField(Object obj, String str) {
        try {
            Field fieldFindField = findField(obj, str);
            if (fieldFindField == null) {
                return null;
            }
            return fieldFindField.get(obj);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static void setField(Object obj, String str, Object obj2) {
        try {
            Field fieldFindField = findField(obj, str);
            if (fieldFindField != null) {
                fieldFindField.set(obj, obj2);
            }
        } catch (Throwable unused) {
        }
    }

    private void installLockFodHooks(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.miui.keyguard.biometrics.fod.MiuiGxzwAnimManager", false, classLoader);
            try {
                hook(cls.getDeclaredMethod("getFingerIconResource", Boolean.TYPE)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("lockscreen-fod-icon-hide").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.42
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        if (MainHook.sHideLockFodFlag.get() && MainHook.isLockFodAuthen(chain.getThisObject())) {
                            Context contextLockFodContext = MainHook.lockFodContext(chain.getThisObject());
                            if (contextLockFodContext != null && MainHook.isHideResValid(contextLockFodContext)) {
                                if (LogUtil.hitOnce("fod-icon")) {
                                    LogUtil.logAlways("[锁屏指纹] getFingerIconResource 命中（mKeyguardAuthen=true）→ 返回隐藏资源 0x7f080000");
                                }
                                return 2131230720;
                            }
                            return chain.proceed();
                        }
                        return chain.proceed();
                    }
                });
                LogUtil.logAlways("[锁屏指纹] 已挂钩 getFingerIconResource(Z)I");
            } catch (Throwable th) {
                LogUtil.logAlways("[锁屏指纹] getFingerIconResource 挂钩失败: " + String.valueOf(th));
            }
            try {
                hook(cls.getDeclaredMethod("getRecognizingAnimItem", new Class[0])).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("lockscreen-fod-anim-hide").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.43
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        if (MainHook.sHideLockFodFlag.get() && MainHook.isLockFodAuthen(chain.getThisObject())) {
                            Object objLockFodAnimZeroItem = MainHook.lockFodAnimZeroItem(chain.getThisObject());
                            if (LogUtil.hitOnce("fod-anim")) {
                                LogUtil.logAlways("[锁屏指纹] getRecognizingAnimItem 命中（mKeyguardAuthen=true）→ 返回空动画条目 " + (objLockFodAnimZeroItem == null ? "null" : objLockFodAnimZeroItem.getClass().getName()));
                            }
                            return objLockFodAnimZeroItem;
                        }
                        return chain.proceed();
                    }
                });
                LogUtil.logAlways("[锁屏指纹] 已挂钩 getRecognizingAnimItem()");
            } catch (Throwable th2) {
                LogUtil.logAlways("[锁屏指纹] getRecognizingAnimItem 挂钩失败: " + String.valueOf(th2));
            }
        } catch (Throwable th3) {
            LogUtil.logAlways("[锁屏指纹] 类未找到（MiuiGxzwAnimManager 不存在）: " + String.valueOf(th3));
        }
    }

    public static boolean isLockFodAuthen(Object obj) {
        if (obj == null) {
            return false;
        }
        try {
            Field field = sFodAuthenField;
            if (field == null) {
                field = obj.getClass().getField("mKeyguardAuthen");
                sFodAuthenField = field;
            }
            return ((Boolean) field.get(obj)).booleanValue();
        } catch (Throwable unused) {
            return false;
        }
    }

    public static Object lockFodAnimZeroItem(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            Field field = sFodAnimMapField;
            if (field == null) {
                field = obj.getClass().getField("mAnimItemMap");
                sFodAnimMapField = field;
            }
            Object obj2 = field.get(obj);
            if (obj2 instanceof Map) {
                return ((Map) obj2).get(0);
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    public static Context lockFodContext(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            Field field = sFodCtxField;
            if (field == null) {
                field = obj.getClass().getField("mContext");
                sFodCtxField = field;
            }
            Object obj2 = field.get(obj);
            if (obj2 instanceof Context) {
                return (Context) obj2;
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    public static boolean isHideResValid(Context context) {
        Boolean bool = sHideResValid;
        if (bool != null) {
            return bool.booleanValue();
        }
        try {
            String resourceEntryName = context.getResources().getResourceEntryName(2131230720);
            sHideResValid = Boolean.TRUE;
            LogUtil.logAlways("[锁屏指纹] 隐藏资源 0x7f080000 可解析（" + resourceEntryName + "）");
            return true;
        } catch (Throwable th) {
            sHideResValid = Boolean.FALSE;
            LogUtil.logAlways("[锁屏指纹] 隐藏资源 0x7f080000 不可解析，回退原逻辑: " + String.valueOf(th));
            return false;
        }
    }

    private void installHideDismissButtonHook(ClassLoader classLoader) {
        try {
            Method declaredMethod = View.class.getDeclaredMethod("onAttachedToWindow", new Class[0]);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-dismiss-btn-hide").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.44
                private volatile int sId;

                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    if (!MainHook.sPrefsLoaded.get() || !MainHook.sHideDismissFlag.get()) {
                        return chain.proceed();
                    }
                    Object thisObject = chain.getThisObject();
                    if (!(thisObject instanceof View)) {
                        return chain.proceed();
                    }
                    View view = (View) thisObject;
                    int identifier = this.sId;
                    if (identifier == 0) {
                        try {
                            Context context = view.getContext();
                            if (context == null) {
                                return chain.proceed();
                            }
                            identifier = context.getResources().getIdentifier("notification_dismiss_view", "id", "com.android.systemui");
                            if (identifier == 0) {
                                return chain.proceed();
                            }
                            this.sId = identifier;
                            LogUtil.logAlways("[清除按钮] 按钮 id 解析: notification_dismiss_view = " + identifier);
                        } catch (Throwable unused) {
                            return chain.proceed();
                        }
                    }
                    if (view.getId() == identifier) {
                        try {
                            Object parent = view.getParent();
                            View view2 = parent instanceof View ? (View) parent : view;
                            float f = view2.getResources().getDisplayMetrics().density;
                            int i = view2.getResources().getDisplayMetrics().heightPixels;
                            view2.setTranslationX(0.0f);
                            view2.setTranslationY(i + (f * 20.0f));
                            view.setVisibility(4);
                            MainHook.sHiddenDismissViews.put(view, view2);
                            if (LogUtil.hitOnce("dismiss-hide")) {
                                LogUtil.logAlways("[清除按钮] 已隐藏：图标 INVISIBLE + 容器下移到屏底之外（+" + i + "px）按钮类=" + view.getClass().getName() + " 容器类=" + view2.getClass().getName());
                            }
                        } catch (Throwable unused2) {
                        }
                    }
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[清除按钮] 已挂钩 View.onAttachedToWindow（id 精准过滤，每次 attach 隐藏）");
        } catch (Throwable th) {
            LogUtil.logAlways("[清除按钮] 挂钩失败: " + String.valueOf(th));
        }
    }

    private static void restoreHiddenDismissViews() {
        try {
            new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: com.abel.hyperosglass.os4.MainHook.45
                @Override // java.lang.Runnable
                public void run() {
                    int i;
                    synchronized (MainHook.sHiddenDismissViews) {
                        i = 0;
                        for (Map.Entry entry : MainHook.sHiddenDismissViews.entrySet()) {
                            try {
                                View view = (View) entry.getKey();
                                View view2 = (View) entry.getValue();
                                if (view != null) {
                                    view.setVisibility(0);
                                    i++;
                                }
                                if (view2 != null) {
                                    view2.setTranslationY(0.0f);
                                }
                            } catch (Throwable unused) {
                            }
                        }
                        MainHook.sHiddenDismissViews.clear();
                    }
                    LogUtil.logAlways("[清除按钮] 开关已关闭，已还原 " + i + " 个被隐藏的按钮");
                }
            });
        } catch (Throwable th) {
            LogUtil.logAlways("[清除按钮] 还原失败: " + String.valueOf(th));
        }
    }

    private void installFocusGlassHooks(final ClassLoader classLoader) {
        try {
            Context contextCurrentAppContext = currentAppContext();
            if (contextCurrentAppContext != null) {
                fillFocusGlassParams(contextCurrentAppContext, classLoader);
            }
            for (String str : Constants.FOCUS_GLASS_CLASSES) {
                try {
                    Method declaredMethod = Class.forName(str, false, classLoader).getDeclaredMethod("apply", Object.class, Context.class);
                    declaredMethod.setAccessible(true);
                    hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("focus-glass-params-lazy").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.46
                        private boolean sFilled;

                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            if (this.sFilled) {
                                return chain.proceed();
                            }
                            if (MainHook.sFocusGlassFlag.get()) {
                                this.sFilled = true;
                                Object arg = chain.getArg(1);
                                if (arg instanceof Context) {
                                    MainHook.fillFocusGlassParams((Context) arg, classLoader);
                                }
                            }
                            return chain.proceed();
                        }
                    });
                } catch (Throwable unused) {
                }
            }
            LogUtil.logAlways("[焦点玻璃] 已挂钩 4 个 Focus 类 apply（懒填充兜底）");
        } catch (Throwable th) {
            LogUtil.logAlways("[焦点玻璃] glassParamsArray 处理失败: " + String.valueOf(th));
        }
    }

    public static void fillFocusGlassParams(Context context, ClassLoader classLoader) {
        try {
            int identifier = context.getResources().getIdentifier("notification_glass_params_normal", "array", "com.android.systemui");
            if (identifier == 0) {
                return;
            }
            String[] stringArray = context.getResources().getStringArray(identifier);
            int length = stringArray.length;
            float[] fArr = new float[length];
            for (int i = 0; i < stringArray.length; i++) {
                try {
                    fArr[i] = Float.parseFloat(stringArray[i]);
                } catch (Throwable unused) {
                    fArr[i] = 0.0f;
                }
            }
            for (String str : Constants.FOCUS_GLASS_CLASSES) {
                try {
                    Class.forName(str, false, classLoader).getField("glassParamsArray").set(null, fArr);
                } catch (Throwable unused2) {
                }
            }
            LogUtil.logAlways("[焦点玻璃] 已填充 glassParamsArray（notification_glass_params_normal len=" + length + "）");
        } catch (Throwable unused3) {
        }
    }

    private static Context currentAppContext() {
        try {
            Object objCurrentApplication = currentApplication();
            if (objCurrentApplication instanceof Context) {
                return (Context) objCurrentApplication;
            }
        } catch (Throwable unused) {
        }
        return null;
    }

    private void installNotificationSinkHooks(ClassLoader classLoader) {
        LogUtil.logAlways("[下沉] installNotificationSinkHooks 开始，sSinkEnabled=" + this.sSinkEnabled);
        try {
            if (sinkHooked.add("com.android.systemui.statusbar.notification.stack.domain.interactor.SharedNotificationContainerInteractor$useExtraShelfSpace$1")) {
                hook(Class.forName("com.android.systemui.statusbar.notification.stack.domain.interactor.SharedNotificationContainerInteractor$useExtraShelfSpace$1", false, classLoader).getDeclaredMethod("invokeSuspend", Object.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("lockscreen-notification-ignore-shelf").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.47
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        if (MainHook.this.sSinkEnabled) {
                            if (LogUtil.hitOnce("sink-flow1")) {
                                LogUtil.logAlways("[下沉] flow1 被调用，sink=" + MainHook.this.sSinkEnabled + " -> 返回 false（下沉）");
                            }
                            return Boolean.FALSE;
                        }
                        return chain.proceed();
                    }
                });
                LogUtil.logAlways("[下沉] 已挂钩 useExtraShelfSpace 通知下沉");
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[下沉] useExtraShelfSpace 挂钩失败（类未找到等 loadClass）: " + String.valueOf(th));
            sinkHooked.remove("com.android.systemui.statusbar.notification.stack.domain.interactor.SharedNotificationContainerInteractor$useExtraShelfSpace$1");
        }
        try {
            if (sinkHooked.add("com.android.keyguard.panel.KeyguardPanelViewController$nsslLockYPosition_delegate$lambda$104$$inlined$combine$1$3")) {
                final Class<?> cls = Class.forName("com.android.keyguard.panel.KeyguardPanelViewController$nsslLockYPosition_delegate$lambda$104$$inlined$combine$1$3", false, classLoader);
                hook(cls.getDeclaredMethod("invokeSuspend", Object.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("lockscreen-notification-sink-position").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.48
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        if (MainHook.this.sSinkEnabled) {
                            try {
                                Field declaredField = MainHook.sFlow2Field;
                                if (declaredField == null) {
                                    declaredField = cls.getDeclaredField("L$1");
                                    declaredField.setAccessible(true);
                                    MainHook.sFlow2Field = declaredField;
                                }
                                Object obj = declaredField.get(chain.getThisObject());
                                if (obj instanceof Object[]) {
                                    Object[] objArr = (Object[]) obj;
                                    if (LogUtil.hitOnce("sink-flow2")) {
                                        LogUtil.logAlways("[下沉] flow2 被调用，sink=" + MainHook.this.sSinkEnabled + "，L$1=Object[] len=" + objArr.length);
                                    }
                                    if (objArr.length > 6) {
                                        objArr[6] = false;
                                    }
                                } else if (LogUtil.hitOnce("sink-flow2-nonarray")) {
                                    StringBuilder sb = new StringBuilder("[下沉] flow2 L$1 非数组: ");
                                    sb.append(obj == null ? "null" : obj.getClass().getName());
                                    LogUtil.logAlways(sb.toString());
                                }
                            } catch (Throwable th2) {
                                if (LogUtil.hitOnce("sink-flow2-fail")) {
                                    LogUtil.logAlways("[下沉] flow2 改 L$1 失败: " + String.valueOf(th2));
                                }
                            }
                        }
                        return chain.proceed();
                    }
                });
                LogUtil.logAlways("[下沉] 已挂钩 通知位置 flow");
            }
        } catch (Throwable th2) {
            LogUtil.logAlways("[下沉] 通知位置 flow 挂钩失败（类未找到等 loadClass）: " + String.valueOf(th2));
            sinkHooked.remove("com.android.keyguard.panel.KeyguardPanelViewController$nsslLockYPosition_delegate$lambda$104$$inlined$combine$1$3");
        }
    }

    private void installAodBatteryHooks(ClassLoader classLoader) {
        LogUtil.logAlways("[息屏电池] installAodBatteryHooks 调用, flag=" + sAodBatterySyncFlag.get());
        installAodCombineHook(classLoader);
        installAodBatteryModeHook(classLoader);
        installAodFullAodHook(classLoader);
    }

    private void installAodCombineHook(ClassLoader classLoader) {
        try {
            Method declaredMethod = Class.forName("com.android.systemui.statusbar.ui.viewmodel.KeyguardStatusBarViewModel$special$$inlined$combine$1$3", false, classLoader).getDeclaredMethod("invoke", Object.class, Object.class, Object.class);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("aod-battery-combine").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.49
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installAodCombineHook$17(chain);
                }
            });
            LogUtil.logAlways("[息屏电池] 已挂钩 combine（AOD 下状态栏可见）");
        } catch (Throwable th) {
            LogUtil.logAlways("[息屏电池] combine 挂钩失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installAodCombineHook$17(XposedInterface.Chain chain) throws Throwable {
        if (!sAodBatterySyncFlag.get()) {
            return chain.proceed();
        }
        Object arg = chain.getArg(1);
        if (arg instanceof Object[]) {
            Object[] objArr = (Object[]) arg;
            if (objArr.length == 9) {
                boolean zEquals = Boolean.TRUE.equals(objArr[3]);
                sAodDozing = zEquals;
                LogUtil.log("[息屏电池] combine dozing=" + zEquals + " fullAod=" + String.valueOf(objArr[6]));
                if (zEquals && !Boolean.TRUE.equals(objArr[6])) {
                    objArr[6] = Boolean.TRUE;
                    LogUtil.log("[息屏电池] combine 强制 fullAod=true（AOD 状态栏可见）");
                }
            }
        }
        return chain.proceed();
    }

    private void installAodBatteryModeHook(ClassLoader classLoader) {
        try {
            Method declaredMethod = Class.forName("com.android.systemui.statusbar.views.MiuiBatteryMeterView", false, classLoader).getDeclaredMethod("toggleAodMode", Boolean.TYPE);
            declaredMethod.setAccessible(true);
            hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("aod-battery-mode").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.50
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installAodBatteryModeHook$18(chain);
                }
            });
            LogUtil.logAlways("[息屏电池] 已挂钩 com.android.systemui.statusbar.views.MiuiBatteryMeterView.toggleAodMode");
        } catch (Throwable th) {
            LogUtil.logAlways("[息屏电池] toggleAodMode 挂钩失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installAodBatteryModeHook$18(XposedInterface.Chain chain) throws Throwable {
        if (!sAodBatterySyncFlag.get()) {
            return chain.proceed();
        }
        if (Boolean.TRUE.equals(chain.getArg(0))) {
            sAodDozing = true;
            LogUtil.log("[息屏电池] 进入AOD: toggleAodMode(true)→强制false（系统状态栏样式）");
            Object[] array = chain.getArgs().toArray();
            array[0] = Boolean.FALSE;
            return chain.proceed(array);
        }
        sAodDozing = false;
        LogUtil.log("[息屏电池] 退出AOD: toggleAodMode(false), sAodDozing=false");
        return chain.proceed();
    }

    private void installAodFullAodHook(ClassLoader classLoader) {
        try {
            Method method = null;
            for (Class<?> cls = Class.forName("com.android.systemui.statusbar.phone.KeyguardStatusBarViewControllerInject", false, classLoader); cls != null && method == null; cls = cls.getSuperclass()) {
                for (Method method2 : cls.getDeclaredMethods()) {
                    if (method2.getName().equals("animateFullAod") && method2.getParameterTypes().length == 2) {
                        method = method2;
                        break;
                    }
                }
            }
            if (method == null) {
                LogUtil.logAlways("[息屏电池] 未找到 animateFullAod（含父类链）");
                return;
            }
            method.setAccessible(true);
            String name = method.getDeclaringClass().getName();
            hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("aod-battery-fullaod").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.MainHook.51
                public final Object intercept(XposedInterface.Chain chain) throws Throwable {
                    return MainHook.lambda$installAodFullAodHook$19(chain);
                }
            });
            LogUtil.logAlways("[息屏电池] 已挂钩 " + name + ".animateFullAod");
        } catch (Throwable th) {
            LogUtil.logAlways("[息屏电池] animateFullAod 挂钩失败: " + String.valueOf(th));
        }
    }

    static Object lambda$installAodFullAodHook$19(XposedInterface.Chain chain) throws Throwable {
        if (!sAodBatterySyncFlag.get()) {
            return chain.proceed();
        }
        boolean zEquals = Boolean.TRUE.equals(chain.getArg(0));
        sAodDozing = !zEquals;
        LogUtil.log("[息屏电池] animateFullAod(a=" + zEquals + ") → sAodDozing=" + sAodDozing);
        return chain.proceed();
    }
}
