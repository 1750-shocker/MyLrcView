# Lyric Component Research - 上下文快照

> 生成日期：2026-04-22
> 目标：为从零构建 Java 版歌词组件（项目 `MyLrcView`）做技术选型和架构对比

---

## 1. 研究主题

对比两套已有歌词组件实现，决定自研组件应该"模仿谁 / 重写还是改造"：

- **方案 A**：MediaCenter 云音乐模块内的 `WheelPicker` 歌词（基于通用滚轮控件改造）
- **方案 B**：开源库 `LyricViewX-1.4.0-alpha02`（Canvas 自定义 View + 专为歌词设计）

最终目标：自研一个 Java 实现的歌词 View。

---

## 2. 结论速览

| 问题 | 结论 |
|---|---|
| 模仿哪个？ | **模仿 LyricViewX**（架构骨架），WheelPicker 方向错了 |
| 从 0 开始 vs 优化 LyricViewX？ | **从 0 开始**，但把 LyricViewX 作为参考字典 |
| 用什么语言？ | Java（用户明确要求，无论模仿谁） |
| 核心算法 | 二分查找 + `StaticLayout` 多行排版 + 双 offset + SpringAnimation + 时间轴预览 |

---

## 3. 方案 A：WheelPicker 歌词（MediaCenter）

### 3.1 架构

| 层 | 路径 | 职责 |
|---|---|---|
| View | `modules/music_player/.../module/WheelPicker.java`（1290 行） | Canvas 绘制、滚动、手势 |
| 数据模型 | `modules/music_player/.../module/lrc/LrcRow.java` | `[mm:ss.SS]` LRC 解析 |
| 构建器 | `modules/music_player/.../module/lrc/DefaultLrcBuilder.java` | 整段 LRC → `List<LrcRow>` |
| 控制 | `modules/cloud_music/.../activity/CloudMusicPlayerActivity.java`（1500+ 行） | 大/小歌词切换、seek 联动 |
| 工具 | `modules/cloud_music/utils/LyricUtils.java` | 静态 `mRows`，当前歌词查找 |

### 3.2 关键问题

- **定位错位**：滚轮控件（WheelPicker）天生是"离散选择器"模型，假设等高行和吸附滚动；歌词需要不等高行 + 连续推进，强行适配导致大量 workaround。
- **O(n) 线性扫描**：`seekLrcToTime()`（WheelPicker.java:875-889）每次进度回调都从头扫，无索引缓存。
- **静态可变状态**：`LyricUtils.mRows` 是 static 字段，切歌/多实例不安全。
- **God Activity**：`CloudMusicPlayerActivity` 1500+ 行，歌词+播放+动画+UI 全在一起。
- **散落的 boolean 状态机**：`isSeek` / 大歌词可见性 / 5000ms 回退 Handler，用布尔位耦合。
- **手写多行折行**：`breakTextIntoLinesBase()` 手动做文本折行，维护成本高。
- **监听器生命周期**：ExoPlayerManager.addListener 无对应 remove，泄漏风险。

### 3.3 改造过的细节（已完成的工作）

参考项目根目录 `云音乐播放页WheelPicker歌词组件改造总结.md`：
- 消除双 View（大小歌词）同时可见导致的闪烁
- 长歌词折行按最大字号测量，防止滚动中 reflow
- 支持 itemTextWeight / selectedTextWeight（API 28+）

---

## 4. 方案 B：LyricViewX（开源库）

### 4.1 架构

全部在 `D:\MyAndroidStudioProjects\LyricViewX-1.4.0-alpha02\lyricviewx\src\main\java\com\dirror\lyricviewx\`：

| 文件 | 行数 | 职责 |
|---|---|---|
| `LyricViewX.kt` | 948 | 主 View：绘制 + 动画 + 触摸 + 滚动（God-View） |
| `LyricEntry.kt` | 80 | 数据模型：`time: Long`, `text: String`, `StaticLayout` 包装 |
| `LyricUtil.kt` | 282 | LRC 解析、颜色插值、缓动、时间格式化 |
| `ILyricViewX.kt` | 228 | 公开接口 + 监听器定义 |
| `ReadyHelper.kt` | 50 | 状态机：确保 View 已 laid-out 再响应更新 |
| `SmoothInterpolator.kt` | 20 | 已弃用 |

全 Kotlin。

### 4.2 值得借鉴的设计

- **二分查找**：`LyricViewX.kt:651-667` `findShowLine(time)`，O(log n)
- **StaticLayout 排版**：交给系统处理折行、BiDi，不手写
- **每条 entry 独立行高 + 惰性 offset 缓存**：`getOffset(line)`（LyricViewX.kt:702-711）
- **双 offset 分离**：
  - `mCurrentOffset`（:140）= 当前播放进度位置
  - `mViewPortOffset`（:141）= 用户看到的视口位置
  - 播放和手动拖动各自独立推进，不靠 `isSeek` 布尔打架
- **SpringAnimation 弹性动画**：`androidx.dynamicanimation`（Java 库，直接可用），比滚轮 fling 更贴合歌词
- **时间轴预览 UI**：拖动后出现水平线 + 播放按钮 + 时间戳，点击按钮回调 `onPlayClick(time)`，seek 由外部完成（:474-546）
- **双语支持**：`secondStaticLayout`，按时间戳匹配翻译行
- **ReadyHelper 状态机**：规避 layout 未完成时收到 `updateTime` 的竞态

### 4.3 LyricViewX 自身的缺点

- 948 行单类 God-View，职责全混
- 公开接口 50+ 方法，难消化
- 测试覆盖几乎为 0（只有模板 ExampleUnitTest）
- 无字级卡拉 OK 高亮
- 无边缘渐隐
- 魔数散落（TIMELINE_KEEP_TIME 等）

---

## 5. 推荐架构（自研组件骨架）

不抄 LyricViewX 的单类 God-View，按职责分层：

```
┌─────────────────────────────────────────────────────┐
│  LyricView (extends View)                           │
│  - onDraw / onMeasure / onTouchEvent               │
│  - 仅负责 UI 组装，不含业务                         │
└─────────────────────────────────────────────────────┘
         │         │           │            │
         ▼         ▼           ▼            ▼
   ┌─────────┐ ┌────────┐ ┌──────────┐ ┌──────────┐
   │LrcParser│ │LyricEng│ │Animator  │ │TouchCtrl │
   │         │ │ine     │ │          │ │          │
   │LRC 正则 │ │二分查找│ │Spring    │ │双 offset │
   │解析     │ │+offset │ │Animation │ │+ 时间轴  │
   │         │ │缓存    │ │          │ │预览状态  │
   └─────────┘ └────────┘ └──────────┘ └──────────┘
         │         │
         ▼         ▼
   ┌──────────────────────┐
   │ LyricEntry           │
   │ (time, text,         │
   │  StaticLayout cache) │
   └──────────────────────┘
```

### 5.1 核心类清单（Java）

| 类 | 说明 |
|---|---|
| `LyricEntry` | POJO：time / text / StaticLayout / 可选 translation |
| `LrcParser` | 静态工具方法：`parseLrc(String) -> List<LyricEntry>` |
| `LyricEngine` | headless 核心：持有排序后的 List，暴露 `findIndexAt(timeMs): int`（二分） |
| `LyricAnimator` | 封装 SpringAnimation，管理 `mCurrentOffset` / `mViewPortOffset` |
| `LyricTouchController` | 处理拖动、fling、时间轴预览状态 |
| `LyricView` | 对外 View，只做 onDraw 组装和 API 转发 |
| `OnPlayClickListener` | 回调接口：`onPlayClick(long timeMs)` |

### 5.2 借鉴 vs 刻意不做

**借鉴 LyricViewX 的**：
- LRC 正则：`((\[\d\d:\d\d\.\d{2,3}])+)(.+)`
- 二分查找实现
- 双 offset + 惰性 offset 缓存
- SpringAnimation 参数（damping/stiffness）
- 时间轴预览 UI 模式

**刻意不抄**：
- 把所有功能塞一个 View 类（改为分层）
- 在线 URL 加载（应用层会自己拿数据）
- 50+ 的 setter 洪水（收敛到必要 API）
- 字体从 file path 加载（只收 Typeface）

---

## 6. Java 移植风险评估

LyricViewX 的 Kotlin 用法都很克制：

| Kotlin 用法 | 数量/严重性 | Java 对策 |
|---|---|---|
| 扩展函数 `MotionEvent.insideOf()` | 少 | 抽为 `Utils.insideOf(...)` 静态方法 |
| `?.let { }` / `apply { }` | 中 | 显式 if-null + 临时变量 |
| 高阶函数 `(Boolean) -> Unit` | 少 | `Consumer<Boolean>` 或自定义接口 |
| 字符串模板 | 中 | `String.format` |
| 协程 | **无** | — |
| sealed / data class / 委托属性 | **无** | — |

**SpringAnimation** 本身就是 Java 库（`androidx.dynamicanimation`），无任何摩擦。

---

## 7. 待确认项

- [ ] 是否需要支持**逐字卡拉 OK 高亮**？（LyricViewX 不支持，如果需要得自己设计 Enhanced LRC 解析）
- [ ] 是否需要支持**双语/翻译**？
- [ ] 是否需要**边缘渐隐**（上下淡出）？
- [ ] 目标 Android API 最低版本？（影响 SpringAnimation 可用性、字体 API）
- [ ] 是否需要**在线歌词加载**？还是只接收外部传入的 LRC 字符串？
- [ ] 是否需要 **RTL** 完整支持？（LyricViewX 只靠 StaticLayout 隐式支持）

---

## 8. 关键文件参考路径

### WheelPicker 方案（反面教材）
- `D:\AndroidStudioProjects\MediaCenter\modules\music_player\src\main\java\com\autolink\app\module\WheelPicker.java`
- `.../module/lrc/LrcRow.java`
- `.../module/lrc/DefaultLrcBuilder.java`
- `D:\AndroidStudioProjects\MediaCenter\modules\cloud_music\src\main\java\com\autolink\app\module\cloud_music\activity\CloudMusicPlayerActivity.java`
- `D:\AndroidStudioProjects\MediaCenter\modules\cloud_music\utils\LyricUtils.java`
- `D:\AndroidStudioProjects\MediaCenter\云音乐播放页WheelPicker歌词组件改造总结.md`

### LyricViewX 方案（骨架参考）
- `D:\MyAndroidStudioProjects\LyricViewX-1.4.0-alpha02\lyricviewx\src\main\java\com\dirror\lyricviewx\LyricViewX.kt`
- `.../LyricEntry.kt`
- `.../LyricUtil.kt`
- `.../ILyricViewX.kt`
- `.../ReadyHelper.kt`

### 本次自研目标
- `D:\MyAndroidStudioProjects\MyLrcView\`（空项目，已生成 gradle 脚手架）
