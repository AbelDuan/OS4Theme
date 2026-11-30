package com.abel.hyperosglass.os4;

import android.os.Handler;
import android.os.Looper;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/* JADX INFO: loaded from: classes.dex */
public final class NotifSuppressHook {
    private static final String ENTRY = "com.android.systemui.statusbar.notification.collection.NotificationEntry";
    private static final int IMPORTANCE_MIN = 1;
    private static final String MODEL = "com.android.systemui.statusbar.notification.shared.ActiveNotificationModel";
    private static final String NOTIF_COLLECTION = "com.android.systemui.statusbar.notification.collection.NotifCollection";
    private static final String STORE_BUILDER = "com.android.systemui.statusbar.notification.domain.interactor.ActiveNotificationsStoreBuilder";
    private static Handler sMainHandler;
    private static Runnable sRebuildTask;

    public static void install(XposedModule xposedModule, ClassLoader classLoader) {
        try {
            installChannelChangedHook(xposedModule, classLoader);
        } catch (Throwable th) {
            LogUtil.logAlways("[即时刷新] 安装失败: " + String.valueOf(th));
        }
    }

    private static void installChannelChangedHook(XposedModule xposedModule, ClassLoader classLoader) {
        Method method;
        Method dispatch = null;
        try {
            for (Method candidate : Class.forName(NOTIF_COLLECTION, false, classLoader).getDeclaredMethods()) {
                if (candidate.getName().equals("dispatchEventsAndRebuildList") && candidate.getParameterCount() == 1) {
                    dispatch = candidate;
                    break;
                }
            }
            method = null;
            final Method method2 = dispatch;
            Class<?> cls = Class.forName("com.android.systemui.statusbar.notification.collection.NotifCollection$1", false, classLoader);
            for (Method method3 : cls.getDeclaredMethods()) {
                if (method3.getName().equals("onNotificationChannelModified")) {
                    method = method3;
                    break;
                }
            }
            if (method2 != null && method != null) {
                method2.setAccessible(true);
                method.setAccessible(true);
                final Field declaredField = cls.getDeclaredField("this$0");
                declaredField.setAccessible(true);
                xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("channel-changed-rebuild").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifSuppressHook.1
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object objProceed = chain.proceed();
                        try {
                            Object obj = declaredField.get(chain.getThisObject());
                            if (obj != null) {
                                NotifSuppressHook.scheduleRebuild(obj, method2);
                            }
                        } catch (Throwable unused) {
                        }
                        return objProceed;
                    }
                });
                LogUtil.logAlways("[即时刷新] 已挂钩 NotifCollection$1.onNotificationChannelModified");
                return;
            }
            LogUtil.logAlways("[即时刷新] 未找到 onNotificationChannelModified/dispatchEventsAndRebuildList");
        } catch (Throwable th) {
            LogUtil.logAlways("[即时刷新] 安装失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Type inference failed for: r1v2, types: [com.abel.hyperosglass.os4.NotifSuppressHook$2] */
    public static void scheduleRebuild(Object obj, Method method) {
        Handler handler = sMainHandler;
        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
            sMainHandler = handler;
        }
        Runnable runnableInit = sRebuildTask;
        if (runnableInit == null) {
            runnableInit = new Runnable() { // from class: com.abel.hyperosglass.os4.NotifSuppressHook.2
                private Method method;
                private Object target;

                Runnable init(Object obj2, Method method2) {
                    this.target = obj2;
                    this.method = method2;
                    return this;
                }

                @Override // java.lang.Runnable
                public void run() {
                    try {
                        this.method.invoke(this.target, "OS4Theme-channel-changed");
                        this.method.invoke(this.target, "OS4Theme-channel-changed-again");
                        NotifIconBlock.reapplyAll();
                        LogUtil.logAlways("[即时刷新] 渠道变更后已立即重算通知列表");
                    } catch (Throwable unused) {
                    }
                }
            }.init(obj, method);
            sRebuildTask = runnableInit;
        }
        handler.removeCallbacks(runnableInit);
        handler.postDelayed(runnableInit, 1200L);
    }

    private static Object readField(Object obj, String str) {
        try {
            for (Class<?> superclass = obj.getClass(); superclass != null; superclass = superclass.getSuperclass()) {
                try {
                    Field declaredField = superclass.getDeclaredField(str);
                    declaredField.setAccessible(true);
                    return declaredField.get(obj);
                } catch (NoSuchFieldException unused) {
                }
            }
            return null;
        } catch (Throwable unused2) {
            return null;
        }
    }

    private static Object invokeSafe(Object obj, String str) {
        try {
            return obj.getClass().getMethod(str, new Class[0]).invoke(obj, new Object[0]);
        } catch (Throwable unused) {
            return null;
        }
    }
}
