package com.abel.hyperosglass.os4;

import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 超级岛「只加长、不加高」的 DPI 适配（v3.11.x）。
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
 * <h2>刻意保持「极简 + 零后台」（v3.11.x）</h2>
 * 这个类只做一件事：在官方计算入口改一个 int 参数。它<b>没有</b>：
 * <ul>
 *   <li>线程、Handler、定时器、AlarmManager、WakeLock —— 不会唤醒设备；</li>
 *   <li>缓存实例、监听布局、主动触发重算 —— 不留任何跨帧状态；</li>
 *   <li>额外的 {@code setVisibility} / {@code onMeasure} 全局 hook —— 不进每帧热路径。</li>
 * </ul>
 * 改完岛宽比例后需要<b>重启系统界面</b>（模块设置页右上角）才能看到新宽度，
 * 与模块其它功能一致；不做「拖一下立刻变」的代价是零后台开销。
 *
 * <h2>增量公式</h2>
 * {@code delta = 54 × 7.5 × (比例% − 100) / 100 × (物理密度 / 当前密度 − 1)}
 * <ul>
 *   <li>以「外屏孔宽 54px」为基准 → 内外屏、不同 DPI 下视觉补偿量一致；</li>
 *   <li>116%（默认）在外屏 350dpi 下约 +17px；200% 约 +104px（实机验收过的档位）；</li>
 *   <li>比例 &lt; 100 时增量为负 —— 岛会缩短；密度未被调低时增量为 0（滑杆此时中性）。</li>
 * </ul>
 */
final class IslandDpiAdapt {

    private static final String BASE_CLASS =
            "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView";
    private static final String HELPER_CLASS =
            "miui.systemui.dynamicisland.window.content.helpers.DynamicIslandContentViewPhoneHelper";

    /** 挖孔宽度基准（外屏前置孔 54px）。 */
    private static final float CUTOUT_PX = 54f;

    /** 加长系数，见类注释里的实测对照。 */
    private static final float FACTOR = 7.5f;

    private static volatile int sPhysDpi = -1;
    private static volatile Class<?> sHookedClass = null;
    private static volatile boolean sWatching = false;

    /**
     * 安装中标记。
     *
     * <p>{@link #install} 里要 {@code Class.forName(...)} 找类，而 forName 内部会再走
     * {@code ClassLoader.loadClass} —— 也就是我们自己的 hook。没有这个标记时，
     * 第一次加载超级岛类会在 install ↔ loadClass 之间递归下去（StackOverflowError
     * 虽然被 PROTECTIVE 吞掉，但白烧 CPU，也不稳）。
     */
    private static volatile boolean sInstalling = false;

    private IslandDpiAdapt() {
    }

    /**
     * 监听插件类的真实加载时机（最可靠的入口）。
     *
     * <p>插件类由 MIUI 自己的 loader 加载，传给注入回调的 loader 不一定能解析到它；
     * 这里挂 {@code ClassLoader.loadClass(String)}，等有人真要加载超级岛类时，
     * 再拿那个 Class 的 loader 去安装 hook —— 一定是同一个 Class 对象。
     *
     * <p>只在类加载路径上做一次字符串前缀判断，命中后立即安装，之后不再参与。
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
            android.util.Log.i("OS4THEMER", "classload watcher installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "classload watcher fail: " + th);
        }
    }

    /** 插件 ClassLoader 就绪后调用（内部按 Class 去重，只装一个 hook）。 */
    static void install(final XposedModule module, ClassLoader cl) {
        if (cl == null || sInstalling) {
            return;
        }
        sInstalling = true;
        try {
            Class<?> base = findClass(cl, BASE_CLASS);
            if (base == null) {
                return;
            }
            if (sHookedClass == base) {
                return;
            }
            sHookedClass = base;
            installParamsHook(module, cl);
        } catch (Throwable th) {
            LogUtil.logAlways("[超级岛] 安装失败: " + th);
        } finally {
            sInstalling = false;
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
     * 宽度变化与居中都由插件自己的公式完成 —— 这里不做任何后续补偿。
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
                            // 只读一个原子量 + 一次整数运算；未开启或比例为 100 时立刻返回。
                            if (MainHook.sIslandDpiFix.get()) {
                                patchCutout(params);
                            }
                            return chain.proceed();
                        }
                    });
            android.util.Log.i("OS4THEMER", "params hook installed");
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "params hook fail: " + th);
        }
    }

    /** {@code cutoutWidth} 字段的反射句柄；类不变就一直复用（每帧反射很贵）。 */
    private static volatile Field sCutoutField;
    private static volatile Class<?> sCutoutOwner;

    private static Field cutoutField(Class<?> c) throws NoSuchFieldException {
        Field f = sCutoutField;
        if (f != null && sCutoutOwner == c) {
            return f;
        }
        f = c.getDeclaredField("cutoutWidth");
        f.setAccessible(true);
        sCutoutOwner = c;
        sCutoutField = f;
        return f;
    }

    /** 把 delta 加到参数对象的 cutoutWidth 上（失败只影响本次加宽，不改其它行为）。 */
    private static void patchCutout(Object params) {
        if (params == null) {
            return;
        }
        try {
            int delta = deltaPx();
            if (delta == 0) {
                return;
            }
            Field f = cutoutField(params.getClass());
            int original = f.getInt(params);
            // 缩到 0 或负数会让插件算出荒唐的尺寸，保一个最小孔宽。
            int patched = Math.max(1, original + delta);
            f.setInt(params, patched);
            if (android.util.Log.isLoggable("OS4THEMER", android.util.Log.INFO)) {
                android.util.Log.i("OS4THEMER", "params cutout " + original + " -> " + patched
                        + " scale=" + MainHook.sIslandWidthScale.get());
            }
        } catch (Throwable th) {
            android.util.Log.e("OS4THEMER", "params patch fail: " + th);
        }
    }

    /** 要补的像素：按当前比例现算，不做缓存（比例只会随设置页 + 重启变化）。 */
    private static int deltaPx() {
        int scale = MainHook.sIslandWidthScale.get();
        if (scale == 100) {
            return 0;
        }
        int phys = physDpi();
        if (phys <= 0) {
            return 0;
        }
        // 密度 override 反映在 Resources.getSystem() 上，物理密度取自 ro.sf.lcd_density。
        int cur = android.content.res.Resources.getSystem().getDisplayMetrics().densityDpi;
        if (cur <= 0) {
            return 0;
        }
        // 增量与「物理密度 / 当前密度 − 1」成正比：岛被挤压的根因就是密度被调低，
        // 补偿量自然跟着密度差走。密度没被调低时增量为 0，滑杆此时是中性。
        return Math.round(CUTOUT_PX * FACTOR * ((scale - 100) / 100f) * ((float) phys / cur - 1f));
    }

    /** 物理密度（ro.sf.lcd_density）：与当前密度对比得出需要补多少。进程内只取一次。 */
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
                value = android.content.res.Resources.getSystem().getDisplayMetrics().densityDpi;
            } catch (Throwable ignored) {
                value = 0;
            }
        }
        sPhysDpi = value;
        return value;
    }
}
