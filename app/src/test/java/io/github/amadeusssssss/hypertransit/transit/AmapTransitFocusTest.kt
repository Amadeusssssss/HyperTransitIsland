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
    fun allShowcaseStepsBuildValidModels() {
        val steps = AmapTransitShowcase.steps
        assertEquals(12, steps.size)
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
    }

    @Test
    fun earlyProgressOnMultiStopLegDoesNotShowSoonAlight() {
        val tripJson = JSONObject(AmapTransitShowcase.steps[7].entity).apply {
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
        val tripJson = JSONObject(AmapTransitShowcase.steps[4].entity).apply {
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
        val walkNaviJson = JSONObject(AmapTransitShowcase.steps[0].entity).apply {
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

        val finalJson = JSONObject(AmapTransitShowcase.steps[7].entity).apply {
            put("status", AmapTransitCard.ARRIVE_FINAL_DESTINATION)
            put("destStation", "市图书馆")
            put("totalDuration", 2100.0)
        }
        val finalTrip = AmapTransitCard.Trip.parse(finalJson)
        val finalModel = AmapTransitFocus.modelOf(finalTrip, AmapTransitCard.of(finalTrip)!!)!!
        assertEquals(AmapTransitFocus.BadgeKind.FLAG, finalModel.badgeKind)
        assertEquals("已到达", finalModel.pillLeftText)
        assertEquals("市图书馆", finalModel.title)

        val offJson = JSONObject(AmapTransitShowcase.steps[5].entity).apply {
            put("offRoute", true)
        }
        val offTrip = AmapTransitCard.Trip.parse(offJson)
        val offModel = AmapTransitFocus.modelOf(offTrip, AmapTransitCard.of(offTrip)!!)!!
        assertEquals(AmapTransitFocus.BadgeKind.ALERT, offModel.badgeKind)
        assertTrue(offModel.contentDanger)
    }

    @Test
    fun arrivalWithoutExitWalkOmitsDuplicateStatusText() {
        val base = JSONObject(AmapTransitShowcase.steps[7].entity).apply {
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

        val base = JSONObject(AmapTransitShowcase.steps[7].entity).apply {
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
        val base = JSONObject(AmapTransitShowcase.steps[9].entity).apply {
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
        val base = JSONObject(AmapTransitShowcase.steps[9].entity).apply {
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
        val inSt = JSONObject(AmapTransitShowcase.steps[9].entity).apply {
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

        val outSt = JSONObject(AmapTransitShowcase.steps[8].entity).apply {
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
}
