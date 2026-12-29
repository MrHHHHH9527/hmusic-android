# 安卓本地音乐播放器 APK —— 最小可行方案

> 版本：V0.2（执行稿）
> 日期：2026-12-29
> 范围：可行性评估 + 最小版功能范围 + 技术方案 + 构建安装路径
> 配套文档：[安卓音乐播放器APK执行任务.md](./安卓音乐播放器APK执行任务.md)（按本文档拆解的可执行任务清单与执行记录）

## 修订记录

| 版本 | 日期 | 说明 |
|---|---|---|
| V0.1 | 2026-12-29 | 讨论稿 |
| V0.2 | 2026-12-29 | 合并评审意见：① 架构去掉与 Media3 重复的 `PlayerController` 状态层；② 修正"专辑封面 URI"字段不存在的问题并给出封面方案；③ 补充 `onAddMediaItems` 按 mediaId 解析 URI 的必要步骤；④ 版本更新到当前稳定版（AGP 9.5.3 / Gradle 9.9.4 / Kotlin 2.4.21 / Media3 1.11.2 / API 37）；⑤ 曲库过滤、音频焦点开关、签名说明、恢复播放定位方式、国产 ROM 划卡被杀等修正；⑥ 新增排序与搜索（V1 加项）；⑦ 7.3 本机现状填写完毕，确定走命令行方式安装环境 |
| V0.2a | 2026-12-29 | 真机首轮反馈落实：应用名定为 **HMusic**；播放进度改为 500ms 轮询驱动（Player 事件不含进度自然推进）；根布局包 `Surface` 修正深色模式文字对比度；搜索框改浅色圆角填充样式；迷你条/播放页加入滑动过渡动画；版本 1.0.1（versionCode 2） |
| V0.2b | 2026-12-29 | 真机迭代累积（v1.0.2–v1.0.4）：进度轮询 1s；暖色 "H" 占位块（SubcomposeAsyncImage 按状态切换）；进度条细竖条指针（SliderState 新 API）；点击正在播放项直接展开播放页；2.3 扩展项落地——文件夹黑名单（噪音目录自动排除 + 长按隐藏歌曲/文件夹 + 隐藏管理，DataStore 持久化）、空态拆分（曲库为空 / 搜索无结果）；交互——启动定位到播放中曲目、迷你条进度线、播放行均衡器动画、播放页下滑关闭、排序记忆 |

## 1. 结论

在安卓手机上自研一个专门听音乐的 APK **完全可行**，且最小版所需能力（加载本地曲库、播放、后台运行、通知栏控制、基础交互与 UI）均为 Android 平台成熟能力，无硬性技术障碍。

主要工作量集中在"后台播放 + 通知/锁屏控制"的配置上，其余部分通过成熟框架可直接获得。整体适合先用最小版落地跑通，再按需扩展在线播放。

## 2. 目标与范围

### 2.1 最小版目标

| 编号 | 需求 | 说明 |
|---|---|---|
| FR-01 | 可加载 | 启动后扫描并列出手机本地音频文件（歌名、歌手、时长、封面） |
| FR-02 | 可听歌 | 播放 mp3 / flac / aac / m4a，支持暂停、继续、上一首、下一首、拖动进度 |
| FR-03 | 可后台 | 退到桌面或锁屏后继续播放，不被系统立即回收 |
| FR-04 | 可通知 | 通知栏与锁屏展示当前歌曲与控制按钮，支持耳机/蓝牙按键控制 |
| FR-05 | 体验细节 | 音频焦点抢占时暂停、耳机拔出暂停、随机/循环、记住播放进度、通知权限适配 |
| FR-06 | UI | 歌曲列表页、底部迷你播放条、全屏播放页 |
| FR-07 | 可安装 | 产出 APK，可直接安装到安卓手机运行 |
| FR-08 | 好用（V1 加项） | 列表按标题/歌手/专辑排序（中文按拼音）；按歌名/歌手/专辑搜索 |

### 2.2 暂不做（非目标）

- 在线流媒体播放、账号体系、歌单云端同步
- 歌词逐行滚动、音效均衡器、无损解码专项优化
- 多语言、平板/折叠屏专项适配、桌面小组件
- 上架应用商店（仅个人安装使用）

### 2.3 后续可扩展

- 在线播放：`MediaSessionService` 的 `MediaItem` 原生支持 http/m3u8 等网络流，后续只需增加"在线数据源 + 网络权限"，无需推翻架构；**V1 不预留入口**
- 播放列表/收藏、文件夹浏览、**文件夹黑名单**（排除录音、提示音等噪音）、定时关闭

## 3. 技术选型

| 项目 | 选型 | 版本（集中维护在 `gradle/libs.versions.toml`） | 理由 |
|---|---|---|---|
| 语言 | Kotlin | 2.4.21 | 安卓官方首选，代码量少 |
| UI | Jetpack Compose（Material 3） | Compose BOM 2026.12.00 | 列表 + 播放页开发效率高，状态驱动 |
| 播放内核 | Media3（ExoPlayer） | 1.11.2 | 官方媒体库，格式支持全，通知与媒体会话一体 |
| 后台/通知 | Media3 `MediaSessionService` + 系统 MediaStyle 通知 | 1.11.2 | 免手写 MediaSession 与通知控制逻辑 |
| 本地曲库 | `MediaStore.Audio` 查询 | — | 无需自建数据库，系统已索引 |
| 封面 | Coil + 自定义 `Fetcher` | Coil 3.7.0 | 见 5.2，封面需从文件内嵌图读取并缓存 |
| 状态持久化 | DataStore Preferences | 1.3.0 | 记住队列、进度、循环/随机模式 |
| 异步/状态 | Kotlin Coroutines + StateFlow | 1.11.0 | 查询与播放状态更新不阻塞 UI |
| 最低系统 | minSdk 24（Android 7.0） | — | 覆盖绝大多数在用机型 |
| 编译/目标系统 | compileSdk 37.2（DSL：`compileSdk = 37` + `compileSdkMinor = 2`；`targetSdk` 不写则默认等于 compileSdk） | `platforms;android-37.2` | 当前稳定版 Android 17；注意 targetSdk 35 起强制 edge-to-edge；Compose 1.13 / Coil 3.7 的 AAR metadata 要求 ≥ 37.1 |
| 构建 | Gradle 9.9.4 + AGP 9.5.3 + JDK 17 | — | 输出 debug/release APK |

> 版本号以官方发布页为准，升级时只改 `libs.versions.toml`。
> AGP 9.x 起 Kotlin 由 AGP 内置支持：**不再 apply `org.jetbrains.kotlin.android`**，Compose 编译器插件 `org.jetbrains.kotlin.plugin.compose` 照常 apply。

> 其他可选方案对比：
> - **Flutter / React Native**：跨平台，但播放器仍需依赖原生插件，最小版优势不明显。
> - **Qt for Android**：可复用现有 Qt 经验，但前台服务、MediaSession、通知栏需自行桥接 Java 层，且需额外安装 NDK，最小版反而更重。

## 4. 架构设计

```
┌──────────────────────────── UI 层（Compose）────────────────────────────┐
│ SongListScreen（列表/搜索/排序） MiniPlayerBar（迷你条） NowPlayingScreen（播放页）│
└───────────────────────────────┬────────────────────────────────────────┘
                                │ StateFlow<PlayerUiState> / 方法调用
┌───────────────────────────────▼────────────────────────────────────────┐
│                 PlayerConnection（连接层，不保存业务状态）                 │
│  持有 MediaController + Player.Listener，把播放器状态转成 StateFlow        │
└───────────────────────────────┬────────────────────────────────────────┘
                                │ MediaController（跨进程，实现 Player 接口）
┌───────────────────────────────▼────────────────────────────────────────┐
│                 PlaybackService（Media3 MediaSessionService）            │
│  唯一持有 ExoPlayer + MediaSession：队列、当前曲目、循环/随机、播放状态      │
│  通知栏/锁屏、音频焦点、耳机拔出、按 mediaId 解析 URI、恢复播放             │
└──────┬─────────────────────────────────────────────────┬────────────────┘
       │ 查询                                               │ 读写
┌──────▼───────────────────┐                   ┌──────────▼─────────────────┐
│ MediaStoreRepository     │                   │ PlayerStateStore（DataStore）│
│ 扫描本地音频、排序、搜索   │                   │ 队列 mediaId、进度、模式       │
└──────────────────────────┘                   └────────────────────────────┘
```

职责边界：

- **UI 层**：只读状态、发指令（播放/暂停/切歌/拖动），不直接接触播放器实例。
- **PlayerConnection**：只做"连接 + 状态转发"，自身不维护队列、当前曲目或循环/随机模式，避免与播放器状态不一致。
- **PlaybackService**：**唯一**持有 ExoPlayer 与 MediaSession 的组件，队列、当前曲目、循环/随机模式、播放状态都以它为准（通知栏点"下一首"、蓝牙切歌也会反映到这里）。负责前台服务生命周期、系统媒体控制、进度持久化。
- **MediaStoreRepository**：只负责本地曲库读取、排序、搜索，输出曲目数据模型。
- **PlayerStateStore**：持久化队列 mediaId 列表、当前曲目、进度、循环/随机模式，供冷启动恢复与系统"恢复播放"使用。

## 5. 关键实现点

### 5.1 权限清单

| 权限 | 适用版本 | 用途 |
|---|---|---|
| `READ_MEDIA_AUDIO` | Android 13+ | 读取本地音频文件 |
| `READ_EXTERNAL_STORAGE`（`maxSdkVersion="32"`） | Android 12 及以下 | 读取本地音频文件 |
| `POST_NOTIFICATIONS` | Android 13+ | 展示播放通知（需运行时申请；拒绝时仍可播放但无通知） |
| `FOREGROUND_SERVICE` | 全版本 | 后台播放前台服务 |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Android 14+ | 声明媒体播放类型的前台服务 |
| `WAKE_LOCK` | 全版本 | 锁屏/息屏时保持播放 |

清单中 `<service>` 需 `android:exported="true"`、`android:foregroundServiceType="mediaPlayback"`，并声明 `<action android:name="androidx.media3.session.MediaSessionService"/>`，供 `MediaController` 解析连接。

### 5.2 本地曲库加载

- 使用 `ContentResolver` 查询 `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`，选择条件 `IS_MUSIC != 0 AND DURATION >= 阈值（默认 30 秒）`，排除录音、提示音等噪音。
- 读取字段：`_ID`、`TITLE`、`ARTIST`、`ALBUM`、`ALBUM_ID`、`DURATION`、`TRACK`。**MediaStore 没有"专辑封面 URI"字段**，封面单独处理（见下）。
- 播放 URI 由 `_ID` 拼出：`ContentUris.withAppendedId(EXTERNAL_CONTENT_URI, id)`；该 id 同时作为 `MediaItem.mediaId`，不直接拼文件路径（遵守分区存储）。
- 排序与搜索在内存完成：排序用 `java.text.Collator(Locale.CHINA)` 让中文按拼音排序；搜索按歌名/歌手/专辑包含匹配。
- 扫描放 IO 线程，扫描期间列表显示加载态；提供手动刷新入口。

**封面方案**（本地播放器最容易被低估的部分）：

| 路径 | 特点 |
|---|---|
| `content://media/external/audio/albumart/{albumId}` | 快，但很多文件读不到或读到错的 |
| `MediaMetadataRetriever.getEmbeddedPicture()` 从文件读内嵌图 | 准，但慢，必须后台线程 + 内存缓存 |

- 列表与播放页封面：自定义 Coil `Fetcher`，以后一条为主路径，读不到时回退到 `albumart` URI，再回退到占位图；按目标尺寸降采样。
- 通知栏/锁屏封面：ExoPlayer 播到某曲时会自动把内嵌图读进 `MediaMetadata`，无需单独处理。

### 5.3 播放内核与队列

- 队列、循环、随机全部由 Service 内的 ExoPlayer 持有：`setMediaItems(queue, startIndex, startPositionMs)` 装载队列，`repeatMode` / `shuffleModeEnabled` 表示模式；UI 通过 `MediaController` 读取与修改，**不另存一份**。
- **按 mediaId 解析 URI（必做）**：Media3 跨进程传递 `MediaItem` 时会剥掉 URI（`LocalConfiguration`），Service 必须在 `MediaSession.Callback.onAddMediaItems` / `onSetMediaItems` 中按 mediaId 重新构造带 URI 的 `MediaItem`，否则表现为"点击无反应/无法播放"。
- 播放进度通过 `Player.Listener` 回传，UI 订阅显示；拖动进度调用 `seekTo`。
- 记住上次播放：Service 监听播放器事件并防抖写入 DataStore（队列 mediaId、当前 mediaId、进度、循环/随机）。冷启动时恢复队列与进度但**保持暂停**；用 `seekTo(mediaId, position)` 而不是 index 定位（随机模式下 index 不可靠）。
- 实现 `onPlaybackResumption`：进程被杀后按耳机播放键，系统可凭保存的状态恢复播放。

### 5.4 后台播放与通知

- 使用 Media3 `MediaSessionService` 作为 `PlaybackService` 基类，在 `onCreate` 中构建 `ExoPlayer` 与 `MediaSession`，`onGetSession` 返回会话，`onDestroy` 释放。
- 播放开始时自动进入前台服务，Media3 自动生成 MediaStyle 通知（封面、歌名、播放/暂停、上一首/下一首）。
- 通过 `MediaController` 与 Service 交互，UI 不直接用 `ExoPlayer` 实例。

### 5.5 体验细节

- **音频焦点**：`setAudioAttributes(attrs, /* handleAudioFocus= */ true)`，第二个参数才是真正开启焦点处理的开关。短暂丢失（来电）会自动暂停并在结束后恢复；被其他音乐 App 永久抢占则只暂停、不自动恢复，这是系统预期行为。
- **耳机拔出**：`setHandleAudioBecomingNoisy(true)`，自动暂停。
- **通知权限**：Android 13+ 运行时申请 `POST_NOTIFICATIONS`，拒绝时仍可播放；提供跳转系统设置补开的入口。
- **格式兼容**：mp3 / aac / m4a / flac 默认支持，无需额外解码器。
- **音量**：跟随系统媒体音量，不单独控制。

## 6. UI 设计（最小版）

| 页面 | 内容 |
|---|---|
| 歌曲列表页 | 顶部标题栏 + 搜索 + 排序切换 + 刷新；列表项 = 封面 + 歌名 + 歌手 + 时长；点击即以"当前显示的列表"为队列从该曲开始播放；播放中曲目高亮；状态：加载中 / 空曲库提示 / 权限说明（含跳转系统设置） |
| 迷你播放条 | 固定在列表页底部：封面、歌名、上/下一首、播放/暂停；点击展开全屏播放页 |
| 播放页 | 大封面、歌名/歌手、进度条与时间、上一首/播放暂停/下一首、随机/循环切换 |

风格：深色主题、强调色单色系（Android 12+ 取系统动态色），主操作按钮居中放大；targetSdk 35+ 强制 edge-to-edge，迷你条与列表需处理 insets。

## 7. 构建与安装

### 7.1 环境要求

| 项目 | 要求 |
|---|---|
| JDK | 17（AGP 9.x 最低要求；本次安装 Temurin 17.0.21.1+2） |
| Android SDK | cmdline-tools（新版自带 `android` CLI，`sdkmanager` 已废弃）、platform-tools、`platforms;android-37.2`、`build-tools;36.0.0` |
| Gradle | 使用项目自带 Wrapper（distributionUrl 指向腾讯镜像） |
| 方式 A | 安装 Android Studio，一键配置 SDK 并构建（可选，便于图形化开发） |
| 方式 B | 仅安装 JDK 17 + Android command-line tools，命令行 `gradlew assembleDebug` 出包（**本次采用**） |

安装目录约定（用户指定）：`E:/programefiles/<环境名称>`

| 组件 | 安装目录 |
|---|---|
| JDK 17 | `E:/programefiles/jdk17` |
| Android SDK | `E:/programefiles/android-sdk` |
| Gradle（用于生成 wrapper） | `E:/programefiles/gradle` |
| Gradle 用户目录（缓存、wrapper 分发包） | `E:/programefiles/gradle-home`（C 盘剩余空间不足 10GB，不放 C 盘） |
| 安装包留存 | `E:/programefiles/_installers` |

国内网络：Maven 依赖走阿里云镜像（`settings.gradle.kts`），Gradle 分发包走腾讯镜像。

### 7.2 安装

- Debug APK：`adb install app-debug.apk`，或把 APK 传到手机，在"未知来源安装"中允许后安装。
- Release APK：配置签名后 `assembleRelease`，用于长期使用。
- **签名说明**：debug 证书有效期 30 年，不会过期；但 debug 与 release 签名不同，换签名必须先卸载重装，播放记录与设置会一并丢失。因此**第一版就固定一个自己的 keystore**（`keystore/` 目录，凭据在 `keystore/keystore.properties`），并妥善备份——丢失后无法覆盖安装升级。

### 7.3 本机现状（2026-12-29 检查）

- PATH 上只有 JDK 1.8.0_131（`F:\ziYuanXiaZai\...`），不满足 AGP 要求；
- 未安装 Android SDK、adb、Android Studio，无 `~/.gradle` / `~/.android`，本机从未构建过 Android 工程；
- `D:\Qt` 有 Qt 6.6.3 / 6.9.3，但未安装 Android 目标、NDK、JDK；
- 磁盘：C 盘剩余 8.8GB，E 盘剩余 66GB，F 盘剩余 126GB；
- 网络：`dl.google.com`、阿里云、清华、腾讯镜像均可直连，无需代理。

结论：按方式 B 安装环境。

## 8. 风险与注意事项

| 风险 | 说明 | 应对 |
|---|---|---|
| 后台被系统杀 | 国产 ROM 省电策略激进；最常见的杀法是**上滑划掉后台卡片**，电池优化白名单管不到 | 使用标准前台服务；引导用户"关闭电池优化 + 在最近任务里锁定" |
| 通知不显示 | Android 13+ 未授权通知权限 | 首次启动引导申请，提供跳转设置补开 |
| 曲库扫描慢/为空 | 大曲库首次扫描耗时或权限被拒 | 扫描放 IO 线程、显示加载态；权限被拒时给出明确提示与跳转入口 |
| 曲库混入噪音 | 录音、提示音被 MediaStore 收录 | `IS_MUSIC` + 时长过滤；后续加文件夹黑名单 |
| 封面读取慢 | 内嵌图需读文件 | 后台线程 + 内存缓存 + 降采样 |
| 点击不播放 | MediaItem URI 被剥掉 | `onAddMediaItems` 按 mediaId 解析 |
| 首次构建依赖下载慢 | Gradle/Maven 直连慢 | 阿里云 Maven 镜像 + 腾讯 Gradle 镜像 |
| C 盘空间不足 | 仅剩 8.8GB | 所有环境与 Gradle 缓存放 E 盘 |
| 热插拔/音频流切换 | 蓝牙连接变化时路由切换 | 依赖 ExoPlayer 默认处理，必要时监听音频设备回调 |
| 版权 | 本地播放自有文件无风险；在线播放需自备合法音源 | 最小版仅本地；在线作为后续扩展单独评估 |

## 9. 验收标准（最小版）

1. 安装 APK 后首次启动能正确申请权限并加载本地歌曲列表。
2. 点击任意歌曲开始播放，支持暂停/继续/上下一首/拖动进度。
3. 退到桌面与锁屏后继续播放，通知栏与锁屏可控制播放。
4. 耳机按键可控制播放/暂停，拔出耳机自动暂停。
5. 来电时自动暂停、挂断后恢复；被其他音乐 App 抢占时暂停。
6. 随机/循环切换生效，重启 App 后恢复上次播放曲目与进度，且保持暂停不自动响。
7. 空曲库、权限拒绝场景有明确提示，不崩溃。
8. 排序（标题/歌手/专辑）与搜索生效。

## 10. 待确认项与下一步

1. ~~构建环境~~：已确认，按方式 B 安装，见 7.3。
2. ~~包名与名称~~：已确定——应用名 **HMusic**（launcher 显示名，后续可改），包名 `com.jhkj.localmusic`（装机后不可改）。
3. **在线播放**：V1 不预留入口，架构天然可扩展。
4. 下一步：按[执行任务文档](./安卓音乐播放器APK执行任务.md)执行。
