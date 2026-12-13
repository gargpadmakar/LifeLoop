package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.RecurrenceRule
import com.example.data.UiState
import com.example.data.WaitingCategory
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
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

private enum class WaitingTab(val label: String) {
    PENDING("Pending"),
    RECEIVED("Received")
}

@Composable
fun WaitingForScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val waitingState by viewModel.waitingState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(WaitingTab.PENDING) }
    var categoryFilter by remember { mutableStateOf<WaitingCategory?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<WaitingItem?>(null) }
    var logFollowUpFor by remember { mutableStateOf<WaitingItem?>(null) }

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
                            text = "Waiting For",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Track deliveries, refunds, bank tickets, repairs, and replies.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    LifeLoopPrimaryButton(
                        text = "Add item",
                        onClick = { showCreateSheet = true },
                        leadingIcon = LifeLoopIcons.Plus,
                        testTag = "waiting_add_button"
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LifeLoopSegmentedControl(
                        options = WaitingTab.entries,
                        selectedOption = selectedTab,
                        optionLabel = { it.label },
                        onOptionSelected = { selectedTab = it },
                        testTagPrefix = "waiting_tab"
                    )
                    val categories: List<WaitingCategory?> = listOf(null) + WaitingCategory.entries
                    LifeLoopTabs(
                        tabs = categories,
                        selectedTab = categoryFilter,
                        tabLabel = { it?.label ?: "All" },
                        onTabSelected = { categoryFilter = it },
                        testTagPrefix = "waiting_category_tab"
                    )
                }
            }

            when (val state = waitingState) {
                is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 3) }
                is UiState.Error -> item {
                    LifeLoopErrorState(
                        title = "Unable to load Waiting For items",
                        message = state.message
                    )
                }
                is UiState.Success -> {
                    val now = System.currentTimeMillis()
                    val filtered = state.data.filter { item ->
                        val matchesTab = when (selectedTab) {
                            WaitingTab.PENDING -> item.statusEnum != WaitingStatus.RECEIVED
                            WaitingTab.RECEIVED -> item.statusEnum == WaitingStatus.RECEIVED
                        }
                        val matchesCat = categoryFilter == null || item.categoryEnum == categoryFilter
                        matchesTab && matchesCat
                    }

                    if (filtered.isEmpty()) {
                        item {
                            LifeLoopEmptyState(
                                icon = LifeLoopIcons.Clock,
                                title = if (selectedTab == WaitingTab.PENDING) "No pending items" else "No received items yet",
                                description = "Keep track of deliveries, refunds, complaints, documents, or approvals you are waiting on.",
                                actionLabel = "Add waiting item",
                                onAction = { showCreateSheet = true },
                                testTag = "waiting_empty_add"
                            )
                        }
                    } else {
                        itemsIndexed(filtered, key = { _, it -> it.id }) { idx, item ->
                            WaitingTimelineRow(
                                item = item,
                                isLast = idx == filtered.lastIndex,
                                now = now,
                                onEdit = { editingItem = item },
                                onFollowUp = { logFollowUpFor = item },
                                onDraftFollowUp = { viewModel.openFollowUpForItem("waiting:${item.id}") },
                                onMarkReceived = { viewModel.markWaitingReceived(item.id) },
                                onDelete = { viewModel.deleteWaitingItem(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        WaitingEditorSheet(
            existing = null,
            onDismiss = { showCreateSheet = false },
            onSave = { title, owner, expectedMillis, category, notes, nextAction, recurrence ->
                viewModel.addWaitingItem(
                    title = title,
                    ownerName = owner,
                    expectedDateMillis = expectedMillis,
                    notes = notes,
                    category = category,
                    nextAction = nextAction,
                    reminderMillis = expectedMillis,
                    recurrence = recurrence
                )
                showCreateSheet = false
            }
        )
    }

    editingItem?.let { item ->
        WaitingEditorSheet(
            existing = item,
            onDismiss = { editingItem = null },
            onSave = { title, owner, expectedMillis, category, notes, nextAction, recurrence ->
                viewModel.updateWaitingDetails(
                    waitingId = item.id,
                    title = title,
                    ownerName = owner,
                    expectedDateMillis = expectedMillis,
                    category = category,
                    notes = notes,
                    nextAction = nextAction,
                    reminderMillis = expectedMillis,
                    recurrence = recurrence
                )
                editingItem = null
            }
        )
    }

    logFollowUpFor?.let { item ->
        LogFollowUpSheet(
            subjectTitle = item.title,
            onDismiss = { logFollowUpFor = null },
            onConfirm = { note ->
                viewModel.recordWaitingFollowUp(item.id, item.followUpHistory, note)
                logFollowUpFor = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaitingTimelineRow(
    item: WaitingItem,
    isLast: Boolean,
    now: Long,
    onEdit: () -> Unit,
    onFollowUp: () -> Unit,
    onDraftFollowUp: () -> Unit,
    onMarkReceived: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val isReceived = item.statusEnum == WaitingStatus.RECEIVED
    val isOverdue = item.isEffectivelyOverdue(now)
    val expectedLabel = remember(item.expectedDateMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(item.expectedDateMillis))
    }
    val followedLabel = remember(item.lastFollowedUpMillis) {
        item.lastFollowedUpMillis?.let {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(it))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
        ) {
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isReceived -> colors.success
                            isOverdue -> colors.error
                            item.statusEnum == WaitingStatus.FOLLOWED_UP -> colors.info
                            else -> colors.warning
                        }
                    )
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .background(colors.divider)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        LifeLoopCard(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LifeLoopStatusBadge(
                        text = if (isOverdue) "Overdue" else item.statusEnum.label,
                        tone = when {
                            isReceived -> BadgeTone.SUCCESS
                            isOverdue -> BadgeTone.ERROR
                            item.statusEnum == WaitingStatus.FOLLOWED_UP -> BadgeTone.INFO
                            else -> BadgeTone.WARNING
                        },
                        showDot = isOverdue
                    )
                    LifeLoopStatusBadge(
                        text = item.categoryEnum.label,
                        tone = BadgeTone.NEUTRAL
                    )
                }
                Box {
                    LifeLoopIconButton(
                        icon = LifeLoopIcons.MoreVertical,
                        contentDescription = "Waiting item actions",
                        onClick = { menuExpanded = true },
                        tint = colors.mutedText
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(colors.elevatedSurface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Details", color = colors.primaryText) },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        if (!isReceived) {
                            DropdownMenuItem(
                                text = { Text("Log Follow-Up", color = colors.primaryText) },
                                onClick = { menuExpanded = false; onFollowUp() }
                            )
                            DropdownMenuItem(
                                text = { Text("Draft Message", color = colors.primaryBrand) },
                                onClick = { menuExpanded = false; onDraftFollowUp() }
                            )
                            DropdownMenuItem(
                                text = { Text("Mark Received", color = colors.success) },
                                onClick = { menuExpanded = false; onMarkReceived() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = colors.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Owner: ${item.ownerName} · Expected $expectedLabel",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = if (isOverdue) colors.error else colors.secondaryText
            )
            if (!item.nextAction.isNullOrBlank() && !isReceived) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Next step: ${item.nextAction}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primaryBrand
                )
            }
            if (followedLabel != null || item.followUpHistory.isNotEmpty()) {
                val latest = item.followUpHistory.lastOrNull() ?: "Followed up on $followedLabel"
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "History (${item.followUpHistory.size}): $latest",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.mutedText
                )
            }
            if (!item.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
            if (!isReceived) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LifeLoopSecondaryButton(
                        text = "Draft Nudge",
                        onClick = onDraftFollowUp,
                        leadingIcon = LifeLoopIcons.MessageSquare
                    )
                    LifeLoopGhostButton(
                        text = "Log",
                        onClick = onFollowUp,
                        leadingIcon = LifeLoopIcons.Send
                    )
                    LifeLoopGhostButton(
                        text = "Received",
                        onClick = onMarkReceived,
                        leadingIcon = LifeLoopIcons.Check
                    )
                }
            }
        }
    }
}

@Composable
private fun WaitingEditorSheet(
    existing: WaitingItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, WaitingCategory, String?, String?, RecurrenceRule) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var owner by remember { mutableStateOf(existing?.ownerName.orEmpty()) }
    var category by remember { mutableStateOf(existing?.categoryEnum ?: WaitingCategory.OTHER) }
    var expectedMillis by remember {
        mutableStateOf(existing?.expectedDateMillis?.takeIf { it > 0L } ?: (System.currentTimeMillis() + 4L * 86_400_000L))
    }
    var nextAction by remember { mutableStateOf(existing?.nextAction.orEmpty()) }
    var recurrence by remember { mutableStateOf(existing?.recurrenceEnum ?: RecurrenceRule.NONE) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = if (existing == null) "Add Waiting For Item" else "Edit Waiting For Item",
        subtitle = "Track what you expect from someone, category, and suggested next step.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Deliverable, refund, or reply",
            placeholder = "e.g., Amazon refund #408-192",
            isError = errorText != null && title.isBlank(),
            testTag = "waiting_title_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = owner,
            onValueChange = { owner = it; errorText = null },
            label = "Person or organization",
            placeholder = "e.g., HDFC Bank Support, Legal Team",
            isError = errorText != null && owner.isBlank(),
            testTag = "waiting_owner_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopDropdownField(
                label = "Category",
                selectedValue = category,
                options = WaitingCategory.entries,
                optionLabel = { it.label },
                onOptionSelected = {
                    category = it
                    if (nextAction.isBlank()) nextAction = it.defaultNextAction
                },
                modifier = Modifier.weight(1f)
            )
            LifeLoopDropdownField(
                label = "Check-in cadence",
                selectedValue = recurrence,
                options = RecurrenceRule.entries,
                optionLabel = { it.label },
                onOptionSelected = { recurrence = it },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopDatePickerField(
            label = "Expected completion date",
            selectedDateMillis = expectedMillis,
            onDateSelected = { expectedMillis = it }
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = nextAction,
            onValueChange = { nextAction = it },
            label = "Suggested next action",
            placeholder = category.defaultNextAction
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes / reference ID (optional)",
            placeholder = "Ticket number, tracking link, or details",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )
        if (!errorText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = LifeLoopThemeTokens.colors.error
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
                text = if (existing == null) "Save item" else "Update",
                onClick = {
                    if (title.trim().isEmpty() || owner.trim().isEmpty()) {
                        errorText = "Deliverable and owner are required."
                    } else {
                        onSave(
                            title,
                            owner,
                            expectedMillis,
                            category,
                            notes.takeIf { it.isNotBlank() },
                            nextAction.takeIf { it.isNotBlank() },
                            recurrence
                        )
                    }
                },
                testTag = "waiting_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
