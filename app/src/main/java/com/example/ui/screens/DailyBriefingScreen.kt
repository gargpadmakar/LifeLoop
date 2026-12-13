package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DailyBriefing
import com.example.data.InboxStatus
import com.example.data.PromisePriority
import com.example.data.UiState
import com.example.data.WaitingStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import com.example.viewmodel.LifeLoopViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DailyBriefingScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val briefingsState by viewModel.briefingsState.collectAsStateWithLifecycle()
    val promisesState by viewModel.promisesState.collectAsStateWithLifecycle()
    val waitingState by viewModel.waitingState.collectAsStateWithLifecycle()
    val inboxState by viewModel.inboxState.collectAsStateWithLifecycle()
    val isGenerating by viewModel.aiBriefingGenerating.collectAsStateWithLifecycle()
    val aiError by viewModel.aiBriefingError.collectAsStateWithLifecycle()

    val promises = (promisesState as? UiState.Success)?.data.orEmpty()
    val waitingItems = (waitingState as? UiState.Success)?.data.orEmpty()
    val inboxItems = (inboxState as? UiState.Success)?.data.orEmpty()

    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val todayDisplay = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date()) }

    val now = System.currentTimeMillis()
    val next7Days = now + 7L * 86_400_000L
    val openPromises = promises.filter { !it.isTerminal() }
    val overduePromises = openPromises.filter { it.isEffectivelyOverdue(now) }
    val activeWaiting = waitingItems.filter { it.statusEnum != WaitingStatus.RECEIVED }
    val overdueWaiting = activeWaiting.filter { it.isEffectivelyOverdue(now) }
    val unreadInbox = inboxItems.filter { it.statusEnum == InboxStatus.UNREAD }

    val todaysPriorities = openPromises
        .filter { it.priorityEnum == PromisePriority.HIGH || it.dueDateMillis <= now + 86_400_000L }
        .sortedBy { it.dueDateMillis }
        .take(4)

    val upcomingDeadlines = openPromises
        .filter { !it.isEffectivelyOverdue(now) && it.dueDateMillis in now..next7Days }
        .sortedBy { it.dueDateMillis }
        .take(5)

    val peopleRequiringFollowUp = (overduePromises.map { "${it.personName} (${it.title})" } +
        activeWaiting.map { "${it.ownerName} (${it.title})" }).distinct().take(6)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                horizontal = if (windowSize == LifeLoopWindowSize.COMPACT) 16.dp else 32.dp,
                vertical = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
        ) {
            item {
                Column {
                    Text(
                        text = "DAILY BRIEFING · ${todayDisplay.uppercase(Locale.getDefault())}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Morning Edition",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        LifeLoopPrimaryButton(
                            text = if (isGenerating) "Composing..." else "Generate",
                            onClick = { viewModel.generateTodayBriefing() },
                            loading = isGenerating,
                            leadingIcon = LifeLoopIcons.Sparkles,
                            testTag = "briefing_generate_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = colors.border)
                }
            }

            // Live Grounded Workspace Sections
            item {
                LifeLoopCard(contentPadding = 20.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Live Workspace Summary",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LifeLoopStatusBadge(text = "Grounded in records", tone = BadgeTone.INFO)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    BriefingSectionBlock(
                        title = "Today's priorities",
                        lines = todaysPriorities.map {
                            "${it.title} · ${it.personName} (${formatShortDate(it.dueDateMillis)})"
                        },
                        emptyText = "No high-priority or same-day commitments."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BriefingSectionBlock(
                        title = "Overdue activities",
                        lines = overduePromises.map { "${it.title} · ${it.personName}" } +
                            overdueWaiting.map { "Waiting on ${it.ownerName}: ${it.title}" },
                        emptyText = "Zero overdue activities."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BriefingSectionBlock(
                        title = "Upcoming deadlines (next 7 days)",
                        lines = upcomingDeadlines.map { "${it.title} · ${formatShortDate(it.dueDateMillis)}" },
                        emptyText = "No upcoming deadlines in the next 7 days."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BriefingSectionBlock(
                        title = "People requiring follow-up",
                        lines = peopleRequiringFollowUp,
                        emptyText = "No follow-ups pending right now."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BriefingSectionBlock(
                        title = "Pending responses",
                        lines = activeWaiting.take(5).map {
                            "${it.title} · ${it.ownerName} (${it.categoryEnum.label})"
                        },
                        emptyText = "No pending external responses."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val suggestedActions = buildList {
                        if (overduePromises.isNotEmpty() || overdueWaiting.isNotEmpty()) {
                            add("Review overdue items and send a polite check-in from Follow-Up Center.")
                        }
                        if (unreadInbox.isNotEmpty()) {
                            add("Triage ${unreadInbox.size} unread capture(s) in Life Inbox.")
                        }
                        activeWaiting.firstOrNull()?.nextAction?.let { add("Next step: $it") }
                        if (isEmpty()) {
                            add("Capture new notes or commitments anytime with Smart Capture.")
                        }
                    }
                    BriefingSectionBlock(
                        title = "Suggested next actions",
                        lines = suggestedActions,
                        emptyText = "All clear."
                    )
                }
            }

            if (!aiError.isNullOrBlank()) {
                item {
                    LifeLoopErrorState(
                        title = "Failed AI briefing synthesis",
                        message = aiError.orEmpty(),
                        onRetry = { viewModel.generateTodayBriefing() }
                    )
                }
            }

            if (isGenerating) {
                item { LifeLoopLoadingSkeleton(itemCount = 3) }
            } else {
                when (val state = briefingsState) {
                    is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 3) }
                    is UiState.Error -> item {
                        LifeLoopErrorState(
                            title = "Unable to load briefings",
                            message = state.message
                        )
                    }
                    is UiState.Success -> {
                        val todayBriefing = state.data.firstOrNull { it.dateKey == todayKey }
                            ?: state.data.firstOrNull()

                        if (todayBriefing == null) {
                            item {
                                LifeLoopEmptyState(
                                    icon = LifeLoopIcons.Newspaper,
                                    title = "No AI briefing composed yet",
                                    description = "Tap Generate to synthesize your workspace records into a calm morning editorial briefing.",
                                    actionLabel = "Compose today's briefing",
                                    onAction = { viewModel.generateTodayBriefing() },
                                    testTag = "briefing_empty_generate"
                                )
                            }
                        } else {
                            item {
                                EditorialBriefingView(briefing = todayBriefing)
                            }
                            val archive = state.data.filter { it.id != todayBriefing.id }.take(3)
                            if (archive.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Previous Editions",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.primaryText
                                    )
                                }
                                archive.forEach { past ->
                                    item(key = past.id) {
                                        LifeLoopCard {
                                            Text(
                                                text = past.dateKey,
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = colors.mutedText
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = past.headline,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primaryText
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = past.summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText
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
    }
}

@Composable
private fun BriefingSectionBlock(
    title: String,
    lines: List<String>,
    emptyText: String
) {
    val colors = LifeLoopThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.primaryText
        )
        if (lines.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )
        } else {
            lines.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }
    }
}

@Composable
private fun EditorialBriefingView(briefing: DailyBriefing) {
    val colors = LifeLoopThemeTokens.colors

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        LifeLoopCard(elevated = true, contentPadding = 22.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    LifeLoopStatusBadge(
                        text = if (briefing.generatedByAi) "Synthesized from workspace" else "Daily summary",
                        tone = BadgeTone.BRAND
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = briefing.dateKey,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.mutedText
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = briefing.headline,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = briefing.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.secondaryText
            )
        }

        if (briefing.focusItems.isNotEmpty()) {
            LifeLoopCard(contentPadding = 20.dp) {
                Text(
                    text = "Important First",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    briefing.focusItems.forEachIndexed { idx, item ->
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryBrand.copy(alpha = 0.14f))
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = colors.primaryBrand
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (briefing.recommendations.isNotEmpty()) {
            LifeLoopCard(contentPadding = 20.dp) {
                Text(
                    text = "Actionable Recommendations",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    briefing.recommendations.forEach { rec ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = LifeLoopIcons.ArrowUpRight,
                                contentDescription = null,
                                tint = colors.primaryBrand,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = rec,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
