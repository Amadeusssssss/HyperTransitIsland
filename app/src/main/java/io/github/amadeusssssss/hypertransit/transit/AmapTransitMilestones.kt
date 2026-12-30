package io.github.amadeusssssss.hypertransit.transit
/**
 * Which milestone a bus or subway trip is at - what 高德 tells ColorOS outright (the entity's
 * `status`) and never says here. Worked out of what it does say: which leg its card is on, and
 * how many stops that leg has left.
 *
 *   - a ride first seen with all its stops still ahead is 候车 (2), until the first one goes by;
 *   - each stop that goes by is 当前站 (5) for [DWELL_MS], then 下一站 (3), and 下一站即终点 (4)
 *     before the leg's last stop;
 *   - 高德's card leaving a ride for the next leg is that ride reaching its end: 到达换乘站 (6)
 *     when another ride follows, else 到站 (7) - held up ([Hold]) because 高德 has already moved
 *     on, where ColorOS would still be showing it: a subway's 到站 for the five minutes
 *     GaoDePtRideCodeDeferBindManager holds the walk after it back (cut short by a ride code
 *     opened or a card swiped on the way out ([exited]), or 高德's own walking navigation coming
 *     up, as a walking entity cuts it on ColorOS), the others for [DWELL_MS];
 *   - a trip's last leg being a ride, its 到站 is when 高德 says the leg is over.
 *
 * No Android in here, so it can be tried on a computer (AmapTransitCardTest); the times are
 * whatever clock the caller gives.
 */
internal class AmapTransitMilestones {

    /** A ride that has been left, still shown: its milestone and until when. */
    class Hold(val leg: Int, val status: String, val until: Long, val subwayExit: Boolean)

    /** What to show: the leg, its milestone ("" on a walk), and when to look again (0: no need). */
    class Step(val leg: Int, val status: String, val held: Boolean, val wakeAt: Long)

    /** The leg 高德 last said is current. */
    var legAt = -1
        private set
    var hold: Hold? = null
        private set
    /** The ride's stops left when it was first seen, and the stops it has been seen at. */
    var boardRemain = 0
        private set
    val seen = ArrayList<String>()

    private var lastRemain = -1
    /** Whether the ride under way has been given a count yet. */
    val counted get() = lastRemain >= 0
    private var departed = false
    private var stopAt = 0L

    fun reset() {
        legAt = -1
        hold = null
        newLeg()
    }

    private fun newLeg() {
        lastRemain = -1
        boardRemain = 0
        departed = false
        stopAt = 0L
        seen.clear()
    }

    /**
     * 高德's card is on leg [at] of [legs]. Leaving a ride for a later leg holds the ride up;
     * [walking] and [subway] say what each leg is.
     */
    fun moveTo(at: Int, legs: Int, now: Long, walking: (Int) -> Boolean, subway: (Int) -> Boolean) {
        if (legAt >= 0 && at > legAt && !walking(legAt)) {
            val later = (legAt + 1 until legs).any { !walking(it) }
            hold = when {
                later -> Hold(legAt, AmapTransitCard.ARRIVE_TRANSFER_STATION, now + dwell(), false)
                subway(legAt) -> Hold(legAt, AmapTransitCard.ARRIVE_LINE_DESTINATION,
                    now + (SUBWAY_EXIT_MS * scale).toLong(), true)
                else -> Hold(legAt, AmapTransitCard.ARRIVE_LINE_DESTINATION, now + dwell(), false)
            }
        }
        if (at != legAt) newLeg()
        legAt = at
    }

    /** The held ride while its hold lasts - not once 高德's own walking navigation is up after a subway. */
    fun held(now: Long, walkIslandUp: Boolean): Hold? {
        val h = hold ?: return null
        if (now < h.until && !(h.subwayExit && walkIslandUp)) return h
        hold = null
        return null
    }

    /**
     * The way out of the station was taken - a ride code opened, a card's fare taken: a subway's
     * held 到站 ends now (GaoDePtRideCodeDeferBindManager.n). Whether there was one to end.
     */
    fun exited(): Boolean {
        if (hold?.subwayExit != true) return false
        hold = null
        return true
    }

    /**
     * The ride under way says [remain] stops are left of the [total] it has (0 when the plan
     * does not say), and that it is at or has just left [stop].
     */
    fun observe(remain: Int, total: Int, stop: String, now: Long) {
        if (lastRemain < 0) {
            // First sight: still at the stop it boards at, or already under way.
            departed = total > 0 && remain < total
            boardRemain = remain
        } else if (remain < lastRemain) {
            departed = true
            stopAt = now
        } else if (remain > lastRemain) {
            // More left than before: the count before was wrong, not the train going back. Read
            // again as at first sight - all of the ride ahead is still 候车.
            if (total > 0) departed = remain < total
            if (remain > boardRemain) boardRemain = remain
        }
        lastRemain = remain
        if (stop.isNotEmpty() && seen.lastOrNull() != stop) seen.add(stop)
    }

    /**
     * The ride's milestone. [last] is whether it is the trip's last leg and [over] whether 高德
     * says that leg is done; [named] whether the stops between its ends have names (a plan);
     * [tipType] is 高德's native `113:25.arriveRemind.tipType` (4=at stop ~5-8s, 16=cruising,
     * 8=approaching transfer/exit, 48=leg done), or -1 when unavailable.
     */
    fun rideStatus(
        remain: Int,
        last: Boolean,
        over: Boolean,
        named: Boolean,
        now: Long,
        tipType: Int = -1,
    ): Step {
        // For 1-stop legs `remain` never drops before arrival, so cruise/approaching tipType
        // confirms departure out of WAITING.
        if (!departed && (tipType == 16 || tipType == 8)) departed = true
        val s = when {
            last && (remain <= 0 || over) -> AmapTransitCard.ARRIVE_LINE_DESTINATION
            !departed -> AmapTransitCard.WAITING
            tipType == 4 -> AmapTransitCard.ARRIVE_COMMON_STATION
            tipType == 16 || tipType == 8 ->
                if (remain <= 1) AmapTransitCard.NEXT_DESTINATION else AmapTransitCard.NEXT_STATION
            now - stopAt < dwell() -> return Step(legAt, AmapTransitCard.ARRIVE_COMMON_STATION,
                false, stopAt + dwell())
            remain <= 1 -> AmapTransitCard.NEXT_DESTINATION
            // Without names the stop being approached cannot be named; the one it is at can.
            !named && seen.size >= 2 -> AmapTransitCard.ARRIVE_COMMON_STATION
            else -> AmapTransitCard.NEXT_STATION
        }
        return Step(legAt, s, false, 0L)
    }

    /** How long the times above last, as a share of themselves: a replayed ride runs them short. */
    var scale = 1.0

    private fun dwell() = (DWELL_MS * scale).toLong()

    companion object {
        /** Not a ColorOS figure: how long a stop, or a left ride, is shown when 高德 has moved on. */
        const val DWELL_MS = 8_000L
        /** GaoDePtRideCodeDeferBindManager.s: the walk after a subway is held back this long. */
        const val SUBWAY_EXIT_MS = 300_000L

        /** Shorter than this a transfer walk is a same-stop change, not worth a walking card. */
        const val PRE_WALK_MIN_M = 15.0
        const val PRE_WALK_MIN_S = 30.0

        /**
         * Whether the walk before a ride is a real one without a capsule of its own: 高德 folds
         * it into the ride's `footlength` / `foottime` (黄渠 -> 583: 272 米 / 5 分钟), and switches
         * its card to the ride while the rider is still on that walk, carrying the vehicle's own
         * stop count. A walk that already has its own capsule is handled by the capsule.
         */
        fun hasEmbeddedPreWalk(prevIsWalk: Boolean, footLen: Double, footTime: Double): Boolean =
            !prevIsWalk && (footLen >= PRE_WALK_MIN_M || footTime >= PRE_WALK_MIN_S)

        /**
         * Whether 高德's live data shows the rider at the boarding stop or on board: all the
         * ride's stops still ahead or its stop name is the boarding stop (waiting there), or the
         * stop name has moved to the next stop with (nearly) the full count still ahead (boarded).
         * While it is false the data can still be the vehicle's own position.
         */
        fun preWalkSane(total: Int, named: Int, remain: Int): Boolean = when {
            total <= 0 -> false
            named >= total -> true
            remain >= total -> true
            total >= 4 && named == total - 1 && remain >= total - 1 -> true
            else -> false
        }

        /**
         * Whether the walk before a ride is over: 高德's data is sane ([preWalkSane]), or a
         * long-past planned walk time ends it so a missing live feed cannot pin the card to the walk.
         */
        fun preWalkOver(
            total: Int,
            named: Int,
            remain: Int,
            elapsedMs: Long,
            walkMs: Long,
        ): Boolean = preWalkSane(total, named, remain) || elapsedMs > preWalkDeadlineMs(walkMs)

        /** How long a transfer walk may run before the card moves on: plan time plus slack. */
        fun preWalkDeadlineMs(walkMs: Long): Long =
            if (walkMs > 0) walkMs * 2 + 180_000L else 300_000L

        /**
         * Guards the first stop count of a newly entered ride. In a transfer walk 高德 often
         * pushes the next ride's card before the walk ends, with a count that is not the rider's
         * stops left (a residual 「1站」, or the vehicle's own distance to its terminus - 4 of 12
         * on 黄渠 -> 583 -> 西马庄). Showing that as 「N站后」 makes the island jump ahead and
         * back once the real sync arrives. With no cruising/arrival tip backing it, start from
         * the full leg and let the next sync decide.
         */
        fun guardInitialRemain(
            counted: Boolean,
            total: Int,
            remain: Int,
            tipType: Int,
            stillWalking: Boolean = false,
        ): Int = when {
            // 实时位置还在前面的步行换乘段：无论高德给什么计数，都按整段未出发处理，
            // 直到真正进入这一程（短线 2 站也要保护，所以只要求 total > 0）。
            stillWalking && total > 0 -> total
            counted || total < 3 -> remain
            tipType == 4 || tipType == 8 || tipType == 16 || tipType == 48 -> remain
            remain < total -> total
            else -> remain
        }

        /**
         * Whether a ride right after a walking leg is still that walk: 高德 often switches its
         * current capsule to the next ride while the rider is still walking. Until it names a
         * stop past the boarding stop or gives a real riding tip (4/16/48), a bare tip 8 or -1
         * is not evidence of having boarded - even for a 2-stop leg.
         */
        fun isApproachingAfterWalk(afterWalk: Boolean, named: Int, total: Int, tipType: Int): Boolean =
            afterWalk && total > 0 && (named <= 0 || named >= total) &&
                tipType != 4 && tipType != 16 && tipType != 48

        /**
         * Resolves remaining stops for the current leg from 高德's four signals without running a
         * stop ahead on subways (where `location.remainStations` can report 1 while the card's
         * own sentence still says 「2站后」) or letting a stale count leak right after boarding.
         */
        fun resolveRemain(
            bus: Boolean,
            total: Int,
            cardCount: Int,
            liveCount: Int,
            said: Int,
            named: Int,
            pct: Double,
            believed: Boolean,
            alreadyCounted: Boolean,
        ): Int {
            val validSaid = if (said > 0 && (total <= 0 || said <= total)) said else -1
            val validNamed = if (named > 0 && (total <= 0 || named <= total)) named else -1
            val counted = if (believed) {
                val ordered = if (bus) {
                    listOf(liveCount, validSaid, validNamed, cardCount)
                } else {
                    // Subway: prefer 高德's displayed sentence (「2站后」), then live stop count
                    // and matched stop name, before `location.remainStations` which can run 1 ahead.
                    listOf(validSaid, liveCount, validNamed, cardCount)
                }
                var picked = ordered.firstOrNull { it >= 0 }
                // Even on bus, don't drop to 1 when the card's own sentence explicitly says 2+ stops.
                if (picked == 1 && validSaid >= 2) picked = validSaid
                picked
            } else {
                total
            }
            var remain = counted ?: if (alreadyCounted || total <= 0) 0 else total
            val atStartByName = validNamed >= total && total >= 3
            // 只有进度几乎为 0 才视为仍在起点；0.30 过宽，会把已经开出 2 站的公交拉回整段。
            val atStartByPct = total >= 3 && pct in 0.0..0.05
            // 位置仍在起点（站名还是上车站或进度接近 0）时，任何小于整段的站数都不可信：
            // 换乘步行时高德会把车辆离终点的站数当乘客剩余站数（12 站线路首帧给 4 站）。
            if (remain < total && (atStartByName || atStartByPct)) {
                remain = if (validNamed > 1) validNamed else total
            }
            return remain
        }
    }
}
