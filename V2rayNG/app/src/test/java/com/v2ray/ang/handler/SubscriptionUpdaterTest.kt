package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.SubscriptionItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit

class SubscriptionUpdaterTest {
    private val twelveHours = TimeUnit.HOURS.toMillis(12)
    private val lastUpdated = 1_700_000_000_000L
    private val subscription = SubscriptionItem(url = "https://example.test/sub", lastUpdated = lastUpdated)

    @Test
    fun newSubscriptionsRefreshTwelveHoursAfterSuccess() {
        assertTrue(SubscriptionUpdater.isScheduled(subscription))
        assertEquals(twelveHours, SubscriptionUpdater.remainingDelay(subscription, lastUpdated))
        assertEquals(1L, SubscriptionUpdater.remainingDelay(subscription, lastUpdated + twelveHours - 1L))
        assertEquals(0L, SubscriptionUpdater.remainingDelay(subscription, lastUpdated + twelveHours))
        assertEquals(0L, SubscriptionUpdater.remainingDelay(subscription, lastUpdated + twelveHours * 2))
    }

    @Test
    fun anImportedSubscriptionWithoutASuccessfulRefreshIsDueImmediately() {
        assertEquals(0L, SubscriptionUpdater.remainingDelay(subscription.copy(lastUpdated = -1), lastUpdated))
    }

    @Test
    fun disabledOrLocalSubscriptionsDoNotScheduleWork() {
        assertFalse(SubscriptionUpdater.isScheduled(subscription.copy(autoUpdate = false)))
        assertFalse(SubscriptionUpdater.isScheduled(subscription.copy(enabled = false)))
        assertFalse(SubscriptionUpdater.isScheduled(subscription.copy(url = "")))
    }
}
