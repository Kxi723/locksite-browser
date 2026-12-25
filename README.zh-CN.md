<p align="center">
  <a href="./README.md">English</a> | <strong>简体中文</strong>
</p>

# PrivaXI

一款轻量级（约 1.3 MB）、免登录的 Android 浏览器，基于 Kotlin、Jetpack Compose 与 Android WebView 开发，主打纯净浏览、防广告跳转锁定与全屏看影片体验。

## 下载安装

直接前往 [GitHub Releases](https://github.com/Kxi723/locksite-browser/releases) 页面下载最新版本的正式签名 APK，安装到 Android 手机即可使用（支持 Android 7.0 及以上）。

## 核心功能

- **紧凑地址栏与长条编辑面板**：顶部配备后退/前进按钮与紧凑 URL 显示条；点击地址栏即弹出全宽多行网址编辑面板，方便查看长链接、修改、粘贴或搜索。
- **防跳开关（域名锁定）**：
  - 位于底部居中位置，默认**关闭**，可随时手动开关。
  - 开启后会锁定当前网站的主域名（如 `a.com` 及 `*.a.com`），自动拦截跨域名广告跳转、`target="_blank"` / `window.open()` 广告弹窗、唤起外部 App 链接（`intent://`、`market://` 等）以及外部域名的偷偷下载，同时正常放行站内嵌入式视频播放器。
- **纯本地收藏夹（无需登录）**：100% 本地离线存储，无账号、无云同步。点击底部星标一键收藏当前网页，点击右上角收藏夹按钮可管理或手动添加网址。
- **全屏看影片**：完整支持 HTML5 `<video>` 全屏播放，自动进入沉浸式全屏（隐藏状态栏与导航栏）、横屏播放、保持屏幕常亮，按返回键平滑退出全屏。
- **安全文件下载**：接入 Android 系统下载管理器（保存至手机 `Download` 文件夹），下载前弹出确认框显示文件名、大小和来源网址，防止广告网页静默下载垃圾 APK。
- **深色一体化界面**：采用 `#111621` 深色与 `#4E6FA3` 钢蓝配色，透明沉浸式系统栏，与手机底部导航条无缝融合。

## 从源码编译

<details>
<summary>适合想在本地修改代码或自行打包的开发者展开查看</summary>

1. 用 **Android Studio** 打开本项目，或通过终端使用 Gradle Wrapper 编译：

```powershell
# 编译 Debug 版 APK
.\gradlew.bat assembleDebug

# 编译签名 Release 正式版 APK（需本地配置 keystore.properties）
.\gradlew.bat assembleRelease
```

2. 编译产物路径：
   - Debug APK：`app/build/outputs/apk/debug/app-debug.apk`
   - Release APK：`app/build/outputs/apk/release/app-release.apk`

</details>
