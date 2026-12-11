package com.abel.hyperosglass.os4;

import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;
import android.util.SparseArray;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/* JADX INFO: loaded from: classes.dex */
public final class NotifWidth {
    private static volatile String sCacheKey = "";
    private static volatile int sCacheValue = -1;
    private static final SparseArray<String> sIdName = new SparseArray<>();
    private static final ConcurrentHashMap<String, Boolean> sIsTarget = new ConcurrentHashMap<>();

    private NotifWidth() {
    }

    public static void install(XposedModule xposedModule, ClassLoader classLoader) {
        LogUtil.logAlways("[通知宽度] installNotifWidth 开始，当前 enable=" + MainHook.sNotifWidthEnable.get() + "，ratio=" + MainHook.sNotifWidthRatio.get() + "%");
        hookOne(xposedModule, "getDimensionPixelSize");
        hookOne(xposedModule, "getDimensionPixelOffset");
        hookOneFloat(xposedModule, "getDimension");
        installHunSizeProbe(xposedModule, classLoader);
        installPanelWidthProbe(xposedModule, classLoader);
        installOuterDimenOverride(xposedModule, classLoader);
        LogUtil.logAlways("[通知宽度] 安装完成（钩子已挂，开关状态运行期判定）");
    }

    /** 通知列表容器的实际宽度（= 下拉通知卡片宽度），由 onLayout 记录。 */
    private static volatile int sPanelWidthPx = 0;

    /**
     * 外屏悬浮通知的宽度来自 {@code NotificationConfigManager.getOuterScreenPortraitDimension()}，
     * 那个值是 SystemUI 启动早期读 {@code notification_panel_width_outer_port} 后缓存的，
     * 模块挂钩时它已经是 870，改资源不可能追上。
     *
     * <p>所以直接把这个 getter 的返回值换成「通知列表容器的实际宽度」：
     * 内屏时容器宽度就是按设置比例算出来的值，外屏时容器宽度就是下拉卡片的宽度，
     * 悬浮通知因此在两种屏、锁屏下都和下拉通知完全同宽。
     *
     * <p>容器宽度用 {@link #installPanelWidthProbe} 在 onLayout 时记录。
     */
    private static void installOuterDimenOverride(XposedModule xposedModule, ClassLoader classLoader) {
        try {
            Class<?> cfg = Class.forName("com.miui.systemui.notification.NotificationConfigManager",
                    false, classLoader);
            Method getter = cfg.getDeclaredMethod("getOuterScreenPortraitDimension");
            getter.setAccessible(true);
            xposedModule.hook(getter).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("hun-outer-dimen").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object proceed = chain.proceed();
                            int w = sPanelWidthPx;
                            if (w > 0 && MainHook.sNotifWidthEnable.get()) {
                                LogUtil.logStartupOnce("[悬浮通知] outer 尺寸改用面板宽 " + w + "px");
                                return Integer.valueOf(w);
                            }
                            return proceed;
                        }
                    });
            LogUtil.logStartup("[悬浮通知] 已挂钩 NotificationConfigManager.getOuterScreenPortraitDimension");
        } catch (Throwable th) {
            LogUtil.logStartup("[悬浮通知] outer 尺寸挂钩失败: " + th);
        }
    }

    private static void installPanelWidthProbe(XposedModule xposedModule, ClassLoader classLoader) {
        try {
            Class<?> nssl = Class.forName(
                    "com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout",
                    false, classLoader);
            for (Method m : nssl.getDeclaredMethods()) {
                if ("onLayout".equals(m.getName()) && m.getParameterCount() == 5) {
                    m.setAccessible(true);
                    xposedModule.hook(m).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                            .setId("panel-width-probe").intercept(new XposedInterface.Hooker() {
                                @Override
                                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                    Object proceed = chain.proceed();
                                    try {
                                        Object self = chain.getThisObject();
                                        if (self instanceof View) {
                                            int w = ((View) self).getWidth();
                                            if (w > 0) {
                                                sPanelWidthPx = w;
                                            }
                                        }
                                    } catch (Throwable ignored) {
                                    }
                                    return proceed;
                                }
                            });
                    LogUtil.logStartup("[悬浮通知] 已挂钩 NotificationStackScrollLayout.onLayout（记录面板宽）");
                    return;
                }
            }
            LogUtil.logStartup("[悬浮通知] 未找到 NotificationStackScrollLayout.onLayout");
        } catch (Throwable th) {
            LogUtil.logStartup("[悬浮通知] 面板宽探测挂钩失败: " + th);
        }
    }

    private static void installHunSizeProbe(XposedModule xposedModule, ClassLoader classLoader) {
        Method method;
        try {
            Method[] declaredMethods = Class.forName("com.miui.systemui.shade.HeadsUpManagerDelegate", false, classLoader).getDeclaredMethods();
            int length = declaredMethods.length;
            int i = 0;
            while (true) {
                if (i >= length) {
                    method = null;
                    break;
                }
                method = declaredMethods[i];
                if ("getDimensionByResourceName".equals(method.getName()) && method.getParameterTypes().length == 1 && method.getParameterTypes()[0] == String.class) {
                    break;
                } else {
                    i++;
                }
            }
            if (method == null) {
                LogUtil.logAlways("[悬浮通知] 未找到 getDimensionByResourceName，跳过探测");
                return;
            }
            method.setAccessible(true);
            xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("hun-size-probe").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifWidth.1
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    try {
                        Object arg = chain.getArg(0);
                        if ((arg instanceof String) && (objProceed instanceof Integer)) {
                            LogUtil.logAlwaysOnce("hun-dim-" + String.valueOf(arg), "[悬浮通知] 查询尺寸 " + String.valueOf(arg) + " = " + String.valueOf(objProceed));
                        }
                    } catch (Throwable unused) {
                    }
                    return objProceed;
                }
            });
            LogUtil.logAlways("[悬浮通知] 已挂钩 com.miui.systemui.shade.HeadsUpManagerDelegate.getDimensionByResourceName（只读探测）");
        } catch (Throwable th) {
            LogUtil.logAlways("[悬浮通知] 尺寸探测挂钩失败: " + String.valueOf(th));
        }
    }

    private static void hookOne(XposedModule xposedModule, String str) {
        try {
            Method declaredMethod = Resources.class.getDeclaredMethod(str, Integer.TYPE);
            declaredMethod.setAccessible(true);
            xposedModule.hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-width-" + str).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifWidth.2
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    try {
                        if (!(objProceed instanceof Integer)) {
                            return objProceed;
                        }
                        Object thisObject = chain.getThisObject();
                        if (!(thisObject instanceof Resources)) {
                            return objProceed;
                        }
                        Resources resources = (Resources) thisObject;
                        Object idArg = chain.getArg(0);
                        int value = ((Integer) objProceed).intValue();
                        if (idArg instanceof Integer) {
                            // 大封面：全屏 AOD 的媒体卡高度对齐到锁屏，切换时不重排。
                            value = BigCoverIsland.overrideDimen(resources, ((Integer) idArg).intValue(), value);
                        }
                        if (!MainHook.sNotifWidthEnable.get()) {
                            return Integer.valueOf(value);
                        }
                        return Integer.valueOf(NotifWidth.adjust(resources, idArg, value));
                    } catch (Throwable unused) {
                        return objProceed;
                    }
                }
            });
            LogUtil.logAlways("[通知宽度] 已挂钩 android.content.res.Resources." + str);
        } catch (Throwable th) {
            LogUtil.logAlways("[通知宽度] 挂钩 " + str + " 失败: " + String.valueOf(th));
        }
    }

    private static void hookOneFloat(XposedModule xposedModule, String str) {
        try {
            Method declaredMethod = Resources.class.getDeclaredMethod(str, Integer.TYPE);
            declaredMethod.setAccessible(true);
            xposedModule.hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-width-" + str).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifWidth.3
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    try {
                        if (!(objProceed instanceof Number)) {
                            return objProceed;
                        }
                        Object thisObject = chain.getThisObject();
                        if (!(thisObject instanceof Resources)) {
                            return objProceed;
                        }
                        Resources resources = (Resources) thisObject;
                        Object idArg = chain.getArg(0);
                        int value = Math.round(((Number) objProceed).floatValue());
                        if (idArg instanceof Integer) {
                            value = BigCoverIsland.overrideDimen(resources, ((Integer) idArg).intValue(), value);
                        }
                        if (!MainHook.sNotifWidthEnable.get()) {
                            return Float.valueOf(value);
                        }
                        return Float.valueOf(NotifWidth.adjust(resources, idArg, value));
                    } catch (Throwable unused) {
                        return objProceed;
                    }
                }
            });
            LogUtil.logAlways("[通知宽度] 已挂钩 android.content.res.Resources." + str);
        } catch (Throwable th) {
            LogUtil.logAlways("[通知宽度] 挂钩 " + str + " 失败: " + String.valueOf(th));
        }
    }

    /* Access modifier changed from private to package-private for cross-class access */
    static String resourceName(Resources resources, int resId) {
        if (resources == null || resId <= 0) {
            return null;
        }
        String cached = sIdName.get(resId);
        if (cached != null) {
            return cached;
        }
        try {
            String full = resources.getResourceName(resId);
            int slash = full.lastIndexOf(47);
            String name = slash >= 0 ? full.substring(slash + 1) : full;
            sIdName.put(resId, name);
            return name;
        } catch (Throwable unused) {
            return null;
        }
    }

    /* Access modifier changed from private to package-private for cross-class access */
    static int adjust(Resources resources, Object obj, int i) {
        int iIntValue;
        if (!(obj instanceof Integer) || (iIntValue = ((Integer) obj).intValue()) <= 0) {
            return i;
        }
        SparseArray<String> sparseArray = sIdName;
        String resourceName = sparseArray.get(iIntValue);
        if (resourceName == null) {
            try {
                resourceName = resources.getResourceName(iIntValue);
                int iLastIndexOf = resourceName.lastIndexOf(47);
                if (iLastIndexOf >= 0) {
                    resourceName = resourceName.substring(iLastIndexOf + 1);
                }
                sparseArray.put(iIntValue, resourceName);
            } catch (Throwable unused) {
                return i;
            }
        }
        ConcurrentHashMap<String, Boolean> concurrentHashMap = sIsTarget;
        Boolean boolValueOf = concurrentHashMap.get(resourceName);
        if (boolValueOf == null) {
            boolValueOf = Boolean.valueOf(isTargetName(resourceName));
            concurrentHashMap.put(resourceName, boolValueOf);
        }
        if ("heads_up_status_bar_padding".equals(resourceName)) {
            return adjustHunTopPadding(i, resources);
        }
        if (!boolValueOf.booleanValue()) {
            return i;
        }
        DisplayMetrics displayMetrics = resources.getDisplayMetrics();
        int i2 = displayMetrics.widthPixels;
        int i3 = displayMetrics.heightPixels;
        float f = displayMetrics.density;
        if (i2 > 0 && f > 0.0f) {
            boolean z = i2 > i3;
            int i4 = (z ? MainHook.sNotifWidthRatioLand : MainHook.sNotifWidthRatio).get();
            String str = resourceName + "|" + i2 + "|" + f + "|" + i4;
            if (str.equals(sCacheKey)) {
                return sCacheValue > 0 ? sCacheValue : i;
            }
            int iCompute = compute(i2, f, i4);
            sCacheKey = str;
            sCacheValue = iCompute;
            if (iCompute > 0) {
                MainHook.sNotifWidthCardPx.set(iCompute);
                LogUtil.logAlwaysOnce("notif-width-" + resourceName + "-" + i4, "[通知宽度] " + resourceName + " 原=" + i + " 新=" + iCompute + "（屏宽=" + i2 + "px, " + (z ? "横屏" : "竖屏") + "比例=" + i4 + "%）");
                return iCompute;
            }
        }
        return i;
    }

    private static boolean isTargetName(String str) {
        // 只认「通知面板 / 悬浮通知宽度」这类精确名与它的子项。
        // 反编译版本曾把这里压平成「第一个名字之后无条件 return true」，
        // 结果连 battery_percent_mark_view_text_size 都被改成屏宽的 77%，整条状态栏错乱。
        for (String name : Constants.NOTIF_WIDTH_RES_NAMES) {
            if (str.equals(name) || str.startsWith(name + "_")) {
                return true;
            }
        }
        for (String name : Constants.HUN_WIDTH_RES_NAMES) {
            if (str.equals(name) || str.startsWith(name + "_")) {
                return true;
            }
        }
        return false;
    }

    private static int compute(int i, float f, int i2) {
        int i3 = (int) (452.0f * f);
        int i4 = (int) (i * (i2 / 100.0f));
        int i5 = i - (((int) (f * 48.0f)) * 2);
        if (i5 < i3) {
            return -1;
        }
        return Math.max(Math.min(i4, i5), i3);
    }

    private static int adjustHunTopPadding(int i, Resources resources) {
        int dimensionPixelSize = 0;
        if (!MainHook.sNotifWidthEnable.get()) {
            return i;
        }
        try {
            DisplayMetrics displayMetrics = resources.getDisplayMetrics();
            int i2 = displayMetrics.widthPixels;
            int i3 = displayMetrics.heightPixels;
            float f = displayMetrics.density;
            if (f <= 0.0f) {
                f = 2.0f;
            }
            if (i2 <= i3) {
                return i;
            }
            try {
                int identifier = resources.getIdentifier("status_bar_height", "dimen", "android");
                dimensionPixelSize = identifier > 0 ? resources.getDimensionPixelSize(identifier) : 0;
            } catch (Throwable unused) {
            }
            if (dimensionPixelSize <= 0) {
                dimensionPixelSize = (int) (f * 60.0f);
            }
            int i4 = dimensionPixelSize > i ? dimensionPixelSize - i : 0;
            if (i4 <= 0) {
                return i;
            }
            int i5 = i + i4;
            LogUtil.logAlwaysOnce("hun-pad-" + dimensionPixelSize + "-" + i2 + "x" + i3, "[悬浮通知] 横屏顶部让位 状态栏高=" + dimensionPixelSize + " 原=" + i + " 追加=" + i4 + " 共=" + i5 + "（屏 " + i2 + "x" + i3 + "）");
            return i5;
        } catch (Throwable unused2) {
            return i;
        }
    }
}
