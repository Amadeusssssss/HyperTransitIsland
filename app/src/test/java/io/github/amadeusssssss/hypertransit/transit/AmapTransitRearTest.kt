package io.github.amadeusssssss.hypertransit.transit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rear-card layout selection is pure so it can be checked without inflating RemoteViews. */
class AmapTransitRearTest {

    @Test
    fun centerLayoutIsOnlyForFooterlessNonWarningCards() {
        assertTrue(AmapTransitFocus.shouldUseRearCenter(AmapTransitFocus.Model()))
        assertTrue(AmapTransitFocus.shouldUseRearCenter(AmapTransitFocus.Model(title = "南门站")))

        assertFalse(AmapTransitFocus.shouldUseRearCenter(
            AmapTransitFocus.Model(subText1 = "已停运(首06:20)", subWarn1 = true)))
        assertFalse(AmapTransitFocus.shouldUseRearCenter(
            AmapTransitFocus.Model(footerPill = AmapTransitFocus.PillSpec("45", 0, true))))
    }
}
