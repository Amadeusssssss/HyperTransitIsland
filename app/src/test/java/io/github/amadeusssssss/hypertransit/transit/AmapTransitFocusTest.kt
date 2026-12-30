package io.github.amadeusssssss.hypertransit.transit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Super Island card's pure helpers: line labels, copy, countdowns, contrast, visual
 * fingerprint, and showcase step coverage. Uses only synthetic station/line names. No
 * android.graphics here - android.jar is a stub on the JVM.
 */
class AmapTransitFocusTest {

    private fun leg(type: String, block: AmapTransitCard.Leg.() -> Unit = {}) =
        AmapTransitCard.Leg().apply { this.type = type; block() }

    // ------------------------------------------------------------------ labels

    @Test
    fun shortLineChipFollowsUnifiedRule() {
        assertEquals("2", AmapTransitFocus.shortLineChip("2号线", false))
        assertEquals("18", AmapTransitFocus.shortLineChip("地铁18号线", false))
        assertEquals("11内环", AmapTransitFocus.shortLineChip("11号线内环", false))
        assertEquals("11外环", AmapTransitFocus.shortLineChip("11号线外环", false))
        assertEquals("城际", AmapTransitFocus.shortLineChip("城际线", false))
        assertEquals("APM", AmapTransitFocus.shortLineChip("APM线", false))
        assertEquals("102", AmapTransitFocus.shortLineChip("102路", true))
        assertEquals("208", AmapTransitFocus.shortLineChip("208路", true))
    }

    @Test
    fun loopBadgeSplitsIntoTwoLines() {
        assertEquals("11" to "内环", AmapTransitFocus.splitLoopBadge("11内环"))
        assertEquals("2" to "", AmapTransitFocus.splitLoopBadge("2"))
    }

    @Test
    fun stationWithPortAppendsEntranceOnce() {
        assertEquals("青松站(C口)", AmapTransitFocus.stationWithPort("青松站", "C口"))
        assertEquals("南门(C2口)", AmapTransitFocus.stationWithPort("南门", "(C2口)"))
        assertEquals("青松站(C口)", AmapTransitFocus.stationWithPort("青松站(C口)", "C口"))
        assertEquals("人民公园", AmapTransitFocus.stationWithPort("人民公园", ""))
    }

    @Test
    fun stationWithPortCompactTrimsAlphaPortSuffix() {
        assertEquals("南门·C2", AmapTransitFocus.stationWithPortCompact("南门", "C2口"))
        assertEquals("市民中心·D1", AmapTransitFocus.stationWithPortCompact("市民中心", "D1口"))
        assertEquals("青松站·C", AmapTransitFocus.stationWithPortCompact("青松站", "C口"))
        assertEquals("青松站·C", AmapTransitFocus.stationWithPortCompact("青松站(C口)", "C口"))
        assertEquals("青松站·北口", AmapTransitFocus.stationWithPortCompact("青松站", "北口"))
        assertEquals("南门·1号口", AmapTransitFocus.stationWithPortCompact("南门", "1号口"))
        assertEquals("天安门东·A2", AmapTransitFocus.stationWithPortCompact("天安门东", "A2西北口"))
        assertEquals("天安门东·A2", AmapTransitFocus.stationWithPortCompact("天安门东(A2西北口)", "A2西北口"))
        assertEquals("人民公园", AmapTransitFocus.stationWithPortCompact("人民公园", ""))
    }

    @Test
    fun pillDirectionAdaptsPrefixByLength() {
        assertEquals("中心客运站", AmapTransitFocus.pillDirection("往中心客运站"))
        assertEquals("往西湖公园", AmapTransitFocus.pillDirection("往西湖公园"))
        assertEquals("往滨海湾", AmapTransitFocus.pillDirection("往滨海湾"))
    }

    @Test
    fun walkDistanceQuantizesWithoutJitter() {
        assertEquals(0, AmapTransitFocus.quantizeWalkDistance(0))
        assertEquals(35, AmapTransitFocus.quantizeWalkDistance(34))
        assertEquals(40, AmapTransitFocus.quantizeWalkDistance(42))
        assertEquals(420, AmapTransitFocus.quantizeWalkDistance(423))
        assertEquals(430, AmapTransitFocus.quantizeWalkDistance(426))
    }

    @Test
    fun directionUsesUnifiedWangPrefix() {
        assertEquals("往西湖", AmapTransitFocus.formatDirection("西湖方向"))
        assertEquals("往花城", AmapTransitFocus.formatDirection("往花城方向"))
        assertEquals("往体育中心", AmapTransitFocus.formatDirection("往体育中心"))
    }

    // ------------------------------------------------------------------ copy

    @Test
    fun walkCopyUsesMiddleDot() {
        assertEquals("步行 600米 · 约10分钟", AmapTransitFocus.formatWalk(600, 565, "步行"))
        assertEquals("步行 1.2公里 · 约20分钟", AmapTransitFocus.formatWalk(1200, 1200, "步行"))
        assertEquals("站外步行 65米 · 约2分钟", AmapTransitFocus.formatWalk(65, 81, "站外步行"))
        assertEquals("331米 · 约6分钟", AmapTransitFocus.formatWalk(331, 340))
        assertEquals("", AmapTransitFocus.formatWalk(0, 0, "步行"))
    }

    @Test
    fun etaComesFromAmapRemainMessage() {
        assertEquals("09:42到达", AmapTransitFocus.extractEta("42分钟·09:42到达", -1))
        assertEquals("", AmapTransitFocus.extractEta("", -1))
    }

    @Test
    fun doorTipKeepsRawDoorText() {
        assertEquals("31站台门", AmapTransitFocus.cleanDoorTip("换乘便捷：31站台门"))
        assertEquals("3,16,26站台门", AmapTransitFocus.cleanDoorTip("换乘便捷：3，16，26站台门"))
        assertEquals("", AmapTransitFocus.cleanDoorTip(""))
    }

    @Test
    fun intervalIsCompacted() {
        assertEquals("约20分/趟", AmapTransitFocus.cleanInterval("首站发车约20分钟/趟", true))
        assertEquals("约20分钟/趟", AmapTransitFocus.cleanInterval("首站发车约20分钟/趟", false))
    }

    // ------------------------------------------------------------------ countdowns

    @Test
    fun subwayLiveCountdownDropsVerbosePrefix() {
        val l = leg(AmapTransitCard.SUBWAY) {
            realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "列车预计 3 分钟进站" })
        }
        val cd = AmapTransitFocus.countdownFor(l)
        assertEquals("3分钟", cd.text1)
        assertEquals(AmapTransitFocus.Glyph.NONE, cd.icon1)
        assertFalse(cd.warn1)
    }

    @Test
    fun busLiveCountdownShowsStopsAwayWithoutMiniIcons() {
        val l = leg(AmapTransitCard.BUS) {
            realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "3分钟"; orderTip = "2站" })
        }
        val cd = AmapTransitFocus.countdownFor(l)
        assertEquals("3分钟", cd.text1)
        assertEquals("距2站", cd.text2)
        assertEquals(AmapTransitFocus.Glyph.NONE, cd.icon1)
        assertEquals(AmapTransitFocus.Glyph.NONE, cd.icon2)
    }

    @Test
    fun busWithoutRealtimeFallsBackWithoutYuji() {
        val l = leg(AmapTransitCard.BUS) { busWaitTime = "420"; intervalDesc = "首站发车约20分钟/趟" }
        val cd = AmapTransitFocus.countdownFor(l, compact = true)
        assertEquals("7分钟", cd.text1)
        assertEquals("约20分/趟", cd.text2)
        assertFalse(cd.text1.contains("预计"))
    }

    @Test
    fun countdownIgnoresNumericStatusCode() {
        val l = leg(AmapTransitCard.BUS) {
            busWaitTime = "420"
            realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "400" })
        }
        val cd = AmapTransitFocus.countdownFor(l)
        assertEquals("7分钟", cd.text1)
    }

    @Test
    fun offHoursIsAWarning() {
        val l = leg(AmapTransitCard.SUBWAY) { busTimeTag = "2"; busServiceDesc = "不在运营时间内，青松站06:20发车" }
        val cd = AmapTransitFocus.countdownFor(l)
        assertTrue(cd.warn1)
        assertEquals("已停运(首06:20)", cd.text1)
        assertEquals("已停运 · 首06:20", AmapTransitFocus.countdownFor(l, compact = true).text1)
    }

    // ------------------------------------------------------------------ contrast

    private fun channelLum(c: Int) = AmapTransitFocus.luminance(c)

    @Test
    fun foregroundFollowsLuminance() {
        assertEquals(0xff14161a.toInt(), AmapTransitFocus.fgFor(0xfff9be58.toInt()))
        assertEquals(0xffffffff.toInt(), AmapTransitFocus.fgFor(0xff0065b3.toInt()))
    }

    @Test
    fun trackLabelsAreLiftedOnDarkAndDeepenedOnLight() {
        val blue = 0xff0065b3.toInt()
        val yellow = 0xfff9be58.toInt()
        assertTrue(channelLum(AmapTransitFocus.readableLineText(blue, true)) > channelLum(blue))
        assertTrue(channelLum(AmapTransitFocus.readableLineText(yellow, false)) < channelLum(yellow))
    }

    // ------------------------------------------------------------------ fingerprint

    private fun riding(done: Float) = AmapTransitFocus.Model(
        pillLeftChip = "2", pillLeftText = "下一站", pillRightText = "金融城",
        iconMain = "2", prefix = "下一站", title = "金融城", contentPre = "4站后 高铁南站下车",
        track = AmapTransitFocus.TrackSpec(listOf(
            AmapTransitFocus.TrackSegment("102路", AmapTransitFocus.BUS_COLOR, 6, true),
            AmapTransitFocus.TrackSegment("2号线", 0xff0065b3.toInt(), 5, false)), done, false))

    @Test
    fun gpsJitterDoesNotChangeFingerprint() {
        assertEquals(riding(7.40f).fingerprint(), riding(7.43f).fingerprint())
    }

    @Test
    fun realProgressChangesFingerprint() {
        assertNotEquals(riding(7.4f).fingerprint(), riding(8.4f).fingerprint())
        assertNotEquals(riding(7.4f).fingerprint(), riding(7.4f).copy(title = "会展中心").fingerprint())
    }

    // ------------------------------------------------------------------ showcase steps

    @Test
    fun showcaseHasThreeRequestedLineTests() {
        val steps = AmapTransitShowcase.steps
        assertEquals(20, steps.size) // 8 本地线路测试 + 12 上游效果预览

        // 01 天通苑北：5 号线乘车中，下一站立水桥南，5 站后到天通苑北
        val toTiantongyuan = AmapTransitCard.Trip.parse(JSONObject(steps[0].entity))
        val m0 = AmapTransitFocus.modelOf(toTiantongyuan, AmapTransitCard.of(toTiantongyuan)!!)!!
        assertEquals("天通苑北", toTiantongyuan.destStation)
        assertEquals("立水桥南", m0.title)
        assertEquals("下一站", m0.prefix)
        assertEquals(5, toTiantongyuan.current?.remain)
        assertEquals("5站后 天通苑北下车", m0.contentPre)

        // 02 目标是天安门东，实际离天安门东还有 3 站：下一站西单，3 站后天安门东下车
        val toTiananmen = AmapTransitCard.Trip.parse(JSONObject(steps[1].entity))
        val m1 = AmapTransitFocus.modelOf(toTiananmen, AmapTransitCard.of(toTiananmen)!!)!!
        assertEquals("天安门东", toTiananmen.destStation)
        assertEquals("A口", toTiananmen.current?.ports?.firstOrNull()?.name)
        assertEquals(3, toTiananmen.current?.remain)
        assertEquals("西单", m1.title)
        assertEquals("下一站", m1.prefix)
        assertEquals("3站后 天安门东下车", m1.contentPre)

        // 03 天坛东门下车：5 号线往宋家庄，即将下车，下一站天坛东门，A2 西北口出站
        val alight = AmapTransitCard.Trip.parse(JSONObject(steps[2].entity))
        val card = AmapTransitCard.of(alight)!!
        val m2 = AmapTransitFocus.modelOf(alight, card)!!
        assertEquals("天坛东门", alight.destStation)
        assertEquals("A2西北口", alight.exitName)
        assertEquals("A2西北口", alight.current?.ports?.firstOrNull()?.name)
        assertEquals(AmapTransitCard.NEXT_DESTINATION, alight.status)
        assertEquals("天坛东门", card.landmarkStation)
        assertEquals("即将下车", m2.pillLeftText)
        assertEquals("天坛东门", m2.title)
        assertEquals("天坛东门", m2.pillRightText)
        assertEquals("A2口出站", m2.contentPre)
        assertEquals("5号线", m2.lineName)
        assertEquals("宋家庄", m2.lineDirection)

        // 04 环球度假区下车：1 号线八通线往环球度假区，即将下车，A 口出站，命中环球地标
        val universal = AmapTransitCard.Trip.parse(JSONObject(steps[3].entity))
        val uCard = AmapTransitCard.of(universal)!!
        val m3 = AmapTransitFocus.modelOf(universal, uCard)!!
        assertEquals("环球度假区", universal.destStation)
        assertEquals("A口", universal.exitName)
        assertEquals(AmapTransitCard.NEXT_DESTINATION, universal.status)
        assertEquals("环球度假区", uCard.landmarkStation)
        assertEquals("即将下车", m3.pillLeftText)
        assertEquals("环球度假区", m3.title)
        assertEquals("环球度假区", m3.pillRightText)
        assertEquals("A口出站", m3.contentPre)
        assertEquals("1号线八通线", m3.lineName)
        assertEquals("环球度假区", m3.lineDirection)
    }

    @Test
    fun allShowcaseStepsBuildValidModels() {
        val steps = TransitShowcaseFixtures.steps
        assertEquals(13, steps.size)
        val models = steps.map { step ->
            val trip = AmapTransitCard.Trip.parse(JSONObject(step.entity))
            val card = AmapTransitCard.of(trip)
            assertNotNull("Card null for ${step.label}", card)
            val model = AmapTransitFocus.modelOf(trip, card!!)
            assertNotNull("Model null for ${step.label}", model)
            assertTrue("Empty title for ${step.label}", model!!.title.isNotEmpty())
            assertTrue("Empty pillRightText for ${step.label}", model.pillRightText.isNotEmpty())
            model
        }

        // Step 01 (index 0): silent walk to subway station hides ETA (mutually exclusive with CTA)
        val walkToSubway = models[0]
        assertEquals("青松站·A", walkToSubway.pillRightText)
        assertEquals("青松站(A口)", walkToSubway.title)
        assertEquals("步行导航", walkToSubway.actionButton)
        assertEquals("", walkToSubway.eta)

        // Step 05 (index 4): multi-alt bus waiting shows fastest in card and 2nd in footer
        val multiAlt = models[4]
        assertEquals("886", multiAlt.pillLeftChip)
        assertEquals("2分钟", multiAlt.subText1)
        assertEquals("距1站", multiAlt.subText2)
        assertEquals("45", multiAlt.footerPill?.text)
        assertEquals("往花城", multiAlt.footerDir)

        // Step 06 (index 5): riding capsule uses vehicle circle icon, cruise switches to N站后
        val rideTrip = AmapTransitCard.Trip.parse(JSONObject(steps[5].entity))
        val rideCard = AmapTransitCard.of(rideTrip)!!
        val normalRide = models[5]
        assertEquals(AmapTransitFocus.PillIconKind.BUS, normalRide.pillIconKind)
        assertEquals(AmapTransitFocus.BUS_COLOR, normalRide.pillIconColor)
        assertEquals("下一站", normalRide.pillLeftText)
        assertEquals(normalRide.title, normalRide.pillRightText)
        val cruiseRide = AmapTransitFocus.modelOf(rideTrip, rideCard, cruisePill = true)!!
        assertEquals("5站后", cruiseRide.pillLeftText)
        assertEquals("中心客运站", cruiseRide.pillRightText)
        assertEquals("下一站", cruiseRide.prefix)
        assertEquals(normalRide.title, cruiseRide.title)

        // Step 07 (index 6): 1 stop left before out-of-station bus->subway transfer (not yet arrived)
        val nearOutTransfer = models[6]
        assertEquals("即将换乘", nearOutTransfer.pillLeftText)
        assertEquals(AmapTransitFocus.Glyph.NONE, nearOutTransfer.contentIcon)
        assertEquals("步行 65米 至", nearOutTransfer.contentPre)
        assertEquals("2号线", nearOutTransfer.contentPill?.text)
        assertEquals("南门(C2口)", nearOutTransfer.contentPost)

        // Step 08 (index 7): 1 stop before alighting renders plain exit text & closed port warning
        val nearExit = models[7]
        assertEquals("即将下车", nearExit.pillLeftText)
        assertNull(nearExit.contentPill)
        assertTrue(nearExit.subWarn1)
        assertEquals("B口电梯维护中", nearExit.subText1)

        // Step 09a (index 8): out-of-station bus->subway transfer (arrived) uses unified 请换乘
        val outTransfer = models[8]
        assertEquals("请换乘", outTransfer.pillLeftText)
        assertEquals("请换乘", outTransfer.prefix)
        assertEquals("南门·C2", outTransfer.pillRightText)
        assertEquals("南门(C2口)", outTransfer.title)
        assertEquals("步行导航", outTransfer.actionButton)
        assertEquals("", outTransfer.eta)

        // Step 09b (index 9): in-station subway->subway transfer (arrived) uses unified 请换乘
        val inTransfer = models[9]
        assertEquals("请换乘", inTransfer.pillLeftText)
        assertEquals("请换乘", inTransfer.prefix)
        assertEquals("往市民中心", inTransfer.pillRightText)

        // Step 10 (index 10): Arrival/exit card uses blue EXIT circle icon & hides ETA beside CTA
        val arrivalExit = models[10]
        assertEquals("步行导航", arrivalExit.actionButton)
        assertEquals(AmapTransitFocus.PillIconKind.EXIT, arrivalExit.pillIconKind)
        assertEquals(AmapTransitFocus.BadgeKind.EXIT, arrivalExit.badgeKind)
        assertEquals("请出站", arrivalExit.pillLeftText)
        assertEquals("市民中心·D1", arrivalExit.pillRightText)
        assertEquals("请出站", arrivalExit.prefix)
        assertEquals("市民中心(D1口)", arrivalExit.title)
        assertEquals("", arrivalExit.eta)
        assertNull(arrivalExit.titlePill)

        // Step 11a (index 11): final destination flag
        val finalArrival = models[11]
        assertEquals(AmapTransitFocus.BadgeKind.FLAG, finalArrival.badgeKind)
        assertEquals("已到达", finalArrival.pillLeftText)
        assertEquals("市图书馆", finalArrival.title)

        // Step 03, 04a, 04b (indices 1, 2, 3): waiting capsule toggle (countdown vs 往 direction)
        fun modelAt(idx: Int): AmapTransitFocus.Model {
            val trip = AmapTransitCard.Trip.parse(JSONObject(steps[idx].entity))
            return AmapTransitFocus.modelOf(trip, AmapTransitCard.of(trip)!!)!!
        }
        AmapTransitFocus.waitCountdownInPill = true
        try {
            assertEquals("3分钟", modelAt(1).pillLeftText)
            assertEquals("往西湖公园", modelAt(1).pillRightText)
            assertEquals("102", modelAt(2).pillLeftChip)
            assertEquals("7分钟", modelAt(2).pillLeftText)
            assertEquals("中心客运站", modelAt(2).pillRightText)
            assertEquals("已停运", modelAt(3).pillLeftText)
            assertEquals("往滨海湾", modelAt(3).pillRightText)

            AmapTransitFocus.waitCountdownInPill = false
            assertEquals("往", modelAt(1).pillLeftText)
            assertEquals("西湖公园", modelAt(1).pillRightText)
            assertEquals("往", modelAt(2).pillLeftText)
            assertEquals("中心客运站", modelAt(2).pillRightText)
            assertEquals("已停运", modelAt(3).pillLeftText)
            assertEquals("往滨海湾", modelAt(3).pillRightText)
        } finally {
            AmapTransitFocus.waitCountdownInPill = true
        }
    }

    @Test
    fun exitParserRejectsDirectionTags() {
        fun cardWith(vararg items: String): JSONObject = JSONObject().put("titleItems",
            JSONArray().apply { items.forEach { put(JSONObject().put("text", it)) } })

        assertEquals("", AmapTransitEntity.exit(cardWith("下一站", "青松站", "(西湖方向)", "换乘")))
        assertEquals("", AmapTransitEntity.exit(cardWith("1站", "后", "(内环)")))
        assertEquals("D1口", AmapTransitEntity.exit(cardWith("1站", "后", "·", "市民中心", "(D1口)", "出站")))
        assertEquals("东北口", AmapTransitEntity.exit(cardWith("市民中心", "(东北口)", "出站")))
        assertEquals("", AmapTransitFocus.cleanExit("西湖方向"))
        assertEquals("D1口", AmapTransitFocus.cleanExit("(D1口)"))
        // 带方向词的字母+数字出口统一压成「A几口」，纯方向/数字口保持原样
        assertEquals("A2口", AmapTransitFocus.cleanExit("A2西北口"))
        assertEquals("A2口", AmapTransitFocus.cleanExit("(A2西北口)"))
        assertEquals("C口", AmapTransitFocus.cleanExit("C东南口"))
        assertEquals("东北口", AmapTransitFocus.cleanExit("东北口"))
        assertEquals("1号口", AmapTransitFocus.cleanExit("1号口"))
    }

    @Test
    fun earlyProgressOnMultiStopLegDoesNotShowSoonAlight() {
        val tripJson = JSONObject(TransitShowcaseFixtures.steps[7].entity).apply {
            put("status", AmapTransitCard.NEXT_DESTINATION)
            put("exitName", "西湖方向")
            put("legPercent", 0.06)
            getJSONArray("naviInfo").getJSONObject(3).put("remainStations", 1)
        }
        val trip = AmapTransitCard.Trip.parse(tripJson)
        val card = AmapTransitCard.of(trip)!!
        val model = AmapTransitFocus.modelOf(trip, card)!!
        assertNotEquals("即将下车", model.prefix)
        assertFalse(model.contentPre.contains("西湖方向"))
        assertFalse(model.contentPre.contains("出站"))
    }

    @Test
    fun subwayStopCountPrefersCardSentenceOverOffByOneRemainStations() {
        assertEquals(2, AmapTransitMilestones.resolveRemain(
            bus = false, total = 3, cardCount = 1, liveCount = -1,
            said = 2, named = 2, pct = 0.60, believed = true, alreadyCounted = true))
        assertEquals(1, AmapTransitMilestones.resolveRemain(
            bus = false, total = 3, cardCount = 1, liveCount = 1,
            said = 1, named = 1, pct = 0.72, believed = true, alreadyCounted = true))
        assertEquals(0, AmapTransitMilestones.resolveRemain(
            bus = false, total = 3, cardCount = 0, liveCount = 0,
            said = -1, named = -1, pct = 0.98, believed = true, alreadyCounted = true))
        assertEquals(3, AmapTransitMilestones.resolveRemain(
            bus = false, total = 3, cardCount = 1, liveCount = -1,
            said = -1, named = 3, pct = 0.05, believed = true, alreadyCounted = true))
        assertEquals(2, AmapTransitMilestones.resolveRemain(
            bus = true, total = 5, cardCount = 1, liveCount = 2,
            said = 2, named = 2, pct = 0.60, believed = true, alreadyCounted = true))
    }

    @Test
    fun multiAltBusWaitingShowsFastestAndSecondInFooter() {
        val tripJson = JSONObject(TransitShowcaseFixtures.steps[4].entity).apply {
            val seg = getJSONArray("naviInfo").getJSONObject(1)
            seg.put("alternatives", JSONArray().apply {
                put(JSONObject().put("lineName", "886路").put("lineDirection", "花城方向")
                    .put("realtimeMain", "2分钟").put("realtimeOrder", "1站"))
                put(JSONObject().put("lineName", "45路").put("lineDirection", "花城方向")
                    .put("realtimeMain", "5分钟").put("realtimeOrder", "3站"))
            })
        }
        val trip = AmapTransitCard.Trip.parse(tripJson)
        val model = AmapTransitFocus.modelOf(trip, AmapTransitCard.of(trip)!!)!!
        assertEquals("886", model.pillLeftChip)
        assertEquals("2分钟", model.subText1)
        assertEquals("距1站", model.subText2)
        assertEquals("45", model.footerPill?.text)
        assertEquals("往花城", model.footerDir)
        assertEquals("5分钟", model.footerCountdown?.text1)
        assertEquals("距3站", model.footerCountdown?.text2)
    }

    @Test
    fun walkNaviFinalAndOffRouteBuildCustomModels() {
        val walkNaviJson = JSONObject(TransitShowcaseFixtures.steps[0].entity).apply {
            put("walkNavi", JSONObject().apply {
                put("first_desc", "97米后左转")
                put("second_desc", "进入青松路")
                put("remain_length", 97)
                put("route_remain_dist", 420)
                put("route_remain_time", 360)
                put("gpsSignalStatus", 1)
                put("icon", 2)
                put("eta_desc", "21:18")
            })
        }
        val wnTrip = AmapTransitCard.Trip.parse(walkNaviJson)
        val wnModel = AmapTransitFocus.modelOf(wnTrip, AmapTransitCard.of(wnTrip)!!)!!
        assertEquals(AmapTransitFocus.BadgeKind.TURN, wnModel.badgeKind)
        assertEquals("97米后", wnModel.prefix)
        assertEquals("左转", wnModel.title)
        assertEquals("21:18到达", wnModel.eta)

        val finalJson = JSONObject(TransitShowcaseFixtures.steps[7].entity).apply {
            put("status", AmapTransitCard.ARRIVE_FINAL_DESTINATION)
            put("destStation", "市图书馆")
            put("totalDuration", 2100.0)
        }
        val finalTrip = AmapTransitCard.Trip.parse(finalJson)
        val finalModel = AmapTransitFocus.modelOf(finalTrip, AmapTransitCard.of(finalTrip)!!)!!
        assertEquals(AmapTransitFocus.BadgeKind.FLAG, finalModel.badgeKind)
        assertEquals("已到达", finalModel.pillLeftText)
        assertEquals("市图书馆", finalModel.title)

        val offJson = JSONObject(TransitShowcaseFixtures.steps[5].entity).apply {
            put("offRoute", true)
        }
        val offTrip = AmapTransitCard.Trip.parse(offJson)
        val offModel = AmapTransitFocus.modelOf(offTrip, AmapTransitCard.of(offTrip)!!)!!
        assertEquals(AmapTransitFocus.BadgeKind.ALERT, offModel.badgeKind)
        assertTrue(offModel.contentDanger)
    }

    @Test
    fun arrivalWithoutExitWalkOmitsDuplicateStatusText() {
        val base = JSONObject(TransitShowcaseFixtures.steps[7].entity).apply {
            put("status", "7")
            put("exitName", "")
            put("endFootLength", "0")
            put("endFootDuration", "0")
        }
        val withDoor = AmapTransitCard.Trip.parse(base)
        val m1 = AmapTransitFocus.modelOf(withDoor, AmapTransitCard.of(withDoor)!!)!!
        assertEquals("已到站", m1.prefix)
        assertEquals("右侧开门", m1.contentPre)

        base.getJSONArray("naviInfo").getJSONObject(3).getJSONObject("off_station").put("openDirection", "")
        val noDoor = AmapTransitCard.Trip.parse(base)
        val m2 = AmapTransitFocus.modelOf(noDoor, AmapTransitCard.of(noDoor)!!)!!
        assertEquals("已到站", m2.prefix)
        assertEquals("请准备下车", m2.contentPre)
    }

    @Test
    fun milestonesRespectNativeTipTypeWithoutDeadDwell() {
        val ms = AmapTransitMilestones()
        ms.moveTo(1, 3, 1000L, { false }, { true })
        ms.observe(4, 5, "公园前", 1000L)
        assertEquals(AmapTransitCard.ARRIVE_COMMON_STATION,
            ms.rideStatus(4, last = false, over = false, named = true, now = 2000L, tipType = 4).status)
        assertEquals(AmapTransitCard.NEXT_STATION,
            ms.rideStatus(4, last = false, over = false, named = true, now = 3000L, tipType = 16).status)
    }

    @Test
    fun nearAlightingFiltersNormalPortStatus() {
        assertTrue(AmapTransitFocus.isNormalPortStatus("正常"))
        assertTrue(AmapTransitFocus.isNormalPortStatus("开放"))
        assertTrue(AmapTransitFocus.isNormalPortStatus("正常开放"))
        assertTrue(AmapTransitFocus.isNormalPortStatus("通行正常"))
        assertFalse(AmapTransitFocus.isNormalPortStatus("只出不进"))
        assertFalse(AmapTransitFocus.isNormalPortStatus("B口电梯维护中"))

        val base = JSONObject(TransitShowcaseFixtures.steps[7].entity).apply {
            val navi = getJSONArray("naviInfo")
            for (i in 0 until navi.length()) {
                val ports = navi.getJSONObject(i).optJSONObject("off_station")?.optJSONArray("port_list") ?: continue
                for (j in 0 until ports.length()) {
                    ports.getJSONObject(j).put("status", 1).put("statusDesc", "正常")
                }
            }
        }
        val trip = AmapTransitCard.Trip.parse(base)
        val model = AmapTransitFocus.modelOf(trip, AmapTransitCard.of(trip)!!)!!
        assertEquals("", model.subText1)
        assertFalse(model.subWarn1)
    }

    @Test
    fun inStationTransferArrivingDoesNotReboundToStaticDistance() {
        val base = JSONObject(TransitShowcaseFixtures.steps[9].entity).apply {
            put("groupRemainDistance", 0)
            put("groupRemainDist", 0)
        }
        val trip = AmapTransitCard.Trip.parse(base)
        val card = AmapTransitCard.of(trip)!!
        val model = AmapTransitFocus.modelOf(trip, card, transferArriving = true)!!
        assertEquals("站内换乘 · 即将到达", model.subText1)
    }

    @Test
    fun longTitleCompactEtaDropsWholeArrivalSuffix() {
        assertEquals("13:42", AmapTransitFocus.compactEtaIfNeeded("13:42到达", 12))
        assertEquals("13:42到达", AmapTransitFocus.compactEtaIfNeeded("13:42到达", 8))
    }

    @Test
    fun inStationTransferCapsuleKeepsWangPrefixForLongDirection() {
        val base = JSONObject(TransitShowcaseFixtures.steps[9].entity).apply {
            val navi = getJSONArray("naviInfo")
            for (i in 0 until navi.length()) {
                val seg = navi.getJSONObject(i)
                if (seg.has("lineDirection")) seg.put("lineDirection", "机场北(T2)")
            }
        }
        val trip = AmapTransitCard.Trip.parse(base)
        val model = AmapTransitFocus.modelOf(trip, AmapTransitCard.of(trip)!!)!!
        assertEquals("往机场北(T2)", model.pillRightText)
    }

    @Test
    fun busLineNamesUseTieredSimplification() {
        assertEquals("B7路快线", AmapTransitFocus.shortLineChip("B7路快线", true))
        assertEquals("B7" to "快线", AmapTransitFocus.splitLineBadge("B7路快线", true))
        assertEquals("B7快", AmapTransitFocus.capsuleChipLabel("B7路快线", true))

        assertEquals("123" to "支线", AmapTransitFocus.splitLineBadge("123支线", true))
        assertEquals("123支", AmapTransitFocus.capsuleChipLabel("123支线", true))

        assertEquals("88" to "专线", AmapTransitFocus.splitLineBadge("88路专线", true))
        assertEquals("88专", AmapTransitFocus.capsuleChipLabel("88路专线", true))
    }

    @Test
    fun shortTransferDistanceUsesSameOrNearbyCopy() {
        val inSt = JSONObject(TransitShowcaseFixtures.steps[9].entity).apply {
            put("groupRemainDistance", 0)
            put("groupRemainDist", 0)
            val navi = getJSONArray("naviInfo")
            for (i in 0 until navi.length()) {
                navi.getJSONObject(i).put("transferWalkLength", "1")
            }
        }
        val inTrip = AmapTransitCard.Trip.parse(inSt)
        val inModel = AmapTransitFocus.modelOf(inTrip, AmapTransitCard.of(inTrip)!!)!!
        assertEquals("同站换乘", inModel.subText1)

        val outSt = JSONObject(TransitShowcaseFixtures.steps[8].entity).apply {
            put("groupRemainDistance", 0)
            put("groupRemainDist", 0)
            val navi = getJSONArray("naviInfo")
            for (i in 0 until navi.length()) {
                navi.getJSONObject(i).put("transferWalkLength", "12")
            }
        }
        val outTrip = AmapTransitCard.Trip.parse(outSt)
        val outModel = AmapTransitFocus.modelOf(outTrip, AmapTransitCard.of(outTrip)!!)!!
        assertEquals("就近换乘", outModel.subText1)
    }

    @Test
    fun cyclingLegBeforeMetroUsesBikeBadgeCopyAndFooter() {
        val bikePlan = JSONObject("""{
            "epoi":{"name":"冼村"},
            "expensetime":"1500",
            "segmentlist":[{
                "bus_key_name":"18号线",
                "bustype":"2",
                "color":"00478D",
                "directionName":"冼村",
                "bus_time_tag":"2",
                "on_station":{"name":"龙潭","start_time":"06:00","end_time":"23:15"},
                "off_station":{"name":"冼村"},
                "via_st_list":[{"name":"磨碟沙"}]
            }]
        }""")
        val bikeCaps = JSONArray("""[
            {"icon":"bus_bike","text":"骑行864米","subText":"5"},
            {"capsuleType":"2","text":"18号线","bgColor":"#00478D"}
        ]""")
        val bikeCard = JSONObject().put("title", "骑行至 龙潭").put("mainText", "骑行864米")
            .put("location", JSONObject().put("index", 0))
        val entity = AmapTransitEntity.build(bikePlan, bikeCaps, bikeCard, 0, "", null, null, "", "", "t")
        val trip = AmapTransitCard.Trip.parse(JSONObject(entity.toString()))
        val card = AmapTransitCard.of(trip)!!
        val model = AmapTransitFocus.modelOf(trip, card)!!

        assertEquals(AmapTransitFocus.PillIconKind.BIKE, model.pillIconKind)
        assertEquals(AmapTransitFocus.BadgeKind.BIKE, model.badgeKind)
        assertEquals("骑行至", model.pillLeftText)
        assertEquals("龙潭", model.pillRightText)
        assertEquals("骑行至", model.prefix)
        assertEquals("龙潭", model.title)
        assertEquals("骑行导航", model.actionButton)
        assertTrue(model.contentPre.contains("860米") || model.contentPre.contains("864米"))
        assertEquals("18号线", model.footerPill?.text)
        assertEquals("往冼村", model.footerDir)
        assertTrue(model.footerCountdown?.warn1 == true)
        assertTrue(model.footerCountdown?.text1?.contains("已停运") == true)
    }

    @Test
    fun realAmapBikePlanRendersTargetDurationAndNextMetroFooter() {
        val realPlan = JSONObject("""{
            "epoi":{"name":"冼村"},
            "expensetime":"2399",
            "segmentlist":[
                {"bus_key_name":"骑行","bustype":"102","driverlength":"874","drivertime":"241",
                 "on_station":{"name":"我的位置"},"off_station":{"name":"龙潭C口"}},
                {"bus_key_name":"18号线","bustype":"2","color":"2249A3","directionName":"冼村",
                 "bus_time_tag":"0","on_station":{"name":"龙潭"},"inport":{"name":"C口"},
                 "off_station":{"name":"冼村"},"via_st_list":[{"name":"磨碟沙"}]}
            ]
        }""")
        val realCaps = JSONArray("""[
            {"capsuleType":"102","icon":"bus_ride","text":"骑行874米","subText":""},
            {"capsuleType":"2","text":"18号线","bgColor":"#2249A3"},
            {"capsuleType":"0","icon":"bus_foot_a","text":"","subText":"12"}
        ]""")
        val cardJson = JSONObject().put("title", "骑行至 龙潭C口").put("mainText", "18号线")
            .put("location", JSONObject().put("index", 0))
        val entity = AmapTransitEntity.build(realPlan, realCaps, cardJson, 0, "", null, null, "", "", "t")
        val trip = AmapTransitCard.Trip.parse(JSONObject(entity.toString()))
        val model = AmapTransitFocus.modelOf(trip, AmapTransitCard.of(trip)!!)!!

        assertEquals(AmapTransitFocus.PillIconKind.BIKE, model.pillIconKind)
        assertEquals("骑行至", model.pillLeftText)
        assertEquals("龙潭·C", model.pillRightText)
        assertEquals("龙潭(C口)", model.title)
        assertEquals("870米 · 约5分钟", model.contentPre)
        assertEquals("骑行导航", model.actionButton)
        assertEquals("18号线", model.footerPill?.text)
        assertEquals("往冼村", model.footerDir)
    }

    @Test
    fun countdownKeepsArrivingPhrasesIntact() {
        fun parseLeg(legJson: String) = AmapTransitCard.Trip.parse(
            JSONObject().put("naviInfo", JSONArray().put(JSONObject(legJson)))
        ).navi[0]

        val metroSoon = parseLeg("""{
            "transportType":"2","lineName":"18号线",
            "on_station":{"stationName":"龙潭","waitInfo":{"realTime":[{"mainTitle":"即将进站"}]}},
            "off_station":{"stationName":"冼村"}
        }""")
        assertEquals("即将进站", AmapTransitFocus.countdownFor(metroSoon).text1)

        val metroPrefixed = parseLeg("""{
            "transportType":"2","lineName":"18号线",
            "on_station":{"stationName":"龙潭","waitInfo":{"realTime":[{"mainTitle":"列车预计即将进站"}]}},
            "off_station":{"stationName":"冼村"}
        }""")
        assertEquals("即将进站", AmapTransitFocus.countdownFor(metroPrefixed).text1)

        val busSoon = parseLeg("""{
            "transportType":"1","lineName":"45路",
            "on_station":{"stationName":"天河","waitInfo":{"realTime":[{"mainTitle":"即将到站","orderTiptext":"1站"}]}},
            "off_station":{"stationName":"冼村"}
        }""")
        assertEquals("即将到站", AmapTransitFocus.countdownFor(busSoon).text1)
    }

    @Test
    fun lockscreenTextAlignsWithCapsulePlanA() {
        val waitCountdown = AmapTransitFocus.Model(
            pillIconKind = AmapTransitFocus.PillIconKind.CHIP,
            pillLeftChip = "37",
            pillLeftChipBus = true,
            pillLeftText = "6分钟",
            pillRightText = "东山口总站",
            title = "石榴岗",
            contentPre = "往东山口总站",
            subText1 = "6分钟",
        )
        assertEquals("6分钟" to "往东山口总站",
            AmapTransitFocus.lockscreenText(waitCountdown, AmapTransitCard.Card.KIND_WAITING))

        val waitArriving = waitCountdown.copy(pillLeftText = "即将进站", subText1 = "即将进站")
        assertEquals("即将进站" to "往东山口总站",
            AmapTransitFocus.lockscreenText(waitArriving, AmapTransitCard.Card.KIND_WAITING))

        val waitSplitFallback = waitCountdown.copy(pillLeftText = "往", pillRightText = "东山口总站", subText1 = "6分钟")
        assertEquals("6分钟" to "往东山口总站",
            AmapTransitFocus.lockscreenText(waitSplitFallback, AmapTransitCard.Card.KIND_WAITING))

        val ridingNormal = AmapTransitFocus.Model(
            pillLeftText = "下一站",
            pillRightText = "赤岗",
            prefix = "下一站",
            title = "赤岗",
            contentPre = "3站后 猎德下车",
        )
        assertEquals("下一站" to "赤岗",
            AmapTransitFocus.lockscreenText(ridingNormal, AmapTransitCard.Card.KIND_RIDING))

        val ridingCruise = ridingNormal.copy(pillLeftText = "3站后", pillRightText = "猎德")
        assertEquals("3站后" to "猎德",
            AmapTransitFocus.lockscreenText(ridingCruise, AmapTransitCard.Card.KIND_RIDING))

        val transfer = AmapTransitFocus.Model(
            pillLeftText = "请换乘",
            pillRightText = "南门·C2",
            prefix = "请换乘",
            title = "南门(C2口)",
            contentPre = "往高铁南站",
            subText1 = "站外步行 65米 · 约2分钟",
        )
        assertEquals("请换乘" to "南门·C2",
            AmapTransitFocus.lockscreenText(transfer, AmapTransitCard.Card.KIND_TRANSFER))

        val walk = AmapTransitFocus.Model(
            pillLeftText = "步行至",
            pillRightText = "石榴岗",
            prefix = "步行至",
            title = "石榴岗",
            contentPre = "600米 · 约8分钟",
        )
        assertEquals("步行至" to "石榴岗",
            AmapTransitFocus.lockscreenText(walk, AmapTransitCard.Card.KIND_WALK))

        val bike = AmapTransitFocus.Model(
            pillIconKind = AmapTransitFocus.PillIconKind.BIKE,
            badgeKind = AmapTransitFocus.BadgeKind.BIKE,
            pillLeftText = "骑行至",
            pillRightText = "冼村",
            prefix = "骑行至",
            title = "冼村",
            contentPre = "870米 · 约5分钟",
        )
        assertEquals("骑行至" to "冼村",
            AmapTransitFocus.lockscreenText(bike, AmapTransitCard.Card.KIND_WALK))

        val arrival = AmapTransitFocus.Model(
            pillLeftText = "请出站",
            pillRightText = "猎德·A",
            prefix = "请出站",
            title = "猎德(A口)",
            contentPre = "步行至 市图书馆",
        )
        assertEquals("请出站" to "猎德·A",
            AmapTransitFocus.lockscreenText(arrival, AmapTransitCard.Card.KIND_ARRIVAL))

        val finalCard = AmapTransitFocus.Model(
            pillLeftText = "已到达",
            pillRightText = "市图书馆",
            prefix = "已到达",
            title = "市图书馆",
            contentPre = "全程约 25分钟 · 本次行程结束",
        )
        assertEquals("已到达" to "市图书馆",
            AmapTransitFocus.lockscreenText(finalCard, AmapTransitCard.Card.KIND_FINAL))

        val offRoute = AmapTransitFocus.Model(
            pillLeftText = "已偏航",
            pillRightText = "重新规划",
            title = "已偏航",
            contentPre = "已偏离当前方案，点击返回高德重新规划",
        )
        assertEquals("已偏航" to "重新规划",
            AmapTransitFocus.lockscreenText(offRoute, AmapTransitCard.Card.KIND_OFF_ROUTE))
    }

    @Test
    fun busRealtimeMainTitleAndDecay() {
        assertEquals(272, AmapTransitShare.effectiveArrivalSec(272, 0L))
        assertEquals(237, AmapTransitShare.effectiveArrivalSec(272, 35_000L))
        assertEquals(60, AmapTransitShare.effectiveArrivalSec(272, 215_000L))
        assertEquals(45, AmapTransitShare.effectiveArrivalSec(45, 30_000L))
        assertEquals(-1, AmapTransitShare.effectiveArrivalSec(-1, 60_000L))

        val waitingFirstStop = org.json.JSONObject("""{
            "line":"440100014051","sub_status":"400","sub_text":"",
            "trip":[{"line":"440100014051","new_doc":{"main_title":"等待首站发车","sub_title":"预计20:55~21:05到站"}}],
            "busStatusExtends":[{"main_title":"等待首站发车"}]
        }""")
        val parsedWait = AmapTransitShare.parseBusRealtime(waitingFirstStop, "37路", "东山口总站")
        assertNotNull(parsedWait)
        assertEquals("等待首站发车", parsedWait?.optString("mainTitle"))

        val liveBus = org.json.JSONObject("""{
            "line":"440100014051","sub_status":"300",
            "trip":[{"arrival":"272","station_left":"2","grade_words":"5分钟·3站"}]
        }""")
        val at0 = AmapTransitShare.parseBusRealtime(liveBus, "37路", "东山口总站", elapsedMs = 0L)
        assertEquals("5分钟", at0?.optString("mainTitle"))
        assertEquals("2站", at0?.optString("orderTiptext"))

        val at95s = AmapTransitShare.parseBusRealtime(liveBus, "37路", "东山口总站", elapsedMs = 95_000L)
        assertEquals("3分钟", at95s?.optString("mainTitle"))
    }

    @Test
    fun busPredictionCaptionPrefersTimeFromSubTitle() {
        // 首站候车时高德把「根据车辆大数据预测」放在 main_title，真正时间在 sub_title。
        val predicted = org.json.JSONObject("""{
            "line":"440100014051","sub_status":"300",
            "trip":[{"arrival":"0","station_left":"","new_doc":{
                "main_title":"根据车辆大数据预测","sub_title":"7分钟后发车"}}],
            "busStatusExtends":[{"main_title":"根据车辆大数据预测","sub_title":"7分钟后发车"}]
        }""")
        val parsed = AmapTransitShare.parseBusRealtime(predicted, "583路", "翠福园小区方向")
        assertEquals("7分钟后发车", parsed?.optString("mainTitle"))

        // 只有 busStatusExtends 时同样取到时间，而不是说明文案。
        val statusOnly = org.json.JSONObject("""{
            "line":"440100014051",
            "busStatusExtends":[{"main_title":"根据车辆大数据预测","sub_title":"7分钟后发车"}]
        }""")
        assertEquals("7分钟后发车",
            AmapTransitShare.parseBusRealtime(statusOnly, "583路", "翠福园小区方向")?.optString("mainTitle"))

        // 状态文案「等待首站发车」也带「发车」二字，但不能压过 sub_title 里的真实时间。
        val waitingWithTime = org.json.JSONObject("""{
            "line":"440100014051",
            "trip":[{"arrival":"0","station_left":"","grade_words":"7分钟",
                "new_doc":{"main_title":"等待首站发车","sub_title":"7分钟后发车"}}]
        }""")
        assertEquals("7分钟后发车",
            AmapTransitShare.parseBusRealtime(waitingWithTime, "583路", "翠福园小区方向")?.optString("mainTitle"))

        val statusWaiting = org.json.JSONObject("""{
            "line":"440100014051","sub_text":"3分钟",
            "busStatusExtends":[{"main_title":"等待首站发车"}]
        }""")
        assertEquals("3分钟",
            AmapTransitShare.parseBusRealtime(statusWaiting, "583路", "翠福园小区方向")?.optString("mainTitle"))
    }

    @Test
    fun taxiConnectingLegUsesTaxiBadgeAndDoesNotPolluteTrack() {
        assertEquals(8_000L, AmapTransitMilestones.DWELL_MS)

        val plan = org.json.JSONObject("""{
            "epoi":{"name":"花都广场C口"},
            "segmentlist":[
                {
                    "bustype":"2",
                    "bus_key_name":"9号线",
                    "directionName":"高增",
                    "color":"71C5A8",
                    "on_station":{"name":"高增"},
                    "off_station":{"name":"花都广场"},
                    "via_st_list":[{"name":"清塘"},{"name":"莲塘"}]
                },
                {
                    "bustype":"100",
                    "bus_key_name":"打车",
                    "driverlength":"1800",
                    "drivertime":"180",
                    "on_station":{"name":"花都广场"},
                    "off_station":{"name":"花都广场C口"}
                }
            ]
        }""")
        val caps = org.json.JSONArray("""[
            {"icon":"bus_subway","capsuleType":"2","text":"9号线"},
            {"icon":"bus_taxi","capsuleType":"100","text":"打车","subText":"3"}
        ]""")
        assertTrue(AmapTransitEntity.planIncludesTaxi(plan))
        assertTrue(AmapTransitEntity.fits(plan, caps))

        // Riding leg 0 (9号线): amber taxi transfer pill, single-segment track
        val rideCard = org.json.JSONObject("""{
            "title":"乘坐 9号线",
            "titleItems":[{"text":"2站"},{"text":"后"},{"text":" · "},{"text":"花都广场"},{"text":"换乘"}],
            "location":{"index":0,"remainStations":2}
        }""")
        val rideEntity = AmapTransitEntity.build(plan, caps, rideCard, 0, AmapTransitCard.ARRIVE_COMMON_STATION, null, null, "", "", "t")
        val rideTrip = AmapTransitCard.Trip.parse(org.json.JSONObject(rideEntity.toString()))
        val rideCardParsed = AmapTransitCard.of(rideTrip)!!
        val rideModel = AmapTransitFocus.modelOf(rideTrip, rideCardParsed)!!
        assertEquals("打车", rideModel.contentPill?.text)
        assertEquals(false, rideModel.contentPill?.isBus)
        assertEquals(1, rideModel.track?.segments?.size)

        // Connecting leg 1 (打车): taxi icon + 打车至 copy, no walking nav CTA, no bus fallback
        val taxiCard = org.json.JSONObject("""{
            "title":"打车至 花都广场C口",
            "location":{"index":1,"remainStations":0}
        }""")
        val taxiEntity = AmapTransitEntity.build(plan, caps, taxiCard, 1, "", null, null, "", "", "t")
        val taxiLeg = taxiEntity.getJSONArray("naviInfo").getJSONObject(1)
        assertEquals(AmapTransitCard.TAXI, taxiLeg.getString("transportType"))

        val taxiTrip = AmapTransitCard.Trip.parse(org.json.JSONObject(taxiEntity.toString()))
        val taxiCardParsed = AmapTransitCard.of(taxiTrip)!!
        val taxiModel = AmapTransitFocus.modelOf(taxiTrip, taxiCardParsed)!!
        assertEquals(AmapTransitFocus.PillIconKind.TAXI, taxiModel.pillIconKind)
        assertEquals(AmapTransitFocus.BadgeKind.TAXI, taxiModel.badgeKind)
        assertEquals("打车至", taxiModel.pillLeftText)
        assertEquals("花都广场C口", taxiModel.pillRightText)
        assertEquals("", taxiModel.actionButton)
        assertEquals("打车至" to "花都广场C口", AmapTransitFocus.lockscreenText(taxiModel, taxiCardParsed.kind))
    }

    // ------------------------------------------------------------------ bus ride-code button

    private fun busTrip(
        kind: String,
        status: String,
        remain: Int,
        viaCount: Int = 5,
        minutes: String = "",
        waitSec: String = "",
        altMinutes: String = "",
        legPercent: Double = -1.0,
    ): Pair<AmapTransitCard.Trip, AmapTransitCard.Card> {
        val cur = leg(AmapTransitCard.BUS) {
            lineName = "886路"
            lineDirection = "花城方向"
            onName = "体育西路"
            offName = "花城大道"
            this.remain = remain
            busWaitTime = waitSec
            repeat(viaCount) { via.add(AmapTransitCard.Station("站$it")) }
            if (minutes.isNotEmpty()) {
                realtime.add(AmapTransitCard.Realtime().apply { mainTitle = minutes })
            }
            if (altMinutes.isNotEmpty()) {
                alternatives.add(AmapTransitCard.AltLine().apply {
                    lineName = "886路"
                    lineDirection = "花城方向"
                    realtimeMain = altMinutes
                })
            }
            current = true
        }
        val trip = AmapTransitCard.Trip().apply {
            this.status = status
            originStation = "体育西路"
            destStation = "花城大道"
            navi.add(cur)
            this.current = cur
            this.legPercent = legPercent
        }
        val card = AmapTransitCard.Card().apply {
            this.kind = kind
            this.status = status
            this.type = AmapTransitCard.BUS
            rightWhite = "花城大道"
        }
        return trip to card
    }

    private fun busCodeVisible(
        kind: String,
        status: String,
        remain: Int,
        viaCount: Int = 5,
        minutes: String = "",
        waitSec: String = "",
        altMinutes: String = "",
        legPercent: Double = -1.0,
    ): Boolean {
        val (trip, card) = busTrip(kind, status, remain, viaCount, minutes, waitSec, altMinutes, legPercent)
        return AmapTransitFocus.rideCodeVisible(trip, card, AmapTransitFocus.Model(title = "花城大道"))
    }

    @Test
    fun busRideCodeAppearsFourMinutesBeforeArrivalAndHidesAfterSecondStop() {
        val waiting = AmapTransitCard.Card.KIND_WAITING
        val riding = AmapTransitCard.Card.KIND_RIDING
        // 候车：到站 5 分钟不弹，4 分钟/3 分钟/2 分钟/即将到站弹；停运或无倒计时不弹
        assertFalse(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, minutes = "5分钟"))
        assertTrue(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, minutes = "4分钟"))
        assertTrue(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, minutes = "3分钟"))
        assertTrue(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, minutes = "2分钟"))
        assertTrue(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, minutes = "即将到站"))
        assertTrue(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, waitSec = "150"))
        assertTrue(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, altMinutes = "4分钟"))
        assertFalse(busCodeVisible(waiting, AmapTransitCard.WAITING, 6, minutes = "已停运"))
        assertFalse(busCodeVisible(waiting, AmapTransitCard.WAITING, 6))
        assertEquals(4, AmapTransitFocus.busArrivalMinutes(
            busTrip(waiting, AmapTransitCard.WAITING, 6, minutes = "4分钟").first.current!!))
        assertEquals(0, AmapTransitFocus.busArrivalMinutes(
            busTrip(waiting, AmapTransitCard.WAITING, 6, minutes = "即将到站").first.current!!))

        // 乘车：total = via(5) + 1 = 6 站；上车站（过 0 站）+ 线路第 2 站（过 1 站）显示，
        // 过第 2 站（过 2 站，即线路第 3 站）隐藏
        assertTrue(busCodeVisible(riding, AmapTransitCard.NEXT_STATION, 6))
        assertTrue(busCodeVisible(riding, AmapTransitCard.ARRIVE_COMMON_STATION, 5))
        assertFalse(busCodeVisible(riding, AmapTransitCard.ARRIVE_COMMON_STATION, 4))
        assertFalse(busCodeVisible(riding, AmapTransitCard.ARRIVE_COMMON_STATION, 3))
        assertFalse(busCodeVisible(riding, AmapTransitCard.NEXT_STATION, 2))

        // 距下车一站 / 到站：再次显示
        assertTrue(busCodeVisible(riding, AmapTransitCard.NEXT_DESTINATION, 1))
        assertTrue(busCodeVisible(riding, AmapTransitCard.NEXT_STATION, 1))
        assertTrue(busCodeVisible(AmapTransitCard.Card.KIND_ARRIVAL,
            AmapTransitCard.ARRIVE_LINE_DESTINATION, 0))

        // 刚起步且 legPercent 很小时，remain=1 不当成「距下车一站」，仍按上车站 + 线路第 2 站保持显示
        assertTrue(busCodeVisible(riding, AmapTransitCard.NEXT_STATION, 1, legPercent = 0.10))
    }

    @Test
    fun busRideCodeDoesNotAffectMetroOnlyOrShortBusLeg() {
        val metro = leg(AmapTransitCard.SUBWAY) {
            lineName = "5号线"
            onName = "磁器口"
            offName = "天坛东门"
            remain = 1
            current = true
        }
        val metroTrip = AmapTransitCard.Trip().apply {
            originStation = "磁器口"
            destStation = "天坛东门"
            navi.add(metro)
            this.current = metro
        }
        val metroCard = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_RIDING
            status = AmapTransitCard.NEXT_DESTINATION
            type = AmapTransitCard.SUBWAY
        }
        assertFalse(AmapTransitFocus.busRideCodeVisible(
            metroTrip, metroCard, AmapTransitFocus.Model(title = "天坛东门")))
        assertTrue(AmapTransitFocus.rideCodeVisible(
            metroTrip, metroCard, AmapTransitFocus.Model(title = "天坛东门")))

        // 两站短线：上车站 + 下车站，乘车/到站全程显示
        assertTrue(busCodeVisible(AmapTransitCard.Card.KIND_RIDING, AmapTransitCard.NEXT_STATION, 2, viaCount = 1))
        assertTrue(busCodeVisible(AmapTransitCard.Card.KIND_RIDING, AmapTransitCard.NEXT_DESTINATION, 1, viaCount = 1))
    }

    @Test
    fun busRideCodeUsesNearestOfAllAlternativeLines() {
        // 高德默认排序第一是 442 路（8 分钟），但同一站 583 路 1 分钟即到：应取最近的一辆。
        val cur = leg(AmapTransitCard.BUS) {
            lineName = "442路"
            onName = "西马庄"
            offName = "北京物资学院南站"
            remain = 6
            realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "8分钟" })
            alternatives.add(AmapTransitCard.AltLine().apply {
                lineName = "442路"
                realtimeMain = "8分钟"
            })
            alternatives.add(AmapTransitCard.AltLine().apply {
                lineName = "583路"
                realtimeMain = "1分钟"
                realtimeOrder = "1站"
            })
            current = true
        }
        val trip = AmapTransitCard.Trip().apply {
            status = AmapTransitCard.WAITING
            navi.add(cur)
            this.current = cur
        }
        val card = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_WAITING
            status = AmapTransitCard.WAITING
            type = AmapTransitCard.BUS
        }
        assertEquals(1, AmapTransitFocus.busArrivalMinutes(cur))
        assertTrue(AmapTransitFocus.rideCodeVisible(trip, card, AmapTransitFocus.Model(title = "西马庄")))
    }

    @Test
    fun parseBusRealtimePicksNearestTripOfLine() {
        val buses = JSONObject("""{
            "line":"440100014051",
            "trip":[
                {"arrival":"480","station_left":"4","grade_words":"8分钟·4站"},
                {"arrival":"60","station_left":"1","grade_words":"1分钟·1站"}
            ]
        }""")
        val rt = AmapTransitShare.parseBusRealtime(buses, "583路", "苹果派小区方向")
        assertEquals("1分钟", rt?.optString("mainTitle"))
        assertEquals("1站", rt?.optString("orderTiptext"))
    }

    @Test
    fun transferWalkKeepsFullLegCountWhileStillInWalk() {
        // 实时位置还在前面步行段时，即使已经计过数也按整段候车处理（黄渠 12 站线路被高德报成 4 站）。
        assertEquals(12, AmapTransitMilestones.guardInitialRemain(
            true, 12, 4, -1, stillWalking = true))
        // 已真正进入行驶且带巡航 tip 时正常采信。
        assertEquals(4, AmapTransitMilestones.guardInitialRemain(
            false, 12, 4, 16, stillWalking = false))
        // 站名仍是上车站 / 进度接近 0：任何小于整段的站数都不采信。
        assertEquals(12, AmapTransitMilestones.resolveRemain(
            bus = true, total = 12, cardCount = 4, liveCount = 4, said = 4, named = 12,
            pct = 0.0, believed = true, alreadyCounted = true))
        // 确实已在途中（进度过半、当前站名对应 4 站）则正常显示 4 站。
        assertEquals(4, AmapTransitMilestones.resolveRemain(
            bus = true, total = 12, cardCount = 4, liveCount = 4, said = 4, named = 4,
            pct = 0.70, believed = true, alreadyCounted = true))
        // 已经开出 2 站（进度 20%，站名暂时缺）：不能被当成仍在起点拉回 12 站。
        assertEquals(10, AmapTransitMilestones.resolveRemain(
            bus = true, total = 12, cardCount = 10, liveCount = 10, said = 10, named = -1,
            pct = 0.20, believed = true, alreadyCounted = true))
        // 已到站 tip 48（leg done）属于明确佐证，不能被首帧保护拦下。
        assertEquals(0, AmapTransitMilestones.guardInitialRemain(false, 12, 0, 48))
        // 2 站短线（587 路物资学院路南口→地铁常营站）在换乘步行期间同样按未出发处理。
        assertEquals(2, AmapTransitMilestones.guardInitialRemain(true, 2, 1, 8, stillWalking = true))
        assertTrue(AmapTransitMilestones.isApproachingAfterWalk(
            afterWalk = true, named = -1, total = 2, tipType = 8))
        assertTrue(AmapTransitMilestones.isApproachingAfterWalk(
            afterWalk = true, named = 2, total = 2, tipType = -1))
        // 给出巡航/到站/结束提示，或站名已推进到下一站，才视为已上车。
        assertFalse(AmapTransitMilestones.isApproachingAfterWalk(
            afterWalk = true, named = -1, total = 2, tipType = 16))
        assertFalse(AmapTransitMilestones.isApproachingAfterWalk(
            afterWalk = true, named = 1, total = 2, tipType = 8))
        assertFalse(AmapTransitMilestones.isApproachingAfterWalk(
            afterWalk = false, named = -1, total = 2, tipType = -1))
    }

    @Test
    fun transferWalkDoesNotPretendNearestBusIsAlreadyAtStop() {
        // 刚切到下一段公交，首帧残留「1站」且无到站 tip：先按整段 8 站处理，等同步。
        assertEquals(8, AmapTransitMilestones.guardInitialRemain(false, 8, 1, -1))
        assertEquals(8, AmapTransitMilestones.guardInitialRemain(false, 8, 0, -1))
        // 换乘步行时高德把下一程公交的车辆剩余站数当乘客站数（12 站线路首帧给 4 站）：
        // 没有巡航/到站 tip 佐证时同样按整段处理，避免卡片提前显示「4站后」。
        assertEquals(12, AmapTransitMilestones.guardInitialRemain(false, 12, 4, -1))
        assertEquals(8, AmapTransitMilestones.guardInitialRemain(false, 8, 5, -1))
        // 高德明确给到站/即将到站/巡航提示，或已同步过计数，则直接采信。
        assertEquals(1, AmapTransitMilestones.guardInitialRemain(false, 8, 1, 4))
        assertEquals(1, AmapTransitMilestones.guardInitialRemain(false, 8, 1, 8))
        assertEquals(4, AmapTransitMilestones.guardInitialRemain(false, 12, 4, 16))
        assertEquals(1, AmapTransitMilestones.guardInitialRemain(true, 8, 1, -1))
        // 两站短线不会误伤。
        assertEquals(1, AmapTransitMilestones.guardInitialRemain(false, 2, 1, -1))
    }

    @Test
    fun waitingCardDefaultTimeUsesLowestOfAlternatives() {
        // 高德默认顺序第一是 442 路 8 分钟，但 583 路 4 分钟即到：默认时间应显示最低的 4 分钟。
        val cur = leg(AmapTransitCard.BUS) {
            lineName = "442路"
            onName = "西马庄"
            offName = "北京物资学院南站"
            remain = 8
            realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "8分钟" })
            alternatives.add(AmapTransitCard.AltLine().apply {
                lineName = "442路"
                realtimeMain = "8分钟"
            })
            alternatives.add(AmapTransitCard.AltLine().apply {
                lineName = "583路"
                realtimeMain = "4分钟"
                realtimeOrder = "1站"
            })
            current = true
        }
        val trip = AmapTransitCard.Trip().apply {
            status = AmapTransitCard.WAITING
            navi.add(cur)
            this.current = cur
        }
        val card = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_WAITING
            status = AmapTransitCard.WAITING
            type = AmapTransitCard.BUS
            primary = "西马庄"
        }
        assertEquals("4分钟", AmapTransitFocus.countdownFor(cur).text1)
        val model = AmapTransitFocus.modelOf(trip, card)!!
        assertEquals("4分钟", model.subText1)
        assertEquals("583路", model.lineName)
        assertTrue(AmapTransitFocus.rideCodeVisible(trip, card, model))
    }

    @Test
    fun transferWalkShowsRideCodeFourMinutesBeforeNextBus() {
        val walk = leg(AmapTransitCard.WALK) {
            onName = "西马庄"
            offName = "北京物资学院南站"
            current = true
        }
        fun tripWith(nextMinutes: String): AmapTransitCard.Trip {
            val next = leg(AmapTransitCard.BUS) {
                lineName = "442路"
                onName = "北京物资学院南站"
                offName = "草房"
                realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "8分钟" })
                alternatives.add(AmapTransitCard.AltLine().apply {
                    lineName = "442路"
                    realtimeMain = "8分钟"
                })
                alternatives.add(AmapTransitCard.AltLine().apply {
                    lineName = "583路"
                    realtimeMain = nextMinutes
                })
            }
            return AmapTransitCard.Trip().apply {
                navi.add(walk)
                navi.add(next)
                current = walk
            }
        }
        val walkCard = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_WALK
            status = ""
            type = AmapTransitCard.WALK
        }
        val model = AmapTransitFocus.Model(title = "步行至北京物资学院南站")
        assertTrue(AmapTransitFocus.rideCodeVisible(tripWith("4分钟"), walkCard, model))
        assertTrue(AmapTransitFocus.rideCodeVisible(tripWith("3分钟"), walkCard, model))
        assertFalse(AmapTransitFocus.rideCodeVisible(tripWith("5分钟"), walkCard, model))
        // 步行卡底部下一程公交默认时间也用最低的一条
        assertEquals("4分钟", AmapTransitFocus.countdownFor(tripWith("4分钟").navi[1]).text1)
    }

    @Test
    fun metroFirstStationShowsRideCodeWhenOriginIsPoiNotStationName() {
        // 截图场景：6号线「常营(E东南口)」往金安桥「即将进站」。
        // 规划起点 originStation 是起点 POI（带出口或附近商场名），不能拿它和 cur.onName 比对。
        val leg = leg(AmapTransitCard.SUBWAY) {
            lineName = "6号线"
            lineDirection = "金安桥"
            onName = "常营"
            offName = "金安桥"
            inportName = "E东南口"
            repeat(9) { via.add(AmapTransitCard.Station("站$it")) }
            remain = 10
            realtime.add(AmapTransitCard.Realtime().apply { mainTitle = "即将进站" })
            current = true
        }
        fun tripWith(origin: String) = AmapTransitCard.Trip().apply {
            status = AmapTransitCard.ARRIVE_ORIGIN_NEARBY
            originStation = origin
            destStation = "金安桥"
            navi.add(leg)
            current = leg
        }
        val card = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_WAITING
            status = AmapTransitCard.ARRIVE_ORIGIN_NEARBY
            type = AmapTransitCard.SUBWAY
            primary = "常营"
        }
        for (origin in listOf("常营(E东南口)", "常营地铁站", "龙湖长楹天街")) {
            val trip = tripWith(origin)
            val model = AmapTransitFocus.modelOf(trip, card)!!
            assertEquals("常营(E东南口)", model.title)
            assertEquals("即将进站", model.subText1)
            assertTrue("origin=$origin 首站候车应显示乘车码",
                AmapTransitFocus.rideCodeVisible(trip, card, model))
        }
        // 驶离首站（高德切到乘车卡且 remain 已减少）后隐藏
        leg.remain = 9
        val passed = tripWith("龙湖长楹天街").apply {
            status = AmapTransitCard.NEXT_STATION
        }
        val ridingCard = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_RIDING
            status = AmapTransitCard.NEXT_STATION
            type = AmapTransitCard.SUBWAY
        }
        assertFalse(AmapTransitFocus.rideCodeVisible(
            passed, ridingCard, AmapTransitFocus.modelOf(passed, ridingCard)!!))
    }

    @Test
    fun metroWalkToFirstStationShowsRideCodeNearStation() {
        val walk = leg(AmapTransitCard.WALK) {
            onName = "龙湖长楹天街"
            offName = "常营"
            current = true
        }
        val metro = leg(AmapTransitCard.SUBWAY) {
            lineName = "6号线"
            onName = "常营"
            offName = "金安桥"
            inportName = "E东南口"
            repeat(9) { via.add(AmapTransitCard.Station("站$it")) }
            remain = 10
        }
        fun tripWith(dist: Int, dur: Int) = AmapTransitCard.Trip().apply {
            originStation = "龙湖长楹天街"
            destStation = "金安桥"
            groupRemainDist = dist
            groupRemainTime = dur
            navi.add(walk)
            navi.add(metro)
            current = walk
        }
        val walkCard = AmapTransitCard.Card().apply {
            kind = AmapTransitCard.Card.KIND_WALK
            status = ""
            type = AmapTransitCard.WALK
        }
        val model = AmapTransitFocus.Model(title = "步行至常营(E东南口)")
        assertTrue(AmapTransitFocus.rideCodeVisible(tripWith(300, 240), walkCard, model))
        assertFalse(AmapTransitFocus.rideCodeVisible(tripWith(900, 720), walkCard, model))
        // 换乘去后续地铁站时不提前显示，仅首次进站
        val midMetro = leg(AmapTransitCard.SUBWAY) {
            lineName = "10号线"
            onName = "呼家楼"
            offName = "金安桥"
            remain = 8
        }
        val transferWalkTrip = AmapTransitCard.Trip().apply {
            originStation = "龙湖长楹天街"
            destStation = "金安桥"
            groupRemainDist = 200
            navi.add(metro)
            navi.add(walk)
            navi.add(midMetro)
            current = walk
        }
        assertFalse(AmapTransitFocus.rideCodeVisible(transferWalkTrip, walkCard, model))
    }

    @Test
    fun showcaseWalkAndTransferLinesShowRideCode() {
        val steps = AmapTransitShowcase.steps

        // 05 步行到地铁站 · 走向常营(E东南口)：300 米内提前挂乘车码
        val walkToMetro = AmapTransitCard.Trip.parse(JSONObject(steps[4].entity))
        val walkCard = AmapTransitCard.of(walkToMetro)!!
        assertEquals(AmapTransitCard.Card.KIND_WALK, walkCard.kind)
        val walkModel = AmapTransitFocus.modelOf(walkToMetro, walkCard)!!
        assertEquals("常营(E东南口)", walkModel.title)
        assertTrue(AmapTransitFocus.rideCodeVisible(walkToMetro, walkCard, walkModel))

        // 06 步行到地铁站 · 首站即将进站：起点 POI 带出口也能显示乘车码
        val waitingMetro = AmapTransitCard.Trip.parse(JSONObject(steps[5].entity))
        val waitingCard = AmapTransitCard.of(waitingMetro)!!
        assertEquals(AmapTransitCard.Card.KIND_WAITING, waitingCard.kind)
        val waitingModel = AmapTransitFocus.modelOf(waitingMetro, waitingCard)!!
        assertEquals("常营(E东南口)", waitingModel.title)
        assertEquals("即将进站", waitingModel.subText1)
        assertTrue(AmapTransitFocus.rideCodeVisible(waitingMetro, waitingCard, waitingModel))

        // 07 公交下车步行换乘公交：442 路下车 → 步行 → 583 路 3 分钟到站
        val busToBus = AmapTransitCard.Trip.parse(JSONObject(steps[6].entity))
        val b2bCard = AmapTransitCard.of(busToBus)!!
        assertEquals(AmapTransitCard.Card.KIND_WALK, b2bCard.kind)
        val b2bModel = AmapTransitFocus.modelOf(busToBus, b2bCard)!!
        assertEquals("北京物资学院南站", b2bModel.title)
        assertEquals("3分钟", b2bModel.footerCountdown?.text1)
        assertTrue(AmapTransitFocus.rideCodeVisible(busToBus, b2bCard, b2bModel))

        // 08 6号线黄渠换乘583：黄渠下车 → 步行 → 583 路 3 分钟到站
        val metroToBus = AmapTransitCard.Trip.parse(JSONObject(steps[7].entity))
        val m2bCard = AmapTransitCard.of(metroToBus)!!
        assertEquals(AmapTransitCard.Card.KIND_WALK, m2bCard.kind)
        val m2bModel = AmapTransitFocus.modelOf(metroToBus, m2bCard)!!
        assertEquals("黄渠", m2bModel.title)
        assertEquals("3分钟", m2bModel.footerCountdown?.text1)
        assertTrue(AmapTransitFocus.rideCodeVisible(metroToBus, m2bCard, m2bModel))
    }

    @Test
    fun endCardShowsRideCodeAndHoldsTripForIt() {
        // 终点站终卡「已到达」：即使终点 POI（市图书馆）不等于地铁终点站（市民中心），
        // 只要行程含公交/地铁段，开启乘车码时就挂出出站/下车码按钮。
        val trip = AmapTransitCard.Trip.parse(JSONObject(TransitShowcaseFixtures.steps[11].entity))
        val card = AmapTransitCard.of(trip)!!
        assertEquals(AmapTransitCard.Card.KIND_FINAL, card.kind)
        val model = AmapTransitFocus.modelOf(trip, card)!!
        assertTrue(AmapTransitFocus.rideCodeVisible(trip, card, model))

        // 纯步行行程没有乘车码可扫，终卡不挂按钮。
        val walkOnly = JSONObject()
            .put("status", AmapTransitCard.ARRIVE_FINAL_DESTINATION)
            .put("entityId", "walk-only")
            .put("destStation", "目的地")
            .put("naviInfo", JSONArray().put(JSONObject()
                .put("transportType", AmapTransitCard.WALK)
                .put("isCurrent", true)
                .put("walkingOrRideLength", "500")
                .put("walkingOrRideDuration", "420")))
        val walkTrip = AmapTransitCard.Trip.parse(walkOnly)
        val walkCard = AmapTransitCard.of(walkTrip)!!
        assertEquals(AmapTransitCard.Card.KIND_FINAL, walkCard.kind)
        assertFalse(AmapTransitFocus.rideCodeVisible(
            walkTrip, walkCard, AmapTransitFocus.modelOf(walkTrip, walkCard)!!))

        // 开关开启 + 有公交/地铁：终卡保留等乘车码，不按 30 秒自动结束；关掉开关或无公交段则不保留。
        assertTrue(AmapTransitShare.holdFinalForRideCode(rideCodeEnabled = true, hasTransit = true))
        assertFalse(AmapTransitShare.holdFinalForRideCode(rideCodeEnabled = true, hasTransit = false))
        assertFalse(AmapTransitShare.holdFinalForRideCode(rideCodeEnabled = false, hasTransit = true))
    }

    @Test
    fun arrivalAndEndCardFloatDecisions() {
        // 换乘站 / 到站：新里程碑弹一次
        assertTrue(AmapTransitIsland.shouldFloatStatus(
            AmapTransitCard.ARRIVE_TRANSFER_STATION, "3|riding"))
        assertTrue(AmapTransitIsland.shouldFloatStatus(
            AmapTransitCard.ARRIVE_LINE_DESTINATION, "4|riding"))
        // 高德最后一程常从「即将下车」直接跳到终卡「已到达」→ 弹，提醒下车
        assertTrue(AmapTransitIsland.shouldFloatStatus(
            AmapTransitCard.ARRIVE_FINAL_DESTINATION, "4|riding"))
        // 已经弹过「到站」再切终卡 → 不重复弹
        assertFalse(AmapTransitIsland.shouldFloatStatus(
            AmapTransitCard.ARRIVE_FINAL_DESTINATION, "7|arrival"))
        // 地铁到站弹过后中间插了步行卡，终卡仍不重复弹
        assertFalse(AmapTransitIsland.shouldFloatStatus(
            AmapTransitCard.ARRIVE_FINAL_DESTINATION, "|walk", finalFloated = true))
        // 行驶中 / 即将下车不弹
        assertFalse(AmapTransitIsland.shouldFloatStatus(AmapTransitCard.NEXT_DESTINATION, "3|riding"))
        assertFalse(AmapTransitIsland.shouldFloatStatus(AmapTransitCard.NEXT_STATION, "5|riding"))
    }
}
