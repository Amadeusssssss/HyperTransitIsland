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
}
