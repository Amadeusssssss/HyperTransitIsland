# HyperTransitIsland

独立的高德地图公交/地铁导航超级岛 LSPosed 模块（libxposed API 102），从 [HyperMusicCover](https://github.com/zyl6932/HyperMusicCover) 拆分而来，用于高频独立迭代，同时兼容与原版 `HyperMusicCover` 共存。

## 作用域

- `com.autonavi.minimap`（高德地图）
- `com.android.systemui`（系统界面：仅做 `AmapFocus` 焦点授权放行与 `RideCodeExit` 出站识别）

## 与 HyperMusicCover 共存

- **自动接管旧版公交岛**：拦截上游 HMC 发出的 `id=1239, channel="mc_transit"` 通知，避免双岛闪烁。
- **同步锁屏展示（可选）**：开启后将实时行程 JSON 转发给 HMC 的 SystemUI 接收器（`AmapTransitScene`），保留锁屏逐站页。

## 本地构建（零后台模式）

本工程默认配置 `org.gradle.daemon=false`，配合便携版 JDK 21 使用，构建结束后不留后台进程：

```powershell
$env:JAVA_HOME = "D:\Software\jdk-21"
.\gradlew.bat testDebugUnitTest --no-daemon
.\gradlew.bat assembleRelease --no-daemon
```
