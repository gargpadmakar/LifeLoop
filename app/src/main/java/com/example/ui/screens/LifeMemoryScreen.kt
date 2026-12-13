package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LifeMemory
import com.example.data.UiState
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopBottomSheet
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopGhostButton
import com.example.ui.components.LifeLoopIconButton
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopSearchBar
import com.example.ui.components.LifeLoopSecondaryButton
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

@Composable
fun LifeMemoryScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val memoryAnswerState by viewModel.memoryAnswerState.collectAsStateWithLifecycle()
    val aiConsent by viewModel.aiConsentEnabled.collectAsStateWithLifecycle()

    var askQuery by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedMemory by remember { mutableStateOf<LifeMemory?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

    val sampleQuestions = listOf(
        "What am I waiting for?",
        "Which activities are overdue?",
        "Who owes me money?",
        "When did I last service my car?"
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 1140.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = if (windowSize == LifeLoopWindowSize.COMPACT) 16.dp else 28.dp,
                    vertical = 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Life Memory",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Searchable personal knowledge and grounded Q&A across your saved history.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        LifeLoopPrimaryButton(
                            text = "Add note",
                            onClick = { showCreateSheet = true },
                            leadingIcon = LifeLoopIcons.Plus,
                            testTag = "memory_add_button"
                        )
                    }
                }

                // Natural-Language Memory Q&A Card
                item {
                    LifeLoopCard(elevated = true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Ask Life Memory",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LifeLoopStatusBadge(
                                text = if (aiConsent) "Grounded AI + History" else "Offline Search Mode",
                                tone = if (aiConsent) BadgeTone.BRAND else BadgeTone.NEUTRAL
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ask in English, Hindi, or Hinglish. Answers cite only your saved records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            sampleQuestions.forEach { q ->
                                Surface(
                                    shape = RoundedCornerShape(LifeLoopThemeTokens.radius.sm),
                                    color = colors.secondaryBackground,
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(LifeLoopThemeTokens.radius.sm))
                                        .clickable {
                                            askQuery = q
                                            viewModel.askLifeMemory(q)
                                        }
                                ) {
                                    Text(
                                        text = q,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LifeLoopTextField(
                            value = askQuery,
                            onValueChange = { askQuery = it },
                            label = "Ask a question about your history",
                            placeholder = "e.g., Maine Rahul ko kya promise kiya tha?",
                            testTag = "memory_ask_input"
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LifeLoopPrimaryButton(
                                text = "Ask Memory",
                                leadingIcon = LifeLoopIcons.Sparkles,
                                loading = memoryAnswerState is UiState.Loading,
                                enabled = askQuery.isNotBlank(),
                                onClick = { viewModel.askLifeMemory(askQuery) },
                                testTag = "memory_ask_button",
                                modifier = Modifier.weight(1f)
                            )
                            if (memoryAnswerState != null) {
                                LifeLoopSecondaryButton(
                                    text = "Clear",
                                    onClick = {
                                        askQuery = ""
                                        viewModel.clearMemoryAnswer()
                                    }
                                )
                            }
                        }

                        when (val ansState = memoryAnswerState) {
                            is UiState.Loading -> {
                                Spacer(modifier = Modifier.height(12.dp))
                                LifeLoopLoadingSkeleton(itemCount = 2)
                            }
                            is UiState.Error -> {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = ansState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error
                                )
                            }
                            is UiState.Success -> {
                                val res = ansState.data
                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = colors.divider)
                                Spacer(modifier = Modifier.height(12.dp))
                                LifeLoopStatusBadge(
                                    text = if (res.foundMatch) "Matched Saved Records" else "No Match Found",
                                    tone = if (res.foundMatch) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = res.answer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.primaryText
                                )
                                if (res.citations.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Source Records (${res.citations.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.secondaryText
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        res.citations.forEach { cite ->
                                            Surface(
                                                shape = RoundedCornerShape(LifeLoopThemeTokens.radius.sm),
                                                color = colors.secondaryBackground,
                                                border = BorderStroke(1.dp, colors.border),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Box(modifier = Modifier.weight(1f)) {
                                                            LifeLoopStatusBadge(text = cite.sourceKind, tone = BadgeTone.INFO)
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = cite.dateLabel,
                                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                                            color = colors.mutedText
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = cite.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = colors.primaryText
                                                    )
                                                    if (cite.snippet.isNotBlank()) {
                                                        Text(
                                                            text = cite.snippet,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = colors.secondaryText
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (!res.followUpTip.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = res.followUpTip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText
                                    )
                                }
                            }
                            null -> Unit
                        }
                    }
                }

                item {
                    LifeLoopSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Filter saved notes, tags, or sources...",
                        testTag = "memory_search_bar"
                    )
                }

                when (val state = memoriesState) {
                    is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 4) }
                    is UiState.Error -> item {
                        LifeLoopErrorState(
                            title = "Unable to load Life Memory",
                            message = state.message
                        )
                    }
                    is UiState.Success -> {
                        val allTags = state.data.flatMap { it.tags }.distinct().take(6)
                        val filterTabs = listOf("All", "Pinned") + allTags
                        item {
                            LifeLoopTabs(
                                tabs = filterTabs,
                                selectedTab = if (selectedFilter in filterTabs) selectedFilter else "All",
                                tabLabel = { it },
                                onTabSelected = { selectedFilter = it },
                                testTagPrefix = "memory_filter_tab"
                            )
                        }

                        val filtered = state.data.filter { mem ->
                            val matchesTab = when (selectedFilter) {
                                "All" -> true
                                "Pinned" -> mem.pinned
                                else -> mem.tags.any { it.equals(selectedFilter, ignoreCase = true) }
                            }
                            val matchesSearch = searchQuery.isBlank() ||
                                mem.title.contains(searchQuery, ignoreCase = true) ||
                                mem.content.contains(searchQuery, ignoreCase = true) ||
                                mem.sourceLabel.contains(searchQuery, ignoreCase = true) ||
                                mem.tags.any { it.contains(searchQuery, ignoreCase = true) }
                            matchesTab && matchesSearch
                        }.sortedByDescending { it.pinned }

                        if (filtered.isEmpty()) {
                            item {
                                LifeLoopEmptyState(
                                    icon = if (searchQuery.isNotBlank()) LifeLoopIcons.Search else LifeLoopIcons.BookOpen,
                                    title = if (searchQuery.isNotBlank()) "No matching memories" else "Build your Life Memory",
                                    description = if (searchQuery.isNotBlank()) {
                                        "Try another keyword or clear your active filter."
                                    } else {
                                        "Save key decisions, receipts, car service logs, and reference notes with source context."
                                    },
                                    actionLabel = if (searchQuery.isNotBlank()) "Clear search" else "Create memory",
                                    onAction = {
                                        if (searchQuery.isNotBlank()) searchQuery = "" else showCreateSheet = true
                                    },
                                    testTag = "memory_empty_action"
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { memory ->
                                MemoryCard(
                                    memory = memory,
                                    onClick = { selectedMemory = memory },
                                    onTogglePin = { viewModel.toggleMemoryPinned(memory.id, !memory.pinned) },
                                    onDelete = {
                                        if (selectedMemory?.id == memory.id) selectedMemory = null
                                        viewModel.deleteMemory(memory.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (windowSize == LifeLoopWindowSize.EXPANDED && selectedMemory != null) {
                val mem = selectedMemory!!
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                        .background(colors.secondaryBackground)
                        .padding(24.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LifeLoopStatusBadge(text = mem.sourceLabel, tone = BadgeTone.INFO)
                        LifeLoopIconButton(
                            icon = LifeLoopIcons.Close,
                            contentDescription = "Close detail pane",
                            onClick = { selectedMemory = null }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = mem.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatMemoryDate(mem.recordedDateMillis),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = colors.divider)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = mem.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.primaryText
                    )
                }
            }
        }
    }

    if (windowSize != LifeLoopWindowSize.EXPANDED && selectedMemory != null) {
        val mem = selectedMemory!!
        LifeLoopBottomSheet(
            title = mem.title,
            subtitle = "${mem.sourceLabel} · ${formatMemoryDate(mem.recordedDateMillis)}",
            onDismiss = { selectedMemory = null }
        ) {
            Text(
                text = mem.content,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.primaryText
            )
            if (mem.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                MemoryTagRow(tags = mem.tags)
            }
        }
    }

    if (showCreateSheet) {
        AddMemorySheet(
            onDismiss = { showCreateSheet = false },
            onSave = { title, content, source, tagsRaw ->
                viewModel.addMemory(title, content, source, tagsRaw, pinned = false)
                showCreateSheet = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryTagRow(tags: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { tag ->
            LifeLoopStatusBadge(text = "#$tag", tone = BadgeTone.NEUTRAL)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryCard(
    memory: LifeMemory,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    LifeLoopCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                LifeLoopStatusBadge(text = memory.sourceLabel, tone = BadgeTone.INFO)
                Text(
                    text = formatMemoryDate(memory.recordedDateMillis),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.mutedText,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            Row {
                LifeLoopIconButton(
                    icon = LifeLoopIcons.Bookmark,
                    contentDescription = if (memory.pinned) "Unpin memory" else "Pin memory",
                    onClick = onTogglePin,
                    tint = if (memory.pinned) colors.primaryBrand else colors.mutedText
                )
                LifeLoopIconButton(
                    icon = LifeLoopIcons.Trash,
                    contentDescription = "Delete memory",
                    onClick = onDelete,
                    tint = colors.mutedText
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = memory.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = memory.content,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
        if (memory.tags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            MemoryTagRow(tags = memory.tags)
        }
    }
}

@Composable
private fun AddMemorySheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var sourceLabel by remember { mutableStateOf("Personal Note") }
    var tagsRaw by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Save to Life Memory",
        subtitle = "Store durable insights, receipts, decisions, and references.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Title",
            placeholder = "e.g., Car service at Honda Auto",
            isError = errorText != null && title.isBlank(),
            testTag = "memory_title_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = content,
            onValueChange = { content = it; errorText = null },
            label = "Details",
            placeholder = "Capture the decision, key context, or takeaway",
            singleLine = false,
            minLines = 3,
            maxLines = 6,
            isError = errorText != null && content.isBlank(),
            testTag = "memory_content_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = sourceLabel,
            onValueChange = { sourceLabel = it },
            label = "Source",
            placeholder = "e.g., 1:1 Notes, Receipt, Service Log"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = tagsRaw,
            onValueChange = { tagsRaw = it },
            label = "Tags (comma separated)",
            placeholder = "e.g., car, warranty, family"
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
                text = "Save memory",
                onClick = {
                    if (title.trim().isEmpty() || content.trim().isEmpty()) {
                        errorText = "Title and details are required."
                    } else {
                        onSave(title, content, sourceLabel, tagsRaw)
                    }
                },
                testTag = "memory_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun formatMemoryDate(millis: Long): String {
    if (millis <= 0L) return "Today"
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
}
