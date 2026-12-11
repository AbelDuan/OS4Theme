package com.abel.hyperosglass.os4;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/* JADX INFO: loaded from: classes.dex */
public final class LogUtil {
    private static final int MAX_PENDING = 200;
    private static final int MAX_PUSH_BATCH = 100;
    private static final int MAX_PUSH_RETRY = 15;
    private static volatile Context sCtx = null;
    private static volatile boolean sEnabled = false;
    private static volatile XposedModule sLogger;
    private static volatile Thread sWorker;
    private static final List<String> sPending = new ArrayList();
    private static final Object sQLock = new Object();
    private static final ArrayDeque<String> sQueue = new ArrayDeque<>();
    private static final AtomicInteger sXposedLines = new AtomicInteger();
    private static final Set<String> sOnceKeys = ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<SimpleDateFormat> sTsFmt = new ThreadLocal<SimpleDateFormat>() { // from class: com.abel.hyperosglass.os4.LogUtil.1
        @Override // java.lang.ThreadLocal
        public SimpleDateFormat initialValue() {
            return new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
        }
    };

    private LogUtil() {
    }

    public static void attach(XposedModule xposedModule) {
        sLogger = xposedModule;
    }

    public static void setEnabled(boolean z) {
        sEnabled = z;
    }

    public static boolean isEnabled() {
        return sEnabled;
    }

    public static void log(String str) {
        if (sEnabled) {
            write(str);
        }
    }

    public static void logAlways(String str) {
        if (sEnabled) {
            writeAlways(str);
        }
    }

    public static void logStartup(String str) {
        try {
            Log.i("[HyperOSGlass]", str);
        } catch (Throwable unused) {
        }
        if (sEnabled) {
            enqueue(ts() + " [HyperOSGlass] " + str + "\n");
        }
    }

    public static void logAlwaysOnce(String str, String str2) {
        if (sEnabled && sOnceKeys.add(str)) {
            writeAlways(str2);
        }
    }

    /** 无条件 + 只打一次的 Log.i，用于每次进程都要看到的诊断行。 */
    public static void logStartupOnce(String str) {
        if (sOnceKeys.add("startup:" + str)) {
            logStartup(str);
        }
    }

    public static boolean hitOnce(String str) {
        return sOnceKeys.add(str);
    }

    private static void write(String str) {
        if (sEnabled) {
            writeAlways(str);
        }
    }

    private static void writeAlways(String str) {
        try {
            Log.i("[HyperOSGlass]", str);
        } catch (Throwable unused) {
        }
        XposedModule xposedModule = sLogger;
        if (xposedModule != null) {
            try {
                xposedModule.log(4, "[HyperOSGlass]", str);
                sXposedLines.incrementAndGet();
            } catch (Throwable unused2) {
            }
        }
        enqueue(ts() + " [HyperOSGlass] " + str + "\n");
    }

    private static void enqueue(String str) {
        synchronized (sQLock) {
            sQueue.add(str);
            if (sWorker == null || !sWorker.isAlive()) {
                sWorker = new Thread(new Runnable() { // from class: com.abel.hyperosglass.os4.LogUtil.2
                    @Override // java.lang.Runnable
                    public void run() {
                        String string;
                        boolean zPushToApp;
                        int i = 0;
                        while (true) {
                            synchronized (LogUtil.sQLock) {
                                if (LogUtil.sQueue.isEmpty()) {
                                    LogUtil.sWorker = null;
                                    return;
                                }
                                StringBuilder sb = new StringBuilder();
                                for (int i2 = 0; !LogUtil.sQueue.isEmpty() && i2 < 100; i2++) {
                                    sb.append((String) LogUtil.sQueue.poll());
                                }
                                string = sb.toString();
                            }
                            try {
                                zPushToApp = LogUtil.pushToApp(string);
                            } catch (Throwable unused) {
                                zPushToApp = false;
                            }
                            if (!zPushToApp) {
                                synchronized (LogUtil.sQLock) {
                                    LogUtil.sQueue.addFirst(string);
                                }
                                i++;
                                if (i > LogUtil.MAX_PUSH_RETRY) {
                                    synchronized (LogUtil.sQLock) {
                                        LogUtil.sQueue.pollFirst();
                                    }
                                    i = 0;
                                }
                                try {
                                    Thread.sleep(200L);
                                } catch (InterruptedException unused2) {
                                    Thread.currentThread().interrupt();
                                    return;
                                }
                            }
                        }
                    }
                }, "HyperOSGlass-Log");
                sWorker.setDaemon(true);
                sWorker.start();
            }
        }
    }

    public static boolean pushToApp(String str) {
        ArrayList<String> arrayList;
        try {
            if (sCtx == null) {
                sCtx = currentApplication();
            }
            if (sCtx == null) {
                return false;
            }
            Bundle bundle = new Bundle();
            bundle.putString("line", str);
            sCtx.getContentResolver().call(Uri.parse(Constants.STATUS_URI), "append_log", (String) null, bundle);
            List<String> list = sPending;
            synchronized (list) {
                if (list.isEmpty()) {
                    arrayList = null;
                } else {
                    arrayList = new ArrayList(list);
                    list.clear();
                }
            }
            if (arrayList == null) {
                return true;
            }
            StringBuilder sb = new StringBuilder();
            for (String str2 : arrayList) {
                sb.append(str2);
                if (!str2.endsWith("\n")) {
                    sb.append('\n');
                }
            }
            Bundle bundle2 = new Bundle();
            bundle2.putString("line", sb.toString());
            try {
                sCtx.getContentResolver().call(Uri.parse(Constants.STATUS_URI), "append_log", (String) null, bundle2);
            } catch (Throwable unused) {
            }
            return true;
        } catch (Throwable unused2) {
            return false;
        }
    }

    private static Context currentApplication() {
        try {
            Object objInvoke = Class.forName("android.app.ActivityThread").getMethod("currentApplication", new Class[0]).invoke(null, new Object[0]);
            if (objInvoke instanceof Context) {
                return (Context) objInvoke;
            }
        } catch (Throwable unused) {
        }
        try {
            Class<?> cls = Class.forName("android.app.ActivityThread");
            Object objInvoke2 = cls.getMethod("currentActivityThread", new Class[0]).invoke(null, new Object[0]);
            if (objInvoke2 != null) {
                try {
                    Field declaredField = cls.getDeclaredField("mInitialApplication");
                    declaredField.setAccessible(true);
                    Object obj = declaredField.get(objInvoke2);
                    if (obj instanceof Context) {
                        return (Context) obj;
                    }
                } catch (Throwable unused2) {
                }
                Object objInvoke3 = cls.getMethod("getApplication", new Class[0]).invoke(objInvoke2, new Object[0]);
                if (objInvoke3 instanceof Context) {
                    return (Context) objInvoke3;
                }
            }
        } catch (Throwable unused3) {
        }
        return null;
    }

    /* JADX WARN: Bottom block not found for handler: all -> 0x0015 */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private static void buffer(java.lang.String r3) {
        /*
            java.util.List<java.lang.String> r0 = com.abel.hyperosglass.os4.LogUtil.sPending
            monitor-enter(r0)
            r0.add(r3)     // Catch: java.lang.Throwable -> L15
        L6:
            java.util.List<java.lang.String> r3 = com.abel.hyperosglass.os4.LogUtil.sPending     // Catch: java.lang.Throwable -> L15
            int r1 = r3.size()     // Catch: java.lang.Throwable -> L15
            r2 = 200(0xc8, float:2.8E-43)
            if (r1 <= r2) goto L6
            r1 = 0
            r3.remove(r1)     // Catch: java.lang.Throwable -> L15
            goto L6
        L15:
            r3 = move-exception
            monitor-exit(r0)     // Catch: java.lang.Throwable -> L15
            throw r3
        */
        throw new UnsupportedOperationException("Method not decompiled: com.abel.hyperosglass.os4.LogUtil.buffer(java.lang.String):void");
    }

    private static String ts() {
        return sTsFmt.get().format(new Date());
    }
}
