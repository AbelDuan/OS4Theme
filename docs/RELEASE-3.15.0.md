# 3.15.0 — 大封面媒体卡：锁屏 ↔ 全屏 AOD 不再跳动

## 现象

超级岛/媒体通知的大封面卡在锁屏上是一个尺寸，进入全屏 AOD 后宽度和高度都变了：
过渡中间闪一下，封面（album_art）位置明显挪动。

## 根因（实测资源表，MiuiSystemUI.apk）

| 资源 | 值 | 用在哪 |
|---|---|---|
| `qs_media_session_height_expanded` | **185dp** | 锁屏/通知中心的展开媒体卡 |
| `qs_media_session_height_expanded_fullAod` | **138dp** | 全屏 AOD 的展开媒体卡 |

两态高度差 47dp。而模块把封面从系统原生的「左上角固定 16dp」改成了
「上下都贴边 + `verticalBias=0.5` 居中」，再在 `applyStyle()` 里挂
`OnLayoutChangeListener` 调 `centerCover()` 用 `translationY` 二次纠正。
于是卡片高度一变，封面就被重新居中一次 —— 这就是那一下闪烁和位移。

## 改法（两处，互相兜底）

1. **封面位置写死在约束里**（`BigCoverIsland.MEDIA_XML`）
   - `album_art` 去掉 `constraintBottom_toBottomOf` / `verticalBias` / `marginBottom`，
     只留 `top_toTopOf=media_bg` + `marginTop = (卡高 − 108) / 2`。
   - 参数化占位 `__COVER_TOP__`：通知 185dp → 38dp；岛 168dp → 30dp。
   - 删除 `centerCover()`、`CENTER_TRACKED` 与布局监听：不再有任何运行期位移。

2. **两态高度对齐**（`BigCoverIsland.overrideDimen()`）
   - 在 `NotifWidth` 已有的 `Resources.getDimensionPixelSize/Offset/getDimension`
     钩子里，把 `qs_media_session_height_expanded_fullAod` 改成和锁屏同一档
     （`Constants.BIG_COVER_MEDIA_HEIGHT_DP` = 185dp）。
   - 只在「大封面媒体通知（超级岛）」开关打开时生效，关掉即回系统原值。
   - 与「通知宽度」开关解耦：宽度关掉时高度覆盖仍然生效。

结果：锁屏与全屏 AOD 用同一套几何，封面顶距固定，切换时既不改高度也不重算位置。

## 验证要点

- logcat `[HyperOSGlass]` 出现 `[大封面] 全屏 AOD 媒体卡高度 … → …（与锁屏一致）`
- `[大封面] 布局实测（通知）` 里两态的 `卡=` 高度应相同，`封面…@top=` 相同、`ty=0`
- 备份：`git -C /tmp/dsh-work/os4themer314 diff` 可回退

## 3.15.1 追加：播放键位置固定

现象：封面稳住了，但播放/暂停/上下曲三个键在锁屏 ↔ 全屏 AOD 之间还会跳。

原因：三键原本是同一条水平 chain（`chainStyle=spread`），两端分别钉在封面右侧和卡片右边缘，
中间按卡片宽度等分；垂直方向同时钉 `header_artist` 底与 `media_elapsed_time` 顶，
在剩余空间里居中。卡片宽/高一变，三键就重新分布一次。

改法（`MEDIA_XML` 的 action0–action4）：
- 水平：去掉 chain 与右端 `end_toEndOf=media_bg`，改成从左往右累加固定间距 ——
  action1 距封面右 14dp，action2/3/4 各距前一个 40dp。位置只由左边缘决定。
- 垂直：去掉 `bottom_toTopOf=media_elapsed_time` 与 `marginBottom`，只保留
  `top_toBottomOf=header_artist` + 2dp，跟随标题/歌手而不是卡片底部。
