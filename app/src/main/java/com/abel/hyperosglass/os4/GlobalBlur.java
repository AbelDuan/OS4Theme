package com.abel.hyperosglass.os4;

import android.content.res.Resources;
import android.view.View;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 全局背景模糊（移植自 HyperModifier 的「全局背景模糊」滑杆）。
 *
 * <p>做法只有一处：HyperOS 在 {@link View} 上加了 {@code setMiBackgroundBlurRadius(int)}，
 * 通知中心 / 控制中心的整页背景都从这里下发半径。把百分比乘在原生参数上，
 * 100% 就直接放行（系统原样），0% 即关闭模糊，200% 是两倍。
 *
 * <p>为什么不改 Glass 半径：卡片自己的柔光玻璃有独立半径，整页滑杆再乘一次会把
 * 卡片也放大/缩小，用户看到的是「卡片和背景一起糊」。所以这里主动跳过
 * 通知行背景、音量滑杆、锁屏和悬浮通知材质，只作用于抽屉/控制中心背景。
 */
final class GlobalBlur {
    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    /** 这些 view 各自的模糊半径有独立语义，不能被整页滑杆再乘一次。 */
    private static final String[] SKIP_CLASS_TOKENS = {
            "NotificationBackgroundView", "MirrorBlur", "mirrorBlurProvider",
            "HeadsUpNotificationGlassEffect",
    };
    private static final String[] SKIP_ID_NAMES = {
            "progress_bg", "volume_column_slider", "volume_column_slider_bg_glass",
            "volume_column_slider_bg_blend",
    };

    private GlobalBlur() {
    }

    static void install(XposedModule module) {
        if (!INSTALLED.compareAndSet(false, true)) {
            return;
        }
        try {
            Method setter = View.class.getMethod("setMiBackgroundBlurRadius", int.class);
            module.hook(setter).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("global-background-blur").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            int percent = MainHook.sGlobalBlurPercent.get();
                            // 100% 是系统默认：完全放行，连一次判断之外的反射都不做。
                            if (percent == 100) {
                                return chain.proceed();
                            }
                            Object receiver = chain.getThisObject();
                            Object argument = chain.getArg(0);
                            if (!(receiver instanceof View) || !(argument instanceof Integer)) {
                                return chain.proceed();
                            }
                            if (!isTarget((View) receiver)) {
                                return chain.proceed();
                            }
                            int original = ((Integer) argument).intValue();
                            int adjusted = Math.max(0, Math.min(500,
                                    Math.round(original * percent / 100f)));
                            if (adjusted == original) {
                                return chain.proceed();
                            }
                            return chain.proceed(new Object[]{adjusted});
                        }
                    });
            LogUtil.logStartup("[全局模糊] 已挂钩 View.setMiBackgroundBlurRadius");
        } catch (Throwable th) {
            INSTALLED.set(false);
            LogUtil.logStartup("[全局模糊] 挂钩失败: " + th);
        }
    }

    private static boolean isTarget(View view) {
        String className = view.getClass().getName();
        for (String token : SKIP_CLASS_TOKENS) {
            if (className.contains(token)) {
                return false;
            }
        }
        String idName = null;
        try {
            if (view.getId() != View.NO_ID) {
                idName = view.getResources().getResourceEntryName(view.getId());
            }
        } catch (Resources.NotFoundException ignored) {
            // 插件侧生成的 id 在本进程查不到名字，按后续调用栈判断即可。
        }
        for (String skip : SKIP_ID_NAMES) {
            if (skip.equals(idName)) {
                return false;
            }
        }
        boolean controlCenter = false;
        boolean notificationShade = false;
        boolean shadeBlurProvider = false;
        boolean keyguardCall = className.startsWith("com.android.keyguard.")
                || className.startsWith("com.miui.keyguard.");
        StackTraceElement[] frames = Thread.currentThread().getStackTrace();
        for (StackTraceElement frame : frames) {
            String owner = frame.getClassName();
            if (owner.startsWith("com.android.keyguard.") || owner.startsWith("com.miui.keyguard.")) {
                keyguardCall = true;
            }
            if (owner.startsWith("miui.systemui.controlcenter.")) {
                controlCenter = true;
            }
            if (owner.startsWith("com.miui.systemui.shade.blur.ShadeBlendBlurController$BlurProvider")
                    || owner.startsWith("com.miui.systemui.shade.blur.ShadeBlendBlurControllerImpl$BlurProvider")) {
                shadeBlurProvider = true;
            }
            if (owner.startsWith("com.android.systemui.shade.") || owner.startsWith("com.miui.systemui.shade.")) {
                notificationShade = true;
            }
        }
        // 控制中心可以盖在锁屏上，它的控制器比 keyguard 调用栈更可信。
        if (controlCenter) {
            return true;
        }
        if (keyguardCall) {
            return false;
        }
        return shadeBlurProvider || notificationShade;
    }
}
