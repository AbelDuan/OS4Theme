package com.abel.hyperosglass.os4;

import android.content.Context;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 超级岛「只加长、不加高」的 DPI 适配（v3.11.0）。
 *
 * <h2>要解决的问题</h2>
 * 系统密度被调低（例如 440 → 350）后，超级岛的 dp 尺寸跟着缩水，而前置挖孔是<b>物理像素</b>
 * 固定不变，于是时间/图标被挤到孔边缘，看起来像被摄像头挡掉一块。
 *
 * <h2>唯一加宽点：把「计算用的孔宽」报大</h2>
 * 插件算大岛尺寸的公式里，<b>孔宽是一个加数</b>：
 * <pre>
 * iMax2      = max(min(cutoutWidth + 2 * max(leftArea, rightArea), maxWidth), minWidth)
 * bigIslandX = (screenWidth - iMax2) / 2
 * 双岛: space = space + cutoutWidth + left + right + smallIslandWidth
 * </pre>
 * 所以在 {@code DynamicIslandContentViewPhoneHelper.calculateBigIslandWidth(params)}
 * 的入口把 {@code params.cutoutWidth} 加一个增量，岛就会正好变宽这么多，
 * 而且<b>左右由插件自己重新居中</b>，单岛与双岛各走各自公式都成立。
 * 真实挖孔尺寸不受影响，内容也不会被挤压 —— 插件只是按更宽的孔给左右各多分一点空间。
 *
 * <h2>v3.11.0 修掉的两个坑</h2>
 * <ol>
 *   <li><b>滑杆无效</b>：配置通道 {@link CfgChannel} 的编码/解码漏了
 *       {@code island_width_scale}，SystemUI 侧永远读到默认值 ⇒ 增量恒为 0。
 *       现在往返都带这个键（见 CfgChannel.encode/decode/fromPrefs）。</li>
 *   <li><b>双重加宽</b>：过去同一次计算里 {@code params} 与 {@code calculateBigIslandWidth()}
 *       两个 hook 都在加宽，实际宽了 2 倍且左右会偏。现在只保留 params 这一层，
 *       calc hook 仅用于「记录实例 + 打出比例/宽度诊断」。</li>
 * </ol>
 *
 * <h2>为什么不用其它写法（都在真机上试过）</h2>
 * <ul>
 *   <li>hook 8 个 {@code setBigIsland*}：方法体只有一个字段赋值，被 R8 内联，触发 0 次。</li>
 *   <li>hook {@code get*Width}：返回值同样被内联，布局读的是字段本身。</li>
 *   <li>hook {@code onMeasure} 再加宽：被父容器下一次布局覆盖回去。</li>
 *   <li>放大 {@code island_space} 等资源：岛的宽度不是 wrap_content，只会挤压内容。</li>
 * </ul>
 *
 * <h2>增量公式</h2>
 * {@code delta = 54 × 7.5 × (比例% − 100) / 100 × (物理密度 / 当前密度 − 1)}
 * <ul>
 *   <li>以「外屏孔宽 54px」为基准 → 内外屏、不同 DPI 下视觉补偿量一致；</li>
 *   <li>116%（默认）在外屏 350dpi 下约 +17px；200% 约 +104px（实机验收过的档位）；</li>
 *   <li>比例 &lt; 100 时增量为负 —— 岛会缩短（v3.11.0 起双向都生效）。</li>
 * </ul>
 */
final class IslandDpiAdapt {

    private static final String BASE_CLASS =
            "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView";
    private static final String CONTENT_CLASS =
            "miui.systemui.dynamicisland.window.content.DynamicIslandContentView";
    private static final String HELPER_CLASS =
            "miui.systemui.dynamicisland.window.content.helpers.DynamicIslandContentViewPhoneHelper";

    /** 挖孔宽度基准（外屏前置孔 54px）。 */
    private static final float CUTOUT_PX = 54f;

    /** 加长系数，见类注释里的实测对照。 */
    private static final float FACTOR = 7.5f;

    /**
     * 见过的岛实例（弱引用，不阻止回收）。
     *
     * <p>滑杆改动后要「立即重算」，能拿来重算的只有真实存在的视图。这里不区分
     * 有没有加过量 —— 否则「当前是官方宽度、一次都没加过」时集合为空，
     * 用户第一次拖滑杆就没有实例可刷。
     */
    private static final java.util.Map<Object, Boolean> sKnown =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Object, Boolean>());

    private static volatile int sPhysDpi = -1;
    private static volatile Class<?> sHookedClass = null;
    private static volatile boolean sWatching = false;

    private IslandDpiAdapt() {
    }

    /**
     * 监听插件类的真实加载时机（最可靠的入口）。
     *
     * <p>插件类由 MIUI 自己的 loader 加载，传给注入回调的 loader 不一定能解析到它；
     * 这里挂 {@code ClassLoader.loadClass(String)}，等有人真要加载超级岛基类时，
     * 再拿那个 Class 的 loader 去安装 hook —— 一定是同一个 Class 对象。
     */
    static void watchPluginClassLoad(final XposedModule module) {
        if (sWatching) {
            return;
        }
        sWatching = true;
        try {
            Method m = ClassLoader.class.getMethod("loadClass", String.class);
            module.hook(m)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("island-classload")
                    .intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object arg = chain.getArg(0);
                            Object r = chain.proceed();
                            try {
                                if (arg instanceof String && r instanceof Class) {
                                    String name = (String) arg;
                                    if (name.startsWith("miui.systemui.dynamicisland.window.content.")) {
                                        ClassLoader real = ((Class<?>) r).getClassLoader();
                                        if (real != null) {
                                            install(module, real);
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {
                                // 不干扰类加载
                            }
                            return r;
                        }
                    });
            android.util.Log.e("OS4THEMER", "classload watcher installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "classload watcher fail: " + th);
        }
    }

    /** 插件 ClassLoader 就绪后调用（内部按 Class 去重）。 */
    static void install(final XposedModule module, ClassLoader cl) {
        if (cl == null) {
            return;
        }
        try {
            Class<?> base = findClass(cl, BASE_CLASS);
            if (base == null) {
                return;
            }
            if (sHookedClass == base) {
                return;
            }
            sHookedClass = base;
            android.util.Log.e("OS4THEMER", "install ok, cls=" + base);
            installParamsHook(module, cl);
            installCalcHook(module, cl);
            installAttachHook(module, base);
        } catch (Throwable th) {
            LogUtil.logAlways("[超级岛] 安装失败: " + th);
        }
    }

    /** 按「传入 loader → 其父链」逐个尝试，拿到第一个能解析出目标类的 loader。 */
    private static Class<?> findClass(ClassLoader cl, String name) {
        for (ClassLoader c = cl; c != null; c = c.getParent()) {
            try {
                return Class.forName(name, false, c);
            } catch (Throwable ignored) {
                // 继续看父 loader
            }
        }
        return null;
    }

    /**
     * 主加宽层：把传给官方计算公式的 {@code cutoutWidth} 加一个增量。
     *
     * <p>写的是「参数对象里的一个 int 字段」，插件随后用它算总宽与左右内容区，
     * 所以宽度变化由插件自己完成，居中也是它自己的公式保证的。
     */
    private static void installParamsHook(final XposedModule module, ClassLoader cl) {
        try {
            Class<?> helper = findClass(cl, HELPER_CLASS);
            if (helper == null) {
                android.util.Log.e("OS4THEMER", "helper class not found");
                return;
            }
            Method m = null;
            for (Method cand : helper.getDeclaredMethods()) {
                if ("calculateBigIslandWidth".equals(cand.getName()) && cand.getParameterCount() == 1) {
                    m = cand;
                    break;
                }
            }
            if (m == null) {
                android.util.Log.e("OS4THEMER", "helper.calculateBigIslandWidth not found");
                return;
            }
            m.setAccessible(true);
            module.hook(m)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("island-params")
                    .intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object params = chain.getArg(0);
                            if (MainHook.sIslandDpiFix.get() && params != null) {
                                patchCutout(params);
                            }
                            return chain.proceed();
                        }
                    });
            android.util.Log.e("OS4THEMER", "params hook installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "params hook fail: " + th);
        }
    }

    /** 把 delta 加到参数对象的 cutoutWidth 上（每一步失败都只影响本次加宽）。 */
    private static void patchCutout(Object params) {
        try {
            int delta = deltaPx();
            if (delta == 0) {
                return;
            }
            Field f = params.getClass().getDeclaredField("cutoutWidth");
            f.setAccessible(true);
            int original = f.getInt(params);
            f.setInt(params, original + delta);
            android.util.Log.e("OS4THEMER", "params cutout " + original + " -> " + (original + delta)
                    + " scale=" + MainHook.sIslandWidthScale.get());
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "params patch fail: " + th);
        }
    }

    /**
     * 计算入口：只做「记录实例 + 诊断输出」，<b>不再改宽度</b>。
     *
     * <p>v3.9.10 在这里用反射改字段，同时 params hook 也在加宽 ⇒ 一次计算被加了两遍
     * （实测 52px 的档位变成 +104px、左右还会偏）。宽度留给 params 那一层。
     */
    private static void installCalcHook(final XposedModule module, ClassLoader cl) {
        try {
            Class<?> cls = findClass(cl, CONTENT_CLASS);
            if (cls == null) {
                return;
            }
            Method m = cls.getMethod("calculateBigIslandWidth");
            m.setAccessible(true);
            module.hook(m)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("island-calc")
                    .intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object result = chain.proceed();
                            Object self = chain.getThisObject();
                            if (self != null) {
                                sKnown.put(self, Boolean.TRUE);
                                if (self instanceof View) {
                                    View v = (View) self;
                                    android.util.Log.e("OS4THEMER", "calc scale="
                                            + MainHook.sIslandWidthScale.get()
                                            + " delta=" + deltaPx()
                                            + " w=" + readInt(self, "BigIslandViewWidth")
                                            + " x=" + readInt(self, "BigIslandX")
                                            + " h=" + v.getHeight());
                                }
                            }
                            return result;
                        }
                    });
            android.util.Log.e("OS4THEMER", "calc hook installed");
        } catch (Throwable th) {
            LogUtil.logAlways("[超级岛] 挂钩失败: " + th);
        }
    }

    /**
     * 岛每次变为可见时主动算一次。
     *
     * <p>{@code calculateBigIslandWidth()} 只在插件认为「尺寸失效」时才调用，
     * 稳定态下宽度读的是早先算好的缓存 —— hook 装上了也可能一次不触发。
     */
    private static void installAttachHook(final XposedModule module, Class<?> baseCls) {
        try {
            Method m = baseCls.getMethod("setVisibility", int.class);
            m.setAccessible(true);
            module.hook(m)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("island-attach")
                    .intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object r = chain.proceed();
                            final Object self = chain.getThisObject();
                            Object arg = chain.getArg(0);
                            boolean visible = !(arg instanceof Integer) || (Integer) arg == 0;
                            if (!visible || self == null || !baseCls.isInstance(self)
                                    || !MainHook.sIslandDpiFix.get()) {
                                return r;
                            }
                            sKnown.put(self, Boolean.TRUE);
                            try {
                                ((View) self).post(new Runnable() {
                                    @Override
                                    public void run() {
                                        recalc(self);
                                    }
                                });
                            } catch (Throwable ignored) {
                                // post 失败就保持原状，下一次布局仍会走正常计算
                            }
                            return r;
                        }
                    });
            android.util.Log.e("OS4THEMER", "attach hook installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "attach hook fail: " + th);
        }
    }

    /**
     * 让已经出现过的岛按当前比例立即重算一次（滑杆改动即时生效）。
     *
     * <p>设置页改的是配置，SystemUI 不会因此重算岛宽 —— 用户拖完滑杆看到的是旧宽度，
     * 自然判定「调节无效」。这里对已知实例直接调一次计算，并请求重新布局。
     */
    static void applyNow() {
        java.util.List<Object> keys;
        synchronized (sKnown) {
            keys = new java.util.ArrayList<Object>(sKnown.keySet());
        }
        for (final Object o : keys) {
            try {
                if (o instanceof View) {
                    // 必须在视图自己的消息队列里重算：reload 广播可能来自 binder 线程，
                    // 直接反射调用会碰到 requestLayout 的「非 UI 线程」检查。
                    ((View) o).post(new Runnable() {
                        @Override
                        public void run() {
                            recalc(o);
                        }
                    });
                } else {
                    recalc(o);
                }
            } catch (Throwable ignored) {
                // 实例已 detach 或不可用时跳过，下一次布局仍会走正常计算
            }
        }
        android.util.Log.e("OS4THEMER", "applyNow instances=" + keys.size()
                + " scale=" + MainHook.sIslandWidthScale.get());
    }

    /** 重算单个岛实例并请求重新布局（调用方保证在 UI 线程）。 */
    private static void recalc(Object o) {
        try {
            Method calc = o.getClass().getMethod("calculateBigIslandWidth");
            calc.invoke(o);
            if (o instanceof View) {
                View v = (View) o;
                v.requestLayout();
                v.invalidate();
            }
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "recalc fail: " + th);
        }
    }

    /** 反射读一个 int 字段（只用于诊断日志，读不到返回 -1）。 */
    private static int readInt(Object self, String name) {
        try {
            Object v = self.getClass().getMethod("get" + name).invoke(self);
            return v instanceof Integer ? (Integer) v : -1;
        } catch (Throwable th) {
            return -1;
        }
    }

    /** 要补的像素：按当前比例现算，不做缓存（比例随时会被滑杆改）。 */
    private static int deltaPx() {
        int phys = physDpi();
        if (phys <= 0) {
            return 0;
        }
        // 插件 Context 的 Resources 有自己的一套密度（实测仍是物理 440），
        // 系统密度 override 只反映在 Resources.getSystem() 上，所以这里以它为准。
        int cur = Resources.getSystem().getDisplayMetrics().densityDpi;
        int scale = MainHook.sIslandWidthScale.get();
        if (cur <= 0 || scale == 100) {
            return 0;
        }
        // 注意：这里不要求 phys > cur。密度没被调低时，用户仍可以手动把岛拉长/缩短
        // （比例本身就是绝对值，100% 恒等于官方宽度）。
        return Math.round(CUTOUT_PX * FACTOR * ((scale - 100) / 100f) * ((float) phys / cur - 1f));
    }

    /** 当前显示密度（会被系统的 density override 影响）。 */
    private static int currentDpi(Context ctx) {
        if (ctx == null) {
            return -1;
        }
        try {
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            return dm != null ? dm.densityDpi : -1;
        } catch (Throwable th) {
            return -1;
        }
    }

    /** 物理密度（ro.sf.lcd_density）：与当前密度对比得出需要补多少。 */
    private static int physDpi() {
        int cached = sPhysDpi;
        if (cached > 0) {
            return cached;
        }
        int value = 0;
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method getInt = sp.getMethod("getInt", String.class, int.class);
            value = (Integer) getInt.invoke(null, Constants.PROP_PHYSICAL_DENSITY, 0);
        } catch (Throwable ignored) {
            value = 0;
        }
        if (value <= 0) {
            try {
                value = Resources.getSystem().getDisplayMetrics().densityDpi;
            } catch (Throwable ignored) {
                value = 0;
            }
        }
        sPhysDpi = value;
        return value;
    }
}
