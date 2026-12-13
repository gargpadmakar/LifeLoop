package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ContextualSuggestion
import com.example.ai.ExtractedCaptureDraft
import com.example.ai.ExtractedTargetType
import com.example.ai.FollowUpDraftSet
import com.example.ai.LifeLoopAiService
import com.example.ai.MemoryAnswerResult
import com.example.capture.MediaCaptureHelper
import com.example.data.DailyBriefing
import com.example.data.FamilySpace
import com.example.data.InboxAttachmentType
import com.example.data.InboxCategory
import com.example.data.InboxItem
import com.example.data.InboxSource
import com.example.data.InboxStatus
import com.example.data.LifeLoopRepository
import com.example.data.LifeMemory
import com.example.data.PromiseDirection
import com.example.data.PromiseItem
import com.example.data.PromisePriority
import com.example.data.PromiseStatus
import com.example.data.RecurrenceRule
import com.example.data.SharedCommitment
import com.example.data.SharedItemKind
import com.example.data.ThemePreferences
import com.example.data.ThemePreferencesStore
import com.example.data.TimelineEvent
import com.example.data.TimelineEventType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WaitingCategory
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
import com.example.data.WidgetStateStore
import com.example.data.WidgetSummarySnapshot
import com.example.notifications.ReminderScheduler
import com.example.ui.components.ExtractionUiState
import com.example.ui.components.IncomingShareData
import com.example.ui.components.LifeLoopToastMessage
import com.example.ui.navigation.ROUTE_APPEARANCE
import com.example.ui.navigation.ROUTE_BRIEFING
import com.example.ui.navigation.ROUTE_FAMILY
import com.example.ui.navigation.ROUTE_FOLLOWUP
import com.example.ui.navigation.ROUTE_HOME
import com.example.ui.navigation.ROUTE_INBOX
import com.example.ui.navigation.ROUTE_MEMORY
import com.example.ui.navigation.ROUTE_PROMISES
import com.example.ui.navigation.ROUTE_SETTINGS
import com.example.ui.navigation.ROUTE_TIMELINE
import com.example.ui.navigation.ROUTE_USER_MANUAL
import com.example.ui.navigation.ROUTE_WAITING
import com.example.ui.theme.LifeLoopThemeId
import com.example.ui.theme.ThemeMode
import com.example.widget.LifeLoopSummaryWidgetProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "LifeLoopViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class LifeLoopViewModel(
    private val repository: LifeLoopRepository,
    private val aiService: LifeLoopAiService,
    private val themeStore: ThemePreferencesStore,
    val currentUserId: String,
    val userDisplayName: String?,
    val userEmail: String?,
    private val appContext: Context? = null
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("profile")

    val inboxState: StateFlow<UiState<List<InboxItem>>> =
        repository.observeInbox(currentUserId).toUiState("inbox")

    val promisesState: StateFlow<UiState<List<PromiseItem>>> =
        repository.observePromises(currentUserId).toUiState("promises")

    val waitingState: StateFlow<UiState<List<WaitingItem>>> =
        repository.observeWaitingItems(currentUserId).toUiState("waiting items")

    val timelineState: StateFlow<UiState<List<TimelineEvent>>> =
        repository.observeTimelineEvents(currentUserId).toUiState("timeline")

    val memoriesState: StateFlow<UiState<List<LifeMemory>>> =
        repository.observeMemories(currentUserId).toUiState("memories")

    val briefingsState: StateFlow<UiState<List<DailyBriefing>>> =
        repository.observeBriefings(currentUserId).toUiState("daily briefings")

    val familySpacesState: StateFlow<UiState<List<FamilySpace>>> =
        repository.observeMyFamilySpaces(currentUserId).toUiState("family spaces")

    val pendingInvitesState: StateFlow<UiState<List<FamilySpace>>> =
        repository.observePendingFamilyInvites(userEmail).toUiState("family invitations")

    private val _selectedFamilySpaceId = MutableStateFlow<String?>(null)
    val selectedFamilySpaceId: StateFlow<String?> = _selectedFamilySpaceId.asStateFlow()

    val sharedCommitmentsState: StateFlow<UiState<List<SharedCommitment>>> =
        selectedFamilySpaceId.flatMapLatest { spaceId ->
            if (spaceId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeSharedCommitments(spaceId)
                .map<List<SharedCommitment>, UiState<List<SharedCommitment>>> { UiState.Success(it) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(UiState.Error(e.localizedMessage ?: "Failed to load shared commitments"))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    val aiConsentEnabled: StateFlow<Boolean> = userProfileState.map { state ->
        (state as? UiState.Success)?.data?.aiProcessingConsent ?: true
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = true
    )

    private val _aiBriefingGenerating = MutableStateFlow(false)
    val aiBriefingGenerating: StateFlow<Boolean> = _aiBriefingGenerating.asStateFlow()

    private val _aiBriefingError = MutableStateFlow<String?>(null)
    val aiBriefingError: StateFlow<String?> = _aiBriefingError.asStateFlow()

    private val _aiSuggestionsState = MutableStateFlow<UiState<List<ContextualSuggestion>>>(UiState.Success(emptyList()))
    val aiSuggestionsState: StateFlow<UiState<List<ContextualSuggestion>>> = _aiSuggestionsState.asStateFlow()

    private val _hasRequestedSuggestions = MutableStateFlow(false)
    val hasRequestedSuggestions: StateFlow<Boolean> = _hasRequestedSuggestions.asStateFlow()

    private val _extractionUiState = MutableStateFlow<ExtractionUiState>(ExtractionUiState.Idle)
    val extractionUiState: StateFlow<ExtractionUiState> = _extractionUiState.asStateFlow()

    private val _showSmartCaptureModal = MutableStateFlow(false)
    val showSmartCaptureModal: StateFlow<Boolean> = _showSmartCaptureModal.asStateFlow()

    private val _incomingShareData = MutableStateFlow<IncomingShareData?>(null)
    val incomingShareData: StateFlow<IncomingShareData?> = _incomingShareData.asStateFlow()

    private val _pendingNavigationRoute = MutableStateFlow<String?>(null)
    val pendingNavigationRoute: StateFlow<String?> = _pendingNavigationRoute.asStateFlow()

    private val _followUpTargetId = MutableStateFlow<String?>(null)
    val followUpTargetId: StateFlow<String?> = _followUpTargetId.asStateFlow()

    private val _followUpDraftsState = MutableStateFlow<UiState<FollowUpDraftSet>?>(null)
    val followUpDraftsState: StateFlow<UiState<FollowUpDraftSet>?> = _followUpDraftsState.asStateFlow()

    private val _memoryAnswerState = MutableStateFlow<UiState<MemoryAnswerResult>?>(null)
    val memoryAnswerState: StateFlow<UiState<MemoryAnswerResult>?> = _memoryAnswerState.asStateFlow()

    private val _toast = MutableStateFlow<LifeLoopToastMessage?>(null)
    val toast: StateFlow<LifeLoopToastMessage?> = _toast.asStateFlow()

    private val _activeTheme = MutableStateFlow(themeStore.getCachedThemeSync())
    val activeTheme: StateFlow<ThemePreferences> = _activeTheme.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = themeStore.preferencesFlow.first()
            themeStore.cacheSync(cached)
            _activeTheme.value = cached
            repository.ensureUserProfile(userDisplayName, userEmail, cached)
        }
        viewModelScope.launch {
            repository.observeUserProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                }
                .collect { profile ->
                    if (profile != null) {
                        val synced = ThemePreferences(
                            themeId = LifeLoopThemeId.fromId(profile.themeId),
                            themeMode = ThemeMode.fromId(profile.themeMode),
                            reducedMotion = profile.reducedMotion
                        )
                        _activeTheme.value = synced
                        themeStore.saveTheme(synced.themeId, synced.themeMode, synced.reducedMotion)
                    }
                }
        }
        viewModelScope.launch {
            familySpacesState.collect { state ->
                if (state is UiState.Success) {
                    val current = _selectedFamilySpaceId.value
                    if (current == null || state.data.none { it.id == current }) {
                        _selectedFamilySpaceId.value = state.data.firstOrNull()?.id
                    }
                }
            }
        }
        if (appContext != null) {
            viewModelScope.launch {
                combine(
                    userProfileState,
                    promisesState,
                    waitingState,
                    inboxState
                ) { profileRes, promisesRes, waitingRes, inboxRes ->
                    if (promisesRes is UiState.Success && waitingRes is UiState.Success && inboxRes is UiState.Success) {
                        val profile = (profileRes as? UiState.Success)?.data
                        QuadWorkspaceData(profile, promisesRes.data, waitingRes.data, inboxRes.data)
                    } else null
                }.collect { data ->
                    if (data != null) {
                        syncWidgetAndReminders(data.profile, data.promises, data.waiting, data.inbox)
                    }
                }
            }
        }
    }

    private data class QuadWorkspaceData(
        val profile: UserProfile?,
        val promises: List<PromiseItem>,
        val waiting: List<WaitingItem>,
        val inbox: List<InboxItem>
    )

    private fun syncWidgetAndReminders(
        profile: UserProfile?,
        promises: List<PromiseItem>,
        waiting: List<WaitingItem>,
        inbox: List<InboxItem>
    ) {
        val ctx = appContext ?: return
        val now = System.currentTimeMillis()
        val openPromises = promises.filter { !it.isTerminal() }
        val activeWaiting = waiting.filter { it.statusEnum != WaitingStatus.RECEIVED }
        val overdueCount = openPromises.count { it.isEffectivelyOverdue(now) } +
            activeWaiting.count { it.isEffectivelyOverdue(now) }
        val unreadInboxCount = inbox.count { it.statusEnum == InboxStatus.UNREAD }

        val headline = openPromises
            .sortedBy { it.dueDateMillis }
            .firstOrNull()?.let { "${it.title} · ${it.personName}" }
            ?: activeWaiting.firstOrNull()?.let { "Waiting: ${it.title} (${it.ownerName})" }
            ?: "All clear — tap + to capture a commitment"

        WidgetStateStore(ctx).saveSummary(
            WidgetSummarySnapshot(
                openPromisesCount = openPromises.size,
                overdueCount = overdueCount,
                waitingCount = activeWaiting.size,
                unreadInboxCount = unreadInboxCount,
                nextFocusHeadline = headline
            )
        )
        LifeLoopSummaryWidgetProvider.refreshAllWidgets(ctx)
        ReminderScheduler.syncWorkspaceReminders(ctx, profile, promises, waiting)
    }

    fun showToast(text: String, isError: Boolean = false) {
        val message = LifeLoopToastMessage(text = text, isError = isError)
        _toast.value = message
        viewModelScope.launch {
            delay(3200L)
            if (_toast.value?.id == message.id) {
                _toast.value = null
            }
        }
    }

    fun dismissToast() {
        _toast.value = null
    }

    // --- Deep Links, Share Sheet & Smart Capture ---

    fun triggerQuickCapture(shareData: IncomingShareData? = null) {
        _incomingShareData.value = shareData
        _extractionUiState.value = ExtractionUiState.Idle
        _showSmartCaptureModal.value = true
    }

    fun dismissSmartCapture() {
        _showSmartCaptureModal.value = false
        _incomingShareData.value = null
    }

    fun dismissExtraction() {
        _extractionUiState.value = ExtractionUiState.Idle
    }

    fun consumePendingRoute() {
        _pendingNavigationRoute.value = null
    }

    fun openFollowUpForItem(targetKey: String) {
        _followUpTargetId.value = targetKey
        _pendingNavigationRoute.value = ROUTE_FOLLOWUP
    }

    fun consumeFollowUpTarget() {
        _followUpTargetId.value = null
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                val share = when {
                    type.startsWith("image/") && streamUri != null ->
                        IncomingShareData(text = text, imageUri = streamUri, label = "Shared screenshot")
                    type == "application/pdf" && streamUri != null ->
                        IncomingShareData(text = text, pdfUri = streamUri, label = "Shared PDF")
                    !text.isNullOrBlank() ->
                        IncomingShareData(text = text)
                    else -> null
                }
                if (share != null) {
                    triggerQuickCapture(share)
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                if (uri.scheme == "lifeloop") {
                    val host = uri.host?.lowercase(Locale.US)
                    when (host) {
                        "capture" -> triggerQuickCapture()
                        "promises" -> _pendingNavigationRoute.value = ROUTE_PROMISES
                        "waiting" -> _pendingNavigationRoute.value = ROUTE_WAITING
                        "briefing" -> _pendingNavigationRoute.value = ROUTE_BRIEFING
                        "followup" -> _pendingNavigationRoute.value = ROUTE_FOLLOWUP
                        "family" -> _pendingNavigationRoute.value = ROUTE_FAMILY
                        "inbox" -> _pendingNavigationRoute.value = ROUTE_INBOX
                        "timeline" -> _pendingNavigationRoute.value = ROUTE_TIMELINE
                        "memory" -> _pendingNavigationRoute.value = ROUTE_MEMORY
                        "settings" -> _pendingNavigationRoute.value = ROUTE_SETTINGS
                        "appearance" -> _pendingNavigationRoute.value = ROUTE_APPEARANCE
                        "manual", "user_manual" -> _pendingNavigationRoute.value = ROUTE_USER_MANUAL
                        "home" -> _pendingNavigationRoute.value = ROUTE_HOME
                    }
                }
            }
        }
    }

    fun analyzeCaptureWithAi(
        rawText: String,
        imageUri: Uri?,
        pdfUri: Uri?,
        audioBytes: ByteArray?,
        attachmentType: InboxAttachmentType,
        attachmentLabel: String?
    ) {
        if (!aiConsentEnabled.value) {
            showToast("AI processing is disabled in Privacy settings.", isError = true)
            return
        }
        viewModelScope.launch {
            _extractionUiState.value = ExtractionUiState.Extracting(attachmentLabel ?: "your note")
            try {
                var bitmap: android.graphics.Bitmap? = null
                var pdfBytes: ByteArray? = null
                var resolvedLabel = attachmentLabel

                if (imageUri != null && appContext != null) {
                    val imgRes = MediaCaptureHelper.loadScaledBitmap(appContext, imageUri)
                    imgRes.onSuccess { (bmp, name) ->
                        bitmap = bmp
                        resolvedLabel = resolvedLabel ?: name
                    }.onFailure { throw it }
                }
                if (pdfUri != null && appContext != null) {
                    val pdfRes = MediaCaptureHelper.readPdfBytes(appContext, pdfUri)
                    pdfRes.onSuccess { (bytes, name) ->
                        pdfBytes = bytes
                        resolvedLabel = resolvedLabel ?: name
                    }.onFailure { throw it }
                }

                val draft = aiService.extractCaptureFromInput(
                    rawText = rawText,
                    imageBitmap = bitmap,
                    pdfBytes = pdfBytes,
                    audioBytes = audioBytes,
                    attachmentLabel = resolvedLabel
                )
                val currentInbox = (inboxState.value as? UiState.Success)?.data.orEmpty()
                val duplicate = LifeLoopRepository.findPotentialDuplicateInbox(draft.title, currentInbox)

                _showSmartCaptureModal.value = false
                _incomingShareData.value = null
                _extractionUiState.value = ExtractionUiState.Ready(
                    draft = draft,
                    attachmentType = attachmentType,
                    attachmentLabel = resolvedLabel,
                    duplicateMatch = duplicate
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart capture AI analysis failed", e)
                _extractionUiState.value = ExtractionUiState.Error(
                    e.localizedMessage ?: "Could not analyze input. Try saving directly to Inbox."
                )
            }
        }
    }

    fun confirmAndSaveExtractedDraft(
        draft: ExtractedCaptureDraft,
        attachmentType: InboxAttachmentType,
        attachmentLabel: String?
    ) {
        viewModelScope.launch {
            val result: Result<Any> = when (draft.targetType) {
                ExtractedTargetType.PROMISE -> {
                    val person = draft.personName.ifBlank { "General" }
                    repository.addPromise(
                        title = draft.title,
                        personName = person,
                        direction = draft.direction,
                        dueDateMillis = draft.expectedDateMillis,
                        priority = draft.priority,
                        contextText = draft.notes ?: draft.transcriptOrSummary,
                        amountText = draft.amountText
                    )
                }
                ExtractedTargetType.WAITING -> {
                    val owner = draft.personName.ifBlank { "External Contact" }
                    repository.addWaitingItem(
                        title = draft.title,
                        ownerName = owner,
                        expectedDateMillis = draft.expectedDateMillis,
                        notes = draft.notes ?: draft.transcriptOrSummary,
                        category = draft.waitingCategory,
                        nextAction = draft.suggestedAction
                    )
                }
                ExtractedTargetType.MEMORY -> {
                    repository.addMemory(
                        title = draft.title,
                        content = draft.notes ?: draft.transcriptOrSummary ?: draft.title,
                        sourceLabel = attachmentLabel ?: "Smart Capture",
                        tags = listOfNotNull(
                            draft.personName.takeIf { it.isNotBlank() }?.lowercase(Locale.US),
                            "captured"
                        ),
                        pinned = false
                    )
                }
                ExtractedTargetType.TIMELINE -> {
                    repository.addTimelineEvent(
                        title = draft.title,
                        summary = draft.notes ?: draft.transcriptOrSummary,
                        eventType = TimelineEventType.MILESTONE,
                        timestampMillis = draft.expectedDateMillis,
                        relatedPerson = draft.personName.takeIf { it.isNotBlank() }
                    )
                }
                ExtractedTargetType.INBOX -> {
                    repository.addInboxItem(
                        title = draft.title,
                        notes = draft.notes,
                        category = draft.inboxCategory,
                        source = if (attachmentType == InboxAttachmentType.VOICE) InboxSource.VOICE else InboxSource.QUICK_CAPTURE,
                        attachmentType = attachmentType,
                        attachmentLabel = attachmentLabel,
                        extractedSummary = draft.transcriptOrSummary
                    )
                }
            }

            result.onSuccess {
                _extractionUiState.value = ExtractionUiState.Idle
                showToast("Saved to ${draft.targetType.label}")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Failed to save extracted item", isError = true)
            }
        }
    }

    // --- Theme & Settings ---

    fun updateAppearance(
        themeId: LifeLoopThemeId = _activeTheme.value.themeId,
        themeMode: ThemeMode = _activeTheme.value.themeMode,
        reducedMotion: Boolean = _activeTheme.value.reducedMotion
    ) {
        val next = ThemePreferences(themeId, themeMode, reducedMotion)
        _activeTheme.value = next
        viewModelScope.launch {
            themeStore.saveTheme(themeId, themeMode, reducedMotion)
            repository.updateThemePreferences(themeId, themeMode, reducedMotion)
                .onFailure { e ->
                    showToast(e.localizedMessage ?: "Failed to sync appearance setting", isError = true)
                }
        }
    }

    fun updateNotificationSettings(
        enabled: Boolean,
        briefingTime: String,
        reminderLeadHours: Int = 24,
        recurringDigestEnabled: Boolean = true,
        customReminderTime: String = "09:00"
    ) {
        viewModelScope.launch {
            repository.updateNotificationPreferences(
                notificationsEnabled = enabled,
                dailyBriefingTime = briefingTime,
                reminderLeadHours = reminderLeadHours,
                recurringDigestEnabled = recurringDigestEnabled,
                customReminderTime = customReminderTime
            )
                .onSuccess { showToast("Notification preferences saved") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update settings", isError = true) }
        }
    }

    fun toggleAiConsent(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAiProcessingConsent(enabled)
                .onSuccess {
                    showToast(if (enabled) "AI processing enabled" else "AI processing paused")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update AI consent", isError = true) }
        }
    }

    // --- Life Inbox ---

    fun addInboxItem(
        title: String,
        notes: String?,
        category: InboxCategory,
        source: InboxSource = InboxSource.QUICK_CAPTURE,
        attachmentType: InboxAttachmentType = InboxAttachmentType.NONE,
        attachmentLabel: String? = null,
        extractedSummary: String? = null
    ) {
        viewModelScope.launch {
            val current = (inboxState.value as? UiState.Success)?.data.orEmpty()
            val duplicate = LifeLoopRepository.findPotentialDuplicateInbox(title, current)
            repository.addInboxItem(title, notes, category, source, attachmentType, attachmentLabel, extractedSummary)
                .onSuccess {
                    _showSmartCaptureModal.value = false
                    _incomingShareData.value = null
                    showToast(
                        if (duplicate != null) "Captured (similar item already in Inbox)"
                        else "Captured to Life Inbox"
                    )
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save inbox item", isError = true) }
        }
    }

    fun updateInboxStatus(itemId: String, status: InboxStatus, category: InboxCategory) {
        viewModelScope.launch {
            repository.updateInboxStatus(itemId, status, category)
                .onSuccess {
                    val label = when (status) {
                        InboxStatus.PROCESSED -> "Marked as processed"
                        InboxStatus.ARCHIVED -> "Archived inbox item"
                        InboxStatus.UNREAD -> "Marked as unread"
                    }
                    showToast(label)
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update item", isError = true) }
        }
    }

    fun updateInboxDetails(
        itemId: String,
        title: String,
        notes: String?,
        category: InboxCategory,
        status: InboxStatus,
        extractedSummary: String? = null
    ) {
        viewModelScope.launch {
            repository.updateInboxDetails(itemId, title, notes, category, status, extractedSummary)
                .onSuccess { showToast("Inbox item updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update item", isError = true) }
        }
    }

    fun promoteInboxToPromise(item: InboxItem, personName: String, dueDateMillis: Long) {
        viewModelScope.launch {
            val addResult = repository.addPromise(
                title = item.title,
                personName = personName,
                direction = PromiseDirection.MADE_BY_ME,
                dueDateMillis = dueDateMillis,
                priority = PromisePriority.MEDIUM,
                contextText = item.notes ?: item.extractedSummary
            )
            addResult.onSuccess {
                repository.updateInboxStatus(item.id, InboxStatus.PROCESSED, InboxCategory.PROMISE)
                showToast("Converted to promise")
            }.onFailure {
                showToast(it.localizedMessage ?: "Could not convert to promise", isError = true)
            }
        }
    }

    fun promoteInboxToWaiting(
        item: InboxItem,
        ownerName: String,
        expectedDateMillis: Long,
        category: WaitingCategory = WaitingCategory.OTHER
    ) {
        viewModelScope.launch {
            val addResult = repository.addWaitingItem(
                title = item.title,
                ownerName = ownerName,
                expectedDateMillis = expectedDateMillis,
                notes = item.notes ?: item.extractedSummary,
                category = category
            )
            addResult.onSuccess {
                repository.updateInboxStatus(item.id, InboxStatus.PROCESSED, InboxCategory.WAITING)
                showToast("Moved to Waiting For")
            }.onFailure {
                showToast(it.localizedMessage ?: "Could not move to Waiting For", isError = true)
            }
        }
    }

    fun promoteInboxToMemory(item: InboxItem) {
        viewModelScope.launch {
            val content = item.notes?.takeIf { it.isNotBlank() } ?: item.extractedSummary ?: item.title
            val addResult = repository.addMemory(
                title = item.title,
                content = content,
                sourceLabel = item.sourceEnum.label,
                tags = listOf("inbox"),
                pinned = false
            )
            addResult.onSuccess {
                repository.updateInboxStatus(item.id, InboxStatus.PROCESSED, InboxCategory.MEMORY)
                showToast("Saved to Life Memory")
            }.onFailure {
                showToast(it.localizedMessage ?: "Could not save memory", isError = true)
            }
        }
    }

    fun deleteInboxItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteInboxItem(itemId)
                .onSuccess { showToast("Inbox item deleted") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete item", isError = true) }
        }
    }

    // --- Promise Tracker ---

    fun addPromise(
        title: String,
        personName: String,
        direction: PromiseDirection,
        dueDateMillis: Long,
        priority: PromisePriority,
        contextText: String?,
        amountText: String? = null,
        reminderMillis: Long? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE
    ) {
        viewModelScope.launch {
            repository.addPromise(title, personName, direction, dueDateMillis, priority, contextText, amountText, reminderMillis, recurrence)
                .onSuccess {
                    repository.addTimelineEvent(
                        title = title,
                        summary = "${direction.label} · $personName",
                        eventType = TimelineEventType.COMMITMENT,
                        timestampMillis = dueDateMillis,
                        relatedPerson = personName,
                        completed = false
                    )
                    showToast("Commitment added")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add commitment", isError = true) }
        }
    }

    fun updatePromiseStatus(promiseId: String, status: PromiseStatus) {
        viewModelScope.launch {
            repository.updatePromiseStatus(promiseId, status)
                .onSuccess {
                    showToast(
                        when (status) {
                            PromiseStatus.COMPLETED -> "Commitment completed"
                            PromiseStatus.CANCELLED -> "Commitment cancelled"
                            else -> "Status updated to ${status.label}"
                        }
                    )
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update commitment", isError = true) }
        }
    }

    fun logPromiseFollowUp(promiseId: String, currentHistory: List<String>, note: String) {
        viewModelScope.launch {
            repository.logPromiseFollowUp(promiseId, currentHistory, note)
                .onSuccess { showToast("Follow-up logged") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to log follow-up", isError = true) }
        }
    }

    fun updatePromiseDetails(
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
    ) {
        viewModelScope.launch {
            repository.updatePromiseDetails(
                promiseId, title, personName, direction, dueDateMillis, priority, status, contextText, amountText, reminderMillis, recurrence
            )
                .onSuccess { showToast("Commitment updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update commitment", isError = true) }
        }
    }

    fun deletePromise(promiseId: String) {
        viewModelScope.launch {
            repository.deletePromise(promiseId)
                .onSuccess { showToast("Commitment removed") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to remove commitment", isError = true) }
        }
    }

    // --- Waiting For ---

    fun addWaitingItem(
        title: String,
        ownerName: String,
        expectedDateMillis: Long,
        notes: String?,
        category: WaitingCategory = WaitingCategory.OTHER,
        nextAction: String? = null,
        reminderMillis: Long? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE
    ) {
        viewModelScope.launch {
            repository.addWaitingItem(title, ownerName, expectedDateMillis, notes, category, nextAction, reminderMillis, recurrence)
                .onSuccess { showToast("Added to Waiting For") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add waiting item", isError = true) }
        }
    }

    fun recordWaitingFollowUp(
        waitingId: String,
        currentHistory: List<String> = emptyList(),
        note: String = "Followed up"
    ) {
        viewModelScope.launch {
            repository.recordWaitingFollowUp(waitingId, currentHistory, note)
                .onSuccess { showToast("Follow-up logged") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to log follow-up", isError = true) }
        }
    }

    fun updateWaitingDetails(
        waitingId: String,
        title: String,
        ownerName: String,
        expectedDateMillis: Long,
        category: WaitingCategory,
        notes: String?,
        nextAction: String?,
        reminderMillis: Long? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE
    ) {
        viewModelScope.launch {
            repository.updateWaitingDetails(
                waitingId, title, ownerName, expectedDateMillis, category, notes, nextAction, reminderMillis, recurrence
            )
                .onSuccess { showToast("Waiting item updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update waiting item", isError = true) }
        }
    }

    fun markWaitingReceived(waitingId: String) {
        viewModelScope.launch {
            repository.markWaitingReceived(waitingId)
                .onSuccess { showToast("Marked as received") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to mark received", isError = true) }
        }
    }

    fun deleteWaitingItem(waitingId: String) {
        viewModelScope.launch {
            repository.deleteWaitingItem(waitingId)
                .onSuccess { showToast("Waiting item deleted") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete waiting item", isError = true) }
        }
    }

    // --- Follow-Up Center ---

    fun generateFollowUpDrafts(
        subjectTitle: String,
        personName: String,
        itemTypeLabel: String,
        amountText: String?,
        contextNotes: String?,
        isOverdue: Boolean,
        useAi: Boolean = true
    ) {
        viewModelScope.launch {
            if (!useAi || !aiConsentEnabled.value) {
                _followUpDraftsState.value = UiState.Success(
                    LifeLoopAiService.buildOfflineFollowUpDrafts(subjectTitle, personName, amountText, isOverdue)
                )
                return@launch
            }
            _followUpDraftsState.value = UiState.Loading
            try {
                val drafts = aiService.generateFollowUpTemplates(
                    subjectTitle = subjectTitle,
                    personName = personName,
                    itemTypeLabel = itemTypeLabel,
                    amountText = amountText,
                    contextNotes = contextNotes,
                    isOverdue = isOverdue
                )
                _followUpDraftsState.value = UiState.Success(drafts)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Follow-up AI draft failed; using template fallback", e)
                _followUpDraftsState.value = UiState.Success(
                    LifeLoopAiService.buildOfflineFollowUpDrafts(subjectTitle, personName, amountText, isOverdue)
                )
            }
        }
    }

    fun clearFollowUpDrafts() {
        _followUpDraftsState.value = null
    }

    // --- Timeline ---

    fun addTimelineEvent(
        title: String,
        summary: String?,
        eventType: TimelineEventType,
        timestampMillis: Long,
        relatedPerson: String?
    ) {
        viewModelScope.launch {
            repository.addTimelineEvent(title, summary, eventType, timestampMillis, relatedPerson)
                .onSuccess { showToast("Added to Timeline") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add timeline event", isError = true) }
        }
    }

    fun toggleTimelineCompleted(eventId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleTimelineEventCompleted(eventId, completed)
                .onFailure { showToast(it.localizedMessage ?: "Failed to update event", isError = true) }
        }
    }

    fun deleteTimelineEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteTimelineEvent(eventId)
                .onSuccess { showToast("Event deleted") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete event", isError = true) }
        }
    }

    // --- Life Memory & Grounded Q&A ---

    fun addMemory(
        title: String,
        content: String,
        sourceLabel: String,
        tagsRaw: String,
        pinned: Boolean
    ) {
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            repository.addMemory(title, content, sourceLabel, tags, pinned)
                .onSuccess { showToast("Saved to Life Memory") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save memory", isError = true) }
        }
    }

    fun toggleMemoryPinned(memoryId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.toggleMemoryPinned(memoryId, pinned)
                .onFailure { showToast(it.localizedMessage ?: "Failed to update pin", isError = true) }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onSuccess { showToast("Memory removed") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete memory", isError = true) }
        }
    }

    fun askLifeMemory(question: String) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val promises = (promisesState.value as? UiState.Success)?.data.orEmpty()
        val waiting = (waitingState.value as? UiState.Success)?.data.orEmpty()
        val inbox = (inboxState.value as? UiState.Success)?.data.orEmpty()
        val timeline = (timelineState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            if (!aiConsentEnabled.value) {
                _memoryAnswerState.value = UiState.Success(
                    LifeLoopAiService.searchRecordsOfflineFallback(clean, memories, promises, waiting, inbox, timeline)
                )
                return@launch
            }
            _memoryAnswerState.value = UiState.Loading
            try {
                val res = aiService.answerLifeMemoryQuestion(clean, memories, promises, waiting, inbox, timeline)
                _memoryAnswerState.value = UiState.Success(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Memory Q&A failed; falling back to local keyword search", e)
                _memoryAnswerState.value = UiState.Success(
                    LifeLoopAiService.searchRecordsOfflineFallback(clean, memories, promises, waiting, inbox, timeline)
                )
            }
        }
    }

    fun clearMemoryAnswer() {
        _memoryAnswerState.value = null
    }

    // --- Optional Family / Partner Sharing ---

    fun selectFamilySpace(spaceId: String) {
        _selectedFamilySpaceId.value = spaceId
    }

    fun createFamilySpace(name: String, inviteEmail: String?) {
        viewModelScope.launch {
            repository.createFamilySpace(name, inviteEmail)
                .onSuccess { newId ->
                    _selectedFamilySpaceId.value = newId
                    showToast("Created shared space")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to create space", isError = true) }
        }
    }

    fun inviteFamilyMember(space: FamilySpace, email: String) {
        viewModelScope.launch {
            repository.inviteFamilyMember(space, email)
                .onSuccess { showToast("Invitation sent to $email") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to invite member", isError = true) }
        }
    }

    fun acceptFamilyInvite(space: FamilySpace) {
        viewModelScope.launch {
            repository.acceptFamilyInvite(space)
                .onSuccess {
                    _selectedFamilySpaceId.value = space.id
                    showToast("Joined ${space.name}")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to accept invitation", isError = true) }
        }
    }

    fun declineFamilyInvite(space: FamilySpace) {
        viewModelScope.launch {
            repository.declineFamilyInvite(space)
                .onSuccess { showToast("Invitation declined") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to decline invitation", isError = true) }
        }
    }

    fun revokeFamilyMember(space: FamilySpace, memberUid: String, memberEmail: String?) {
        viewModelScope.launch {
            repository.revokeFamilyMember(space, memberUid, memberEmail)
                .onSuccess { showToast("Member access revoked") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to revoke access", isError = true) }
        }
    }

    fun leaveFamilySpace(space: FamilySpace) {
        viewModelScope.launch {
            repository.leaveFamilySpace(space)
                .onSuccess { showToast("Left ${space.name}") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to leave space", isError = true) }
        }
    }

    fun deleteFamilySpace(space: FamilySpace) {
        viewModelScope.launch {
            repository.deleteFamilySpace(space)
                .onSuccess { showToast("Deleted ${space.name}") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete space", isError = true) }
        }
    }

    fun addSharedCommitment(
        spaceId: String,
        title: String,
        assignedToName: String,
        kind: SharedItemKind,
        dueDateMillis: Long,
        notes: String?
    ) {
        viewModelScope.launch {
            repository.addSharedCommitment(spaceId, title, assignedToName, kind, dueDateMillis, notes, userDisplayName)
                .onSuccess { showToast("Added shared commitment") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add shared item", isError = true) }
        }
    }

    fun toggleSharedCommitment(spaceId: String, itemId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleSharedCommitmentStatus(spaceId, itemId, completed)
                .onFailure { showToast(it.localizedMessage ?: "Failed to update shared item", isError = true) }
        }
    }

    fun deleteSharedCommitment(spaceId: String, itemId: String) {
        viewModelScope.launch {
            repository.deleteSharedCommitment(spaceId, itemId)
                .onSuccess { showToast("Removed shared item") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to remove shared item", isError = true) }
        }
    }

    // --- Data Management, Export & Account Deletion ---

    fun clearArchivedInbox() {
        viewModelScope.launch {
            repository.clearProcessedArchive()
                .onSuccess { count ->
                    showToast(if (count == 0) "No archived inbox items to clear" else "Cleared $count archived items")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to clear archive", isError = true) }
        }
    }

    fun exportUserDataJson(onJsonReady: (String) -> Unit) {
        viewModelScope.launch {
            repository.exportUserDataJson()
                .onSuccess(onJsonReady)
                .onFailure { showToast(it.localizedMessage ?: "Failed to export data", isError = true) }
        }
    }

    fun deleteAccountData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserAccountData()
                .onSuccess {
                    appContext?.let { ctx ->
                        WidgetStateStore(ctx).clearOnSignOut()
                        LifeLoopSummaryWidgetProvider.refreshAllWidgets(ctx)
                        ReminderScheduler.cancelAllOnSignOut(ctx)
                    }
                    onDeleted()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete account data", isError = true) }
        }
    }

    // --- AI Features (Firebase AI Logic) ---

    fun generateTodayBriefing() {
        if (!aiConsentEnabled.value) {
            _aiBriefingError.value = "AI processing is turned off in Profile & Settings."
            return
        }
        val promises = (promisesState.value as? UiState.Success)?.data.orEmpty()
        val waiting = (waitingState.value as? UiState.Success)?.data.orEmpty()
        val inbox = (inboxState.value as? UiState.Success)?.data.orEmpty()
        val timeline = (timelineState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _aiBriefingGenerating.value = true
            _aiBriefingError.value = null
            try {
                val result = aiService.generateDailyBriefing(
                    userName = userDisplayName,
                    promises = promises,
                    waitingItems = waiting,
                    inboxItems = inbox,
                    timelineEvents = timeline
                )
                val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                repository.saveDailyBriefing(
                    dateKey = todayKey,
                    headline = result.headline,
                    summary = result.summary,
                    focusItems = result.focusItems,
                    recommendations = result.recommendations,
                    generatedByAi = true
                ).onSuccess {
                    showToast("Daily Briefing updated")
                }.onFailure { err ->
                    _aiBriefingError.value = err.localizedMessage ?: "Failed to save briefing."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily briefing AI generation failed", e)
                _aiBriefingError.value = e.localizedMessage ?: "Unable to generate briefing right now."
            } finally {
                _aiBriefingGenerating.value = false
            }
        }
    }

    fun refreshAiSuggestions() {
        if (!aiConsentEnabled.value) {
            _aiSuggestionsState.value = UiState.Error("Enable AI processing in Profile & Settings to generate suggestions.")
            return
        }
        val promises = (promisesState.value as? UiState.Success)?.data.orEmpty()
        val waiting = (waitingState.value as? UiState.Success)?.data.orEmpty()
        val inbox = (inboxState.value as? UiState.Success)?.data.orEmpty()
        val timeline = (timelineState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _hasRequestedSuggestions.value = true
            _aiSuggestionsState.value = UiState.Loading
            try {
                val list = aiService.generateContextualSuggestions(
                    promises = promises,
                    waitingItems = waiting,
                    inboxItems = inbox,
                    timelineEvents = timeline
                )
                _aiSuggestionsState.value = UiState.Success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Contextual suggestions AI generation failed", e)
                _aiSuggestionsState.value = UiState.Error(
                    e.localizedMessage ?: "Unable to generate contextual suggestions."
                )
            }
        }
    }
}
