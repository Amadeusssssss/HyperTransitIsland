package io.github.amadeusssssss.hypertransit.transit

import org.json.JSONArray
import org.json.JSONObject

/**
 * 「效果预览」的线路测试（App 的「地铁通勤」页面逐步体验）：
 *  1. 天通苑北：5 号线乘车中，测试线路/站点/剩余站数展示；
 *  2. 目标天安门东、实际离天安门东还有 3 站：1 号线乘车中，下一站西单；
 *  3. 在天坛东门下车：5 号线往宋家庄即将下车，下一站/终点站为天坛东门，从 A2 西北口出站
 *     （站名含「天坛」，会触发祈年殿地标卡）；
 *  4. 在环球度假区下车：1 号线八通线往环球度假区即将下车（站名含「环球」，触发环球地球地标卡）；
 *  5. 步行到地铁站（常营 E 东南口）：走向首站 → 首站即将进站候车，验证起点 POI 带出口时
 *     乘车码依然出现；
 *  6. 公交下车后步行换乘公交：442 路下车 → 步行 → 583 路 3 分钟后到站，验证换乘步行阶段
 *     提前挂乘车码；
 *  7. 地铁站换乘公交：6 号线到黄渠 → 步行 → 583 路 3 分钟后到站。
 *
 * 全部为自包含的合成数据，不需要真实导航，也不暴露任何真实行程。
 */
internal object AmapTransitShowcase {

    data class Step(val label: String, val status: String, val entity: String)

    val steps: List<Step> by lazy { buildSteps() }

    private fun buildSteps(): List<Step> = listOf(
        Step("01 线路测试 · 天通苑北", AmapTransitCard.NEXT_STATION, toTiantongyuanNorth()),
        Step("02 距天安门东还有 3 站", AmapTransitCard.NEXT_STATION, toTiananmenEastThreeStops()),
        Step("03 天坛东门 · A2西北口下车", AmapTransitCard.NEXT_DESTINATION, alightAtTiantanEast()),
        Step("04 环球度假区 · 即将下车", AmapTransitCard.NEXT_DESTINATION, alightAtUniversalResort()),
        Step("05 步行到地铁站 · 走向常营", "", walkToMetroStation()),
        Step("06 步行到地铁站 · 首站即将进站", AmapTransitCard.ARRIVE_ORIGIN_NEARBY, metroFirstStationWaiting()),
        Step("07 公交下车步行换乘公交 · 442→583", "", busToBusTransferWalk()),
        Step("08 6号线黄渠换乘583 · 步行换乘", "", metroToBusTransferWalk()),
    )

    /** 5 号线往天通苑北：北苑路北 → 立水桥南 → 立水桥 → 天通苑南 → 天通苑 → 天通苑北，剩 5 站。 */
    private fun toTiantongyuanNorth(): String {
        val line5 = leg(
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
        return trip(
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
        val line1 = leg(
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
        return trip(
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
        val line5 = leg(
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
        return trip(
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
        val line1 = leg(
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
        return trip(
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
    private fun line6FirstStation(current: Boolean): JSONObject = leg(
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
        val walk = leg(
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
        return trip(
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
        val walk = leg(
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
        return trip(
            status = AmapTransitCard.ARRIVE_ORIGIN_NEARBY,
            origin = "常营(E东南口)",
            dest = "金安桥",
            remainMsg = "32分钟·18:18到达",
            legs = listOf(walk, line6FirstStation(current = true)),
        )
    }

    /** 583 路公交：候车 3 分钟，同时列出默认排序靠前的 442 路（8 分钟）。 */
    private fun bus583(on: String, off: String, current: Boolean = false): JSONObject = leg(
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
        val bus442 = leg(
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
        val walk = leg(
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
        return trip(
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
        val line6 = leg(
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
        val walk = leg(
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
        return trip(
            status = "",
            origin = "常营",
            dest = "草房",
            remainMsg = "14分钟·18:10到达",
            groupRemainDist = 180,
            groupRemainTime = 150,
            legs = listOf(line6, walk, bus583("黄渠", "草房")),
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
