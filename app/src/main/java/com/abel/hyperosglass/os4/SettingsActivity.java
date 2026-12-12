package com.abel.hyperosglass.os4;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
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

    /* JADX INFO: Access modifiers changed from: private */
    public static String dotModeLabel(int i) {
        if (i == 1) {
            return "按隐藏数量（1~3 点）";
        }
        if (i != 2) {
            return i != 3 ? "系统默认（固定 3 点）" : "固定 1 点";
        }
        return "完全隐藏（不显示小点）";
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        mirrorCfg();
        try {
            getWindow().setNavigationBarColor(Color.parseColor("#F5F6F8"));
            // 交给我们在 ScrollView 上的 insets 处理，避免内容被状态栏/标题栏遮住
            getWindow().setDecorFitsSystemWindows(false);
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
            MenuItem menuItemAdd = menu.add(0, 1, 0, "重启作用域");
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
            if (sharedPreferencesSp.contains("glass_enabled")) {
                sharedPreferencesSp.getBoolean("glass_enabled", true);
            } else {
                sharedPreferencesCeSp.getBoolean("glass_enabled", true);
            }
            if (sharedPreferencesSp.contains("enable_log")) {
                sharedPreferencesSp.getBoolean("enable_log", false);
            } else {
                sharedPreferencesCeSp.getBoolean("enable_log", false);
            }
            if (sharedPreferencesSp.contains("sink_enabled")) {
                z = sharedPreferencesSp.getBoolean("sink_enabled", true);
            } else {
                z = sharedPreferencesCeSp.getBoolean("sink_enabled", true);
            }
            if (sharedPreferencesCeSp.contains("fod_mode")) {
                z2 = sharedPreferencesCeSp.getInt("fod_mode", 0) != 0;
                sharedPreferencesCeSp.edit().remove("fod_mode").commit();
            } else {
                z2 = z;
            }
            if (sharedPreferencesSp.contains("fod_mode")) {
                if (sharedPreferencesSp.getInt("fod_mode", 0) != 0) {
                    z2 = true;
                }
                sharedPreferencesSp.edit().remove("fod_mode").commit();
            }
            if (sharedPreferencesSp.contains("hide_lock_fod")) {
                z3 = true;
                sharedPreferencesSp.getBoolean("hide_lock_fod", true);
            } else {
                z3 = true;
                sharedPreferencesCeSp.getBoolean("hide_lock_fod", true);
            }
            if (sharedPreferencesSp.contains("hide_dismiss_btn")) {
                sharedPreferencesSp.getBoolean("hide_dismiss_btn", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("hide_dismiss_btn", z3);
            }
            if (sharedPreferencesSp.contains("focus_glass")) {
                sharedPreferencesSp.getBoolean("focus_glass", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("focus_glass", z3);
            }
            if (sharedPreferencesSp.contains("aod_battery_sync")) {
                sharedPreferencesSp.getBoolean("aod_battery_sync", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("aod_battery_sync", z3);
            }
            if (sharedPreferencesSp.contains("pin_glass")) {
                sharedPreferencesSp.getBoolean("pin_glass", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("pin_glass", z3);
            }
            if (sharedPreferencesSp.contains("qs_edit_hide")) {
                sharedPreferencesSp.getBoolean("qs_edit_hide", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("qs_edit_hide", z3);
            }
            if (sharedPreferencesSp.contains("no_fold_history")) {
                sharedPreferencesSp.getBoolean("no_fold_history", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("no_fold_history", z3);
            }
            if (sharedPreferencesSp.contains("keep_notif")) {
                sharedPreferencesSp.getBoolean("keep_notif", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("keep_notif", z3);
            }
            if (sharedPreferencesSp.contains("hide_bt_unlock")) {
                sharedPreferencesSp.getBoolean("hide_bt_unlock", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("hide_bt_unlock", z3);
            }
            if (sharedPreferencesSp.contains("mute_screen_on")) {
                sharedPreferencesSp.getBoolean("mute_screen_on", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("mute_screen_on", z3);
            }
            if (sharedPreferencesSp.contains("cancel_vibrate_screen_on")) {
                sharedPreferencesSp.getBoolean("cancel_vibrate_screen_on", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("cancel_vibrate_screen_on", z3);
            }
            if (sharedPreferencesSp.contains("allow_manage_all")) {
                sharedPreferencesSp.getBoolean("allow_manage_all", z3);
            } else {
                sharedPreferencesCeSp.getBoolean("allow_manage_all", z3);
            }
            if (z2 == sharedPreferencesSp.getBoolean("sink_enabled", z3) && z2 == sharedPreferencesCeSp.getBoolean("sink_enabled", z3)) {
                return;
            }
            writeBoth("sink_enabled", z2);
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
        return createDeviceProtectedStorageContext().getSharedPreferences("hyperosglass", 0);
    }

    private SharedPreferences ceSp() {
        return getSharedPreferences("hyperosglass", 0);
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

    private void mirrorCfg() {
        try {
            CfgChannel.writeCfg(this, CfgChannel.fromPrefs(sp()));
        } catch (Throwable unused) {
        }
    }

    public void writeBoth(String str, boolean z) {
        try {
            sp().edit().putBoolean(str, z).commit();
            ceSp().edit().putBoolean(str, z).commit();
            mirrorCfg();
        } catch (Throwable unused) {
        }
    }

    public void writeBothInt(String str, int i) {
        try {
            sp().edit().putInt(str, i).commit();
            ceSp().edit().putInt(str, i).commit();
            mirrorCfg();
        } catch (Throwable unused) {
        }
    }

    private int readIntPref(String str, int i) {
        try {
            if (sp().contains(str)) {
                return sp().getInt(str, i);
            }
            return ceSp().getInt(str, i);
        } catch (Throwable unused) {
            return i;
        }
    }

    private void buildUi() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.parseColor("#F5F6F8"));
        scrollView.setFillViewport(true);
        // Android 15+ 强制 edge-to-edge：不处理 insets 时内容会顶到状态栏/标题栏下面，
        // 「电池优化」这类第一行会被顶栏盖住。这里按系统栏高度让内容从顶栏下沿开始，
        // 同时 clipToPadding=false，滚动时内容仍能滑到顶栏下方，不会多出一块空白。
        scrollView.setClipToPadding(false);
        scrollView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(0, bars.top, 0, bars.bottom);
                return insets;
            }
        });
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        int iDp = dp(20);
        linearLayout.setPadding(iDp, dp(10), iDp, dp(20));
        scrollView.addView(linearLayout, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout linearLayoutNewCard = newCard();
        addSectionTitle(linearLayoutNewCard, "系统界面", "跳转至系统设置自带页面");
        addLinkRow(linearLayoutNewCard, "电池优化", new View.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.openBatteryOptimization();
            }
        });
        addLinkRow(linearLayoutNewCard, "应用管理", new View.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.openAppManage();
            }
        });
        addLinkRow(linearLayoutNewCard, "正在运行的服务", new View.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.openRunningServices();
            }
        });
        linearLayout.addView(linearLayoutNewCard, cardLp());
        LinearLayout linearLayoutNewCard2 = newCard();
        addSectionTitle(linearLayoutNewCard2, "玻璃效果", null);
        addSwitches(linearLayoutNewCard2, new Sw("三方主题", "glass_enabled", true), new Sw("焦点通知", "focus_glass", true), new Sw("锁屏密码", "pin_glass", false), new Sw("快捷方式玻璃", "shortcut_glass", true), new Sw("密码滑动输入", "pin_swipe", true));
        // 全局背景模糊（移植自 HyperModifier）：100% = 系统原生半径。
        addGlobalBlurSlider(linearLayoutNewCard2);
        linearLayout.addView(linearLayoutNewCard2, cardLp());
        LinearLayout linearLayoutNewCard3 = newCard();
        addSectionTitle(linearLayoutNewCard3, "通知行为", null);
        addSwitches(linearLayoutNewCard3, new Sw("历史通知不折叠", "no_fold_history", true), new Sw("亮屏时通知静音", "mute_screen_on", true), new Sw("所有通知可管理", "allow_manage_all", true), new Sw("亮屏时取消通知震动", "cancel_vibrate_screen_on", true));
        linearLayout.addView(linearLayoutNewCard3, cardLp());
        LinearLayout linearLayoutNewCard4 = newCard();
        addSectionTitle(linearLayoutNewCard4, "锁屏与息屏", null);
        addSwitches(linearLayoutNewCard4, new Sw("锁屏通知下沉", "sink_enabled", false), new Sw("解锁后保留通知", "keep_notif", true), new Sw("息屏电量样式同步", "aod_battery_sync", true), new Sw("全屏息屏（AOD）", "aod_full_fix", true));
        linearLayout.addView(linearLayoutNewCard4, cardLp());
        LinearLayout linearLayoutNewCard5 = newCard();
        addSectionTitle(linearLayoutNewCard5, "功能隐藏", null);
        addSwitches(linearLayoutNewCard5, new Sw("锁屏指纹图标", "hide_lock_fod", false), new Sw("通知清除按钮", "hide_dismiss_btn", false), new Sw("控制中心「编辑」", "qs_edit_hide", true), new Sw("蓝牙设备解锁提示", "hide_bt_unlock", true));
        linearLayout.addView(linearLayoutNewCard5, cardLp());
        LinearLayout linearLayoutNewCard6 = newCard();
        addSectionTitle(linearLayoutNewCard6, "电池与省电", "系统会定期把用户从「电池优化白名单」里移除的应用重新写回。\n开启后只拦截**批量恢复**，你在「省电策略」里手动选「无限制」仍然生效。\n⚠️ 生效前提：已在 LSPosed 作用域里勾选「省电与电池」（com.miui.powerkeeper）。\n改完无需重启，省电服务下次恢复白名单时就会被拦下。");
        addSwitch(linearLayoutNewCard6, "禁止恢复电池优化白名单", "prevent_battery_whitelist", true);
        addSwitch(linearLayoutNewCard6, "重启后保持省电 / 性能模式", Constants.PREFS_POWER_SAVE_PERSIST,
                Constants.DEFAULT_POWER_SAVE_PERSIST);
        linearLayout.addView(linearLayoutNewCard6, cardLp());
        LinearLayout linearLayoutNewCard7 = newCard();
        addSectionTitle(linearLayoutNewCard7, "超级岛", "调整过系统 DPI 后，超级岛会比摄像头挖孔还小，内容被挤到孔边上。\n开启后只把岛**加长**：高度、字号、图标一律跟随系统，左右内容区各向两侧让开，\n挖孔就落在岛中间的空白里。\n改完点右上角「重启系统界面」生效（与模块其它功能一致，后台不留任何常驻逻辑）。");
        addSwitch(linearLayoutNewCard7, "加长岛身（避让摄像头）", Constants.PREFS_ISLAND_DPI_FIX, true);
        addIslandWidthSlider(linearLayoutNewCard7);
        addSwitch(linearLayoutNewCard7, "大封面媒体通知（超级岛）", Constants.PREFS_BIG_COVER_ISLAND,
                Constants.DEFAULT_BIG_COVER_ISLAND);
        linearLayout.addView(linearLayoutNewCard7, cardLp());
        LinearLayout linearLayoutNewCard8 = newCard();
        addSectionTitle(linearLayoutNewCard8, "通知优先级 / 重要性", "放开系统设置里被隐藏的重要性选项，并让改动生效");
        addSwitch(linearLayoutNewCard8, "重要性可调（含低重要性过滤）", "notif_importance", true);
        linearLayout.addView(linearLayoutNewCard8, cardLp());
        LinearLayout linearLayoutNewCard9 = newCard();
        addSectionTitle(linearLayoutNewCard9, "通知宽度", "系统把通知面板宽度写死为 452dp，与屏幕宽度无关；\n调低 DPI 后内屏横屏只占 41%，两侧大片空白。\n开启后按屏宽比例计算，四种屏幕场景自动适配。\n横屏与竖屏的比例**各自独立**，互不影响。");
        addSwitch(linearLayoutNewCard9, "调整通知面板 / 悬浮通知宽度", "notif_width_enable", true);
        addNotifWidthSlider(linearLayoutNewCard9, false);
        addNotifWidthSlider(linearLayoutNewCard9, true);
        linearLayout.addView(linearLayoutNewCard9, cardLp());
        LinearLayout linearLayoutNewCard10 = newCard();
        addSectionTitle(linearLayoutNewCard10, "状态栏通知图标", "接管状态栏通知图标的「显示数量」与「溢出圆点」。\n数量上限可调到 7（系统默认约 3）；圆点可选 系统默认 / 按隐藏数量 / 完全隐藏。\n改动后建议点右上角「重启系统界面」立即生效。");
        addSwitch(linearLayoutNewCard10, "接管状态栏通知图标", "status_icon_limit_enable", true);
        addStatusIconMaxSlider(linearLayoutNewCard10);
        addStatusIconDotSlider(linearLayoutNewCard10);
        linearLayout.addView(linearLayoutNewCard10, cardLp());
        LinearLayout linearLayoutNewCard11 = newCard();
        addSectionTitle(linearLayoutNewCard11, "应用工具", "日志记录：开启后需重启系统界面才开始记录");
        addSwitch(linearLayoutNewCard11, "日志记录", "enable_log", false);
        linearLayout.addView(linearLayoutNewCard11, cardLp());
        LinearLayout linearLayoutNewCard12 = newCard();
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        Button buttonMakeButton = makeButton("清空日志");
        buttonMakeButton.setOnClickListener(new View.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                LogStore.clear(SettingsActivity.this);
                SettingsActivity.this.toast("日志已清空");
            }
        });
        linearLayout2.addView(buttonMakeButton, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Button buttonMakeButton2 = makeButton("分享日志");
        buttonMakeButton2.setOnClickListener(new View.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.5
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
        linearLayoutNewCard12.addView(linearLayout2, layoutParamsMw);
        linearLayout.addView(linearLayoutNewCard12, cardLp());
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
     * 全局背景模糊滑杆（移植自 HyperModifier 的「全局背景模糊」）。
     *
     * <p>100% 是系统原生半径，往下减小、往上加强（上限 200% = 两倍），0% 等于关闭模糊。
     * 用 SeekBar 的整数进度直接承载百分比（progress = 百分比）。
     * 只作用于通知中心 / 控制中心的整页背景，卡片玻璃半径不受影响。
     */
    private void addGlobalBlurSlider(LinearLayout linearLayout) {
        final int min = Constants.MIN_GLOBAL_BLUR_PERCENT;
        final int max = Constants.MAX_GLOBAL_BLUR_PERCENT;
        final int def = Constants.DEFAULT_GLOBAL_BLUR_PERCENT;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(1);
        row.setPadding(0, dp(6), 0, dp(6));

        final TextView label = new TextView(this);
        label.setTextSize(2, 13.0f);
        label.setTextColor(Color.parseColor("#222222"));
        label.setText(globalBlurLabel(readIntPref(Constants.PREFS_GLOBAL_BLUR_PERCENT, def)));

        final SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(max - min);
        seekBar.setProgress(readIntPref(Constants.PREFS_GLOBAL_BLUR_PERCENT, def) - min);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int percent = progress + min;
                label.setText(globalBlurLabel(percent));
                if (fromUser) {
                    // 只在用户拖动时写盘；程序设初值不写，避免一进设置页就改配置。
                    writeBothInt(Constants.PREFS_GLOBAL_BLUR_PERCENT, percent);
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

    /** 滑杆标签：100% 就是系统原生模糊。 */
    private String globalBlurLabel(int percent) {
        if (percent == Constants.DEFAULT_GLOBAL_BLUR_PERCENT) {
            return "全局背景模糊：100%（系统默认）";
        }
        if (percent == 0) {
            return "全局背景模糊：0%（关闭背景模糊）";
        }
        String times = String.format(Locale.US, "%.1f", percent / 100.0f);
        return "全局背景模糊：" + percent + "%（" + times + " 原生）";
    }

    private void addIslandWidthSlider(LinearLayout linearLayout) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(0, dp(6), 0, dp(6));
        final TextView textView = new TextView(this);
        textView.setTextSize(2, 13.0f);
        textView.setTextColor(Color.parseColor("#222222"));
        textView.setText(islandWidthLabel(readIntPref(Constants.PREFS_ISLAND_WIDTH_SCALE, Constants.DEFAULT_ISLAND_WIDTH_SCALE)));
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(150);
        seekBar.setProgress(readIntPref(Constants.PREFS_ISLAND_WIDTH_SCALE, Constants.DEFAULT_ISLAND_WIDTH_SCALE) - 50);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.6
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i, boolean z) {
                int i2 = i + 50;
                textView.setText(SettingsActivity.this.islandWidthLabel(i2));
                if (z) {
                    SettingsActivity.this.writeBothInt(Constants.PREFS_ISLAND_WIDTH_SCALE, i2);
                    SettingsActivity.this.sendReloadBroadcast();
                }
            }
        });
        linearLayout2.addView(textView, mw());
        linearLayout2.addView(seekBar, mw());
        linearLayout.addView(linearLayout2, mw());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String islandWidthLabel(int i) {
        int iIntValue = 0;
        try {
            iIntValue = ((Integer) Class.forName("android.os.SystemProperties").getMethod("getInt", String.class, Integer.TYPE).invoke(null, Constants.PROP_PHYSICAL_DENSITY, 0)).intValue();
        } catch (Throwable unused) {
        }
        int i2 = getResources().getDisplayMetrics().densityDpi;
        if (i == 100) {
            return "岛宽比例：100%（系统官方宽度）";
        }
        if (iIntValue <= 0 || i2 <= 0) {
            return "岛宽比例：" + i + "%";
        }
        // 注意：这里必须用浮点除法，整数相除（440/350）会得 1，补偿恒为 0，标签就变成 +0px。
        int iRound = Math.round(((i - 100) / 100.0f) * 405.0f
                * (((float) iIntValue / i2) - 1.0f));
        return "岛宽比例：" + i + "%（当前屏约 " + (iRound >= 0 ? "+" : "") + iRound + "px）";
    }

    private void addNotifWidthSlider(LinearLayout linearLayout) {
        addNotifWidthSlider(linearLayout, false);
    }

    private void addNotifWidthSlider(LinearLayout linearLayout, final boolean z) {
        final String str = z ? "notif_width_ratio_land" : "notif_width_ratio";
        int i = z ? 71 : 77;
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(0, dp(6), 0, dp(6));
        final TextView textView = new TextView(this);
        textView.setTextSize(2, 13.0f);
        textView.setTextColor(Color.parseColor("#222222"));
        textView.setText(notifWidthLabel(z, readIntPref(str, i)));
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(60);
        seekBar.setProgress(readIntPref(str, i) - 38);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.7
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i2, boolean z2) {
                int i3 = i2 + 38;
                textView.setText(SettingsActivity.this.notifWidthLabel(z, i3));
                if (z2) {
                    SettingsActivity.this.writeBothInt(str, i3);
                    SettingsActivity.this.sendReloadBroadcast();
                }
            }
        });
        linearLayout2.addView(textView, mw());
        linearLayout2.addView(seekBar, mw());
        linearLayout.addView(linearLayout2, mw());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String notifWidthLabel(boolean z, int i) {
        try {
            DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
            int i2 = displayMetrics.widthPixels;
            int i3 = displayMetrics.heightPixels;
            int iMax = z ? Math.max(i2, i3) : Math.min(i2, i3);
            float f = displayMetrics.density;
            int iMax2 = Math.max(Math.min((int) (iMax * (i / 100.0f)), iMax - (((int) (f * 48.0f)) * 2)), (int) (452.0f * f));
            int i4 = iMax > 0 ? (iMax2 * 100) / iMax : 0;
            return (z ? "横屏" : "竖屏") + "屏宽占比 " + i + "%  →  参考 " + iMax2 + "px（占 " + i4 + "%，参考屏宽 " + iMax + "px）";
        } catch (Throwable unused) {
            return (z ? "横屏" : "竖屏") + "屏宽占比 " + i + "%";
        }
    }

    private String notifWidthLabel(int i) {
        return notifWidthLabel(false, i);
    }

    private void addStatusIconMaxSlider(LinearLayout linearLayout) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(0, dp(6), 0, dp(6));
        final TextView textView = new TextView(this);
        textView.setTextSize(2, 13.0f);
        textView.setTextColor(Color.parseColor("#222222"));
        int intPref = readIntPref("status_icon_max", 5);
        if (intPref < 1) {
            intPref = 1;
        }
        if (intPref > 7) {
            intPref = 7;
        }
        textView.setText("最多显示通知图标：" + intPref + " 个");
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(6);
        seekBar.setProgress(intPref - 1);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.8
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i, boolean z) {
                int i2 = i + 1;
                textView.setText("最多显示通知图标：" + i2 + " 个");
                if (z) {
                    SettingsActivity.this.writeBothInt("status_icon_max", i2);
                    SettingsActivity.this.sendReloadBroadcast();
                }
            }
        });
        linearLayout2.addView(textView, mw());
        linearLayout2.addView(seekBar, mw());
        linearLayout.addView(linearLayout2, mw());
    }

    private void addStatusIconDotSlider(LinearLayout linearLayout) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(0, dp(6), 0, dp(6));
        final TextView textView = new TextView(this);
        textView.setTextSize(2, 13.0f);
        textView.setTextColor(Color.parseColor("#222222"));
        int intPref = readIntPref("status_icon_dot_mode", 1);
        if (intPref < 0) {
            intPref = 0;
        }
        if (intPref > 3) {
            intPref = 3;
        }
        textView.setText("溢出圆点：" + dotModeLabel(intPref));
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(3);
        seekBar.setProgress(intPref - 0);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.9
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i, boolean z) {
                int i2 = i + 0;
                textView.setText("溢出圆点：" + SettingsActivity.dotModeLabel(i2));
                if (z) {
                    SettingsActivity.this.writeBothInt("status_icon_dot_mode", i2);
                    SettingsActivity.this.sendReloadBroadcast();
                }
            }
        });
        linearLayout2.addView(textView, mw());
        linearLayout2.addView(seekBar, mw());
        linearLayout.addView(linearLayout2, mw());
    }

    private void addSectionTitle(LinearLayout linearLayout, String str, String str2) {
        TextView textView = new TextView(this);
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
        r7.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.10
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
        arrayList.sort(new Comparator<Sw>() { // from class: com.abel.hyperosglass.os4.SettingsActivity.11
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
        imageButton.setContentDescription("重启作用域");
        imageButton.setOnClickListener(new View.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.12
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SettingsActivity.this.confirmRestartSystemUi();
            }
        });
        return imageButton;
    }

    public void confirmRestartSystemUi() {
        String[] strArr = {"系统界面（状态栏 / 通知中心）", "设置", "超级岛插件", "省电与电池"};
        final String[] strArr2 = {"com.android.systemui", "com.android.settings", "miui.systemui.plugin", "com.miui.powerkeeper"};
        final boolean[] zArr = {true, false, false, false};
        try {
            LinearLayout linearLayout = new LinearLayout(this);
            linearLayout.setOrientation(1);
            int i = (int) (getResources().getDisplayMetrics().density * 16.0f);
            linearLayout.setPadding(i, i, i, 0);
            for (int i2 = 0; i2 < 4; i2++) {
                final int slot = i2;
                CheckBox checkBox = new CheckBox(this);
                checkBox.setText(strArr[i2]);
                checkBox.setChecked(zArr[i2]);
                checkBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.13
                    @Override // android.widget.CompoundButton.OnCheckedChangeListener
                    public void onCheckedChanged(CompoundButton compoundButton, boolean z) {
                        zArr[slot] = z;
                    }
                });
                linearLayout.addView(checkBox);
            }
            new AlertDialog.Builder(this).setTitle("重启作用域").setView(linearLayout).setNegativeButton("取消", (DialogInterface.OnClickListener) null).setPositiveButton("重启", new DialogInterface.OnClickListener() { // from class: com.abel.hyperosglass.os4.SettingsActivity.14
                @Override // android.content.DialogInterface.OnClickListener
                public void onClick(DialogInterface dialogInterface, int i3) {
                    SettingsActivity.this.restartScopes(strArr2, zArr);
                }
            }).show();
        } catch (Throwable th) {
            toast("打开菜单失败：" + th.getMessage());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void restartScopes(String[] strArr, boolean[] zArr) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (int i2 = 0; i2 < strArr.length && i2 < zArr.length; i2++) {
            if (zArr[i2]) {
                sb.append("killall ");
                sb.append(strArr[i2]);
                sb.append("; ");
                i++;
            }
        }
        if (i == 0) {
            toast("没有选中任何作用域");
            return;
        }
        try {
            int iSuCmd = suCmd(sb.toString());
            if (iSuCmd == 0) {
                toast("已重启 " + i + " 个作用域");
            } else {
                toast("重启失败（killall 返回 " + iSuCmd + "，需要 root 授权）");
            }
        } catch (Throwable th) {
            toast("重启失败（需要 root）：" + th.getMessage());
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

    public void openRunningServices() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.RunningServices"));
            startActivity(intent);
        } catch (Throwable unused) {
            toast("无法打开：正在运行的服务");
        }
    }

    public void openAppManage() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.applications.ManageApplications"));
            startActivity(intent);
        } catch (Throwable unused) {
            toast("无法打开：应用管理");
        }
    }

    public void restartSystemUi() {
        try {
            int iSuCmd = suCmd("killall com.android.systemui");
            if (iSuCmd != 0) {
                iSuCmd = suCmd("killall -9 com.android.systemui");
            }
            if (iSuCmd == 0) {
                toast("已重启系统界面");
                return;
            }
            toast("重启失败（killall 返回 " + iSuCmd + "，需要 root 授权）");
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

    public void sendReloadBroadcast() {
        try {
            Intent intent = new Intent(Constants.ACTION_RELOAD_PREFS);
            intent.setPackage("com.android.systemui");
            intent.putExtra("cfg", CfgChannel.fromPrefs(sp()));
            sendBroadcast(intent);
        } catch (Throwable unused) {
        }
    }

    public void exportLog() {
        String str;
        try {
            File file = LogStore.file(this);
            String fully = LogStore.readFully(this);
            if (fully.length() == 0) {
                if (file.exists()) {
                    str = "存在(" + file.length() + "B)";
                } else {
                    str = "不存在";
                }
                String str2 = "日志文件：" + str + "，开关=" + sp().getBoolean("enable_log", false);
                if (sp().getBoolean("enable_log", false)) {
                    toast("日志为空（需重启系统界面并锁屏后再导出）。" + str2);
                    return;
                } else {
                    toast("日志记录为关闭，导出为空。请开启「日志记录」→ 重启系统界面。" + str2);
                    return;
                }
            }
            File externalFilesDir = getExternalFilesDir(null);
            if (externalFilesDir == null) {
                toast("外部存储不可用，无法导出");
                return;
            }
            String str3 = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            File file2 = new File(externalFilesDir, "HyperOSGlass_" + str3 + ".log");
            FileOutputStream fileOutputStream = new FileOutputStream(file2);
            try {
                fileOutputStream.write(fully.getBytes("UTF-8"));
                fileOutputStream.close();
                Uri uri = Uri.parse("content://com.abel.hyperosglass.os4.fileprovider/" + file2.getName());
                Intent intent = new Intent("android.intent.action.SEND");
                intent.setType("text/plain");
                intent.putExtra("android.intent.extra.STREAM", uri);
                intent.putExtra("android.intent.extra.SUBJECT", "HyperOSGlass 日志 " + str3);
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
