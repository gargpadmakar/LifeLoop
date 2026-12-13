package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class InboxCategory(val wire: String, val label: String) {
    TASK("task", "Task"),
    PROMISE("promise", "Promise"),
    WAITING("waiting", "Waiting"),
    MEMORY("memory", "Memory"),
    IDEA("idea", "Idea");

    companion object {
        fun fromWire(raw: String?): InboxCategory =
            entries.firstOrNull { it.wire == raw } ?: TASK
    }
}

enum class InboxStatus(val wire: String, val label: String) {
    UNREAD("unread", "Unread"),
    PROCESSED("processed", "Processed"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromWire(raw: String?): InboxStatus =
            entries.firstOrNull { it.wire == raw } ?: UNREAD
    }
}

enum class InboxSource(val wire: String, val label: String) {
    QUICK_CAPTURE("quick_capture", "Quick Capture"),
    EMAIL("email", "Email"),
    MEETING("meeting", "Meeting"),
    VOICE("voice", "Voice Note"),
    MANUAL("manual", "Manual");

    companion object {
        fun fromWire(raw: String?): InboxSource =
            entries.firstOrNull { it.wire == raw } ?: QUICK_CAPTURE
    }
}

enum class InboxAttachmentType(val wire: String, val label: String) {
    NONE("none", "Text"),
    VOICE("voice", "Voice"),
    SCREENSHOT("screenshot", "Screenshot"),
    IMAGE("image", "Image"),
    PDF("pdf", "PDF");

    companion object {
        fun fromWire(raw: String?): InboxAttachmentType =
            entries.firstOrNull { it.wire == raw } ?: NONE
    }
}

enum class PromiseDirection(val wire: String, val label: String) {
    MADE_BY_ME("made_by_me", "Made by me"),
    MADE_TO_ME("made_to_me", "Made to me");

    companion object {
        fun fromWire(raw: String?): PromiseDirection =
            entries.firstOrNull { it.wire == raw } ?: MADE_BY_ME
    }
}

enum class PromisePriority(val wire: String, val label: String) {
    HIGH("high", "High"),
    MEDIUM("medium", "Medium"),
    LOW("low", "Low");

    companion object {
        fun fromWire(raw: String?): PromisePriority =
            entries.firstOrNull { it.wire == raw } ?: MEDIUM
    }
}

enum class PromiseStatus(val wire: String, val label: String) {
    ACTIVE("active", "Active"),
    COMPLETED("completed", "Completed"),
    OVERDUE("overdue", "Overdue"),
    DEFERRED("deferred", "Deferred"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(raw: String?): PromiseStatus =
            entries.firstOrNull { it.wire == raw } ?: ACTIVE
    }
}

enum class WaitingStatus(val wire: String, val label: String) {
    PENDING("pending", "Pending"),
    FOLLOWED_UP("followed_up", "Followed Up"),
    RECEIVED("received", "Received"),
    OVERDUE("overdue", "Overdue");

    companion object {
        fun fromWire(raw: String?): WaitingStatus =
            entries.firstOrNull { it.wire == raw } ?: PENDING
    }
}

enum class WaitingCategory(val wire: String, val label: String, val defaultNextAction: String) {
    DELIVERY("delivery", "Delivery", "Check courier tracking or message dispatch support"),
    REFUND("refund", "Refund", "Verify refund reference ID and send order receipt"),
    BANK_COMPLAINT("bank_complaint", "Bank Complaint", "Follow up with complaint ticket number for status"),
    APPROVAL("approval", "Approval", "Send a concise summary and request sign-off"),
    DOCUMENT("document", "Document", "Confirm format requirements and request PDF copy"),
    REPAIR("repair", "Repair", "Ask service desk for updated turnaround ETA"),
    CUSTOMER_RESPONSE("customer_response", "Response", "Send polite check-in with clear yes/no question"),
    REPAYMENT("repayment", "Repayment", "Share payment confirmation details or gentle reminder"),
    OTHER("other", "Other", "Send a brief status check-in");

    companion object {
        fun fromWire(raw: String?): WaitingCategory =
            entries.firstOrNull { it.wire == raw } ?: OTHER
    }
}

enum class RecurrenceRule(val wire: String, val label: String, val intervalDays: Long) {
    NONE("none", "One-time", 0L),
    DAILY("daily", "Daily", 1L),
    WEEKLY("weekly", "Weekly", 7L),
    MONTHLY("monthly", "Monthly", 30L);

    companion object {
        fun fromWire(raw: String?): RecurrenceRule =
            entries.firstOrNull { it.wire == raw } ?: NONE
    }
}

enum class TimelineEventType(val wire: String, val label: String) {
    COMMITMENT("commitment", "Commitment"),
    MILESTONE("milestone", "Milestone"),
    FOLLOW_UP("follow_up", "Follow-up"),
    CAPTURE("capture", "Capture"),
    BRIEFING("briefing", "Briefing");

    companion object {
        fun fromWire(raw: String?): TimelineEventType =
            entries.firstOrNull { it.wire == raw } ?: COMMITMENT
    }
}

enum class SharedItemKind(val wire: String, val label: String) {
    PROMISE("promise", "Promise"),
    WAITING("waiting", "Waiting"),
    TASK("task", "Task");

    companion object {
        fun fromWire(raw: String?): SharedItemKind =
            entries.firstOrNull { it.wire == raw } ?: PROMISE
    }
}

enum class SharedItemStatus(val wire: String, val label: String) {
    OPEN("open", "Open"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromWire(raw: String?): SharedItemStatus =
            entries.firstOrNull { it.wire == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val themeId: String = "midnight",
    val themeMode: String = "system",
    val reducedMotion: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val dailyBriefingTime: String? = "08:00",
    val aiProcessingConsent: Boolean = true,
    val reminderLeadHours: Int = 24,
    val recurringDigestEnabled: Boolean = true,
    val customReminderTime: String? = "09:00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InboxItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val notes: String? = null,
    val category: String = InboxCategory.TASK.wire,
    val status: String = InboxStatus.UNREAD.wire,
    val source: String = InboxSource.QUICK_CAPTURE.wire,
    val attachmentType: String = InboxAttachmentType.NONE.wire,
    val attachmentLabel: String? = null,
    val extractedSummary: String? = null,
    val contentHash: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: InboxCategory get() = InboxCategory.fromWire(category)
    val statusEnum: InboxStatus get() = InboxStatus.fromWire(status)
    val sourceEnum: InboxSource get() = InboxSource.fromWire(source)
    val attachmentTypeEnum: InboxAttachmentType get() = InboxAttachmentType.fromWire(attachmentType)
}

@Keep
@IgnoreExtraProperties
data class PromiseItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val personName: String = "",
    val direction: String = PromiseDirection.MADE_BY_ME.wire,
    val dueDateMillis: Long = 0L,
    val priority: String = PromisePriority.MEDIUM.wire,
    val status: String = PromiseStatus.ACTIVE.wire,
    val context: String? = null,
    val amountText: String? = null,
    val followUpHistory: List<String> = emptyList(),
    val reminderMillis: Long? = null,
    val recurrence: String = RecurrenceRule.NONE.wire,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val directionEnum: PromiseDirection get() = PromiseDirection.fromWire(direction)
    val priorityEnum: PromisePriority get() = PromisePriority.fromWire(priority)
    val statusEnum: PromiseStatus get() = PromiseStatus.fromWire(status)
    val recurrenceEnum: RecurrenceRule get() = RecurrenceRule.fromWire(recurrence)

    fun isTerminal(): Boolean =
        statusEnum == PromiseStatus.COMPLETED || statusEnum == PromiseStatus.CANCELLED

    fun isEffectivelyOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return !isTerminal() &&
            (statusEnum == PromiseStatus.OVERDUE || (dueDateMillis in 1 until nowMillis))
    }
}

@Keep
@IgnoreExtraProperties
data class WaitingItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val ownerName: String = "",
    val expectedDateMillis: Long = 0L,
    val status: String = WaitingStatus.PENDING.wire,
    val category: String = WaitingCategory.OTHER.wire,
    val lastFollowedUpMillis: Long? = null,
    val notes: String? = null,
    val followUpHistory: List<String> = emptyList(),
    val nextAction: String? = null,
    val reminderMillis: Long? = null,
    val recurrence: String = RecurrenceRule.NONE.wire,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: WaitingStatus get() = WaitingStatus.fromWire(status)
    val categoryEnum: WaitingCategory get() = WaitingCategory.fromWire(category)
    val recurrenceEnum: RecurrenceRule get() = RecurrenceRule.fromWire(recurrence)

    fun isEffectivelyOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return statusEnum != WaitingStatus.RECEIVED &&
            (statusEnum == WaitingStatus.OVERDUE || (expectedDateMillis in 1 until nowMillis))
    }
}

@Keep
@IgnoreExtraProperties
data class TimelineEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val summary: String? = null,
    val eventType: String = TimelineEventType.COMMITMENT.wire,
    val timestampMillis: Long = 0L,
    val completed: Boolean = false,
    val relatedPerson: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val eventTypeEnum: TimelineEventType get() = TimelineEventType.fromWire(eventType)
}

@Keep
@IgnoreExtraProperties
data class LifeMemory(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val sourceLabel: String = "Personal Note",
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    val recordedDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyBriefing(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val headline: String = "",
    val summary: String = "",
    val focusItems: List<String> = emptyList(),
    val recommendations: List<String> = emptyList(),
    val generatedByAi: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilySpace(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val ownerEmail: String? = null,
    val memberUids: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    val pendingInviteEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedCommitment(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val title: String = "",
    val assignedToName: String = "",
    val itemKind: String = SharedItemKind.PROMISE.wire,
    val dueDateMillis: Long = 0L,
    val status: String = SharedItemStatus.OPEN.wire,
    val notes: String? = null,
    val createdByUid: String = "",
    val createdByName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val itemKindEnum: SharedItemKind get() = SharedItemKind.fromWire(itemKind)
    val statusEnum: SharedItemStatus get() = SharedItemStatus.fromWire(status)
}

data class WidgetSummarySnapshot(
    val openPromisesCount: Int = 0,
    val overdueCount: Int = 0,
    val waitingCount: Int = 0,
    val unreadInboxCount: Int = 0,
    val nextFocusHeadline: String = "Open LifeLoop to review today's priorities."
)
