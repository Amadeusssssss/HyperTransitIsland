package io.github.amadeusssssss.hypertransit.transit

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/**
 * Interactive transit ride simulator for the app's preview screen: pick any two stations on a
 * built-in Beijing metro / bus line (or any custom pair), then step station by station with
 * 上一站 / 下一站. Every step emits a synthetic 高德 entity through the normal [AmapTransitShare.tell]
 * pipeline, so the super-island card, first/last-station ride-code button, bus ride-code windows
 * and the ride-code button all react exactly as they do on a live trip.
 */
internal object AmapTransitRideSim {

    private data class Line(
        val name: String,
        val color: String,
        val stops: List<String>,
        val bus: Boolean = false,
    )

    private val LINES = listOf(
        Line(
            name = "6号线",
            color = "#B58500",
            stops = listOf(
                "金安桥", "苹果园", "杨庄", "西黄村", "廖公庄", "田村", "海淀五路居", "慈寿寺",
                "花园桥", "白石桥南", "二里沟", "车公庄西", "车公庄", "平安里", "北海北",
                "南锣鼓巷", "东四", "朝阳门", "东大桥", "呼家楼", "金台路", "十里堡", "青年路",
                "褡裢坡", "黄渠", "常营", "草房", "物资学院路", "通州北关", "通运门", "北运河西",
                "北运河东", "郝家府", "东夏园", "潞城", "潞阳",
            ),
        ),
        Line(
            name = "5号线",
            color = "#AA0061",
            stops = listOf(
                "宋家庄", "刘家窑", "蒲黄榆", "天坛东门", "磁器口", "崇文门", "东单", "灯市口",
                "东四", "张自忠路", "北新桥", "雍和宫", "和平里北街", "和平西桥", "惠新西街南口",
                "惠新西街北口", "大屯路东", "北苑路北", "立水桥南", "立水桥", "天通苑南",
                "天通苑", "天通苑北",
            ),
        ),
        Line(
            name = "1号线",
            color = "#C23A30",
            stops = listOf(
                "苹果园", "古城", "八角游乐园", "八宝山", "玉泉路", "五棵松", "万寿路",
                "公主坟", "军事博物馆", "木樨地", "南礼士路", "复兴门", "西单", "天安门西",
                "天安门东", "王府井", "东单", "建国门", "永安里", "国贸", "大望路",
                "四惠", "四惠东", "高碑店", "花庄", "环球度假区",
            ),
        ),
        // 北京公交 1 路（长安街骨干线，与地铁 1 号线并行）
        Line(
            name = "1路(公交)",
            color = "#00875A",
            bus = true,
            stops = listOf(
                "公主坟", "军事博物馆", "木樨地", "南礼士路", "复兴门", "西单", "天安门西",
                "天安门东", "王府井", "东单", "建国门", "永安里", "国贸", "大望路", "四惠站",
            ),
        ),
        // 北京公交 632 路（中关村—大屯东，南北干线）
        Line(
            name = "632路(公交)",
            color = "#0072BC",
            bus = true,
            stops = listOf(
                "中关村南", "中关村", "海淀黄庄", "人民大学", "魏公村", "国家图书馆",
                "动物园", "西直门", "积水潭", "德胜门", "安华桥", "安贞桥",
                "和平西桥", "惠新西街北口", "大屯东",
            ),
        ),
    )

    /** Quick-pick entries exposed to the preview UI (station names can overlap metro lines). */
    internal data class QuickLine(val name: String, val from: String, val to: String, val bus: Boolean)

    internal fun quickLines(): List<QuickLine> = LINES.map {
        QuickLine(it.name, it.stops.first(), it.stops.last(), it.bus)
    }

    private var lineName = "6号线"
    private var lineColor = "#B58500"
    private var lineBus = false
    private var lineDirection = "金安桥"
    private var stations: List<String> = emptyList()
    private var index = 0

    private fun norm(s: String): String = s.trim().trimEnd('站').trim()

    private fun Line.indexOfStop(s: String): Int = stops.indexOfFirst { norm(it) == s }

    /** Rough ETA string matching 高德's 「N分钟·HH:MM到达」 format. */
    private fun remainMessage(minutes: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, minutes) }
        val arrival = String.format(
            Locale.ROOT, "%02d:%02d到达",
            cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE),
        )
        return "${minutes}分钟·$arrival"
    }

    private fun minutesLeft(last: Int): Int = (last - index).coerceAtLeast(1) * (if (lineBus) 3 else 2)

    /** Sets the route and resets to the boarding (first) station. Returns [describe]. */
    @Synchronized
    fun set(fromRaw: String, toRaw: String, lineHint: String = ""): String {
        val from = norm(fromRaw)
        val to = norm(toRaw)
        if (from.isEmpty() || to.isEmpty() || from == to) {
            stations = emptyList()
            index = 0
            return describe()
        }
        val candidates = if (lineHint.isNotBlank()) {
            LINES.filter { norm(it.name) == norm(lineHint) }
        } else LINES
        val match = candidates.firstOrNull { line ->
            val a = line.indexOfStop(from)
            val b = line.indexOfStop(to)
            a >= 0 && b >= 0 && a != b
        }
        if (match != null) {
            val a = match.indexOfStop(from)
            val b = match.indexOfStop(to)
            lineName = match.name
            lineColor = match.color
            lineBus = match.bus
            if (a < b) {
                stations = match.stops.subList(a, b + 1)
                lineDirection = match.stops.last()
            } else {
                stations = match.stops.subList(b, a + 1).asReversed()
                lineDirection = match.stops.first()
            }
        } else {
            // Unknown stations still work as a two-stop custom ride.
            lineName = "模拟线路"
            lineColor = "#0092BC"
            lineBus = false
            lineDirection = to
            stations = listOf(from, to)
        }
        index = 0
        return describe()
    }

    /** Moves the simulated train/bus by [delta] stations; returns [describe]. */
    @Synchronized
    fun step(delta: Int): String {
        if (stations.size >= 2) index = (index + delta).coerceIn(0, stations.size - 1)
        return describe()
    }

    /**
     * Machine-readable state for the UI:
     * `ride|line|direction|s0,s1,...,sn|index|currentStation|bus|metro|N分钟·HH:MM到达`
     */
    @Synchronized
    fun describe(): String = listOf(
        "ride", lineName, lineDirection, stations.joinToString(","),
        index.toString(), stations.getOrNull(index).orEmpty(),
        if (lineBus) "bus" else "metro",
        if (stations.size >= 2) remainMessage(minutesLeft(stations.size - 1)) else "",
    ).joinToString("|")

    /** Synthetic 高德 entity + status for the current position, or null if no route is set. */
    @Synchronized
    fun entity(): Pair<String, String>? {
        if (stations.size < 2) return null
        val last = stations.size - 1
        val atStart = index <= 0
        val atEnd = index >= last
        val remain = (last - index).coerceAtLeast(1)
        // 高德语义：on_station 是本段上车站，via_st_list 是沿途站（不含终点），
        // remainStations 是到终点的剩余站数。ARRIVE_COMMON_STATION（当前站）由
        // X(via, remain) = via[via.size - remain] 命名；via 为空时回退为 onName。
        // 所以 fill 全程中间站并让 remain 随站点递减，卡片才会显示「当前站 X」。
        val via = if (atStart || atEnd) emptyList() else stations.subList(1, last)
        val status = if (atEnd) AmapTransitCard.NEXT_DESTINATION else AmapTransitCard.ARRIVE_COMMON_STATION
        val type = if (lineBus) AmapTransitCard.BUS else AmapTransitCard.SUBWAY
        val leg = AmapTransitShowcase.leg(
            type = type,
            line = lineName,
            dir = lineDirection,
            bg = lineColor,
            on = stations.first(),
            via = via,
            off = stations.last(),
            remain = remain,
            current = true,
            inport = if (lineBus) "" else "A口",
            outport = if (lineBus) "" else "A口",
        )
        val entity = AmapTransitShowcase.trip(
            status = status,
            origin = stations.first(),
            dest = stations.last(),
            exit = if (lineBus) "" else "A口",
            remainMsg = remainMessage(minutesLeft(last)),
            legPercent = index.toDouble() / last,
            legs = listOf(leg),
        )
        return entity to status
    }

    /**
     * Synthetic waiting-card entity for a bus line, used to test the "3 minutes before arrival"
     * ride-code window. Returns null on metro / custom routes.
     */
    @Synchronized
    fun waitingEntity(minutes: Int): Pair<String, String>? {
        if (!lineBus || stations.size < 2) return null
        val min = minutes.coerceIn(0, 60)
        val leg = AmapTransitShowcase.leg(
            type = AmapTransitCard.BUS,
            line = lineName,
            dir = lineDirection,
            bg = lineColor,
            on = stations.first(),
            via = emptyList(),
            off = stations.last(),
            remain = stations.size - 1,
            current = true,
        )
        val rt = JSONArray().put(
            JSONObject()
                .put("mainTitle", if (min == 0) "即将到站" else "${min}分钟")
                .put("lineName", lineName)
                .put("lineDirection", lineDirection),
        )
        leg.getJSONObject("on_station")
            .put("waitInfo", JSONObject().put("realTime", rt))
        leg.put("busWaitTime", (min * 60).toString())
        val entity = AmapTransitShowcase.trip(
            status = AmapTransitCard.WAITING,
            origin = stations.first(),
            dest = stations.last(),
            remainMsg = if (min == 0) "即将到站" else remainMessage(min),
            legPercent = 0.0,
            legs = listOf(leg),
        )
        return entity to AmapTransitCard.WAITING
    }

    /** Parses [describe] for tests / UI: line, direction, stations, index, current station. */
    internal data class State(
        val line: String,
        val direction: String,
        val stations: List<String>,
        val index: Int,
        val current: String,
        val next: String,
        val bus: Boolean = false,
    ) {
        val remain: Int get() = (stations.size - 1 - index).coerceAtLeast(0)
    }

    internal fun parse(desc: String): State? {
        val p = desc.split("|")
        if (p.size < 6 || p[0] != "ride") return null
        val stops = if (p[3].isEmpty()) emptyList() else p[3].split(",")
        val idx = p[4].toIntOrNull() ?: return null
        return State(
            line = p[1],
            direction = p[2],
            stations = stops,
            index = idx,
            current = p[5],
            next = stops.getOrNull(idx + 1).orEmpty(),
            bus = p.getOrNull(6) == "bus",
        )
    }
}
