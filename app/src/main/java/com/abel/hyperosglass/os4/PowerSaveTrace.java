package com.abel.hyperosglass.os4;

import android.util.Log;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 诊断用：记录「谁把省电模式关掉」。
 *
 * <p>只观测、不改行为：hook 外部 Binder 入口与状态机的手动开关，
 * 当请求为 false 时把调用栈打到 logcat（tag {@code [PowerTrace]}）。
 */
final class PowerSaveTrace {

    private static final String TAG = "[PowerTrace]";

    private PowerSaveTrace() {
    }

    private static final XposedInterface.Hooker TRACE = new XposedInterface.Hooker() {
        @Override
        public Object intercept(XposedInterface.Chain chain) throws Throwable {
            try {
                Object arg = chain.getArg(0);
                if (arg instanceof Boolean && !((Boolean) arg)) {
                    int uid = android.os.Binder.getCallingUid();
                    Log.e(TAG, "disable requested uid=" + uid + " pid=" + android.os.Binder.getCallingPid()
                            + "\n" + Log.getStackTraceString(new Throwable("setPowerSaveModeEnabled(false)")));
                }
            } catch (Throwable ignored) {
            }
            return chain.proceed();
        }
    };

    static void install(XposedModule module, ClassLoader cl) {
        if (cl == null) {
            cl = ClassLoader.getSystemClassLoader();
        }
        int n = 0;
        try {
            Class<?> binderService = Class.forName(
                    "com.android.server.power.PowerManagerService$BinderService", false, cl);
            for (Method method : binderService.getDeclaredMethods()) {
                if ("setPowerSaveModeEnabled".equals(method.getName())
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == boolean.class) {
                    module.hook(method).setId("tracePmsBinder").intercept(TRACE);
                    n++;
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "binder hook failed: " + t);
        }
        try {
            Class<?> sm = Class.forName(
                    "com.android.server.power.batterysaver.BatterySaverStateMachine", false, cl);
            for (Method method : sm.getDeclaredMethods()) {
                if ("setBatterySaverEnabledManually".equals(method.getName())
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == boolean.class) {
                    module.hook(method).setId("traceBsmManual").intercept(TRACE);
                    n++;
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "state machine hook failed: " + t);
        }
        Log.e(TAG, "trace hooks installed: " + n + " (system_server)");
    }
}
