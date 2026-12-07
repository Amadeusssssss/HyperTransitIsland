package io.github.amadeusssssss.hypertransit.transit

import io.github.amadeusssssss.hypertransit.TransitContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitCoexistenceTest {

    @Test
    fun `suppresses upstream HMC 1239 notification when takeover is enabled`() {
        assertTrue(
            AmapTransitIsland.shouldSuppressForeignTransitNotification(
                id = AmapTransitIsland.ID,
                channelId = TransitContract.HMC_CHANNEL_ID,
                owner = null,
                takeoverEnabled = true,
            )
        )
    }

    @Test
    fun `allows upstream HMC notification when takeover is disabled`() {
        assertFalse(
            AmapTransitIsland.shouldSuppressForeignTransitNotification(
                id = AmapTransitIsland.ID,
                channelId = TransitContract.HMC_CHANNEL_ID,
                owner = null,
                takeoverEnabled = false,
            )
        )
    }

    @Test
    fun `never suppresses own notification`() {
        assertFalse(
            AmapTransitIsland.shouldSuppressForeignTransitNotification(
                id = AmapTransitIsland.ID,
                channelId = TransitContract.CHANNEL_ID,
                owner = TransitContract.OWNER_VALUE,
                takeoverEnabled = true,
            )
        )
    }

    @Test
    fun `ignores other notification ids`() {
        assertFalse(
            AmapTransitIsland.shouldSuppressForeignTransitNotification(
                id = 1236,
                channelId = TransitContract.HMC_CHANNEL_ID,
                owner = null,
                takeoverEnabled = true,
            )
        )
    }

    @Test
    fun `one-stop leg leaves WAITING on cruise tipType`() {
        val m = AmapTransitMilestones()
        m.moveTo(at = 1, legs = 3, now = 1000L, walking = { it != 1 }, subway = { true })
        m.observe(remain = 1, total = 1, stop = "龙潭", now = 1000L)
        val waiting = m.rideStatus(remain = 1, last = false, over = false, named = true, now = 2000L, tipType = -1)
        assertEquals(AmapTransitCard.WAITING, waiting.status)
        val riding = m.rideStatus(remain = 1, last = false, over = false, named = true, now = 3000L, tipType = 16)
        assertEquals(AmapTransitCard.NEXT_DESTINATION, riding.status)
    }

    @Test
    fun `yields to native 1236 walk or cycling island across all transit stages`() {
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WALK_NAVI, walkIslandUp = false))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WALK, walkIslandUp = true))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_TRANSFER, walkIslandUp = true))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_ARRIVAL, walkIslandUp = true))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WAITING, walkIslandUp = true))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_RIDING, walkIslandUp = true))

        assertFalse(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WALK, walkIslandUp = false))
        assertFalse(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WAITING, walkIslandUp = false))
        assertFalse(
            AmapTransitIsland.shouldYieldToNativeWalk(
                AmapTransitCard.Card.KIND_WALK_NAVI,
                walkIslandUp = true,
                simulating = true,
            )
        )
    }

    @Test
    fun `mock location injector stays disabled until explicitly enabled`() {
        AmapMockLocation.setDebugEnabled(false)
        assertFalse(AmapMockLocation.debugEnabled)
        assertEquals("mock_loc|err|disabled", AmapMockLocation.inject(30.0, 120.0, 5.0f, 0.0f))

        AmapMockLocation.setDebugEnabled(true)
        AmapMockLocation.allowMock = true
        AmapMockLocation.setDebugEnabled(false)
        assertFalse(AmapMockLocation.debugEnabled)
        assertFalse(AmapMockLocation.allowMock)
    }

    @Test
    fun `resolveWalkIslandUp keeps native walk active while notification stays live`() {
        // Inside grace window right after notify(1236), even before activeNotifications reflects it.
        assertTrue(AmapTransitShare.resolveWalkIslandUp(simulating = false, posted = true, sincePostedMs = 500L, systemActive = false))
        // Stationary for 120s without reposting: stays true as long as NotificationManager reports 1236 active.
        assertTrue(AmapTransitShare.resolveWalkIslandUp(simulating = false, posted = true, sincePostedMs = 120_000L, systemActive = true))
        // User swiped away 1236 after grace window: yields back to HTI.
        assertFalse(AmapTransitShare.resolveWalkIslandUp(simulating = false, posted = true, sincePostedMs = 3_000L, systemActive = false))
        // Cross-process notify(1236) missed by local hook: detected via NotificationManager.
        assertTrue(AmapTransitShare.resolveWalkIslandUp(simulating = false, posted = false, sincePostedMs = -1L, systemActive = true))
        // Fallback when NotificationManager is unavailable (null): follows posted state.
        assertTrue(AmapTransitShare.resolveWalkIslandUp(simulating = false, posted = true, sincePostedMs = 10_000L, systemActive = null))
        assertFalse(AmapTransitShare.resolveWalkIslandUp(simulating = false, posted = false, sincePostedMs = -1L, systemActive = null))
        // Never yields during simulation.
        assertFalse(AmapTransitShare.resolveWalkIslandUp(simulating = true, posted = true, sincePostedMs = 500L, systemActive = true))
    }

    @Test
    fun `shouldSkipTell allows refresh when walkIslandUp flips even for identical entity`() {
        val entity = "{\"status\":\"\"}"
        // Identical entity + identical walkIslandUp within 60s -> skip.
        assertTrue(
            AmapTransitShare.shouldSkipTell(
                entity = entity,
                lastSent = entity,
                now = 10_000L,
                lastSentAt = 5_000L,
                walkIslandUp = false,
                lastWalkIslandUp = false,
            )
        )
        // Native 1236 just appeared -> must NOT skip so 1239 is cancelled immediately.
        assertFalse(
            AmapTransitShare.shouldSkipTell(
                entity = entity,
                lastSent = entity,
                now = 10_000L,
                lastSentAt = 5_000L,
                walkIslandUp = true,
                lastWalkIslandUp = false,
            )
        )
        // Native 1236 just disappeared -> must NOT skip so 1239 is restored immediately.
        assertFalse(
            AmapTransitShare.shouldSkipTell(
                entity = entity,
                lastSent = entity,
                now = 15_000L,
                lastSentAt = 10_000L,
                walkIslandUp = false,
                lastWalkIslandUp = true,
            )
        )
        // Keepalive window elapsed -> must NOT skip.
        assertFalse(
            AmapTransitShare.shouldSkipTell(
                entity = entity,
                lastSent = entity,
                now = 70_000L,
                lastSentAt = 5_000L,
                walkIslandUp = true,
                lastWalkIslandUp = true,
            )
        )
    }
}
