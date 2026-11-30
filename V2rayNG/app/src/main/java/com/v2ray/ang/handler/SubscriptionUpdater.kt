package com.v2ray.ang.handler

import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.multiprocess.RemoteWorkManager
import androidx.work.workDataOf
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object SubscriptionUpdater {
    private const val SCHEDULE_MIGRATED = "zaizy_subscription_schedule_12h"
    private const val KEY_SUB_ID = "subId"
    const val ACTION_UPDATED = "${AppConfig.ANG_PACKAGE}.SUBSCRIPTIONS_UPDATED"

    fun sync(context: Context = AngApplication.application) {
        MmkvManager.withSubscriptionsLock {
            val migrate = !MmkvManager.decodeSettingsBool(SCHEDULE_MIGRATED)
            val policy = if (migrate) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
            for ((guid, subscription) in MmkvManager.decodeSubscriptions()) {
                if (migrate && subscription.url.isNotBlank()) {
                    subscription.autoUpdate = true
                    subscription.updateInterval = AppConfig.SUBSCRIPTION_DEFAULT_INTERVAL_MINUTES
                    MmkvManager.encodeSubscription(guid, subscription)
                }
                if (isScheduled(subscription) || migrate) scheduleOne(context, guid, policy)
            }
            if (migrate) MmkvManager.encodeSettings(SCHEDULE_MIGRATED, true)
        }
    }

    fun syncOne(context: Context = AngApplication.application, subId: String) {
        scheduleOne(context, subId, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
    }

    fun cancelOne(context: Context = AngApplication.application, subId: String) {
        RemoteWorkManager.getInstance(context).cancelUniqueWork(taskName(subId))
    }

    private fun taskName(subId: String) = "${AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME}_$subId"

    internal fun isScheduled(item: SubscriptionItem) = item.enabled && item.autoUpdate && item.url.isNotBlank()

    private fun intervalMinutes(item: SubscriptionItem) = item.updateInterval.coerceIn(
        AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES, Long.MAX_VALUE / TimeUnit.MINUTES.toMillis(1)
    )

    internal fun remainingDelay(item: SubscriptionItem, now: Long): Long {
        if (item.lastUpdated <= 0L) return 0L
        val interval = TimeUnit.MINUTES.toMillis(intervalMinutes(item))
        val elapsed = (now - item.lastUpdated).coerceAtLeast(0L)
        return (interval - elapsed).coerceAtLeast(0L)
    }

    private fun scheduleOne(context: Context, subId: String, policy: ExistingPeriodicWorkPolicy) {
        val item = MmkvManager.decodeSubscription(subId) ?: return
        if (!isScheduled(item)) {
            cancelOne(context, subId)
            return
        }

        val interval = intervalMinutes(item)
        val initialDelay = remainingDelay(item, System.currentTimeMillis())
        val request = PeriodicWorkRequestBuilder<UpdateTask>(interval, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(KEY_SUB_ID to subId))
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .addTag(AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME)
            .build()

        RemoteWorkManager.getInstance(context).enqueueUniquePeriodicWork(taskName(subId), policy, request)
        LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: scheduled [$subId] interval=${interval}min policy=$policy")
    }

    class UpdateTask(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
            val subId = inputData.getString(KEY_SUB_ID) ?: return@withContext Result.success()
            val subscription = MmkvManager.decodeSubscription(subId) ?: return@withContext Result.success()
            if (!isScheduled(subscription) || remainingDelay(subscription, System.currentTimeMillis()) > 0L) {
                return@withContext Result.success()
            }

            val result = AngConfigManager.updateConfigViaSub(SubscriptionCache(subId, subscription), reschedule = false)
            if (result.failureCount > 0) return@withContext Result.retry()
            if (result.successCount > 0) {
                applicationContext.sendBroadcast(Intent(ACTION_UPDATED).setPackage(AppConfig.ANG_PACKAGE))
                if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false)) {
                    MessageHelper.sendMsg2SubscriptionService(
                        applicationContext,
                        SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, false, listOf(subId), postProcessOnly = true)
                    )
                }
            }
            Result.success()
        }
    }
}
