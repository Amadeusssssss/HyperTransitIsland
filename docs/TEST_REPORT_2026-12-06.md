# HyperTransitIsland 真机全链路测试报告（2026-12-06）

## 一、测试环境与自动化巡航方案演进

### 1.1 设备与模块环境
- **包名**：`io.github.amadeusssssss.hypertransit`（`version=0.1.0`）
- **作用域**：`com.autonavi.minimap`（高德地图）、`com.android.systemui`（系统界面）
- **调试通道**：无线 ADB（`<device-ip>:<port>`）+ 双进程免导出探测广播（`AMAP_PROBE` / `SYSUI_PROBE`）+ `Xp` 100 条环形内存日志
- **前置已验证**：
  - `SYSUI_PROBE status`：`focus hooked=true`、`rideExit installed=true`
  - `AMAP_PROBE status`：`bridge: biz(113)=in channel, 2 devices card=connected`、`mockListeners=2`

### 1.2 定位注入方案演进（系统 `cmd location` → 进程内 `AmapMockLocation`）
1. **系统 `cmd location` + `isMock` 放行（首次尝试）**：
   - 脚本 `tools/auto-drive.ps1` 成功提取 8 个规划锚点并插值 103 步 GPS 坐标，但 `13:07:31 ~ 13:08:58` 期间高德无任何状态推进，停留在 `walk : pill=[步行至 | 石榴岗] L2=[230米 · 约3分钟]`。
   - **根因（`dumpsys location` 实证）**：小米 HyperOS `=MI GTO=` 在室内静止时会移除高德的 `gps` 监听器，且高德在室内优先采用真实 Wi-Fi/网络定位（`hAcc=15.0`），压制了系统级 `gps` test provider。
2. **高德进程内调试定位注入（最终方案）**：
   - 新增 [AmapMockLocation.kt](file:///d:/Work/Code/VSCode/HyperTransitIsland/app/src/main/java/io/github/amadeusssssss/hypertransit/transit/AmapMockLocation.kt)（默认完全休眠，仅在收到 `AMAP_PROBE --es transit mock_loc` 时激活）：
     - Hook `Location.isMock` / `Location.isFromMockProvider` 返回 `false`；
     - Hook `LocationManager.requestLocationUpdates` / `removeUpdates` / `getLastKnownLocation` 接管监听器并直接派发带 `speed`、`bearing`、高德可用坐标的 `Location`；
     - 注入期间屏蔽 `WifiManager.getScanResults` 与 `TelephonyManager.getAllCellInfo`，防止室内真实 Wi-Fi/基站把定位拉回原地；
     - 巡航结束后在 `finally` 中自动执行 `--ez clear true` 还原。
   - 更新 [auto-drive.ps1](file:///d:/Work/Code/VSCode/HyperTransitIsland/tools/auto-drive.ps1) 后，首步即稳定命中 `mock_loc|ok|listeners=2`，成功驱动高德地图完整跑通多种复杂公交/地铁换乘路线。

---

## 二、真机多形态路线实测明细

### 场景 1：1 站直达短程地铁（早期 RouteSim + 修复后复测）
- **路线**：`11号线内环（龙潭 → 大塘，0 between）`
- **初测问题**：`status 2`（WAITING）期间因 `remain` 恒为 1，状态机未置 `departed = true`，导致全程卡在 `WAITING`。
- **修复验证**：`AmapTransitMilestones.rideStatus` 在收到 `tipType == 16 || tipType == 8` 时置 `departed = true`，复测确认 `status 2 -> 4` 正常切入乘车/即将换乘态。

---

### 场景 2：公交 + 双地铁三段换乘（`StepMeters=45m, IntervalMs=700ms`，103 步）
- **路线**：`206路（石榴岗 → 珠影(地铁客村站)1，5 between）→ 3号线（客村 → 广州塔，0 between）→ APM线（广州塔 → 海心沙，0 between）→ 步行至花城广场`
- **核心日志表现**：
  - **步行上车**：`pill=[步行至 | 石榴岗] L1=[步行至 石榴岗] L2=[290米 · 约5分钟] footer=[206 往滘口客运站总站 9分钟 约12分/趟]` → 距站 79m 切入等车。
  - **公交候车**：`pill=[206 往 | 滘口客运站总站] L1=[石榴岗 eta=13:54到达] L2=[往滘口客运站总站] L3=[9分钟 / 约12分钟/趟]`。
  - **公交乘车**：`台涌 → 石榴岗路西 → 江海大道中2 → 赤岗站 → 赤岗路口2`，`下一站` / `当前站` 交替更新，`L2` 显示 `N站后 珠影(地铁客村站)1换 3号线`。
  - **即将换乘**：`pill=[即将换乘 | 珠影(地铁客村站)1] L1=[即将换乘 珠影(地铁客村站)1 eta=13:42到] L2=[步行 212米 至 3号线 客村(A口)]`。
  - **站外换乘地铁**：`pill=[3 请换乘 | 客村·A] L1=[请换乘 客村(A口)] L2=[往天河客运站] L3=[站外步行 212米 · 约5分钟]`。
  - **站内换乘 APM**：`pill=[APM 请换乘 | 往林和西] L1=[请换乘 广州塔 eta=13:32到达] L2=[往林和西] L3=[站内换乘 174米 · 约5分钟]` → `站内换乘 剩 140米`。
  - **终点出站与结束**：`pill=[请出站 | 海心沙·A] L1=[请出站 海心沙(A口)] L2=[步行至 花城广场] L3=[140米 · 约4分钟]` → `10米 · 约1分钟` → `status 7 -> 8`：`pill=[已到达 | 花城广场] L2=[全程约 53分钟 · 本次行程结束]` → 30 秒静默后 `taken down`。
- **观察**：`3号线` 与 `APM线` 均为 0 between 短距 1 站，700ms 步进下高德未触发乘车态直接切入下一段换乘/出站。

---

### 场景 3：四段混合换乘（`StepMeters=25m, IntervalMs=1100ms`，200 步）
- **路线**：`37路（石榴岗 → 猎德，3 between）→ 5号线（猎德 → 珠江新城，0 between）→ 3号线（珠江新城 → 永泰，7 between）→ 804路等同台多线路公交（永泰新村 → 颐和山庄，0 between）`
- **核心日志表现**：
  - **37路**：完整经过 `walk (270m→240m, 29m 触发 near)` → `waiting (pill=[37 往 | 东山口总站], L3=[3分钟 / 距1站])` → `台涌 → 石榴岗路西 → 江海大道中` → `即将换乘 猎德 (步行 146米 至 5号线 猎德(D口))`。
  - **5号线（1 站区间）**：从 `5 请换乘 | 猎德·D` 直接切至 `3 请换乘 | 机场北(T2)`（说明高德对 1 站短距地铁未必下发中间乘车态）。
  - **3号线多站地铁（完整捕获）**：
    - `transfer 6`：`pill=[3 请换乘 | 机场北(T2)] L1=[请换乘 珠江新城 eta=14:02到达] L2=[往机场北(T2)] L3=[站内换乘 117米 · 约2分钟]`
    - `riding 3/5`：`林和西 (7站后→6站后) → 广州东站 (5站后) → 燕塘 (4站后) → 梅花园 (3站后) → 京溪南方医院 (2站后)` → `即将换乘 永泰 (步行 180米 至 804 永泰新村)`。
  - **804路换乘**：`pill=[804 请换乘 | 永泰新村] L1=[请换乘 永泰新村] L2=[往白云山制药厂总站] L3=[站外步行 180米 · 约4分钟]`（随后抵达第 200 步结束）。

---

### 场景 4：三段纯地铁慢速（`StepMeters=25m, IntervalMs=1200ms`，240 步）
- **路线**：`11号线内环（龙潭 → 大塘，0 between）→ 3号线（大塘 → 汉溪长隆，3 between）→ 7号线（汉溪长隆 → 广州南站，3 between）`
- **核心日志表现**：
  - **11号线（1 站直达）**：
    - `walk`：`pill=[步行至 | 龙潭·C] L1=[步行至 龙潭(C口)] L2=[1.2公里 → 220米] footer=[11号线内环 往大塘 1分钟 约8分/趟]`
    - `waiting 2`（`waitCountdown=true`）：`pill=[11 1分钟 | 往大塘] L1=[龙潭(C口) eta=14:17到达] L2=[往大塘] L3=[1分钟 / 10站台门]`
    - `status 2 -> 4`：`pill=[即将换乘 | 大塘] L1=[即将换乘 大塘 eta=14:10到达] L2=[3号线 往海傍]`
  - **3号线换乘与乘车**：
    - `transfer 6`：`pill=[3 请换乘 | 往海傍] L1=[请换乘 大塘 eta=14:09到达] L2=[往海傍] L3=[站内换乘 135米 · 约2分钟]`
    - `waiting 2`：`pill=[3 4分钟 | 往海傍] L1=[大塘 eta=14:03到达] L2=[往海傍] L3=[4分钟]`
    - `riding`：`当前站 沥滘 → 下一站 厦滘 → 当前站 厦滘 → 下一站 大石 → 即将换乘 汉溪长隆 (7号线 往美的大道)`
  - **7号线换乘、胶囊轮播与出站提示**：
    - `transfer 6`：`pill=[7 请换乘 | 往美的大道] L1=[请换乘 汉溪长隆 eta=13:55到达] L2=[往美的大道] L3=[站内换乘 185米 · 约5分钟]`
    - `riding`：`下一站 谢村 (3站后 广州南站下车)` → 15 秒后胶囊自动轮播为 `pill=[3站后 | 广州南站]` → `当前站 谢村` → `下一站 石壁`
    - 即将下车：`pill=[即将下车 | 广州南站] L1=[即将下车 广州南站 eta=13:37到达] L2=[F出口出站 · 右侧开门] L3=[只出不进]`（真实捕获到出站限制提示）
    - `arrival 7`：`pill=[请出站 | 广州南站·F出口] L1=[请出站 广州南站(F出口)] L2=[步行至 广州南站] L3=[101米 · 约3分钟]`
    - `final 8`：`pill=[已到达 | 广州南站] L1=[已到达 广州南站] L2=[全程约 1小时4分钟 · 本次行程结束]`

---

### 场景 5：三段纯公交慢速（`StepMeters=25m, IntervalMs=1100ms`，220 步）
- **路线**：`206路（石榴岗 → 赤岗站，3 between）→ B7路快线（赤岗 → 洛溪桥脚，6 between）→ 301A路（洛溪桥脚 → 广州南站总站，11 between）`
- **核心日志表现**：
  - **206路**：`waiting 2 (pill=[206 9分钟 | 滘口客运站总站])` → `台涌 → 石榴岗路西 → 江海大道中2` → `即将换乘 赤岗站 (步行 1米 至 B7路快线 赤岗)`。
  - **第 1 次换乘**：`pill=[B7路快 请换乘 | 赤岗] L1=[请换乘 赤岗] L2=[往海珠客运站总站] L3=[站外步行 1米]`。
  - **B7路快线**：`广州大道南(叠景路口)1 → 上涌2 → 即将换乘 洛溪桥脚 (301A 往广州南站总站)`。
  - **第 2 次换乘（同站换乘）**：`pill=[301A 请换乘 | 广州南站总站] L1=[请换乘 洛溪桥脚 eta=14:27到达] L2=[往广州南站总站] L3=[站内换乘 1米]`。
  - **301A路（11 站长线）**：`waiting 2 (pill=[301A 4分钟 | 广州南站总站], L3=[4分钟 / 距2站])` → 从 `11站后` 逐站递减至 `即将下车 广州南站总站 (下一站请准备下车)` → `arrival 7 (pill=[已到站 | 广州南站总站], L2=[步行至 广州南站], L3=[170米 · 约4分钟])`。

---

## 三、已发现的问题与优化清单

| 编号 | 问题现象与实测证据 | 涉及位置 / 原因 | 建议优化方案 |
| :--- | :--- | :--- | :--- |
| **#1** | **即将下车 `L3` 透传纯「正常」**：早先模拟日志出现 `L3=[正常]`，而在场景 4 捕获到真正有用的 `L3=[只出不进]`。 | `AmapTransitFocus.kt` `buildRiding` Case B（或 `ports` 状态过滤） | 仅当 `statusDesc` 为异常限制（过滤掉纯「正常」/「开放」等正常状态）时才展示在 `L3`。 |
| **#2** | **站内换乘实时距离归零后回弹**：早先全量日志显示 `站内换乘 剩 15米` 走完归零后回弹成静态计划总距离 `站内换乘 135米 · 约2分钟`。 | `AmapTransitFocus.kt` `buildTransfer` 中 `if (!outOfStation && liveWalk > 0)` | 曾出现过实时距离后，若 `liveWalk == 0` 应保持「即将到达乘车点/站内换乘」或 `剩 0米`，不再回退静态 `walkLen`。 |
| **#3** | **长站名导致 `L1` 中 `eta=xx:xx到` 末字被截断**：场景 2 `L1=[即将换乘 珠影(地铁客村站)1 eta=13:42到]`；场景 5 `L1=[下一站 广州大道南(叠景路口)1 eta=14:33到]`。 | `AmapTransitFocus.kt` `compactEtaIfNeeded`（超长阈值触发了去掉「达」字） | `compactEtaIfNeeded` 去掉「达」字仍显突兀；超长时可改用纯时间 `14:33到达`（去掉 `eta=` 前缀标签或直接显示 `14:33` / `约X分`），避免出现半个词「到」。 |
| **#4** | **站内/同站换乘胶囊右侧方向缺「往」字**：场景 3 `pill=[3 请换乘 | 机场北(T2)]`、场景 5 `pill=[301A 请换乘 | 广州南站总站]`；而场景 2/4 为 `往林和西`、`往海傍`、`往美的大道`。 | `AmapTransitFocus.kt` `pillDirection(dir)` / `buildTransfer` | 检查 `pillDirection` 截断或剥离「往」字的逻辑，统一保留 `往` 前缀（或按长度策略一致处理）。 |
| **#5** | **较长公交线路名在换乘胶囊中被截断**：场景 5 `B7路快线` 显示为 `pill=[B7路快 请换乘 | 赤岗]`。 | `AmapTransitFocus.kt` `shortLineChip` / `pillLeftChip` | 优化 `shortLineChip` 对 `XX路快线` / `XX线` 的精简规则（如 `B7快` 或允许微调字号），避免生硬截成「B7路快」。 |
| **#6** | **同站/极近公交站换乘文案生硬**：场景 5 出现 `站外步行 1米` 与 `站内换乘 1米`。 | `AmapTransitFocus.kt` `buildTransfer` `formatWalk` | 公交（或步行距离 `<= 15m`）换乘时，避免显示 `站内换乘 1米` / `站外步行 1米`，可改为 `同站换乘` / `就近换乘`。 |
| **#7** | **公交与地铁 20dp 胶囊圆标视觉几乎无法区分**：`PillIconKind.BUS` 与 `PillIconKind.METRO` 仅底部两条短线差 2px 斜度，缩小到状态栏胶囊后肉眼几乎一致。 | [AmapTransitFocus.kt#L1415-L1434](file:///d:/Work/Code/VSCode/HyperTransitIsland/app/src/main/java/io/github/amadeusssssss/hypertransit/transit/AmapTransitFocus.kt#L1415-L1434) | 重绘 20dp `BadgeKind.LINE`：`BUS` 增加左右后视镜/宽平车顶或明显双轮特征；`METRO` 突出弧形车头 + 底部铁轨/顶部受电弓特征。 |
| **#8** | **边界与高德原始字段观察（暂无需强改，持续留意）**：<br>1. 场景 2 `赤岗路口2` 切入时出现 1 次 15ms 瞬时抖动后自愈；<br>2. 极短 1 站地铁（`3号线 客村→广州塔`、`5号线 猎德→珠江新城`）高德本身跳过乘车态直切下一段换乘；<br>3. 出站口字段高德有时给 `A`（拼为 `A口`）有时给 `F出口`（拼为 `F出口`）。 | 高德原始下发字段与状态节奏 | 可按需对 `cleanExit` 统一去重或保持高德原样；其余属高德上游行为，状态机已能安全兜底。 |

---

## 四、功能增强与后续计划

1. **设置页新增「进程内模拟定位调试开关」**（用户需求）：在模块设置界面提供开关，方便真机免外部定位工具直接配合调试脚本使用（默认关闭，仅调试开启）。
2. **集中修复与真机回归**：一次性修复清单 `#1 ~ #7` 并合入设置页开关，编译发版后用 `auto-drive.ps1` 跑通回归验证。
3. **共存与反哺上游**：验证与原版 `HyperMusicCover` 同时开启时的通知接管与锁屏转发；稳定后向上游 `HyperMusicCover` 提交轻量「外部模块优先自动退让」PR，并按主题分批反哺成熟修复。
