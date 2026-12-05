package com.nicolasguillen.taletime.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PurchasesTest {
    /** Turning the subscription on is the first step of docs/purchases.md's checklist ("Off in v1"), with this test. */
    @Test
    fun theFirstVersionSellsNothing() {
        assertFalse(SELLS_SUBSCRIPTION, "v1 ships without purchases, and RevenueCat never starts")
        assertFalse(sellsSubscription(revenueCatInTheBuild = true, agentAsked = false))
    }

    @Test
    fun anAgentCanSellInADebugBuildOnlyWithRevenueCatInIt() {
        assertTrue(sellsSubscription(revenueCatInTheBuild = true, agentAsked = true))
        assertFalse(sellsSubscription(revenueCatInTheBuild = false, agentAsked = true), "iOS without the package")
    }
}
