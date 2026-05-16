# Lyric Component Research - 证据链（源码引用）

> 生成日期：2026-04-22
> 本文件收录本次研究中引用的关键源码位置。由于本次不是 bug 分析，"证据"指**支撑结论的源码位置与设计事实**，非运行时日志。

---

## 一、WheelPicker 方案（MediaCenter 云音乐）

### 【证据 1】WheelPicker.java 行数规模

源码位置：
```
D:\AndroidStudioProjects\MediaCenter\modules\music_player\src\main\java\com\autolink\app\module\WheelPicker.java
总行数：1290
```

说明：
作为一个被复用在"歌词显示"场景的**通用**滚轮控件，1290 行的体量以及其中混杂的歌词专用逻辑（`setCurrentTimeToPosition` / `seekLrcToTime`）说明控件已经"既不纯通用、也不纯歌词"——是论证"方向错了"的核心证据之一。

---

### 【证据 2】O(n) 线性查找当前歌词行

源码位置：
```
WheelPicker.java:875-889  seekLrcToTime(long time)
调用链：ExoPlayerManager onProgressChanged
      → CloudMusicPlayerActivity:1248 (if !isSeek)
      → WheelPicker.setCurrentTimeToPosition(long)
      → seekLrcToTime(long) [线性遍历 LrcRow 列表]
```

说明：
每次进度回调都从头扫描歌词列表，无索引缓存、无二分。长歌词 + 高频回调（典型 100ms/tick）场景下 CPU 浪费明显，且随歌词行数线性劣化。这是"算法层可明显优化"的直接证据，也是推荐改用 LyricViewX 式二分查找的根据。

---

### 【证据 3】通过 `isSeek` 布尔位区分用户操作与播放推进

源码位置：
```
CloudMusicPlayerActivity.java:1248   if (!isSeek) { lwView.setCurrentTimeToPosition(progress); }
CloudMusicPlayerActivity.java:887    isSeek = true;   // 用户拖动开始
CloudMusicPlayerActivity.java:811    ...              // isSeek 相关逻辑
```

说明：
整个"播放驱动 vs 用户驱动"的区分靠一个 `isSeek` 布尔位，且散落在 Activity 多处。对应 LyricViewX 用 `mCurrentOffset` / `mViewPortOffset` 双 offset 数据层分离的做法（见证据 7），这是"状态管理原始"的直接证据。

---

### 【证据 4】静态可变 `mRows`

源码位置：
```
D:\AndroidStudioProjects\MediaCenter\modules\cloud_music\utils\LyricUtils.java:15
    private static List<LrcRow> mRows;   （静态字段）
LyricUtils.java:22-35                     getCurrentLrcRow / setLyric（读写静态字段）
```

说明：
歌词数据存在静态字段，切歌时序、多实例或跨线程场景下存在数据污染风险。对照 LyricViewX 把数据挂在 `LyricViewX` 实例上（`lyricEntryList`），这是"架构层隐患"的典型证据。

---

### 【证据 5】大/小歌词切换依赖 5000ms 定时回退

源码位置：
```
CloudMusicPlayerActivity.java:514         点击回调 → 显示大歌词 + schedule mLyricRunnable(5000ms)
CloudMusicPlayerActivity.java:477-485     ACTION_MOVE 累计拖动距离
CloudMusicPlayerActivity.java:1487-1505   ACTION_UP → seek + 重新 schedule 5000ms
CloudMusicPlayerActivity.java:1449        状态持久化 MmkvUtil.setLrcIsBigStatus
```

说明：
"大歌词 5 秒后自动回到小歌词"用 Handler + Runnable 实现，和时间轴 UI 的持续时间耦合写在 Activity 里。对比 LyricViewX 把"拖动预览"做成 View 内部状态机（证据 8），证明 Activity 承担了本属于组件内部的职责。

---

## 二、LyricViewX 方案

### 【证据 6】二分查找实现

源码位置：
```
D:\MyAndroidStudioProjects\LyricViewX-1.4.0-alpha02\lyricviewx\src\main\java\com\dirror\lyricviewx\LyricViewX.kt:651-667
    private fun findShowLine(time: Long): Int {
        // 标准二分查找，返回 last entry where time <= entry.time
    }
```

调用路径：
```
LyricViewX.kt:857-871  updateTime(time: Long)
  → readyHelper.whenReady { ... findShowLine(time) ... smoothScrollTo(line) }
```

说明：
每 tick 查找从 O(n) 降到 O(log n)，是自研组件应当直接照搬的算法。数据结构要求：`lyricEntryList` 按 time 排序（LyricViewX.kt:579 中 `lyricEntryList.sort()`）。

---

### 【证据 7】双 offset 分离

源码位置：
```
LyricViewX.kt:140   private var mCurrentOffset: Float = 0f   // 播放进度对应位置
LyricViewX.kt:141   private var mViewPortOffset: Float = 0f  // 视口当前显示位置
LyricViewX.kt:159-162, 175-178   拖动结束后 mViewPortOffset → mCurrentOffset 动画回归
```

说明：
播放推进动画写到 `mCurrentOffset`；用户手指拖动直接修改 `mViewPortOffset`；两者由各自的 `SpringAnimation` 独立收敛。这是替代 WheelPicker 里 `isSeek` 布尔位的**数据层方案**，是自研组件值得抄的关键设计。

---

### 【证据 8】时间轴预览 UI（触摸状态机）

源码位置：
```
LyricViewX.kt:474-546   GestureDetector.OnGestureListener 实现
LyricViewX.kt:477-486   onDown → isTouching = true, 显示时间轴
LyricViewX.kt:489-507   onScroll → 更新 mViewPortOffset, delta>10 显示时间轴
LyricViewX.kt:509-526   onFling → Scroller 减速滚动
LyricViewX.kt:537       onSingleTapConfirmed → 命中播放按钮 → onPlayClickListener.onPlayClick(time)
```

说明：
"拖到某行 → 中间行高亮并出现时间戳和播放按钮 → 点按钮 seek"这套行业通用歌词组件 UX。View 只负责显示预览和回调，实际 seek 由外部完成，职责边界干净。

---

### 【证据 9】LRC 解析正则

源码位置：
```
D:\MyAndroidStudioProjects\LyricViewX-1.4.0-alpha02\lyricviewx\src\main\java\com\dirror\lyricviewx\LyricUtil.kt:23
    行正则：((\[\d\d:\d\d\.\d{2,3}])+)(.+)
LyricUtil.kt:24
    时间戳正则：提取每一个 [MM:SS.MS]
LyricUtil.kt:210-216
    毫秒位归一化：1~6 位 → 3 位
LyricUtil.kt:79-152   parseLrc(...) 主解析函数
```

说明：
支持多时间戳同行（多副歌复用同一歌词行）、毫秒位数宽容。是自研 Java 版解析器可以直接照搬的规则。

---

### 【证据 10】StaticLayout 多行排版 + 惰性 offset 缓存

源码位置：
```
LyricViewX.kt:605-610   initEntryList() 中为每条 LyricEntry 创建 StaticLayout，高度缓存在对象上
LyricViewX.kt:702-711   getOffset(line): Float
    // 惰性求和累计高度，命中缓存
LyricViewX.kt:341-350   onDraw 中视口外行直接跳过渲染
```

说明：
把文本折行交给 Android 的 StaticLayout，行高非等高时用"前 N 行累计高度"+ 惰性缓存支持。相比 WheelPicker 手写 `breakTextIntoLinesBase`，代码量更少、维护成本更低、处理 BiDi 和字体变更更稳。

---

### 【证据 11】ReadyHelper 状态机避免 layout 前更新

源码位置：
```
D:\MyAndroidStudioProjects\LyricViewX-1.4.0-alpha02\lyricviewx\src\main\java\com\dirror\lyricviewx\ReadyHelper.kt
（50 行的小状态机）
LyricViewX.kt:857-871   updateTime 外层用 readyHelper.whenReady { ... } 包裹
```

说明：
规避"View 还没 onMeasure / onLayout 就收到 `updateTime`"的竞态。自研组件可以照搬这个极小的 helper。

---

### 【证据 12】测试覆盖几乎为 0

源码位置：
```
LyricViewX 项目中仅存在模板级的 ExampleUnitTest
无 LrcParser / findShowLine / offset 缓存相关单测
```

说明：
自研时应反其道而行——headless 的 `LrcParser`、`LyricEngine`（二分查找）都应该覆盖单测。这是重写优于直接用的一个理由。

---

### 【证据 13】LyricViewX 948 行单类的职责混杂

源码位置：
```
LyricViewX.kt  948 行，包含：
  - onDraw / onMeasure（渲染）
  - SpringAnimation 维护（动画）
  - GestureDetector 实现（触摸）
  - 色彩、字号、字重的 setter（配置）
  - initEntryList / loadLyric（数据装载）
ILyricViewX.kt 228 行   50+ 公开方法
```

说明：
虽然核心算法好，但组织方式是 God-View。自研时应拆分为 Parser / Engine / Animator / TouchController / View 分层（见 context_snapshot 的架构图）。这是"从 0 开始优于改造 LyricViewX"的结构性证据——**重构这套骨架的工作量 ≈ 重写**。

---

## 三、Kotlin → Java 移植风险项（摘要）

| Kotlin 用法 | 出现位置 | Java 对策 |
|---|---|---|
| 扩展函数 `MotionEvent.insideOf()` | LyricViewX.kt:15 | 抽为 Utils 静态方法 |
| 扩展函数 `Int.toLayoutAlign()` | LyricViewX.kt:272 | 静态方法或 switch |
| `?.let { }` / `.apply { }` | LyricViewX.kt:164, :904 等 | 显式 if-null |
| `thread {}` | LyricUtil.kt:58 | `new Thread(...)` 或 ExecutorService |
| 字符串模板 | 全局 | `String.format` |
| 高阶函数 `(Boolean) -> Unit` | ReadyHelper.kt | `Consumer<Boolean>` 或自定义接口 |

说明：
**未使用**协程 / sealed / data class / 委托属性 / reified / DSL。摩擦点主要是扩展函数和 scope function，机械重写即可。SpringAnimation 来自 `androidx.dynamicanimation`，本身即 Java 库。

---

## 四、关键对比（一览）

| 维度 | WheelPicker | LyricViewX |
|---|---|---|
| 代码体量 | 1290 行单类（通用滚轮改造） | 948 行单类（专为歌词）|
| 查找算法 | O(n) | O(log n) 二分 |
| 行高假设 | 等高（滚轮基因） | 不等高 + offset 惰性缓存 |
| 排版 | 手写折行 | `StaticLayout` |
| 动画 | 滚轮 fling | SpringAnimation |
| 用户 vs 播放区分 | `isSeek` 布尔位 | 双 offset 数据分离 |
| 拖动预览 UI | 大歌词+5s 回退 Handler | 时间轴+播放按钮 |
| 双语 | 无 | 原生支持 |
| 依赖 | 无 | `androidx.dynamicanimation-ktx` |
| 测试 | 未知 | 几乎 0 |
