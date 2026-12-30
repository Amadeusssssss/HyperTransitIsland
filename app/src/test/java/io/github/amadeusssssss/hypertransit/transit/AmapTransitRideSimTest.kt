package io.github.amadeusssssss.hypertransit.transit

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmapTransitRideSimTest {

    /** Builds the live super-island model for the simulator's current position. */
    private fun currentModel(): Pair<AmapTransitCard.Trip, AmapTransitFocus.Model> {
        val (entity, _) = AmapTransitRideSim.entity()!!
        val trip = AmapTransitCard.Trip.parse(JSONObject(entity))
        val card = AmapTransitCard.of(trip)!!
        return trip to AmapTransitFocus.modelOf(trip, card)!!
    }

    private fun rideCodeVisibleNow(): Boolean {
        val (trip, model) = currentModel()
        val card = AmapTransitCard.of(trip)!!
        return AmapTransitFocus.rideCodeVisible(trip, card, model)
    }

    @Test
    fun wuziyuanxueRoadToChangyingStepsThroughStations() {
        val first = AmapTransitRideSim.parse(AmapTransitRideSim.set("物资学院路", "常营"))!!
        assertEquals("6号线", first.line)
        assertEquals("金安桥", first.direction)
        assertEquals(listOf("物资学院路", "草房", "常营"), first.stations)
        assertEquals("物资学院路", first.current)
        assertEquals("草房", first.next)
        assertEquals(2, first.remain)
        // 首站：卡片显示「当前站 物资学院路」，右侧显示支付宝乘车码
        val (firstTrip, firstModel) = currentModel()
        assertEquals("当前站", firstModel.prefix)
        assertEquals("物资学院路", firstModel.title)
        assertTrue(AmapTransitFocus.rideCodeVisible(firstTrip, AmapTransitCard.of(firstTrip)!!, firstModel))

        // 下一站（草房，中间站）：卡片显示「当前站 草房」，隐藏乘车码恢复原效果
        val mid = AmapTransitRideSim.parse(AmapTransitRideSim.step(1))!!
        assertEquals("草房", mid.current)
        assertEquals("常营", mid.next)
        assertEquals(1, mid.remain)
        val (midTrip, midModel) = currentModel()
        assertEquals("当前站", midModel.prefix)
        assertEquals("草房", midModel.title)
        assertFalse(AmapTransitFocus.rideCodeVisible(midTrip, AmapTransitCard.of(midTrip)!!, midModel))

        // 终点站（常营）：「即将下车 常营」，再次显示乘车码
        val end = AmapTransitRideSim.parse(AmapTransitRideSim.step(1))!!
        assertEquals("常营", end.current)
        assertEquals("", end.next)
        assertEquals(0, end.remain)
        val (endTrip, endModel) = currentModel()
        assertEquals("即将下车", endModel.prefix)
        assertEquals("常营", endModel.title)
        assertTrue(AmapTransitFocus.rideCodeVisible(endTrip, AmapTransitCard.of(endTrip)!!, endModel))

        // 上一站回退到草房
        val back = AmapTransitRideSim.parse(AmapTransitRideSim.step(-1))!!
        assertEquals("草房", back.current)
        assertFalse(rideCodeVisibleNow())
    }

    @Test
    fun everyIntermediateStationShowsCurrentStationAndNoRideCode() {
        val st = AmapTransitRideSim.parse(AmapTransitRideSim.set("物资学院路", "潞城"))!!
        val stops = st.stations
        assertTrue(stops.size > 4)
        for (i in stops.indices) {
            val cur = AmapTransitRideSim.parse(AmapTransitRideSim.step(if (i == 0) 0 else 1))!!
            assertEquals(stops[i], cur.current)
            val (trip, model) = currentModel()
            val card = AmapTransitCard.of(trip)!!
            assertEquals("第 $i 站标题应为当前站", stops[i], model.title)
            val visible = AmapTransitFocus.rideCodeVisible(trip, card, model)
            assertEquals("第 $i 站乘车码显示错误", i == 0 || i == stops.lastIndex, visible)
            if (i > 0 && i < stops.lastIndex) assertEquals("当前站", model.prefix)
        }
    }

    @Test
    fun line5StepTriggersTiantanLandmarkAndRideCode() {
        val st = AmapTransitRideSim.parse(AmapTransitRideSim.set("磁器口", "天坛东门"))!!
        assertEquals("5号线", st.line)
        assertEquals(listOf("磁器口", "天坛东门"), st.stations)
        val (firstTrip, firstModel) = currentModel()
        assertEquals("磁器口", firstModel.title)
        assertFalse(AmapTransitCard.of(firstTrip)!!.landmarkStation.contains("天坛"))
        assertTrue(AmapTransitFocus.rideCodeVisible(firstTrip, AmapTransitCard.of(firstTrip)!!, firstModel))

        AmapTransitRideSim.step(1)
        val (trip, model) = currentModel()
        val card = AmapTransitCard.of(trip)!!
        assertEquals("天坛东门", card.landmarkStation)
        assertEquals("天坛东门", model.title)
        assertTrue(AmapTransitFocus.rideCodeVisible(trip, card, model))
    }

    @Test
    fun tiantanLandmarkAsIntermediateStationHidesRideCode() {
        val st = AmapTransitRideSim.parse(AmapTransitRideSim.set("宋家庄", "崇文门"))!!
        assertEquals("5号线", st.line)
        assertEquals(
            listOf("宋家庄", "刘家窑", "蒲黄榆", "天坛东门", "磁器口", "崇文门"),
            st.stations,
        )
        // 首站：地标卡与普通卡共用同一乘车码闸门，此时显示
        val (firstTrip, firstModel) = currentModel()
        assertTrue(AmapTransitFocus.rideCodeVisible(firstTrip, AmapTransitCard.of(firstTrip)!!, firstModel))

        // 经过天坛东门（中间站）：仍是地标卡，但乘车码必须隐藏，恢复原效果
        AmapTransitRideSim.step(3)
        val (midTrip, midModel) = currentModel()
        val midCard = AmapTransitCard.of(midTrip)!!
        assertEquals("天坛东门", midCard.landmarkStation)
        assertEquals("天坛东门", midModel.title)
        assertFalse(AmapTransitFocus.rideCodeVisible(midTrip, midCard, midModel))

        // 终点崇文门：乘车码再次显示
        AmapTransitRideSim.step(2)
        val (endTrip, endModel) = currentModel()
        assertTrue(AmapTransitFocus.rideCodeVisible(endTrip, AmapTransitCard.of(endTrip)!!, endModel))
    }

    @Test
    fun line1StepTriggersUniversalLandmarkAndRideCode() {
        val st = AmapTransitRideSim.parse(AmapTransitRideSim.set("花庄", "环球度假区"))!!
        assertEquals("1号线", st.line)
        assertEquals(listOf("花庄", "环球度假区"), st.stations)
        val (firstTrip, firstModel) = currentModel()
        assertEquals("花庄", firstModel.title)
        assertFalse(AmapTransitCard.of(firstTrip)!!.landmarkStation.contains("环球"))
        assertTrue(AmapTransitFocus.rideCodeVisible(firstTrip, AmapTransitCard.of(firstTrip)!!, firstModel))

        AmapTransitRideSim.step(1)
        val (trip, model) = currentModel()
        val card = AmapTransitCard.of(trip)!!
        assertEquals("环球度假区", card.landmarkStation)
        assertEquals("环球度假区", model.title)
        assertTrue(AmapTransitFocus.rideCodeVisible(trip, card, model))
    }

    @Test
    fun line1LongRideRunsAcrossTiananmenToUniversal() {
        val st = AmapTransitRideSim.parse(AmapTransitRideSim.set("复兴门", "环球度假区"))!!
        assertEquals("1号线", st.line)
        assertEquals("环球度假区", st.direction)
        assertTrue(st.stations.contains("天安门东"))
        assertTrue(st.stations.contains("花庄"))
        assertEquals("复兴门", st.current)
        assertEquals("西单", st.next)
        // 倒向乘车：终点方向应为苹果园
        val back = AmapTransitRideSim.parse(AmapTransitRideSim.set("环球度假区", "天安门东"))!!
        assertEquals("1号线", back.line)
        assertEquals("苹果园", back.direction)
        assertEquals(listOf("环球度假区", "花庄", "高碑店", "四惠东", "四惠", "大望路",
            "国贸", "永安里", "建国门", "东单", "王府井", "天安门东"), back.stations)
    }

    @Test
    fun customStationsFallbackAndBounds() {
        val st = AmapTransitRideSim.parse(AmapTransitRideSim.set("甲站", "丙站"))!!
        assertEquals("模拟线路", st.line)
        assertEquals(listOf("甲", "丙"), st.stations)
        assertNotNull(AmapTransitRideSim.entity())
        assertEquals("甲", AmapTransitRideSim.parse(AmapTransitRideSim.step(-5))!!.current)
        assertEquals("丙", AmapTransitRideSim.parse(AmapTransitRideSim.step(5))!!.current)
        assertEquals("", AmapTransitRideSim.parse(AmapTransitRideSim.set("甲", "甲"))!!.current)
    }

    @Test
    fun beijingBus1RouteAndRideCodeWindows() {
        val lines = AmapTransitRideSim.quickLines()
        assertEquals(5, lines.size)
        assertEquals(2, lines.count { it.bus })

        // 公交 1 路（与地铁 1 号线站名重合，靠 lineHint 精确选中）
        val st = AmapTransitRideSim.parse(
            AmapTransitRideSim.set("公主坟", "四惠站", "1路(公交)"),
        )!!
        assertTrue(st.bus)
        assertEquals("1路(公交)", st.line)
        assertEquals("四惠站", st.direction)
        assertEquals(15, st.stations.size)
        assertEquals("公主坟", st.current)
        assertEquals(AmapTransitCard.BUS, JSONObject(AmapTransitRideSim.entity()!!.first)
            .getJSONArray("naviInfo").getJSONObject(0).getString("transportType"))

        // 候车 4 分钟显示乘车码，5 分钟隐藏
        val wait4 = AmapTransitCard.Trip.parse(JSONObject(AmapTransitRideSim.waitingEntity(4)!!.first))
        val wc4 = AmapTransitCard.of(wait4)!!
        assertEquals(AmapTransitCard.Card.KIND_WAITING, wc4.kind)
        assertTrue(AmapTransitFocus.rideCodeVisible(wait4, wc4, AmapTransitFocus.modelOf(wait4, wc4)!!))
        val wait5 = AmapTransitCard.Trip.parse(JSONObject(AmapTransitRideSim.waitingEntity(5)!!.first))
        val wc5 = AmapTransitCard.of(wait5)!!
        assertFalse(AmapTransitFocus.rideCodeVisible(wait5, wc5, AmapTransitFocus.modelOf(wait5, wc5)!!))

        // 乘车：上车站与线路第 2 站显示，第 3 站起隐藏，剩 1 站再显示
        assertTrue(rideCodeVisibleNow())
        AmapTransitRideSim.step(1)
        assertTrue(rideCodeVisibleNow())
        AmapTransitRideSim.step(1)
        assertFalse(rideCodeVisibleNow())
        repeat(11) { AmapTransitRideSim.step(1) }
        assertEquals("大望路", AmapTransitRideSim.parse(AmapTransitRideSim.describe())!!.current)
        assertTrue(rideCodeVisibleNow())
        AmapTransitRideSim.step(1)
        assertTrue(rideCodeVisibleNow())
    }

    @Test
    fun beijingBus632RouteCanBeSimulated() {
        val st = AmapTransitRideSim.parse(
            AmapTransitRideSim.set("中关村南", "大屯东", "632路(公交)"),
        )!!
        assertTrue(st.bus)
        assertEquals("632路(公交)", st.line)
        assertEquals(15, st.stations.size)
        assertEquals("大屯东", st.direction)
        assertTrue(rideCodeVisibleNow())
        AmapTransitRideSim.step(2)
        assertFalse(rideCodeVisibleNow())
        assertNotNull(AmapTransitRideSim.waitingEntity(3))
        // 地铁线路不支持候车态
        AmapTransitRideSim.parse(AmapTransitRideSim.set("物资学院路", "常营"))
        assertEquals(null, AmapTransitRideSim.waitingEntity(3))
    }

    @Test
    fun simulatedEtaShowsOnCardAndDecreasesWithStops() {
        AmapTransitRideSim.parse(AmapTransitRideSim.set("物资学院路", "常营"))
        val desc = AmapTransitRideSim.describe()
        assertTrue(desc.split("|")[7].matches(Regex("\\d+分钟·\\d{2}:\\d{2}到达")))
        val (startTrip, startModel) = currentModel()
        assertTrue(startModel.eta.matches(Regex("\\d{2}:\\d{2}到达")))
        assertTrue(startTrip.remainMessage.contains("到达"))
        val startMin = Regex("(\\d+)分钟").find(startTrip.remainMessage)!!.groupValues[1].toInt()
        AmapTransitRideSim.step(1)
        val (nextTrip, nextModel) = currentModel()
        assertTrue(nextModel.eta.isNotEmpty())
        val nextMin = Regex("(\\d+)分钟").find(nextTrip.remainMessage)!!.groupValues[1].toInt()
        assertTrue(nextMin < startMin)
    }
}
