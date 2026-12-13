package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ContextualSuggestion
import com.example.data.DailyBriefing
import com.example.data.InboxCategory
import com.example.data.InboxItem
import com.example.data.InboxStatus
import com.example.data.PromiseItem
import com.example.data.PromisePriority
import com.example.data.PromiseStatus
import com.example.data.UiState
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopBottomSheet
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopGhostButton
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopProgressBar
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopSectionHeader
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.components.LifeLoopTextField
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopDestination
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import com.example.viewmodel.LifeLoopViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    onNavigate: (LifeLoopDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val inboxState by viewModel.inboxState.collectAsStateWithLifecycle()
    val promisesState by viewModel.promisesState.collectAsStateWithLifecycle()
    val waitingState by viewModel.waitingState.collectAsStateWithLifecycle()
    val briefingsState by viewModel.briefingsState.collectAsStateWithLifecycle()
    val suggestionsState by viewModel.aiSuggestionsState.collectAsStateWithLifecycle()
    val hasRequestedSuggestions by viewModel.hasRequestedSuggestions.collectAsStateWithLifecycle()

    var showQuickCapture by remember { mutableStateOf(false) }

    val promises = (promisesState as? UiState.Success)?.data.orEmpty()
    val waitingItems = (waitingState as? UiState.Success)?.data.orEmpty()
    val inboxItems = (inboxState as? UiState.Success)?.data.orEmpty()
    val briefings = (briefingsState as? UiState.Success)?.data.orEmpty()

    val now = System.currentTimeMillis()
    val openPromises = promises.filter { !it.isTerminal() }
    val completedPromisesCount = promises.count { it.statusEnum == PromiseStatus.COMPLETED }
    val overduePromises = openPromises.filter { it.isEffectivelyOverdue(now) }
    val priorityPromises = openPromises
        .sortedWith(
            compareBy<PromiseItem> {
                when (it.priorityEnum) {
                    PromisePriority.HIGH -> 0
                    PromisePriority.MEDIUM -> 1
                    PromisePriority.LOW -> 2
                }
            }.thenBy { it.dueDateMillis }
        )
        .take(4)

    val activeWaiting = waitingItems.filter { it.statusEnum != WaitingStatus.RECEIVED }
    val overdueWaiting = activeWaiting.filter { it.isEffectivelyOverdue(now) }
    val unreadInboxCount = inboxItems.count { it.statusEnum == InboxStatus.UNREAD }

    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val todayBriefing = briefings.firstOrNull { it.dateKey == todayKey } ?: briefings.firstOrNull()

    val isLoading = promisesState is UiState.Loading && inboxState is UiState.Loading

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                horizontal = if (windowSize == LifeLoopWindowSize.COMPACT) 16.dp else 28.dp,
                vertical = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize()
        ) {
            item {
                HomeGreetingHeader(
                    displayName = viewModel.userDisplayName,
                    onQuickCapture = { viewModel.triggerQuickCapture() },
                    onOpenBriefing = { onNavigate(LifeLoopDestination.BRIEFING) },
                    windowSize = windowSize
                )
            }

            if (isLoading) {
                item { LifeLoopLoadingSkeleton(itemCount = 3) }
            } else {
                // Today Overview Strip
                item {
                    TodayOverviewMetrics(
                        activePromises = openPromises.size,
                        overdueCount = overduePromises.size + overdueWaiting.size,
                        waitingCount = activeWaiting.size,
                        unreadInboxCount = unreadInboxCount,
                        windowSize = windowSize,
                        onNavigate = onNavigate
                    )
                }

                // Compact Overdue Strip (only when overdue items exist)
                if (overduePromises.isNotEmpty() || overdueWaiting.isNotEmpty()) {
                    item {
                        CompactOverdueCard(
                            overduePromises = overduePromises,
                            overdueWaiting = overdueWaiting,
                            onCompletePromise = { viewModel.updatePromiseStatus(it.id, PromiseStatus.COMPLETED) },
                            onFollowUpWaiting = { viewModel.recordWaitingFollowUp(it.id) },
                            onOpenPromises = { onNavigate(LifeLoopDestination.PROMISES) }
                        )
                    }
                }

                // Adaptive 2-column split on Tablet / Desktop
                if (windowSize != LifeLoopWindowSize.COMPACT) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.weight(1.25f)
                            ) {
                                PriorityCommitmentsSection(
                                    promises = priorityPromises,
                                    completedCount = completedPromisesCount,
                                    totalCount = promises.size,
                                    onComplete = { viewModel.updatePromiseStatus(it.id, PromiseStatus.COMPLETED) },
                                    onViewAll = { onNavigate(LifeLoopDestination.PROMISES) }
                                )
                                WaitingForSummaryCard(
                                    items = activeWaiting.take(3),
                                    onFollowUp = { viewModel.recordWaitingFollowUp(it.id) },
                                    onViewAll = { onNavigate(LifeLoopDestination.WAITING) }
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.weight(0.95f)
                            ) {
                                HomeBriefingTeaserCard(
                                    briefing = todayBriefing,
                                    onOpenBriefing = { onNavigate(LifeLoopDestination.BRIEFING) }
                                )
                                ContextualAiSuggestionsCard(
                                    state = suggestionsState,
                                    hasRequested = hasRequestedSuggestions,
                                    onRefresh = { viewModel.refreshAiSuggestions() },
                                    onActionClick = { destKey ->
                                        onNavigate(mapSuggestionDestination(destKey))
                                    }
                                )
                                QuickWorkspaceLinksCard(onNavigate = onNavigate)
                            }
                        }
                    }
                } else {
                    item {
                        PriorityCommitmentsSection(
                            promises = priorityPromises,
                            completedCount = completedPromisesCount,
                            totalCount = promises.size,
                            onComplete = { viewModel.updatePromiseStatus(it.id, PromiseStatus.COMPLETED) },
                            onViewAll = { onNavigate(LifeLoopDestination.PROMISES) }
                        )
                    }
                    item {
                        WaitingForSummaryCard(
                            items = activeWaiting.take(3),
                            onFollowUp = { viewModel.recordWaitingFollowUp(it.id) },
                            onViewAll = { onNavigate(LifeLoopDestination.WAITING) }
                        )
                    }
                    item {
                        HomeBriefingTeaserCard(
                            briefing = todayBriefing,
                            onOpenBriefing = { onNavigate(LifeLoopDestination.BRIEFING) }
                        )
                    }
                    item {
                        ContextualAiSuggestionsCard(
                            state = suggestionsState,
                            hasRequested = hasRequestedSuggestions,
                            onRefresh = { viewModel.refreshAiSuggestions() },
                            onActionClick = { destKey ->
                                onNavigate(mapSuggestionDestination(destKey))
                            }
                        )
                    }
                    item {
                        QuickWorkspaceLinksCard(onNavigate = onNavigate)
                    }
                }
            }
        }
    }

    if (showQuickCapture) {
        QuickCaptureSheet(
            onDismiss = { showQuickCapture = false },
            onSave = { title, notes, category ->
                viewModel.addInboxItem(title, notes, category)
                showQuickCapture = false
            }
        )
    }
}

@Composable
private fun HomeGreetingHeader(
    displayName: String?,
    onQuickCapture: () -> Unit,
    onOpenBriefing: () -> Unit,
    windowSize: LifeLoopWindowSize
) {
    val colors = LifeLoopThemeTokens.colors
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val firstName = displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotEmpty() }
    val dateLabel = remember {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
    }

    if (windowSize == LifeLoopWindowSize.COMPACT) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    text = dateLabel.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.mutedText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (firstName != null) "$greeting, $firstName" else greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LifeLoopPrimaryButton(
                    text = "Quick capture",
                    onClick = onQuickCapture,
                    leadingIcon = LifeLoopIcons.Plus,
                    testTag = "home_quick_capture_button",
                    modifier = Modifier.weight(1f)
                )
                LifeLoopSecondaryButton(
                    text = "Briefing",
                    onClick = onOpenBriefing,
                    leadingIcon = LifeLoopIcons.Newspaper,
                    testTag = "home_briefing_button"
                )
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateLabel.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.mutedText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (firstName != null) "$greeting, $firstName" else greeting,
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.primaryText
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LifeLoopSecondaryButton(
                    text = "Daily Briefing",
                    onClick = onOpenBriefing,
                    leadingIcon = LifeLoopIcons.Newspaper,
                    testTag = "home_briefing_button"
                )
                LifeLoopPrimaryButton(
                    text = "Quick capture",
                    onClick = onQuickCapture,
                    leadingIcon = LifeLoopIcons.Plus,
                    testTag = "home_quick_capture_button"
                )
            }
        }
    }
}

@Composable
private fun TodayOverviewMetrics(
    activePromises: Int,
    overdueCount: Int,
    waitingCount: Int,
    unreadInboxCount: Int,
    windowSize: LifeLoopWindowSize,
    onNavigate: (LifeLoopDestination) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val metrics = listOf(
        Triple("Open promises", activePromises.toString(), LifeLoopDestination.PROMISES),
        Triple("Needs attention", overdueCount.toString(), LifeLoopDestination.PROMISES),
        Triple("Waiting for", waitingCount.toString(), LifeLoopDestination.WAITING),
        Triple("Unread inbox", unreadInboxCount.toString(), LifeLoopDestination.INBOX)
    )

    if (windowSize == LifeLoopWindowSize.COMPACT) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = metrics[0].first,
                    value = metrics[0].second,
                    accent = colors.primaryBrand,
                    onClick = { onNavigate(metrics[0].third) },
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = metrics[1].first,
                    value = metrics[1].second,
                    accent = if (overdueCount > 0) colors.error else colors.success,
                    onClick = { onNavigate(metrics[1].third) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = metrics[2].first,
                    value = metrics[2].second,
                    accent = colors.info,
                    onClick = { onNavigate(metrics[2].third) },
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = metrics[3].first,
                    value = metrics[3].second,
                    accent = colors.secondaryAccent,
                    onClick = { onNavigate(metrics[3].third) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            metrics.forEachIndexed { index, (label, value, dest) ->
                val accent = when (index) {
                    0 -> colors.primaryBrand
                    1 -> if (overdueCount > 0) colors.error else colors.success
                    2 -> colors.info
                    else -> colors.secondaryAccent
                }
                MetricTile(
                    label = label,
                    value = value,
                    accent = accent,
                    onClick = { onNavigate(dest) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard(
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = colors.primaryText
        )
    }
}

@Composable
private fun CompactOverdueCard(
    overduePromises: List<PromiseItem>,
    overdueWaiting: List<WaitingItem>,
    onCompletePromise: (PromiseItem) -> Unit,
    onFollowUpWaiting: (WaitingItem) -> Unit,
    onOpenPromises: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Surface(
        shape = RoundedCornerShape(radius.md),
        color = colors.errorContainer.copy(alpha = 0.38f),
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = LifeLoopIcons.AlertCircle,
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Overdue & Needs Attention",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                LifeLoopStatusBadge(
                    text = "${overduePromises.size + overdueWaiting.size} items",
                    tone = BadgeTone.ERROR
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            overduePromises.take(2).forEach { promise ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = promise.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "${promise.personName} · Due ${formatShortDate(promise.dueDateMillis)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LifeLoopGhostButton(
                        text = "Done",
                        onClick = { onCompletePromise(promise) },
                        contentColor = colors.primaryBrand
                    )
                }
            }
            overdueWaiting.take(2).forEach { waiting ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = waiting.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Waiting on ${waiting.ownerName} · Expected ${formatShortDate(waiting.expectedDateMillis)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LifeLoopGhostButton(
                        text = "Follow up",
                        onClick = { onFollowUpWaiting(waiting) },
                        contentColor = colors.warning
                    )
                }
            }
            if (overduePromises.size + overdueWaiting.size > 4) {
                LifeLoopGhostButton(
                    text = "Review all overdue",
                    onClick = onOpenPromises,
                    leadingIcon = LifeLoopIcons.ArrowUpRight
                )
            }
        }
    }
}

@Composable
private fun PriorityCommitmentsSection(
    promises: List<PromiseItem>,
    completedCount: Int,
    totalCount: Int,
    onComplete: (PromiseItem) -> Unit,
    onViewAll: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard(contentPadding = 0.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            LifeLoopSectionHeader(
                title = "Priority Commitments",
                subtitle = "Ordered by urgency and deadline",
                action = {
                    LifeLoopGhostButton(
                        text = "All",
                        onClick = onViewAll,
                        leadingIcon = LifeLoopIcons.ArrowUpRight
                    )
                }
            )
            if (totalCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                LifeLoopProgressBar(
                    progress = completedCount.toFloat() / totalCount.toFloat(),
                    label = "Completion pace",
                    valueText = "$completedCount of $totalCount closed"
                )
            }
        }
        HorizontalDivider(color = colors.divider)
        if (promises.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                LifeLoopEmptyState(
                    icon = LifeLoopIcons.CheckCircle,
                    title = "No open commitments",
                    description = "Add a promise you made or are holding someone else to.",
                    actionLabel = "Open Promise Tracker",
                    onAction = onViewAll
                )
            }
        } else {
            promises.forEachIndexed { idx, promise ->
                val isOverdue = promise.isEffectivelyOverdue()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onViewAll() }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isOverdue -> colors.error
                                    promise.priorityEnum == PromisePriority.HIGH -> colors.warning
                                    else -> colors.primaryBrand
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = promise.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val amtClause = promise.amountText?.let { " · $it" }.orEmpty()
                        Text(
                            text = "${promise.directionEnum.label} · ${promise.personName}$amtClause · ${formatShortDate(promise.dueDateMillis)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = if (isOverdue) colors.error else colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LifeLoopGhostButton(
                        text = "Complete",
                        onClick = { onComplete(promise) }
                    )
                }
                if (idx < promises.lastIndex) {
                    HorizontalDivider(color = colors.divider)
                }
            }
        }
    }
}

@Composable
private fun WaitingForSummaryCard(
    items: List<WaitingItem>,
    onFollowUp: (WaitingItem) -> Unit,
    onViewAll: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard(contentPadding = 0.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            LifeLoopSectionHeader(
                title = "Waiting For",
                subtitle = "Pending handoffs and replies",
                action = {
                    LifeLoopGhostButton(
                        text = "View all",
                        onClick = onViewAll,
                        leadingIcon = LifeLoopIcons.ArrowUpRight
                    )
                }
            )
        }
        HorizontalDivider(color = colors.divider)
        if (items.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                LifeLoopEmptyState(
                    icon = LifeLoopIcons.Clock,
                    title = "Nothing pending",
                    description = "Track deliverables or replies you are awaiting from others.",
                    actionLabel = "Track item",
                    onAction = onViewAll
                )
            }
        } else {
            items.forEachIndexed { idx, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        LifeLoopStatusBadge(
                            text = if (item.isEffectivelyOverdue()) "Overdue" else item.statusEnum.label,
                            tone = if (item.isEffectivelyOverdue()) BadgeTone.ERROR else BadgeTone.INFO
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${item.ownerName} · Expected ${formatShortDate(item.expectedDateMillis)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = if (item.isEffectivelyOverdue()) colors.error else colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LifeLoopGhostButton(
                        text = "Nudge",
                        onClick = { onFollowUp(item) }
                    )
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(color = colors.divider)
                }
            }
        }
    }
}

@Composable
private fun HomeBriefingTeaserCard(
    briefing: DailyBriefing?,
    onOpenBriefing: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard(onClick = onOpenBriefing) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopStatusBadge(
                text = "Daily Briefing",
                tone = BadgeTone.BRAND
            )
            Icon(
                imageVector = LifeLoopIcons.ArrowUpRight,
                contentDescription = "Open Daily Briefing",
                tint = colors.mutedText,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = briefing?.headline ?: "Compose today's editorial briefing",
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = briefing?.summary ?: "Synthesize your open commitments, pending handoffs, and inbox backlog into a focused morning plan.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
    }
}

@Composable
private fun ContextualAiSuggestionsCard(
    state: UiState<List<ContextualSuggestion>>,
    hasRequested: Boolean,
    onRefresh: () -> Unit,
    onActionClick: (String) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard {
        LifeLoopSectionHeader(
            title = "Contextual Suggestions",
            subtitle = "Tailored to your live commitments",
            action = {
                LifeLoopGhostButton(
                    text = if (hasRequested) "Refresh" else "Generate",
                    onClick = onRefresh,
                    leadingIcon = LifeLoopIcons.Sparkles,
                    testTag = "ai_suggestions_refresh"
                )
            }
        )
        Spacer(modifier = Modifier.height(12.dp))
        when (state) {
            is UiState.Loading -> LifeLoopLoadingSkeleton(itemCount = 2)
            is UiState.Error -> LifeLoopErrorState(
                title = "AI suggestions unavailable",
                message = state.message,
                onRetry = onRefresh
            )
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    Text(
                        text = if (hasRequested) "No urgent adjustments needed right now."
                        else "Tap Generate to analyze your current commitments, inbox, and waiting-for items.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.data.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(LifeLoopThemeTokens.radius.sm),
                                color = colors.secondaryBackground,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LifeLoopGhostButton(
                                        text = item.actionLabel,
                                        onClick = { onActionClick(item.destinationKey) },
                                        leadingIcon = LifeLoopIcons.ArrowUpRight
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickWorkspaceLinksCard(onNavigate: (LifeLoopDestination) -> Unit) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard(contentPadding = 0.dp) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Explore Workspace",
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )
        }
        HorizontalDivider(color = colors.divider)
        val links = listOf(
            Triple(LifeLoopDestination.FOLLOW_UP, "Follow-Up Center", "Draft Hindi, English & Hinglish nudges"),
            Triple(LifeLoopDestination.FAMILY, "Family Space", "Shared commitments with invited members"),
            Triple(LifeLoopDestination.TIMELINE, "Timeline", "Past & upcoming chronological events"),
            Triple(LifeLoopDestination.MEMORY, "Life Memory", "Searchable personal knowledge & Q&A"),
            Triple(LifeLoopDestination.APPEARANCE, "Appearance & Themes", "Switch between 6 crafted themes")
        )
        links.forEachIndexed { idx, (dest, title, subtitle) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(dest) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = null,
                    tint = colors.primaryBrand,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
                Icon(
                    imageVector = LifeLoopIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (idx < links.lastIndex) HorizontalDivider(color = colors.divider)
        }
    }
}

@Composable
fun QuickCaptureSheet(
    onDismiss: () -> Unit,
    onSave: (String, String?, InboxCategory) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(InboxCategory.TASK) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Quick Capture",
        subtitle = "Save a thought, commitment, or follow-up to Life Inbox.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = {
                title = it
                errorText = null
            },
            label = "What is on your mind?",
            placeholder = "e.g., Send quarterly update to Clara",
            isError = errorText != null,
            supportingText = errorText,
            testTag = "quick_capture_title_input"
        )
        Spacer(modifier = Modifier.height(14.dp))
        LifeLoopTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes (optional)",
            placeholder = "Context, link, or reminder detail",
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            testTag = "quick_capture_notes_input"
        )
        Spacer(modifier = Modifier.height(14.dp))
        com.example.ui.components.LifeLoopDropdownField(
            label = "Category",
            selectedValue = category,
            options = InboxCategory.entries,
            optionLabel = { it.label },
            onOptionSelected = { category = it },
            testTag = "quick_capture_category_dropdown"
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopSecondaryButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            LifeLoopPrimaryButton(
                text = "Save to Inbox",
                onClick = {
                    if (title.trim().isEmpty()) {
                        errorText = "Please enter a title before saving."
                    } else {
                        onSave(title, notes.takeIf { it.isNotBlank() }, category)
                    }
                },
                testTag = "quick_capture_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun mapSuggestionDestination(key: String): LifeLoopDestination = when (key.lowercase()) {
    "promises" -> LifeLoopDestination.PROMISES
    "waiting" -> LifeLoopDestination.WAITING
    "inbox" -> LifeLoopDestination.INBOX
    "briefing" -> LifeLoopDestination.BRIEFING
    "timeline" -> LifeLoopDestination.TIMELINE
    "followup" -> LifeLoopDestination.FOLLOW_UP
    else -> LifeLoopDestination.PROMISES
}

fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "No date"
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
}
