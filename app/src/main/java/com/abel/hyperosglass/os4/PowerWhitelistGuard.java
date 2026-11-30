package com.abel.hyperosglass.os4;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;
import java.util.Enumeration;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
final class PowerWhitelistGuard {
    private static final int SCAN_CLASS_LIMIT = 20000;
    private static final long SCAN_DELAY_MS = 10000;
    private static volatile int sHookedCount = 0;
    private static volatile boolean sScanStarted = false;

    private PowerWhitelistGuard() {
    }

    static void install(XposedModule xposedModule, ClassLoader classLoader) {
        if (classLoader == null) {
            LogUtil.logAlways("[电池白名单] classLoader 为空，跳过");
            return;
        }
        boolean zHookDeclared = false;
        try {
            zHookDeclared = hookDeclared(xposedModule, Class.forName("com.miui.powerkeeper.utils.CommonAdapter", false, classLoader));
            LogUtil.logAlways("[电池白名单] 直连 com.miui.powerkeeper.utils.CommonAdapter → ".concat(zHookDeclared ? "成功" : "类在但没找到可挂钩的方法"));
        } catch (Throwable th) {
            LogUtil.logAlways("[电池白名单] 直连失败: " + String.valueOf(th));
        }
        if (zHookDeclared) {
            return;
        }
        scheduleDexScan(xposedModule, classLoader);
    }

    private static boolean hookDeclared(XposedModule xposedModule, Class<?> cls) {
        boolean hooked = false;
        for (Method method : cls.getDeclaredMethods()) {
            if (!isTargetMethod(method)) {
                continue;
            }
            try {
                method.setAccessible(true);
                hookOne(xposedModule, method);
                hooked = true;
            } catch (Throwable th) {
                LogUtil.logAlways("[电池白名单] 挂载 " + method.getName() + " 失败: " + String.valueOf(th));
            }
        }
        return hooked;
    }

    private static boolean isTargetMethod(Method method) {
        if (method == null || !method.getName().contains("addPowerSaveWhitelistApps")) {
            return false;
        }
        Class<?>[] parameterTypes = method.getParameterTypes();
        return parameterTypes.length >= 1 && parameterTypes[0] == String[].class;
    }

    private static void hookOne(XposedModule xposedModule, final Method method) {
        xposedModule.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("power-wl-" + method.getName()).intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.PowerWhitelistGuard.1
            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                if (!MainHook.sPreventBatteryWhitelist.get()) {
                    return chain.proceed();
                }
                try {
                    Object arg = chain.getArgs().isEmpty() ? null : chain.getArg(0);
                    String[] strArr = arg instanceof String[] ? (String[]) arg : null;
                    if (strArr == null || strArr.length <= 1) {
                        return chain.proceed();
                    }
                    LogUtil.logAlways("[电池白名单] 已拦截批量恢复 " + strArr.length + " 个应用：" + PowerWhitelistGuard.preview(strArr));
                    return PowerWhitelistGuard.defaultValue(method.getReturnType());
                } catch (Throwable unused) {
                    return chain.proceed();
                }
            }
        });
        sHookedCount = sHookedCount + 1;
        LogUtil.logAlways("[电池白名单] 已挂钩 " + method.getDeclaringClass().getName() + "#" + method.getName() + "（第 " + sHookedCount + " 个）");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Object defaultValue(Class<?> cls) {
        if (cls != null && cls != Void.TYPE) {
            if (cls == Boolean.TYPE) {
                return Boolean.FALSE;
            }
            if (cls == Integer.TYPE) {
                return 0;
            }
            if (cls == Long.TYPE) {
                return 0L;
            }
            if (cls == Short.TYPE) {
                return (short) 0;
            }
            if (cls == Byte.TYPE) {
                return (byte) 0;
            }
            if (cls == Character.TYPE) {
                return (char) 0;
            }
            if (cls == Float.TYPE) {
                return Float.valueOf(0.0f);
            }
            if (cls == Double.TYPE) {
                return Double.valueOf(0.0d);
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String preview(String[] strArr) {
        int iMin = Math.min(strArr.length, 6);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < iMin; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(strArr[i]);
        }
        if (strArr.length > iMin) {
            sb.append(" …(+");
            sb.append(strArr.length - iMin);
            sb.append(")");
        }
        return sb.toString();
    }

    private static void scheduleDexScan(final XposedModule xposedModule, final ClassLoader classLoader) {
        if (sScanStarted) {
            return;
        }
        sScanStarted = true;
        Thread thread = new Thread(new Runnable() { // from class: com.abel.hyperosglass.os4.PowerWhitelistGuard.2
            @Override // java.lang.Runnable
            public void run() {
                try {
                    Thread.sleep(PowerWhitelistGuard.SCAN_DELAY_MS);
                    try {
                        String strApkPath = PowerWhitelistGuard.apkPath();
                        if (strApkPath == null) {
                            LogUtil.logAlways("[电池白名单] 兜底扫描：拿不到 APK 路径，放弃");
                            return;
                        }
                        Enumeration enumerationDexEntries = PowerWhitelistGuard.dexEntries(strApkPath);
                        if (enumerationDexEntries == null) {
                            LogUtil.logAlways("[电池白名单] 兜底扫描：DexFile 不可用，放弃");
                            return;
                        }
                        int i = 0;
                        int i2 = 0;
                        while (enumerationDexEntries.hasMoreElements() && i < PowerWhitelistGuard.SCAN_CLASS_LIMIT) {
                            Object objNextElement = enumerationDexEntries.nextElement();
                            if (objNextElement instanceof String) {
                                String str = (String) objNextElement;
                                if (PowerWhitelistGuard.looksRelevant(str)) {
                                    i++;
                                    try {
                                        if (PowerWhitelistGuard.hookDeclared(xposedModule, Class.forName(str, false, classLoader))) {
                                            i2++;
                                        }
                                    } catch (Throwable unused) {
                                    }
                                    if (i2 > 0) {
                                        break;
                                    }
                                } else {
                                    continue;
                                }
                            }
                        }
                        LogUtil.logAlways("[电池白名单] 兜底扫描结束：加载 " + i + " 个候选类，命中 " + i2 + " 个");
                    } catch (Throwable th) {
                        LogUtil.logAlways("[电池白名单] 兜底扫描异常: " + String.valueOf(th));
                    }
                } catch (Throwable unused2) {
                }
            }
        }, "os4-powerwl-scan");
        thread.setDaemon(true);
        thread.start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean looksRelevant(String str) {
        String lowerCase = str.toLowerCase(Locale.ROOT);
        return lowerCase.startsWith("com.miui.powerkeeper") && (lowerCase.contains("util") || lowerCase.contains("power") || lowerCase.contains("save") || lowerCase.contains("white") || lowerCase.contains("adapter"));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Enumeration<?> dexEntries(String str) {
        try {
            Class<?> cls = Class.forName("dalvik.system.DexFile");
            Object objInvoke = cls.getMethod("entries", new Class[0]).invoke(cls.getConstructor(String.class).newInstance(str), new Object[0]);
            if (objInvoke instanceof Enumeration) {
                return (Enumeration) objInvoke;
            }
            return null;
        } catch (Throwable th) {
            LogUtil.logAlways("[电池白名单] DexFile 枚举失败: " + String.valueOf(th));
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String apkPath() {
        Object objInvoke;
        try {
            Object objInvoke2 = Class.forName("android.app.ActivityThread").getMethod("currentApplication", new Class[0]).invoke(null, new Object[0]);
            if (objInvoke2 != null && (objInvoke = objInvoke2.getClass().getMethod("getApplicationInfo", new Class[0]).invoke(objInvoke2, new Object[0])) != null) {
                Object obj = objInvoke.getClass().getField("sourceDir").get(objInvoke);
                if (obj instanceof String) {
                    return (String) obj;
                }
            }
        } catch (Throwable unused) {
        }
        return null;
    }
}
