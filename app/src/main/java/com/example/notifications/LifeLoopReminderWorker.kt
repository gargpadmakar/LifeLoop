package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.CachedReminderRecord
import com.example.data.RecurrenceRule
import com.example.data.WidgetStateStore

class LifeLoopReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ITEM_ID).orEmpty()
        val kind = inputData.getString(KEY_KIND).orEmpty()
        val title = inputData.getString(KEY_TITLE).orEmpty()
        val subtitle = inputData.getString(KEY_SUBTITLE).orEmpty()
        val recurrenceWire = inputData.getString(KEY_RECURRENCE) ?: RecurrenceRule.NONE.wire
        val route = inputData.getString(KEY_ROUTE) ?: "home"

        val store = WidgetStateStore(applicationContext)

        if (kind == KIND_DAILY_DIGEST) {
            if (!store.isDigestEnabled()) return Result.success()
            val summary = store.loadSummary()
            val digestBody = if (summary.openPromisesCount == 0 && summary.waitingCount == 0) {
                "Your LifeLoop slate is clear. Tap to review your Daily Briefing or capture today's priorities."
            } else {
                "${summary.openPromisesCount} open promises, ${summary.overdueCount} overdue, ${summary.waitingCount} waiting-for items. ${summary.nextFocusHeadline}"
            }
            LifeLoopNotificationHelper.showNotification(
                context = applicationContext,
                notificationId = DAILY_DIGEST_NOTIFICATION_ID,
                title = "LifeLoop Daily Briefing",
                body = digestBody,
                deepLinkRoute = "briefing",
                isBriefing = true
            )
            ReminderScheduler.scheduleDailyDigest(applicationContext, store.getBriefingTime())
            return Result.success()
        }

        if (title.isBlank()) return Result.success()

        LifeLoopNotificationHelper.showNotification(
            context = applicationContext,
            notificationId = id.hashCode().let { if (it == 0) 101 else it },
            title = title,
            body = subtitle.ifBlank { "Open LifeLoop to review this commitment." },
            deepLinkRoute = route,
            isBriefing = false
        )

        val rule = RecurrenceRule.fromWire(recurrenceWire)
        if (rule != RecurrenceRule.NONE && id.isNotBlank()) {
            val nextTrigger = System.currentTimeMillis() + rule.intervalDays * 86_400_000L
            ReminderScheduler.scheduleReminder(
                context = applicationContext,
                record = CachedReminderRecord(
                    id = id,
                    kind = kind,
                    title = title,
                    subtitle = subtitle,
                    triggerAtMillis = nextTrigger,
                    recurrenceWire = rule.wire,
                    deepLinkRoute = route
                )
            )
        }

        return Result.success()
    }

    companion object {
        const val KEY_ITEM_ID = "item_id"
        const val KEY_KIND = "kind"
        const val KEY_TITLE = "title"
        const val KEY_SUBTITLE = "subtitle"
        const val KEY_RECURRENCE = "recurrence"
        const val KEY_ROUTE = "route"

        const val KIND_DAILY_DIGEST = "daily_digest"
        const val KIND_PROMISE = "promise"
        const val KIND_WAITING = "waiting"

        private const val DAILY_DIGEST_NOTIFICATION_ID = 7701
    }
}
