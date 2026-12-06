# HyperTransitIsland 多会话交接档案

> 本文件供后续 AI 会话快速恢复上下文使用，避免重复扫描整个仓库、节省 token。

## 1. 工程与环境信息
- **仓库路径**：`d:\Work\Code\VSCode\HyperTransitIsland`
- **包名 / applicationId**：`io.github.amadeusssssss.hypertransit`
- **LSPosed 作用域**：`com.autonavi.minimap`、`com.android.systemui`
- **便携 JDK**：`D:\Software\jdk-21`（Eclipse Temurin 21，无服务/无后台进程）
- **Android SDK**：`C:\Users\Caelum\AppData\Local\Android\Sdk`（已写入 gitignored 的 `local.properties`）
- **零后台构建命令**（`gradle.properties` 已设 `org.gradle.daemon=false`）：
  ```powershell
  $env:JAVA_HOME = "D:\Software\jdk-21"
  .\gradlew.bat testDebugUnitTest --no-daemon
  .\gradlew.bat assembleRelease --no-daemon
  ```

## 2. 模块边界（刻意不搬的内容）
本模块只负责**高德公交/地铁超级岛 v7**（含步行衔接、15 步 Showcase、刷卡/乘车码提前结束到站）：
- **留在上游 `HyperMusicCover`**：`AmapTransitScene`（锁屏沉浸逐站页）、`AmapNavScene`（步行/骑行锁屏地图）、`MetroCodeIsland`（小爱建议乘车码岛）、`TransitRear`（背屏卡片）。

## 3. 核心架构与文件索引
- [TransitContract.kt](app/src/main/java/io/github/amadeusssssss/hypertransit/TransitContract.kt)：隔离常量（包名、Action `AMAP_PROBE` / `RIDE_EXIT`、渠道 `ht_transit`、所有权标记 `ht_transit_owner`、Prefs key）。
- [Main.java](app/src/main/java/io/github/amadeusssssss/hypertransit/Main.java) & [Xp.java](app/src/main/java/io/github/amadeusssssss/hypertransit/Xp.java)：API 102 入口与反射/Hook 封装。
- [AmapHost.kt](app/src/main/java/io/github/amadeusssssss/hypertransit/transit/AmapHost.kt)：高德主进程初始化、读取 `RemotePreferences`、广播接收（probe / exit / settings sync）。
- [AmapTransitIsland.kt](app/src/main/java/io/github/amadeusssssss/hypertransit/transit/AmapTransitIsland.kt)：v7 超级岛通知构建与发送 + `shouldSuppressForeignTransitNotification`（拦截上游 HMC `mc_transit` 1239 通知）。
- [AmapTransitShare.kt](app/src/main/java/io/github/amadeusssssss/hypertransit/transit/AmapTransitShare.kt)：103/113 通道状态机与 `forwardHmcLockscreen`（转发至 `com.os4.musiccover.PROBE`）。
- [AmapFocus.java](app/src/main/java/io/github/amadeusssssss/hypertransit/transit/AmapFocus.java) & [RideCodeExit.kt](app/src/main/java/io/github/amadeusssssss/hypertransit/transit/RideCodeExit.kt)：SystemUI 侧焦点授权放行与出站事件广播。
- [MainActivity.kt](app/src/main/java/io/github/amadeusssssss/hypertransit/MainActivity.kt)：Compose + miuix 轻量设置与 15 步 Showcase 调试页。

## 4. 变更记录与验证状态
- **2026-12-06**：完成从 `HyperMusicCover` 独立拆分、配置便携 JDK 21、补齐 GitHub Actions 与共存单测。
- **本地验证**：
  - `.\gradlew.bat testDebugUnitTest --no-daemon`：46/46 通过（`AmapTransitCardTest` 14、`AmapTransitFocusTest` 28、`TransitCoexistenceTest` 4），0 失败、0 跳过。
  - `.\gradlew.bat assembleRelease --no-daemon`：`BUILD SUCCESSFUL`，生成 `app/build/outputs/apk/release/app-release.apk`（0.94 MB）。

## 5. 下一步待办
- 真机安装验证：勾选高德地图与系统界面，确认 15 步 Showcase 与实际导航表现，以及与原版 HMC 同时开启时的共存/锁屏转发效果。
- 向上游 `HyperMusicCover` 提轻量 PR：当检测到独立模块时自动退让（可选增强）。
- 积累 2~3 个稳定迭代后，按主题拆小 PR 反哺上游 `HyperMusicCover`。
