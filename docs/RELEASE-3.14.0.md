# OS4Themer v3.14.0 — 移植 HyperModifier 两个功能

日期：2026-11-30。来源：https://github.com/AritxOnly/HyperModifier（master，GPL-3.0）中的
「大封面媒体通知（超级岛）」与「全局背景模糊」。本模块 GPL-3.0，与来源兼容。

## 一、大封面媒体通知超级岛（默认开）

设置页「超级岛」卡片新增开关 **大封面媒体通知（超级岛）**，默认开。

实现（`BigCoverIsland.java` + `MediaConstrain.java`）：

- 在 `androidx.constraintlayout.widget.ConstraintSet.load(Context,int)` 之后，识别
  超级岛的约束集 `miui_media_session_island_normal` 与普通媒体的 `miui_media_session_normal` /
  `miui_media_session_album_normal`（运行期按资源名解析，兜底 0x7f180018），
  用移植自 HyperModifier 的「大封面」约束覆盖几何（2026-11-30 调整：岛与通知统一用 132dp 卡、
  108dp 封面、三键的版式，原来的 144dp/72dp 五键版式观感不够「大封面」）：
  - 左侧 1:1 大封面（约 72dp），顶部 12dp、封面与底排按钮间隔 8dp；
  - 右侧歌名 17sp / 歌手 11sp，投放右上 30dp；
  - 进度条沿用原生 38dp 光晕画布，横跨左右 14dp/12dp；
  - 底排五个按键 30 / 36 / 40 / 36 / 30dp，视觉容器 `actions` 置 gone（系统里它只是空容器，
    五个 ImageButton 是根布局的直接子 View，隐藏容器不会连带隐藏按钮）；
  - 卡片高度只改这一张卡的背景：岛 `media_bg_view` 168 → **132dp**，
    通知 `media_bg` 185 → **132dp**；普通媒体卡还会把播放器根高度钉到 132dp
    （卡高来自播放器根，不是约束）；不覆写全局 `expanded_island_height_dp`，其它岛卡不受影响。
- `ConstraintSet.applyTo(View)` 之后补视图属性（约束管不到的）：封面 / 内层
  `album_art_image` 的圆角与尺寸（圆角 = 通知圆角 28dp − 12dp 内缩，上限半边长）、文字字号与单行、
  按钮清零内边距并 `FIT_CENTER`。
- `PlayerIslandConstraintLayout.calSizeByDensity()` 与 `onMeasure` 里把 `calHeight` 和
  layoutParams.height 对齐到 144dp（岛根自己按 calHeight 量高，只改约束会被居中的 168 容器吃掉）。
- 媒体数据 / 投放状态绑定（`bindMediaData`、`setSeamless`）后重放一次排版，
  避免系统重设 TextAppearance 把字号冲掉。
- 关闭开关：恢复原始 outline provider / 内层图片尺寸 / 文字属性 / 按钮内边距与 ScaleType，
  约束几何在系统下次加载时回到原生（与 HyperModifier 一样，不强行回写 XML）。

## 二、全局背景模糊（滑杆，默认系统 100%）

设置页「玻璃效果」卡片新增滑杆 **全局背景模糊**，范围 0–200%，默认 **100%（系统默认）**。

实现（`GlobalBlur.java`）：

- 挂 `View.setMiBackgroundBlurRadius(int)`：`adjusted = original × percent / 100`，限幅 0–500。
  100% 直接放行，不做任何额外工作；0% 等于关闭背景模糊；200% 为原生两倍。
- 只作用于通知中心 / 控制中心的整页背景：跳过通知行背景（`NotificationBackgroundView`）、
  音量滑杆（`progress_bg` / `volume_column_slider*`）、锁屏（keyguard 调用栈）、
  悬浮通知材质，避免把卡片自己那份独立模糊再乘一次。
- SystemUI 与 `miui.systemui.plugin` 两个进程都安装（控制中心渲染走插件）。
- 配置走 `hsg_cfg` 同一行文本（`global_blur_percent=`），滑杆改动即时广播重载，无需重启。

## 三、基线与构建

- 基线：设备已装的 **v3.13.3**（versionCode 523），源码不可考 → 用 jadx 1.5.7 从 APK 还原后
  修正反编译产物（`LogStore` 读写、`MainHook.installMaterialDiagnostics`、`PowerWhitelistGuard`、
  `NotifSuppressHook`、`NotifWidth`、`SettingsActivity` 循环变量、`StatusIconLimit` 泛型），
  保证功能不回退。
- 新增/改动文件：`BigCoverIsland.java`、`MediaConstrain.java`、`GlobalBlur.java`（新增），
  `Constants.java`、`CfgChannel.java`、`MainHook.java`、`SettingsActivity.java`（改动）。
- 构建：`/root/.dsh/toolchain`（aapt2/d8/apksigner + JDK17），签名 `os4ffx`（与在装版本同证书，
  可直接覆盖安装）。
- 产物：`OS4Themer-v3.14.0.apk`（versionCode 524）。

## 三.5、外框与圆角修复（2026-11-30 18:3x）

用户反馈两处：

1. 媒体岛外面多了一圈更大、透明的外框；
2. 通知中心里的媒体卡上方圆角、下方直角，看起来有一截超出边框。

根因都是「把卡片高度改小、宿主没跟着改」：

- 岛根/宿主仍是原生 168dp，而我们把卡背景 `media_bg_view` 收到 132dp →
  卡片被居中的 168dp 宿主包住，露出 36dp 的空边 = 那圈透明外框。
- 普通媒体卡行高由播放器根 + 通知模板决定（185dp），我们把播放器根钉到 132dp、
  背景 `media_bg` 也改 132dp → 背景比行内容高，底部圆角被行裁剪成直角。

修复：**卡片高度回归系统原值**（岛 168dp、通知 185dp），只替换内部版式与封面尺寸；
不再改 `calHeight`、不再钉播放器根高度。这样背景与宿主等高等宽，圆角完整、没有外框。

## 三.6、岛宽加宽失效修复（2026-11-30 19:5x）

现象：大封面改完后，设置里的「岛宽比例」滑动条不再有任何效果。

2. 定位：`IslandDpiAdapt.deltaPx()` 用
   `Resources.getSystem().getDisplayMetrics().densityDpi` 当逻辑密度。
   本机 `ro.sf.lcd_density=440`，而系统资源密度也是 440，
   于是 `physDpi/logicalDpi - 1 = 0`，补偿恒为 0 —— 与滑条数值无关，永远不生效。
   真实逻辑密度来自显示覆盖：`wm density` = 350（440/350 = 1.257）。

3. 修复：改用「当前显示的逻辑密度」（`ActivityThread.getSystemContext().getResources()
   .getDisplayMetrics().densityDpi`，会取到 350），并缓存。公式不变：
   `delta = (scale-100)/100 * 405dp * (phys/logical - 1)`。

4. 验证（logcat 的 `calculateBigIslandWidth` 输出）：

   | 岛宽比例 | bigIslandViewWidth | bigIslandX |
   |---|---|---|
   | 100% | 221 | 473 |
   | 200% | 313 | 427 |

   X 坐标同步内收，说明宽度补偿真实作用到了岛身。

注意：这个补偿作用于「岛身宽度（避让摄像头的加长）」，展开后的媒体卡宽度仍由系统
内容宽度决定；两者是不同尺寸。

## 四、真机实测（2026-11-30 17:xx）

已安装到设备（versionCode 524）并重启系统界面，日志确认：

- `[大封面] 已挂钩 ConstraintSet.load / applyTo / calSizeByDensity / onMeasure / mediaisland attach`
- `[大封面] 命中岛约束集，改写几何`、`applyTo 目标=媒体岛，开关=true`（媒体播放时多次命中）
- `[全局模糊] 已挂钩 View.setMiBackgroundBlurRadius`

观感验证：

- 全局背景模糊：0% → 通知中心背后内容完全清晰可见；100% → 可辨认的轻模糊；
  150% → 背景糊成色块。三档差异明显，滑动条即时生效（广播重载，无需重启）。
- 大封面媒体岛：媒体播放后展开超级岛，结构已变为「左侧大封面 + 右侧歌名/歌手/投放 +
  进度条 + 底排播放键」，与系统原布局不同（原布局封面在顶部、进度在下）。
  封面圆角、内层 `album_art_image` 尺寸、文字字号与按钮内边距均按大封面样式生效。

已知限制（下一步可继续调）：

- 岛宿主窗口高度仍由插件 `DynamicIslandBaseContentView.updateExpandedSize` 决定；
  当前只把岛根 `calHeight`/layoutParams 对齐 144dp，宿主仍按原生 168dp 开窗，
  所以卡片实际可视高度略小于设计的 144dp，底排按钮贴近下边缘。
  尝试改写宿主高度时观察到系统界面重启，已回退该改动，保留安全的根高度同步。
- 不同音乐 App 暴露的 action0/4 不同；只有三键的会话就只显示三键（系统行为）。
- 实测期间临时把 `enable_log` 打开过，交付前已恢复为 0；`global_blur_percent=100`、
  `big_cover_island=1` 已写入 `hsg_cfg`。
