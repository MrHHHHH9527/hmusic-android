# HMusic

> 轻量级安卓本地音乐播放器 / A lightweight offline music player for Android.
> Kotlin + Jetpack Compose + Media3，单模块，无广告、无联网、数据只留在手机里。

[![Release](https://img.shields.io/badge/release-v1.0.21-blue)](../../releases)
[![MinSdk](https://img.shields.io/badge/minSdk-24-green)](#)
[![License: MIT](https://img.shields.io/badge/license-MIT-yellow)](LICENSE)

## 功能特性

- **本地曲库**：扫描手机中的 mp3 / flac / aac / m4a，自动排除录音、微信语音等噪音文件夹
- **完整播放**：暂停/继续/上一首/下一首、进度拖动与点按跳转、随机 / 列表循环 / 单曲循环
- **后台播放**：通知栏与锁屏控制、耳机线控、拔线自动暂停、来电自动暂停恢复
- **封面与占位**：优先读取文件内嵌封面，无封面时显示暖色渐变 + 歌名首字动画占位
- **收藏**：列表与播放页一键收藏，"只看收藏"筛选
- **隐藏黑名单**：长按隐藏单曲或整个文件夹（可撤销、可恢复），曲库只剩想听的
- **排序与搜索**：标题 / 歌手 / 专辑按中文拼音排序，实时过滤搜索
- **定时关闭**：播完当前歌曲或 15 / 30 / 60 分钟后停止，锁屏后台均生效
- **桌面小组件**：封面 + 歌名 + 播放控制，点按直达应用
- **记忆恢复**：重启应用恢复上次队列与进度（保持暂停），排序偏好跨启动记忆

## 截图

| 全部歌曲 | 播放页 | 收藏与播放中 |
|:---:|:---:|:---:|
| <img src="docs/screenshots/list.jpg" width="270"/> | <img src="docs/screenshots/player.jpg" width="270"/> | <img src="docs/screenshots/favorites.jpg" width="270"/> |

## 技术栈

| 项目 | 选型 |
|---|---|
| 语言 | Kotlin 2.4 |
| UI | Jetpack Compose（Material 3，BOM 2026.12） |
| 播放 | Media3 / ExoPlayer 1.11（`MediaSessionService`） |
| 曲库 | `MediaStore.Audio` 查询，无自建数据库 |
| 封面 | Coil 3 + 自定义 Fetcher（内嵌图 → 专辑封面 URI → 首字占位） |
| 持久化 | DataStore Preferences（队列 / 进度 / 收藏 / 隐藏 / 偏好） |
| 构建 | Gradle 9.9 + AGP 9.5（内置 Kotlin）+ JDK 17，compileSdk 37 / minSdk 24 |

架构说明：单模块。`PlaybackService`（`MediaSessionService`）唯一持有 ExoPlayer 与 MediaSession，
队列 / 模式 / 状态以播放器为准；UI 通过 `MediaController` 读写，`PlayerConnection` 只做状态到
`StateFlow` 的转发，不另存业务状态。曲库读取走 `MusicRepository`（MediaStore），偏好持久化在
`LibraryPrefs` / `PlayerStateStore`（DataStore）。

## 下载安装

前往 [Releases](../../releases) 下载 `HMusic-x.y.z.apk` 安装（覆盖安装请保持同一签名版本）。

## 构建方法

**方式 A：Android Studio**（Hedgehog 及以上）打开工程根目录，直接 Run。

**方式 B：命令行**（无需 Android Studio）

1. 安装 JDK 17 与 Android SDK（cmdline-tools + platform-tools + platforms;android-37 + build-tools;36.0.0）；
2. 工程根目录提供了环境脚本 `env.cmd`（cmd）/ `env.sh`（Git Bash），把其中的路径改成你的 SDK / JDK 位置后执行；
3. `./gradlew assembleRelease` 出包（`app/build/outputs/apk/release/`）。

> 依赖默认走阿里云镜像 + 官方仓库兜底（见 `settings.gradle.kts`）；Gradle 分发包走腾讯镜像（见
> `gradle/wrapper/gradle-wrapper.properties`），国内网络可直接构建。

## 项目结构

```
app/src/main/java/com/jhkj/localmusic/
├── data/          # Song、MusicRepository（MediaStore）、PlayerStateStore / LibraryPrefs（DataStore）
├── playback/      # PlaybackService（MediaSessionService）、桌面小组件、定时关闭广播
└── ui/            # Compose 界面：列表 / 迷你条 / 播放页、PlayerConnection、封面 Fetcher
```

## 已知限制

- 未被系统媒体库索引的文件（如刚通过聊天软件接收）播放正常，但通知栏可能显示"未知歌曲"；
  用文件管理器将其移至 `Music/` 目录让系统扫描即可恢复；
- 桌面小组件不显示实时进度（小组件刷新机制限制）；
- 暂不支持歌词、均衡器、在线流媒体。

## License

[MIT](LICENSE)
