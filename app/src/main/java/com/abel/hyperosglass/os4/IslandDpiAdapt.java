package com.abel.hyperosglass.os4;

import android.content.Context;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 超级岛「只加长、不加高」的 DPI 适配（v3.9.10 正式版）。
 *
 * <h2>要解决的问题</h2>
 * 系统密度被调低（例如外屏 440 → 350）后，超级岛的 dp 尺寸跟着缩水，而前置挖孔是<b>物理像素</b>
 * 固定 54px，于是时间/图标被挤到孔边缘，看起来像被摄像头挡掉一块。
 *
 * <h2>做法</h2>
 * 只把岛的<b>宽度</b>按「物理密度 / 当前密度」的比例补回来（高度、字号、图标一律不动），
 * 并保持左右对称（X 左移半个增量），让孔落在岛中间的留白里。
 * 单岛与双岛/多岛都覆盖：两组字段（普通态与 {@code ...HasSmallIsland}）同一处一起改。
 *
 * <h2>为什么挂在 calculateBigIslandWidth 上</h2>
 * 岛宽的唯一来源是
 * {@code DynamicIslandContentView.calculateBigIslandWidth()} 里的
 * {@code setBigIslandViewWidth(result.getBigIslandViewWidth())}。
 *
 * <p>实测走过的弯路（都在真机上验证过，结论是必须这样写）：
 * <ul>
 *   <li>hook 那 8 个 {@code setBigIsland*}：方法体只有一个字段赋值，被 R8 内联，
 *       运行时没有真实调用点 —— hook 装上了但一次都不触发（日志里 0 次）。</li>
 *   <li>hook {@code get*Width}：返回值同样被内联，布局读的是字段本身。</li>
 *   <li>hook {@code onMeasure} 再加宽：被父容器下一次布局覆盖回去。</li>
 *   <li>放大 {@code island_space} 等资源：岛的宽度不是 wrap_content，加空隙只会挤压内容
 *       （实测时间被截断成 “09:”）。</li>
 * </ul>
 *
 * <p>而 {@code calculateBigIslandWidth()} 方法体较大、没有被内联，返回之后用
 * <b>反射</b>调用 getter/setter 写回字段即可：反射走的是真实方法，不受内联影响。
 * 实测外屏（密度 350）岛宽 289 → 367，高度 86 不变，中心线与孔中心 584 对齐。
 *
 * <h2>增量怎么算</h2>
 * {@code delta = 孔宽(54px) × 3.6 × (物理密度 / 当前密度 − 1)}，物理密度取
 * {@code ro.sf.lcd_density}。以孔宽为基准 → 内外屏、不同 DPI 下视觉补偿量一致；
 * 系数 3.6 是实机上「刚好让内容离开孔、又不把岛拉成一条」的值：
 * 实测（外屏 350dpi、物理 440）：系数 7.5 时增量约 104px，岛宽 289 → 394，
 * 用户的验收标准就是这个宽度；更小的系数会让内容重新贴到孔边缘。
 * 系统密度未被调低时（当前 ≥ 物理）不做事，保持官方原样。
 */
final class IslandDpiAdapt {

    /** Android 基类与本适配相关的方法名。 */
    private static final String BASE_CLASS =
            "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView";
    private static final String CONTENT_CLASS =
            "miui.systemui.dynamicisland.window.content.DynamicIslandContentView";

    /** 需要按增量写回的字段（getter/setter 后缀），值为系数：1 = 整份，0.5 = 半份，-0.5 = 左移半个。 */
    private static final String[][] FIELDS = {
            {"BigIslandViewWidth", "1"},
            {"BigIslandLeftWidth", "0.5"},
            {"BigIslandRightWidth", "0.5"},
            {"BigIslandX", "-0.5"},
            {"BigIslandViewWidthHasSmallIsland", "1"},
            {"BigIslandLeftWidthHasSmallIsland", "0.5"},
            {"BigIslandRightWidthHasSmallIsland", "0.5"},
            {"BigIslandXHasSmallIsland", "-0.5"},
    };

    /** 挖孔宽度基准（外屏前置孔 54px）。 */
    private static final float CUTOUT_PX = 54f;

    /** 加长系数，见类注释里的实测对照。 */
    private static final float FACTOR = 7.5f;

    /** 每个岛实例上「上一次已经加进去的量」，用于把字段还原成插件自己算出的基准值，避免反复重算时累积。 */
    private static final java.util.Map<Object, int[]> sApplied =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Object, int[]>());

    private static volatile int sLastScale = -1;
    private static volatile int sPhysDpi = -1;
    private static volatile Class<?> sHookedClass = null;

    private IslandDpiAdapt() {
    }

    private static volatile boolean sWatching = false;

    /**
     * 监听插件类的真实加载时机（最可靠的入口）。
     *
     * <p>插件类由 MIUI 自己的 loader 加载，传给注入回调的 loader 不一定能解析到它；
     * 这里挂 {@code ClassLoader.loadClass(String)}，等有人真要加载超级岛基类时再拿那个
     * Class 的 loader 去安装 hook —— 一定是同一个 Class 对象，不会再出现「找到了类却挂不上」。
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

    /** 由插件 ClassLoader 就绪后调用（内部按 Class 去重）。 */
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
            installResultHook(module, cl);
            installCalcHook(module, cl);
            installAttachHook(module, base);
            installRefreshHook(module, base);
        } catch (Throwable th) {
            LogUtil.logAlways("[超级岛] 安装失败: " + th);
        }
    }

    /**
     * 在「物理密度 → 当前密度」有落差时找类。
     *
     * <p>MIUI 把插件 dex 交给专用 ClassLoader，传入的那个 loader 不一定能直接看到超级岛类；
     * 按「传入 loader → 其父链」逐个尝试，拿到第一个能解析出基类的 loader。
     */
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
     * 挂钩 {@code calculateBigIslandWidth()}：算完后把岛宽按增量写回。
     *
     * <p>这是唯一在真机上验证有效的入口，原因见类注释。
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
                            Object self = chain.getThisObject();
                            // 插件把当前字段值当作重算输入，所以必须先把上次加的量还原，
                            // 否则每重算一次就叠加一次（实测 289 → 460 且中心偏右）。
                            int scale = MainHook.sIslandWidthScale.get();
                            if (scale != sLastScale) {
                                // 用户拖了滑杆：清掉缓存，让这一轮按新比例重新补
                                sLastScale = scale;
                                sApplied.clear();
                            }
                            int[] applied = null;
                            if (self != null) {
                                applied = sApplied.get(self);
                                if (applied != null) {
                                    // 先把上次加的量减回去：插件会用当前字段值当重算输入，
                                    // 不还原就会一次比一次长（实测 289 → 532）。
                                    for (int i = 0; i < FIELDS.length; i++) {
                                        if (applied[i] != 0) {
                                            restore(self, FIELDS[i][0], applied[i]);
                                            applied[i] = 0;
                                        }
                                    }
                                }
                            }
                            Object result = chain.proceed();
                            if (!MainHook.sIslandDpiFix.get() || !(self instanceof View)) {
                                return result;
                            }
                            int delta = deltaPx((View) self);
                            if (delta <= 0) {
                                return result;
                            }
                            if (applied == null) {
                                applied = new int[FIELDS.length];
                                sApplied.put(self, applied);
                            }
                            int half = delta / 2;
                            for (int i = 0; i < FIELDS.length; i++) {
                                float k = Float.parseFloat(FIELDS[i][1]);
                                int add = k == 1f ? delta : (k == 0.5f ? half : -half);
                                applied[i] = bump(self, FIELDS[i][0], add);
                            }
                            LogUtil.logAlways("[超级岛] 已加长 " + delta + "px（密度 "
                                    + currentDpi(((View) self).getContext())
                                    + " / 物理 " + physDpi() + "）");
                            return result;
                        }
                    });
            LogUtil.logAlways("[超级岛] 已挂钩岛宽计算（只加长，物理密度=" + physDpi() + "）");
            android.util.Log.e("OS4THEMER", "calc hook installed");
        } catch (Throwable th) {
            LogUtil.logAlways("[超级岛] 挂钩失败: " + th);
        }
    }

    /**
     * 反射 get → 先减掉上次加的量、再写入本次的量 → set。
     *
     * <p>{@code calculateBigIslandWidth()} 会以当前字段值作为输入反复重算，
     * 如果只是「读值 + 增量」，第二次重算起就会叠加（实测 289 → 460 并偏右）。
     * 所以每个实例记住自己上次加了多少，先还原成插件算出的基准值再补一次。
     *
     * @return 本次实际写入的增量（写失败返回 0）
     */
    private static int bump(Object self, String name, int add) {
        try {
            Method get = self.getClass().getMethod("get" + name);
            Method set = self.getClass().getMethod("set" + name, int.class);
            Object cur = get.invoke(self);
            if (!(cur instanceof Integer)) {
                return 0;
            }
            int v = (Integer) cur;
            if (v <= 0) {
                return 0;
            }
            set.invoke(self, v + add);
            return add;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 要补的像素：按当前比例现算，不做缓存（比例随时会被滑杆改）。 */
    private static int deltaPx(View view) {
        int phys = physDpi();
        if (phys <= 0) {
            return 0;
        }
        // 插件 Context 的 Resources 有自己的一套密度（实测仍是物理 440），
        // 系统密度 override 只反映在 Resources.getSystem() 上，所以这里以它为准。
        int cur = Resources.getSystem().getDisplayMetrics().densityDpi;
        int scale = MainHook.sIslandWidthScale.get();
        android.util.Log.e("OS4THEMER", "deltaPx phys=" + phys + " cur=" + cur + " scale=" + scale);
        if (cur <= 0 || phys <= cur || scale == 100) {
            return 0;
        }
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

    /** 物理密度（ro.sf.lcd_density），与当前密度对比得出需要补多少。 */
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

    /**
     * 比例变化后主动触发一次重算。
     *
     * <p>滑杆改的是 prefs，SuperIsland/SystemUI 不会因此重算岛宽，用户会觉得「拖了没反应」。
     * 这里挂状态刷新的入口：每次状态变化时若比例与上次不同，就反射调一次
     * {@code calculateBigIslandWidth()}，让新比例立刻落到字段上。
     */
    private static void installRefreshHook(final XposedModule module, Class<?> baseCls) {
        try {
            int n = 0;
            for (final java.lang.reflect.Method m : baseCls.getDeclaredMethods()) {
                if (!"updateDarkLightMode".equals(m.getName()) || m.getParameterCount() != 4) {
                    continue;
                }
                m.setAccessible(true);
                module.hook(m)
                        .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("island-refresh")
                        .intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object r = chain.proceed();
                                try {
                                    if (!MainHook.sIslandDpiFix.get()) {
                                        return r;
                                    }
                                    int scale = MainHook.sIslandWidthScale.get();
                                    if (scale == sLastScale) {
                                        return r;
                                    }
                                    sLastScale = scale;
                                        sApplied.clear();
                                    Object self = chain.getThisObject();
                                    if (self != null) {
                                        self.getClass().getMethod("calculateBigIslandWidth").invoke(self);
                                    }
                                } catch (Throwable unused) {
                                    // 该方法不存在时保持原状
                                }
                                return r;
                            }
                        });
                n++;
            }
            if (n > 0) {
                LogUtil.logAlways("[超级岛] 已挂钩状态刷新（滑杆改动即时生效）");
            }
        } catch (Throwable th) {
            LogUtil.logAlways("[超级岛] 刷新挂钩失败: " + th);
        }
    }

    /**
     * 在官方宽度公式的入口处加宽（正确的那一层）。
     *
     * <p>插件算大岛宽度的核心是：
     * <pre>
     * iMax2       = max(min(cutoutWidth + 2 * max(leftArea, rightArea), maxWidth), minWidth)
     * bigIslandX  = (screenWidth - iMax2) / 2
     * 双岛: space = space + cutoutWidth + left + right + smallIslandWidth
     * </pre>
     * 也就是说<b>「孔宽」是总宽公式里的一个加数</b>。把传进去的 cutoutWidth 报大 delta，
     * 岛就会正好变宽 delta，而且左右由插件自己重新居中、单岛与双岛走各自公式都成立 ——
     * 这比自己改 View 宽度字段可靠得多（那些字段会被反复重算覆盖）。
     *
     * <p>注意：这里改的是「计算用的孔宽」，真实挖孔尺寸不受影响，内容也不会被挤压 ——
     * 插件只是按更宽的孔给左右内容区各多分一点空间。
     */
    private static void installParamsHook(final XposedModule module, ClassLoader cl) {
        try {
            Class<?> helper = findClass(cl,
                    "miui.systemui.dynamicisland.window.content.helpers.DynamicIslandContentViewPhoneHelper");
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
                android.util.Log.e("OS4THEMER", "calculateBigIslandWidth not found");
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
                                try {
                                    int delta = deltaPx(null);
                                    if (delta != 0) {
                                        java.lang.reflect.Field f =
                                                params.getClass().getDeclaredField("cutoutWidth");
                                        f.setAccessible(true);
                                        int original = f.getInt(params);
                                        f.setInt(params, original + delta);
                                        android.util.Log.e("OS4THEMER",
                                                "params cutout " + original + " -> " + (original + delta));
                                    }
                                } catch (Throwable th) {
                                    android.util.Log.e("OS4THEMER", "params patch fail: " + th);
                                }
                            }
                            return chain.proceed();
                        }
                    });
            android.util.Log.e("OS4THEMER", "params hook installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "params hook fail: " + th);
        }
    }

    /**
     * 在「计算结果对象」构造时改宽度（最可靠的一层）。
     *
     * <p>{@code IslandContentViewCalculationResult} 是 Kotlin data class，字段全 final、
     * getter 会被内联，改字段或改 getter 都不稳；但构造参数是可以替换的
     * （{@link XposedInterface.Chain#proceed(Object[])}）。插件每次算完都会 new 一个结果对象，
     * 这里把它的「总宽 / 左区 / 右区 / 起点 X」以及双岛那组一起按增量改掉，
     * 单岛与双岛各走自己的公式，最终都落在同一个构造函数上。
     *
     * <p>参数顺序（与字段声明一致）：
     * 总宽, 左区, 右区, X, margin, 总宽(小岛态), 左区(小岛态), 右区(小岛态), X(小岛态)。
     */
    private static void installResultHook(final XposedModule module, ClassLoader cl) {
        try {
            Class<?> res = findClass(cl,
                    "miui.systemui.dynamicisland.model.IslandContentViewCalculationResult");
            if (res == null) {
                android.util.Log.e("OS4THEMER", "result class not found");
                return;
            }
            int n = 0;
            for (java.lang.reflect.Constructor<?> c : res.getDeclaredConstructors()) {
                if (c.getParameterCount() != 9) {
                    continue;
                }
                c.setAccessible(true);
                module.hook(c)
                        .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("island-result")
                        .intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object[] a = chain.getArgs().toArray();
                                if (!MainHook.sIslandDpiFix.get() || a.length != 9) {
                                    return chain.proceed(a);
                                }
                                int delta = deltaPx(null);
                                if (delta == 0) {
                                    return chain.proceed(a);
                                }
                                int half = delta / 2;
                                a[0] = (Integer) a[0] + delta;
                                a[1] = (Integer) a[1] + half;
                                a[2] = (Integer) a[2] + (delta - half);
                                a[3] = (Integer) a[3] - half;
                                a[5] = (Integer) a[5] + delta;
                                a[6] = (Integer) a[6] + half;
                                a[7] = (Integer) a[7] + (delta - half);
                                a[8] = (Integer) a[8] - half;
                                android.util.Log.e("OS4THEMER", "result widened d=" + delta
                                        + " w=" + a[0]);
                                return chain.proceed(a);
                            }
                        });
                n++;
            }
            android.util.Log.e("OS4THEMER", "result hook installed ctor=" + n);
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "result hook fail: " + th);
        }
    }

    /** 把之前加进去的量减回去，让插件重算时看到它自己的基准值。 */
    private static void restore(Object self, String name, int applied) {
        try {
            Method get = self.getClass().getMethod("get" + name);
            Method set = self.getClass().getMethod("set" + name, int.class);
            Object cur = get.invoke(self);
            if (cur instanceof Integer) {
                set.invoke(self, (Integer) cur - applied);
            }
        } catch (Throwable ignored) {
            // 字段不可用时跳过
        }
    }

    /**
     * 岛视图挂到窗口后主动触发一次重算。
     *
     * <p>实测：`calculateBigIslandWidth()` 只在插件认为"尺寸失效"时调用，
     * 稳定态下宽度读的是早先算好的缓存，所以三个 hook（params / result / calc）
     * 都装上了却一次不触发。这里在 {@code onAttachedToWindow} 之后主动调一次，
     * 让计算链路跑起来，增量才有机会落地。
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
                            // 这个方法是从 View 继承来的，全局都会走；只处理真正的岛内容视图
                            if (!visible || !baseCls.isInstance(self) || !MainHook.sIslandDpiFix.get()) {
                                return r;
                            }
                            try {
                                ((View) self).post(new Runnable() {
                                    @Override
                                    public void run() {
                                        try {
                                            java.lang.reflect.Method calc = self.getClass()
                                                    .getMethod("calculateBigIslandWidth");
                                            calc.invoke(self);
                                            android.util.Log.e("OS4THEMER", "attach -> calc invoked");
                                        } catch (Throwable th) {
                                            android.util.Log.e("OS4THEMER", "attach calc fail: " + th);
                                        }
                                    }
                                });
                            } catch (Throwable ignored) {
                                // post 失败就保持原状
                            }
                            return r;
                        }
                    });
            android.util.Log.e("OS4THEMER", "attach hook installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "attach hook fail: " + th);
        }
    }
}
