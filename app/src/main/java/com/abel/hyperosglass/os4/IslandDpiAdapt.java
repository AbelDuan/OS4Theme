package com.abel.hyperosglass.os4;

import android.content.res.Resources;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/* JADX INFO: loaded from: classes.dex */
final class IslandDpiAdapt {
    private static final String BASE_CLASS = "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView";
    private static final float CUTOUT_PX = 54.0f;
    private static final float FACTOR = 7.5f;
    private static final String HELPER_CLASS = "miui.systemui.dynamicisland.window.content.helpers.DynamicIslandContentViewPhoneHelper";
    private static volatile Field sCutoutField = null;
    private static volatile Class<?> sCutoutOwner = null;
    private static volatile Class<?> sHookedClass = null;
    private static volatile boolean sInstalling = false;
    private static volatile int sPhysDpi = -1;
    private static volatile boolean sWatching = false;

    private IslandDpiAdapt() {
    }

    static void watchPluginClassLoad(final XposedModule xposedModule) {
        if (sWatching) {
            return;
        }
        sWatching = true;
        try {
            xposedModule.hook(ClassLoader.class.getMethod("loadClass", String.class)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("island-classload").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.IslandDpiAdapt.1
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    ClassLoader classLoader;
                    Object arg = chain.getArg(0);
                    Object objProceed = chain.proceed();
                    try {
                        if ((arg instanceof String) && (objProceed instanceof Class) && ((String) arg).startsWith("miui.systemui.dynamicisland.window.content.") && (classLoader = ((Class) objProceed).getClassLoader()) != null) {
                            IslandDpiAdapt.install(xposedModule, classLoader);
                        }
                    } catch (Throwable unused) {
                    }
                    return objProceed;
                }
            });
            Log.i("OS4THEMER", "classload watcher installed");
        } catch (Throwable th) {
            Log.e("OS4THEMER", "classload watcher fail: " + String.valueOf(th));
        }
    }

    static void install(XposedModule xposedModule, ClassLoader classLoader) {
        if (classLoader == null || sInstalling) {
            return;
        }
        sInstalling = true;
        try {
            Class<?> clsFindClass = findClass(classLoader, BASE_CLASS);
            if (clsFindClass == null) {
                sInstalling = false;
            } else if (sHookedClass == clsFindClass) {
                sInstalling = false;
            } else {
                sHookedClass = clsFindClass;
                installParamsHook(xposedModule, classLoader);
            }
        } catch (Throwable th) {
            try {
                LogUtil.logAlways("[超级岛] 安装失败: " + String.valueOf(th));
            } finally {
                sInstalling = false;
            }
        }
    }

    private static Class<?> findClass(ClassLoader classLoader, String str) {
        while (classLoader != null) {
            try {
                return Class.forName(str, false, classLoader);
            } catch (Throwable unused) {
                classLoader = classLoader.getParent();
            }
        }
        return null;
    }

    private static void installParamsHook(XposedModule xposedModule, ClassLoader classLoader) {
        Method method;
        try {
            Class<?> clsFindClass = findClass(classLoader, HELPER_CLASS);
            if (clsFindClass == null) {
                Log.e("OS4THEMER", "helper class not found");
                return;
            }
            Method[] declaredMethods = clsFindClass.getDeclaredMethods();
            int length = declaredMethods.length;
            int i = 0;
            while (true) {
                if (i >= length) {
                    method = null;
                    break;
                }
                method = declaredMethods[i];
                if ("calculateBigIslandWidth".equals(method.getName()) && method.getParameterCount() == 1) {
                    break;
                } else {
                    i++;
                }
            }
            if (method == null) {
                Log.e("OS4THEMER", "helper.calculateBigIslandWidth not found");
                return;
            }
            method.setAccessible(true);
            xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("island-params").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.IslandDpiAdapt.2
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object arg = chain.getArg(0);
                    if (MainHook.sIslandDpiFix.get()) {
                        IslandDpiAdapt.patchCutout(arg);
                    }
                    Object result = chain.proceed();
                    try {
                        LogUtil.log("[岛宽] calculateBigIslandWidth=" + result
                                + " scale=" + MainHook.sIslandWidthScale.get());
                    } catch (Throwable ignored) {
                    }
                    return result;
                }
            });
            Log.i("OS4THEMER", "params hook installed");
        } catch (Throwable th) {
            Log.e("OS4THEMER", "params hook fail: " + String.valueOf(th));
        }
    }

    private static Field cutoutField(Class<?> cls) throws NoSuchFieldException {
        Field field = sCutoutField;
        if (field != null && sCutoutOwner == cls) {
            return field;
        }
        Field declaredField = cls.getDeclaredField("cutoutWidth");
        declaredField.setAccessible(true);
        sCutoutOwner = cls;
        sCutoutField = declaredField;
        return declaredField;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void patchCutout(Object obj) {
        if (obj == null) {
            return;
        }
        try {
            int iDeltaPx = deltaPx();
            if (iDeltaPx == 0) {
                return;
            }
            Field fieldCutoutField = cutoutField(obj.getClass());
            int i = fieldCutoutField.getInt(obj);
            int iMax = Math.max(1, iDeltaPx + i);
            fieldCutoutField.setInt(obj, iMax);
            if (Log.isLoggable("OS4THEMER", 4)) {
                Log.i("OS4THEMER", "params cutout " + i + " -> " + iMax + " scale=" + MainHook.sIslandWidthScale.get());
            }
        } catch (Throwable th) {
            Log.e("OS4THEMER", "params patch fail: " + String.valueOf(th));
        }
    }

    private static int deltaPx() {
        int iPhysDpi;
        int iLogical;
        int i2 = MainHook.sIslandWidthScale.get();
        if (i2 != 100 && (iPhysDpi = physDpi()) > 0 && (iLogical = logicalDpi()) > 0) {
            // 注意：这里必须用「当前显示的逻辑密度」（会被 wm density 覆盖成 350），
            // 不能用 Resources.getSystem()（固定 440）；否则 phys/logical = 1，
            // 整个补偿恒为 0，滑动条看起来就失效了。
            return Math.round(((i2 - 100) / 100.0f) * 405.0f * ((iPhysDpi / (float) iLogical) - 1.0f));
        }
        return 0;
    }

    private static int sLogicalDpi;

    /** 当前显示的逻辑 DPI（SystemUI 资源的 densityDpi，含 wm density 覆盖）。 */
    private static int logicalDpi() {
        if (sLogicalDpi > 0) {
            return sLogicalDpi;
        }
        try {
            Class<?> activityThread = Class.forName("android.app.ActivityThread");
            Object thread = activityThread.getMethod("currentActivityThread").invoke(null);
            Object context = activityThread.getMethod("getSystemContext").invoke(thread);
            if (context instanceof android.content.Context) {
                sLogicalDpi = ((android.content.Context) context).getResources()
                        .getDisplayMetrics().densityDpi;
            }
        } catch (Throwable ignored) {
        }
        if (sLogicalDpi <= 0) {
            sLogicalDpi = Resources.getSystem().getDisplayMetrics().densityDpi;
        }
        return sLogicalDpi;
    }

    private static int physDpi() {
        int iIntValue;
        int i = sPhysDpi;
        if (i > 0) {
            return i;
        }
        int i2 = 0;
        try {
            iIntValue = ((Integer) Class.forName("android.os.SystemProperties").getMethod("getInt", String.class, Integer.TYPE).invoke(null, Constants.PROP_PHYSICAL_DENSITY, 0)).intValue();
        } catch (Throwable unused) {
            iIntValue = 0;
        }
        if (iIntValue <= 0) {
            try {
                i2 = Resources.getSystem().getDisplayMetrics().densityDpi;
            } catch (Throwable unused2) {
            }
        } else {
            i2 = iIntValue;
        }
        sPhysDpi = i2;
        return i2;
    }
}
