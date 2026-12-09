# MK音乐 (Android 原生极简音乐播放器)

一款**轻量化、极省电、无广告、无会员**的原生 Android 音乐与电台播放器（Kotlin + Jetpack Compose + Media3 + QuickJS）。

## 核心特性

- **无白边磨砂大卡片 UI + 深浅双主题**：浅色云雾磨砂与深色烟熏磨砂随系统自动切换（也可在设置中手动切换），零冗余参数标签、能用图标绝不堆字、全屏零重复功能入口。
- **Q 弹流畅动效**：顶部 `在线 · 电台 · 曲库` 三格弹性滑动切换；大卡片横滑搭配液滴蠕动指示器；全屏播放页采用物理弹簧展开与主页纵深微缩退后。
- **破格零误触播放页**：上半屏 65% 全出血封面海报自然雾化融入背景，轻触封面虚化出全屏流动歌词；独立的**防误触弹性液态进度胶囊**（按住拖拽弹性变高）与下方极简三键播控物理隔离；定时关闭、5 段均衡器与音频信息优雅收纳于右上角 `···`。
- **双协议音源插件引擎（QuickJS 沙盒）**：App 本体 100% 纯净不含任何版权接口，支持在 **设置 → 音源插件管理** 中通过本地 `.js` 文件或 URL 自行导入：
  - **洛雪音乐（LX Music）自定义源 `.js` 脚本**（完整桥接 `globalThis.lx` 事件、请求与音源解析）
  - **MusicFree 标准 `.js` 插件**（支持动态分区、热门榜单、全网搜索、歌词与播放地址解析）
- **内置精选公开电台与 AI / 资讯播客**：
  - 音乐直播（零广告）：SomaFM Groove Salad / Sonic Universe 爵士 / Fluid Lo-Fi / Drone Zone 纯音、Radio Paradise Mellow Mix
  - 新闻与每日最新资讯：声动早咖啡（每日中文商业与科技早报 RSS）、BBC World Service 24h、NPR News Live
  - AI 与前沿科技：硅谷101、Latent Space (AI Engineer)、Practical AI
  - 全球公开 FM：接入开源免费 Radio Browser API，并支持自由添加自定义直播流或 RSS 播客链接
- **本地无损曲库 & 省电内核**：基于 Android `MediaStore` 自动扫描本地 `FLAC / WAV / MP3 / M4A / OGG` 与同名 `.lrc` 歌词；底层采用 Google 官方 **Media3 (ExoPlayer) + Foreground MediaSessionService** 与 LRU **边听边存**缓存，支持锁屏大封面播控、耳机线控与来电避让。

## 本地编译方式

```powershell
$env:JAVA_HOME = "D:\android studio\jbr"
$env:GRADLE_USER_HOME = "D:\anzhuokaifahuanchun\.gradle"
$env:ANDROID_HOME = "D:\android\Sdk"
.\gradlew.bat assembleDebug
```

编译产物位于：`app/build/outputs/apk/debug/app-debug.apk`
