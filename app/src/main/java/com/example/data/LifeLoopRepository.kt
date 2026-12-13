package com.example.data

import android.content.Context
import com.example.R
import com.example.ui.theme.LifeLoopThemeId
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LifeLoopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing LifeLoop data.")
    }

    private fun currentEmailLower(): String? {
        return auth.currentUser?.email?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        userId: String,
        collectionName: String,
        orderField: String,
        descending: Boolean = true,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user stream." }
        val path = "users/$uid/$collectionName"
        val direction = if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
        emitAll(
            userDoc(uid).collection(collectionName)
                .orderBy(orderField, direction)
                .snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull(mapper) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user profile stream." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeInbox(userId: String): Flow<List<InboxItem>> =
        observeSubcollection(userId, "inboxItems", "createdAt", descending = true) { doc ->
            doc.toObject(InboxItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observePromises(userId: String): Flow<List<PromiseItem>> =
        observeSubcollection(userId, "promises", "dueDateMillis", descending = false) { doc ->
            doc.toObject(PromiseItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeWaitingItems(userId: String): Flow<List<WaitingItem>> =
        observeSubcollection(userId, "waitingItems", "expectedDateMillis", descending = false) { doc ->
            doc.toObject(WaitingItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeTimelineEvents(userId: String): Flow<List<TimelineEvent>> =
        observeSubcollection(userId, "timelineEvents", "timestampMillis", descending = true) { doc ->
            doc.toObject(TimelineEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeMemories(userId: String): Flow<List<LifeMemory>> =
        observeSubcollection(userId, "memories", "recordedDateMillis", descending = true) { doc ->
            doc.toObject(LifeMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeBriefings(userId: String): Flow<List<DailyBriefing>> =
        observeSubcollection(userId, "briefings", "dateKey", descending = true) { doc ->
            doc.toObject(DailyBriefing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    // --- Profile & Settings ---

    suspend fun ensureUserProfile(
        displayName: String?,
        email: String?,
        defaultTheme: ThemePreferences
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName?.take(100)?.takeIf { it.isNotBlank() },
                    "email" to email?.take(160)?.takeIf { it.isNotBlank() },
                    "themeId" to defaultTheme.themeId.id,
                    "themeMode" to defaultTheme.themeMode.id,
                    "reducedMotion" to defaultTheme.reducedMotion,
                    "notificationsEnabled" to true,
                    "dailyBriefingTime" to "08:00",
                    "aiProcessingConsent" to true,
                    "reminderLeadHours" to 24,
                    "recurringDigestEnabled" to true,
                    "customReminderTime" to "09:00",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val cleanName = displayName?.take(100)?.takeIf { it.isNotBlank() }
                val cleanEmail = email?.take(160)?.takeIf { it.isNotBlank() }
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (cleanName != null && existing.getString("displayName") != cleanName) {
                    updates["displayName"] = cleanName
                }
                if (cleanEmail != null && existing.getString("email") != cleanEmail) {
                    updates["email"] = cleanEmail
                }
                if (updates.size > 1) {
                    ref.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateThemePreferences(
        themeId: LifeLoopThemeId,
        themeMode: ThemeMode,
        reducedMotion: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "themeId" to themeId.id,
                    "themeMode" to themeMode.id,
                    "reducedMotion" to reducedMotion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPreferences(
        notificationsEnabled: Boolean,
        dailyBriefingTime: String,
        reminderLeadHours: Int = 24,
        recurringDigestEnabled: Boolean = true,
        customReminderTime: String = "09:00"
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanTime = dailyBriefingTime.trim().take(10).ifBlank { "08:00" }
            val cleanCustomTime = customReminderTime.trim().take(10).ifBlank { "09:00" }
            val clampedLead = reminderLeadHours.coerceIn(0, 168)
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "notificationsEnabled" to notificationsEnabled,
                    "dailyBriefingTime" to cleanTime,
                    "reminderLeadHours" to clampedLead,
                    "recurringDigestEnabled" to recurringDigestEnabled,
                    "customReminderTime" to cleanCustomTime,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAiProcessingConsent(consent: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "aiProcessingConsent" to consent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Life Inbox ---

    suspend fun addInboxItem(
        title: String,
        notes: String?,
        category: InboxCategory,
        source: InboxSource = InboxSource.QUICK_CAPTURE,
        attachmentType: InboxAttachmentType = InboxAttachmentType.NONE,
        attachmentLabel: String? = null,
        extractedSummary: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inboxItems"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
            val ref = userDoc(uid).collection("inboxItems").document()
            docPath = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "notes" to notes?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
                "category" to category.wire,
                "status" to InboxStatus.UNREAD.wire,
                "source" to source.wire,
                "attachmentType" to attachmentType.wire,
                "attachmentLabel" to attachmentLabel?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
                "extractedSummary" to extractedSummary?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "contentHash" to normalizeContentHash(cleanTitle),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateInboxStatus(
        itemId: String,
        status: InboxStatus,
        category: InboxCategory
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inboxItems/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val ref = userDoc(uid).collection("inboxItems").document(itemId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.wire,
                    "category" to category.wire,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateInboxDetails(
        itemId: String,
        title: String,
        notes: String?,
        category: InboxCategory,
        status: InboxStatus,
        extractedSummary: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inboxItems/$itemId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(itemId.isNotBlank() && cleanTitle.isNotEmpty())
            val ref = userDoc(uid).collection("inboxItems").document(itemId)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category.wire,
                "status" to status.wire,
                "contentHash" to normalizeContentHash(cleanTitle),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNotes = notes?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
            updates["notes"] = cleanNotes ?: FieldValue.delete()
            val cleanSummary = extractedSummary?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }
            updates["extractedSummary"] = cleanSummary ?: FieldValue.delete()
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInboxItem(itemId: String): Result<Unit> =
        deleteSubcollectionDoc("inboxItems", itemId)

    // --- Promise Tracker ---

    suspend fun addPromise(
        title: String,
        personName: String,
        direction: PromiseDirection,
        dueDateMillis: Long,
        priority: PromisePriority,
        contextText: String?,
        amountText: String? = null,
        reminderMillis: Long? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/promises"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanPerson = personName.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Commitment title is required" }
            require(cleanPerson.isNotEmpty()) { "Person name is required" }
            require(dueDateMillis > 0L) { "Due date must be valid" }
            val ref = userDoc(uid).collection("promises").document()
            docPath = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "personName" to cleanPerson,
                "direction" to direction.wire,
                "dueDateMillis" to dueDateMillis,
                "priority" to priority.wire,
                "status" to PromiseStatus.ACTIVE.wire,
                "context" to contextText?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "amountText" to amountText?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
                "followUpHistory" to emptyList<String>(),
                "reminderMillis" to reminderMillis?.takeIf { it > 0L },
                "recurrence" to recurrence.wire,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePromiseStatus(promiseId: String, status: PromiseStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/promises/$promiseId"
        return try {
            val uid = requireUserId()
            require(promiseId.isNotBlank())
            val ref = userDoc(uid).collection("promises").document(promiseId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.wire,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logPromiseFollowUp(promiseId: String, currentHistory: List<String>, note: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/promises/$promiseId"
        return try {
            val uid = requireUserId()
            val cleanNote = note.trim().take(200)
            require(promiseId.isNotBlank() && cleanNote.isNotEmpty())
            val stamp = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
            val entry = "$stamp · $cleanNote".take(240)
            val updatedHistory = (currentHistory + entry).takeLast(20)
            val ref = userDoc(uid).collection("promises").document(promiseId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "followUpHistory" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePromiseDetails(
        promiseId: String,
        title: String,
        personName: String,
        direction: PromiseDirection,
        dueDateMillis: Long,
        priority: PromisePriority,
        status: PromiseStatus,
        contextText: String?,
        amountText: String? = null,
        reminderMillis: Long? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/promises/$promiseId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanPerson = personName.trim().take(80)
            require(promiseId.isNotBlank() && cleanTitle.isNotEmpty() && cleanPerson.isNotEmpty() && dueDateMillis > 0L)
            val ref = userDoc(uid).collection("promises").document(promiseId)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "personName" to cleanPerson,
                "direction" to direction.wire,
                "dueDateMillis" to dueDateMillis,
                "priority" to priority.wire,
                "status" to status.wire,
                "recurrence" to recurrence.wire,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanContext = contextText?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            updates["context"] = cleanContext ?: FieldValue.delete()
            val cleanAmount = amountText?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
            updates["amountText"] = cleanAmount ?: FieldValue.delete()
            updates["reminderMillis"] = reminderMillis?.takeIf { it > 0L } ?: FieldValue.delete()
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePromise(promiseId: String): Result<Unit> =
        deleteSubcollectionDoc("promises", promiseId)

    // --- Waiting For ---

    suspend fun addWaitingItem(
        title: String,
        ownerName: String,
        expectedDateMillis: Long,
        notes: String?,
        category: WaitingCategory = WaitingCategory.OTHER,
        nextAction: String? = null,
        reminderMillis: Long? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/waitingItems"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanOwner = ownerName.trim().take(80)
            require(cleanTitle.isNotEmpty() && cleanOwner.isNotEmpty() && expectedDateMillis > 0L)
            val ref = userDoc(uid).collection("waitingItems").document()
            docPath = ref.path
            val resolvedNextAction = nextAction?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
                ?: category.defaultNextAction
            val payload = mapOf(
                "title" to cleanTitle,
                "ownerName" to cleanOwner,
                "expectedDateMillis" to expectedDateMillis,
                "status" to WaitingStatus.PENDING.wire,
                "category" to category.wire,
                "notes" to notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "followUpHistory" to emptyList<String>(),
                "nextAction" to resolvedNextAction,
                "reminderMillis" to reminderMillis?.takeIf { it > 0L },
                "recurrence" to recurrence.wire,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordWaitingFollowUp(
        waitingId: String,
        currentHistory: List<String> = emptyList(),
        note: String = "Followed up"
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/waitingItems/$waitingId"
        return try {
            val uid = requireUserId()
            require(waitingId.isNotBlank())
            val stamp = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
            val entry = "$stamp · ${note.trim().ifBlank { "Followed up" }}".take(240)
            val updatedHistory = (currentHistory + entry).takeLast(20)
            val ref = userDoc(uid).collection("waitingItems").document(waitingId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to WaitingStatus.FOLLOWED_UP.wire,
                    "lastFollowedUpMillis" to System.currentTimeMillis().coerceAtLeast(1L),
                    "followUpHistory" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateWaitingDetails(
        waitingId: String,
        title: String,
        ownerName: String,
        expectedDateMillis: Long,
        category: WaitingCategory,
        notes: String?,
        nextAction: String?,
        reminderMillis: Long?,
        recurrence: RecurrenceRule
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/waitingItems/$waitingId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanOwner = ownerName.trim().take(80)
            require(waitingId.isNotBlank() && cleanTitle.isNotEmpty() && cleanOwner.isNotEmpty() && expectedDateMillis > 0L)
            val ref = userDoc(uid).collection("waitingItems").document(waitingId)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "ownerName" to cleanOwner,
                "expectedDateMillis" to expectedDateMillis,
                "category" to category.wire,
                "recurrence" to recurrence.wire,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            updates["notes"] = cleanNotes ?: FieldValue.delete()
            val cleanAction = nextAction?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
            updates["nextAction"] = cleanAction ?: FieldValue.delete()
            updates["reminderMillis"] = reminderMillis?.takeIf { it > 0L } ?: FieldValue.delete()
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markWaitingReceived(waitingId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/waitingItems/$waitingId"
        return try {
            val uid = requireUserId()
            require(waitingId.isNotBlank())
            val ref = userDoc(uid).collection("waitingItems").document(waitingId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to WaitingStatus.RECEIVED.wire,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWaitingItem(waitingId: String): Result<Unit> =
        deleteSubcollectionDoc("waitingItems", waitingId)

    // --- Timeline ---

    suspend fun addTimelineEvent(
        title: String,
        summary: String?,
        eventType: TimelineEventType,
        timestampMillis: Long,
        relatedPerson: String?,
        completed: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timelineEvents"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty() && timestampMillis > 0L)
            val ref = userDoc(uid).collection("timelineEvents").document()
            docPath = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "summary" to summary?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "eventType" to eventType.wire,
                "timestampMillis" to timestampMillis,
                "completed" to completed,
                "relatedPerson" to relatedPerson?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTimelineEventCompleted(eventId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timelineEvents/$eventId"
        return try {
            val uid = requireUserId()
            require(eventId.isNotBlank())
            val ref = userDoc(uid).collection("timelineEvents").document(eventId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTimelineEvent(eventId: String): Result<Unit> =
        deleteSubcollectionDoc("timelineEvents", eventId)

    // --- Life Memory ---

    suspend fun addMemory(
        title: String,
        content: String,
        sourceLabel: String,
        tags: List<String>,
        pinned: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanContent = content.trim().take(4000)
            val cleanSource = sourceLabel.trim().take(100).ifEmpty { "Personal Note" }
            val cleanTags = tags.mapNotNull { it.trim().take(40).takeIf { t -> t.isNotEmpty() } }.distinct().take(10)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty())
            val ref = userDoc(uid).collection("memories").document()
            docPath = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "content" to cleanContent,
                "sourceLabel" to cleanSource,
                "tags" to cleanTags,
                "pinned" to pinned,
                "recordedDateMillis" to System.currentTimeMillis().coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMemoryPinned(memoryId: String, pinned: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank())
            val ref = userDoc(uid).collection("memories").document(memoryId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> =
        deleteSubcollectionDoc("memories", memoryId)

    // --- Daily Briefing ---

    suspend fun saveDailyBriefing(
        dateKey: String,
        headline: String,
        summary: String,
        focusItems: List<String>,
        recommendations: List<String>,
        generatedByAi: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/briefings/$dateKey"
        return try {
            val uid = requireUserId()
            val cleanDateKey = dateKey.trim().take(20)
            require(cleanDateKey.length >= 8)
            val ref = userDoc(uid).collection("briefings").document(cleanDateKey)
            docPath = ref.path
            val existing = ref.get().await()
            val cleanFocus = focusItems.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(8)
            val cleanRecs = recommendations.map { it.trim().take(240) }.filter { it.isNotEmpty() }.take(8)
            val cleanHeadline = headline.trim().take(200).ifEmpty { "Today's Overview" }
            val cleanSummary = summary.trim().take(2000).ifEmpty { "Review your active commitments." }

            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "headline" to cleanHeadline,
                        "summary" to cleanSummary,
                        "focusItems" to cleanFocus,
                        "recommendations" to cleanRecs,
                        "generatedByAi" to generatedByAi,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "dateKey" to cleanDateKey,
                        "headline" to cleanHeadline,
                        "summary" to cleanSummary,
                        "focusItems" to cleanFocus,
                        "recommendations" to cleanRecs,
                        "generatedByAi" to generatedByAi,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Optional Permission-Based Family Sharing ---

    fun observeMyFamilySpaces(userId: String): Flow<List<FamilySpace>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user family stream." }
        emitAll(
            db.collection("familySpaces")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(FamilySpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "familySpaces")
                    }
                    throw error
                }
        )
    }

    fun observePendingFamilyInvites(email: String?): Flow<List<FamilySpace>> = flow {
        val cleanEmail = email?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
        if (cleanEmail == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        emitAll(
            db.collection("familySpaces")
                .whereArrayContains("pendingInviteEmails", cleanEmail)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(FamilySpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "familySpaces")
                    }
                    throw error
                }
        )
    }

    fun observeSharedCommitments(spaceId: String): Flow<List<SharedCommitment>> = flow {
        val uid = requireUserId()
        val path = "familySpaces/$spaceId/sharedItems"
        emitAll(
            db.collection("familySpaces").document(spaceId)
                .collection("sharedItems")
                .orderBy("dueDateMillis", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(SharedCommitment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createFamilySpace(name: String, inviteEmail: String?): Result<String> {
        var docPath = "familySpaces"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Space name is required" }
            val myEmail = currentEmailLower()
            val invites = listOfNotNull(
                inviteEmail?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() && it != myEmail && "@" in it }
            )
            val ref = db.collection("familySpaces").document()
            docPath = ref.path
            val payload = mapOf(
                "name" to cleanName,
                "ownerUid" to uid,
                "ownerEmail" to myEmail,
                "memberUids" to listOf(uid),
                "memberEmails" to listOfNotNull(myEmail),
                "pendingInviteEmails" to invites,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun inviteFamilyMember(space: FamilySpace, inviteEmail: String): Result<Unit> {
        val docPath = "familySpaces/${space.id}"
        return try {
            val uid = requireUserId()
            require(space.ownerUid == uid) { "Only the space owner can invite members." }
            val cleanEmail = inviteEmail.trim().lowercase(Locale.US).take(160)
            require(cleanEmail.isNotEmpty() && "@" in cleanEmail) { "Enter a valid email address." }
            require(cleanEmail !in space.memberEmails) { "This email is already a member." }
            val updatedInvites = (space.pendingInviteEmails + cleanEmail).distinct().take(12)
            db.collection("familySpaces").document(space.id)
                .update(
                    mapOf(
                        "pendingInviteEmails" to updatedInvites,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptFamilyInvite(space: FamilySpace): Result<Unit> {
        val docPath = "familySpaces/${space.id}"
        return try {
            val uid = requireUserId()
            val myEmail = currentEmailLower() ?: error("Signed-in email is required to accept invite.")
            val nextMemberUids = (space.memberUids + uid).distinct().take(12)
            val nextMemberEmails = (space.memberEmails + myEmail).distinct().take(12)
            val nextPending = space.pendingInviteEmails.filterNot { it.equals(myEmail, ignoreCase = true) }
            db.collection("familySpaces").document(space.id)
                .update(
                    mapOf(
                        "memberUids" to nextMemberUids,
                        "memberEmails" to nextMemberEmails,
                        "pendingInviteEmails" to nextPending,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun declineFamilyInvite(space: FamilySpace): Result<Unit> {
        val docPath = "familySpaces/${space.id}"
        return try {
            requireUserId()
            val myEmail = currentEmailLower() ?: error("Signed-in email is required to decline invite.")
            val nextPending = space.pendingInviteEmails.filterNot { it.equals(myEmail, ignoreCase = true) }
            db.collection("familySpaces").document(space.id)
                .update(
                    mapOf(
                        "pendingInviteEmails" to nextPending,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeFamilyMember(space: FamilySpace, memberUid: String, memberEmail: String?): Result<Unit> {
        val docPath = "familySpaces/${space.id}"
        return try {
            val uid = requireUserId()
            require(space.ownerUid == uid && memberUid != uid) { "Cannot revoke space owner." }
            val nextUids = space.memberUids.filterNot { it == memberUid }
            val nextEmails = if (!memberEmail.isNullOrBlank()) {
                space.memberEmails.filterNot { it.equals(memberEmail, ignoreCase = true) }
            } else space.memberEmails
            db.collection("familySpaces").document(space.id)
                .update(
                    mapOf(
                        "memberUids" to nextUids,
                        "memberEmails" to nextEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveFamilySpace(space: FamilySpace): Result<Unit> {
        val docPath = "familySpaces/${space.id}"
        return try {
            val uid = requireUserId()
            require(space.ownerUid != uid) { "Owner must delete or transfer the space instead of leaving." }
            val myEmail = currentEmailLower()
            val nextUids = space.memberUids.filterNot { it == uid }
            val nextEmails = if (myEmail != null) {
                space.memberEmails.filterNot { it.equals(myEmail, ignoreCase = true) }
            } else space.memberEmails
            db.collection("familySpaces").document(space.id)
                .update(
                    mapOf(
                        "memberUids" to nextUids,
                        "memberEmails" to nextEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFamilySpace(space: FamilySpace): Result<Unit> {
        var docPath = "familySpaces/${space.id}"
        return try {
            val uid = requireUserId()
            require(space.ownerUid == uid)
            val spaceRef = db.collection("familySpaces").document(space.id)
            val items = spaceRef.collection("sharedItems").get().await()
            for (doc in items.documents) {
                docPath = doc.reference.path
                doc.reference.delete().await()
            }
            docPath = spaceRef.path
            spaceRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSharedCommitment(
        spaceId: String,
        title: String,
        assignedToName: String,
        itemKind: SharedItemKind,
        dueDateMillis: Long,
        notes: String?,
        createdByName: String?
    ): Result<Unit> {
        var docPath = "familySpaces/$spaceId/sharedItems"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanAssignee = assignedToName.trim().take(80)
            require(cleanTitle.isNotEmpty() && cleanAssignee.isNotEmpty() && dueDateMillis > 0L)
            val ref = db.collection("familySpaces").document(spaceId).collection("sharedItems").document()
            docPath = ref.path
            val payload = mapOf(
                "spaceId" to spaceId,
                "title" to cleanTitle,
                "assignedToName" to cleanAssignee,
                "itemKind" to itemKind.wire,
                "dueDateMillis" to dueDateMillis,
                "status" to SharedItemStatus.OPEN.wire,
                "notes" to notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdByUid" to uid,
                "createdByName" to createdByName?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSharedCommitmentStatus(
        spaceId: String,
        itemId: String,
        completed: Boolean
    ): Result<Unit> {
        val docPath = "familySpaces/$spaceId/sharedItems/$itemId"
        return try {
            requireUserId()
            db.collection("familySpaces").document(spaceId)
                .collection("sharedItems").document(itemId)
                .update(
                    mapOf(
                        "status" to if (completed) SharedItemStatus.COMPLETED.wire else SharedItemStatus.OPEN.wire,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedCommitment(spaceId: String, itemId: String): Result<Unit> {
        val docPath = "familySpaces/$spaceId/sharedItems/$itemId"
        return try {
            requireUserId()
            db.collection("familySpaces").document(spaceId)
                .collection("sharedItems").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Archive, Export & Account Deletion ---

    suspend fun clearProcessedArchive(): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inboxItems"
        return try {
            val uid = requireUserId()
            val inboxSnap = userDoc(uid).collection("inboxItems")
                .whereEqualTo("status", InboxStatus.ARCHIVED.wire)
                .get()
                .await()
            var deleted = 0
            for (doc in inboxSnap.documents) {
                docPath = doc.reference.path
                doc.reference.delete().await()
                deleted++
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun exportUserDataJson(): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val root = JSONObject()
            root.put("exportedAtIso", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
            root.put("userId", uid)

            val profileSnap = userDoc(uid).get().await()
            if (profileSnap.exists()) {
                root.put("profile", JSONObject(sanitizeForJson(profileSnap.data.orEmpty())))
            }

            val collections = listOf("inboxItems", "promises", "waitingItems", "timelineEvents", "memories", "briefings")
            for (col in collections) {
                docPath = "users/$uid/$col"
                val snap = userDoc(uid).collection(col).get().await()
                val arr = JSONArray()
                snap.documents.forEach { doc ->
                    val obj = JSONObject(sanitizeForJson(doc.data.orEmpty()))
                    obj.put("id", doc.id)
                    arr.put(obj)
                }
                root.put(col, arr)
            }

            docPath = "familySpaces"
            val spacesSnap = db.collection("familySpaces").whereArrayContains("memberUids", uid).get().await()
            val spacesArr = JSONArray()
            spacesSnap.documents.forEach { doc ->
                val obj = JSONObject(sanitizeForJson(doc.data.orEmpty()))
                obj.put("id", doc.id)
                spacesArr.put(obj)
            }
            root.put("familySpaces", spacesArr)

            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserAccountData(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val myEmail = currentEmailLower()
            val collections = listOf("inboxItems", "promises", "waitingItems", "timelineEvents", "memories", "briefings")
            for (col in collections) {
                docPath = "users/$uid/$col"
                val snap = userDoc(uid).collection(col).get().await()
                for (doc in snap.documents) {
                    docPath = doc.reference.path
                    doc.reference.delete().await()
                }
            }

            // Clean up Family Spaces
            docPath = "familySpaces"
            val spacesSnap = db.collection("familySpaces").whereArrayContains("memberUids", uid).get().await()
            for (spaceDoc in spacesSnap.documents) {
                val space = spaceDoc.toObject(FamilySpace::class.java) ?: continue
                if (space.ownerUid == uid) {
                    deleteFamilySpace(space.copy(id = spaceDoc.id))
                } else {
                    val nextUids = space.memberUids.filterNot { it == uid }
                    val nextEmails = if (myEmail != null) {
                        space.memberEmails.filterNot { it.equals(myEmail, ignoreCase = true) }
                    } else space.memberEmails
                    spaceDoc.reference.update(
                        mapOf(
                            "memberUids" to nextUids,
                            "memberEmails" to nextEmails,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            docPath = userDoc(uid).path
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubcollectionDoc(collectionName: String, docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val ref = userDoc(uid).collection(collectionName).document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeForJson(map: Map<String, Any>): Map<String, Any?> {
        return map.mapValues { (_, value) ->
            when (value) {
                is com.google.firebase.Timestamp -> SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(value.toDate())
                is List<*> -> JSONArray(value.map { it?.toString() })
                else -> value
            }
        }
    }

    companion object {
        fun normalizeContentHash(text: String): String {
            return text.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9\\u0900-\\u097F]+"), "_")
                .trim('_')
                .take(120)
        }

        fun findPotentialDuplicateInbox(title: String, existing: List<InboxItem>): InboxItem? {
            val hash = normalizeContentHash(title)
            if (hash.length < 4) return null
            return existing.firstOrNull { item ->
                item.statusEnum != InboxStatus.ARCHIVED &&
                    (item.contentHash == hash || normalizeContentHash(item.title) == hash)
            }
        }
    }
}
