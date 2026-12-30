package io.github.amadeusssssss.hypertransit.transit

import org.json.JSONArray
import org.json.JSONObject

/**
 * Self-contained synthetic transit showcase driving every v7 Super Island state (silent walk,
 * active walk navigation + weak GPS, metro/bus/off-hours/multi-alt waiting, riding + cruise,
 * near-transfer, near-exit + port warning, out-of-station & in-station transfer, exit walk,
 * final arrival, and off-route alert) from the app's「地铁通勤」screen without needing live
 * navigation or revealing any real user trip.
 */
internal object AmapTransitShowcase {
    // 同时保留上游 11 步效果预览与本地新增的 8 步乘车码/换乘步行测试线路。

    data class Step(val label: String, val status: String, val entity: String)

    val steps: List<Step> by lazy { buildSteps() }

    private fun buildSteps(): List<Step> = localSteps() + upstreamSteps()

    private fun localSteps(): List<Step> = listOf(
        Step("01 线路测试 · 天通苑北", AmapTransitCard.NEXT_STATION, toTiantongyuanNorth()),
        Step("02 距天安门东还有 3 站", AmapTransitCard.NEXT_STATION, toTiananmenEastThreeStops()),
        Step("03 天坛东门 · A2西北口下车", AmapTransitCard.NEXT_DESTINATION, alightAtTiantanEast()),
        Step("04 环球度假区 · 即将下车", AmapTransitCard.NEXT_DESTINATION, alightAtUniversalResort()),
        Step("05 步行到地铁站 · 走向常营", "", walkToMetroStation()),
        Step("06 步行到地铁站 · 首站即将进站", AmapTransitCard.ARRIVE_ORIGIN_NEARBY, metroFirstStationWaiting()),
        Step("07 公交下车步行换乘公交 · 442→583", "", busToBusTransferWalk()),
        Step("08 6号线黄渠换乘583 · 步行换乘", "", metroToBusTransferWalk()),
    )

    private fun upstreamSteps(): List<Step> = listOf(
        Step("01 出门步行（静默）", "", silentWalk()),
        Step("03 候车 · 单线路地铁", "2", loopMetro(cur = 1, status = "2", remain = 5,
            remainMsg = "28分钟·14:28到达")),
        Step("04a 候车 · 单线路公交", "2", busToSubway(cur = 1, status = "2", remain = 6,
            remainMsg = "42分钟·09:42到达")),
        Step("04b 候车 · 停运告警", "2", offHoursMetro()),
        Step("05 候车 · 多备选公交", "2", multiAltBus()),
        Step("06 乘车中 · 站间推进", "3", busToSubway(cur = 1, status = "3", remain = 5,
            legPercent = 0.25, remainMsg = "34分钟·09:42到达")),
        Step("07 即将换乘（剩1站）", "3", busToSubway(cur = 1, status = "3", remain = 1,
            legPercent = 0.85, remainMsg = "20分钟·09:42到达")),
        Step("08 即将下车（剩1站）", "4", busToSubway(cur = 3, status = "4", remain = 1,
            legPercent = 0.88, remainMsg = "3分钟·09:42到达", includeClosedPort = true)),
        Step("09a 换乘中（站外步行）", "6", busToSubway(cur = 1, status = "6", remain = 0,
            legPercent = 1.0, remainMsg = "18分钟·09:42到达")),
        Step("09b 换乘中（站内通道）", "6", loopMetro(cur = 1, status = "6", remain = 0,
            legPercent = 1.0, remainMsg = "15分钟·14:28到达", groupRemainDist = 101, groupRemainTime = 180)),
        Step("10 到站出站（末段步行）", "7", loopMetro(cur = 2, status = "7", remain = 0,
            legPercent = 1.0)),
        Step("11a 到达终点", AmapTransitCard.ARRIVE_FINAL_DESTINATION, finalDestination()),
    )

    private fun silentWalk(): String {
        val rt = rtItem("3分钟", "2站", "11号线内环", "西湖公园")
        val line11 = leg(
            type = AmapTransitCard.SUBWAY,
            line = "11号线内环",
            dir = "西湖公园",
            bg = "#F9BE58",
            on = "青松站",
            via = listOf("翠竹", "东湖", "明月", "清风"),
            off = "中心广场",
            remain = 5,
            current = false,
            inport = "A口",
            realtime = listOf(rt),
        )
        return trip(
            status = "",
            origin = "青松站",
            dest = "市图书馆",
            groupRemainDist = 420,
            groupRemainTime = 360,
            legs = listOf(walkLeg(420, 360, current = true), line11),
        )
    }

    private fun busToSubway(
        cur: Int,
        status: String,
        remain: Int = 6,
        legPercent: Double = -1.0,
        remainMsg: String = "",
        includeClosedPort: Boolean = false,
    ): String {
        val bus = leg(
            type = AmapTransitCard.BUS,
            line = "102路",
            dir = "中心客运站",
            bg = "#2E7BFF",
            on = "人民公园",
            via = listOf("新华路", "科技大道", "高新二路", "软件园", "兴业街"),
            off = "中心客运站",
            remain = if (cur == 1) remain else 6,
            current = cur == 1,
            busWait = "420",
            interval = "首站发车约20分钟/趟",
            offTransfer = true,
        )
        val extraPorts = if (includeClosedPort) {
            listOf(JSONObject().put("name", "B口").put("status", 1).put("statusDesc", "B口电梯维护中"))
        } else emptyList()
        val subway = leg(
            type = AmapTransitCard.SUBWAY,
            line = "2号线",
            dir = "高铁南站",
            bg = "#0065B3",
            on = "南门",
            via = listOf("滨河路", "金融城", "会展中心", "石桥"),
            off = "高铁南站",
            remain = if (cur == 3) remain else 5,
            current = cur == 3,
            inport = "C2口",
            outport = "D1口",
            openDir = "右侧开门",
            transferType = "0",
            transferWalkLen = "65",
            transferWalkDur = "81",
            extraPorts = extraPorts,
        )
        return trip(
            status = status,
            origin = "人民公园",
            dest = "高铁南站",
            exit = if (cur == 3) "D1口" else "",
            remainMsg = remainMsg,
            endLen = "0",
            endDur = "0",
            legPercent = legPercent,
            legs = listOf(
                walkLeg(600, 565, current = cur == 0),
                bus,
                walkLeg(65, 81, current = cur == 2),
                subway,
            ),
        )
    }

    private fun loopMetro(
        cur: Int,
        status: String,
        remain: Int = 5,
        legPercent: Double = -1.0,
        remainMsg: String = "",
        groupRemainDist: Int = -1,
        groupRemainTime: Int = -1,
    ): String {
        val rt = rtItem("列车预计 3 分钟进站", "", "11号线内环", "西湖公园")
        val line11 = leg(
            type = AmapTransitCard.SUBWAY,
            line = "11号线内环",
            dir = "西湖公园",
            bg = "#F9BE58",
            on = "青松站",
            via = listOf("翠竹", "东湖", "明月", "清风"),
            off = "中心广场",
            remain = if (cur == 1) remain else 5,
            current = cur == 1,
            inport = "A口",
            carriageTip = "换乘便捷：31站台门",
            realtime = listOf(rt),
            offTransfer = true,
        )
        val line2 = leg(
            type = AmapTransitCard.SUBWAY,
            line = "2号线",
            dir = "市民中心",
            bg = "#0065B3",
            on = "中心广场",
            via = listOf("会展北", "大剧院", "体育馆", "书城", "少年宫"),
            off = "市民中心",
            remain = if (cur == 2) remain else 6,
            current = cur == 2,
            outport = "D1口",
            transferType = "1",
            transferWalkLen = "101",
            transferWalkDur = "240",
        )
        return trip(
            status = status,
            origin = "青松站",
            dest = "市图书馆",
            exit = "D1口",
            remainMsg = remainMsg,
            endLen = "331",
            endDur = "340",
            groupRemainDist = groupRemainDist,
            groupRemainTime = groupRemainTime,
            legPercent = legPercent,
            legs = listOf(
                walkLeg(1200, 1200, current = cur == 0),
                line11,
                line2,
                walkLeg(331, 340, current = cur == 3),
            ),
        )
    }

    private fun offHoursMetro(): String {
        val rt = rtItem("已停运", "", "18号线", "滨海湾")
        val line18 = leg(
            type = AmapTransitCard.SUBWAY,
            line = "18号线",
            dir = "滨海湾",
            bg = "#2249A3",
            on = "青松站",
            via = listOf("科创城", "海滨"),
            off = "中心广场",
            remain = 3,
            current = true,
            inport = "C口",
            carriageTip = "换乘便捷：3，16，26站台门",
            busTimeTag = "2",
            busServiceDesc = "不在运营时间内，青松站06:20发车",
            realtime = listOf(rt),
        )
        return trip(
            status = "2",
            origin = "青松站",
            dest = "高铁南站",
            legs = listOf(walkLeg(800, 720, false), line18),
        )
    }

    private fun multiAltBus(): String {
        val alts = listOf(
            JSONObject().put("lineName", "886路").put("lineDirection", "花城方向")
                .put("realtimeMain", "2分钟").put("realtimeOrder", "1站"),
            JSONObject().put("lineName", "45路").put("lineDirection", "花城方向")
                .put("realtimeMain", "5分钟").put("realtimeOrder", "3站"),
        )
        val bus = leg(
            type = AmapTransitCard.BUS,
            line = "886路",
            dir = "花城方向",
            bg = "#2E7BFF",
            on = "南门站",
            via = listOf("中山路", "解放碑", "花园街", "世纪广场"),
            off = "花城广场",
            remain = 5,
            current = true,
            alternatives = alts,
        )
        return trip(
            status = "2",
            origin = "南门站",
            dest = "花城广场",
            remainMsg = "25分钟·10:15到达",
            legs = listOf(walkLeg(180, 150, false), bus),
        )
    }

    private fun finalDestination(): String {
        val line2 = leg(
            type = AmapTransitCard.SUBWAY,
            line = "2号线",
            dir = "市民中心",
            bg = "#0065B3",
            on = "中心广场",
            via = listOf("会展北", "大剧院", "体育馆"),
            off = "市民中心",
            remain = 0,
            current = true,
            outport = "D1口",
        )
        return trip(
            status = AmapTransitCard.ARRIVE_FINAL_DESTINATION,
            origin = "中心广场",
            dest = "市图书馆",
            totalDuration = 2100.0,
            legs = listOf(line2, walkLeg(331, 340, false)),
        )
    }

    internal fun trip(
        status: String,
        origin: String,
        dest: String,
        exit: String = "",
        remainMsg: String = "",
        endLen: String = "",
        endDur: String = "",
        groupRemainDist: Int = -1,
        groupRemainTime: Int = -1,
        legPercent: Double = -1.0,
        offRoute: Boolean = false,
        totalDuration: Double = 0.0,
        walkNavi: JSONObject? = null,
        legs: List<JSONObject>,
    ): String {
        val arr = JSONArray()
        legs.forEach { arr.put(it) }
        return JSONObject()
            .put("status", status)
            .put("entityId", "mc-showcase")
            .put("originStation", origin)
            .put("destStation", dest)
            .put("exitName", exit)
            .put("remainMessage", remainMsg)
            .put("endFootLength", endLen)
            .put("endFootDuration", endDur)
            .put("groupRemainDist", groupRemainDist)
            .put("groupRemainTime", groupRemainTime)
            .put("legPercent", legPercent)
            .put("offRoute", offRoute)
            .put("totalDuration", totalDuration)
            .apply { if (walkNavi != null) put("walkNavi", walkNavi) }
            .put("isPublic", true)
            .put("naviInfo", arr)
            .toString()
    }

    private fun walkLeg(lengthM: Int, durationS: Int, current: Boolean): JSONObject =
        JSONObject()
            .put("transportType", AmapTransitCard.WALK)
            .put("isCurrent", current)
            .put("walkingOrRideLength", lengthM.toString())
            .put("walkingOrRideDuration", durationS.toString())

    private fun rtItem(mainTitle: String, orderTip: String, line: String, dir: String): JSONObject =
        JSONObject()
            .put("mainTitle", mainTitle)
            .put("orderTiptext", orderTip)
            .put("lineName", line)
            .put("lineDirection", dir)

    internal fun leg(
        type: String,
        line: String,
        dir: String,
        bg: String,
        on: String,
        via: List<String>,
        off: String,
        remain: Int,
        current: Boolean,
        inport: String = "",
        outport: String = "",
        carriageTip: String = "",
        openDir: String = "",
        busTimeTag: String = "0",
        busServiceDesc: String = "",
        busWait: String = "",
        interval: String = "",
        transferType: String = "",
        transferWalkLen: String = "",
        transferWalkDur: String = "",
        offTransfer: Boolean = false,
        realtime: List<JSONObject> = emptyList(),
        alternatives: List<JSONObject> = emptyList(),
        extraPorts: List<JSONObject> = emptyList(),
    ): JSONObject {
        val onObj = JSONObject()
            .put("stationName", on)
            .put("inportName", inport)
            .put("carriageTip", carriageTip)
        if (realtime.isNotEmpty()) {
            val rtArr = JSONArray()
            realtime.forEach { rtArr.put(it) }
            onObj.put("waitInfo", JSONObject().put("realTime", rtArr))
        }
        val offObj = JSONObject()
            .put("stationName", off)
            .put("openDirection", openDir)
            .put("isTransferStation", offTransfer)
        val portArr = JSONArray()
        if (outport.isNotEmpty()) portArr.put(JSONObject().put("name", outport))
        extraPorts.forEach { portArr.put(it) }
        if (portArr.length() > 0) offObj.put("port_list", portArr)
        val viaArr = JSONArray()
        via.forEach { viaArr.put(JSONObject().put("name", it).put("isTransferStation", false)) }

        return JSONObject()
            .put("transportType", type)
            .put("lineName", line)
            .put("lineDirection", dir)
            .put("lineBgColor", bg)
            .put("lineTextColor", "#FFFFFF")
            .put("remainStations", remain)
            .put("isCurrent", current)
            .put("busTimeTag", busTimeTag)
            .put("busServiceDesc", busServiceDesc)
            .put("busWaitTime", busWait)
            .put("intervalDesc", interval)
            .put("transferType", transferType)
            .put("transferWalkLength", transferWalkLen)
            .put("transferWalkDuration", transferWalkDur)
            .apply {
                if (alternatives.isNotEmpty()) {
                    val altArr = JSONArray()
                    alternatives.forEach { altArr.put(it) }
                    put("alternatives", altArr)
                }
            }
            .put("on_station", onObj)
            .put("off_station", offObj)
            .put("via_st_list", viaArr)
    }

    /** 5 号线往天通苑北：北苑路北 → 立水桥南 → 立水桥 → 天通苑南 → 天通苑 → 天通苑北，剩 5 站。 */
    private fun toTiantongyuanNorth(): String {
        val line5 = localLeg(
            type = AmapTransitCard.SUBWAY,
            line = "5号线",
            dir = "天通苑北",
            bg = "#A62B6B",
            on = "北苑路北",
            via = listOf("立水桥南", "立水桥", "天通苑南", "天通苑"),
            off = "天通苑北",
            remain = 5,
            current = true,
            inport = "B口",
            outport = "A口",
        )
        return localTrip(
            status = AmapTransitCard.NEXT_STATION,
            origin = "北苑路北",
            dest = "天通苑北",
            remainMsg = "18分钟·15:10到达",
            legPercent = 0.42,
            legs = listOf(line5),
        )
    }

    /** 目标天安门东，但实际还差 3 站：1 号线复兴门发车，下一站西单，之后天安门西、天安门东。 */
    private fun toTiananmenEastThreeStops(): String {
        val line1 = localLeg(
            type = AmapTransitCard.SUBWAY,
            line = "1号线",
            dir = "环球度假区",
            bg = "#C23A30",
            on = "复兴门",
            via = listOf("西单", "天安门西"),
            off = "天安门东",
            remain = 3,
            current = true,
            inport = "A口",
            outport = "A口",
        )
        return localTrip(
            status = AmapTransitCard.NEXT_STATION,
            origin = "复兴门",
            dest = "天安门东",
            remainMsg = "9分钟·15:06到达",
            legPercent = 0.2,
            legs = listOf(line1),
        )
    }

    /** 在天坛东门下车：5 号线往宋家庄，磁器口发车，下一站天坛东门，即将下车并从 A2 西北口出站。 */
    private fun alightAtTiantanEast(): String {
        val line5 = localLeg(
            type = AmapTransitCard.SUBWAY,
            line = "5号线",
            dir = "宋家庄",
            bg = "#A62B6B",
            on = "磁器口",
            via = emptyList(),
            off = "天坛东门",
            remain = 1,
            current = true,
            inport = "A口",
            outport = "A2西北口",
        )
        return localTrip(
            status = AmapTransitCard.NEXT_DESTINATION,
            origin = "磁器口",
            dest = "天坛东门",
            exit = "A2西北口",
            remainMsg = "2分钟·15:02到达",
            legPercent = 0.92,
            legs = listOf(line5),
        )
    }

    /** 在环球度假区下车：1 号线八通线往环球度假区，花庄发车，下一站环球度假区，即将下车从 A 口出站。 */
    private fun alightAtUniversalResort(): String {
        val line1 = localLeg(
            type = AmapTransitCard.SUBWAY,
            line = "1号线八通线",
            dir = "环球度假区",
            bg = "#C23A30",
            on = "花庄",
            via = emptyList(),
            off = "环球度假区",
            remain = 1,
            current = true,
            inport = "A口",
            outport = "A口",
        )
        return localTrip(
            status = AmapTransitCard.NEXT_DESTINATION,
            origin = "花庄",
            dest = "环球度假区",
            exit = "A口",
            remainMsg = "2分钟·15:02到达",
            legPercent = 0.92,
            legs = listOf(line1),
        )
    }

    /** 6 号线首站「常营(E东南口)」往金安桥，候车实时为「即将进站」。 */
    private fun line6FirstStation(current: Boolean): JSONObject = localLeg(
        type = AmapTransitCard.SUBWAY,
        line = "6号线",
        dir = "金安桥",
        bg = "#B58500",
        on = "常营",
        via = listOf("褡裢坡", "黄渠", "青年路", "十里堡", "金台路", "呼家楼", "东大桥", "朝阳门", "东四"),
        off = "金安桥",
        remain = 10,
        current = current,
        inport = "E东南口",
        waitMinutes = "即将进站",
    )

    /** 05：步行接近 6 号线首站，300 米内提前挂乘车码。 */
    private fun walkToMetroStation(): String {
        val walk = localLeg(
            type = AmapTransitCard.WALK,
            line = "",
            dir = "",
            bg = "#4A86FF",
            on = "常营(E东南口)",
            via = emptyList(),
            off = "常营",
            remain = 0,
            current = true,
            walkLength = "300",
            walkDuration = "240",
        )
        return localTrip(
            status = "",
            origin = "常营(E东南口)",
            dest = "金安桥",
            remainMsg = "32分钟·18:18到达",
            groupRemainDist = 300,
            groupRemainTime = 240,
            legs = listOf(walk, line6FirstStation(current = false)),
        )
    }

    /** 06：到达 6 号线首站候车「即将进站」，起点 POI 带出口也能显示乘车码。 */
    private fun metroFirstStationWaiting(): String {
        val walk = localLeg(
            type = AmapTransitCard.WALK,
            line = "",
            dir = "",
            bg = "#4A86FF",
            on = "常营(E东南口)",
            via = emptyList(),
            off = "常营",
            remain = 0,
            current = false,
            walkLength = "300",
            walkDuration = "240",
        )
        return localTrip(
            status = AmapTransitCard.ARRIVE_ORIGIN_NEARBY,
            origin = "常营(E东南口)",
            dest = "金安桥",
            remainMsg = "32分钟·18:18到达",
            legs = listOf(walk, line6FirstStation(current = true)),
        )
    }

    /** 583 路公交：候车 3 分钟，同时列出默认排序靠前的 442 路（8 分钟）。 */
    private fun bus583(on: String, off: String, current: Boolean = false): JSONObject = localLeg(
        type = AmapTransitCard.BUS,
        line = "583路",
        dir = off,
        bg = "#00875A",
        on = on,
        via = emptyList(),
        off = off,
        remain = 6,
        current = current,
        waitMinutes = "3分钟",
        alternatives = listOf("442路" to "8分钟", "583路" to "3分钟"),
    )

    /** 07：442 路下车 → 步行 160 米 → 583 路 3 分钟后到站，换乘步行阶段提前挂乘车码。 */
    private fun busToBusTransferWalk(): String {
        val bus442 = localLeg(
            type = AmapTransitCard.BUS,
            line = "442路",
            dir = "北京物资学院南站",
            bg = "#0072BC",
            on = "西马庄",
            via = listOf("八里桥南", "通州北苑", "果园", "九棵树"),
            off = "北京物资学院南站",
            remain = 5,
            current = false,
        )
        val walk = localLeg(
            type = AmapTransitCard.WALK,
            line = "",
            dir = "",
            bg = "#4A86FF",
            on = "北京物资学院南站",
            via = emptyList(),
            off = "北京物资学院南站",
            remain = 0,
            current = true,
            walkLength = "160",
            walkDuration = "120",
        )
        return localTrip(
            status = "",
            origin = "西马庄",
            dest = "草房",
            remainMsg = "16分钟·18:12到达",
            groupRemainDist = 160,
            groupRemainTime = 120,
            legs = listOf(bus442, walk, bus583("北京物资学院南站", "草房")),
        )
    }

    /** 08：6 号线常营上车 → 黄渠下车 → 步行 → 583 路 3 分钟后到站。 */
    private fun metroToBusTransferWalk(): String {
        val line6 = localLeg(
            type = AmapTransitCard.SUBWAY,
            line = "6号线",
            dir = "金安桥",
            bg = "#B58500",
            on = "常营",
            via = emptyList(),
            off = "黄渠",
            remain = 2,
            current = false,
            outport = "C口",
        )
        val walk = localLeg(
            type = AmapTransitCard.WALK,
            line = "",
            dir = "",
            bg = "#4A86FF",
            on = "黄渠",
            via = emptyList(),
            off = "黄渠",
            remain = 0,
            current = true,
            walkLength = "180",
            walkDuration = "150",
        )
        return localTrip(
            status = "",
            origin = "常营",
            dest = "草房",
            remainMsg = "14分钟·18:10到达",
            groupRemainDist = 180,
            groupRemainTime = 150,
            legs = listOf(line6, walk, bus583("黄渠", "草房")),
        )
    }

    internal fun localTrip(
        status: String,
        origin: String,
        dest: String,
        exit: String = "",
        remainMsg: String = "",
        endLen: String = "",
        endDur: String = "",
        legPercent: Double = -1.0,
        groupRemainDist: Int = -1,
        groupRemainTime: Int = -1,
        legs: List<JSONObject>,
    ): String {
        val arr = JSONArray()
        legs.forEach { arr.put(it) }
        return JSONObject()
            .put("status", status)
            .put("entityId", "mc-showcase")
            .put("originStation", origin)
            .put("destStation", dest)
            .put("exitName", exit)
            .put("remainMessage", remainMsg)
            .put("endFootLength", endLen)
            .put("endFootDuration", endDur)
            .put("legPercent", legPercent)
            .put("groupRemainDist", groupRemainDist)
            .put("groupRemainTime", groupRemainTime)
            .put("totalDuration", 0.0)
            .put("isPublic", true)
            .put("naviInfo", arr)
            .toString()
    }

    internal fun localLeg(
        type: String,
        line: String,
        dir: String,
        bg: String,
        on: String,
        via: List<String>,
        off: String,
        remain: Int,
        current: Boolean,
        inport: String = "",
        outport: String = "",
        walkLength: String = "",
        walkDuration: String = "",
        waitMinutes: String = "",
        alternatives: List<Pair<String, String>> = emptyList(),
    ): JSONObject {
        val onObj = JSONObject()
            .put("stationName", on)
            .put("inportName", inport)
            .put("carriageTip", "")
        if (waitMinutes.isNotEmpty()) {
            onObj.put("waitInfo", JSONObject().put("realTime", JSONArray().put(
                JSONObject().put("mainTitle", waitMinutes))))
        }
        val offObj = JSONObject()
            .put("stationName", off)
            .put("openDirection", "")
            .put("isTransferStation", false)
        val portArr = JSONArray()
        if (outport.isNotEmpty()) portArr.put(JSONObject().put("name", outport))
        if (portArr.length() > 0) offObj.put("port_list", portArr)
        val viaArr = JSONArray()
        via.forEach { viaArr.put(JSONObject().put("name", it).put("isTransferStation", false)) }
        val altArr = JSONArray()
        alternatives.forEach { (name, min) ->
            altArr.put(JSONObject().put("lineName", name).put("realtimeMain", min))
        }

        val o = JSONObject()
            .put("transportType", type)
            .put("lineName", line)
            .put("lineDirection", dir)
            .put("lineBgColor", bg)
            .put("lineTextColor", "#FFFFFF")
            .put("remainStations", remain)
            .put("isCurrent", current)
            .put("busTimeTag", "0")
            .put("busServiceDesc", "")
            .put("busWaitTime", "")
            .put("intervalDesc", "")
            .put("transferType", "")
            .put("transferWalkLength", "")
            .put("transferWalkDuration", "")
            .put("walkingOrRideLength", walkLength)
            .put("walkingOrRideDuration", walkDuration)
            .put("on_station", onObj)
            .put("off_station", offObj)
            .put("via_st_list", viaArr)
        if (altArr.length() > 0) o.put("alternatives", altArr)
        return o
    }
}
