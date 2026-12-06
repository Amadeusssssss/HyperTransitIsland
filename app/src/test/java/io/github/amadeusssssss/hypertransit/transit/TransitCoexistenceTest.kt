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
    fun `yields to native 1236 walk island only during walk-related stages`() {
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WALK_NAVI, walkIslandUp = false))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WALK, walkIslandUp = true))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_TRANSFER, walkIslandUp = true))
        assertTrue(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_ARRIVAL, walkIslandUp = true))

        assertFalse(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WALK, walkIslandUp = false))
        assertFalse(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_WAITING, walkIslandUp = true))
        assertFalse(AmapTransitIsland.shouldYieldToNativeWalk(AmapTransitCard.Card.KIND_RIDING, walkIslandUp = true))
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
}
