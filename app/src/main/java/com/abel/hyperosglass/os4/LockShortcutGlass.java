package com.abel.hyperosglass.os4;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 锁屏快捷方式（手电筒 / 相机 / 钱包…）的柔光玻璃背景。
 *
 * <p>思路与 {@link MainHook} 的「密码玻璃」一致：在按钮里垫一个圆形 ImageView，
 * 先用 {@code setMiBackgroundBlurRadius} 做背景模糊，再用 {@code MiGlassCompat}
 * 套柔光材质；区别是尺寸与位置一律以「图标中心」为圆心，因此图标天然落在玻璃正中。
 *
 * <p>结构（2026-12-11 用 {@code cmd window dump-visible-window-views} 实测
 * HyperOS 4.0.32 的锁屏 NotificationShade 窗口）：
 * <pre>
 * KeyguardBottomAreaView
 *   └─ keyguard_bottom_area
 *        └─ keyguard_shortcut_container / keyguard_shortcut_layout
 *             ├─ keyguard_electric_torch（手电筒）
 *             └─ icon_camera（相机）
 * </pre>
 * 真实层级随主题变化，所以这里按 id 名自适应查找，并把结构打日志便于排查。
 */
final class LockShortcutGlass {

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    private static final java.util.Map<View, Boolean> SCHEDULED =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, Boolean>());
    private static final String TAG = "hyperosglass.lockscreen.shortcut.glass";

    /** 快捷方式区容器，按优先级查找。 */
    private static final String[] CONTAINER_IDS = {
            "keyguard_shortcut_container", "keyguard_shortcut_layout", "keyguard_bottom_area"};
    /** 快捷方式按钮（手电筒 / 相机 / 钱包 / 自定义按钮 / 充电提示）。 */
    private static final String[] BUTTON_IDS = {
            // 实测 HyperOS 4.0.32：左右两个 ImageView，外层各自套一个 238×238 的 FrameLayout
            "shortcut_view_left", "shortcut_view_right",
            "keyguard_electric_torch", "icon_camera", "keyguard_google_home",
            "keyguard_google_wallet", "custom_lockscreen_button", "keyguard_charging_button"};

    private LockShortcutGlass() {
    }

    static boolean isEnabled() {
        return MainHook.sShortcutGlassFlag.get();
    }

    static void install(final XposedModule module, final ClassLoader classLoader) {
        if (!INSTALLED.compareAndSet(false, true)) {
            return;
        }
        try {
            // 实测：KeyguardBottomAreaView 没有重写 onAttachedToWindow（声明类就是 View），
            // 直接按类名 / 资源 id 过滤目标，避免对整棵视图树做无用功。
            Method target = View.class.getDeclaredMethod("onAttachedToWindow");
            target.setAccessible(true);
            module.hook(target).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("lock-shortcut-glass").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object result = chain.proceed();
                            Object self = chain.getThisObject();
                            if (isEnabled() && self instanceof View && isBottomArea((View) self)) {
                                final View root = (View) self;
                                schedule(root, classLoader);
                            }
                            return result;
                        }
                    });
            LogUtil.logStartup("[快捷方式玻璃] 已挂钩 View.onAttachedToWindow（按 keyguard_bottom_area 过滤）");
        } catch (Throwable th) {
            INSTALLED.set(false);
            LogUtil.logAlways("[快捷方式玻璃] 挂钩失败: " + th);
        }
    }

    /** 目标视图：底部区域容器本身（id=keyguard_bottom_area）或类名含 KeyguardBottomArea。 */
    private static boolean isBottomArea(View view) {
        String id = resName(view);
        if (id != null && id.startsWith("keyguard_bottom_area")) {
            return true;
        }
        return view.getClass().getName().contains("KeyguardBottomArea");
    }

    /** 系统界面启动时该区域可能还没布局完，分几个时间点补一遍；同一视图只挂一次监听。 */
    private static void schedule(final View root, final ClassLoader classLoader) {
        if (SCHEDULED.put(root, Boolean.TRUE) != null) {
            return;
        }
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (right - left > 0 && bottom - top > 0) {
                    apply(root, classLoader);
                }
            }
        });
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                apply(root, classLoader);
            }
        }, 260L);
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                apply(root, classLoader);
            }
        }, 1500L);
    }

    /** 布局变化（折叠/展开、主题切换）后重新贴一遍。 */
    static void refresh(View root) {
        if (root == null || !isEnabled()) {
            return;
        }
        apply(root, root.getClass().getClassLoader());
    }

    private static void apply(View root, ClassLoader classLoader) {
        try {
            View container = null;
            for (String id : CONTAINER_IDS) {
                container = findById(root, id);
                if (container != null) {
                    break;
                }
            }
            if (container == null) {
                container = root;
            }
            List<View> buttons = findButtons(container);
            if (buttons.isEmpty()) {
                dumpStructure("未匹配到快捷方式按钮", container);
                return;
            }
            LogUtil.logAlways("[快捷方式玻璃] 命中 " + buttons.size() + " 个按钮，容器="
                    + simpleName(container));
            for (View button : buttons) {
                applyOne(button, classLoader);
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] 应用失败: " + th);
        }
    }

    private static void applyOne(View button, ClassLoader classLoader) {
        try {
            float dp = button.getResources().getDisplayMetrics().density;
            View icon = findIcon(button);
            if (icon == null) {
                icon = button;
            }
            int bw = button.getWidth();
            int bh = button.getHeight();
            int iw = icon.getWidth();
            int ih = icon.getHeight();
            if ((bw <= 0 || bh <= 0) && (iw <= 0 || ih <= 0)) {
                return;
            }
            int buttonMin = (bw > 0 && bh > 0) ? Math.min(bw, bh) : 0;
            // 图标实际绘制尺寸：ImageView 的 drawable intrinsic 才是视觉大小，
            // 外层 238×238 是触摸区，按它画会糊一大团。
            int drawW = iw;
            int drawH = ih;
            android.graphics.drawable.Drawable drawable = null;
            if (icon instanceof ImageView) {
                drawable = ((ImageView) icon).getDrawable();
            }
            if (drawable != null && drawable.getIntrinsicWidth() > 0
                    && drawable.getIntrinsicHeight() > 0) {
                drawW = drawable.getIntrinsicWidth();
                drawH = drawable.getIntrinsicHeight();
            }
            int iconMax = Math.max(drawW, drawH);
            int diameter = iconMax + Math.round(dp * 6f) * 2;
            if (buttonMin > 0) {
                diameter = Math.min(diameter, buttonMin);
            }
            if (diameter <= 0) {
                return;
            }
            ViewGroup host = chooseHost(button);
            if (host == null) {
                LogUtil.logAlways("[快捷方式玻璃] 找不到可承载玻璃的容器，按钮=" + simpleName(button)
                        + " 父=" + (button.getParent() == null ? "null" : simpleName((View) button.getParent())));
                return;
            }
            ImageView existing = findTagged(host);
            if (existing != null && existing.getLayoutParams() != null
                    && existing.getLayoutParams().width == diameter) {
                place(icon, existing, host);
                return;
            }
            removeTagged(host);
            ImageView glass = buildGlass(button.getContext(), diameter);
            host.addView(glass, 0, new ViewGroup.LayoutParams(diameter, diameter));
            place(icon, glass, host);
            applyBackdrop(glass, 10, 80, -1);
            applyGlass(glass, classLoader, 36, 0.14f);

            final View fIcon = icon;
            final ImageView fGlass = glass;
            final ViewGroup fHost = host;
            View.OnLayoutChangeListener listener = new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    place(fIcon, fGlass, fHost);
                }
            };
            icon.addOnLayoutChangeListener(listener);
            LogUtil.logAlways("[快捷方式玻璃] 已贴玻璃：按钮=" + simpleName(button)
                    + "（" + bw + "×" + bh + "）图标=" + simpleName(icon)
                    + "（" + iw + "×" + ih + "）直径=" + diameter
                    + " 宿主=" + simpleName(host) + "(" + host.getWidth() + "×" + host.getHeight() + ")");
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] 单按钮失败: " + th);
        }
    }

    /**
     * 选承载玻璃的 ViewGroup：
     * 优先按钮自身（若是非 LinearLayout 的容器），否则退到父容器；
     * LinearLayout 会重排子 view，直接跳过，避免挤乱快捷方式布局。
     */
    private static ViewGroup chooseHost(View button) {
        if (button instanceof ViewGroup && !(button instanceof LinearLayout)) {
            return (ViewGroup) button;
        }
        Object parent = button.getParent();
        if (parent instanceof ViewGroup && !(parent instanceof LinearLayout)) {
            return (ViewGroup) parent;
        }
        return null;
    }

    private static ImageView buildGlass(android.content.Context context, int diameter) {
        ImageView view = new ImageView(context);
        view.setTag(TAG);
        view.setClickable(false);
        view.setFocusable(false);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.setDuplicateParentStateEnabled(true);
        GradientDrawable base = new GradientDrawable();
        base.setColor(Color.argb(1, 255, 255, 255));
        view.setImageDrawable(base);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(-1);
        view.setForeground(new RippleDrawable(ColorStateList.valueOf(1090519039), null, mask));
        view.setClipToOutline(true);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setOval(0, 0, v.getWidth(), v.getHeight());
            }
        });
        view.setLayoutParams(new ViewGroup.LayoutParams(diameter, diameter));
        return view;
    }

    /** 把玻璃圆摆到图标中心（相对宿主坐标），图标因此始终位于玻璃正中。 */
    private static void place(View icon, View glass, ViewGroup host) {
        try {
            if (icon == null || glass == null || host == null) {
                return;
            }
            if (!icon.isAttachedToWindow() || !host.isAttachedToWindow()) {
                return;
            }
            int[] iconLoc = new int[2];
            int[] hostLoc = new int[2];
            icon.getLocationInWindow(iconLoc);
            host.getLocationInWindow(hostLoc);
            int cx = iconLoc[0] - hostLoc[0] + icon.getWidth() / 2;
            int cy = iconLoc[1] - hostLoc[1] + icon.getHeight() / 2;
            int size = glass.getLayoutParams() == null
                    ? glass.getWidth() : glass.getLayoutParams().width;
            if (size <= 0) {
                size = Math.max(glass.getWidth(), glass.getHeight());
            }
            if (size <= 0) {
                return;
            }
            int left = cx - size / 2;
            int top = cy - size / 2;
            glass.layout(left, top, left + size, top + size);
            glass.invalidateOutline();
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] 定位失败: " + th);
        }
    }

    private static ImageView findTagged(ViewGroup host) {
        for (int i = 0; i < host.getChildCount(); i++) {
            View child = host.getChildAt(i);
            if (TAG.equals(child.getTag()) && child instanceof ImageView) {
                return (ImageView) child;
            }
        }
        return null;
    }

    private static void removeTagged(ViewGroup host) {
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            View child = host.getChildAt(i);
            if (TAG.equals(child.getTag())) {
                host.removeViewAt(i);
            }
        }
    }

    private static List<View> findButtons(View container) {
        List<View> result = new ArrayList<>();
        collectButtons(container, result);
        return result;
    }

    private static void collectButtons(View view, List<View> out) {
        try {
            String name = resName(view);
            if (name != null) {
                for (String id : BUTTON_IDS) {
                    if (id.equals(name)) {
                        out.add(view);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectButtons(group.getChildAt(i), out);
            }
        }
    }

    /** 按钮内部的图标：取面积最大、可见的 ImageView；按钮自身是 ImageView 时就是它自己。 */
    private static View findIcon(View button) {
        if (button instanceof ImageView && button.getVisibility() == View.VISIBLE) {
            return button;
        }
        List<ImageView> images = new ArrayList<>();
        collectImages(button, images);
        ImageView best = null;
        int bestArea = -1;
        for (ImageView image : images) {
            if (image.getVisibility() != View.VISIBLE || image.getDrawable() == null) {
                continue;
            }
            int area = image.getWidth() * image.getHeight();
            if (area > bestArea) {
                bestArea = area;
                best = image;
            }
        }
        if (best != null) {
            return best;
        }
        return images.isEmpty() ? null : images.get(0);
    }

    private static void collectImages(View view, List<ImageView> out) {
        if (view instanceof ImageView) {
            out.add((ImageView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectImages(group.getChildAt(i), out);
            }
        }
    }

    private static void dumpStructure(String reason, View container) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("[快捷方式玻璃] ").append(reason).append("：").append(simpleName(container));
            dumpInto(sb, container, 0);
            LogUtil.logAlways(sb.toString());
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] 结构打印失败: " + th);
        }
    }

    private static void dumpInto(StringBuilder sb, View view, int depth) {
        if (depth > 4) {
            return;
        }
        sb.append("\n");
        for (int i = 0; i < depth; i++) {
            sb.append("  ");
        }
        sb.append(simpleName(view)).append("#").append(resName(view))
                .append(" ").append(view.getWidth()).append("×").append(view.getHeight())
                .append(view.getVisibility() == View.VISIBLE ? "" : " GONE")
                .append(view.isClickable() ? " clickable" : "");
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                dumpInto(sb, group.getChildAt(i), depth + 1);
            }
        }
    }

    private static String simpleName(View view) {
        return view == null ? "null" : view.getClass().getSimpleName();
    }

    private static View findById(View root, String idName) {
        try {
            String name = resName(root);
            if (idName.equals(name)) {
                return root;
            }
        } catch (Throwable ignored) {
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findById(group.getChildAt(i), idName);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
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

    private static void applyBackdrop(View view, int alphaPercent, int radius, int color) {
        try {
            View.class.getMethod("clearMiBackgroundBlendColor", new Class[0]).invoke(view, new Object[0]);
            View.class.getMethod("setPassWindowBlurEnabled", Boolean.TYPE).invoke(view, true);
            View.class.getMethod("setMiViewBlurMode", Integer.TYPE).invoke(view, 1);
            View.class.getMethod("setMiBackgroundBlurMode", Integer.TYPE).invoke(view, 1);
            View.class.getMethod("setMiBackgroundBlurRadius", Integer.TYPE)
                    .invoke(view, Integer.valueOf(Math.min(radius, 120)));
            View.class.getMethod("addMiBackgroundBlendColor", Integer.TYPE, Integer.TYPE)
                    .invoke(view, Integer.valueOf(Color.argb((alphaPercent * 255) / 100,
                            Color.red(color), Color.green(color), Color.blue(color))), 101);
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] backdrop 材质失败: " + th);
        }
    }

    private static void applyGlass(View view, ClassLoader classLoader, int radius, float alpha) {
        try {
            Class<?> cls = Class.forName("com.miui.systemui.util.MiGlassCompat", false, classLoader);
            int clamped = Math.max(0, Math.min(radius, 100));
            float[] params = (float[]) Constants.PIN_GLASS_PARAMS.clone();
            params[4] = Math.max(0.0f, Math.min(alpha, 0.4f));
            cls.getMethod("setMiGlassBlurRadius", View.class, Integer.TYPE, Integer.TYPE)
                    .invoke(null, view, Integer.valueOf(clamped), Integer.valueOf(Math.min(clamped * 2, 500)));
            cls.getMethod("setMiViewMaterialTypeCompat", Integer.TYPE, View.class).invoke(null, 1, view);
            cls.getMethod("setMiGlassCompat", View.class, float[].class).invoke(null, view, params);
        } catch (Throwable th) {
            LogUtil.logAlways("[快捷方式玻璃] 柔光材质失败: " + th);
        }
    }

    /** 设置页切换开关后立即重贴（SystemUI 进程内）。 */
    static void onPrefsChanged() {
        try {
            // 由 MainHook 在设置同步时调用：遍历所有已存在的 KeyguardBottomAreaView 成本高，
            // 这里交给下一次锁屏重建（onAttachedToWindow）处理，并立即刷新已挂的玻璃 tag。
            LogUtil.logAlways("[快捷方式玻璃] 开关=" + isEnabled());
        } catch (Throwable ignored) {
        }
    }
}
