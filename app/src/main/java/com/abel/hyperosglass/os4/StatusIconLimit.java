package com.abel.hyperosglass.os4;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/* JADX INFO: loaded from: classes.dex */
public final class StatusIconLimit {
    public static final int DOT_MODE_MULTI = 1;
    public static final int DOT_MODE_NONE = 2;
    public static final int DOT_MODE_ONE = 3;
    public static final int DOT_MODE_SYSTEM = 0;
    private static final String[] CONTAINER_CLASSES = {"com.android.systemui.statusbar.phone.NotificationIconContainer", "com.android.systemui.statusbar.views.MiuiNotificationIconContainer"};
    private static final String[] ICON_VIEW_CLASSES = {"com.android.systemui.statusbar.StatusBarIconView", "com.android.systemui.statusbar.views.MiuiStatusBarIconView"};
    private static final Map<View, Boolean> sContainers = Collections.synchronizedMap(new WeakHashMap());
    private static final Map<View, Integer> sMaxBases = Collections.synchronizedMap(new WeakHashMap());
    private static final Map<String, Field> sFieldCache = Collections.synchronizedMap(new HashMap());
    private static final ConcurrentHashMap<Class<?>, Method> sSetMaxCache = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Method> sUpdateStateCache = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> sApplying = new ThreadLocal<>();

    private StatusIconLimit() {
    }

    public static void install(XposedModule xposedModule, ClassLoader classLoader) {
        Class<?> clsFirstClass = firstClass(classLoader, CONTAINER_CLASSES);
        Class<?> clsFirstClass2 = firstClass(classLoader, ICON_VIEW_CLASSES);
        LogUtil.logAlways("[状态栏图标] 容器类=" + nameOf(clsFirstClass) + "；图标类=" + nameOf(clsFirstClass2));
        if (clsFirstClass != null) {
            installContainer(xposedModule, clsFirstClass);
        } else {
            LogUtil.logAlways("[状态栏图标] 未找到 NotificationIconContainer，数量上限不可用");
        }
        if (clsFirstClass2 != null) {
            installIconView(xposedModule, clsFirstClass2);
        } else {
            LogUtil.logAlways("[状态栏图标] 未找到 StatusBarIconView，圆点控制不可用");
        }
    }

    public static void onPrefsChanged() {
        try {
            new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.1
                @Override // java.lang.Runnable
                public void run() {
                    int i;
                    View[] viewArr;
                    try {
                        synchronized (StatusIconLimit.sContainers) {
                            viewArr = (View[]) StatusIconLimit.sContainers.keySet().toArray(new View[0]);
                        }
                        for (View view : viewArr) {
                            StatusIconLimit.applyNotificationLimit(view);
                            StatusIconLimit.refreshDots(view);
                        }
                    } catch (Throwable unused) {
                    }
                }
            });
        } catch (Throwable unused) {
        }
    }

    private static void installContainer(XposedModule xposedModule, Class<?> cls) {
        Method methodFindMethod = findMethod(cls, "setMaxIconsAmount", 1);
        if (methodFindMethod != null) {
            try {
                methodFindMethod.setAccessible(true);
                xposedModule.hook(methodFindMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-setMax").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.2
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object objProceed = chain.proceed();
                        StatusIconLimit.applyNotificationLimit((View) chain.getThisObject());
                        return objProceed;
                    }
                });
            } catch (Throwable th) {
                LogUtil.logAlways("[状态栏图标] hook setMaxIconsAmount 失败: " + String.valueOf(th));
            }
        } else {
            LogUtil.logAlways("[状态栏图标] 未找到 setMaxIconsAmount，仅靠布局/构造重放");
        }
        Method methodFindMethod2 = findMethod(cls, "onLayout", 5);
        if (methodFindMethod2 != null) {
            try {
                methodFindMethod2.setAccessible(true);
                xposedModule.hook(methodFindMethod2).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-onLayout").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.3
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        StatusIconLimit.applyNotificationLimit((View) chain.getThisObject());
                        return chain.proceed();
                    }
                });
            } catch (Throwable th2) {
                LogUtil.logAlways("[状态栏图标] hook onLayout 失败: " + String.valueOf(th2));
            }
        }
        for (Method method : cls.getDeclaredMethods()) {
            if ("onAttachedToWindow".equals(method.getName()) && method.getParameterTypes().length == 0) {
                try {
                    method.setAccessible(true);
                    xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-onAttached").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.4
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object objProceed = chain.proceed();
                            StatusIconLimit.applyNotificationLimit((View) chain.getThisObject());
                            return objProceed;
                        }
                    });
                } catch (Throwable th3) {
                    LogUtil.logAlways("[状态栏图标] hook onAttachedToWindow 失败: " + String.valueOf(th3));
                }
            }
        }
        for (Constructor<?> constructor : cls.getDeclaredConstructors()) {
            try {
                constructor.setAccessible(true);
                xposedModule.hook(constructor).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-ctor").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.5
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object objProceed = chain.proceed();
                        StatusIconLimit.applyNotificationLimit((View) chain.getThisObject());
                        return objProceed;
                    }
                });
            } catch (Throwable th4) {
                LogUtil.logAlways("[状态栏图标] hook 构造器 失败: " + String.valueOf(th4));
            }
        }
        String[] strArr = {"onViewAdded", "onViewRemoved"};
        for (int i = 0; i < 2; i++) {
            String str = strArr[i];
            Method methodFindMethod3 = findMethod(cls, str, 1);
            if (methodFindMethod3 != null) {
                try {
                    methodFindMethod3.setAccessible(true);
                    xposedModule.hook(methodFindMethod3).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-" + str).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.6
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object objProceed = chain.proceed();
                            StatusIconLimit.refreshDots((View) chain.getThisObject());
                            return objProceed;
                        }
                    });
                } catch (Throwable th5) {
                    LogUtil.logAlways("[状态栏图标] hook " + str + " 失败: " + String.valueOf(th5));
                }
            }
        }
    }

    private static void installIconView(XposedModule xposedModule, Class<?> cls) {
        Method methodFindMethod = findMethod(cls, "onDraw", 1);
        if (methodFindMethod == null) {
            LogUtil.logAlways("[状态栏图标] 未找到 onDraw(Canvas)，圆点控制不可用");
            return;
        }
        try {
            methodFindMethod.setAccessible(true);
            xposedModule.hook(methodFindMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-onDraw").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.7
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object thisObject = chain.getThisObject();
                    if (!(thisObject instanceof View)) {
                        return chain.proceed();
                    }
                    View view = (View) thisObject;
                    LogUtil.logAlwaysOnce("ondraw-hit-" + view.getId(), "[诊断] onDraw 被调用 id=" + view.getId() + " 类别=" + view.getClass().getSimpleName());
                    if (!MainHook.sStatusIconLimitEnable.get()) {
                        return chain.proceed();
                    }
                    int i = MainHook.sStatusIconDotMode.get();
                    if (i == 0) {
                        return chain.proceed();
                    }
                    Float floatField = StatusIconLimit.getFloatField(view, "mDotAppearAmount", null);
                    if (floatField != null) {
                        try {
                            StatusIconLimit.setFloatField(view, "mDotAppearAmount", 0.0f);
                        } catch (Throwable th) {
                            if (floatField != null) {
                                StatusIconLimit.setFloatField(view, "mDotAppearAmount", floatField.floatValue());
                            }
                            throw th;
                        }
                    }
                    Object objProceed = chain.proceed();
                    if (floatField != null) {
                        StatusIconLimit.setFloatField(view, "mDotAppearAmount", floatField.floatValue());
                    }
                    if (i == 1 || i == 3) {
                        Object arg = chain.getArg(0);
                        StatusIconLimit.drawDots(view, arg instanceof Canvas ? (Canvas) arg : null, i != 3 ? 0 : 1);
                    }
                    return objProceed;
                }
            });
            LogUtil.logAlways("[状态栏图标] 已挂钩 StatusBarIconView.onDraw");
        } catch (Throwable th) {
            LogUtil.logAlways("[状态栏图标] hook onDraw 失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void applyNotificationLimit(View view) {
        if (view == null) {
            return;
        }
        sContainers.put(view, Boolean.TRUE);
        Boolean bool = Boolean.TRUE;
        ThreadLocal<Boolean> threadLocal = sApplying;
        if (bool.equals(threadLocal.get())) {
            return;
        }
        threadLocal.set(Boolean.TRUE);
        try {
            if (!MainHook.sStatusIconLimitEnable.get()) {
                Integer numRemove = sMaxBases.remove(view);
                if (numRemove != null) {
                    setMaxIcons(view, numRemove.intValue());
                }
                return;
            }
            Integer intField = getIntField(view, "mMaxIcons", null);
            if (intField == null) {
                return;
            }
            Map<View, Integer> map = sMaxBases;
            if (!map.containsKey(view)) {
                map.put(view, Integer.valueOf((intField.intValue() < 1 || intField.intValue() > 64) ? 3 : intField.intValue()));
            }
            int i = MainHook.sStatusIconMax.get();
            if (intField.intValue() != i) {
                setMaxIcons(view, i);
                refreshDots(view);
            }
        } finally {
            sApplying.remove();
        }
    }

    private static void setMaxIcons(View view, int i) {
        try {
            try {
                ConcurrentHashMap<Class<?>, Method> concurrentHashMap = sSetMaxCache;
                Method declaredMethod = concurrentHashMap.get(view.getClass());
                if (declaredMethod == null) {
                    declaredMethod = view.getClass().getDeclaredMethod("setMaxIconsAmount", Integer.TYPE);
                    declaredMethod.setAccessible(true);
                    concurrentHashMap.put(view.getClass(), declaredMethod);
                }
                declaredMethod.invoke(view, Integer.valueOf(i));
            } catch (Throwable unused) {
                Field fieldFieldOf = fieldOf(view.getClass(), "mMaxIcons");
                if (fieldFieldOf != null) {
                    fieldFieldOf.set(view, Integer.valueOf(i));
                    try {
                        ConcurrentHashMap<Class<?>, Method> concurrentHashMap2 = sUpdateStateCache;
                        Method declaredMethod2 = concurrentHashMap2.get(view.getClass());
                        if (declaredMethod2 == null) {
                            declaredMethod2 = view.getClass().getDeclaredMethod("updateState", new Class[0]);
                            declaredMethod2.setAccessible(true);
                            concurrentHashMap2.put(view.getClass(), declaredMethod2);
                        }
                        declaredMethod2.invoke(view, new Object[0]);
                    } catch (Throwable unused2) {
                    }
                    view.requestLayout();
                    view.invalidate();
                }
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[状态栏图标] 设置上限失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void refreshDots(View view) {
        final ViewGroup viewGroup = view instanceof ViewGroup ? (ViewGroup) view : null;
        if (viewGroup == null || MainHook.sStatusIconDotMode.get() == 0) {
            return;
        }
        viewGroup.post(new Runnable() { // from class: com.abel.hyperosglass.os4.StatusIconLimit.8
            @Override // java.lang.Runnable
            public void run() {
                try {
                    Method methodMethodOf = StatusIconLimit.methodOf(viewGroup.getClass(), "calculateIconXTranslations");
                    if (methodMethodOf != null) {
                        methodMethodOf.invoke(viewGroup, new Object[0]);
                    }
                    Method methodMethodOf2 = StatusIconLimit.methodOf(viewGroup.getClass(), "applyIconStates");
                    if (methodMethodOf2 != null) {
                        methodMethodOf2.invoke(viewGroup, new Object[0]);
                    }
                } catch (Throwable unused) {
                }
                for (int i = 0; i < viewGroup.getChildCount(); i++) {
                    View childAt = viewGroup.getChildAt(i);
                    if (childAt != null) {
                        childAt.invalidate();
                    }
                }
                viewGroup.invalidate();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void drawDots(View view, Canvas canvas, int i) {
        Integer intField;
        Integer intField2;
        Float floatField;
        float fFloatValue;
        Float floatField2;
        if (canvas == null) {
            return;
        }
        ViewGroup viewGroup = view.getParent() instanceof ViewGroup ? (ViewGroup) view.getParent() : null;
        if (viewGroup != null && "NotificationIconContainer".equals(viewGroup.getClass().getSimpleName()) && (intField = getIntField(viewGroup, "mFirstOverflowIndex", null)) != null && intField.intValue() > 0 && viewGroup.indexOfChild(view) >= intField.intValue() && (intField2 = getIntField(view, "mVisibleState", null)) != null && intField2.intValue() == 1 && (floatField = getFloatField(view, "mDotAppearAmount", null)) != null && floatField.floatValue() > 0.0f) {
            Float floatField3 = getFloatField(view, "mDotRadius", null);
            if (floatField3 == null) {
                floatField3 = getFloatField(view, "mStaticDotRadius", null);
            }
            if (floatField3 == null || floatField3.floatValue() <= 0.1f) {
                return;
            }
            Integer intField3 = getIntField(view, "mDecorColor", null);
            if (intField3 == null) {
                intField3 = getIntField(view, "mStaticDotColor", null);
            }
            if (intField3 == null) {
                return;
            }
            Object objectField = getObjectField(view, "mExParams");
            float fFloatValue2 = (objectField == null || (floatField2 = getFloatField(objectField, "dotPadding", null)) == null) ? 0.0f : floatField2.floatValue();
            Integer intField4 = getIntField(viewGroup, "mMaxIcons", null);
            int childCount = viewGroup.getChildCount();
            int iIntValue = childCount - ((intField4 == null || intField4.intValue() < 1 || intField4.intValue() >= childCount) ? intField.intValue() : Math.min(intField.intValue(), intField4.intValue()));
            if (iIntValue < 1) {
                iIntValue = 1;
            }
            if (i <= 0) {
                i = 3;
                if (iIntValue <= 3) {
                    i = iIntValue;
                }
            }
            float fAlpha = (Color.alpha(intField3.intValue()) / 255.0f) * (floatField.floatValue() <= 1.0f ? 1.0f : Math.max(0.0f, 2.0f - floatField.floatValue()));
            if (fAlpha <= 0.0f) {
                return;
            }
            if (floatField.floatValue() <= 1.0f) {
                fFloatValue = floatField3.floatValue() * floatField.floatValue();
            } else {
                fFloatValue = floatField3.floatValue() + (((view.getWidth() / 4.0f) - floatField3.floatValue()) * (floatField.floatValue() - 1.0f));
            }
            if (fFloatValue <= 0.1f) {
                return;
            }
            Paint paint = new Paint(1);
            paint.setColor(intField3.intValue());
            paint.setAlpha(Math.max(0, Math.min(255, Math.round(fAlpha * 255.0f))));
            float width = view.getWidth() / 2.0f;
            float height = view.getHeight() / 2.0f;
            float f = (fFloatValue * 2.0f) + fFloatValue2;
            float f2 = -((i - 1) / 2.0f);
            for (int i2 = 0; i2 < i; i2++) {
                canvas.drawCircle(((i2 + f2) * f) + width, height, fFloatValue, paint);
            }
        }
    }

    private static Class<?> firstClass(ClassLoader classLoader, String[] strArr) {
        for (String str : strArr) {
            try {
                return Class.forName(str, false, classLoader);
            } catch (Throwable unused) {
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> cls, String str, int i) {
        for (Method method : cls.getDeclaredMethods()) {
            if (str.equals(method.getName()) && method.getParameterTypes().length == i) {
                return method;
            }
        }
        for (Class<?> superclass = cls.getSuperclass(); superclass != null; superclass = superclass.getSuperclass()) {
            for (Method method2 : superclass.getDeclaredMethods()) {
                if (str.equals(method2.getName()) && method2.getParameterTypes().length == i) {
                    return method2;
                }
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Method methodOf(Class<?> cls, String str) {
        return findMethod(cls, str, 0);
    }

    private static Field fieldOf(Class<?> cls, String str) {
        String str2 = cls.getName() + "#" + str;
        Map<String, Field> map = sFieldCache;
        if (map.containsKey(str2)) {
            return map.get(str2);
        }
        Field declaredField = null;
        while (cls != null) {
            try {
                declaredField = cls.getDeclaredField(str);
                declaredField.setAccessible(true);
                break;
            } catch (Throwable unused) {
                cls = cls.getSuperclass();
            }
        }
        sFieldCache.put(str2, declaredField);
        return declaredField;
    }

    private static Integer getIntField(Object obj, String str, Integer num) {
        try {
            Field fieldFieldOf = fieldOf(obj.getClass(), str);
            if (fieldFieldOf == null) {
                return num;
            }
            Object obj2 = fieldFieldOf.get(obj);
            return obj2 instanceof Integer ? (Integer) obj2 : num;
        } catch (Throwable unused) {
            return num;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Float getFloatField(Object obj, String str, Float f) {
        try {
            Field fieldFieldOf = fieldOf(obj.getClass(), str);
            if (fieldFieldOf == null) {
                return f;
            }
            Object obj2 = fieldFieldOf.get(obj);
            return obj2 instanceof Float ? (Float) obj2 : f;
        } catch (Throwable unused) {
            return f;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void setFloatField(Object obj, String str, float f) {
        try {
            Field fieldFieldOf = fieldOf(obj.getClass(), str);
            if (fieldFieldOf != null) {
                fieldFieldOf.set(obj, Float.valueOf(f));
            }
        } catch (Throwable unused) {
        }
    }

    private static Object getObjectField(Object obj, String str) {
        try {
            Field fieldFieldOf = fieldOf(obj.getClass(), str);
            if (fieldFieldOf == null) {
                return null;
            }
            return fieldFieldOf.get(obj);
        } catch (Throwable unused) {
            return null;
        }
    }

    private static String nameOf(Class<?> cls) {
        return cls == null ? "无" : cls.getName();
    }

    private static String keyOf(View view) {
        Object objInvokeNoArg = invokeNoArg(getObjectField(view, "mNotification"), "getKey");
        return objInvokeNoArg instanceof String ? (String) objInvokeNoArg : "?";
    }

    private static Object invokeNoArg(Object obj, String str) {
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
}
