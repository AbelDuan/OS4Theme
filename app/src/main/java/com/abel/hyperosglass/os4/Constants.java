package com.abel.hyperosglass.os4;

/* JADX INFO: loaded from: classes.dex */
public final class Constants {
    public static final String ACTION_RELOAD_PREFS = "com.abel.hyperosglass.os4.action.RELOAD_PREFS";
    public static final int AOD_ARR_LEN = 9;
    public static final String AOD_BATTERY_CLASS = "com.android.systemui.statusbar.views.MiuiBatteryMeterView";
    public static final String AOD_COMBINE_CLASS = "com.android.systemui.statusbar.ui.viewmodel.KeyguardStatusBarViewModel$special$$inlined$combine$1$3";
    public static final int AOD_IDX_DOZING = 3;
    public static final int AOD_IDX_FULL_AOD = 6;
    public static final String AOD_KSVC_INJECT_CLASS = "com.android.systemui.statusbar.phone.KeyguardStatusBarViewControllerInject";
    public static final String BLE_TRY_UNLOCK_METHOD = "tryUnlockByBle";
    public static final String BLE_UNLOCK_HELPER_CLASS = "com.android.keyguard.MiuiBleUnlockHelper";
    public static final String BLE_UNLOCK_RES_ENTRY = "miui_keyguard_ble_unlock_succeed_msg";
    public static final String CHANNEL_BLOCKABLE_FIELD = "mBlockable";
    public static final String CHANNEL_IS_BLOCKABLE_METHOD = "isBlockable";
    public static final String CHANNEL_NOTIF_SETTINGS_CLASS = "com.android.settings.notification.ChannelNotificationSettings";
    public static final String CHANNEL_SET_BLOCKABLE_METHOD = "setBlockable";
    public static final boolean DBG_LOG_WIDTH_RES = false;
    public static final boolean DEFAULT_ALLOW_MANAGE_ALL = true;
    public static final boolean DEFAULT_AOD_BATTERY_SYNC = true;
    /** 大封面媒体岛（移植自 HyperModifier 1.6.0「大封面」预设）：默认开。 */
    public static final boolean DEFAULT_BIG_COVER_ISLAND = true;
    /** 媒体卡高度（dp）：保持系统原值，只换内部版式，避免卡片被宿主外框裁切/留边。 */
    public static final int BIG_COVER_ISLAND_HEIGHT_DP = 168;
    public static final int BIG_COVER_MEDIA_HEIGHT_DP = 185;
    public static final boolean DEFAULT_CANCEL_VIBRATE_SCREEN_ON = true;
    public static final boolean DEFAULT_ENABLE_LOG = false;
    public static final boolean DEFAULT_FOCUS_GLASS = true;
    public static final boolean DEFAULT_GLASS_ENABLED = true;
    public static final boolean DEFAULT_HIDE_BT_UNLOCK = true;
    public static final boolean DEFAULT_HIDE_DISMISS_BTN = false;
    public static final boolean DEFAULT_HIDE_LOCK_FOD = false;
    public static final boolean DEFAULT_ISLAND_DPI_FIX = true;
    public static final int DEFAULT_ISLAND_WIDTH_SCALE = 116;
    /** 全局背景模糊百分比：100% = 完全用系统原生半径。 */
    public static final int DEFAULT_GLOBAL_BLUR_PERCENT = 100;
    public static final boolean DEFAULT_KEEP_NOTIF = true;
    public static final boolean DEFAULT_MUTE_SCREEN_ON = true;
    public static final boolean DEFAULT_NOTIF_WIDTH_ENABLE = true;
    public static final int DEFAULT_NOTIF_WIDTH_RATIO = 77;
    public static final int DEFAULT_NOTIF_WIDTH_RATIO_LAND = 71;
    public static final boolean DEFAULT_NO_FOLD_HISTORY = true;
    public static final boolean DEFAULT_PIN_GLASS = false;
    public static final boolean DEFAULT_PREVENT_BATTERY_WHITELIST = true;
    public static final boolean DEFAULT_QS_EDIT_HIDE = true;
    public static final boolean DEFAULT_SINK_ENABLED = false;
    public static final int DEFAULT_STATUS_ICON_DOT_MODE = 1;
    public static final boolean DEFAULT_STATUS_ICON_LIMIT_ENABLE = true;
    public static final int DEFAULT_STATUS_ICON_MAX = 5;
    public static final String ENTRY_SBN_FIELD = "mSbn";
    public static final String EXTRA_CFG = "cfg";
    public static final String FILE_AUTH = "com.abel.hyperosglass.os4.fileprovider";
    public static final String FOD_ANIM_ITEM_MAP_FIELD = "mAnimItemMap";
    public static final int FOD_FLOW_HAS_ENROLLED_INDEX = 6;
    public static final String FOD_GET_FINGER_ICON_RES_METHOD = "getFingerIconResource";
    public static final String FOD_GET_RECOGNIZING_ANIM_METHOD = "getRecognizingAnimItem";
    public static final int FOD_HIDE_RES_ID = 2131230720;
    public static final String FOD_KEYGUARD_AUTHEN_FIELD = "mKeyguardAuthen";
    public static final int FOD_MODE_OFF_LEGACY = 0;
    public static final String FOD_NOTIFICATION_POSITION_FLOW_CLASS = "com.android.keyguard.panel.KeyguardPanelViewController$nsslLockYPosition_delegate$lambda$104$$inlined$combine$1$3";
    public static final String FOD_SHELF_SPACE_FLOW_CLASS = "com.android.systemui.statusbar.notification.stack.domain.interactor.SharedNotificationContainerInteractor$useExtraShelfSpace$1";
    public static final String FOLD_NOTIF_CONTROLLER_CLASS = "com.android.systemui.statusbar.notification.history.FoldNotifControllerImpl";
    public static final String FOLD_NOTIF_REASON_CLASS = "com.android.systemui.statusbar.notification.history.FoldNotifControllerImpl$CreateFoldNotifReason";
    public static final String FOLD_SEND_METHOD = "sendFoldNotification";
    public static final String HUN_DELEGATE_CLASS = "com.miui.systemui.shade.HeadsUpManagerDelegate";
    public static final int HUN_LANDSCAPE_EXTRA_DP = 60;
    public static final String HUN_STATUS_BAR_PADDING = "heads_up_status_bar_padding";
    public static final String KEEP_NOTIF_CLASS = "com.android.systemui.statusbar.notification.interruption.KeyguardNotificationVisibilityProviderImpl";
    public static final String KEEP_NOTIF_METHOD = "shouldHideNotification";
    public static final String KEY_LOG_LINE = "line";
    public static final String KEY_NOTIF_WIDTH_RATIO = "notif_width_ratio";
    public static final String KEY_NOTIF_WIDTH_RATIO_LAND = "notif_width_ratio_land";
    public static final String KEY_STATUS_ICON_DOT_MODE = "status_icon_dot_mode";
    public static final String KEY_STATUS_ICON_MAX = "status_icon_max";
    public static final String LOG_FILE = "hyperos_glass.log";
    public static final long LOG_MAX = 524288;
    public static final String LOG_TAG = "[HyperOSGlass]";
    public static final int MAX_ISLAND_WIDTH_SCALE = 200;
    /** 全局背景模糊上限：200% = 系统半径的两倍。 */
    public static final int MAX_GLOBAL_BLUR_PERCENT = 200;
    public static final int MAX_NOTIF_WIDTH_RATIO = 98;
    public static final int MAX_STATUS_ICON_MAX = 7;
    public static final String MEDIA_ISLAND_ATTACH_METHOD = "attach";
    public static final String MEDIA_ISLAND_BINDER_CLASS = "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewBinderImpl";
    public static final String MEDIA_ISLAND_VIEW_HOLDER_CLASS = "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewHolder";
    public static final String METHOD_APPEND_LOG = "append_log";
    public static final String METHOD_GET_PREFS = "get_prefs";
    public static final int MIN_ISLAND_WIDTH_SCALE = 50;
    public static final int MIN_GLOBAL_BLUR_PERCENT = 0;
    public static final int MIN_NOTIF_WIDTH_RATIO = 38;
    public static final int MIN_STATUS_ICON_MAX = 1;
    public static final String MIUI_GXZW_ANIM_MANAGER_CLASS = "com.miui.keyguard.biometrics.fod.MiuiGxzwAnimManager";
    public static final String MI_GLASS_COMPAT_CLASS = "com.miui.systemui.util.MiGlassCompat";
    public static final String MUTE_ALERT_CLASS = "com.android.systemui.statusbar.notification.policy.MiuiAlertManager";
    public static final String MUTE_ALERT_CONTEXT_FIELD = "mContext";
    public static final String MUTE_ALERT_METHOD = "buzzBeepBlink";
    public static final String NORMAL_GLASS_PARAMS_RES = "notification_glass_params_normal";
    public static final String NOTIF_CHANNEL_CLASS = "android.app.NotificationChannel";
    public static final String NOTIF_DISMISS_VIEW_ID_NAME = "notification_dismiss_view";
    public static final String NOTIF_ENTRY_CLASS = "com.android.systemui.statusbar.notification.collection.NotificationEntry";
    public static final String NOTIF_SETTINGS_CLASS = "com.android.settings.notification.BaseNotificationSettings";
    public static final int NOTIF_WIDTH_MARGIN_DP = 48;
    public static final int NOTIF_WIDTH_MIN_DP = 452;
    public static final int PIN_BACKDROP_BLUR_RADIUS = 80;
    public static final int PIN_BACKDROP_COLOR = -1;
    public static final int PIN_BACKDROP_OPACITY = 10;
    public static final int PIN_DEFAULT_BLUR_RADIUS = 36;
    public static final float PIN_DEFAULT_LUMINANCE = 0.14f;
    public static final int PIN_GLASS_BLEND_MODE = 101;
    public static final int PIN_GLASS_BLUR_MODE = 1;
    public static final int PIN_GLASS_MATERIAL_TYPE = 1;
    public static final int PIN_KEY_GLASS_EXTRA_RADIUS_DP = 6;
    public static final int PIN_KEY_GLASS_VERTICAL_GAP_DP = 16;
    public static final String PIN_LABEL_ID = "klondike_text";
    public static final int PIN_LUMINANCE_INDEX = 4;
    public static final String PIN_MATERIAL_TAG = "hyperosglass.lockscreen.pin.material";
    public static final int PIN_MAX_BACKDROP_BLUR_RADIUS = 120;
    public static final int PIN_MAX_BLUR_RADIUS = 100;
    public static final int PIN_MAX_LARGE_BLUR_RADIUS = 500;
    public static final float PIN_MAX_LUMINANCE = 0.4f;
    public static final String PIN_VIEW_CLASS = "com.android.keyguard.KeyguardPINView";
    public static final String PLUGIN_CREATE_CLASSLOADER_METHOD = "createClassLoader";
    public static final String PLUGIN_FACTORY_CLASS = "com.android.systemui.shared.plugins.PluginInstance$PluginFactory";
    public static final String POWERKEEPER_ADAPTER_CLASS = "com.miui.powerkeeper.utils.CommonAdapter";
    public static final String POWERKEEPER_ADD_WL_METHOD = "addPowerSaveWhitelistApps";
    public static final String POWERKEEPER_PKG = "com.miui.powerkeeper";
    public static final String PREFS = "hyperosglass";
    public static final String PREFS_ALLOW_MANAGE_ALL = "allow_manage_all";
    public static final String PREFS_AOD_BATTERY_SYNC = "aod_battery_sync";
    public static final String PREFS_CANCEL_VIBRATE_SCREEN_ON = "cancel_vibrate_screen_on";
    public static final String PREFS_ENABLE_LOG = "enable_log";
    public static final String PREFS_FOCUS_GLASS = "focus_glass";
    public static final String PREFS_FOD_MODE_LEGACY = "fod_mode";
    public static final String PREFS_GLASS_ENABLED = "glass_enabled";
    /** 大封面媒体岛开关（boolean）。 */
    public static final String PREFS_BIG_COVER_ISLAND = "big_cover_island";
    /** 全局背景模糊百分比（int，0–200，100 = 系统默认）。 */
    public static final String PREFS_GLOBAL_BLUR_PERCENT = "global_blur_percent";
    /** 媒体岛的约束集资源名（超级岛展开面板）。 */
    public static final String XML_MEDIA_ISLAND_NORMAL = "miui_media_session_island_normal";
    /** 普通媒体通知封面内层约束集资源名。 */
    public static final String XML_MEDIA_ALBUM_NORMAL = "miui_media_session_album_normal";
    /** 普通媒体通知（通知中心 / 锁屏）约束集资源名。 */
    public static final String XML_MEDIA_NORMAL = "miui_media_session_normal";
    public static final String PREFS_HIDE_BT_UNLOCK = "hide_bt_unlock";
    public static final String PREFS_HIDE_DISMISS_BTN = "hide_dismiss_btn";
    public static final String PREFS_HIDE_LOCK_FOD = "hide_lock_fod";
    public static final String PREFS_ISLAND_WIDTH_SCALE = "island_width_scale";
    public static final String PREFS_KEEP_NOTIF = "keep_notif";
    public static final String PREFS_MUTE_SCREEN_ON = "mute_screen_on";
    public static final String PREFS_NOTIF_IMPORTANCE = "notif_importance";
    public static final String PREFS_NOTIF_WIDTH_ENABLE = "notif_width_enable";
    public static final String PREFS_NOTIF_WIDTH_RATIO = "notif_width_ratio";
    public static final String PREFS_NOTIF_WIDTH_RATIO_LAND = "notif_width_ratio_land";
    public static final String PREFS_NO_FOLD_HISTORY = "no_fold_history";
    public static final String PREFS_PIN_GLASS = "pin_glass";
    /** 锁屏快捷方式（手电筒 / 相机）柔光玻璃背景，默认开。 */
    public static final String PREFS_SHORTCUT_GLASS = "shortcut_glass";
    public static final boolean DEFAULT_SHORTCUT_GLASS = true;
    /** 数字密码滑动输入，默认开。 */
    public static final String PREFS_PIN_SWIPE = "pin_swipe";
    public static final boolean DEFAULT_PIN_SWIPE = true;
    public static final String PREFS_PREVENT_BATTERY_WHITELIST = "prevent_battery_whitelist";
    /** 全屏息屏（全屏 AOD）修复，移植自 18FoldAOD。 */
    public static final String PREFS_AOD_FIX = "aod_full_fix";
    // ── 省电模式重启保持（v3.9.9）──
    /** 开关：重启后恢复官方省电模式。 */
    public static final String PREFS_POWER_SAVE_PERSIST = "power_save_persist";
    /**
     * 调试开关：写入守卫 + 开机窗口内反复校正（默认关）。
     *
     * <p>正式版只做「开机恢复一次上次档位」，不 hook Settings 写入、不反复顶回；
     * 打开这个开关才会安装 {@code Settings$System/$Global} 的写入守卫，用于定位
     * 「谁在改档位」（日志会打印来源与调用栈）。
     */
    public static final String PREFS_POWER_DEBUG_GUARD = "power_debug_guard";
    public static final boolean DEFAULT_POWER_DEBUG_GUARD = false;
    public static final boolean DEFAULT_POWER_SAVE_PERSIST = true;
    /** 记录「用户最后一次是否要省电」的私有键（写在 Settings.Global，跨重启可靠）。 */
    public static final String KEY_POWER_SAVE_WANT = "hyperosglass_power_save_want";
    /** AOSP 省电模式的开关键。 */
    public static final String SETTING_LOW_POWER = "low_power";
    // ── 电池模式（性能 / 均衡 / 省电 / 超级省电）重启保持（v3.18.3）──
    /**
     * 三个 HyperOS 电源模式键的快照，值形如 {@code "1|0|0"}（perf|balanced|saver）。
     * 存在 Settings.Global，跨重启可靠；由 PowerSavePersist 记录与回写。
     */
    public static final String KEY_POWER_MODE_SNAPSHOT = "hyperosglass_power_mode_snapshot";
    /**
     * 用户最后一次切档的墙钟时间（毫秒，Settings.Global）。
     *
     * <p>写入守卫在「写设置的那个进程」里记录意图，观察者却跑在省电服务进程里，
     * 两个进程的静态变量互不可见，所以用这个键跨进程传递「刚才是用户干的」。
     */
    public static final String KEY_POWER_MODE_AT = "hyperosglass_power_mode_at";
    /** 探针记录（跨重启保留）：格式「HH:mm:ss 内容 @进程 <- 调用栈」，只读观察用。 */
    public static final String KEY_POWER_TRACE = "hyperosglass_power_trace";
    /** 设置-省电与电池-当前模式：性能模式。UI 直接读这个键判断高亮项。 */
    public static final String SETTING_PERF_MODE = "POWER_PERFORMANCE_MODE_OPEN";
    public static final String SETTING_BALANCED_MODE = "POWER_BALANCED_MODE_OPEN";
    public static final String SETTING_SAVE_MODE = "POWER_SAVE_MODE_OPEN";
    public static final String PREFS_QS_EDIT_HIDE = "qs_edit_hide";
    public static final String PREFS_SINK_ENABLED = "sink_enabled";
    public static final String PREFS_STATUS_ICON_DOT_MODE = "status_icon_dot_mode";
    public static final String PREFS_STATUS_ICON_LIMIT_ENABLE = "status_icon_limit_enable";
    public static final String PREFS_STATUS_ICON_MAX = "status_icon_max";
    public static final String PROP_PHYSICAL_DENSITY = "ro.sf.lcd_density";
    public static final String QS_EDIT_CONTROLLER_CLASS = "miui.systemui.controlcenter.panel.main.qs.EditButtonController";
    public static final String SBN_SHOWN_AFTER_UNLOCK_FIELD = "mHasShownAfterUnlock";
    public static final String SETTINGS_PKG = "com.android.settings";
    public static final String STATUS_AUTHORITY = "com.abel.hyperosglass.os4.status";
    public static final String STATUS_URI = "content://com.abel.hyperosglass.os4.status";
    public static final String TARGET_PKG = "com.android.systemui";
    public static final String TARGET_PLUGIN_PKG = "miui.systemui.plugin";
    public static final String TOP_ALIGN_CLASS = "com.android.systemui.statusbar.phone.MiuiKeyguardStatusBarView";
    public static final String TOP_ALIGN_HEADER_CLASS = "com.android.systemui.qs.MiuiNotificationHeaderView";
    public static final String TOP_ALIGN_HEADER_ID = "normal_notification_header_view";
    public static final String TOP_ALIGN_LEFT_ID = "keyguard_status_bar_left_side";
    public static final String TOP_ALIGN_RIGHT_ID = "status_icon_area";
    public static final String TPG_BLUR_COMPAT_CLASS = "miui.systemui.util.MiBlurCompat";
    public static final String TPG_CONFIG_CONTROLLER_CLASS = "com.android.systemui.statusbar.phone.ConfigurationControllerImpl";
    public static final String TPG_DEFAULT_THEME_CONTROLLER_CLASS = "miui.systemui.controlcenter.windowview.MiuiDefaultThemeControllerImpl";
    public static final String TPG_MATERIAL_UTILS_CLASS = "com.miui.systemui.controlcenter.utils.MiuiMaterialUtils";
    public static final String TPG_MIUI_THEME_UTILS_CLASS = "com.miui.utils.MiuiThemeUtils";
    public static final String TPG_THEME_UTILS_CLASS = "miui.systemui.util.ThemeUtils";
    public static final String VERSION = "3.26.0";
    public static final String[] CHANNEL_NOTIF_SETTINGS_CLASSES = {"com.android.settings.notification.app.ChannelNotificationSettings", "com.android.settings.notification.ChannelNotificationSettings"};
    public static final String[] DBG_WIDTH_KEYWORDS = {"header", "carrier", "clock", "date", "shade", "keyguard", "status_bar", "statusbar"};
    public static final String[] NOTIF_WIDTH_RES_NAMES = {"notification_panel_width", "notification_panel_width_lockscreen", "qs_panel_width"};
    public static final String[] HUN_WIDTH_RES_NAMES = {"heads_up_notification_width", "heads_up_notification_min_width", "notification_heads_up_width"};
    public static final String[] BLE_UNLOCK_TEXT_BT = {"蓝牙", "bluetooth"};
    public static final String[] BLE_UNLOCK_TEXT_UNLOCK = {"解锁", "unlock"};
    public static final String[] PIN_KEY_IDS = {"key0", "key1", "key2", "key3", "key4", "key5", "key6", "key7", "key8", "key9"};
    public static final float[] PIN_GLASS_PARAMS = {0.67f, 0.16f, 0.09f, 0.0f, 0.24f, 1.4f, -0.02f, 0.3f, 0.6f, 1.0f, 0.03f, 1.0f, 1.0f, 1.0f, 0.1f, 0.2f, 0.3f, 1.0f, 1.0f, 72.0f, 3.8f, 80.0f, 800.0f, 1.2f, 1.0f, -0.4f, 0.6f, -0.8f, 1.4f, 0.7f, 0.8f, 1.15f, 4.0f, 2.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
    public static final String[] FOCUS_GLASS_CLASSES = {"com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassEffect", "com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassFullAodEffect", "com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassOnKeyguardEffect", "com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassOnKeyguardLightWallPaperEffect"};
    public static final String[] ISLAND_DIMEN_PREFIXES = {"island_", "dynamic_island_"};
    public static final String PREFS_ISLAND_DPI_FIX = "island_dpi_fix";
    public static final String[] ALL_PREF_KEYS = {"glass_enabled", "focus_glass", "aod_battery_sync", "pin_glass", "no_fold_history", "sink_enabled", "keep_notif", "hide_bt_unlock", "mute_screen_on", "cancel_vibrate_screen_on", "allow_manage_all", "hide_lock_fod", "hide_dismiss_btn", "qs_edit_hide", "enable_log", "notif_importance", "notif_width_enable", "status_icon_limit_enable", "prevent_battery_whitelist", PREFS_ISLAND_DPI_FIX, PREFS_BIG_COVER_ISLAND, PREFS_POWER_SAVE_PERSIST, PREFS_POWER_DEBUG_GUARD, PREFS_AOD_FIX, PREFS_SHORTCUT_GLASS, PREFS_PIN_SWIPE};
    public static final boolean[] ALL_PREF_DEFAULTS = {true, true, true, false, true, false, true, true, true, true, true, false, false, true, false, true, true, true, true, true, true, true, false, true, true, true};
}
