package com.abel.hyperosglass.os4;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 全屏息屏（全屏 AOD）修复，移植自独立模块 18FoldAOD（com.eta.aodfullfix）。
 *
 * <p>要点：HyperOS 在折叠屏上按 {@code screenLayout & 0xF} 判断「大屏」，
 * 外屏只要 sw≥480dp 就会被当成大屏，再叠加 {@code inner_screen_support_aod_fullscreen=false}，
 * 于是锁屏后直接黑屏、不进 AOD；内屏则完全没有全屏 AOD。
 *
 * <p>这里在外层 display 0 上强制走全屏 AOD 分支，并把内屏支持标志翻成 true：
 * <ul>
 *   <li>{@code com.miui.aod.Utils.isCurrentScreenSupportFsAod} → true（display 0）</li>
 *   <li>{@code com.miui.aod.Utils.inLargeScreen} → false（display 0）</li>
 *   <li>{@code com.miui.aod.Utils.isInnerScreenSupportFsAod} → true</li>
 *   <li>{@code DozeHost.isFullAod} / {@code MiuiFullAodAdapter.setDozeScreenBrightness} 配合</li>
 *   <li>SystemUI 的 {@code DozeServiceHostInjector.isCurrentScreenFullAodEnabled} → true</li>
 *   <li>{@code MiuiConfigs.INNER_SCREEN_SUPPORT_FULL_AOD} → true</li>
 * </ul>
 *
 * <p>不触碰任何显示电源状态机字段，只改判断结果与一个静态配置标志。
 */
final class AodFix {

    private static final String TAG = "[AOD]";

    private static volatile XposedModule sModule;
    private static volatile boolean sInstalled;
    private static volatile boolean sSystemUiHooked;
    /** 亮度下发期间置位：此时 isFullAod 必须返回 false，框架的 doze 亮度才下得去。 */
    private static volatile boolean sInDozeBrightness;

    private AodFix() {
    }

    /** 由 MainHook.onModuleLoaded 调用；只在 AOD 相关进程里挂 ClassLoader 守卫。 */
    static void onModuleLoaded(XposedModule module, String processName) {
        sModule = module;
        if (processName == null) {
            return;
        }
        if (!"com.android.systemui".equals(processName) && !"com.miui.aod".equals(processName)) {
            return;
        }
        installClassLoaderGuard(processName);
    }

    /** 由 MainHook.onPackageLoaded 调用。 */
    static void install(XposedModule module, ClassLoader cl, String pkg) {
        sModule = module;
        if (cl == null || !enabled()) {
            return;
        }
        if ("com.android.systemui".equals(pkg)) {
            installSystemUi(cl);
        }
        if (sInstalled) {
            return;
        }
        try {
            installClass(Class.forName("com.miui.aod.Utils", false, cl), pkg);
        } catch (Throwable ignored) {
            // 不是 AOD 进程
        }
    }

    private static boolean enabled() {
        return MainHook.sAodFullFix.get();
    }

    private static final XposedInterface.Hooker FS_AOD = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) throws Throwable {
            Object ctx = chain.getArg(0);
            if (displayIdOf(ctx) == 0) {
                note("isCurrentScreenSupportFsAod", ctx);
                return Boolean.TRUE;
            }
            return chain.proceed();
        }
    };

    private static final XposedInterface.Hooker LARGE_SCREEN = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) throws Throwable {
            Object ctx = chain.getArg(0);
            if (displayIdOf(ctx) == 0) {
                note("inLargeScreen", ctx);
                return Boolean.FALSE;
            }
            return chain.proceed();
        }
    };

    private static final XposedInterface.Hooker INNER_FS_AOD = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) {
            return Boolean.TRUE;
        }
    };

    /**
     * DozeService 自己的 setDozeScreenBrightness 在入口就判断 isFullAod() 并直接 return，
     * 亮度根本不下发，面板先掉到 0 —— 内屏「黑屏一下再进 AOD」就是这条路径。
     * 这里在调用期间同样让 isFullAod() 返回 false。
     */
    private static final XposedInterface.Hooker DOZE_SERVICE_BRIGHTNESS =
            new XposedInterface.Hooker() {
                @Override
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    sInDozeBrightness = true;
                    try {
                        return chain.proceed();
                    } finally {
                        sInDozeBrightness = false;
                    }
                }
            };

    private static volatile java.lang.reflect.Method sStateGetBrightness;
    private static volatile java.lang.reflect.Method sStateBuilderFrom;
    private static volatile java.lang.reflect.Method sStateSetBrightness;
    private static volatile java.lang.reflect.Method sStateBuild;

    /** system_server：doze 亮度重映射（只改数值，不碰显示状态机）。 */
    private static final XposedInterface.Hooker DOZE_STRATEGY_STATE =
            new XposedInterface.Hooker() {
                @Override
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object state = chain.proceed();
                    BrightnessConfig cfg = BrightnessConfig.current();
                    if (state == null || !cfg.enabled) {
                        return state;
                    }
                    try {
                        float b = (Float) sStateGetBrightness.invoke(state);
                        float nb = cfg.map(b);
                        if (Math.abs(nb - b) < 1.0e-4f) {
                            return state;
                        }
                        Object builder = sStateBuilderFrom.invoke(null, state);
                        sStateSetBrightness.invoke(builder, nb);
                        Object out = sStateBuild.invoke(builder);
                        return out == null ? state : out;
                    } catch (Throwable t) {
                        return state;
                    }
                }
            };

    private static final XposedInterface.Hooker OFFLOAD_DOZE =
            new XposedInterface.Hooker() {
                @Override
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object raw = chain.proceed();
                    BrightnessConfig cfg = BrightnessConfig.current();
                    if (!(raw instanceof Float) || !cfg.enabled) {
                        return raw;
                    }
                    float b = (Float) raw;
                    float nb = cfg.map(b);
                    return Math.abs(nb - b) < 1.0e-4f ? raw : nb;
                }
            };

    /** system_server 入口：DozeBrightnessStrategy / DisplayPowerController 的 doze 亮度。 */
    static void installSystemServer(XposedModule module, ClassLoader cl) {
        sModule = module;
        if (cl == null) {
            cl = ClassLoader.getSystemClassLoader();
        }
        try {
            Class<?> stateCls = Class.forName("com.android.server.display.DisplayBrightnessState", false, cl);
            Class<?> builderCls = Class.forName(
                    "com.android.server.display.DisplayBrightnessState$Builder", false, cl);
            sStateGetBrightness = stateCls.getMethod("getBrightness");
            sStateBuilderFrom = builderCls.getMethod("from", stateCls);
            sStateSetBrightness = builderCls.getMethod("setBrightness", float.class);
            sStateBuild = builderCls.getMethod("build");

            int n = 0;
            Class<?> strategy = Class.forName(
                    "com.android.server.display.brightness.strategy.DozeBrightnessStrategy", false, cl);
            for (Method method : strategy.getDeclaredMethods()) {
                if ("updateBrightness".equals(method.getName()) && method.getParameterCount() == 1) {
                    module.hook(method).setId("aodDozeStrategyBrightness").intercept(DOZE_STRATEGY_STATE);
                    n++;
                }
            }
            try {
                Class<?> dpc = Class.forName("com.android.server.display.DisplayPowerController", false, cl);
                for (Method method : dpc.getDeclaredMethods()) {
                    if ("getDozeBrightnessForOffload".equals(method.getName())
                            && method.getParameterCount() == 0
                            && method.getReturnType() == float.class) {
                        module.hook(method).setId("aodOffloadDozeBrightness").intercept(OFFLOAD_DOZE);
                        n++;
                    }
                }
            } catch (Throwable ignored) {
            }
            LogUtil.logAlways(TAG + " system_server brightness hooks: " + n);
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " system_server brightness failed: " + t);
        }
    }

    private static final XposedInterface.Hooker RETURN_TRUE = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) {
            return Boolean.TRUE;
        }
    };

    private static void installClassLoaderGuard(String processName) {
        XposedModule m = sModule;
        if (m == null) {
            return;
        }
        try {
            Method loadClass = ClassLoader.class.getDeclaredMethod("loadClass", String.class);
            final XposedInterface.HookHandle[] handle = new XposedInterface.HookHandle[1];
            handle[0] = m.hook(loadClass).setId("aodClGuard").intercept(new XposedInterface.Hooker() {
                @Override
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object result = chain.proceed();
                    if (sInstalled) {
                        unhookQuietly(handle[0]);
                        return result;
                    }
                    try {
                        Object arg = chain.getArg(0);
                        if (arg instanceof String && "com.miui.aod.Utils".equals(arg)
                                && result instanceof Class) {
                            XposedModule mm = sModule;
                            if (mm != null) {
                                installClass((Class<?>) result, "ClassLoader.loadClass");
                            }
                            unhookQuietly(handle[0]);
                        }
                    } catch (Throwable ignored) {
                    }
                    return result;
                }
            });
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " guard install failed: " + t);
        }
    }

    private static void unhookQuietly(XposedInterface.HookHandle handle) {
        if (handle == null) {
            return;
        }
        try {
            handle.unhook();
        } catch (Throwable ignored) {
        }
    }

    private static void installSystemUi(ClassLoader cl) {
        if (sSystemUiHooked) {
            return;
        }
        sSystemUiHooked = true;
        XposedModule m = sModule;
        if (m == null) {
            return;
        }
        try {
            Class<?> injector = Class.forName(
                    "com.android.keyguard.injector.DozeServiceHostInjector", false, cl);
            for (Method method : injector.getDeclaredMethods()) {
                if ("isCurrentScreenFullAodEnabled".equals(method.getName())
                        && method.getReturnType() == boolean.class
                        && method.getParameterCount() == 0) {
                    m.hook(method).setId("aodSysUi").intercept(RETURN_TRUE);
                    LogUtil.logAlways(TAG + " hooked DozeServiceHostInjector.isCurrentScreenFullAodEnabled");
                }
            }
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " systemui hook failed: " + t);
        }
        hookDozeService(cl);
        try {
            Class<?> configs = Class.forName("com.miui.utils.configs.MiuiConfigs", false, cl);
            Field f = configs.getDeclaredField("INNER_SCREEN_SUPPORT_FULL_AOD");
            f.setAccessible(true);
            boolean before = f.getBoolean(null);
            f.setBoolean(null, true);
            LogUtil.logAlways(TAG + " INNER_SCREEN_SUPPORT_FULL_AOD " + before + " -> "
                    + f.getBoolean(null));
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " MiuiConfigs flag not writable: " + t);
        }
    }

    private static synchronized void installClass(Class<?> utils, String source) {
        if (sInstalled) {
            return;
        }
        XposedModule m = sModule;
        if (m == null) {
            return;
        }
        sInstalled = true;
        int count = 0;
        try {
            for (Method method : utils.getDeclaredMethods()) {
                if (method.getReturnType() != boolean.class) {
                    continue;
                }
                String name = method.getName();
                try {
                    if ("isCurrentScreenSupportFsAod".equals(name)) {
                        m.hook(method).setId("aodFsAod").intercept(FS_AOD);
                        count++;
                    } else if ("isInnerScreenSupportFsAod".equals(name)) {
                        m.hook(method).setId("aodInnerFsAod").intercept(INNER_FS_AOD);
                        count++;
                    } else if ("inLargeScreen".equals(name)) {
                        m.hook(method).setId("aodLargeScreen").intercept(LARGE_SCREEN);
                        count++;
                    }
                } catch (Throwable t) {
                    LogUtil.logAlways(TAG + " hook " + name + " failed: " + t);
                }
            }
            count += hookAodBrightness(utils.getClassLoader());
            count += hookDozeService(utils.getClassLoader());
            LogUtil.logAlways(TAG + " hooked " + count + " method(s) via " + source);
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " installClass failed: " + t);
        }
    }

    /** DozeService.setDozeScreenBrightness(int) —— SystemUI 进程里跑的那条路径。 */
    private static int hookDozeService(ClassLoader cl) {
        XposedModule m = sModule;
        if (m == null) {
            return 0;
        }
        int n = 0;
        try {
            Class<?> service = Class.forName("com.miui.aod.doze.DozeService", false, cl);
            for (Method method : service.getDeclaredMethods()) {
                if ("setDozeScreenBrightness".equals(method.getName())
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == int.class) {
                    m.hook(method).setId("aodDozeServiceBrightness").intercept(DOZE_SERVICE_BRIGHTNESS);
                    n++;
                }
            }
            LogUtil.logAlways(TAG + " DozeService hook: " + n);
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " DozeService hook failed: " + t);
        }
        return n;
    }

    private static int hookAodBrightness(ClassLoader cl) {
        XposedModule m = sModule;
        if (m == null) {
            return 0;
        }
        int n = 0;
        try {
            Class<?> adapter = Class.forName("com.miui.aod.doze.MiuiFullAodAdapter", false, cl);
            for (Method method : adapter.getDeclaredMethods()) {
                if ("setDozeScreenBrightness".equals(method.getName())
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == int.class) {
                    m.hook(method).setId("aodDozeBrightness").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            sInDozeBrightness = true;
                            try {
                                return chain.proceed();
                            } finally {
                                sInDozeBrightness = false;
                            }
                        }
                    });
                    n++;
                }
            }
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " adapter hook failed: " + t);
        }
        try {
            Class<?> host = Class.forName("com.miui.aod.DozeHost", false, cl);
            for (Method method : host.getDeclaredMethods()) {
                if ("isFullAod".equals(method.getName()) && method.getParameterCount() == 0
                        && method.getReturnType() == boolean.class) {
                    m.hook(method).setId("aodIsFullAod").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            if (sInDozeBrightness) {
                                return Boolean.FALSE;
                            }
                            return chain.proceed();
                        }
                    });
                    n++;
                }
            }
        } catch (Throwable t) {
            LogUtil.logAlways(TAG + " isFullAod hook failed: " + t);
        }
        return n;
    }

    private static int displayIdOf(Object ctx) {
        if (ctx == null) {
            return -1;
        }
        try {
            Method getDisplay = Class.forName("android.content.Context").getMethod("getDisplay");
            Object display = getDisplay.invoke(ctx);
            if (display == null) {
                return -1;
            }
            Method getDisplayId = Class.forName("android.view.Display").getMethod("getDisplayId");
            Object id = getDisplayId.invoke(display);
            return id instanceof Integer ? (Integer) id : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static void note(String method, Object ctx) {
        try {
            Object res = Class.forName("android.content.Context").getMethod("getResources").invoke(ctx);
            Object cfg = Class.forName("android.content.res.Resources")
                    .getMethod("getConfiguration").invoke(res);
            Class<?> cfgClass = Class.forName("android.content.res.Configuration");
            int screenLayout = cfgClass.getField("screenLayout").getInt(cfg);
            int sw = cfgClass.getField("smallestScreenWidthDp").getInt(cfg);
            int dpi = cfgClass.getField("densityDpi").getInt(cfg);
            LogUtil.logAlways(TAG + " " + method + " display=0 sw=" + sw + " dpi=" + dpi
                    + " size=" + (screenLayout & 0xF));
        } catch (Throwable ignored) {
        }
    }
}
