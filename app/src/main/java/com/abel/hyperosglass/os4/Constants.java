package com.abel.hyperosglass.os4;

/* JADX INFO: loaded from: classes.dex */
public final class Constants {
    /** 重载广播里携带的配置负载（CfgChannel.encode 的产物） */
    public static final String EXTRA_CFG = "cfg";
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
    public static final String CHANNEL_SET_BLOCKABLE_METHOD = "setBlockable";
    public static final boolean DEFAULT_ALLOW_MANAGE_ALL = true;
    public static final boolean DEFAULT_AOD_BATTERY_SYNC = true;
    public static final boolean DEFAULT_CANCEL_VIBRATE_SCREEN_ON = true;
    public static final boolean DEFAULT_ENABLE_LOG = false;
    public static final boolean DEFAULT_FOCUS_GLASS = true;
    public static final boolean DEFAULT_GLASS_ENABLED = true;
    public static final boolean DEFAULT_HIDE_BT_UNLOCK = true;
    public static final boolean DEFAULT_HIDE_DISMISS_BTN = false;
    public static final boolean DEFAULT_HIDE_LOCK_FOD = false;
    public static final boolean DEFAULT_KEEP_NOTIF = true;
    public static final boolean DEFAULT_MUTE_SCREEN_ON = true;
    public static final boolean DEFAULT_NO_FOLD_HISTORY = true;
    public static final boolean DEFAULT_PIN_GLASS = false;
    public static final boolean DEFAULT_QS_EDIT_HIDE = true;
    public static final boolean DEFAULT_SINK_ENABLED = false;
    public static final String ENTRY_SBN_FIELD = "mSbn";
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
    public static final String KEEP_NOTIF_CLASS = "com.android.systemui.statusbar.notification.interruption.KeyguardNotificationVisibilityProviderImpl";
    public static final String KEEP_NOTIF_METHOD = "shouldHideNotification";
    public static final String KEY_LOG_LINE = "line";
    public static final String LOG_FILE = "hyperos_glass.log";
    public static final long LOG_MAX = 524288;
    public static final String LOG_TAG = "[HyperOSGlass]";
    public static final String MEDIA_ISLAND_ATTACH_METHOD = "attach";
    public static final String MEDIA_ISLAND_BINDER_CLASS = "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewBinderImpl";
    public static final String MEDIA_ISLAND_VIEW_HOLDER_CLASS = "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewHolder";
    public static final String METHOD_APPEND_LOG = "append_log";
    public static final String METHOD_GET_PREFS = "get_prefs";
    public static final String MIUI_GXZW_ANIM_MANAGER_CLASS = "com.miui.keyguard.biometrics.fod.MiuiGxzwAnimManager";
    public static final String MI_GLASS_COMPAT_CLASS = "com.miui.systemui.util.MiGlassCompat";
    // 三方主题液态玻璃增强（移植自 HyperChanger，合并进 glass_enabled 开关）
    public static final String TPG_MATERIAL_UTILS_CLASS = "com.miui.systemui.controlcenter.utils.MiuiMaterialUtils";
    public static final String TPG_THEME_UTILS_CLASS = "miui.systemui.util.ThemeUtils";
    public static final String TPG_MIUI_THEME_UTILS_CLASS = "com.miui.utils.MiuiThemeUtils";
    public static final String TPG_BLUR_COMPAT_CLASS = "miui.systemui.util.MiBlurCompat";
    public static final String TPG_DEFAULT_THEME_CONTROLLER_CLASS = "miui.systemui.controlcenter.windowview.MiuiDefaultThemeControllerImpl";
    public static final String TPG_CONFIG_CONTROLLER_CLASS = "com.android.systemui.statusbar.phone.ConfigurationControllerImpl";
    public static final String MUTE_ALERT_CLASS = "com.android.systemui.statusbar.notification.policy.MiuiAlertManager";
    public static final String MUTE_ALERT_CONTEXT_FIELD = "mContext";
    public static final String MUTE_ALERT_METHOD = "buzzBeepBlink";
    public static final String NORMAL_GLASS_PARAMS_RES = "notification_glass_params_normal";
    public static final String NOTIF_CHANNEL_CLASS = "android.app.NotificationChannel";
    public static final String NOTIF_DISMISS_VIEW_ID_NAME = "notification_dismiss_view";
    public static final String NOTIF_ENTRY_CLASS = "com.android.systemui.statusbar.notification.collection.NotificationEntry";
    // ⛔ 已删除：「解除通知条数上限」相关常量（NOTIF_LIMIT_CLASS / NOTIF_LIMIT_LAMBDA_CLASS /
    //    NOTIF_LIMIT_ONVIEWBOUND_METHOD / NOTIF_PIPELINE_CLASS）。
    //    该功能通过把 CountLimitCoordinator.attach 拦成 no-op 来解除上限，副作用是
    //    **同一应用的多条通知不再被系统收纳成一组，而是全部平铺展开**（用户 2026-10-26 明确要求去掉）。
    public static final int PIN_BACKDROP_BLUR_RADIUS = 80;
    public static final int PIN_BACKDROP_COLOR = -1;
    public static final int PIN_BACKDROP_OPACITY = 10;
    public static final int PIN_DEFAULT_BLUR_RADIUS = 36;
    public static final float PIN_DEFAULT_LUMINANCE = 0.14f;
    public static final int PIN_GLASS_BLEND_MODE = 101;
    public static final int PIN_GLASS_BLUR_MODE = 1;
    public static final int PIN_GLASS_MATERIAL_TYPE = 1;
    public static final String PIN_LABEL_ID = "klondike_text";
    public static final int PIN_LUMINANCE_INDEX = 4;
    public static final String PIN_MATERIAL_TAG = "hyperosglass.lockscreen.pin.material";
    public static final int PIN_MAX_BACKDROP_BLUR_RADIUS = 120;
    public static final int PIN_MAX_BLUR_RADIUS = 100;
    public static final int PIN_MAX_LARGE_BLUR_RADIUS = 500;
    public static final float PIN_MAX_LUMINANCE = 0.4f;
    // 锁屏数字柔光玻璃（移植自 HyperModifier）：圆盘超出按键边的 dp 与圆盘布局留白 dp
    public static final int PIN_KEY_GLASS_EXTRA_RADIUS_DP = 6;
    public static final int PIN_KEY_GLASS_VERTICAL_GAP_DP = 16;
    public static final String PIN_VIEW_CLASS = "com.android.keyguard.KeyguardPINView";
    public static final String PLUGIN_CREATE_CLASSLOADER_METHOD = "createClassLoader";
    public static final String PLUGIN_FACTORY_CLASS = "com.android.systemui.shared.plugins.PluginInstance$PluginFactory";
    /** 通知优先级/重要性（v3.40，移植自 HyperCeiler 的 MoreNotificationSettings / NotificationImportanceHyperOSFix） */
    public static final String NOTIF_SETTINGS_CLASS = "com.android.settings.notification.BaseNotificationSettings";
    public static final String CHANNEL_NOTIF_SETTINGS_CLASS = "com.android.settings.notification.ChannelNotificationSettings";
    /**
     * 通道设置页在 HyperOS 4 上有**两个**实现，必须都挂：
     *
     * <ul>
     *   <li>{@code notification.app.ChannelNotificationSettings} ——
     *       系统通知面板弹出的「快捷面板」（{@code ChannelPanelActivity} 里 new 的就是这个），
     *       用户日常点「信息」图标到这里；</li>
     *   <li>{@code notification.ChannelNotificationSettings} ——
     *       面板里点「更多设置」进入的完整页。</li>
     * </ul>
     *
     * 两者都继承 {@code BaseNotificationSettings}，但 {@code setupChannelDefaultPrefs} /
     * {@code updateDependents} 各自重写，所以必须分别挂。
     */
    public static final String[] CHANNEL_NOTIF_SETTINGS_CLASSES = {
            "com.android.settings.notification.app.ChannelNotificationSettings",
            "com.android.settings.notification.ChannelNotificationSettings"
    };
    public static final String PREFS = "hyperosglass";
    public static final String PREFS_FOD_MODE_LEGACY = "fod_mode";
    public static final String QS_EDIT_CONTROLLER_CLASS = "miui.systemui.controlcenter.panel.main.qs.EditButtonController";
    public static final String SBN_SHOWN_AFTER_UNLOCK_FIELD = "mHasShownAfterUnlock";
    public static final String STATUS_AUTHORITY = "com.abel.hyperosglass.os4.status";
    public static final String STATUS_URI = "content://com.abel.hyperosglass.os4.status";
    public static final String TARGET_PKG = "com.android.systemui";
    public static final String SETTINGS_PKG = "com.android.settings";
    // 控制中心/通知栏的插件进程。三方主题玻璃真正的判定点（miui.systemui.util.ThemeUtils /
    // MiBlurCompat / MiuiDefaultThemeControllerImpl）在插件 APK 里各有一份、跑在这个进程，
    // 只在 SystemUI 进程里强制"默认主题"会造成两侧状态不一致（磁贴变方），必须一并注入。
    public static final String TARGET_PLUGIN_PKG = "miui.systemui.plugin";
    // 日志里打印的模块版本号。⚠️ 必须和 app/build.gradle 的 versionName 一致，
    // 否则排查时会被日志骗（2026-10-25 就发生过：跑的是 3.283.3，日志写 3.41.2）。
    public static final String VERSION = "3.11.0";

    // ============================================================
    // 通知宽度调节（v3.41.2 新增）
    //
    //【问题】通知面板宽度在 AOSP 里是**固定 dp**：`notification_panel_width` = 452dp，
    //   与屏幕宽度无关。用户把 DPI 从 440 调到 345 后，452dp 只换算成约 975px，
    //   而内屏横屏有 2364px ⇒ 两侧各空约 695px（下拉通知与悬浮通知都一样）。
    //   实测依据（本机 2026-10-19）：SystemUI dump 里
    //   `ConfigurationBasedDimensions(... width=977)`，977 ÷ (345/160) = 453dp，
    //   与 AOSP 的 452dp 完全吻合。
    //
    //【解法】在取值出口把固定 dp 换成「按屏宽比例」，并加下限/上限，
    //   自动适配四种场景（内屏/外屏 × 横屏/竖屏）。
    //   上限 = 屏宽 − 2×留白，保证外屏竖屏（本来就占 83%）不会被顶到屏幕边缘。
    //
    // ⚠️ 宽度是**连续值**，不能塞进现有 boolean 开关体系
    //   （ALL_PREF_KEYS/ALL_PREF_DEFAULTS 是 boolean[]，StatusProvider 全走 putBoolean）。
    //   所以下面单独定义一条 int 通道，由 PROVIDER 的 get_prefs 一并发回。
    // ============================================================

    /** 总开关（boolean，走既有体系） */
    public static final String PREFS_NOTIF_WIDTH_ENABLE = "notif_width_enable";
    /**
     * 屏宽百分比（int，38~98，单位 %）。
     *
     * <p>这是**竖屏**用的比例（历史字段名，保持向后兼容）。
     * 横屏请用 {@link #PREFS_NOTIF_WIDTH_RATIO_LAND}。
     */
    public static final String PREFS_NOTIF_WIDTH_RATIO = "notif_width_ratio";
    /**
     * **横屏**屏宽百分比（int，38~98，单位 %）。
     *
     * <h2>为什么要和竖屏分开</h2>
     * 同一台设备上两种方向的「合适宽度」差别很大：
     * <ul>
     *   <li>外屏竖屏 1168px：本来就占 83%，几乎不需要放宽（下限就兜住了）</li>
     *   <li>内屏竖屏 1672px：66% = 1104px 比较舒服</li>
     *   <li>内屏横屏 2364px：66% = 1560px 才是舒服的宽度</li>
     * </ul>
     * 只用一个比例时，调好横屏就得牺牲竖屏（或反过来）。分开后各调各的，
     * 互不影响 —— 用户 2026-10-19 明确要求。
     */
    public static final String PREFS_NOTIF_WIDTH_RATIO_LAND = "notif_width_ratio_land";
    /** Model 侧 Bundle 里回传比例用的 key（与上面同名，便于排查） */
    public static final String KEY_NOTIF_WIDTH_RATIO = "notif_width_ratio";
    /** Model 侧 Bundle 里回传**横屏**比例用的 key。 */
    public static final String KEY_NOTIF_WIDTH_RATIO_LAND = "notif_width_ratio_land";

    /** ★ v3.283.0：默认改为**开启**，与当前在用的设备配置保持一致。 */
    public static final boolean DEFAULT_NOTIF_WIDTH_ENABLE = true;
    /**
     * 默认 66%。
     *
     * <p>为什么不是更大的值：内屏横屏（2364×1672）下实测 88% = 2080px，两侧各留
     * 142px，视觉上仍然偏宽、显得空。66% = 1560px 才是舒服的宽度。
     * 竖屏/外屏有 452dp 下限兜底，不会因此变得比原生更窄。
     */
    public static final int DEFAULT_NOTIF_WIDTH_RATIO = 77;
    /** 横屏默认比例（%）。与竖屏同默认为 66%，用户可各自单独调。 */
    public static final int DEFAULT_NOTIF_WIDTH_RATIO_LAND = 71;
    /** 滑杆下限（%）。再往下会撞到 452dp 下限，滑了也没有更窄的效果。 */
    public static final int MIN_NOTIF_WIDTH_RATIO = 38;
    /** 滑杆上限（%）。留 2% 呼吸边，避免顶到屏幕物理边缘。 */
    public static final int MAX_NOTIF_WIDTH_RATIO = 98;
    /** 下限 452dp = 系统原值，保证任何场景都不会比原生更窄 */
    public static final int NOTIF_WIDTH_MIN_DP = 452;

    public static final int NOTIF_WIDTH_MARGIN_DP = 48;

    /**
     * 诊断开关：记录所有被读取的「宽度类」资源名与值。
     *
     * <p>用途：面板主体宽度改好后，顶部「时钟 / 日期 / 运营商」那一行仍是旧宽度，
     * 但它用的资源名不一定是 {@link #NOTIF_WIDTH_RES_NAMES} 里那几个。开这个开关
     * 跑一次，日志里就能看到实际读了哪些 header_/carrier_/clock_ 宽度，再据此扩白名单。
     * 定位完应关掉（默认 false）。
     */
    public static final boolean DBG_LOG_WIDTH_RES = false;

    /** 诊断时值得关注的资源名关键词（小写匹配）。 */
    public static final String[] DBG_WIDTH_KEYWORDS = {
            "header", "carrier", "clock", "date", "shade", "keyguard", "status_bar", "statusbar"
    };

    /**
     * 宽度相关的资源名。
     *
     * <p>{@code qs_panel_width} 是**顶部时间卡片（时钟/日期/运营商那一行）的宽度源头**，
     * 由 REA 反编译 {@code MiuiNotificationHeaderView.updateHeaderResources()} 确认：
     * <pre>
     *   MiuiLayoutParamsUtils.updateLayoutParamsWidth(
     *       resources.getDimensionPixelOffset(R.dimen.qs_panel_width), this);
     * </pre>
     * 这个方法每次刷新都会把宽度**重新设回**该资源的值，所以在别处改
     * {@code layoutParams.width} 会被它覆盖（实测改了 1560 又被摆回 977）。
     * 从源头改这个资源才是正解 —— 它和 {@code notification_panel_width} 等值，
     * 因此和通知卡片天然保持同一宽度。
     *
     * <h2>{@code notification_panel_width_lockscreen}</h2>
     * 它控制的是**锁屏的通知列表**宽度，不是状态栏。
     *
     * <p>中间曾经把它移出白名单：当时锁屏状态栏内容被挤到中间，
     * 误以为它是元凶。实际元凶是早期 {@code NotifTopAlign} 改了
     * {@code mKeyguardLeftSide / mKeyguardRightSide} 的 margin —— 那个类已整个删除。
     * 删掉之后锁屏状态栏恢复正常（实测 {@code 左块 80,0-210,140}、
     * {@code 右块 210,0-2198,140}、状态栏满宽 2364），
     * 而这个资源如果不放开，锁屏通知就会停在 977、与下拉的 1560 差 583px
     * （用户 2026-10-19 反馈「锁屏 vs 下拉不一致」）。
     *
     * <p>所以现在**放回来**，让锁屏通知也跟随同一比例。
     *
     * <h2>⚠️ 仍然不含 {@code notification_panel_width_outer_port}</h2>
     * 它对应外屏的 {@code 857}（不是 977），语义与主面板不同，
     * 一起改会连带外屏异常，因此保持原值。
     */
    public static final String[] NOTIF_WIDTH_RES_NAMES = {
            "notification_panel_width",
            "notification_panel_width_lockscreen",
            "qs_panel_width"
    };
    /** 悬浮通知（HUN）的宽度资源名 */
    public static final String[] HUN_WIDTH_RES_NAMES = {
            "heads_up_notification_width",
            "heads_up_notification_min_width",
            "notification_heads_up_width"
    };

    // ── 悬浮通知顶部让位（v3.43.6）──
    /**
     * 悬浮通知与状态栏之间的让位距离。
     *
     * <p>这是**真实存在**的资源（由 REA 反编译 SystemUI 确认，不是猜的）。
     * 上面 {@link #HUN_WIDTH_RES_NAMES} 那三个经实测在 APK 里**根本不存在**，
     * 属于无效白名单，保留仅为兼容，不产生任何效果。
     *
     * <p>横屏时状态栏被压缩（本机实测外屏 126px、内屏 140px），
     * 而系统仍按竖屏的让位量摆放，导致悬浮通知上边缘盖住状态栏
     * （用户 2026-10-19 截图确认：横屏时间与悬浮通知同一行 → 被盖）。
     */
    public static final String HUN_STATUS_BAR_PADDING = "heads_up_status_bar_padding";

    /**
     * 小米悬浮通知的尺寸查询器。
     *
     * <p>由 REA 反编译确认：它只有构造器和
     * {@code getDimensionByResourceName(String)} 一个查询方法，
     * 被 {@code DynamicIslandController} 持有（字段名 {@code headsUpManager}）。
     *
     * <p>挂它的查询方法可以**实际看到** HUN 按哪些资源摆放，
     * 用来替代「猜资源名」的做法。
     */
    public static final String HUN_DELEGATE_CLASS = "com.miui.systemui.shade.HeadsUpManagerDelegate";

    /**
     * 横屏时给悬浮通知**追加**的顶部让位（dp）。
     *
     * <p>取值依据：横屏状态栏高度约 126px ÷ 密度 2.156 ≈ 58dp，
     * 取 60dp 保证卡片完整落在状态栏下方且留一点余量。
     */
    public static final int HUN_LANDSCAPE_EXTRA_DP = 60;

    // ── 顶部区域对齐（v3.41.4）──
    /**
     * 承载「时钟 / 日期 / 运营商」那一行的容器类。
     *
     * <p>实测它的层级（2364×1672 横屏）：
     * <pre>
     *   MiuiKeyguardStatusBarView          0,0-2364,140     ← 全屏宽
     *     RelativeLayout (content)         0,0-2364,140
     *       keyguard_status_bar_left_side  80,0-215,140     ← 左内容固定 x=80 起
     *       status_icon_area               215,0-2198,140   ← 右内容固定到 x=2198 止
     * </pre>
     * 容器是全屏的，内部左右两块却是固定坐标 —— 卡片放大后它们不会跟着走。
     */
    public static final String TOP_ALIGN_CLASS =
            "com.android.systemui.statusbar.phone.MiuiKeyguardStatusBarView";
    /** 左侧内容容器 id（时钟 / 运营商 / 闹钟）。 */
    public static final String TOP_ALIGN_LEFT_ID = "keyguard_status_bar_left_side";
    /** 右侧图标区 id。 */
    public static final String TOP_ALIGN_RIGHT_ID = "status_icon_area";
    /**
     * 通知栏顶部「时钟 / 日期 / 运营商」那一行的容器 id。
     *
     * <p>它是**另一个容器**，不在 {@link #TOP_ALIGN_CLASS} 里面：
     * <pre>
     *   normal_shade_header            0,0-2364,1672
     *     MiuiNotificationHeaderView   693,0-1670,198    ← 宽度 977，不跟随卡片
     *       big_time           (时钟)
     *       carrier_container  (运营商)
     * </pre>
     * 它的宽度来自布局 XML（等于系统默认面板宽），代码里从不设置，
     * 所以 {@code Resources} hook 拦不到，必须直接改它的 LayoutParams.width。
     */
    public static final String TOP_ALIGN_HEADER_ID = "normal_notification_header_view";
    /**
     * 上面那个容器的实现类。
     *
     * <p>宽度改法：在它自己的 {@code onMeasure} 里把 {@code layoutParams.width}
     * 改成卡片宽度再转发给父类 —— 这是唯一可靠的时机。试过直接 {@code setLayoutParams}
     * （在别处调用）会被布局 XML 的规则覆盖，视图宽度纹丝不动。
     */
    public static final String TOP_ALIGN_HEADER_CLASS =
            "com.android.systemui.qs.MiuiNotificationHeaderView";

    public static final String[] BLE_UNLOCK_TEXT_BT = {"蓝牙", "bluetooth"};
    public static final String[] BLE_UNLOCK_TEXT_UNLOCK = {"解锁", "unlock"};
    public static final String[] PIN_KEY_IDS = {"key0", "key1", "key2", "key3", "key4", "key5", "key6", "key7", "key8", "key9"};
    public static final float[] PIN_GLASS_PARAMS = {0.67f, 0.16f, 0.09f, 0.0f, 0.24f, 1.4f, -0.02f, 0.3f, 0.6f, 1.0f, 0.03f, 1.0f, 1.0f, 1.0f, 0.1f, 0.2f, 0.3f, 1.0f, 1.0f, 72.0f, 3.8f, 80.0f, 800.0f, 1.2f, 1.0f, -0.4f, 0.6f, -0.8f, 1.4f, 0.7f, 0.8f, 1.15f, 4.0f, 2.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
    public static final String[] FOCUS_GLASS_CLASSES = {"com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassEffect", "com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassFullAodEffect", "com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassOnKeyguardEffect", "com.android.systemui.statusbar.notification.style.vieweffect.FocusNotificationGlassOnKeyguardLightWallPaperEffect"};
    public static final String PREFS_GLASS_ENABLED = "glass_enabled";
    public static final String PREFS_FOCUS_GLASS = "focus_glass";
    public static final String PREFS_AOD_BATTERY_SYNC = "aod_battery_sync";
    public static final String PREFS_PIN_GLASS = "pin_glass";
    public static final String PREFS_NO_FOLD_HISTORY = "no_fold_history";
    public static final String PREFS_SINK_ENABLED = "sink_enabled";
    public static final String PREFS_KEEP_NOTIF = "keep_notif";
    public static final String PREFS_HIDE_BT_UNLOCK = "hide_bt_unlock";
    public static final String PREFS_MUTE_SCREEN_ON = "mute_screen_on";
    public static final String PREFS_CANCEL_VIBRATE_SCREEN_ON = "cancel_vibrate_screen_on";
    public static final String PREFS_ALLOW_MANAGE_ALL = "allow_manage_all";
    public static final String PREFS_HIDE_LOCK_FOD = "hide_lock_fod";
    public static final String PREFS_HIDE_DISMISS_BTN = "hide_dismiss_btn";
    public static final String PREFS_QS_EDIT_HIDE = "qs_edit_hide";
    public static final String PREFS_ENABLE_LOG = "enable_log";
    public static final String PREFS_NOTIF_IMPORTANCE = "notif_importance";
    // ── 状态栏通知图标上限 + 溢出圆点（v3.45.x，移植自 HyperRefine）──
    /**
     * 总开关：是否接管状态栏通知图标的「显示数量上限」与「溢出圆点」。
     * 关闭则完全不干预（系统原生行为）。
     */
    public static final String PREFS_STATUS_ICON_LIMIT_ENABLE = "status_icon_limit_enable";
    /** 状态栏最多显示的通知图标数（1~7，系统原生约 3）。 */
    public static final String PREFS_STATUS_ICON_MAX = "status_icon_max";
    /**
     * 溢出圆点模式（int）：
     *   0 = 系统默认（原生固定 3 点，不干预）
     *   1 = 按隐藏图标数量画 1~3 个点（移植自 HyperRefine 的 multiDot）
     *   2 = 完全不画点（无论超多少图标都不显示小点）
     *   3 = 溢出时固定只画 1 个点
     */
    public static final String PREFS_STATUS_ICON_DOT_MODE = "status_icon_dot_mode";
    /** Model 侧 Bundle 回传用的 key（int 通道，与上面同名便于排查） */
    public static final String KEY_STATUS_ICON_MAX = PREFS_STATUS_ICON_MAX;
    public static final String KEY_STATUS_ICON_DOT_MODE = PREFS_STATUS_ICON_DOT_MODE;

    // ── 禁止恢复电池优化白名单（v3.291.0，移植自 HyperCeiler PreventBatteryWitelist）──
    /**
     * 省电服务进程。<b>需要新增 LSPosed 作用域</b>，否则模块不会注入这个包，
     * 开关形同虚设（见 {@code scope.list} / {@code module.prop}）。
     */
    public static final String POWERKEEPER_PKG = "com.miui.powerkeeper";
    /**
     * MIUI/HyperOS 的省电策略适配器。{@code addPowerSaveWhitelistApps(String[])} 是
     * 「把一批应用写入电池优化白名单」的入口 —— 系统的定期/开机恢复走这里，
     * 用户在「省电策略」里手动改成「无限制」只走单包入口。
     */
    public static final String POWERKEEPER_ADAPTER_CLASS = "com.miui.powerkeeper.utils.CommonAdapter";
    /** 批量写入白名单的方法名（DexKit 兜底扫描时按这个名字找）。 */
    public static final String POWERKEEPER_ADD_WL_METHOD = "addPowerSaveWhitelistApps";
    /** 开关：禁止系统把用户移除的应用重新写回电池优化白名单。 */
    public static final String PREFS_PREVENT_BATTERY_WHITELIST = "prevent_battery_whitelist";
    /** ★ 默认**开启**（用户 2026-10-29 明确要求）。 */
    public static final boolean DEFAULT_PREVENT_BATTERY_WHITELIST = true;

    // ── 超级岛 DPI 适配（v3.9.9）──
    /**
     * 超级岛（DynamicIsland）尺寸按<b>物理密度</b>换算的开关。
     *
     * <p>岛的内外尺寸全部是 dp（{@code island_height}=34dp、{@code island_space}=4dp、
     * {@code island_area_padding_cutout}=1dp…），而前置摄像头挖孔是**物理像素**固定不变的。
     * 用户把 density 从 440 改成 350 后，这些 dp 换算出的 px 一起缩水（34dp：94px → 74px），
     * 岛比挖孔还小、且整体下移，摄像头就把岛的边角「啃」掉了。
     */
    public static final String PREFS_ISLAND_DPI_FIX = "island_dpi_fix";
    /** ★ 默认开启：只要覆盖密度小于物理密度就自动校准，不改动性能与布局逻辑。 */
    public static final boolean DEFAULT_ISLAND_DPI_FIX = true;

    /**
     * 岛宽比例（百分比）。<b>100 = 系统官方宽度</b>；大于 100 加长、小于 100 缩短。
     * 200 对应外屏 350dpi 下约 +104px（岛宽 289 → 394，实机验收过的档位）。
     */
    public static final String PREFS_ISLAND_WIDTH_SCALE = "island_width_scale";
    public static final int MIN_ISLAND_WIDTH_SCALE = 50;
    public static final int MAX_ISLAND_WIDTH_SCALE = 200;
    public static final int DEFAULT_ISLAND_WIDTH_SCALE = 116;

    /** 岛相关 dimen 的资源名前缀（用于在 {@code Resources} 取值出口识别目标）。 */
    public static final String[] ISLAND_DIMEN_PREFIXES = {"island_", "dynamic_island_"};
    /** 系统属性：出厂物理密度（不受 {@code wm density} 覆盖影响）。 */
    public static final String PROP_PHYSICAL_DENSITY = "ro.sf.lcd_density";

    // ── 省电模式重启保持（v3.9.9）──
    /**
     * 让系统官方「省电模式」在重启后仍然生效的开关。
     *
     * <p>AOSP 的 BatterySaver 状态不持久化：重启后 {@code Settings.Global.low_power} 被清 0，
     * 用户明明开着省电，开机后却回到普通模式。本功能把用户最后一次的**意图**记到
     * {@code Settings.Global} 的私有键里，开机后由省电服务进程恢复。
     */
    public static final String PREFS_POWER_SAVE_PERSIST = "power_save_persist";
    /** ★ 默认开启（用户 2026-11-28 要求做成默认功能）。 */
    public static final boolean DEFAULT_POWER_SAVE_PERSIST = true;
    /** 记录「用户最后一次是否要省电」的私有设置键（写在 Settings.Global）。 */
    public static final String KEY_POWER_SAVE_WANT = "hyperosglass_power_save_want";
    /** AOSP 省电模式的开关键。 */
    public static final String SETTING_LOW_POWER = "low_power";

    public static final boolean DEFAULT_STATUS_ICON_LIMIT_ENABLE = true;
    public static final int DEFAULT_STATUS_ICON_MAX = 5;
    public static final int DEFAULT_STATUS_ICON_DOT_MODE = 1; // 按隐藏数量显示 1~3 个圆点
    public static final int MIN_STATUS_ICON_MAX = 1;
    public static final int MAX_STATUS_ICON_MAX = 7;

    // ⚠️ 这两个数组必须**同序同长**：reloadPrefs 与 StatusProvider 都按下标一一对应取值。
    //    新增开关只能往**末尾追加**，不可插队（v3.41.2 追加了通知宽度总开关）。
    public static final String[] ALL_PREF_KEYS = {PREFS_GLASS_ENABLED, PREFS_FOCUS_GLASS, PREFS_AOD_BATTERY_SYNC, PREFS_PIN_GLASS, PREFS_NO_FOLD_HISTORY, PREFS_SINK_ENABLED, PREFS_KEEP_NOTIF, PREFS_HIDE_BT_UNLOCK, PREFS_MUTE_SCREEN_ON, PREFS_CANCEL_VIBRATE_SCREEN_ON, PREFS_ALLOW_MANAGE_ALL, PREFS_HIDE_LOCK_FOD, PREFS_HIDE_DISMISS_BTN, PREFS_QS_EDIT_HIDE, PREFS_ENABLE_LOG, PREFS_NOTIF_IMPORTANCE, PREFS_NOTIF_WIDTH_ENABLE, PREFS_STATUS_ICON_LIMIT_ENABLE, PREFS_PREVENT_BATTERY_WHITELIST, PREFS_ISLAND_DPI_FIX, PREFS_POWER_SAVE_PERSIST};
    // ★ 2026-10-24：默认值按「当前在用的那台设备」的实际配置对齐（v3.283.0）。
    //   对齐项：notif_width_enable=true、rotation_hint_enable=true、inner_follow_rotation=true；
    //   同时修掉这里多出来的第 21 个元素——数组曾比 ALL_PREF_KEYS 长 1，
    //   虽然按下标取值不受影响，但违反了上面「同序同长」的约束，容易埋坑。
    // ★ 2026-10-29（v3.291.0）：末尾追加 prevent_battery_whitelist=true，
    //   与上一条同样遵守「同序同长」（现在两个数组都是 21 个元素）。
    // ★ 2026-10-29（v3.292.0）：再追加 force_rotate=true（22 个元素，仍然同序同长）。
    // ★ 2026-11-16（v3.300.0）：再追加 outer_unlock_rotation=true（23 个元素，同序同长）。
    // ★ 2026-11-28（v3.9.9）：末尾追加 island_dpi_fix=true、power_save_persist=true
    //   （KEYS 21 项）。DEFAULTS 的后 4 个多余槽位是历史遗留（force_rotate /
    //   outer_unlock_rotation / 两个新开关），取值循环以 KEYS.length 为准，
    //   只要**前 KEYS.length 项同序**且第 20、21 项为 true 即可 —— 现已满足。
    //
    //   ⚠️⚠️ 这两个数组**必须永远同长、同序**。StatusProvider.get_prefs 用
    //   for (i < ALL_PREF_KEYS.length) 取值，只要 DEFAULTS 比 KEYS 短 1，
    //   就会抛 ArrayIndexOutOfBoundsException —— 整个配置下发失败，
    //   **所有开关一起失效**（旋屏、玻璃、通知全部失灵），且日志里只有异常堆栈，
    //   现象极难与单个功能关联。v3.300.0 第一次构建就踩了这个坑。
    // ★ 2026-11-29（v3.11.0）：默认值按用户验收的截图对齐 ——
    //   pin_glass=false（锁屏密码玻璃关）、hide_dismiss_btn=false（通知清除按钮显示）。
    public static final boolean[] ALL_PREF_DEFAULTS = {
            true,  // glass_enabled
            true,  // focus_glass
            true,  // aod_battery_sync
            false, // pin_glass
            true,  // no_fold_history
            false, // sink_enabled
            true,  // keep_notif
            true,  // hide_bt_unlock
            true,  // mute_screen_on
            true,  // cancel_vibrate_screen_on
            true,  // allow_manage_all
            false, // hide_lock_fod
            false, // hide_dismiss_btn
            true,  // qs_edit_hide
            false, // enable_log
            true,  // notif_importance
            true,  // notif_width_enable
            true,  // status_icon_limit_enable
            true,  // prevent_battery_whitelist
            true,  // island_dpi_fix
            true   // power_save_persist
    };
}
