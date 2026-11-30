package com.abel.hyperosglass.os4;

import android.content.Context;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

/* JADX INFO: loaded from: classes.dex */
public final class NotifHeaderAlign {
    private static final String HEADER_ID = "normal_notification_header_view";
    private static final String SCROLLER_ID = "notification_stack_scroller";
    private static final String TAG = "HyperOSGlass";
    private static volatile WeakReference<View> sHeader = new WeakReference<>(null);
    private static volatile WeakReference<View> sScroller = new WeakReference<>(null);
    private static volatile WeakReference<View> sHeaderWatched = new WeakReference<>(null);
    private static volatile WeakReference<View> sScrollerWatched = new WeakReference<>(null);
    private static volatile int sStoredW = -1;
    private static volatile int sStoredWL = -1;
    private static volatile int sStoredInset = -1;
    private static volatile boolean sGeomLoaded = false;

    private NotifHeaderAlign() {
    }

    public static void install(XposedModule xposedModule, ClassLoader classLoader) {
        try {
            Method declaredMethod = View.class.getDeclaredMethod("onAttachedToWindow", new Class[0]);
            declaredMethod.setAccessible(true);
            xposedModule.hook(declaredMethod).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).setId("notif-header-align-attach").intercept(new XposedInterface.Hooker() { // from class: com.abel.hyperosglass.os4.NotifHeaderAlign.1
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    try {
                        Object thisObject = chain.getThisObject();
                        if (thisObject instanceof View) {
                            NotifHeaderAlign.remember((View) thisObject);
                        }
                    } catch (Throwable unused) {
                    }
                    return objProceed;
                }
            });
            Log.i(TAG, "[顶部对齐] 已挂钩 View.onAttachedToWindow");
        } catch (Throwable th) {
            Log.w(TAG, "[顶部对齐] attach 挂钩失败: " + String.valueOf(th));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void remember(View view) {
        int id = view.getId();
        if (id == 0) {
            return;
        }
        try {
            String resourceEntryName = view.getResources().getResourceEntryName(id);
            if ("normal_notification_header_view".equals(resourceEntryName)) {
                sHeader = new WeakReference<>(view);
                watchHeader(view);
            } else if (SCROLLER_ID.equals(resourceEntryName)) {
                sScroller = new WeakReference<>(view);
                watchScroller(view);
            }
        } catch (Throwable unused) {
        }
    }

    private static void watchHeader(final View view) {
        if (sHeaderWatched.get() == view) {
            return;
        }
        sHeaderWatched = new WeakReference<>(view);
        view.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: com.abel.hyperosglass.os4.NotifHeaderAlign.2
            @Override // android.view.View.OnLayoutChangeListener
            public void onLayoutChange(View view2, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
                NotifHeaderAlign.alignWidth(view);
            }
        });
        view.post(new Runnable() { // from class: com.abel.hyperosglass.os4.NotifHeaderAlign.3
            @Override // java.lang.Runnable
            public void run() {
                NotifHeaderAlign.alignWidth(view);
            }
        });
    }

    private static void watchScroller(View view) {
        if (sScrollerWatched.get() == view) {
            return;
        }
        sScrollerWatched = new WeakReference<>(view);
        view.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { // from class: com.abel.hyperosglass.os4.NotifHeaderAlign.4
            @Override // android.view.View.OnLayoutChangeListener
            public void onLayoutChange(View view2, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
                View view3;
                if (i3 - i == i7 - i5 || (view3 = (View) NotifHeaderAlign.sHeader.get()) == null) {
                    return;
                }
                NotifHeaderAlign.alignWidth(view3);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void alignWidth(View view) {
        int i;
        if (MainHook.sNotifWidthEnable.get()) {
            loadGeom(view.getContext());
            View view2 = sScroller.get();
            int width = view2 == null ? 0 : view2.getWidth();
            DisplayMetrics displayMetrics = view.getResources().getDisplayMetrics();
            boolean z = displayMetrics.widthPixels > displayMetrics.heightPixels;
            if (width > 0) {
                i = width;
            } else {
                i = z ? sStoredWL : sStoredW;
            }
            if (i <= 0) {
                return;
            }
            ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
            if (layoutParams != null && layoutParams.width != i) {
                layoutParams.width = i;
                view.setLayoutParams(layoutParams);
                Log.i(TAG, "[顶部对齐] 容器宽度对齐到 " + i + "px（" + (z ? "横屏" : "竖屏") + (width > 0 ? "，实测" : "，沿用上次写入值") + "）");
            }
            if (width > 0) {
                persistGeom(view.getContext(), z, width, view.getPaddingLeft());
            }
        }
    }

    private static void loadGeom(Context context) {
        if (sGeomLoaded) {
            return;
        }
        sGeomLoaded = true;
        String geom = CfgChannel.readGeom(context);
        if (geom == null) {
            return;
        }
        try {
            for (String str : geom.split(";")) {
                int iIndexOf = str.indexOf(61);
                if (iIndexOf > 0) {
                    String strSubstring = str.substring(0, iIndexOf);
                    int i = Integer.parseInt(str.substring(iIndexOf + 1));
                    if ("w".equals(strSubstring)) {
                        sStoredW = i;
                    } else if ("wl".equals(strSubstring)) {
                        sStoredWL = i;
                    } else if ("inset".equals(strSubstring)) {
                        sStoredInset = i;
                    }
                }
            }
        } catch (Throwable unused) {
        }
    }

    private static void persistGeom(Context context, boolean z, int i, int i2) {
        if ((z ? sStoredWL : sStoredW) == i && i2 == sStoredInset) {
            return;
        }
        if (z) {
            sStoredWL = i;
        } else {
            sStoredW = i;
        }
        sStoredInset = i2;
        if (CfgChannel.writeGeom(context, "w=" + sStoredW + ";wl=" + sStoredWL + ";inset=" + sStoredInset + ";")) {
            return;
        }
        Log.w(TAG, "[顶部对齐] 几何写入失败（无 WRITE_SETTINGS？）");
    }

    public static void refresh() {
        final View view = sHeader.get();
        final View view2 = sScroller.get();
        if (view == null) {
            return;
        }
        view.post(new Runnable() { // from class: com.abel.hyperosglass.os4.NotifHeaderAlign.5
            @Override // java.lang.Runnable
            public void run() {
                View view3 = view2;
                if (view3 != null) {
                    view3.requestLayout();
                }
                view.requestLayout();
            }
        });
    }
}
