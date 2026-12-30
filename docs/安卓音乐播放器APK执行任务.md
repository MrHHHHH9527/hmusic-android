# 安卓本地音乐播放器 APK —— 执行任务文档

> 版本：V1.0
> 日期：2026-12-29
> 依据：[安卓音乐播放器APK最小方案.md](./安卓音乐播放器APK最小方案.md) V0.2
> 执行方式：T0–T13 由 ZCode 在本机自动执行；T14 中标注 🙋 的真机验证项需要用户把手机连上电脑或手动操作
> 状态图例：⬜ 未开始｜🔄 进行中｜✅ 完成｜⚠️ 受阻｜🙋 需用户操作

## 1. 目标与约定

**最终产出**

1. 可复现的 Android 构建环境（JDK 17 + Android SDK + Gradle），全部安装在 `E:/programefiles/` 下；
2. 工程源码（Kotlin + Compose + Media3），`gradlew assembleDebug` / `assembleRelease` 可出包；
3. 签名的 Release APK（`app/build/outputs/apk/release/app-release.apk`）；
4. 真机验收清单（本文第 5 节）。

**环境安装目录约定**（用户指定 `E:/programefiles/<环境名称>`）

| 组件 | 目录 | 来源 |
|---|---|---|
| JDK 17（Temurin 17.0.21.1+2） | `E:/programefiles/jdk17` | 清华镜像 Adoptium |
| Android SDK | `E:/programefiles/android-sdk` | `dl.google.com` cmdline-tools + `sdkmanager` |
| Gradle 9.9.4 | `E:/programefiles/gradle` | 腾讯镜像 |
| Gradle 用户目录（缓存/wrapper 分发包） | `E:/programefiles/gradle-home` | C 盘仅剩 8.8GB，不放 C 盘 |
| 安装包留存 | `E:/programefiles/_installers` | 可随时删除 |

**执行原则**：按风险倒排，先把唯一"不确定能否跑通"的后台播放链路写出来构建通过；每个任务都要有可验证的产出，不以"应该可以"作为完成依据。

## 2. 任务总览

| ID | 任务 | 产出 | 验证方法 | 状态 |
|---|---|---|---|---|
| T0 | 前置检查 | 磁盘/工具/网络结论 | 命令输出 | ✅ |
| T1 | 方案合并为 V0.2 | `docs/安卓音乐播放器APK最小方案.md` | 文档版本号与修订记录 | ✅ |
| T2 | 编写本执行任务文档 | 本文件 | 文件存在 | ✅ |
| T3 | 安装 JDK 17 | `E:/programefiles/jdk17` | `java -version` 输出 17.0.21.1 | ✅ |
| T4 | 安装 Android SDK 工具与组件 | `E:/programefiles/android-sdk` | platform-tools 37.0.3 / platforms;android-37.0+37.2 / build-tools 36.0.0；`adb version` 正常 | ✅ |
| T5 | 安装 Gradle 并生成 Wrapper | `E:/programefiles/gradle`、工程内 `gradlew` | `gradlew --version` = Gradle 9.9.4 / JDK 17.0.21.1 | ✅ |
| T6 | 工程骨架 + 首次构建 | `settings.gradle.kts`、`build.gradle.kts`、`libs.versions.toml`、Manifest、资源、`env.cmd`/`env.sh` | `gradlew assembleDebug` 成功（app-debug.apk 24.9MB） | ✅ |
| T7 | M1 后台播放链路 | `PlaybackService`、`MediaSession` 回调、`PlayerConnection` | 编译通过；🙋 真机：切后台/熄屏继续播放、通知栏与耳机线控 | ✅ |
| T8 | M2 曲库扫描 + 权限 + 列表 | `MusicRepository`、权限流程、`SongListScreen` | 编译通过；🙋 真机：授权后列出歌曲，点击播放 | ✅ |
| T9 | M3 迷你条 + 播放页 | `MiniPlayer`、`NowPlayingScreen` | 编译通过；🙋 真机：展开/收起、拖动进度、切歌 | ✅ |
| T10 | M4 封面 | `AlbumArtFetcher`（Coil） | 编译通过；🙋 真机：列表与播放页显示封面，快速滑动不卡 | ✅ |
| T11 | M5 恢复播放/循环随机/空态 | `PlayerStateStore`、`onPlaybackResumption`、权限与空态 UI | 编译通过；🙋 真机：重启 App 恢复上次曲目且不自动播放 | ✅ |
| T12 | 排序与搜索 | 排序菜单、搜索框 | 编译通过；🙋 真机：中文按拼音排序、搜索过滤 | ✅ |
| T13 | 签名 + Release 出包 | `keystore/`、`app-release.apk`（2.48MB） | `apksigner verify` 通过；`aapt2 dump badging` 核对包名/权限/服务一致 | ✅ |
| T14 | 回写文档 + 真机验收 | 本文件状态、第 6 节执行记录 | 第 5 节清单逐项打勾（🙋 部分待用户执行） | 🙋 |

## 3. 环境安装明细

### T3 JDK 17

```bash
# 下载（已留存于 _installers）
curl -L -o E:/programefiles/_installers/OpenJDK17U-jdk_x64_windows_hotspot_17.0.21.1_2.zip \
  https://mirrors.tuna.tsinghua.edu.cn/Adoptium/17/jdk/x64/windows/OpenJDK17U-jdk_x64_windows_hotspot_17.0.21.1_2.zip
# 解压后把 jdk-17.0.21.1+2/ 内的内容放到 E:/programefiles/jdk17
# 验证：E:/programefiles/jdk17/bin/java -version
```

不修改系统 `JAVA_HOME` / `PATH`（避免影响本机 Qt 等依赖 JDK 8 的环境），统一通过工程根目录的 `env.cmd` / `env.sh` 在会话内设置。

### T4 Android SDK

> **实际执行记录（2026-12-29）**：`sdkmanager` 已被 Google 废弃，新版命令行工具自带 `android` CLI。实际安装流程：
>
> ```bash
> # cmdline-tools 解压到 E:/programefiles/android-sdk/cmdline-tools/latest/
> # android CLI 会把自身运行时装到 ANDROID_USER_HOME，必须指向 E 盘（默认 C:\Users\<用户>\.android，约 259MB）
> export ANDROID_USER_HOME=E:\programefiles\android-user-home
> android --sdk=E:\programefiles\android-sdk sdk install platform-tools "platforms;android-37.0" "build-tools;36.0.0"
> android --sdk=E:\programefiles\android-sdk sdk install "platforms;android-37.2"   # 见 T6，Compose/Coil 要求 compileSdk >= 37.1
> ```
>
> 已装组件：platform-tools 37.0.3、platforms;android-37.0、platforms;android-37.2、build-tools 36.0.0、cmdline-tools 24.0.0；许可自动接受。`ANDROID_USER_HOME` 已写入 `env.cmd`/`env.sh`。

### T5 Gradle

> **实际执行记录**：wrapper 任务会先联网校验 distributionUrl，官方地址在本网络不可达，需直接指定镜像：
>
> ```bash
> gradle -p <临时空工程> wrapper --gradle-distribution-url "https://mirrors.cloud.tencent.com/gradle/gradle-9.9.4-bin.zip"
> # 生成的 gradlew / gradlew.bat / gradle-wrapper.jar / gradle-wrapper.properties 拷入工程
> # gradle-wrapper.properties 追加 distributionSha256Sum=<zip 的 sha256>，wrapper 下载时会校验
> ```

### 环境脚本（随工程，T6 产出）

- `env.cmd`（Windows 命令提示符）：`set JAVA_HOME=E:\programefiles\jdk17`、`ANDROID_HOME`、`GRADLE_USER_HOME`，并把 `%JAVA_HOME%\bin`、`platform-tools` 加入本会话 PATH；
- `env.sh`（Git Bash）同上；
- `local.properties`：`sdk.dir` 指向 `E:\programefiles\android-sdk`。

## 4. 工程与里程碑

### T6 工程骨架（AGP 9.5.3）

- 单模块 `app`；依赖：Compose BOM、`material3`、`material-icons-extended`、`media3-exoplayer`、`media3-session`、`coil-compose`、`datastore-preferences`、`kotlinx-coroutines`（android + guava）、`lifecycle-runtime-compose`、`activity-compose`、`core-ktx`；
- `settings.gradle.kts` 配置阿里云镜像（gradle-plugin / google / public）并保留官方仓库兜底；
- AGP 9：不 apply `org.jetbrains.kotlin.android`，apply `org.jetbrains.kotlin.plugin.compose`；`buildFeatures { compose = true }`；`compileSdk = 37`，`minSdk = 24`；
- Manifest：权限表（方案 5.1）、`MainActivity`、`PlaybackService`（`foregroundServiceType="mediaPlayback"`、`MediaSessionService` action）；
- 验证：`gradlew assembleDebug` 成功产出 `app-debug.apk`。

### T7–T12 功能实现（对应方案第 4–6 节）

| 任务 | 关键文件 | 要点 |
|---|---|---|
| T7 后台链路 | `playback/PlaybackService.kt`、`ui/PlayerConnection.kt` | ExoPlayer 开启音频焦点与 `handleAudioBecomingNoisy`；`onAddMediaItems`/`onSetMediaItems` 按 mediaId 解析 URI；连接层只转发状态 |
| T8 曲库 | `data/Song.kt`、`data/MusicRepository.kt`、`ui/SongListScreen.kt`、`ui/PermissionScreen.kt` | `IS_MUSIC != 0 AND DURATION >= 30000`；权限被拒时提供跳转设置 |
| T9 播放界面 | `ui/MiniPlayer.kt`、`ui/NowPlayingScreen.kt`、`ui/PlayerRoot.kt` | 进度条拖动结束再 `seekTo`；返回键收起播放页 |
| T10 封面 | `ui/artwork/AlbumArtFetcher.kt`、`App.kt` | 内嵌图 → albumart URI → 占位图；按尺寸降采样 |
| T11 恢复/模式/状态 | `data/PlayerStateStore.kt`、Service 监听器 | 防抖写 DataStore；冷启动恢复但保持暂停；`onPlaybackResumption` |
| T12 排序/搜索 | `MusicRepository.sort/search`、列表顶栏 | `Collator(Locale.CHINA)` |

### T13 签名与 Release

> **实际执行记录（2026-12-29）**：
>
> ```bash
> keytool -genkeypair -v -keystore keystore/local-music-release.jks -alias localmusic \
>   -keyalg RSA -keysize 2048 -validity 10000 \
>   -storepass 'LocalMusic@2026' -keypass 'LocalMusic@2026' \
>   -dname "CN=LocalMusic, OU=Personal, O=Personal, L=CN, ST=CN, C=CN"
> gradlew assembleRelease    # R8 混淆 + 资源收缩，产物 2.48MB
> build-tools/36.0.0/apksigner verify --print-certs app-release.apk   # 通过
> build-tools/36.0.0/aapt2 dump badging app-release.apk               # 包名/权限/服务核对一致
> ```
>
> - 密码保存在 `keystore/keystore.properties`（`storeFile` 路径相对工程根目录）；
> - 证书指纹 SHA-256：`a8ee2019f53153314ba5f135d04d36cb0834ef3296781b4122c4f9883ae84f3c`；
> - **⚠️ `keystore/` 目录必须备份**：丢失或更换后无法覆盖安装升级，播放记录与设置会丢失。

## 5. 真机验收清单（🙋 用户执行）

> 前提：手机开启"开发者选项 → USB 调试"，用数据线连接电脑，手机上允许本机调试。
> 以下命令在工程根目录先执行 `env.cmd`（或 `env.sh`）后运行。

| # | 步骤 | 预期 | 结果 |
|---|---|---|---|
| A1 | `adb devices` 能看到设备 | 列出设备序列号，状态 `device` | ⬜ |
| A2 | `adb install -r app/build/outputs/apk/release/app-release.apk` | 安装成功 | ⬜ |
| A3 | 打开 App，依次允许"音乐和音频"访问权限、通知权限 | 列出本地歌曲，封面、歌名、歌手、时长正确 | ⬜ |
| A4 | 拒绝音频权限再进入 | 显示权限说明页，有"去设置"按钮，不崩溃 | ⬜ |
| A5 | 点击任意歌曲 | 开始播放；锁屏/切后台继续播放 | ⬜ |
| A6 | 通知栏与锁屏 | 显示封面/歌名，上一首/暂停/下一首可用 | ⬜ |
| A7 | 播放页：拖动进度、上一首/下一首、随机、循环（列表循环 ↔ 单曲循环 ↔ 关） | 全部生效 | ⬜ |
| A8 | 拔出有线耳机 / 断开蓝牙 | 立即暂停 | ⬜ |
| A9 | 耳机线控按播放/暂停 | 生效 | ⬜ |
| A10 | 播放中来电 | 暂停；挂断后恢复 | ⬜ |
| A11 | 播放中划掉后台卡片再打开 App | 若被系统杀死：重新打开后恢复上次曲目与进度，**不自动播放** | ⬜ |
| A12 | 排序切换标题/歌手/专辑；搜索关键词 | 中文按拼音排序；搜索实时过滤 | ⬜ |
| A13 | 快速滚动列表 | 不明显卡顿，封面逐步加载不错位 | ⬜ |
| A14 | 手机里没有任何音频文件时（或全部被过滤） | 显示"未发现本地音乐"，不崩溃 | ⬜ |

国产 ROM（小米/华为/OPPO/vivo 等）补充：若 A5/A11 被杀，请在系统中为 App 关闭电池优化并在最近任务里锁定。

## 6. 执行记录

| 时间 | 任务 | 结果 / 问题与处理 |
|---|---|---|
| 2026-12-29 | T0 | E 盘 66GB 可用；curl/unzip/tar 可用；`dl.google.com`、阿里云、清华、腾讯镜像直连可达；WebFetch 无法访问 developer.android.com，改用 `developer.android.google.cn` |
| 2026-12-29 | 版本调研 | 最新稳定版：AGP 9.5.3、Gradle 9.9.4、Kotlin 2.4.21/2.5.0、Compose BOM 2026.12.00、Media3 1.11.2、Coil 3.7.0、Coroutines 1.11.0。AGP 9.5 最低 Gradle 9.6.0 / JDK 17 / Build Tools 36.0.0，支持 API 37。SDK 平台带小版本号（`android-37.0/37.1/37.2`） |
| 2026-12-29 | T3 | JDK 17.0.21.1+2（Temurin）装到 `E:/programefiles/jdk17`，SHA-256 与 Adoptium 官方 API 一致；未改系统 JAVA_HOME/PATH |
| 2026-12-29 | T4 | `sdkmanager` 已废弃，改用 `android` CLI（其自身运行时约 259MB，通过 `ANDROID_USER_HOME` 指到 E 盘；C 盘误装的已删除）。组件安装成功，`adb version` 37.0.3 正常 |
| 2026-12-29 | T5 | Gradle 9.9.4 装到 `E:/programefiles/gradle`；wrapper 生成时官方分发地址连通性校验失败，改用腾讯镜像 URL + distributionSha256Sum 校验；`gradlew --version` 验证通过，缓存在 `E:/programefiles/gradle-home` |
| 2026-12-29 | T6 首次构建 | 失败 2 项：① 存根 Service 未实现抽象方法（预期）；② Compose 1.13.1 / Coil 3.7.0 的 AAR metadata 要求 compileSdk ≥ 37.1 → 补装 `platforms;android-37.2`，DSL 写法 `compileSdk = 37; compileSdkMinor = 2`（AGP 9 新增 minor 属性）。修复后 `assembleDebug` 成功 |
| 2026-12-29 | T7–T12 | 全量功能代码一次写完，三轮编译收敛：① Coil `components` 是接收者 lambda；② `BitmapImage` 构造器 internal → 改返回 `SourceFetchResult`，解码/降采样交给 Coil（更简洁）；③ `compareBy(comparator, selector)` 推断问题 → 显式 Comparator；④ `saved` 空安全；⑤ `onPlaybackResumption` 换非废弃三参数重载；⑥ Sort 图标换 AutoMirrored。剩余 1 条警告：Material3 旧版 Slider 重载已标废弃，功能正常，V1 保留 |
| 2026-12-29 | T13 | keystore 生成（密码在 `keystore/keystore.properties`；`storeFile` 需写相对工程根目录的路径，第一次写错导致 validateSigningRelease 失败）；`assembleRelease` 成功 2.48MB；apksigner/aapt2 静态检查全部通过（包名 com.jhkj.localmusic、targetSdk 37、6 项权限 + Media3 自动注入的 ACCESS_NETWORK_STATE、PlaybackService 带 MediaSessionService action） |
| 2026-12-29 | v1.0.1（versionCode 2） | 用户真机首轮试用反馈三处：① 播放进度不动 → 播放位置自然推进不触发 Player 事件，改为 500ms 轮询驱动 StateFlow；② 标题看不清 → 根因是根布局无 Surface，深色模式下 LocalContentColor 落到默认黑色，包一层 Surface 修复；搜索框改浅色圆角填充；迷你条/播放页加滑动过渡；③ 应用名定为 HMusic。重出包 2.50MB，badging 确认 label=HMusic、versionName=1.0.1 |
| 2026-12-29 | v1.0.2（versionCode 3） | 用户反馈：① 进度轮询 500ms 改 1000ms；② 无封面占位块改暖色底 + 居中大写 "H"（播放页 displayLarge 大字，列表/迷你条 titleMedium 小字；深浅主题各配一组暖色），用 SubcomposeAsyncImage 按 painter.state 区分成功/占位，不遮挡已加载封面。重出包 2.50MB |
| 2026-12-29 | v1.0.3（versionCode 4） | 用户反馈四项：① 占位 H 放大（播放页 88sp）；② 列表点击正在播放的歌 → 直接展开播放页，不打断/重头播放；③ 进度条指针改 3dp×10dp 细竖条（换用 SliderState 新版 API + 自定义 thumb，onValueChange 为必填参数，isDragging 期间不覆盖轮询进度）；④ 顶栏标题改 HMusic。重出包 2.50MB |
| 2026-12-29 | v1.0.4（versionCode 5） | 曲库干净度：MediaStore 取 DATA 路径；内置噪音文件夹自动排除（父文件夹名含 record/录音/voicemail/micromsg/wechat/voice_note，仅匹配直接父级避免误伤）；LibraryPrefs（DataStore）持久化隐藏歌曲/文件夹与排序记忆；长按歌曲 → 隐藏这首/隐藏整个文件夹，Snackbar 可撤销；有隐藏内容时顶栏出现"隐藏管理"对话框可恢复。空态拆分：曲库为空（圆形图标徽章 + 新文案 + 刷新按钮）与搜索无结果（一键清空）分开展示。交互五项：启动自动定位到正在播放的歌；迷你条底部 2dp 进度线；播放行三根跳动均衡器竖条；播放页下滑 240px 手势关闭；排序偏好跨启动记忆。重出包 2.56MB |
| 2026-12-29 | v1.0.5（versionCode 6） | ① 关于入口：顶栏 Info 图标 → 对话框（版本 / 作者 MrH / 一句话说明）；② 定时关闭：播放页 Bedtime 图标 → 不开启 / 播完当前歌曲 / 15/30/60 分钟，走 MediaController 自定义命令（需 onConnect 放行 SessionCommand）在服务端计时暂停，Snackbar 反馈；③ 桌面小组件：RemoteViews 自研（封面+歌名歌手+播放暂停+下一首，点整体回应用户界面），按钮用 MEDIA_BUTTON 键码广播经 media3 MediaButtonReceiver 转发给会话，服务端监听播放事件推送更新。aapt2 确认 HMusicWidgetProvider 与 MediaButtonReceiver 已注册。重出包 2.57MB |
| 2026-12-29 | v1.0.6（versionCode 7）修复 | 用户报告两项回归：① 无法播放 → 定位到 v1.0.5 为定时关闭覆写的 `MediaSession.Callback.onConnect`（自定义命令需在连接时放行，改变了默认连接结果语义）；回退该覆写恢复默认连接，定时关闭改用**应用内广播**（`Intent.setPackage` 直达服务，registerReceiver 接收），播放链路回到 v1.0.3 已验证状态；同时 `resolve()` 加兜底：元数据查询失败时直接按 id 拼 URI，保证点击必响。② 隐藏管理显示 `#数字` → 根因是隐藏的歌已不在曲库列表里，按 id 在列表内查不到；新增 `MusicRepository.songsByIds()`（IN 查询），PlayerRoot 维护 `hiddenSongTitles` 映射并传入对话框。重出包 2.57MB |
| 2026-12-29 | v1.0.7（versionCode 8）热修 | 用户报告 v1.0.6 **应用无法打开**：根因是 Android 13+ 动态注册广播接收器必须声明 `RECEIVER_EXPORTED/RECEIVER_NOT_EXPORTED`，否则抛 SecurityException；播放服务在应用启动绑定时创建，服务崩溃连带应用进程被杀。修复：改用 `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`（兼容全版本）。同日起：项目初始化 git 仓库（此前无版本控制导致无法回退旧版本）；`releases/` 目录开始归档每个版本的签名 APK。重出包 2.57MB |
| 2026-12-29 | v1.0.8（versionCode 9） | 用户确认播放已恢复。四项调整：① 月亮（定时关闭）图标从播放控制行移到播放页顶栏右侧（与下滑箭头同行，SpaceBetween）；② 进度条指针从细竖条改回 14dp 圆形；③ 播放页控制行最左"交叉箭头"图标确认为随机播放开关（保留）；④ 定时关闭对话框选项前显示对勾标记当前选择，选择持久化到 LibraryPrefs（sleep_timer_option），重开对话框可见。重出包 2.57MB，归档 releases/HMusic-1.0.8.apk |
| 2026-12-29 | v1.0.9（versionCode 10） | 收藏功能落地（用户确认方案后实施）：LibraryPrefs 增 liked_song_ids；列表行尾小心形（Favorite/FavoriteBorder，收藏瞬间 1.5→1.0 回弹）；播放页控制行首位大心形；顶栏"只看收藏"切换（红心/描边心）；空收藏单独空态。定时关闭对话框：宽 280dp（usePlatformDefaultWidth=false）、选项 Row 左对齐、对勾前置、默认勾"不开启"（sleepTimerOption 默认 0）。指针改淡紫圆点（0xFFB6A6E7）+ 红色径向渐变光晕。无封面占位块（播放页）增加 9s 旋转暖色 sweep 渐变 + H 字母 2.2s 呼吸缩放。重出包 2.59MB，归档 releases/HMusic-1.0.9.apk |
| 2026-12-29 | v1.0.10（versionCode 11）修复 | 用户反馈：① 定时选项点击后的提示条去除（对勾已表达状态，SnackbarHost 从播放页移除）；② 进度条无法拖动、点击即"暂停后自动播放"→ 两个叠加原因：整页挂的下滑手势与进度条水平拖动抢事件（手势只保留在封面区域）、每秒进度回写在拖动中覆盖圆点（改为拖动期间冻结回写，onValueChange 置 dragInProgress）；③ 指针"四周黑色"为轨道透出 → 指针加与页面同色底盘遮轨道，红色光晕改为环形渐变（0.62 处最亮向外淡出）。重出包 2.59MB，归档 releases/HMusic-1.0.10.apk |
| 2026-12-29 | v1.0.11（versionCode 12）修复 | 用户反馈 1.0.10 仍有问题：① 下滑关闭手势彻底移除（用户接受左上箭头收起）；② 指针"左右好几十 px 黑底"即为自绘底盘/光晕在深色主题下的观感 → 移除底盘与光晕，指针仅保留 14dp 淡紫圆点（0xFFB6A6E7）；③ 拖动冻结改三重判定：interactionSource（Press/Release）+ onValueChange 置位 + SliderState.isDragging，任一激活即冻结每秒进度回写。重出包 2.59MB，归档 releases/HMusic-1.0.11.apk |
| 2026-12-29 | v1.0.12（versionCode 13）修复 | 用户截图证实：此 Compose 版本的 Material3 Slider 为"粗轨道"风格（轨道 ~20dp 厚、圆点嵌在轨道内、右端有默认停点），样式参数无法改出"细线+外置圆点"。放弃调参，**进度条完全自绘**（ProgressSlider）：4dp 细轨道（已播=primary / 未播=surfaceContainerHighest）+ 14dp 淡紫圆点外置滑动，触摸区 28dp；手势 = detectTapGestures（点按跳转）+ detectHorizontalDragGestures（拖动，dragFraction 本地驱动天然冻结回写，松手跳转）。同时移除 M3 Slider 相关代码。已知现象备注：用户通过微信传入的 mp3 若未被 MediaStore 索引，服务端 resolve 走兜底（仅 id+URI）→ 播放页显示"未知歌曲"，功能正常；后续可触发媒体扫描改善。重出包 2.57MB，归档 releases/HMusic-1.0.12.apk |
| 2026-12-29 | v1.0.13（versionCode 14）修复 | 用户反馈拖动/点按后圆点回原点 + 右侧时间乱码（截图显示 -1537222867280912:-55 = TIME_UNSET）→ 根因：冷启动恢复只 setMediaItems 未 prepare，时长未知、seek 无效。修复：恢复后 `prepare()` 但不 `play()`（保持暂停）。同轮：占位块显示歌曲首字（列表行/迷你条/播放页大图，未知显示 H，ArtworkPlaceholder 增加 label 参数）；三根竖杠仅播放时跳动、暂停时静止（SongListScreen 增 isPlayingNow 参数）；formatDuration 对负值返回 "--:--"。重出包 2.57MB，归档 releases/HMusic-1.0.13.apk |
| 2026-12-30 | v1.0.14（versionCode 15） | 用户澄清占位块规则：**列表小框 = 歌名首字；播放页大框 = 品牌字母 H（旋转渐变与呼吸动画不变）**。按此修正（v1.0.14 初版曾把播放页也改成首字，已回退）。同轮：播放页/迷你条的歌名、歌手、封面改为**以曲库数据优先**（currentSong 从列表查得，播放器元数据兜底），修复未索引歌曲在播放页显示"未知歌曲"的问题；冷启动恢复 prepare 不 play（承接 v1.0.13）。重出包 2.57MB，归档 releases/HMusic-1.0.14.apk |
| 2026-12-30 | v1.0.15（versionCode 16）修复 | 用户反馈进度条左侧时间两问题：① 歌曲走到最后显示 51s 而歌长 50s → mp3 时长为估算值，播放器在结尾的采样位置会略超标称时长，显示层将位置钳制在 [0, duration]；② 有时启动播放后走了一次仍显示 0:00 → 轮询协程若遇单次异常会整条死亡，此后只剩稀有事件刷新；改为 runCatching 容错，异常不再终止循环。另：播放器时长未就绪（TIME_UNSET）时回退曲库中该歌的 durationMs 作分母。重出包 2.57MB，归档 releases/HMusic-1.0.15.apk |
| 2026-12-30 | v1.0.16（versionCode 17） | 用户反馈播放中拖回起点后"圆点走了一次，左侧时间还是 0:00" → seek 后界面要等下一次轮询（最长 1s）才同步，叠加整秒格式化（<1s 显示 0:00）造成滞后感。修复：PlayerConnection.seekTo 在 seekTo 后立即 snapshot 同步一次 StateFlow，拖动/点按松手的瞬间圆点与时间即到位，之后恢复 1s 节奏。备注：拖回起点后开始播放的前 1 秒显示 0:00 属整秒格式的正常表现。重出包 2.57MB，归档 releases/HMusic-1.0.16.apk |
| 2026-12-30 | v1.0.17（versionCode 18） | 用户发现列表显示 42s 而播放页右侧 41s → 列表时长来自 MediaStore 估算值，播放页来自播放器实测文件时长（mp3 两者常见 ±1s 偏差，实测值更准）。对齐策略：正在播放的歌曲，其列表行时长实时替换为播放器实测时长（displayed 计算中 map 替换，remember 键含 playingSongId/durationMs，不随每秒位置刷新重算）；其余歌曲保持媒体库估算值，播到时同样对齐。重出包 2.57MB，归档 releases/HMusic-1.0.17.apk |
| 2026-12-30 | v1.0.18（versionCode 19） | 桌面图标右下角增加白色圆徽章 + 绿色 H 字母（音符缩小让位）。技术要点：自适应图标会被启动器圆 mask 裁剪，徽章圆心 (76,76) r15 的最远点距画布中心约 46 < 裁剪半径 54，各形状面罩下均可完整显示；API 24/25 回退图标同步更新。重出包 2.57MB，归档 releases/HMusic-1.0.18.apk |
| 2026-12-30 | v1.0.19（versionCode 20） | 图标设计调整：音符恢复居中原始大小（scale 3 / translate 18），右下角白色徽章叠压音符一角，形成印章式叠压效果。重出包 2.57MB，归档 releases/HMusic-1.0.19.apk |
| 2026-12-30 | v1.0.20（versionCode 21） | 图标定稿：去掉右下徽章（用户反馈突兀），音符居中不变，绿色 H 字母写入音符头部白色圆圈内（头部圆画布坐标圆心 54,69 半径 12，H 尺寸 10×11，圆内边距充足）。重出包 2.57MB，归档 releases/HMusic-1.0.20.apk |
| 2026-12-30 | v1.0.21（versionCode 22）修复 | 用户反馈 H 应左移（头部圆靠左）。几何核算：音符路径解析出头部圆局部坐标圆心 (10,17) 半径 4（非图形包围盒中心 12,17），画布映射后圆心 (48,69) 半径 12；原 H 中心 x=54 偏右 6。修正：H 移至 x 43..53（中心 48），y 不变。重出包 2.57MB，归档 releases/HMusic-1.0.21.apk |

## 7. 回退与清理

- 环境全部位于 `E:/programefiles/`（`jdk17`、`android-sdk`、`gradle`、`gradle-home`、`_installers`），删除对应目录即可完全卸载，不留注册表与环境变量改动；
- 工程构建产物在 `app/build/` 与 `gradle-home`，`gradlew clean` 可清理工程内产物；
- `keystore/` 一旦用于安装到手机，**不可删除或更换**（否则无法覆盖升级），请另行备份。
