package com.abel.hyperosglass.os4;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/* JADX INFO: loaded from: classes.dex */
public class SettingsActivity extends Activity {
    private static final int MENU_RESTART_SYSUI = 1;

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        StatusProvider.noteForeground(true);
    }

    @Override // android.app.Activity
    protected void onPause() {
        StatusProvider.noteForeground(false);
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        // ★ v3.41.2 修复「第一次打开闪退」：必须**第一时间**告诉 StatusProvider
        //   「Activity 已经起来了」，否则它在冷启动 5 秒后会把整个进程杀掉。
        //   放在 super.onCreate 之后、其余初始化之前 —— 这里是进程已经安全的第一个时机。
        try {
            StatusProvider.noteActivityStarted();
        } catch (Throwable unused) {
        }
        // v3.9.8：把既有配置同步一份到 Settings.System（首次升级后由这里补齐）
        mirrorCfg();
        try {
            getWindow().setNavigationBarColor(Color.parseColor("#F5F6F8"));
            getWindow().getDecorView().setSystemUiVisibility(getWindow().getDecorView().getSystemUiVisibility() | 16);
            migratePrefsToDe();
            forceSyncPrefs();
            buildUi();
        } catch (Throwable th) {
            showFatal(th);
        }
    }

    @Override // android.app.Activity
    public boolean onCreateOptionsMenu(Menu menu) {
        try {
            MenuItem menuItemAdd = menu.add(0, 1, 0, "重启系统界面");
            menuItemAdd.setIcon(android.R.drawable.ic_popup_sync);
            menuItemAdd.setShowAsAction(2);
        } catch (Throwable unused) {
        }
        return true;
    }

    @Override // android.app.Activity
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        try {
            if (menuItem.getItemId() == 1) {
                confirmRestartSystemUi();
                return true;
            }
        } catch (Throwable unused) {
        }
        return super.onOptionsItemSelected(menuItem);
    }

    private void migratePrefsToDe() {
        boolean z;
        boolean z2;
        boolean z3;
        try {
            SharedPreferences sharedPreferencesSp = sp();
            SharedPreferences sharedPreferencesCeSp = ceSp();
            if (sharedPreferencesSp.contains(Constants.PREFS_GLASS_ENABLED)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_GLASS_ENABLED, true);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_GLASS_ENABLED, true);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_ENABLE_LOG)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_ENABLE_LOG, false);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_ENABLE_LOG, false);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_SINK_ENABLED)) {
                z = sharedPreferencesSp.getBoolean(Constants.PREFS_SINK_ENABLED, true);
            } else {
                z = sharedPreferencesCeSp.getBoolean(Constants.PREFS_SINK_ENABLED, true);
            }
            if (sharedPreferencesCeSp.contains(Constants.PREFS_FOD_MODE_LEGACY)) {
                z2 = sharedPreferencesCeSp.getInt(Constants.PREFS_FOD_MODE_LEGACY, 0) != 0;
                sharedPreferencesCeSp.edit().remove(Constants.PREFS_FOD_MODE_LEGACY).commit();
            } else {
                z2 = z;
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_FOD_MODE_LEGACY)) {
                if (sharedPreferencesSp.getInt(Constants.PREFS_FOD_MODE_LEGACY, 0) != 0) {
                    z2 = true;
                }
                sharedPreferencesSp.edit().remove(Constants.PREFS_FOD_MODE_LEGACY).commit();
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_HIDE_LOCK_FOD)) {
                z3 = true;
                sharedPreferencesSp.getBoolean(Constants.PREFS_HIDE_LOCK_FOD, true);
            } else {
                z3 = true;
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_HIDE_LOCK_FOD, true);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_HIDE_DISMISS_BTN)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_HIDE_DISMISS_BTN, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_HIDE_DISMISS_BTN, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_FOCUS_GLASS)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_FOCUS_GLASS, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_FOCUS_GLASS, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_AOD_BATTERY_SYNC)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_AOD_BATTERY_SYNC, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_AOD_BATTERY_SYNC, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_PIN_GLASS)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_PIN_GLASS, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_PIN_GLASS, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_QS_EDIT_HIDE)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_QS_EDIT_HIDE, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_QS_EDIT_HIDE, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_NO_FOLD_HISTORY)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_NO_FOLD_HISTORY, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_NO_FOLD_HISTORY, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_KEEP_NOTIF)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_KEEP_NOTIF, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_KEEP_NOTIF, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_HIDE_BT_UNLOCK)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_HIDE_BT_UNLOCK, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_HIDE_BT_UNLOCK, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_MUTE_SCREEN_ON)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_MUTE_SCREEN_ON, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_MUTE_SCREEN_ON, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_CANCEL_VIBRATE_SCREEN_ON)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_CANCEL_VIBRATE_SCREEN_ON, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_CANCEL_VIBRATE_SCREEN_ON, z3);
            }
            if (sharedPreferencesSp.contains(Constants.PREFS_ALLOW_MANAGE_ALL)) {
                sharedPreferencesSp.getBoolean(Constants.PREFS_ALLOW_MANAGE_ALL, z3);
            } else {
                sharedPreferencesCeSp.getBoolean(Constants.PREFS_ALLOW_MANAGE_ALL, z3);
            }
            if (z2 == sharedPreferencesSp.getBoolean(Constants.PREFS_SINK_ENABLED, z3) && z2 == sharedPreferencesCeSp.getBoolean(Constants.PREFS_SINK_ENABLED, z3)) {
                return;
            }
            writeBoth(Constants.PREFS_SINK_ENABLED, z2);
        } catch (Throwable unused) {
        }
    }

    private void forceSyncPrefs() {
        try {
            SharedPreferences sharedPreferencesSp = sp();
            int length = Constants.ALL_PREF_KEYS.length;
            boolean[] zArr = new boolean[length];
            for (int i = 0; i < length; i++) {
                zArr[i] = sharedPreferencesSp.getBoolean(Constants.ALL_PREF_KEYS[i], Constants.ALL_PREF_DEFAULTS[i]);
            }
            writeAllPrefs(zArr);
        } catch (Throwable unused) {
        }
    }

    private SharedPreferences sp() {
        return createDeviceProtectedStorageContext().getSharedPreferences(Constants.PREFS, 0);
    }

    private SharedPreferences ceSp() {
        return getSharedPreferences(Constants.PREFS, 0);
    }

    private void writeAllPrefs(boolean[] zArr) {
        try {
            int iMin = Math.min(zArr.length, Constants.ALL_PREF_KEYS.length);
            SharedPreferences.Editor editorEdit = sp().edit();
            SharedPreferences.Editor editorEdit2 = ceSp().edit();
            for (int i = 0; i < iMin; i++) {
                editorEdit.putBoolean(Constants.ALL_PREF_KEYS[i], zArr[i]);
                editorEdit2.putBoolean(Constants.ALL_PREF_KEYS[i], zArr[i]);
            }
            editorEdit.commit();
            editorEdit2.commit();
            mirrorCfg();
        } catch (Throwable unused) {
        }
    }

    /**
     * 把当前 prefs 镜像到 {@code Settings.System}（v3.9.8）。
     *
     * <p>SystemUI 侧只读这里，不再向模块 App 的 provider 取配置 ——
     * 否则每次进程加载都会把模块 App 拉起来一次（第三方统计里的「后台唤醒」）。
     */
    private void mirrorCfg() {
        try {
            CfgChannel.writeCfg(this, CfgChannel.fromPrefs(sp()));
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void writeBoth(String str, boolean z) {
        try {
            sp().edit().putBoolean(str, z).commit();
            ceSp().edit().putBoolean(str, z).commit();
            mirrorCfg();
        } catch (Throwable unused) {
        }
    }

    /**
     * 写一个 int 配置到 DE + CE 两处存储（v3.41.2，通知宽度比例用）。
     *
     * <p>为什么需要单独一个方法：既有 {@link #writeBoth} 只处理 boolean，
     * 而宽度比例是连续值。DE/CE 双写是既有的同步纪律（见 README「设置同步」一节），
     * 这里照做，保证 SystemUI 侧无论走哪条通路都能读到。
     */
    public void writeBothInt(String str, int i) {
        try {
            sp().edit().putInt(str, i).commit();
            ceSp().edit().putInt(str, i).commit();
            mirrorCfg();
        } catch (Throwable unused) {
        }
    }

    /** 读 int 配置（DE 优先，缺失则回落到 CE，再缺用默认值）。 */
    private int readIntPref(String str, int def) {
        try {
            if (sp().contains(str)) {
                return sp().getInt(str, def);
            }
            return ceSp().getInt(str, def);
        } catch (Throwable unused) {
            return def;
        }
    }

    private void buildUi() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.parseColor("#F5F6F8"));
        scrollView.setFillViewport(true);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        int iDp = dp(20);
        linearLayout.setPadding(iDp, dp(28), iDp, dp(20));
        scrollView.addView(linearLayout, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout linearLayoutNewCard = newCard();
        addSectionTitle(linearLayoutNewCard, "系统界面", "跳转至系统设置自带页面");
        addLinkRow(linearLayoutNewCard, "电池优化", new View.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.openBatteryOptimization();
            }
        });
        addLinkRow(linearLayoutNewCard, "应用管理", new View.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.openAppManage();
            }
        });
        addLinkRow(linearLayoutNewCard, "正在运行的服务", new View.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.openRunningServices();
            }
        });
        linearLayout.addView(linearLayoutNewCard, cardLp());
        LinearLayout linearLayoutNewCard2 = newCard();
        addSectionTitle(linearLayoutNewCard2, "玻璃效果", null);
        addSwitches(linearLayoutNewCard2,
                new Sw("三方主题", Constants.PREFS_GLASS_ENABLED, Constants.DEFAULT_GLASS_ENABLED),
                new Sw("焦点通知", Constants.PREFS_FOCUS_GLASS, Constants.DEFAULT_FOCUS_GLASS),
                new Sw("锁屏密码", Constants.PREFS_PIN_GLASS, Constants.DEFAULT_PIN_GLASS));
        linearLayout.addView(linearLayoutNewCard2, cardLp());
        LinearLayout linearLayoutNewCard3 = newCard();
        addSectionTitle(linearLayoutNewCard3, "通知行为", null);
        addSwitches(linearLayoutNewCard3,
                new Sw("历史通知不折叠", Constants.PREFS_NO_FOLD_HISTORY, Constants.DEFAULT_NO_FOLD_HISTORY),
                new Sw("亮屏时通知静音", Constants.PREFS_MUTE_SCREEN_ON, Constants.DEFAULT_MUTE_SCREEN_ON),
                new Sw("所有通知可管理", Constants.PREFS_ALLOW_MANAGE_ALL, Constants.DEFAULT_ALLOW_MANAGE_ALL),
                new Sw("亮屏时取消通知震动", Constants.PREFS_CANCEL_VIBRATE_SCREEN_ON, Constants.DEFAULT_CANCEL_VIBRATE_SCREEN_ON));
        linearLayout.addView(linearLayoutNewCard3, cardLp());
        LinearLayout linearLayoutNewCard4 = newCard();
        addSectionTitle(linearLayoutNewCard4, "锁屏与息屏", null);
        addSwitches(linearLayoutNewCard4,
                new Sw("锁屏通知下沉", Constants.PREFS_SINK_ENABLED, Constants.DEFAULT_SINK_ENABLED),
                new Sw("解锁后保留通知", Constants.PREFS_KEEP_NOTIF, Constants.DEFAULT_KEEP_NOTIF),
                new Sw("息屏电量样式同步", Constants.PREFS_AOD_BATTERY_SYNC, Constants.DEFAULT_AOD_BATTERY_SYNC));
        linearLayout.addView(linearLayoutNewCard4, cardLp());
        LinearLayout linearLayoutNewCard5 = newCard();
        addSectionTitle(linearLayoutNewCard5, "功能隐藏", null);
        addSwitches(linearLayoutNewCard5,
                new Sw("锁屏指纹图标", Constants.PREFS_HIDE_LOCK_FOD, Constants.DEFAULT_HIDE_LOCK_FOD),
                new Sw("通知清除按钮", Constants.PREFS_HIDE_DISMISS_BTN, Constants.DEFAULT_HIDE_DISMISS_BTN),
                new Sw("控制中心「编辑」", Constants.PREFS_QS_EDIT_HIDE, Constants.DEFAULT_QS_EDIT_HIDE),
                new Sw("蓝牙设备解锁提示", Constants.PREFS_HIDE_BT_UNLOCK, Constants.DEFAULT_HIDE_BT_UNLOCK));
        linearLayout.addView(linearLayoutNewCard5, cardLp());

        // ── 电池与省电（v3.291.0，移植自 HyperCeiler）──
        // 省电服务会把用户移除的应用重新写回「电池优化白名单」，
        // 这里拦住它的批量写入入口，单包写入（用户自己改设置）仍放行。
        LinearLayout linearLayoutBattery = newCard();
        addSectionTitle(linearLayoutBattery, "电池与省电",
                "系统会定期把用户从「电池优化白名单」里移除的应用重新写回。\n"
                        + "开启后只拦截**批量恢复**，你在「省电策略」里手动选「无限制」仍然生效。\n"
                        + "⚠️ 生效前提：已在 LSPosed 作用域里勾选「省电与电池」（com.miui.powerkeeper）。\n"
                        + "改完无需重启，省电服务下次恢复白名单时就会被拦下。");
        addSwitch(linearLayoutBattery, "禁止恢复电池优化白名单",
                Constants.PREFS_PREVENT_BATTERY_WHITELIST,
                Constants.DEFAULT_PREVENT_BATTERY_WHITELIST);
        addSwitch(linearLayoutBattery, "重启后保持省电模式",
                Constants.PREFS_POWER_SAVE_PERSIST,
                Constants.DEFAULT_POWER_SAVE_PERSIST);
        linearLayout.addView(linearLayoutBattery, cardLp());

        // ── 超级岛（v3.9.9）──
        // 岛尺寸全是 dp，挖孔是物理像素；DPI 调小后岛会缩到比孔还小，被摄像头啃掉边角。
        LinearLayout linearLayoutIsland = newCard();
        addSectionTitle(linearLayoutIsland, "超级岛",
                "调整过系统 DPI 后，超级岛会比摄像头挖孔还小，内容被挤到孔边上。\n"
                        + "开启后只把岛**加长**：高度、字号、图标一律跟随系统，左右内容区各向两侧让开，\n"
                        + "挖孔就落在岛中间的空白里。\n"
                        + "改完点右上角「重启系统界面」生效（与模块其它功能一致，后台不留任何常驻逻辑）。");
        addSwitch(linearLayoutIsland, "加长岛身（避让摄像头）",
                Constants.PREFS_ISLAND_DPI_FIX,
                Constants.DEFAULT_ISLAND_DPI_FIX);
        addIslandWidthSlider(linearLayoutIsland);
        linearLayout.addView(linearLayoutIsland, cardLp());
        LinearLayout linearLayoutNewCardNotif = newCard();
        addSectionTitle(linearLayoutNewCardNotif, "通知优先级 / 重要性", "放开系统设置里被隐藏的重要性选项，并让改动生效");
        addSwitch(linearLayoutNewCardNotif, "重要性可调（含低重要性过滤）", Constants.PREFS_NOTIF_IMPORTANCE, true);
        linearLayout.addView(linearLayoutNewCardNotif, cardLp());

        // ── 通知宽度（v3.41.2）──
        // 背景：通知面板宽度写死 452dp（与屏宽无关）。DPI 调低后内屏横屏只占 41%，
        // 两侧大片空白。这里改成按屏宽比例算，自动适配 内屏/外屏 × 横屏/竖屏。
        LinearLayout linearLayoutNewCardWidth = newCard();
        addSectionTitle(linearLayoutNewCardWidth, "通知宽度",
                "系统把通知面板宽度写死为 452dp，与屏幕宽度无关；\n"
                        + "调低 DPI 后内屏横屏只占 41%，两侧大片空白。\n"
                        + "开启后按屏宽比例计算，四种屏幕场景自动适配。\n"
                        + "横屏与竖屏的比例**各自独立**，互不影响。");
        addSwitch(linearLayoutNewCardWidth, "调整通知面板 / 悬浮通知宽度",
                Constants.PREFS_NOTIF_WIDTH_ENABLE, Constants.DEFAULT_NOTIF_WIDTH_ENABLE);
        addNotifWidthSlider(linearLayoutNewCardWidth, false);
        addNotifWidthSlider(linearLayoutNewCardWidth, true);
        linearLayout.addView(linearLayoutNewCardWidth, cardLp());

        // ── 状态栏通知图标（v3.45.x，移植自 HyperRefine）──
        // 上限：反射改 NotificationIconContainer.mMaxIcons（默认约 3，可调到 7）。
        // 圆点：hook StatusBarIconView.onDraw，可选系统默认 / 按隐藏数量 / 完全隐藏。
        LinearLayout linearLayoutStatusIcon = newCard();
        addSectionTitle(linearLayoutStatusIcon, "状态栏通知图标",
                "接管状态栏通知图标的「显示数量」与「溢出圆点」。\n"
                        + "数量上限可调到 7（系统默认约 3）；圆点可选 系统默认 / 按隐藏数量 / 完全隐藏。\n"
                        + "改动后建议点右上角「重启系统界面」立即生效。");
        addSwitch(linearLayoutStatusIcon, "接管状态栏通知图标",
                Constants.PREFS_STATUS_ICON_LIMIT_ENABLE,
                Constants.DEFAULT_STATUS_ICON_LIMIT_ENABLE);
        addStatusIconMaxSlider(linearLayoutStatusIcon);
        addStatusIconDotSlider(linearLayoutStatusIcon);
        linearLayout.addView(linearLayoutStatusIcon, cardLp());

        LinearLayout linearLayoutNewCard7 = newCard();
        addSectionTitle(linearLayoutNewCard7, "应用工具", "日志记录：开启后需重启系统界面才开始记录");
        addSwitch(linearLayoutNewCard7, "日志记录", Constants.PREFS_ENABLE_LOG, false);
        linearLayout.addView(linearLayoutNewCard7, cardLp());

        LinearLayout linearLayoutNewCard6 = newCard();
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        Button buttonMakeButton = makeButton("清空日志");
        buttonMakeButton.setOnClickListener(new View.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                LogStore.clear(SettingsActivity.this);
                SettingsActivity.this.toast("日志已清空");
            }
        });
        linearLayout2.addView(buttonMakeButton, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Button buttonMakeButton2 = makeButton("分享日志");
        buttonMakeButton2.setOnClickListener(new View.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.exportLog();
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.leftMargin = dp(10);
        linearLayout2.addView(buttonMakeButton2, layoutParams);
        LinearLayout.LayoutParams layoutParamsMw = mw();
        layoutParamsMw.topMargin = dp(10);
        linearLayoutNewCard6.addView(linearLayout2, layoutParamsMw);
        linearLayout.addView(linearLayoutNewCard6, cardLp());
        setContentView(scrollView);
    }

    private LinearLayout newCard() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(-1);
        linearLayout.setPadding(dp(14), dp(14), dp(14), dp(14));
        return linearLayout;
    }

    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams layoutParamsMw = mw();
        layoutParamsMw.topMargin = dp(10);
        return layoutParamsMw;
    }

    /**
     * 通知宽度比例滑杆（v3.41.2）。
     *
     * <p>用 SeekBar 的整数进度承载百分比（progress = 百分比 − 38，范围 38~98）。
     * 标签实时显示「本屏会变成多少 px、占屏宽多少」—— 光看百分比用户不知道效果。
     *
     * <p>下限取 38% 而不是更早的 70%：实测内屏横屏下 88% 仍然偏宽（两侧各留 142px
     * 显得空旷），66% 才是舒服的值。留到 38% 是为了让用户在超宽屏/竖屏下也能调到
     * 接近手机比例；再低会触发 452dp 下限，滑到底也没有更窄的效果。
     */
    /**
     * 岛宽比例滑杆（50–200%，默认 116%）。
     *
     * <p>100% = 系统官方宽度；200% 在外屏 350dpi 下约 +104px（岛宽 249 → 353），
     * 是实机验收过的档位。增量为负时岛会缩短。只影响宽度，高度与内容不变。
     */
    private void addIslandWidthSlider(LinearLayout linearLayout) {
        final int minPct = Constants.MIN_ISLAND_WIDTH_SCALE;
        final int maxPct = Constants.MAX_ISLAND_WIDTH_SCALE;
        final int defVal = Constants.DEFAULT_ISLAND_WIDTH_SCALE;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(1);
        row.setPadding(0, dp(6), 0, dp(6));

        final TextView label = new TextView(this);
        label.setTextSize(2, 13.0f);
        label.setTextColor(Color.parseColor("#222222"));
        label.setText(islandWidthLabel(readIntPref(Constants.PREFS_ISLAND_WIDTH_SCALE, defVal)));

        final SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(maxPct - minPct);
        seekBar.setProgress(readIntPref(Constants.PREFS_ISLAND_WIDTH_SCALE, defVal) - minPct);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int pct = progress + minPct;
                label.setText(islandWidthLabel(pct));
                if (fromUser) {
                    writeBothInt(Constants.PREFS_ISLAND_WIDTH_SCALE, pct);
                    sendReloadBroadcast();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        row.addView(label, mw());
        row.addView(seekBar, mw());
        linearLayout.addView(row, mw());
    }

    /**
     * 滑杆标题：100% 是系统官方宽度，往上加长、往下缩短。
     *
     * <p>px 预览按**本机**的物理密度与当前密度现算（与 {@code IslandDpiAdapt.deltaPx()}
     * 同一公式），换设备、换 DPI 后提示的数字仍然对得上，而不是写死 440/350。
     */
    private String islandWidthLabel(int pct) {
        int phys = 0;
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            phys = (Integer) sp.getMethod("getInt", String.class, int.class)
                    .invoke(null, Constants.PROP_PHYSICAL_DENSITY, 0);
        } catch (Throwable ignored) {
            phys = 0;
        }
        int cur = getResources().getDisplayMetrics().densityDpi;
        if (pct == 100) {
            return "岛宽比例：100%（系统官方宽度）";
        }
        if (phys <= 0 || cur <= 0) {
            return "岛宽比例：" + pct + "%";
        }
        int px = Math.round(54f * 7.5f * ((pct - 100) / 100f) * ((float) phys / cur - 1f));
        String sign = px >= 0 ? "+" : "";
        return "岛宽比例：" + pct + "%（当前屏约 " + sign + px + "px）";
    }

    private void addNotifWidthSlider(LinearLayout linearLayout) {
        addNotifWidthSlider(linearLayout, false);
    }

    /**
     * 加一个宽度比例滑杆。
     *
     * @param landscape false = 竖屏比例（{@link Constants#PREFS_NOTIF_WIDTH_RATIO}）；
     *                  true  = 横屏比例（{@link Constants#PREFS_NOTIF_WIDTH_RATIO_LAND}）
     */
    private void addNotifWidthSlider(LinearLayout linearLayout, final boolean landscape) {
        final int minPct = Constants.MIN_NOTIF_WIDTH_RATIO;
        final int maxPct = Constants.MAX_NOTIF_WIDTH_RATIO;
        final String prefKey = landscape
                ? Constants.PREFS_NOTIF_WIDTH_RATIO_LAND
                : Constants.PREFS_NOTIF_WIDTH_RATIO;
        final int defVal = landscape
                ? Constants.DEFAULT_NOTIF_WIDTH_RATIO_LAND
                : Constants.DEFAULT_NOTIF_WIDTH_RATIO;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(1);
        row.setPadding(0, dp(6), 0, dp(6));

        final TextView label = new TextView(this);
        label.setTextSize(2, 13.0f);
        label.setTextColor(Color.parseColor("#222222"));
        label.setText(notifWidthLabel(landscape, readIntPref(prefKey, defVal)));

        final SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(maxPct - minPct);
        seekBar.setProgress(readIntPref(prefKey, defVal) - minPct);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar2, int i, boolean z) {
                int pct = i + minPct;
                label.setText(notifWidthLabel(landscape, pct));
                if (z) {
                    // 只在用户拖动时写盘，程序设初值不写（否则一进设置页就改配置）
                    writeBothInt(prefKey, pct);
                    sendReloadBroadcast();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }
        });

        row.addView(label, mw());
        row.addView(seekBar, mw());
        linearLayout.addView(row, mw());
    }

    /**
     * 把比例换算成「实际宽度」的直观提示。
     *
     * <p>竖屏滑杆按**当前屏**算；横屏滑杆若当前就是横屏则按当前屏算，
     * 否则按「把当前屏长边当宽」估算 —— 用户调横屏比例时多半正拿着竖屏，
     * 这样至少能给出量级正确的参考值。
     */
    private String notifWidthLabel(boolean landscape, int pct) {
        try {
            DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
            int w = displayMetrics.widthPixels;
            int h = displayMetrics.heightPixels;
            int screenW = landscape ? Math.max(w, h) : Math.min(w, h);
            float density = displayMetrics.density;
            int minPx = (int) (Constants.NOTIF_WIDTH_MIN_DP * density);
            int marginPx = (int) (Constants.NOTIF_WIDTH_MARGIN_DP * density);
            int byRatio = (int) (screenW * (pct / 100.0f));
            int maxPx = screenW - marginPx * 2;
            int finalPx = Math.max(Math.min(byRatio, maxPx), minPx);
            int shown = screenW > 0 ? (finalPx * 100 / screenW) : 0;
            return (landscape ? "横屏" : "竖屏") + "屏宽占比 " + pct + "%  →  参考 "
                    + finalPx + "px（占 " + shown + "%，参考屏宽 " + screenW + "px）";
        } catch (Throwable unused) {
            return (landscape ? "横屏" : "竖屏") + "屏宽占比 " + pct + "%";
        }
    }

    /** 兼容旧调用：默认按竖屏算标签。 */
    private String notifWidthLabel(int pct) {
        return notifWidthLabel(false, pct);
    }

    /**
     * 状态栏「最多显示通知图标数」滑杆（1~7）。
     *
     * <p>系统原生上限约 3；这里放开到 {@link Constants#MAX_STATUS_ICON_MAX}（7）。
     * 用 SeekBar 的整数进度承载数量（progress = 数量 − 1）。
     */
    private void addStatusIconMaxSlider(LinearLayout linearLayout) {
        final int min = Constants.MIN_STATUS_ICON_MAX;
        final int max = Constants.MAX_STATUS_ICON_MAX;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(1);
        row.setPadding(0, dp(6), 0, dp(6));

        final TextView label = new TextView(this);
        label.setTextSize(2, 13.0f);
        label.setTextColor(Color.parseColor("#222222"));
        int cur = readIntPref(Constants.PREFS_STATUS_ICON_MAX, Constants.DEFAULT_STATUS_ICON_MAX);
        if (cur < min) cur = min;
        if (cur > max) cur = max;
        label.setText("最多显示通知图标：" + cur + " 个");

        final SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(max - min);
        seekBar.setProgress(cur - min);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int v = progress + min;
                label.setText("最多显示通知图标：" + v + " 个");
                if (fromUser) {
                    // 只在用户拖动时写盘，程序设初值不写
                    writeBothInt(Constants.PREFS_STATUS_ICON_MAX, v);
                    sendReloadBroadcast();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
            }
        });

        row.addView(label, mw());
        row.addView(seekBar, mw());
        linearLayout.addView(row, mw());
    }

    /**
     * 状态栏「溢出圆点模式」滑杆（0/1/2）。
     *
     * <p>0 = 系统默认（原生固定 3 点）；1 = 按隐藏图标数量画 1~3 点；
     * 2 = 完全不画点；3 = 溢出时固定只画 1 个点。
     */
    private void addStatusIconDotSlider(LinearLayout linearLayout) {
        final int min = 0;
        final int max = 3;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(1);
        row.setPadding(0, dp(6), 0, dp(6));

        final TextView label = new TextView(this);
        label.setTextSize(2, 13.0f);
        label.setTextColor(Color.parseColor("#222222"));
        int cur = readIntPref(Constants.PREFS_STATUS_ICON_DOT_MODE, Constants.DEFAULT_STATUS_ICON_DOT_MODE);
        if (cur < min) cur = min;
        if (cur > max) cur = max;
        label.setText("溢出圆点：" + dotModeLabel(cur));

        final SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(max - min);
        seekBar.setProgress(cur - min);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int v = progress + min;
                label.setText("溢出圆点：" + dotModeLabel(v));
                if (fromUser) {
                    writeBothInt(Constants.PREFS_STATUS_ICON_DOT_MODE, v);
                    sendReloadBroadcast();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
            }
        });

        row.addView(label, mw());
        row.addView(seekBar, mw());
        linearLayout.addView(row, mw());
    }

    private static String dotModeLabel(int mode) {
        switch (mode) {
            case 1:
                return "按隐藏数量（1~3 点）";
            case 2:
                return "完全隐藏（不显示小点）";
            case 3:
                return "固定 1 点";
            default:
                return "系统默认（固定 3 点）";
        }
    }

    private void addSectionTitle(LinearLayout linearLayout, String str, String str2) {        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(2, 13.0f);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setTextColor(Color.parseColor("#222222"));
        textView.setPadding(0, 0, 0, dp(2));
        linearLayout.addView(textView, mw());
        if (str2 != null) {
            TextView textView2 = new TextView(this);
            textView2.setText(str2);
            textView2.setTextSize(2, 12.0f);
            textView2.setTextColor(Color.parseColor("#888888"));
            textView2.setPadding(0, 0, 0, dp(6));
            linearLayout.addView(textView2, mw());
        }
    }

    private void addSwitch(LinearLayout linearLayout, String str, final String str2, boolean z) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        linearLayout2.setPadding(0, dp(6), 0, dp(6));
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(2, 14.0f);
        textView.setTextColor(Color.parseColor("#222222"));
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Switch r7 = new Switch(this);
        r7.setChecked(sp().getBoolean(str2, z));
        r7.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.abel.hyperosglass.SettingsActivity.6
            @Override // android.widget.CompoundButton.OnCheckedChangeListener
            public void onCheckedChanged(CompoundButton compoundButton, boolean z2) {
                SettingsActivity.this.writeBoth(str2, z2);
                SettingsActivity.this.sendReloadBroadcast();
            }
        });
        linearLayout2.addView(r7);
        linearLayout.addView(linearLayout2, mw());
    }

    private static final class Sw {
        final boolean def;
        final String key;
        final String label;

        Sw(String str, String str2, boolean z) {
            this.label = str;
            this.key = str2;
            this.def = z;
        }
    }

    private void addSwitches(LinearLayout linearLayout, Sw... swArr) {
        ArrayList<Sw> arrayList = new ArrayList(Arrays.asList(swArr));
        arrayList.sort(new Comparator<Sw>() { // from class: com.abel.hyperosglass.SettingsActivity.7
            @Override // java.util.Comparator
            public int compare(Sw sw, Sw sw2) {
                return Integer.compare(sw.label.length(), sw2.label.length());
            }
        });
        for (Sw sw : arrayList) {
            addSwitch(linearLayout, sw.label, sw.key, sw.def);
        }
    }

    private ImageButton makeRestartIconButton() {
        ImageButton imageButton = new ImageButton(this);
        imageButton.setImageResource(android.R.drawable.ic_popup_sync);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(Color.parseColor("#E8EAED"));
        gradientDrawable.setCornerRadius(dp(22));
        imageButton.setBackground(gradientDrawable);
        imageButton.setPadding(dp(10), dp(10), dp(10), dp(10));
        int iDp = dp(44);
        imageButton.setLayoutParams(new LinearLayout.LayoutParams(iDp, iDp));
        imageButton.setContentDescription("重启系统界面");
        imageButton.setOnClickListener(new View.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.confirmRestartSystemUi();
            }
        });
        return imageButton;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void confirmRestartSystemUi() {
        try {
            new AlertDialog.Builder(this).setTitle("重启系统界面").setMessage("将重启 SystemUI（状态栏 / 通知中心）以使新设置生效。是否继续？").setNegativeButton("取消", (DialogInterface.OnClickListener) null).setPositiveButton("重启", new DialogInterface.OnClickListener() { // from class: com.abel.hyperosglass.SettingsActivity.9
                @Override // android.content.DialogInterface.OnClickListener
                public void onClick(DialogInterface dialogInterface, int i) {
                    SettingsActivity.this.restartSystemUi();
                }
            }).show();
        } catch (Throwable unused) {
            restartSystemUi();
        }
    }

    private Button makeButton(String str) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextSize(2, 14.0f);
        button.setTextColor(Color.parseColor("#1A1A1A"));
        button.setAllCaps(false);
        button.setPadding(dp(8), dp(14), dp(8), dp(14));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(Color.parseColor("#F0F2F5"));
        gradientDrawable.setCornerRadius(dp(8));
        button.setBackground(gradientDrawable);
        return button;
    }

    private void addLinkRow(LinearLayout linearLayout, String str, View.OnClickListener onClickListener) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        linearLayout2.setPadding(dp(4), dp(6), dp(4), dp(6));
        linearLayout2.setClickable(true);
        linearLayout2.setBackgroundResource(android.R.drawable.list_selector_background);
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(2, 14.0f);
        textView.setTextColor(Color.parseColor("#222222"));
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("›");
        textView2.setTextSize(2, 20.0f);
        textView2.setTextColor(Color.parseColor("#BBBBBB"));
        linearLayout2.addView(textView2);
        linearLayout2.setOnClickListener(onClickListener);
        linearLayout.addView(linearLayout2, mw());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openBatteryOptimization() {
        try {
            Intent intent = new Intent("android.intent.action.MAIN");
            intent.addCategory("android.intent.category.DEFAULT");
            intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.SubSettings"));
            intent.putExtra(":settings:show_fragment", "com.android.settings.applications.manageapplications.ManageApplications");
            Bundle bundle = new Bundle();
            bundle.putString("classname", "com.android.settings.Settings$HighPowerApplicationsActivity");
            intent.putExtra(":settings:show_fragment_args", bundle);
            startActivity(intent);
        } catch (Throwable unused) {
            toast("无法打开：电池优化");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openRunningServices() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.RunningServices"));
            startActivity(intent);
        } catch (Throwable unused) {
            toast("无法打开：正在运行的服务");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openAppManage() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.applications.ManageApplications"));
            startActivity(intent);
        } catch (Throwable unused) {
            toast("无法打开：应用管理");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void restartSystemUi() {
        try {
            int iSuCmd = suCmd("killall com.android.systemui");
            if (iSuCmd != 0) {
                iSuCmd = suCmd("killall -9 com.android.systemui");
            }
            if (iSuCmd == 0) {
                toast("已重启系统界面");
            } else {
                toast("重启失败（killall 返回 " + iSuCmd + "，需要 root 授权）");
            }
        } catch (Throwable th) {
            toast("重启失败（需要 root）：" + th.getMessage());
        }
    }

    private int suCmd(String str) {
        try {
            Process processExec = Runtime.getRuntime().exec("su");
            DataOutputStream dataOutputStream = new DataOutputStream(processExec.getOutputStream());
            try {
                dataOutputStream.writeBytes(str + "\n");
                dataOutputStream.writeBytes("exit\n");
                dataOutputStream.flush();
                return processExec.waitFor();
            } finally {
                try {
                    dataOutputStream.close();
                } catch (IOException unused) {
                }
            }
        } catch (Throwable unused2) {
            return -1;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void sendReloadBroadcast() {
        try {
            String[] strArr = new String[1];
            Intent intent = new Intent(Constants.ACTION_RELOAD_PREFS);
            intent.setPackage(Constants.TARGET_PKG);
            // v3.9.8：配置随广播一起送过去，SystemUI 侧直接套用；
            // 不再需要「收到广播 → 回调模块 App 取配置」那条会拉起进程的路径。
            intent.putExtra(Constants.EXTRA_CFG, CfgChannel.fromPrefs(sp()));
            sendBroadcast(intent);
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void exportLog() {
        try {
            File file = LogStore.file(this);
            String fully = LogStore.readFully(this);
            if (fully.length() == 0) {
                String str = "日志文件：" + (file.exists() ? "存在(" + file.length() + "B)" : "不存在") + "，开关=" + sp().getBoolean(Constants.PREFS_ENABLE_LOG, false);
                if (sp().getBoolean(Constants.PREFS_ENABLE_LOG, false)) {
                    toast("日志为空（需重启系统界面并锁屏后再导出）。" + str);
                    return;
                } else {
                    toast("日志记录为关闭，导出为空。请开启「日志记录」→ 重启系统界面。" + str);
                    return;
                }
            }
            File externalFilesDir = getExternalFilesDir(null);
            if (externalFilesDir == null) {
                toast("外部存储不可用，无法导出");
                return;
            }
            String str2 = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            File file2 = new File(externalFilesDir, "HyperOSGlass_" + str2 + ".log");
            FileOutputStream fileOutputStream = new FileOutputStream(file2);
            try {
                fileOutputStream.write(fully.getBytes("UTF-8"));
                fileOutputStream.close();
                Uri uri = Uri.parse("content://com.abel.hyperosglass.os4.fileprovider/" + file2.getName());
                Intent intent = new Intent("android.intent.action.SEND");
                intent.setType("text/plain");
                intent.putExtra("android.intent.extra.STREAM", uri);
                intent.putExtra("android.intent.extra.SUBJECT", "HyperOSGlass 日志 " + str2);
                intent.addFlags(1);
                startActivity(Intent.createChooser(intent, "导出日志：选择一个应用发送"));
                toast("已导出到 " + file2.getAbsolutePath());
            } catch (Throwable th) {
                fileOutputStream.close();
                throw th;
            }
        } catch (Throwable th2) {
            toast("导出失败：" + th2.getClass().getSimpleName());
        }
    }

    private void showFatal(Throwable th) {
        try {
            ScrollView scrollView = new ScrollView(this);
            TextView textView = new TextView(this);
            textView.setPadding(dp(16), dp(16), dp(16), dp(16));
            textView.setTextSize(2, 11.0f);
            textView.setTypeface(Typeface.MONOSPACE);
            textView.setTextIsSelectable(true);
            textView.setMovementMethod(new ScrollingMovementMethod());
            textView.setText("界面初始化异常（已拦截，未闪退）：\n\n" + Log.getStackTraceString(th));
            scrollView.addView(textView);
            setContentView(scrollView);
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toast(String str) {
        Toast.makeText(this, str, 0).show();
    }

    private LinearLayout.LayoutParams mw() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private int dp(int i) {
        return (int) TypedValue.applyDimension(1, i, getResources().getDisplayMetrics());
    }
}
