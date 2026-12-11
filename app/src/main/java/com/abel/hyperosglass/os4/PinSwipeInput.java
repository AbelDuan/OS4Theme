package com.abel.hyperosglass.os4;

import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 锁屏数字密码的「滑动输入」。
 *
 * <p>做法：接管 {@code KeyguardPINView} 的触摸分发，把手指滑过的每个数字键翻译成一次
 * 按键点击（{@code performClick()}，失败再反射 {@code onKeyClick(View)}），
 * 因此系统自己的校验、音效、错误提示都不变。
 *
 * <p>去重规则：只有「当前停在的键」与上一次不同才触发；手指离开所有键（落在间隙里）
 * 不触发也不重置，所以可以在 0 与 8 之间来回滑动，得到 080808。
 *
 * <p>不接管的路径（原样交回系统）：多点触控、起点不在数字键上（删除 / 紧急呼叫 /
 * 空白区）。这样删除与紧急拨号仍然只能点。
 */
final class PinSwipeInput {

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    private static volatile Class<?> sPinClass;
    private static volatile View sPinView;
    private static volatile Method sOnKeyClick;
    private static final int[] KEY_IDS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};

    private static final ThreadLocal<State> STATE = new ThreadLocal<State>() {
        @Override
        protected State initialValue() {
            return new State();
        }
    };

    private static final class State {
        boolean bypass;
        View pin;
        View last;
        List<View> keys = new ArrayList<>();
        /** 每个键的屏幕矩形：left, top, right, bottom。 */
        int[][] rects = new int[10][4];

        void reset() {
            bypass = false;
            last = null;
            pin = null;
            keys.clear();
        }
    }

    private PinSwipeInput() {
    }

    static boolean isEnabled() {
        return MainHook.sPinSwipeFlag.get();
    }

    static void install(final XposedModule module, final ClassLoader classLoader) {
        if (!INSTALLED.compareAndSet(false, true)) {
            return;
        }
        try {
            final Class<?> pinClass = Class.forName(
                    "com.android.keyguard.KeyguardPINView", false, classLoader);
            sPinClass = pinClass;
            sOnKeyClick = findMethod(pinClass, "onKeyClick", View.class);

            // 记录当前 PIN 视图：锁屏的上层会先拦截滑动，所以真正接管的入口在
            // NotificationShadeWindowView，需要知道「现在键盘长什么样、在哪」。
            Method inflate = findMethod(pinClass, "onFinishInflate");
            if (inflate != null) {
                inflate.setAccessible(true);
                module.hook(inflate).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("pin-swipe-track").intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object result = chain.proceed();
                                Object self = chain.getThisObject();
                                if (self instanceof View) {
                                    sPinView = (View) self;
                                }
                                return result;
                            }
                        });
            }

            Method dispatch = findMethod(pinClass, "dispatchTouchEvent", MotionEvent.class);
            if (dispatch == null) {
                throw new NoSuchMethodException("dispatchTouchEvent");
            }
            dispatch.setAccessible(true);
            module.hook(dispatch).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("pin-swipe-input").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            return PinSwipeInput.onDispatch(chain);
                        }
                    });
            LogUtil.logStartup("[密码滑动] 已挂钩 " + dispatch.getDeclaringClass().getName()
                    + "#dispatchTouchEvent，接管层=" + dispatch.getDeclaringClass().getSimpleName()
                    + "（onKeyClick=" + (sOnKeyClick != null) + "）");
        } catch (Throwable th) {
            INSTALLED.set(false);
            LogUtil.logAlways("[密码滑动] 挂钩失败: " + th);
        }
    }

    private static Object onDispatch(XposedInterface.Chain chain) throws Throwable {
        Object self = chain.getThisObject();
        Object arg = chain.getArg(0);
        if (!(arg instanceof MotionEvent) || !(self instanceof View)) {
            return chain.proceed();
        }
        LogUtil.logAlwaysOnce("pin-swipe-any", "[密码滑动] hook 收到触摸 self="
                + self.getClass().getName() + " action=" + ((MotionEvent) arg).getActionMasked());
        Class<?> pinClass = sPinClass;
        if (pinClass == null || !isEnabled()) {
            return chain.proceed();
        }
        View pin = sPinView;
        boolean isPinSelf = pinClass.isInstance(self);
        boolean isShadeRoot = self.getClass().getName().contains("NotificationShadeWindowView");
        if (!isPinSelf && !isShadeRoot) {
            return chain.proceed();
        }
        if (pin == null || !pin.isShown()) {
            // 输入一位后 HyperOS 会重建密码视图，缓存可能已失效，现场再找一次
            pin = resolvePin((View) self);
        }
        if (pin == null) {
            return chain.proceed();
        }
        View pinView = pin;
        MotionEvent event = (MotionEvent) arg;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            LogUtil.logAlways("[密码滑动] DOWN 层=" + self.getClass().getSimpleName()
                    + " raw=" + event.getRawX() + "," + event.getRawY());
        }
        State state = STATE.get();

        if (event.getPointerCount() > 1) {
            state.bypass = true;
            return chain.proceed();
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                state.reset();
                if (!collectKeys(pinView, state)) {
                    LogUtil.logAlways("[密码滑动] 数字键不足 8 个，本页不接管");
                    state.bypass = true;
                    return chain.proceed();
                }
                View hit = hit(state, event.getRawX(), event.getRawY());
                if (hit == null) {
                    // 起点不在数字键上（删除、紧急呼叫、空白）→ 原样交给系统
                    LogUtil.logAlwaysOnce("pin-swipe-miss",
                            "[密码滑动] 起点未命中键: " + event.getRawX() + "," + event.getRawY());
                    state.bypass = true;
                    return chain.proceed();
                }
                press(pinView, hit);
                state.last = hit;
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (state.bypass) {
                    return chain.proceed();
                }
                View hit = hit(state, event.getRawX(), event.getRawY());
                if (hit != null && hit != state.last) {
                    press(pinView, hit);
                    state.last = hit;
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean bypass = state.bypass;
                state.reset();
                if (bypass) {
                    return chain.proceed();
                }
                return true;
            }
            default: {
                return chain.proceed();
            }
        }
    }

    /** 收集 key0..key9 与它们的屏幕矩形；少于 8 个视为布局不认识，放弃接管。 */
    private static boolean collectKeys(View root, State state) {
        state.keys.clear();
        collectKeys(root, state.keys);
        if (state.keys.size() < 8) {
            return false;
        }
        int[] loc = new int[2];
        StringBuilder rects = new StringBuilder("[密码滑动] 键矩形:");
        for (int i = 0; i < state.keys.size(); i++) {
            View key = state.keys.get(i);
            key.getLocationOnScreen(loc);
            state.rects[i][0] = loc[0];
            state.rects[i][1] = loc[1];
            state.rects[i][2] = loc[0] + key.getWidth();
            state.rects[i][3] = loc[1] + key.getHeight();
            rects.append(" ").append(nameOf(key)).append("[").append(state.rects[i][0]).append(",")
                    .append(state.rects[i][1]).append(",").append(state.rects[i][2]).append(",")
                    .append(state.rects[i][3]).append("]");
        }
        LogUtil.logAlwaysOnce("pin-swipe-rects", rects.toString());
        return true;
    }

    private static void collectKeys(View view, List<View> out) {
        if (out.size() >= 10) {
            return;
        }
        String name = resName(view);
        if (name != null) {
            for (int id : KEY_IDS) {
                if (name.equals("key" + id)) {
                    out.add(view);
                    return;
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectKeys(group.getChildAt(i), out);
                if (out.size() >= 10) {
                    return;
                }
            }
        }
    }

    private static View hit(State state, float rawX, float rawY) {
        int count = state.keys.size();
        for (int i = 0; i < count; i++) {
            int[] r = state.rects[i];
            if (rawX >= r[0] && rawX <= r[2] && rawY >= r[1] && rawY <= r[3]) {
                View key = state.keys.get(i);
                if (key.isAttachedToWindow() && key.getVisibility() == View.VISIBLE) {
                    return key;
                }
            }
        }
        return null;
    }

    private static void press(final View pinView, final View key) {
        try {
            if (!key.isAttachedToWindow()) {
                return;
            }
            LogUtil.logAlways("[密码滑动] 触发点击 " + resName(key));
            key.setPressed(true);
            key.postDelayed(new Runnable() {
                @Override
                public void run() {
                    key.setPressed(false);
                }
            }, 90L);
            key.playSoundEffect(SoundEffectConstants.CLICK);
            key.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (key.performClick()) {
                return;
            }
            Method onKeyClick = sOnKeyClick;
            if (onKeyClick != null) {
                onKeyClick.setAccessible(true);
                onKeyClick.invoke(pinView, key);
            } else {
                LogUtil.logStartup("[密码滑动] 键不可点击且没有 onKeyClick 回退");
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[密码滑动] 按键触发失败: " + th);
        }
    }

    private static View resolvePin(View self) {
        View cached = sPinView;
        if (cached != null && cached.isShown()) {
            return cached;
        }
        if (self instanceof ViewGroup) {
            View found = findPin((ViewGroup) self);
            if (found != null) {
                sPinView = found;
                return found;
            }
        }
        return null;
    }

    private static View findPin(ViewGroup root) {
        Class<?> cls = sPinClass;
        if (cls == null) {
            return null;
        }
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (cls.isInstance(child) && child.isShown()) {
                return child;
            }
            if (child instanceof ViewGroup) {
                View found = findPin((ViewGroup) child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String nameOf(View view) {
        String name = resName(view);
        return name == null ? "?" : name;
    }

    private static String resName(View view) {
        try {
            int id = view.getId();
            if (id == View.NO_ID) {
                return null;
            }
            return view.getResources().getResourceEntryName(id);
        } catch (Throwable th) {
            return null;
        }
    }

    private static Method findMethod(Class<?> cls, String name, Class<?>... params) {
        Class<?> cur = cls;
        while (cur != null) {
            try {
                return cur.getDeclaredMethod(name, params);
            } catch (NoSuchMethodException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }
}
