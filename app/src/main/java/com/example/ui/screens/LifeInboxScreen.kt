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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.InboxAttachmentType
import com.example.data.InboxCategory
import com.example.data.InboxItem
import com.example.data.InboxStatus
import com.example.data.UiState
import com.example.data.WaitingCategory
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

private enum class InboxStatusFilter(val label: String) {
    ACTIVE("Unread & Open"),
    PROCESSED("Processed"),
    ARCHIVED("Archived")
}

@Composable
fun LifeInboxScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val inboxState by viewModel.inboxState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(InboxStatusFilter.ACTIVE) }
    var categoryFilter by remember { mutableStateOf<InboxCategory?>(null) }
    var promoteTarget by remember { mutableStateOf<Pair<InboxItem, String>?>(null) }
    var editingItem by remember { mutableStateOf<InboxItem?>(null) }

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
                            text = "Life Inbox",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Capture text, voice, screenshots, or PDFs — triage intentionally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    LifeLoopPrimaryButton(
                        text = "Smart Capture",
                        onClick = { viewModel.triggerQuickCapture() },
                        leadingIcon = LifeLoopIcons.Plus,
                        testTag = "inbox_capture_button"
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LifeLoopSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search captured notes or summaries...",
                        testTag = "inbox_search_bar"
                    )
                    LifeLoopSegmentedControl(
                        options = InboxStatusFilter.entries,
                        selectedOption = statusFilter,
                        optionLabel = { it.label },
                        onOptionSelected = { statusFilter = it },
                        testTagPrefix = "inbox_status_segment"
                    )
                    val categoryOptions: List<InboxCategory?> = listOf(null) + InboxCategory.entries
                    LifeLoopTabs(
                        tabs = categoryOptions,
                        selectedTab = categoryFilter,
                        tabLabel = { it?.label ?: "All" },
                        onTabSelected = { categoryFilter = it },
                        testTagPrefix = "inbox_category_tab"
                    )
                }
            }

            when (val state = inboxState) {
                is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 4) }
                is UiState.Error -> item {
                    LifeLoopErrorState(
                        title = "Unable to load Life Inbox",
                        message = state.message
                    )
                }
                is UiState.Success -> {
                    val filtered = state.data.filter { item ->
                        val matchesStatus = when (statusFilter) {
                            InboxStatusFilter.ACTIVE -> item.statusEnum == InboxStatus.UNREAD
                            InboxStatusFilter.PROCESSED -> item.statusEnum == InboxStatus.PROCESSED
                            InboxStatusFilter.ARCHIVED -> item.statusEnum == InboxStatus.ARCHIVED
                        }
                        val matchesCategory = categoryFilter == null || item.categoryEnum == categoryFilter
                        val matchesQuery = searchQuery.isBlank() ||
                            item.title.contains(searchQuery, ignoreCase = true) ||
                            item.notes.orEmpty().contains(searchQuery, ignoreCase = true) ||
                            item.extractedSummary.orEmpty().contains(searchQuery, ignoreCase = true)
                        matchesStatus && matchesCategory && matchesQuery
                    }

                    if (filtered.isEmpty()) {
                        item {
                            if (searchQuery.isNotBlank()) {
                                LifeLoopEmptyState(
                                    icon = LifeLoopIcons.Search,
                                    title = "No matching inbox items",
                                    description = "Try clearing your search filter or switching tabs.",
                                    actionLabel = "Clear search",
                                    onAction = { searchQuery = "" }
                                )
                            } else {
                                LifeLoopEmptyState(
                                    icon = LifeLoopIcons.Inbox,
                                    title = when (statusFilter) {
                                        InboxStatusFilter.ACTIVE -> "Inbox zero"
                                        InboxStatusFilter.PROCESSED -> "No processed items yet"
                                        InboxStatusFilter.ARCHIVED -> "Archive is clear"
                                    },
                                    description = "Capture voice notes, screenshots, PDFs, or text in English, Hindi, or Hinglish.",
                                    actionLabel = "Smart Capture",
                                    onAction = { viewModel.triggerQuickCapture() },
                                    testTag = "inbox_empty_capture"
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            InboxItemCard(
                                item = item,
                                onEdit = { editingItem = item },
                                onMarkProcessed = {
                                    viewModel.updateInboxStatus(item.id, InboxStatus.PROCESSED, item.categoryEnum)
                                },
                                onMarkUnread = {
                                    viewModel.updateInboxStatus(item.id, InboxStatus.UNREAD, item.categoryEnum)
                                },
                                onArchive = {
                                    viewModel.updateInboxStatus(item.id, InboxStatus.ARCHIVED, item.categoryEnum)
                                },
                                onPromotePromise = { promoteTarget = item to "promise" },
                                onPromoteWaiting = { promoteTarget = item to "waiting" },
                                onPromoteMemory = { viewModel.promoteInboxToMemory(item) },
                                onDelete = { viewModel.deleteInboxItem(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    promoteTarget?.let { (item, mode) ->
        PromoteInboxSheet(
            item = item,
            mode = mode,
            onDismiss = { promoteTarget = null },
            onConfirm = { personName, targetDate, waitingCategory ->
                if (mode == "promise") {
                    viewModel.promoteInboxToPromise(item, personName, targetDate)
                } else {
                    viewModel.promoteInboxToWaiting(item, personName, targetDate, waitingCategory)
                }
                promoteTarget = null
            }
        )
    }

    editingItem?.let { item ->
        EditInboxItemSheet(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { title, notes, category ->
                viewModel.updateInboxDetails(item.id, title, notes, category, item.statusEnum, item.extractedSummary)
                editingItem = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InboxItemCard(
    item: InboxItem,
    onEdit: () -> Unit,
    onMarkProcessed: () -> Unit,
    onMarkUnread: () -> Unit,
    onArchive: () -> Unit,
    onPromotePromise: () -> Unit,
    onPromoteWaiting: () -> Unit,
    onPromoteMemory: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val isUnread = item.statusEnum == InboxStatus.UNREAD
    val isArchived = item.statusEnum == InboxStatus.ARCHIVED

    val dateText = remember(item.createdAt) {
        item.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(it)
        } ?: "Just now"
    }

    LifeLoopCard(elevated = isUnread) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isUnread) colors.primaryBrand else colors.border)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LifeLoopStatusBadge(
                        text = item.categoryEnum.label,
                        tone = if (isUnread) BadgeTone.BRAND else BadgeTone.NEUTRAL
                    )
                    if (item.attachmentTypeEnum != InboxAttachmentType.NONE) {
                        LifeLoopStatusBadge(
                            text = item.attachmentTypeEnum.label,
                            tone = BadgeTone.INFO
                        )
                    }
                    Text(
                        text = "${item.sourceEnum.label} · $dateText",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = colors.mutedText,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isArchived) colors.mutedText else colors.primaryText
                )
                val bodyPreview = item.notes ?: item.extractedSummary
                if (!bodyPreview.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bodyPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                if (!item.attachmentLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Attachment: ${item.attachmentLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }
            Box {
                LifeLoopIconButton(
                    icon = LifeLoopIcons.MoreVertical,
                    contentDescription = "Inbox item actions",
                    onClick = { menuExpanded = true }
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
                    if (!isArchived) {
                        DropdownMenuItem(
                            text = { Text("Convert to Promise", color = colors.primaryText) },
                            onClick = { menuExpanded = false; onPromotePromise() }
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Waiting For", color = colors.primaryText) },
                            onClick = { menuExpanded = false; onPromoteWaiting() }
                        )
                        DropdownMenuItem(
                            text = { Text("Save to Life Memory", color = colors.primaryText) },
                            onClick = { menuExpanded = false; onPromoteMemory() }
                        )
                        if (isUnread) {
                            DropdownMenuItem(
                                text = { Text("Mark Processed", color = colors.primaryText) },
                                onClick = { menuExpanded = false; onMarkProcessed() }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Mark Unread", color = colors.primaryText) },
                                onClick = { menuExpanded = false; onMarkUnread() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Archive", color = colors.secondaryText) },
                            onClick = { menuExpanded = false; onArchive() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = colors.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
        if (!isArchived) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LifeLoopGhostButton(
                    text = "To Promise",
                    onClick = onPromotePromise,
                    leadingIcon = LifeLoopIcons.CheckCircle
                )
                LifeLoopGhostButton(
                    text = "To Waiting",
                    onClick = onPromoteWaiting,
                    leadingIcon = LifeLoopIcons.Clock
                )
                if (isUnread) {
                    LifeLoopGhostButton(
                        text = "Done",
                        onClick = onMarkProcessed,
                        leadingIcon = LifeLoopIcons.Check
                    )
                }
            }
        }
    }
}

@Composable
private fun PromoteInboxSheet(
    item: InboxItem,
    mode: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, WaitingCategory) -> Unit
) {
    var person by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(System.currentTimeMillis() + 3L * 86_400_000L) }
    var waitingCategory by remember { mutableStateOf(WaitingCategory.OTHER) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = if (mode == "promise") "Convert to Promise" else "Move to Waiting For",
        subtitle = item.title,
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = person,
            onValueChange = {
                person = it
                errorText = null
            },
            label = if (mode == "promise") "Person involved" else "Waiting on whom?",
            placeholder = "e.g., Clara, Legal Team",
            isError = errorText != null,
            supportingText = errorText
        )
        if (mode != "promise") {
            Spacer(modifier = Modifier.height(14.dp))
            LifeLoopDropdownField(
                label = "Waiting category",
                selectedValue = waitingCategory,
                options = WaitingCategory.entries,
                optionLabel = { it.label },
                onOptionSelected = { waitingCategory = it }
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        LifeLoopDatePickerField(
            label = if (mode == "promise") "Due date" else "Expected date",
            selectedDateMillis = dateMillis,
            onDateSelected = { dateMillis = it }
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
                text = if (mode == "promise") "Create Promise" else "Add to Waiting",
                onClick = {
                    if (person.trim().isEmpty()) {
                        errorText = "Please enter a person or team name."
                    } else {
                        onConfirm(person, dateMillis, waitingCategory)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EditInboxItemSheet(
    item: InboxItem,
    onDismiss: () -> Unit,
    onSave: (String, String?, InboxCategory) -> Unit
) {
    var title by remember { mutableStateOf(item.title) }
    var notes by remember { mutableStateOf(item.notes.orEmpty()) }
    var category by remember { mutableStateOf(item.categoryEnum) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Edit Inbox Item",
        subtitle = "Update title, notes, or triage category.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Title",
            isError = errorText != null,
            supportingText = errorText
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopDropdownField(
            label = "Category",
            selectedValue = category,
            options = InboxCategory.entries,
            optionLabel = { it.label },
            onOptionSelected = { category = it }
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes",
            singleLine = false,
            minLines = 2,
            maxLines = 5
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopSecondaryButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            LifeLoopPrimaryButton(
                text = "Update",
                onClick = {
                    if (title.trim().isEmpty()) errorText = "Title cannot be empty."
                    else onSave(title, notes.takeIf { it.isNotBlank() }, category)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
