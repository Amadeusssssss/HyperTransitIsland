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
- **全自动沿高德轨迹巡航（免 RouteSim）**：
  - 高德里点「开始导航」后，运行 `pwsh -File tools/auto-drive.ps1`（支持 `-StepMeters 25 -IntervalMs 1100` 等慢速参数）：自动拉取真实 `type 24` 计划坐标并通过高德进程内 `AmapMockLocation`（`AMAP_PROBE --es transit mock_loc`）沿线注入定位并屏蔽室内 Wi-Fi/基站干扰，结束后自动清理并拉取 100 条日志。

## 5. 变更记录与验证状态
- **2026-12-06**：
  - 完成从 `HyperMusicCover` 独立拆分、配置便携 JDK 21、补齐 GitHub Actions 与共存单测。
  - 新增仿 HMC 风格的 miuix 设置界面（含「重启作用域」与双进程注入状态实时探测）、`Xp` 100 条内存环形日志与 `AMAP_PROBE` / `SYSUI_PROBE` ADB 调试接口。
  - 修复真机首轮模拟暴露的 4 个问题：1 站直达短程收到 `tipType=16/8` 后切入乘车态、`dismissAll` 复位 `navigating`、内存日志补全 `pill / L1 / L2 / L3 / ETA / footer`、精简设置页只保留一个「重启作用域」按钮。
  - 新增 `AmapMockLocation` 进程内调试定位注入并升级 `tools/auto-drive.ps1`，完成单段短程、公交+双地铁、四段混合、三段纯地铁、三段纯公交全量真机巡航测试（详见 [TEST_REPORT_2026-12-06.md](TEST_REPORT_2026-12-06.md)）。
- **本地验证**：
  - `.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon`：47/47 单测通过，`BUILD SUCCESSFUL`。
- **真机全链路验收（2026-12-06，无线 ADB `<device-ip>:<port>`）**：
  - `SYSUI_PROBE status`：`version=0.1.0`、`focus hooked=true`、`rideExit installed=true`。
  - 新版 Showcase 与 5 组真实高德多形态路线全量巡航日志验证通过。

## 6. 下一步待办
- **集中打磨修复清单（详见 [TEST_REPORT_2026-12-06.md](TEST_REPORT_2026-12-06.md) 第三节 `#1 ~ #7`）**：
  - `#1` 即将下车卡片 `L3` 过滤纯「正常」（保留 `只出不进` 等异常状态）。
  - `#2` 站内换乘实时剩余距离归零后，不再回弹成静态计划总距离。
  - `#3` 长站名触发 `eta=xx:xx到` 末字截断优化（避免出现半个词「到」）。
  - `#4` 换乘胶囊右侧方向统一保留「往」前缀（修复 `机场北(T2)` / `广州南站总站` 缺 `往`）。
  - `#5` 较长公交线路名换乘胶囊截断优化（如 `B7路快线` → `B7路快`）。
  - `#6` 同站/极近公交站换乘（`<= 15m`）改显示 `同站换乘`，避免 `站内换乘 1米` / `站外步行 1米`。
  - `#7` 重绘 20dp 公交/地铁胶囊圆标（`AmapTransitFocus.cachedCircleIcon`），拉开两者视觉区分度。
- 在模块设置页增加「进程内模拟定位调试开关」（便于真机免外部工具直接模拟定位调试）。
- 向上游 `HyperMusicCover` 提轻量 PR（检测到独立模块时自动退让，可选增强）；积累 2~3 个稳定迭代后按主题拆小 PR 反哺上游。
