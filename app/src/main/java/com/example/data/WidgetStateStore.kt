package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CachedReminderRecord(
    val id: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val triggerAtMillis: Long,
    val recurrenceWire: String,
    val deepLinkRoute: String
)

class WidgetStateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lifeloop_widget_state", Context.MODE_PRIVATE)

    fun saveSummary(snapshot: WidgetSummarySnapshot) {
        prefs.edit()
            .putInt(KEY_PROMISES, snapshot.openPromisesCount)
            .putInt(KEY_OVERDUE, snapshot.overdueCount)
            .putInt(KEY_WAITING, snapshot.waitingCount)
            .putInt(KEY_INBOX, snapshot.unreadInboxCount)
            .putString(KEY_HEADLINE, snapshot.nextFocusHeadline)
            .apply()
    }

    fun loadSummary(): WidgetSummarySnapshot = WidgetSummarySnapshot(
        openPromisesCount = prefs.getInt(KEY_PROMISES, 0),
        overdueCount = prefs.getInt(KEY_OVERDUE, 0),
        waitingCount = prefs.getInt(KEY_WAITING, 0),
        unreadInboxCount = prefs.getInt(KEY_INBOX, 0),
        nextFocusHeadline = prefs.getString(KEY_HEADLINE, null)
            ?: "Open LifeLoop to review today's priorities."
    )

    fun saveScheduledReminders(records: List<CachedReminderRecord>) {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("kind", rec.kind)
                    put("title", rec.title)
                    put("subtitle", rec.subtitle)
                    put("triggerAtMillis", rec.triggerAtMillis)
                    put("recurrenceWire", rec.recurrenceWire)
                    put("deepLinkRoute", rec.deepLinkRoute)
                }
            )
        }
        prefs.edit().putString(KEY_REMINDERS, arr.toString()).apply()
    }

    fun loadScheduledReminders(): List<CachedReminderRecord> {
        val raw = prefs.getString(KEY_REMINDERS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                CachedReminderRecord(
                    id = obj.optString("id"),
                    kind = obj.optString("kind"),
                    title = obj.optString("title"),
                    subtitle = obj.optString("subtitle"),
                    triggerAtMillis = obj.optLong("triggerAtMillis"),
                    recurrenceWire = obj.optString("recurrenceWire", RecurrenceRule.NONE.wire),
                    deepLinkRoute = obj.optString("deepLinkRoute", "home")
                ).takeIf { it.id.isNotBlank() && it.title.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDigestPreferences(enabled: Boolean, briefingTime: String, customReminderTime: String) {
        prefs.edit()
            .putBoolean(KEY_DIGEST_ENABLED, enabled)
            .putString(KEY_BRIEFING_TIME, briefingTime)
            .putString(KEY_CUSTOM_REMINDER_TIME, customReminderTime)
            .apply()
    }

    fun isDigestEnabled(): Boolean = prefs.getBoolean(KEY_DIGEST_ENABLED, true)
    fun getBriefingTime(): String = prefs.getString(KEY_BRIEFING_TIME, "08:00") ?: "08:00"

    fun clearOnSignOut() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_PROMISES = "open_promises"
        private const val KEY_OVERDUE = "overdue_count"
        private const val KEY_WAITING = "waiting_count"
        private const val KEY_INBOX = "inbox_count"
        private const val KEY_HEADLINE = "next_headline"
        private const val KEY_REMINDERS = "scheduled_reminders_json"
        private const val KEY_DIGEST_ENABLED = "digest_enabled"
        private const val KEY_BRIEFING_TIME = "briefing_time"
        private const val KEY_CUSTOM_REMINDER_TIME = "custom_reminder_time"
    }
}
