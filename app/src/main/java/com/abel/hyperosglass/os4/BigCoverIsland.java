package com.abel.hyperosglass.os4;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Outline;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/**
 * 大封面媒体岛（移植自 HyperModifier 1.6.0 的「大封面」媒体预设）。
 *
 * <h2>它改什么</h2>
 * 超级岛展开后的媒体卡片在系统里是一套 ConstraintLayout 布局 + 一份
 * {@code miui_media_session_island_normal.xml} 约束集。本类在约束集 load 之后
 * 用同一份资源 ID 重新写一遍几何：左侧 1:1 大封面（约 72dp）、右侧歌名/歌手/投放，
 * 中段进度，底部五个播放键（30/36/40/36/30dp），卡片高 144dp。
 *
 * <h2>为什么不能只改 XML</h2>
 * 约束集只管几何，封面圆角、内层 {@code album_art_image} 尺寸、文字字号、按钮内边距
 * 都不在约束里。岛内没有普通通知那条 {@code album_normal} 内层加载路径，所以这些
 * 属性在约束 apply 之后由 {@link #applyStyle(View)} 补齐。
 *
 * <h2>边界</h2>
 * 只挂 SystemUI 的媒体岛目标；开关关闭时恢复原始 provider / 内边距 / 字号 / 按钮，
 * 不动其它超级岛卡片（不覆写 {@code expanded_island_height_dp}）。
 */
final class BigCoverIsland {
    /** 超级岛媒体卡片的根布局（SystemUI 内）。 */
    private static final String PLAYER_CLASS =
            "com.android.systemui.statusbar.notification.mediaisland.PlayerIslandConstraintLayout";
    /** 系统资源被约束集加载时使用的 xml id（运行期按名字解析，这里只是兜底）。 */
    private static final int FALLBACK_ISLAND_XML_ID = 0x7f180018;

    private static final Set<String> INSTALLED = ConcurrentHashMap.newKeySet();
    private static final Map<View, int[]> BUTTON_ORIGINALS =
            Collections.synchronizedMap(new WeakHashMap<View, int[]>());
    private static final Map<View, ImageView.ScaleType> BUTTON_SCALES =
            Collections.synchronizedMap(new WeakHashMap<View, ImageView.ScaleType>());
    private static final Map<View, CoverState> COVERS =
            Collections.synchronizedMap(new WeakHashMap<View, CoverState>());
    private static final Map<View, TextState> TEXTS =
            Collections.synchronizedMap(new WeakHashMap<View, TextState>());
    private static final Set<View> ISLAND_ROOTS =
            Collections.newSetFromMap(new WeakHashMap<View, Boolean>());
    private static final Map<View, Integer> ROOT_CAL_HEIGHTS =
            Collections.synchronizedMap(new WeakHashMap<View, Integer>());
    private static final Map<View, Integer> ROOT_LAYOUT_HEIGHTS =
            Collections.synchronizedMap(new WeakHashMap<View, Integer>());
    private static final AtomicBoolean ROOT_SYNC = new AtomicBoolean(false);

    private BigCoverIsland() {
    }


    /** 普通媒体通知（通知中心 / 锁屏）的大封面约束：卡片 132dp、封面 108dp、三键。 */
    private static final String MEDIA_XML = """
        <ConstraintSet xmlns:android="http://schemas.android.com/apk/res/android" xmlns:app="http://schemas.android.com/apk/res-auto">
            <Constraint android:id="@id/media_bg"
                android:visibility="visible"
                android:layout_width="0dp"
                android:layout_height="0dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="parent"
                app:layout_constraintStart_toEndOf="-1"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="parent"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="parent"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1" />
            <Constraint android:id="@id/album_art"
                android:visibility="visible"
                android:layout_width="108dp"
                android:layout_height="108dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="@id/media_bg"
                app:layout_constraintStart_toEndOf="-1"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="@id/media_bg"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="@id/media_bg"
                app:layout_constraintBaseline_toBaselineOf="-1"
                app:layout_constraintVertical_bias="0.5"
                android:layout_marginStart="12dp"
                android:layout_marginTop="12dp"
                android:layout_marginBottom="12dp" />
            <Constraint android:id="@id/media_seamless"
                android:visibility="visible"
                android:layout_width="30dp"
                android:layout_height="30dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="-1"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="@id/media_bg"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="@id/media_bg"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginEnd="12dp"
                android:layout_marginTop="12dp" />
            <Constraint android:id="@id/header_title"
                android:visibility="visible"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/album_art"
                app:layout_constraintEnd_toStartOf="@id/media_seamless"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="@id/media_bg"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginStart="20dp"
                android:layout_marginEnd="10dp"
                android:layout_marginTop="12dp" />
            <Constraint android:id="@id/header_artist"
                android:visibility="visible"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/album_art"
                app:layout_constraintEnd_toStartOf="@id/media_seamless"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="@id/header_title"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginStart="20dp"
                android:layout_marginEnd="10dp"
                android:layout_marginTop="3dp" />
            <Constraint android:id="@id/media_elapsed_time"
                android:visibility="visible"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/album_art"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="@id/media_bg"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginStart="24dp"
                android:layout_marginBottom="22dp" />
            <Constraint android:id="@id/media_total_time"
                android:visibility="visible"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="-1"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="@id/media_bg"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="@id/media_bg"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginEnd="24dp"
                android:layout_marginBottom="22dp" />
            <Constraint android:id="@id/media_progress_bar"
                android:visibility="visible"
                android:layout_width="0dp"
                android:layout_height="38dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/album_art"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="@id/media_bg"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="@id/media_elapsed_time"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginStart="22dp"
                android:layout_marginEnd="22dp"
                android:layout_marginBottom="1dp" />
            <Constraint android:id="@id/action0"
                android:visibility="gone"
                android:layout_width="0dp"
                android:layout_height="0dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/album_art"
                app:layout_constraintEnd_toStartOf="@id/action1"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="@id/header_artist"
                app:layout_constraintBottom_toTopOf="@id/media_elapsed_time"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginTop="2dp"
                android:layout_marginBottom="20dp"
                android:layout_marginStart="14dp"
                app:layout_constraintHorizontal_chainStyle="spread" />
            <Constraint android:id="@id/action1"
                android:visibility="visible"
                android:layout_width="36dp"
                android:layout_height="36dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/album_art"
                app:layout_constraintEnd_toStartOf="@id/action2"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="@id/header_artist"
                app:layout_constraintBottom_toTopOf="@id/media_elapsed_time"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginStart="14dp"
                app:layout_constraintHorizontal_chainStyle="spread"
                android:layout_marginTop="2dp"
                android:layout_marginBottom="20dp" />
            <Constraint android:id="@id/action2"
                android:visibility="visible"
                android:layout_width="36dp"
                android:layout_height="36dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/action1"
                app:layout_constraintEnd_toStartOf="@id/action3"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="@id/header_artist"
                app:layout_constraintBottom_toTopOf="@id/media_elapsed_time"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginTop="2dp"
                android:layout_marginBottom="20dp" />
            <Constraint android:id="@id/action3"
                android:visibility="visible"
                android:layout_width="36dp"
                android:layout_height="36dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/action2"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="@id/media_bg"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="@id/header_artist"
                app:layout_constraintBottom_toTopOf="@id/media_elapsed_time"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginEnd="12dp"
                android:layout_marginTop="2dp"
                android:layout_marginBottom="20dp" />
            <Constraint android:id="@id/action4"
                android:visibility="gone"
                android:layout_width="0dp"
                android:layout_height="0dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="@id/action3"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="@id/media_bg"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="@id/header_artist"
                app:layout_constraintBottom_toTopOf="@id/media_elapsed_time"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1"
                android:layout_marginTop="2dp"
                android:layout_marginBottom="20dp"
                android:layout_marginEnd="12dp" />
            <Constraint android:id="@id/actions"
                android:visibility="gone"
                android:layout_width="0dp"
                android:layout_height="0dp"
                android:layout_margin="0dp"
                app:layout_constraintStart_toStartOf="-1"
                app:layout_constraintStart_toEndOf="-1"
                app:layout_constraintEnd_toStartOf="-1"
                app:layout_constraintEnd_toEndOf="-1"
                app:layout_constraintLeft_toLeftOf="-1"
                app:layout_constraintLeft_toRightOf="-1"
                app:layout_constraintRight_toLeftOf="-1"
                app:layout_constraintRight_toRightOf="-1"
                app:layout_constraintTop_toTopOf="-1"
                app:layout_constraintTop_toBottomOf="-1"
                app:layout_constraintBottom_toTopOf="-1"
                app:layout_constraintBottom_toBottomOf="-1"
                app:layout_constraintBaseline_toBaselineOf="-1" />
            <Constraint android:id="@id/album_art_image"
                android:layout_width="108dp"
                android:layout_height="108dp" />
        </ConstraintSet>
        
        """;

    static void install(XposedModule module, ClassLoader classLoader) {
        if (classLoader == null) {
            return;
        }
        installConstraintSetHooks(module, classLoader);
        installBinderHooks(module, classLoader);
        // 宿主窗口高度不再改写（改 updateExpandedSize 会与插件动画打架）；
        // 岛根自己按 calHeight 量高，这里只把 calHeight / layoutParams 对齐到 144dp。
    }

    /**
     * 插件侧的岛宿主：展开尺寸由 {@code DynamicIslandBaseContentView.updateExpandedSize}
     * 决定，它按事件数据给一个高度；媒体卡被我们改成 144dp 后，必须让宿主也按 144dp 开窗，
     * 否则卡片会被父容器裁掉底排按钮。只对「内容里含 media_bg_view」的数据放行。
     */

    /** 功能开关（设置页「大封面媒体通知（超级岛）」，默认开）。 */
    private static boolean enabled() {
        return MainHook.sBigCoverIsland.get();
    }

    /* ------------------------------------------------------------------ */
    /* 1. 约束集：岛内 load 之后改写几何                                    */
    /* ------------------------------------------------------------------ */

    private static void installConstraintSetHooks(XposedModule module, ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("androidx.constraintlayout.widget.ConstraintSet", false, classLoader);
            Method load = cls.getDeclaredMethod("load", Context.class, int.class);
            if (!INSTALLED.add("cs-load")) {
                return;
            }
            module.hook(load).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("big-cover-island-load").intercept(new XposedInterface.Hooker() {
                        @Override
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            Object result = chain.proceed();
                            try {
                                if (!enabled()) {
                                    return result;
                                }
                                Context context = (Context) chain.getArg(0);
                                int xmlId = (Integer) chain.getArg(1);
                                Object set = chain.getThisObject();
                                if (xmlId == islandXmlId(context)) {
                                    // 超级岛展开的媒体卡：与通知共用「大封面」版式
                                    // （108dp 封面、三键），只是背景 id 换成 media_bg_view。
                                    LogUtil.logStartup("[大封面] 命中岛约束集，改写几何");
                                    int background = MediaConstrain.id(context, "media_bg_view");
                                    // 岛根是 wrap_content，宽度由 media_bg_view 决定；
                                    // 「加长岛身」正是靠系统给它的宽度值生效。
                                    // 所以先把原生宽度记下来，应用完大封面约束再还回去，
                                    // 否则 0dp 撑满父级会让加宽失效。
                                    int stockWidth = MediaConstrain.getInt(set, background, "mWidth", 0);
                                    String xml = MEDIA_XML.replace("@id/media_bg\"", "@id/media_bg_view\"");
                                    MediaConstrain.apply(context, set, xml);
                                    MediaConstrain.setHeight(set, background,
                                            MediaConstrain.dp(context,
                                                    Constants.BIG_COVER_ISLAND_HEIGHT_DP));
                                    if (stockWidth != 0) {
                                        MediaConstrain.setInt(MediaConstrain.layout(set, background),
                                                "mWidth", stockWidth);
                                    }
                                } else if (xmlId == mediaXmlId(context)) {
                                    // 普通媒体通知（通知中心 / 锁屏）与内层封面约束：132dp、108dp 封面。
                                    LogUtil.logStartup("[大封面] 命中媒体通知约束集，改写几何");
                                    MediaConstrain.apply(context, set, MEDIA_XML);
                                    MediaConstrain.setHeight(set,
                                            MediaConstrain.id(context, "media_bg"),
                                            MediaConstrain.dp(context,
                                                    Constants.BIG_COVER_MEDIA_HEIGHT_DP));
                                }
                            } catch (Throwable th) {
                                LogUtil.logStartup("[大封面] 约束集改写失败: " + th);
                            }
                            return result;
                        }
                    });
            LogUtil.logStartup("[大封面] 已挂钩 ConstraintSet.load");
        } catch (Throwable th) {
            INSTALLED.remove("cs-load");
            LogUtil.logStartup("[大封面] ConstraintSet 挂钩失败: " + th);
        }
        try {
            Class<?> cls = Class.forName("androidx.constraintlayout.widget.ConstraintSet", false, classLoader);
            for (Method method : cls.getDeclaredMethods()) {
                // applyTo 的参数在 2.x 里可能是 View 也可能是 ConstraintLayout，
                // 只按「单参数」认，回调里再做 instanceof 判断。
                if (!"applyTo".equals(method.getName()) || method.getParameterCount() != 1) {
                    continue;
                }
                if (!INSTALLED.add("cs-apply")) {
                    return;
                }
                module.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("big-cover-island-apply").intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object result = chain.proceed();
                                try {
                                    Object target = chain.getArg(0);
                                    if (target instanceof View) {
                                        View root = (View) target;
                                        if (isMediaRoot(root)) {
                                            if (enabled()) {
                                                applyStyle(root);
                                            } else {
                                                restoreStyle(root);
                                            }
                                        }
                                    }
                                } catch (Throwable th) {
                                    LogUtil.log("[大封面] 应用样式失败: " + th);
                                }
                                return result;
                            }
                        });
                LogUtil.logStartup("[大封面] 已挂钩 ConstraintSet.applyTo");
                break;
            }
        } catch (Throwable th) {
            INSTALLED.remove("cs-apply");
            LogUtil.logStartup("[大封面] applyTo 挂钩失败: " + th);
        }
    }

    /** 普通媒体卡（含内层封面）的约束集资源名：两个都按普通大封面处理。 */
    private static int mediaXmlId(Context context) {
        try {
            int id = context.getResources()
                    .getIdentifier(Constants.XML_MEDIA_NORMAL, "xml", context.getPackageName());
            if (id == 0) {
                id = context.getResources()
                        .getIdentifier(Constants.XML_MEDIA_ALBUM_NORMAL, "xml", context.getPackageName());
            }
            return id;
        } catch (Throwable th) {
            return 0;
        }
    }

    private static int islandXmlId(Context context) {
        try {
            int id = context.getResources()
                    .getIdentifier(Constants.XML_MEDIA_ISLAND_NORMAL, "xml", context.getPackageName());
            return id != 0 ? id : FALLBACK_ISLAND_XML_ID;
        } catch (Throwable th) {
            return FALLBACK_ISLAND_XML_ID;
        }
    }

    /* ------------------------------------------------------------------ */
    /* 2. 岛根高度：calHeight 与 layoutParams 都对齐到 144dp                */
    /* ------------------------------------------------------------------ */

    private static void installPlayerHooks(XposedModule module, ClassLoader classLoader) {
        Class<?> cls;
        try {
            cls = Class.forName(PLAYER_CLASS, false, classLoader);
        } catch (Throwable th) {
            LogUtil.log("[大封面] 未找到 PlayerIslandConstraintLayout（跳过高度同步）");
            return;
        }
        try {
            Method calSize = cls.getDeclaredMethod("calSizeByDensity");
            if (INSTALLED.add("player-calsize")) {
                module.hook(calSize).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("big-cover-island-calsize").intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object result = chain.proceed();
                                syncRootHeight(chain.getThisObject());
                                return result;
                            }
                        });
                LogUtil.logStartup("[大封面] 已挂钩 calSizeByDensity");
            }
        } catch (Throwable th) {
            INSTALLED.remove("player-calsize");
            LogUtil.log("[大封面] calSizeByDensity 挂钩失败: " + th);
        }
        try {
            Method measure = cls.getDeclaredMethod("onMeasure", int.class, int.class);
            if (INSTALLED.add("player-measure")) {
                module.hook(measure).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("big-cover-island-measure").intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                syncRootHeight(chain.getThisObject());
                                return chain.proceed();
                            }
                        });
                LogUtil.logStartup("[大封面] 已挂钩 onMeasure");
            }
        } catch (Throwable th) {
            INSTALLED.remove("player-measure");
            LogUtil.log("[大封面] onMeasure 挂钩失败: " + th);
        }
    }

    private static void syncRootHeight(Object island) {
        if (!(island instanceof View)) {
            return;
        }
        View view = (View) island;
        int height = MediaConstrain.dp(view.getContext(), Constants.BIG_COVER_ISLAND_HEIGHT_DP);
        if (!enabled()) {
            restoreRootHeight(view);
            return;
        }
        ISLAND_ROOTS.add(view);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (!ROOT_CAL_HEIGHTS.containsKey(view)) {
            ROOT_CAL_HEIGHTS.put(view, readIntField(view, "calHeight", height));
        }
        setIntField(view, "calHeight", height);
        if (params != null) {
            if (!ROOT_LAYOUT_HEIGHTS.containsKey(view)) {
                ROOT_LAYOUT_HEIGHTS.put(view, params.height);
            }
            if (params.height != height) {
                params.height = height;
                view.setLayoutParams(params);
            }
        }
    }

    private static void restoreRootHeight(View view) {
        Integer cal = ROOT_CAL_HEIGHTS.remove(view);
        if (cal != null) {
            setIntField(view, "calHeight", cal.intValue());
        }
        Integer layout = ROOT_LAYOUT_HEIGHTS.remove(view);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && layout != null && params.height != layout.intValue()) {
            params.height = layout.intValue();
            view.setLayoutParams(params);
        }
    }

    private static int readIntField(View view, String name, int fallback) {
        try {
            Field field = findField(view.getClass(), name);
            if (field != null) {
                field.setAccessible(true);
                return field.getInt(view);
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static void setIntField(View view, String name, int value) {
        try {
            Field field = findField(view.getClass(), name);
            if (field != null) {
                field.setAccessible(true);
                field.setInt(view, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    /* ------------------------------------------------------------------ */
    /* 3. 绑定时机：holder 里那份 player 也补一遍样式                       */
    /* ------------------------------------------------------------------ */

    private static void installBinderHooks(XposedModule module, ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName(Constants.MEDIA_ISLAND_BINDER_CLASS, false, classLoader);
            for (final Method method : cls.getDeclaredMethods()) {
                // 系统在绑定元数据/投放状态时会重设 TextView 的 TextAppearance，这里补一遍排版。
                if ("bindMediaData".equals(method.getName()) || "setSeamless".equals(method.getName())) {
                    if (!INSTALLED.add("binder-restyle-" + method.getName())) {
                        continue;
                    }
                    try {
                        module.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                                .setId("big-cover-island-restyle-" + method.getName())
                                .intercept(new XposedInterface.Hooker() {
                                    @Override
                                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                        Object result = chain.proceed();
                                        try {
                                            restyleRoots();
                                        } catch (Throwable ignored) {
                                        }
                                        return result;
                                    }
                                });
                    } catch (Throwable ignored) {
                        INSTALLED.remove("binder-restyle-" + method.getName());
                    }
                    continue;
                }
                if (!Constants.MEDIA_ISLAND_ATTACH_METHOD.equals(method.getName())
                        || method.getParameterCount() != 2) {
                    continue;
                }
                if (!INSTALLED.add("binder-attach")) {
                    return;
                }
                module.hook(method).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .setId("big-cover-island-attach").intercept(new XposedInterface.Hooker() {
                            @Override
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object result = chain.proceed();
                                try {
                                    if (enabled()) {
                                        styleHolder(chain.getArg(0));
                                        styleHolder(chain.getArg(1));
                                    }
                                } catch (Throwable th) {
                                    LogUtil.log("[大封面] attach 样式失败: " + th);
                                }
                                return result;
                            }
                        });
                LogUtil.logStartup("[大封面] 已挂钩 mediaisland attach");
                return;
            }
        } catch (Throwable th) {
            INSTALLED.remove("binder-attach");
            LogUtil.log("[大封面] attach 挂钩失败: " + th);
        }
    }

    private static void styleHolder(Object holder) {
        if (holder == null) {
            return;
        }
        try {
            Field field = findField(holder.getClass(), "player");
            if (field == null) {
                return;
            }
            field.setAccessible(true);
            Object player = field.get(holder);
            if (player instanceof View) {
                syncRootHeight(player);
                applyStyle((View) player);
            }
        } catch (Throwable ignored) {
        }
    }

    /* ------------------------------------------------------------------ */
    /* 4. 视图属性：圆角、内层封面、字号、按钮                              */
    /* ------------------------------------------------------------------ */

    /** 岛用 media_bg_view，普通媒体卡用 media_bg；两者都算「媒体卡」。 */
    private static boolean isMediaRoot(View root) {
        if (root == null) {
            return false;
        }
        Context context = root.getContext();
        int island = MediaConstrain.id(context, "media_bg_view");
        int normal = MediaConstrain.id(context, "media_bg");
        return (island != 0 && root.findViewById(island) != null)
                || (normal != 0 && root.findViewById(normal) != null
                    && root.findViewById(MediaConstrain.id(context, "album_art")) != null);
    }

    private static boolean isIslandRoot(View root) {
        Context context = root.getContext();
        int background = MediaConstrain.id(context, "media_bg_view");
        return background != 0 && root.findViewById(background) != null;
    }

    private static void applyStyle(View root) {
        if (!isMediaRoot(root)) {
            return;
        }
        boolean island = isIslandRoot(root);
        ISLAND_ROOTS.add(root);
        Context context = root.getContext();
        Resources resources = root.getResources();
        float density = resources.getDisplayMetrics().density;
        float fontDensity = resources.getDisplayMetrics().scaledDensity;

        View cover = root.findViewById(MediaConstrain.id(context, "album_art"));
        View image = root.findViewById(MediaConstrain.id(context, "album_art_image"));
        if (cover != null) {
            int size = cover.getLayoutParams() != null && cover.getLayoutParams().width > 0
                    ? cover.getLayoutParams().width
                    : MediaConstrain.dp(context, island ? 72 : 108);
            float outerRadius = notificationRadius(context);
            float inset = 12 * density;
            float radius = Math.max(0f, Math.min(size / 2f, outerRadius - inset));
            round(cover, radius, 0);
            round(image, radius, size);
        }
        styleText(root.findViewById(MediaConstrain.id(context, "header_title")), 17 * fontDensity);
        styleText(root.findViewById(MediaConstrain.id(context, "header_artist")), 11 * fontDensity);
        styleText(root.findViewById(MediaConstrain.id(context, "media_elapsed_time")), 10 * fontDensity);
        styleText(root.findViewById(MediaConstrain.id(context, "media_total_time")), 10 * fontDensity);
        styleButtons(root, context);
        final View probeCover = root.findViewById(MediaConstrain.id(context, "album_art"));
        final View probeImage = root.findViewById(MediaConstrain.id(context, "album_art_image"));
        final View probeTitle = root.findViewById(MediaConstrain.id(context, "header_title"));
        final boolean isIsland = island;
        if (!CENTER_TRACKED.contains(root)) {
            CENTER_TRACKED.add(root);
            root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    centerCover(v);
                }
            });
        }
        root.post(new Runnable() {
            @Override
            public void run() {
                centerCover(root);
                if (!LogUtil.isEnabled()) {
                    return;
                }
                LogUtil.logStartup("[大封面] 布局实测（" + (isIsland ? "岛" : "通知") + "）"
                        + " 卡=" + root.getWidth() + "x" + root.getHeight()
                        + " 封面=" + (probeCover == null ? "null"
                        : probeCover.getWidth() + "x" + probeCover.getHeight()
                          + "@top=" + probeCover.getTop() + ",bottom=" + probeCover.getBottom()
                          + ",ty=" + probeCover.getTranslationY())
                        + " 内图=" + (probeImage == null ? "null"
                        : probeImage.getWidth() + "x" + probeImage.getHeight())
                        + " 标题字号=" + (probeTitle instanceof TextView
                        ? ((TextView) probeTitle).getTextSize() : -1f));
            }
        });
    }

    private static float notificationRadius(Context context) {
        int id = context.getResources().getIdentifier(
                "notification_item_bg_radius", "dimen", context.getPackageName());
        if (id != 0) {
            try {
                return context.getResources().getDimensionPixelSize(id);
            } catch (Throwable ignored) {
            }
        }
        return 28f * context.getResources().getDisplayMetrics().density;
    }

    private static void styleButtons(View root, Context context) {
        String[] names = {"action0", "action1", "action2", "action3", "action4"};
        for (String name : names) {
            int id = MediaConstrain.id(context, name);
            View button = id == 0 ? null : root.findViewById(id);
            if (!(button instanceof ImageView)) {
                continue;
            }
            ImageView image = (ImageView) button;
            if (!BUTTON_ORIGINALS.containsKey(button)) {
                BUTTON_ORIGINALS.put(button, new int[]{button.getPaddingLeft(),
                        button.getPaddingTop(), button.getPaddingRight(), button.getPaddingBottom()});
                BUTTON_SCALES.put(button, image.getScaleType());
            }
            if (button.getPaddingLeft() != 0 || button.getPaddingTop() != 0
                    || button.getPaddingRight() != 0 || button.getPaddingBottom() != 0) {
                button.setPadding(0, 0, 0, 0);
            }
            if (image.getScaleType() != ImageView.ScaleType.FIT_CENTER) {
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            }
        }
    }

    /** 已挂过布局监听、需要做垂直居中的根（弱引用）。 */
    private static final Set<View> CENTER_TRACKED =
            Collections.newSetFromMap(new WeakHashMap<View, Boolean>());

    /**
     * 按实测高度把封面放到卡片正中。
     *
     * <p>约束里的 {@code verticalBias=0.5} 在岛上会受宿主顶部内缩影响偏下几像素，
     * 这里直接算「目标 top − 实际 top」写成 translationY；同一份根只挂一个布局监听，
     * 展开/收起/换歌都会重算，且不会累加。
     */
    private static void centerCover(View root) {
        if (root == null) {
            return;
        }
        Context context = root.getContext();
        View cover = root.findViewById(MediaConstrain.id(context, "album_art"));
        if (cover == null || root.getHeight() <= 0 || cover.getHeight() <= 0) {
            return;
        }
        int desired = (root.getHeight() - cover.getHeight()) / 2;
        int dy = desired - cover.getTop();
        float target = Math.abs(dy) <= root.getHeight() / 3 ? dy : 0f;
        if (Math.abs(cover.getTranslationY() - target) >= 1f) {
            cover.setTranslationY(target);
        }
    }

    private static void restoreStyle(View root) {
        Context context = root.getContext();
        View cover = root.findViewById(MediaConstrain.id(context, "album_art"));
        if (cover != null && cover.getTranslationY() != 0f) {
            cover.setTranslationY(0f);
        }
        restoreCover(root.findViewById(MediaConstrain.id(context, "album_art")));
        restoreCover(root.findViewById(MediaConstrain.id(context, "album_art_image")));
        restoreText(root.findViewById(MediaConstrain.id(context, "header_title")));
        restoreText(root.findViewById(MediaConstrain.id(context, "header_artist")));
        restoreText(root.findViewById(MediaConstrain.id(context, "media_elapsed_time")));
        restoreText(root.findViewById(MediaConstrain.id(context, "media_total_time")));
        for (String name : new String[]{"action0", "action1", "action2", "action3", "action4"}) {
            int id = MediaConstrain.id(context, name);
            View button = id == 0 ? null : root.findViewById(id);
            if (button == null) {
                continue;
            }
            int[] original = BUTTON_ORIGINALS.remove(button);
            if (original != null) {
                button.setPadding(original[0], original[1], original[2], original[3]);
            }
            if (button instanceof ImageView) {
                ImageView.ScaleType scale = BUTTON_SCALES.remove(button);
                ((ImageView) button).setScaleType(scale != null
                        ? scale : ImageView.ScaleType.CENTER_INSIDE);
            }
        }
        restoreRootHeight(root);
    }

    private static void round(View view, float radius, int imageSize) {
        if (view == null) {
            return;
        }
        CoverState state = COVERS.get(view);
        if (state == null || view.getOutlineProvider() != state.outline) {
            state = new CoverState(view);
            COVERS.put(view, state);
            view.setOutlineProvider(state.outline);
        }
        if (state.outline.radius != radius) {
            state.outline.radius = radius;
            view.invalidateOutline();
        }
        if (!view.getClipToOutline()) {
            view.setClipToOutline(true);
        }
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (imageSize > 0 && params != null) {
            state.outline.lastSize = imageSize;
            if (params.width != imageSize || params.height != imageSize) {
                params.width = imageSize;
                params.height = imageSize;
                view.setLayoutParams(params);
            }
        }
    }

    private static void restoreCover(View view) {
        if (view == null) {
            return;
        }
        CoverState state = COVERS.remove(view);
        if (state == null || view.getOutlineProvider() != state.outline) {
            return;
        }
        view.setOutlineProvider(state.outline.provider);
        view.setClipToOutline(state.outline.clipped);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && state.outline.lastSize > 0
                && params.width == state.outline.lastSize && params.height == state.outline.lastSize) {
            params.width = state.outline.width;
            params.height = state.outline.height;
            view.setLayoutParams(params);
        }
    }

    private static void styleText(View view, float textSize) {
        if (!(view instanceof TextView)) {
            return;
        }
        TextView text = (TextView) view;
        if (!TEXTS.containsKey(view)) {
            TEXTS.put(view, new TextState(text));
        }
        if (view.getPaddingTop() != 0 || view.getPaddingBottom() != 0) {
            view.setPadding(view.getPaddingLeft(), 0, view.getPaddingRight(), 0);
        }
        if (view.getMinimumHeight() != 0) {
            view.setMinimumHeight(0);
        }
        if (Math.abs(text.getTextSize() - textSize) > 0.1f) {
            text.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize);
        }
        if (text.getIncludeFontPadding()) {
            text.setIncludeFontPadding(false);
        }
        if (text.getMaxLines() != 1) {
            text.setMaxLines(1);
        }
        if (text.getEllipsize() != TextUtils.TruncateAt.END) {
            text.setEllipsize(TextUtils.TruncateAt.END);
        }
        if (text.getLineSpacingExtra() != 0 || text.getLineSpacingMultiplier() != 1) {
            text.setLineSpacing(0, 1);
        }
        int gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        if (text.getGravity() != gravity) {
            text.setGravity(gravity);
        }
    }

    private static void restoreText(View view) {
        if (view == null) {
            return;
        }
        TextState state = TEXTS.remove(view);
        if (state == null) {
            return;
        }
        view.setPadding(state.left, state.top, state.right, state.bottom);
        view.setMinimumHeight(state.minHeight);
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            text.setTextSize(TypedValue.COMPLEX_UNIT_PX, state.textSize);
            text.setIncludeFontPadding(state.fontPadding);
            text.setMaxLines(state.maxLines);
            text.setEllipsize(state.ellipsize);
            text.setLineSpacing(state.spacing, state.multiplier);
            text.setGravity(state.gravity);
        }
    }

    /** 元数据/投放状态变化后补一遍排版（系统会重设 TextAppearance）。 */
    private static void restyleRoots() {
        if (!enabled()) {
            return;
        }
        for (View root : new java.util.ArrayList<View>(ISLAND_ROOTS)) {
            if (root != null) {
                applyStyle(root);
            }
        }
    }

    /** 开关变化：已显示的岛立即按新状态刷新（关闭时恢复原值）。 */
    static void onPrefsChanged() {
        boolean on = enabled();
        for (View root : new java.util.ArrayList<View>(ISLAND_ROOTS)) {
            if (root == null) {
                continue;
            }
            if (on) {
                syncRootHeight(root);
                applyStyle(root);
            } else {
                restoreStyle(root);
            }
            root.requestLayout();
        }
    }

    /* ------------------------------------------------------------------ */

    private static final class CoverState {
        final CoverOutline outline;

        CoverState(View view) {
            outline = new CoverOutline(view);
        }
    }

    private static final class CoverOutline extends ViewOutlineProvider {
        final ViewOutlineProvider provider;
        final boolean clipped;
        final int width;
        final int height;
        float radius = -1f;
        int lastSize;

        CoverOutline(View view) {
            provider = view.getOutlineProvider();
            clipped = view.getClipToOutline();
            ViewGroup.LayoutParams params = view.getLayoutParams();
            width = params == null ? 0 : params.width;
            height = params == null ? 0 : params.height;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                    Math.min(radius, Math.min(view.getWidth(), view.getHeight()) / 2f));
        }
    }

    private static final class TextState {
        final int left;
        final int top;
        final int right;
        final int bottom;
        final int minHeight;
        final int maxLines;
        final int gravity;
        final float textSize;
        final float spacing;
        final float multiplier;
        final boolean fontPadding;
        final TextUtils.TruncateAt ellipsize;

        TextState(TextView view) {
            left = view.getPaddingLeft();
            top = view.getPaddingTop();
            right = view.getPaddingRight();
            bottom = view.getPaddingBottom();
            minHeight = view.getMinimumHeight();
            maxLines = view.getMaxLines();
            gravity = view.getGravity();
            textSize = view.getTextSize();
            spacing = view.getLineSpacingExtra();
            multiplier = view.getLineSpacingMultiplier();
            fontPadding = view.getIncludeFontPadding();
            ellipsize = view.getEllipsize();
        }
    }
}
