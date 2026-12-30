package io.github.amadeusssssss.hypertransit.transit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 换乘步行：高德把步行折进下一程公交的 `footlength`、没有独立的步行胶囊，并且在人还在走的
 * 时候就把卡片切到下一程公交（587 路 物资学院路南口 → 地铁常营站 8 站，卡上却是车辆自己的
 * 位置「下一站 高安屯路南口 / 2站后 地铁常营站下车」）。岛要显示步行卡，直到真的到站/上车。
 */
class AmapTransitPreWalkTest {

    /** 西马庄 → 388路 → 北京物资学院南站 → 步行272米/5分钟 → 物资学院路南口 → 587路 → 地铁常营站。 */
    private val plan = JSONObject("""{
        "spoi":{"name":"西马庄"},"epoi":{"name":"地铁常营站"},
        "segmentlist":[
          {"bus_key_name":"388路","bustype":"1","directionName":"瞳里公交场站",
           "on_station":{"name":"西马庄"},
           "via_st_list":[{"name":"八里桥南"},{"name":"通州北苑"},{"name":"果园"},{"name":"九棵树"}],
           "off_station":{"name":"北京物资学院南站"},
           "footlength":"600","foottime":"565"},
          {"bus_key_name":"587路","bustype":"1","directionName":"苹果派小区",
           "on_station":{"name":"物资学院路南口"},
           "via_st_list":[{"name":"天赐良园"},{"name":"北京物资学院"},{"name":"邓家窑"},
                          {"name":"地铁草房站东"},{"name":"地铁草房站"},{"name":"东十里堡"},
                          {"name":"高安屯路南口"}],
           "off_station":{"name":"地铁常营站"},
           "footlength":"272","foottime":"300"}
        ]}""")

    private val caps = JSONArray("""[
        {"capsuleType":"0","icon":"bus_foot_a","text":"","subText":"2"},
        {"capsuleType":"1","icon":"bus","text":"388路","subText":""},
        {"capsuleType":"1","icon":"bus","text":"587路","subText":""},
        {"capsuleType":"0","icon":"bus_foot_a","text":"","subText":"3"}]""")

    private fun ridingCard(remain: Int, persent: Double) = JSONObject()
        .put("title", "乘坐 587路").put("mainText", "587路").put("arrived", false)
        .put("titleItems", JSONArray().put(JSONObject().put("text", "下一站"))
            .put(JSONObject().put("text", "高安屯路南口")))
        .put("location", JSONObject().put("index", 2).put("persent", persent).put("remainStations", remain))

    private fun arrivals(minutes: String, stops: String) = JSONArray().put(JSONObject()
        .put("lineName", "587路").put("lineDirection", "苹果派小区")
        .put("mainTitle", minutes).put("orderTiptext", stops)
        .put("realtimeMain", minutes).put("realtimeOrder", stops))

    private fun preWalkEntity(minutes: String, stops: String): String {
        val arr = arrivals(minutes, stops)
        return AmapTransitEntity.build(
            plan, caps, ridingCard(2, 0.19), current = 2, status = "", live = null, fallback = null,
            exit = "", guide = "", id = "t",
            nextArrivals = arr, altArrivals = arr, preWalkAt = 2,
        ).toString()
    }

    @Test
    fun transferWalkShowsWalkingCardInsteadOfRideCard() {
        val trip = AmapTransitCard.Trip.parse(JSONObject(preWalkEntity("8分钟", "4站")))
        val c = AmapTransitCard.of(trip)!!
        assertEquals(AmapTransitCard.Card.KIND_WALK, c.kind)
        // 补进来的步行腿占据 587 所在的位置并成为当前腿，587 顺延到下一格
        assertEquals(2, trip.currentIndex())
        assertEquals(AmapTransitCard.WALK, trip.current.type)
        val next = trip.navi[3]
        assertEquals("587路", next.lineName)
        assertEquals(8, next.via.size + 1)

        val m = AmapTransitFocus.modelOf(trip, c)!!
        assertEquals("步行至", m.prefix)
        assertEquals("物资学院路南口", m.title)
        assertEquals("270米 · 约5分钟", m.contentPre)
        assertEquals("步行导航", m.actionButton)
        assertEquals("587", m.footerPill?.text)
        assertEquals("往苹果派小区", m.footerDir)
        assertEquals("8分钟", m.footerCountdown?.text1)
        assertEquals("距4站", m.footerCountdown?.text2)
        // 下一班还有 8 分钟：不挂乘车码
        assertFalse(AmapTransitFocus.rideCodeVisible(trip, c, m))
    }

    @Test
    fun transferWalkHangsRideCodeWithinFourMinutes() {
        val trip = AmapTransitCard.Trip.parse(JSONObject(preWalkEntity("3分钟", "4站")))
        val c = AmapTransitCard.of(trip)!!
        assertEquals(AmapTransitCard.Card.KIND_WALK, c.kind)
        val m = AmapTransitFocus.modelOf(trip, c)!!
        assertEquals("3分钟", m.footerCountdown?.text1)
        assertTrue(AmapTransitFocus.rideCodeVisible(trip, c, m))
    }

    @Test
    fun preWalkEndsOnlyAtTheStopOrOnBoard() {
        // 还在走：高德给的是车辆自己的位置（高安屯路南口 = 倒数第 2 站，2 站后到终点）
        assertFalse(AmapTransitMilestones.preWalkOver(8, 1, 2, 30_000L, 300_000L))
        assertFalse(AmapTransitMilestones.preWalkOver(8, 1, 2, 0L, 300_000L))
        // 到站候车：所有站都还在前面（8 站），或站名就是上车站
        assertTrue(AmapTransitMilestones.preWalkOver(8, 8, 8, 300_000L, 300_000L))
        assertTrue(AmapTransitMilestones.preWalkOver(8, -1, 8, 300_000L, 300_000L))
        // 已上车并驶离上车站：站名推进到下一站，且仍是接近全程的站数
        assertTrue(AmapTransitMilestones.preWalkOver(8, 7, 7, 330_000L, 300_000L))
        // 实时步行距离已到站边：数据仍是车辆站数时不算 sane（Share 层按到站候车卡显示）
        assertTrue(AmapTransitMilestones.preWalkOver(8, 8, 8, 60_000L, 300_000L))
        assertTrue(AmapTransitMilestones.preWalkSane(8, 8, 8))
        assertFalse(AmapTransitMilestones.preWalkSane(8, 1, 2))
        // 短线（2 站）不因 named == total - 1 提前放行，直到站名到上车站或整段站数
        assertFalse(AmapTransitMilestones.preWalkOver(2, 1, 1, 10_000L, 120_000L))
        assertTrue(AmapTransitMilestones.preWalkOver(2, 2, 2, 10_000L, 120_000L))
        // 计划步行时间早已过去（没有实时数据时的兜底）
        assertFalse(AmapTransitMilestones.preWalkOver(8, -1, -1, 600_000L, 300_000L))
        assertTrue(AmapTransitMilestones.preWalkOver(8, -1, -1, 800_000L, 300_000L))
        assertEquals(780_000L, AmapTransitMilestones.preWalkDeadlineMs(300_000L))
        assertEquals(300_000L, AmapTransitMilestones.preWalkDeadlineMs(0L))
    }

    @Test
    fun embeddedPreWalkNeedsARealWalkWithoutItsOwnCapsule() {
        assertTrue(AmapTransitMilestones.hasEmbeddedPreWalk(false, 272.0, 300.0))
        assertTrue(AmapTransitMilestones.hasEmbeddedPreWalk(false, 0.0, 45.0))
        // 已有步行胶囊的由胶囊自己显示
        assertFalse(AmapTransitMilestones.hasEmbeddedPreWalk(true, 272.0, 300.0))
        // 同站换乘的几米不算步行
        assertFalse(AmapTransitMilestones.hasEmbeddedPreWalk(false, 1.0, 0.0))
        assertFalse(AmapTransitMilestones.hasEmbeddedPreWalk(false, 0.0, 0.0))
    }

    @Test
    fun afterTheWalkTheRideCardCarriesTheRidersOwnCount() {
        val arr = arrivals("8分钟", "4站")
        // 到站候车：整段 8 站都还在前面
        val waiting = AmapTransitEntity.build(
            plan, caps, ridingCard(8, 0.0), current = 2, status = AmapTransitCard.WAITING,
            live = AmapTransitEntity.Live(8, 0.0, "物资学院路南口", arr), fallback = null,
            exit = "", guide = "", id = "t", altArrivals = arr,
        ).toString()
        val wTrip = AmapTransitCard.Trip.parse(JSONObject(waiting))
        val wCard = AmapTransitCard.of(wTrip)!!
        assertEquals(AmapTransitCard.Card.KIND_WAITING, wCard.kind)
        val wModel = AmapTransitFocus.modelOf(wTrip, wCard)!!
        assertEquals("8分钟", wModel.subText1)

        // 已上车：站名推进到天赐良园，剩余 7 站（不是车辆自己的 2 站）
        val riding = AmapTransitEntity.build(
            plan, caps, ridingCard(7, 0.15), current = 2, status = AmapTransitCard.NEXT_STATION,
            live = AmapTransitEntity.Live(7, 0.15, "天赐良园", arr), fallback = null,
            exit = "", guide = "", id = "t", altArrivals = arr,
        ).toString()
        val rTrip = AmapTransitCard.Trip.parse(JSONObject(riding))
        val rCard = AmapTransitCard.of(rTrip)!!
        assertEquals(AmapTransitCard.Card.KIND_RIDING, rCard.kind)
        val rModel = AmapTransitFocus.modelOf(rTrip, rCard)!!
        assertEquals("7站后 地铁常营站下车", rModel.contentPre)
    }
}
