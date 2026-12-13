package com.example.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.CachedReminderRecord
import com.example.data.PromiseItem
import com.example.data.RecurrenceRule
import com.example.data.UserProfile
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
import com.example.data.WidgetStateStore
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val TAG_REMINDERS = "lifeloop_item_reminders"
    private const val UNIQUE_DAILY_DIGEST = "lifeloop_daily_digest"

    fun syncWorkspaceReminders(
        context: Context,
        profile: UserProfile?,
        promises: List<PromiseItem>,
        waitingItems: List<WaitingItem>
    ) {
        val appContext = context.applicationContext
        val store = WidgetStateStore(appContext)
        val enabled = profile?.notificationsEnabled ?: true
        val digestEnabled = profile?.recurringDigestEnabled ?: true
        val briefingTime = profile?.dailyBriefingTime ?: "08:00"
        val customTime = profile?.customReminderTime ?: "09:00"
        val leadHours = (profile?.reminderLeadHours ?: 24).coerceIn(0, 168)

        store.saveDigestPreferences(enabled && digestEnabled, briefingTime, customTime)

        val workManager = runCatching { WorkManager.getInstance(appContext) }.getOrNull() ?: return

        if (!enabled) {
            workManager.cancelAllWorkByTag(TAG_REMINDERS)
            workManager.cancelUniqueWork(UNIQUE_DAILY_DIGEST)
            store.saveScheduledReminders(emptyList())
            return
        }

        val now = System.currentTimeMillis()
        val leadMillis = leadHours * 3_600_000L
        val records = mutableListOf<CachedReminderRecord>()

        promises.filter { !it.isTerminal() }.forEach { promise ->
            val explicitTrigger = promise.reminderMillis
            val computedTrigger = explicitTrigger ?: (promise.dueDateMillis - leadMillis)
            val triggerAt = when {
                computedTrigger > now + 5_000L -> computedTrigger
                promise.dueDateMillis > now + 5_000L -> promise.dueDateMillis
                promise.recurrenceEnum != RecurrenceRule.NONE ->
                    now + promise.recurrenceEnum.intervalDays * 86_400_000L
                else -> return@forEach
            }
            val amt = promise.amountText?.let { " ($it)" }.orEmpty()
            records += CachedReminderRecord(
                id = "promise_${promise.id}",
                kind = LifeLoopReminderWorker.KIND_PROMISE,
                title = "Commitment: ${promise.title}$amt",
                subtitle = "${promise.directionEnum.label} · ${promise.personName}",
                triggerAtMillis = triggerAt,
                recurrenceWire = promise.recurrence,
                deepLinkRoute = "promises"
            )
        }

        waitingItems.filter { it.statusEnum != WaitingStatus.RECEIVED }.forEach { waiting ->
            val explicitTrigger = waiting.reminderMillis
            val computedTrigger = explicitTrigger ?: (waiting.expectedDateMillis - leadMillis)
            val triggerAt = when {
                computedTrigger > now + 5_000L -> computedTrigger
                waiting.expectedDateMillis > now + 5_000L -> waiting.expectedDateMillis
                waiting.recurrenceEnum != RecurrenceRule.NONE ->
                    now + waiting.recurrenceEnum.intervalDays * 86_400_000L
                else -> return@forEach
            }
            records += CachedReminderRecord(
                id = "waiting_${waiting.id}",
                kind = LifeLoopReminderWorker.KIND_WAITING,
                title = "Waiting For: ${waiting.title}",
                subtitle = "Follow up with ${waiting.ownerName} (${waiting.categoryEnum.label})",
                triggerAtMillis = triggerAt,
                recurrenceWire = waiting.recurrence,
                deepLinkRoute = "waiting"
            )
        }

        // Cancel previous reminders cleanly and schedule deduplicated unique work per active record
        workManager.cancelAllWorkByTag(TAG_REMINDERS)
        store.saveScheduledReminders(records)
        records.forEach { scheduleReminder(appContext, it) }

        if (digestEnabled) {
            scheduleDailyDigest(appContext, briefingTime)
        } else {
            workManager.cancelUniqueWork(UNIQUE_DAILY_DIGEST)
        }
    }

    fun scheduleReminder(context: Context, record: CachedReminderRecord) {
        val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        val delayMs = (record.triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(10_000L)
        val input = Data.Builder()
            .putString(LifeLoopReminderWorker.KEY_ITEM_ID, record.id)
            .putString(LifeLoopReminderWorker.KEY_KIND, record.kind)
            .putString(LifeLoopReminderWorker.KEY_TITLE, record.title)
            .putString(LifeLoopReminderWorker.KEY_SUBTITLE, record.subtitle)
            .putString(LifeLoopReminderWorker.KEY_RECURRENCE, record.recurrenceWire)
            .putString(LifeLoopReminderWorker.KEY_ROUTE, record.deepLinkRoute)
            .build()

        val request = OneTimeWorkRequestBuilder<LifeLoopReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag(TAG_REMINDERS)
            .build()

        workManager.enqueueUniqueWork(
            "lifeloop_reminder_${record.id}",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun scheduleDailyDigest(context: Context, hhMm: String) {
        val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        val delayMs = computeNextDelayForTime(hhMm)
        val input = Data.Builder()
            .putString(LifeLoopReminderWorker.KEY_ITEM_ID, UNIQUE_DAILY_DIGEST)
            .putString(LifeLoopReminderWorker.KEY_KIND, LifeLoopReminderWorker.KIND_DAILY_DIGEST)
            .putString(LifeLoopReminderWorker.KEY_ROUTE, "briefing")
            .build()

        val request = OneTimeWorkRequestBuilder<LifeLoopReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_DAILY_DIGEST,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAllOnSignOut(context: Context) {
        val appContext = context.applicationContext
        val workManager = runCatching { WorkManager.getInstance(appContext) }.getOrNull() ?: return
        workManager.cancelAllWorkByTag(TAG_REMINDERS)
        workManager.cancelUniqueWork(UNIQUE_DAILY_DIGEST)
    }

    fun rescheduleFromCache(context: Context) {
        val appContext = context.applicationContext
        val store = WidgetStateStore(appContext)
        val now = System.currentTimeMillis()
        store.loadScheduledReminders()
            .filter { it.triggerAtMillis > now - 3_600_000L }
            .forEach { scheduleReminder(appContext, it) }
        if (store.isDigestEnabled()) {
            scheduleDailyDigest(appContext, store.getBriefingTime())
        }
    }

    fun computeNextDelayForTime(hhMm: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val parts = hhMm.trim().split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 15_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(15_000L)
    }
}
