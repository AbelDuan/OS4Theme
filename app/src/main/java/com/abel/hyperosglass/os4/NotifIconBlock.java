package com.abel.hyperosglass.os4;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/* JADX INFO: loaded from: classes.dex */
public final class NotifIconBlock {
    private static final int IMPORTANCE_MIN = 1;
    private static volatile Object sCollection;
    private static Method sSetBlocked;
    private static final Map<View, Boolean> sViews = Collections.synchronizedMap(new WeakHashMap());
    private static long sLastDump = 0;
    private static final Map<String, Integer> sChannel = Collections.synchronizedMap(new HashMap());
    private static final Map<String, Integer> sImportance = Collections.synchronizedMap(new HashMap());

    private NotifIconBlock() {
    }

    public static void install(XposedModule xposedModule, ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.statusbar.StatusBarIconView", false, classLoader);
            LogUtil.logAlways("[图标屏蔽] 开始安装，类=" + cls.getName());
            installNotifCollectionCache(xposedModule, classLoader);
            installRenderListFilter(xposedModule, classLoader);
            try {
                int i = 0;
                for (Constructor<?> constructor : cls.getDeclaredConstructors()) {
                    constructor.setAccessible(true);
                    final String string = Arrays.toString(constructor.getParameterTypes());
                    xposedModule.hook(constructor).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-icon-ctor-" + i).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifIconBlock.1
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            LogUtil.logAlwaysOnce("ctor-hit-" + string, "[图标屏蔽] 构造器被调用: " + string);
                            Object objProceed = chain.proceed();
                            try {
                                NotifIconBlock.apply(chain, NotifIconBlock.viewOf(chain.getThisObject()), NotifIconBlock.sbnArg(chain));
                            } catch (Throwable unused) {
                            }
                            return objProceed;
                        }
                    });
                    i++;
                }
                LogUtil.logAlways("[图标屏蔽] 已挂钩 StatusBarIconView 全部构造器 ×" + i);
                String[] strArr = {"setNotification", "setIcon"};
                for (int i2 = 0; i2 < 2; i2++) {
                    String str = strArr[i2];
                    for (Method method : cls.getDeclaredMethods()) {
                        if (method.getName().equals(str)) {
                            method.setAccessible(true);
                            xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-icon-" + str + "-" + method.getParameterTypes().length).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifIconBlock.2
                                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                    Object objProceed = chain.proceed();
                                    try {
                                        NotifIconBlock.apply(chain, NotifIconBlock.viewOf(chain.getThisObject()), NotifIconBlock.sbnArg(chain));
                                    } catch (Throwable unused) {
                                    }
                                    return objProceed;
                                }
                            });
                            LogUtil.logAlways("[图标屏蔽] 已挂钩 " + str + "(" + method.getParameterTypes().length + ")");
                        }
                    }
                }
            } catch (Throwable th) {
                LogUtil.logAlways("[图标屏蔽] 挂载失败: " + String.valueOf(th));
            }
        } catch (Throwable th2) {
            LogUtil.logAlways("[图标屏蔽] 找不到 StatusBarIconView: " + String.valueOf(th2));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static View viewOf(Object obj) {
        if (obj instanceof View) {
            return (View) obj;
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static StatusBarNotification sbnArg(XposedInterface.Chain chain) {
        for (int i = 0; i < 4; i++) {
            try {
                Object arg = chain.getArg(i);
                if (arg instanceof StatusBarNotification) {
                    return (StatusBarNotification) arg;
                }
            } catch (Throwable unused) {
                return null;
            }
        }
        return null;
    }

    private static void installNotifCollectionCache(XposedModule xposedModule, ClassLoader classLoader) {
        Method method;
        try {
            Method[] declaredMethods = Class.forName("com.android.systemui.statusbar.notification.collection.NotifCollection", false, classLoader).getDeclaredMethods();
            int length = declaredMethods.length;
            int i = 0;
            while (true) {
                if (i >= length) {
                    method = null;
                    break;
                }
                method = declaredMethods[i];
                Class<?>[] parameterTypes = method.getParameterTypes();
                if (method.getName().equals("getEntry") && parameterTypes.length == 1 && parameterTypes[0].getName().equals("java.lang.String")) {
                    break;
                } else {
                    i++;
                }
            }
            if (method == null) {
                LogUtil.logAlways("[图标屏蔽] 未找到 NotifCollection.getEntry，重要性只能等 Ranking 喂");
                return;
            }
            method.setAccessible(true);
            xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-collection-cache").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifIconBlock.3
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    NotifIconBlock.sCollection = chain.getThisObject();
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[图标屏蔽] 已挂钩 NotifCollection.getEntry（缓存实例取 Ranking）");
        } catch (Throwable th) {
            LogUtil.logAlways("[图标屏蔽] NotifCollection 缓存挂载失败: " + String.valueOf(th));
        }
    }

    private static int importanceFromCollection(String str) {
        Object obj = sCollection;
        if (obj == null || str == null) {
            return -1;
        }
        try {
            Object objInvoke = obj.getClass().getMethod("getEntry", String.class).invoke(obj, str);
            if (objInvoke == null) {
                return -1;
            }
            Field fieldFieldOf = fieldOf(objInvoke.getClass(), "mRanking");
            Object objInvoke2 = null;
            Object obj2 = fieldFieldOf == null ? null : fieldFieldOf.get(objInvoke);
            if (obj2 != null) {
                objInvoke2 = obj2.getClass().getMethod("getImportance", new Class[0]).invoke(obj2, new Object[0]);
            }
            if (objInvoke2 instanceof Integer) {
                return ((Integer) objInvoke2).intValue();
            }
            return -1;
        } catch (Throwable unused) {
            return -1;
        }
    }

    public static void reapplyAll() {
        ArrayList<View> arrayList;
        int iImportanceOf;
        Map<View, Boolean> map = sViews;
        synchronized (map) {
            arrayList = new ArrayList(map.keySet());
        }
        LogUtil.logAlways("[图标屏蔽] 重新判定 " + arrayList.size() + " 个状态栏图标");
        for (View view : arrayList) {
            if (view != null) {
                try {
                    Field fieldFieldOf = fieldOf(view.getClass(), "mNotification");
                    Object obj = fieldFieldOf == null ? null : fieldFieldOf.get(view);
                    StatusBarNotification statusBarNotification = obj instanceof StatusBarNotification ? (StatusBarNotification) obj : null;
                    if (statusBarNotification != null && (iImportanceOf = importanceOf(view, statusBarNotification)) >= 0 && iImportanceOf > 1) {
                        setHidden(view, false);
                        LogUtil.logAlwaysOnce("icon-restore-" + statusBarNotification.getKey(), "[图标屏蔽] 已恢复 statusbar icon key=" + statusBarNotification.getKey());
                    }
                } catch (Throwable unused) {
                }
            }
        }
    }

    private static String stackOf(Throwable th) {
        StringWriter stringWriter = new StringWriter();
        th.printStackTrace(new PrintWriter(stringWriter));
        String string = stringWriter.toString();
        return string.length() > 800 ? string.substring(0, 800) : string;
    }

    private static void installContainerMeasureHook(XposedModule xposedModule, ClassLoader classLoader) {
        Method method;
        try {
            Method[] declaredMethods = Class.forName("com.android.systemui.statusbar.phone.StatusIconContainer", false, classLoader).getDeclaredMethods();
            int length = declaredMethods.length;
            int i = 0;
            while (true) {
                if (i >= length) {
                    method = null;
                    break;
                }
                method = declaredMethods[i];
                if ("onMeasure".equals(method.getName()) && method.getParameterCount() == 2 && method.getParameterTypes()[0] == Integer.TYPE) {
                    break;
                } else {
                    i++;
                }
            }
            if (method == null) {
                LogUtil.logAlways("[图标屏蔽] 找不到 StatusIconContainer.onMeasure");
                return;
            }
            method.setAccessible(true);
            xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("status-icon-container-onMeasure").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifIconBlock.4
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object thisObject = chain.getThisObject();
                    if (thisObject instanceof ViewGroup) {
                        NotifIconBlock.syncChildren((ViewGroup) thisObject);
                    }
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[图标屏蔽] 已挂钩 StatusIconContainer.onMeasure");
        } catch (Throwable th) {
            LogUtil.logAlways("[图标屏蔽] 挂钩容器失败: " + String.valueOf(th));
            LogUtil.logAlways("[图标屏蔽] 失败详情: " + stackOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void syncChildren(ViewGroup viewGroup) {
        String strValueOf;
        if (MainHook.sNotifImportanceFlag.get()) {
            int childCount = viewGroup.getChildCount();
            long jElapsedRealtime = SystemClock.elapsedRealtime();
            boolean z = jElapsedRealtime - sLastDump > 3000;
            if (z) {
                sLastDump = jElapsedRealtime;
            }
            StringBuilder sb = z ? new StringBuilder("[容器] n=" + childCount) : null;
            for (int i = 0; i < childCount; i++) {
                View childAt = viewGroup.getChildAt(i);
                if (childAt != null) {
                    if ("StatusBarIconView".equals(childAt.getClass().getSimpleName())) {
                        try {
                            Field fieldFieldOf = fieldOf(childAt.getClass(), "mNotification");
                            Object obj = fieldFieldOf == null ? null : fieldFieldOf.get(childAt);
                            if (obj instanceof StatusBarNotification) {
                                sViews.put(childAt, Boolean.TRUE);
                                if (importanceOf(childAt, (StatusBarNotification) obj) > 1) {
                                    setHidden(childAt, false);
                                }
                            }
                        } catch (Throwable unused) {
                        }
                    }
                    if (sb != null) {
                        try {
                            Method method = childAt.getClass().getMethod("isIconBlocked", new Class[0]);
                            method.setAccessible(true);
                            strValueOf = String.valueOf(method.invoke(childAt, new Object[0]));
                        } catch (Throwable unused2) {
                            strValueOf = "?";
                        }
                        sb.append(" |");
                        sb.append(childAt.getClass().getSimpleName().replace("View", ""));
                        sb.append(",v");
                        sb.append(childAt.getVisibility());
                        sb.append(",b");
                        sb.append(strValueOf);
                        sb.append(",w");
                        sb.append(childAt.getWidth());
                    }
                }
            }
            if (sb != null) {
                LogUtil.logAlways(sb.toString());
            }
        }
    }

    private static void installRenderListFilter(XposedModule xposedModule, ClassLoader classLoader) {
        Method method;
        try {
            int i = 0;
            Method[] declaredMethods = Class.forName("com.android.systemui.statusbar.notification.collection.coordinator.StackCoordinator$attach$1", false, classLoader).getDeclaredMethods();
            int length = declaredMethods.length;
            while (true) {
                if (i >= length) {
                    method = null;
                    break;
                }
                method = declaredMethods[i];
                if ("onAfterRenderList".equals(method.getName()) && method.getParameterCount() == 1) {
                    break;
                } else {
                    i++;
                }
            }
            if (method == null) {
                LogUtil.logAlways("[图标屏蔽] 找不到 StackCoordinator$attach$1.onAfterRenderList");
                return;
            }
            method.setAccessible(true);
            xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("render-list-filter").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifIconBlock.5
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    if (MainHook.sNotifImportanceFlag.get()) {
                        try {
                            Object arg = chain.getArg(0);
                            if (arg instanceof List) {
                                List list = (List) arg;
                                ArrayList arrayList = new ArrayList(list.size());
                                StringBuilder sb = new StringBuilder();
                                for (Object obj : list) {
                                    if (obj != null) {
                                        int iImportanceOfEntry = NotifIconBlock.importanceOfEntry(obj);
                                        String strEntryKey = NotifIconBlock.entryKey(obj);
                                        sb.append(" [");
                                        sb.append(strEntryKey);
                                        sb.append("=");
                                        sb.append(iImportanceOfEntry);
                                        sb.append(']');
                                        if (iImportanceOfEntry > 1) {
                                            arrayList.add(obj);
                                        }
                                    }
                                }
                                if (arrayList.size() != list.size()) {
                                    LogUtil.logAlways("[过滤] 渲染列表 " + list.size() + " → " + arrayList.size() + String.valueOf(sb));
                                    return chain.proceedWith(chain.getThisObject(), new Object[]{arrayList});
                                }
                            }
                        } catch (Throwable th) {
                            LogUtil.logAlways("[过滤] 异常: " + String.valueOf(th));
                        }
                    }
                    return chain.proceed();
                }
            });
            LogUtil.logAlways("[图标屏蔽] 已挂钩 StackCoordinator$attach$1.onAfterRenderList（照抄 HyperCeiler）");
        } catch (Throwable th) {
            LogUtil.logAlways("[图标屏蔽] 挂钩渲染列表失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String entryKey(Object obj) {
        try {
            Object objInvoke = obj.getClass().getMethod("getRepresentativeEntry", new Class[0]).invoke(obj, new Object[0]);
            if (objInvoke != null) {
                obj = objInvoke;
            }
        } catch (Throwable unused) {
        }
        try {
            Field fieldFieldOf = fieldOf(obj.getClass(), "mSbn");
            if (fieldFieldOf == null) {
                fieldFieldOf = fieldOf(obj.getClass(), "mKey");
            }
            Object obj2 = fieldFieldOf == null ? null : fieldFieldOf.get(obj);
            if (obj2 instanceof StatusBarNotification) {
                return ((StatusBarNotification) obj2).getPackageName();
            }
            return String.valueOf(obj2);
        } catch (Throwable unused2) {
            return "?";
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static int importanceOfEntry(Object obj) {
        try {
            Object objInvoke = obj.getClass().getMethod("getRepresentativeEntry", new Class[0]).invoke(obj, new Object[0]);
            if (objInvoke != null) {
                obj = objInvoke;
            }
        } catch (Throwable unused) {
        }
        try {
            Field fieldFieldOf = fieldOf(obj.getClass(), "mRanking");
            Object obj2 = fieldFieldOf == null ? null : fieldFieldOf.get(obj);
            if (obj2 == null) {
                return -1;
            }
            Object objInvoke2 = obj2.getClass().getMethod("getImportance", new Class[0]).invoke(obj2, new Object[0]);
            if (objInvoke2 instanceof Integer) {
                return ((Integer) objInvoke2).intValue();
            }
            return -1;
        } catch (Throwable unused2) {
            return -1;
        }
    }

    private static void setHidden(View view, boolean z) {
        if (sSetBlocked == null) {
            try {
                sSetBlocked = view.getClass().getMethod("setBlocked", Boolean.TYPE);
            } catch (Throwable unused) {
                return;
            }
        }
        try {
            sSetBlocked.invoke(view, Boolean.valueOf(z));
        } catch (Throwable unused2) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void apply(XposedInterface.Chain chain, View view, StatusBarNotification statusBarNotification) {
        if (MainHook.sNotifImportanceFlag.get() && view != null) {
            if (statusBarNotification == null) {
                try {
                    Field fieldFieldOf = fieldOf(view.getClass(), "mNotification");
                    Object obj = fieldFieldOf == null ? null : fieldFieldOf.get(view);
                    if (obj instanceof StatusBarNotification) {
                        statusBarNotification = (StatusBarNotification) obj;
                    }
                } catch (Throwable unused) {
                }
            }
            if (statusBarNotification == null) {
                return;
            }
            sViews.put(view, Boolean.TRUE);
            int iImportanceOf = importanceOf(view, statusBarNotification);
            if (iImportanceOf >= 0) {
                LogUtil.logAlwaysOnce("icon-seen-" + statusBarNotification.getKey(), "[图标屏蔽] 记录 importance=" + iImportanceOf + " key=" + statusBarNotification.getKey());
            }
        }
    }

    private static int importanceOf(View view, StatusBarNotification statusBarNotification) {
        Context context;
        int iValueOf;
        Integer num;
        String packageName = statusBarNotification.getPackageName();
        String key = statusBarNotification.getKey();
        if (key != null && (num = sImportance.get(key)) != null) {
            return num.intValue();
        }
        int iImportanceFromCollection = importanceFromCollection(key);
        if (iImportanceFromCollection >= 0) {
            if (key != null) {
                sImportance.put(key, Integer.valueOf(iImportanceFromCollection));
            }
            return iImportanceFromCollection;
        }
        Notification notification = statusBarNotification.getNotification();
        NotificationChannel notificationChannel = null;
        String channelId = notification == null ? null : notification.getChannelId();
        if (packageName != null && channelId != null && (context = view.getContext()) != null) {
            String str = packageName + "|" + channelId;
            Integer num2 = sChannel.get(str);
            if (num2 == null) {
                try {
                    NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
                    if (notificationManager != null) {
                        notificationChannel = notificationManager.getNotificationChannel(packageName, channelId);
                    }
                    iValueOf = Integer.valueOf(notificationChannel == null ? -1 : notificationChannel.getImportance());
                } catch (Throwable unused) {
                    iValueOf = -1;
                }
                num2 = iValueOf;
                sChannel.put(str, num2);
            }
            if (num2.intValue() >= 0) {
                return num2.intValue();
            }
        }
        if (notification != null) {
            try {
                Field declaredField = Notification.class.getDeclaredField("importance");
                declaredField.setAccessible(true);
                Object obj = declaredField.get(notification);
                if (obj instanceof Integer) {
                    return ((Integer) obj).intValue();
                }
            } catch (Throwable unused2) {
            }
        }
        return -1;
    }

    public static void remember(String str, int i) {
        if (str != null) {
            sImportance.put(str, Integer.valueOf(i));
        }
    }

    public static void clearCache() {
        sChannel.clear();
        sImportance.clear();
    }

    private static Field fieldOf(Class<?> cls, String str) {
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
}
