package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PromiseStatus
import com.example.data.TimelineEvent
import com.example.data.TimelineEventType
import com.example.data.UiState
import com.example.data.WaitingStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopBottomSheet
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopDatePickerField
import com.example.ui.components.LifeLoopDropdownField
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopIconButton
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopSearchBar
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopSegmentedControl
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.components.LifeLoopTextField
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import com.example.viewmodel.LifeLoopViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TimelineScopeFilter(val label: String) {
    ALL("All"),
    UPCOMING("Upcoming"),
    PAST("Past")
}

private data class UnifiedTimelineEntry(
    val uniqueKey: String,
    val title: String,
    val summary: String?,
    val badgeLabel: String,
    val timestampMillis: Long,
    val completed: Boolean,
    val relatedPerson: String?,
    val sourceKind: String, // "event", "promise", "waiting"
    val rawId: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val timelineState by viewModel.timelineState.collectAsStateWithLifecycle()
    val promisesState by viewModel.promisesState.collectAsStateWithLifecycle()
    val waitingState by viewModel.waitingState.collectAsStateWithLifecycle()

    var scopeFilter by remember { mutableStateOf(TimelineScopeFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddSheet by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxSize()
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Timeline",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Unified chronological view across milestones, commitments, and waiting-for dates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    LifeLoopPrimaryButton(
                        text = "Add event",
                        onClick = { showAddSheet = true },
                        leadingIcon = LifeLoopIcons.Plus,
                        testTag = "timeline_add_button"
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LifeLoopSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search events, people, or deadlines...",
                        testTag = "timeline_search_bar"
                    )
                    LifeLoopSegmentedControl(
                        options = TimelineScopeFilter.entries,
                        selectedOption = scopeFilter,
                        optionLabel = { it.label },
                        onOptionSelected = { scopeFilter = it },
                        testTagPrefix = "timeline_scope_segment"
                    )
                }
            }

            when (val state = timelineState) {
                is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 4) }
                is UiState.Error -> item {
                    LifeLoopErrorState(
                        title = "Unable to load timeline",
                        message = state.message
                    )
                }
                is UiState.Success -> {
                    val promises = (promisesState as? UiState.Success)?.data.orEmpty()
                    val waiting = (waitingState as? UiState.Success)?.data.orEmpty()

                    val dedupSet = state.data.map {
                        "${it.title.trim().lowercase(Locale.US)}|${startOfDayMillis(it.timestampMillis)}"
                    }.toMutableSet()

                    val unified = mutableListOf<UnifiedTimelineEntry>()
                    state.data.forEach { ev ->
                        unified += UnifiedTimelineEntry(
                            uniqueKey = "ev_${ev.id}",
                            title = ev.title,
                            summary = ev.summary,
                            badgeLabel = ev.eventTypeEnum.label,
                            timestampMillis = ev.timestampMillis,
                            completed = ev.completed,
                            relatedPerson = ev.relatedPerson,
                            sourceKind = "event",
                            rawId = ev.id
                        )
                    }
                    promises.forEach { p ->
                        val dedupKey = "${p.title.trim().lowercase(Locale.US)}|${startOfDayMillis(p.dueDateMillis)}"
                        if (dedupKey !in dedupSet && p.statusEnum != PromiseStatus.CANCELLED) {
                            dedupSet += dedupKey
                            unified += UnifiedTimelineEntry(
                                uniqueKey = "pr_${p.id}",
                                title = p.title,
                                summary = p.amountText?.let { "Amount: $it" } ?: p.context,
                                badgeLabel = "Promise",
                                timestampMillis = p.dueDateMillis,
                                completed = p.statusEnum == PromiseStatus.COMPLETED,
                                relatedPerson = p.personName,
                                sourceKind = "promise",
                                rawId = p.id
                            )
                        }
                    }
                    waiting.forEach { w ->
                        val dedupKey = "${w.title.trim().lowercase(Locale.US)}|${startOfDayMillis(w.expectedDateMillis)}"
                        if (dedupKey !in dedupSet) {
                            dedupSet += dedupKey
                            unified += UnifiedTimelineEntry(
                                uniqueKey = "wt_${w.id}",
                                title = w.title,
                                summary = w.notes,
                                badgeLabel = "Waiting (${w.categoryEnum.label})",
                                timestampMillis = w.expectedDateMillis,
                                completed = w.statusEnum == WaitingStatus.RECEIVED,
                                relatedPerson = w.ownerName,
                                sourceKind = "waiting",
                                rawId = w.id
                            )
                        }
                    }

                    val startOfToday = startOfDayMillis(System.currentTimeMillis())
                    val filtered = unified.filter { entry ->
                        val matchesScope = when (scopeFilter) {
                            TimelineScopeFilter.ALL -> true
                            TimelineScopeFilter.UPCOMING -> entry.timestampMillis >= startOfToday
                            TimelineScopeFilter.PAST -> entry.timestampMillis < startOfToday
                        }
                        val matchesSearch = searchQuery.isBlank() ||
                            entry.title.contains(searchQuery, ignoreCase = true) ||
                            entry.summary.orEmpty().contains(searchQuery, ignoreCase = true) ||
                            entry.relatedPerson.orEmpty().contains(searchQuery, ignoreCase = true)
                        matchesScope && matchesSearch
                    }.sortedByDescending { it.timestampMillis }

                    if (filtered.isEmpty()) {
                        item {
                            LifeLoopEmptyState(
                                icon = LifeLoopIcons.Calendar,
                                title = "No timeline events",
                                description = "Schedule upcoming milestones or log key moments from your week.",
                                actionLabel = "Add event",
                                onAction = { showAddSheet = true },
                                testTag = "timeline_empty_add"
                            )
                        }
                    } else {
                        val dateFormatter = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
                        val grouped = filtered.groupBy { dateFormatter.format(Date(it.timestampMillis)) }
                        grouped.forEach { (dateHeader, dayEvents) ->
                            val isFutureDay = dayEvents.first().timestampMillis >= startOfToday
                            item(key = "date_$dateHeader") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    Text(
                                        text = dateHeader,
                                        style = MaterialTheme.typography.titleSmall.tabular(),
                                        color = colors.primaryText,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    LifeLoopStatusBadge(
                                        text = if (isFutureDay) "Upcoming" else "Past",
                                        tone = if (isFutureDay) BadgeTone.BRAND else BadgeTone.NEUTRAL
                                    )
                                }
                            }
                            items(dayEvents, key = { it.uniqueKey }) { entry ->
                                UnifiedTimelineCard(
                                    entry = entry,
                                    isFuture = entry.timestampMillis >= startOfToday,
                                    onToggleComplete = {
                                        when (entry.sourceKind) {
                                            "event" -> viewModel.toggleTimelineCompleted(entry.rawId, !entry.completed)
                                            "promise" -> viewModel.updatePromiseStatus(
                                                entry.rawId,
                                                if (entry.completed) PromiseStatus.ACTIVE else PromiseStatus.COMPLETED
                                            )
                                            "waiting" -> if (!entry.completed) viewModel.markWaitingReceived(entry.rawId)
                                        }
                                    },
                                    onDelete = if (entry.sourceKind == "event") {
                                        { viewModel.deleteTimelineEvent(entry.rawId) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddTimelineEventSheet(
            onDismiss = { showAddSheet = false },
            onSave = { title, summary, type, dateMillis, person ->
                viewModel.addTimelineEvent(title, summary, type, dateMillis, person)
                showAddSheet = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedTimelineCard(
    entry: UnifiedTimelineEntry,
    isFuture: Boolean,
    onToggleComplete: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val colors = LifeLoopThemeTokens.colors
    val timeText = remember(entry.timestampMillis) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(entry.timestampMillis))
    }

    LifeLoopCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = CircleShape,
                color = if (entry.completed) colors.success else colors.secondaryBackground,
                border = BorderStroke(
                    1.5.dp,
                    if (entry.completed) colors.success else if (isFuture) colors.primaryBrand else colors.mutedText
                ),
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleComplete)
            ) {
                if (entry.completed) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = LifeLoopIcons.Check,
                            contentDescription = "Completed",
                            tint = colors.onPrimaryBrand,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LifeLoopStatusBadge(
                        text = entry.badgeLabel,
                        tone = if (isFuture) BadgeTone.INFO else BadgeTone.NEUTRAL
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = colors.mutedText,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (entry.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (entry.completed) colors.mutedText else colors.primaryText
                )
                if (!entry.summary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entry.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                if (!entry.relatedPerson.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "With ${entry.relatedPerson}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }
            if (onDelete != null) {
                LifeLoopIconButton(
                    icon = LifeLoopIcons.Trash,
                    contentDescription = "Delete event",
                    onClick = onDelete,
                    tint = colors.mutedText
                )
            }
        }
    }
}

@Composable
private fun AddTimelineEventSheet(
    onDismiss: () -> Unit,
    onSave: (String, String?, TimelineEventType, Long, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var person by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TimelineEventType.MILESTONE) }
    var dateMillis by remember { mutableStateOf(System.currentTimeMillis() + 86_400_000L) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Add Timeline Event",
        subtitle = "Record a milestone, follow-up, or key commitment date.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Title",
            placeholder = "e.g., Architecture review sync",
            isError = errorText != null,
            supportingText = errorText,
            testTag = "timeline_title_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopDropdownField(
            label = "Event type",
            selectedValue = type,
            options = TimelineEventType.entries,
            optionLabel = { it.label },
            onOptionSelected = { type = it }
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopDatePickerField(
            label = "Date",
            selectedDateMillis = dateMillis,
            onDateSelected = { dateMillis = it }
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = person,
            onValueChange = { person = it },
            label = "Related person (optional)",
            placeholder = "e.g., Elena"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = summary,
            onValueChange = { summary = it },
            label = "Summary (optional)",
            placeholder = "Key outcome or agenda",
            singleLine = false,
            minLines = 2,
            maxLines = 4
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
                text = "Save event",
                onClick = {
                    if (title.trim().isEmpty()) {
                        errorText = "Event title is required."
                    } else {
                        onSave(
                            title,
                            summary.takeIf { it.isNotBlank() },
                            type,
                            dateMillis,
                            person.takeIf { it.isNotBlank() }
                        )
                    }
                },
                testTag = "timeline_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun startOfDayMillis(now: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}
