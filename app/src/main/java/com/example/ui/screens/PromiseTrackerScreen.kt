package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.PromiseDirection
import com.example.data.PromiseItem
import com.example.data.PromisePriority
import com.example.data.PromiseStatus
import com.example.data.RecurrenceRule
import com.example.data.UiState
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopBottomSheet
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopDatePickerField
import com.example.ui.components.LifeLoopDropdownField
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopGhostButton
import com.example.ui.components.LifeLoopIconButton
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopSearchBar
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopSegmentedControl
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.components.LifeLoopTabs
import com.example.ui.components.LifeLoopTextField
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import com.example.viewmodel.LifeLoopViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DirectionFilter(val label: String) {
    ALL("All"),
    MADE_BY_ME("Made by me"),
    MADE_TO_ME("Made to me")
}

private enum class PromiseStatusTab(val label: String) {
    OPEN("Open"),
    OVERDUE("Overdue"),
    COMPLETED("Completed"),
    DEFERRED("Deferred"),
    CANCELLED("Cancelled")
}

@Composable
fun PromiseTrackerScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val promisesState by viewModel.promisesState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var directionFilter by remember { mutableStateOf(DirectionFilter.ALL) }
    var statusTab by remember { mutableStateOf(PromiseStatusTab.OPEN) }
    var editingPromise by remember { mutableStateOf<PromiseItem?>(null) }
    var logFollowUpFor by remember { mutableStateOf<PromiseItem?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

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
                            text = "Promise Tracker",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Commitments grouped by person with amounts, reminders, and follow-up logs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    LifeLoopPrimaryButton(
                        text = "New promise",
                        onClick = { showCreateSheet = true },
                        leadingIcon = LifeLoopIcons.Plus,
                        testTag = "promise_add_button"
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LifeLoopSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Filter by person, amount, or commitment...",
                        testTag = "promise_search_bar"
                    )
                    LifeLoopSegmentedControl(
                        options = DirectionFilter.entries,
                        selectedOption = directionFilter,
                        optionLabel = { it.label },
                        onOptionSelected = { directionFilter = it },
                        testTagPrefix = "promise_direction_segment"
                    )
                    LifeLoopTabs(
                        tabs = PromiseStatusTab.entries,
                        selectedTab = statusTab,
                        tabLabel = { it.label },
                        onTabSelected = { statusTab = it },
                        testTagPrefix = "promise_status_tab"
                    )
                }
            }

            when (val state = promisesState) {
                is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 4) }
                is UiState.Error -> item {
                    LifeLoopErrorState(
                        title = "Unable to load commitments",
                        message = state.message
                    )
                }
                is UiState.Success -> {
                    val now = System.currentTimeMillis()
                    val filtered = state.data.filter { item ->
                        val matchesDirection = when (directionFilter) {
                            DirectionFilter.ALL -> true
                            DirectionFilter.MADE_BY_ME -> item.directionEnum == PromiseDirection.MADE_BY_ME
                            DirectionFilter.MADE_TO_ME -> item.directionEnum == PromiseDirection.MADE_TO_ME
                        }
                        val matchesStatus = when (statusTab) {
                            PromiseStatusTab.OPEN -> item.statusEnum == PromiseStatus.ACTIVE || item.statusEnum == PromiseStatus.OVERDUE
                            PromiseStatusTab.OVERDUE -> item.isEffectivelyOverdue(now)
                            PromiseStatusTab.COMPLETED -> item.statusEnum == PromiseStatus.COMPLETED
                            PromiseStatusTab.DEFERRED -> item.statusEnum == PromiseStatus.DEFERRED
                            PromiseStatusTab.CANCELLED -> item.statusEnum == PromiseStatus.CANCELLED
                        }
                        val matchesSearch = searchQuery.isBlank() ||
                            item.title.contains(searchQuery, ignoreCase = true) ||
                            item.personName.contains(searchQuery, ignoreCase = true) ||
                            item.amountText.orEmpty().contains(searchQuery, ignoreCase = true)
                        matchesDirection && matchesStatus && matchesSearch
                    }

                    if (filtered.isEmpty()) {
                        item {
                            LifeLoopEmptyState(
                                icon = LifeLoopIcons.CheckCircle,
                                title = "No commitments in ${statusTab.label.lowercase(Locale.getDefault())}",
                                description = "Every promise you keep or hold someone to stays organized by person here.",
                                actionLabel = "Add commitment",
                                onAction = { showCreateSheet = true },
                                testTag = "promise_empty_add"
                            )
                        }
                    } else {
                        val grouped = filtered.groupBy { it.personName.ifBlank { "General" } }
                        grouped.forEach { (person, personPromises) ->
                            item(key = "header_$person") {
                                PersonGroupHeader(
                                    personName = person,
                                    count = personPromises.size
                                )
                            }
                            items(personPromises, key = { it.id }) { promise ->
                                PromiseItemCard(
                                    promise = promise,
                                    now = now,
                                    onComplete = { viewModel.updatePromiseStatus(promise.id, PromiseStatus.COMPLETED) },
                                    onCancel = { viewModel.updatePromiseStatus(promise.id, PromiseStatus.CANCELLED) },
                                    onDefer = { viewModel.updatePromiseStatus(promise.id, PromiseStatus.DEFERRED) },
                                    onActivate = { viewModel.updatePromiseStatus(promise.id, PromiseStatus.ACTIVE) },
                                    onEdit = { editingPromise = promise },
                                    onLogFollowUp = { logFollowUpFor = promise },
                                    onDraftFollowUp = { viewModel.openFollowUpForItem("promise:${promise.id}") },
                                    onDelete = { viewModel.deletePromise(promise.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        PromiseEditorSheet(
            existing = null,
            onDismiss = { showCreateSheet = false },
            onSave = { title, person, direction, dueMillis, priority, context, amountText, reminderMillis, recurrence ->
                viewModel.addPromise(
                    title = title,
                    personName = person,
                    direction = direction,
                    dueDateMillis = dueMillis,
                    priority = priority,
                    contextText = context,
                    amountText = amountText,
                    reminderMillis = reminderMillis,
                    recurrence = recurrence
                )
                showCreateSheet = false
            }
        )
    }

    editingPromise?.let { promise ->
        PromiseEditorSheet(
            existing = promise,
            onDismiss = { editingPromise = null },
            onSave = { title, person, direction, dueMillis, priority, context, amountText, reminderMillis, recurrence ->
                viewModel.updatePromiseDetails(
                    promiseId = promise.id,
                    title = title,
                    personName = person,
                    direction = direction,
                    dueDateMillis = dueMillis,
                    priority = priority,
                    status = promise.statusEnum,
                    contextText = context,
                    amountText = amountText,
                    reminderMillis = reminderMillis,
                    recurrence = recurrence
                )
                editingPromise = null
            }
        )
    }

    logFollowUpFor?.let { promise ->
        LogFollowUpSheet(
            subjectTitle = promise.title,
            onDismiss = { logFollowUpFor = null },
            onConfirm = { note ->
                viewModel.logPromiseFollowUp(promise.id, promise.followUpHistory, note)
                logFollowUpFor = null
            }
        )
    }
}

@Composable
private fun PersonGroupHeader(
    personName: String,
    count: Int
) {
    val colors = LifeLoopThemeTokens.colors
    val initials = personName.trim()
        .split(" ")
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "P" }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.primaryBrand.copy(alpha = 0.14f))
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall,
                color = colors.primaryBrand
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = personName,
            style = MaterialTheme.typography.titleSmall,
            color = colors.primaryText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = colors.mutedText
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromiseItemCard(
    promise: PromiseItem,
    now: Long,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onDefer: () -> Unit,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onLogFollowUp: () -> Unit,
    onDraftFollowUp: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val isTerminal = promise.isTerminal()
    val isCompleted = promise.statusEnum == PromiseStatus.COMPLETED
    val isCancelled = promise.statusEnum == PromiseStatus.CANCELLED
    val isOverdue = promise.isEffectivelyOverdue(now)

    val dueText = remember(promise.dueDateMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(promise.dueDateMillis))
    }

    LifeLoopCard {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LifeLoopStatusBadge(
                        text = promise.directionEnum.label,
                        tone = BadgeTone.NEUTRAL
                    )
                    LifeLoopStatusBadge(
                        text = promise.priorityEnum.label,
                        tone = when (promise.priorityEnum) {
                            PromisePriority.HIGH -> BadgeTone.WARNING
                            PromisePriority.MEDIUM -> BadgeTone.INFO
                            PromisePriority.LOW -> BadgeTone.NEUTRAL
                        }
                    )
                    if (!promise.amountText.isNullOrBlank()) {
                        LifeLoopStatusBadge(text = promise.amountText, tone = BadgeTone.BRAND)
                    }
                    if (isOverdue) {
                        LifeLoopStatusBadge(text = "Overdue", tone = BadgeTone.ERROR, showDot = true)
                    } else if (isCompleted) {
                        LifeLoopStatusBadge(text = "Completed", tone = BadgeTone.SUCCESS)
                    } else if (isCancelled) {
                        LifeLoopStatusBadge(text = "Cancelled", tone = BadgeTone.NEUTRAL)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = promise.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (isTerminal) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isTerminal) colors.mutedText else colors.primaryText
                )
                if (!promise.context.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = promise.context,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val recurSuffix = if (promise.recurrenceEnum != RecurrenceRule.NONE) " · ${promise.recurrenceEnum.label}" else ""
                Text(
                    text = "Due $dueText$recurSuffix",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = if (isOverdue) colors.error else colors.mutedText
                )
                if (promise.followUpHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Follow-ups (${promise.followUpHistory.size}): ${promise.followUpHistory.last()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
            }
            Box {
                LifeLoopIconButton(
                    icon = LifeLoopIcons.MoreVertical,
                    contentDescription = "Commitment options",
                    onClick = { menuExpanded = true }
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(colors.elevatedSurface)
                ) {
                    if (!isTerminal) {
                        DropdownMenuItem(
                            text = { Text("Mark Completed", color = colors.success) },
                            onClick = { menuExpanded = false; onComplete() }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit Details", color = colors.primaryText) },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Log Follow-Up", color = colors.primaryText) },
                            onClick = { menuExpanded = false; onLogFollowUp() }
                        )
                        if (promise.statusEnum != PromiseStatus.DEFERRED) {
                            DropdownMenuItem(
                                text = { Text("Defer", color = colors.secondaryText) },
                                onClick = { menuExpanded = false; onDefer() }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Reactivate", color = colors.primaryBrand) },
                                onClick = { menuExpanded = false; onActivate() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Cancel Commitment", color = colors.warning) },
                            onClick = { menuExpanded = false; onCancel() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Reopen as Active", color = colors.primaryBrand) },
                            onClick = { menuExpanded = false; onActivate() }
                        )
                    }
                    HorizontalDivider(color = colors.divider)
                    DropdownMenuItem(
                        text = { Text("Delete", color = colors.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
        if (!isTerminal) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LifeLoopGhostButton(
                    text = "Done",
                    onClick = onComplete,
                    leadingIcon = LifeLoopIcons.Check
                )
                LifeLoopGhostButton(
                    text = "Draft Follow-Up",
                    onClick = onDraftFollowUp,
                    leadingIcon = LifeLoopIcons.MessageSquare
                )
                LifeLoopGhostButton(
                    text = "Log note",
                    onClick = onLogFollowUp,
                    leadingIcon = LifeLoopIcons.Edit
                )
            }
        }
    }
}

@Composable
private fun PromiseEditorSheet(
    existing: PromiseItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, PromiseDirection, Long, PromisePriority, String?, String?, Long?, RecurrenceRule) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var person by remember { mutableStateOf(existing?.personName.orEmpty()) }
    var direction by remember { mutableStateOf(existing?.directionEnum ?: PromiseDirection.MADE_BY_ME) }
    var priority by remember { mutableStateOf(existing?.priorityEnum ?: PromisePriority.MEDIUM) }
    var dueMillis by remember {
        mutableStateOf(existing?.dueDateMillis?.takeIf { it > 0L } ?: (System.currentTimeMillis() + 3L * 86_400_000L))
    }
    var amountText by remember { mutableStateOf(existing?.amountText.orEmpty()) }
    var recurrence by remember { mutableStateOf(existing?.recurrenceEnum ?: RecurrenceRule.NONE) }
    var enableReminder by remember { mutableStateOf(existing?.reminderMillis != null || existing == null) }
    var contextText by remember { mutableStateOf(existing?.context.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = if (existing == null) "New Commitment" else "Edit Commitment",
        subtitle = "Keep promises clear with an owner, amount, reminder, and target date.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Commitment",
            placeholder = "e.g., Share Q4 hiring plan",
            isError = errorText != null && title.isBlank(),
            testTag = "promise_title_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = person,
            onValueChange = { person = it; errorText = null },
            label = "Person",
            placeholder = "e.g., Maya Chen",
            isError = errorText != null && person.isBlank(),
            testTag = "promise_person_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = "Amount / Value (optional)",
            placeholder = "e.g., INR 2,500 or 3 deliverables"
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopDropdownField(
                label = "Direction",
                selectedValue = direction,
                options = PromiseDirection.entries,
                optionLabel = { it.label },
                onOptionSelected = { direction = it },
                modifier = Modifier.weight(1f)
            )
            LifeLoopDropdownField(
                label = "Priority",
                selectedValue = priority,
                options = PromisePriority.entries,
                optionLabel = { it.label },
                onOptionSelected = { priority = it },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopDatePickerField(
                label = "Deadline",
                selectedDateMillis = dueMillis,
                onDateSelected = { dueMillis = it },
                modifier = Modifier.weight(1f)
            )
            LifeLoopDropdownField(
                label = "Recurrence",
                selectedValue = recurrence,
                options = RecurrenceRule.entries,
                optionLabel = { it.label },
                onOptionSelected = { recurrence = it },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Schedule reminder before deadline",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = enableReminder,
                onCheckedChange = { enableReminder = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onPrimaryBrand,
                    checkedTrackColor = colors.primaryBrand
                )
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopTextField(
            value = contextText,
            onValueChange = { contextText = it },
            label = "Context (optional)",
            placeholder = "Meeting notes or acceptance criteria",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )
        if (!errorText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
        }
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
                text = if (existing == null) "Save promise" else "Update",
                onClick = {
                    if (title.trim().isEmpty() || person.trim().isEmpty()) {
                        errorText = "Commitment title and person are required."
                    } else {
                        val reminderMillis = if (enableReminder) dueMillis else null
                        onSave(
                            title,
                            person,
                            direction,
                            dueMillis,
                            priority,
                            contextText.takeIf { it.isNotBlank() },
                            amountText.takeIf { it.isNotBlank() },
                            reminderMillis,
                            recurrence
                        )
                    }
                },
                testTag = "promise_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun LogFollowUpSheet(
    subjectTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember { mutableStateOf("Sent polite check-in") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Log Follow-Up",
        subtitle = subjectTitle,
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = note,
            onValueChange = { note = it; errorText = null },
            label = "What did you follow up with?",
            isError = errorText != null,
            supportingText = errorText
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LifeLoopSecondaryButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            LifeLoopPrimaryButton(
                text = "Log entry",
                onClick = {
                    if (note.trim().isEmpty()) errorText = "Enter a short note."
                    else onConfirm(note)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
