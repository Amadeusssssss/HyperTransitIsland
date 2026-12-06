package io.github.amadeusssssss.hypertransit.transit

import io.github.amadeusssssss.hypertransit.TransitContract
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
}
