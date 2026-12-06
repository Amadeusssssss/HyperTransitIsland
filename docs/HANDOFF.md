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

## 4. ADB 免导出调试接口
模块在两个作用域进程内均注册了 `RECEIVER_EXPORTED` 有序广播，可直接通过 ADB 读取实时状态与内存环形日志（最近 100 条）：
- **高德进程**：
  - 状态：`adb shell am broadcast -a io.github.amadeusssssss.hypertransit.AMAP_PROBE -p com.autonavi.minimap --es transit status`
  - 内存日志：`adb shell am broadcast -a io.github.amadeusssssss.hypertransit.AMAP_PROBE -p com.autonavi.minimap --es transit log --es grep "" --ei max 40`
  - Showcase 演示：`adb shell am broadcast -a io.github.amadeusssssss.hypertransit.AMAP_PROBE -p com.autonavi.minimap --es transit showcase --es json 0`（结束：`--es transit end`）
- **SystemUI 进程**：
  - 状态：`adb shell am broadcast -a io.github.amadeusssssss.hypertransit.SYSUI_PROBE -p com.android.systemui --es op status`
  - 内存日志：`adb shell am broadcast -a io.github.amadeusssssss.hypertransit.SYSUI_PROBE -p com.android.systemui --es op log --es grep "" --ei max 40`

## 5. 变更记录与验证状态
- **2026-12-06**：
  - 完成从 `HyperMusicCover` 独立拆分、配置便携 JDK 21、补齐 GitHub Actions 与共存单测。
  - 新增仿 HMC 风格的 miuix 设置界面（含「重启作用域」与双进程注入状态实时探测）、`Xp` 100 条内存环形日志与 `AMAP_PROBE` / `SYSUI_PROBE` ADB 调试接口。
- **本地验证**：
  - `.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon`：46/46 单测通过，`BUILD SUCCESSFUL`（`app-release.apk` 0.94 MB）。
- **真机全链路验收（2026-12-06，无线 ADB `192.168.31.206:32779`）**：
  - `SYSUI_PROBE status`：`version=0.1.0 pid=16439`、`focus hooked=true answered=[canPassXMSPermissioncom.autonavi.minimap]`、`rideExit installed=true`。
  - `AMAP_PROBE status`：`version=0.1.0 pid=14570 takeoverHmc=true forwardHmc=true`。
  - Showcase 第 0 步与第 4 步正常触发；`dumpsys notification` 确认 `0|com.autonavi.minimap|1239` 正常存活（`channel=ht_transit`、`ht_transit_owner=hypertransit`、`focusType=CUSTOM|PARAMS`、四套 `miui.focus.rv*` 齐全），无 `onAuthFailed`。
  - `AMAP_PROBE log` 与 `SYSUI_PROBE log` 正常返回环形缓冲日志，无异常。

## 6. 下一步待办
- **UI 整理（下次有 UI 变更时顺带清理）**：设置页「重启作用域」按钮目前在顶栏、状态卡、维护分组重复出现，后续合并精简只保留一处即可。
- 实际公交/地铁通勤路测，验证高德真实 103/113 通道数据与 HMC 共存/锁屏同步表现。
- 向上游 `HyperMusicCover` 提轻量 PR（检测到独立模块时自动退让，可选增强）；积累 2~3 个稳定迭代后按主题拆小 PR 反哺上游。
