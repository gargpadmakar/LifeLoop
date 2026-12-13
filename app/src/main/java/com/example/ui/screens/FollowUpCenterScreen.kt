package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.LifeLoopAiService
import com.example.data.PromiseItem
import com.example.data.UiState
import com.example.data.WaitingItem
import com.example.data.WaitingStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopSegmentedControl
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.components.LifeLoopTextField
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import com.example.viewmodel.LifeLoopViewModel

private enum class FollowUpLanguage(val label: String) {
    ENGLISH("English"),
    HINGLISH("Hinglish"),
    HINDI("Hindi")
}

private data class FollowUpCandidate(
    val key: String,
    val title: String,
    val personName: String,
    val kindLabel: String,
    val amountText: String?,
    val notes: String?,
    val dueMillis: Long,
    val isOverdue: Boolean,
    val isWaiting: Boolean,
    val rawId: String,
    val history: List<String>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FollowUpCenterScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val promisesState by viewModel.promisesState.collectAsStateWithLifecycle()
    val waitingState by viewModel.waitingState.collectAsStateWithLifecycle()
    val draftsState by viewModel.followUpDraftsState.collectAsStateWithLifecycle()
    val aiConsent by viewModel.aiConsentEnabled.collectAsStateWithLifecycle()
    val targetIdFromNav by viewModel.followUpTargetId.collectAsStateWithLifecycle()

    val promises = (promisesState as? UiState.Success)?.data.orEmpty()
    val waitingItems = (waitingState as? UiState.Success)?.data.orEmpty()
    val now = System.currentTimeMillis()

    val candidates = remember(promises, waitingItems) {
        val promiseCandidates = promises.filter { !it.isTerminal() }.map { p ->
            FollowUpCandidate(
                key = "promise:${p.id}",
                title = p.title,
                personName = p.personName,
                kindLabel = p.directionEnum.label,
                amountText = p.amountText,
                notes = p.context,
                dueMillis = p.dueDateMillis,
                isOverdue = p.isEffectivelyOverdue(now),
                isWaiting = false,
                rawId = p.id,
                history = p.followUpHistory
            )
        }
        val waitingCandidates = waitingItems.filter { it.statusEnum != WaitingStatus.RECEIVED }.map { w ->
            FollowUpCandidate(
                key = "waiting:${w.id}",
                title = w.title,
                personName = w.ownerName,
                kindLabel = "Waiting (${w.categoryEnum.label})",
                amountText = null,
                notes = w.notes,
                dueMillis = w.expectedDateMillis,
                isOverdue = w.isEffectivelyOverdue(now),
                isWaiting = true,
                rawId = w.id,
                history = w.followUpHistory
            )
        }
        (waitingCandidates + promiseCandidates).sortedWith(
            compareByDescending<FollowUpCandidate> { it.isOverdue }.thenBy { it.dueMillis }
        )
    }

    var selectedCandidateKey by remember { mutableStateOf<String?>(null) }
    var customSubject by remember { mutableStateOf("") }
    var customPerson by remember { mutableStateOf("") }
    var selectedLanguage by remember { mutableStateOf(FollowUpLanguage.ENGLISH) }
    var englishDraft by remember { mutableStateOf("") }
    var hindiDraft by remember { mutableStateOf("") }
    var hinglishDraft by remember { mutableStateOf("") }

    LaunchedEffect(targetIdFromNav, candidates) {
        if (targetIdFromNav != null) {
            val match = candidates.firstOrNull { it.key == targetIdFromNav }
            if (match != null) {
                selectedCandidateKey = match.key
                val offline = LifeLoopAiService.buildOfflineFollowUpDrafts(
                    match.title,
                    match.personName,
                    match.amountText,
                    match.isOverdue
                )
                englishDraft = offline.english
                hindiDraft = offline.hindi
                hinglishDraft = offline.hinglish
                viewModel.consumeFollowUpTarget()
            }
        } else if (selectedCandidateKey == null && candidates.isNotEmpty()) {
            val first = candidates.first()
            selectedCandidateKey = first.key
            val offline = LifeLoopAiService.buildOfflineFollowUpDrafts(
                first.title,
                first.personName,
                first.amountText,
                first.isOverdue
            )
            englishDraft = offline.english
            hindiDraft = offline.hindi
            hinglishDraft = offline.hinglish
        }
    }

    LaunchedEffect(draftsState) {
        val loaded = (draftsState as? UiState.Success)?.data
        if (loaded != null) {
            englishDraft = loaded.english
            hindiDraft = loaded.hindi
            hinglishDraft = loaded.hinglish
        }
    }

    val activeCandidate = candidates.firstOrNull { it.key == selectedCandidateKey }
    val activeDraftText = when (selectedLanguage) {
        FollowUpLanguage.ENGLISH -> englishDraft
        FollowUpLanguage.HINDI -> hindiDraft
        FollowUpLanguage.HINGLISH -> hinglishDraft
    }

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
                Column {
                    Text(
                        text = "Follow-Up Center",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Draft polite reminders in English, Hindi, or Hinglish. Review and share manually — nothing is ever sent automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            // Composer & Editor Card
            item {
                LifeLoopCard(elevated = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeCandidate?.title ?: "Custom Follow-Up",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = activeCandidate?.let { "${it.kindLabel} · ${it.personName}" }
                                    ?: "Draft a message for any pending reply or commitment",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        if (activeCandidate?.isOverdue == true) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LifeLoopStatusBadge(text = "Overdue", tone = BadgeTone.ERROR, showDot = true)
                        }
                    }

                    if (activeCandidate == null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LifeLoopTextField(
                            value = customPerson,
                            onValueChange = { customPerson = it },
                            label = "Recipient name",
                            placeholder = "e.g., Priya, Bank Support"
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LifeLoopTextField(
                            value = customSubject,
                            onValueChange = { customSubject = it },
                            label = "Topic",
                            placeholder = "e.g., Refund status for ticket #4812"
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    LifeLoopSegmentedControl(
                        options = FollowUpLanguage.entries,
                        selectedOption = selectedLanguage,
                        optionLabel = { it.label },
                        onOptionSelected = { selectedLanguage = it },
                        testTagPrefix = "followup_lang_segment"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (draftsState is UiState.Loading) {
                        LifeLoopLoadingSkeleton(itemCount = 2)
                    } else {
                        LifeLoopTextField(
                            value = activeDraftText,
                            onValueChange = { updated ->
                                when (selectedLanguage) {
                                    FollowUpLanguage.ENGLISH -> englishDraft = updated
                                    FollowUpLanguage.HINDI -> hindiDraft = updated
                                    FollowUpLanguage.HINGLISH -> hinglishDraft = updated
                                }
                            },
                            label = "Editable ${selectedLanguage.label} draft",
                            placeholder = "Tap Generate Drafts or write your message here...",
                            singleLine = false,
                            minLines = 3,
                            maxLines = 6,
                            testTag = "followup_draft_input"
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LifeLoopSecondaryButton(
                            text = if (aiConsent) "AI Drafts" else "Reset Template",
                            leadingIcon = LifeLoopIcons.Sparkles,
                            loading = draftsState is UiState.Loading,
                            onClick = {
                                val title = activeCandidate?.title ?: customSubject.trim().ifBlank { "Pending update" }
                                val person = activeCandidate?.personName ?: customPerson.trim().ifBlank { "there" }
                                viewModel.generateFollowUpDrafts(
                                    subjectTitle = title,
                                    personName = person,
                                    itemTypeLabel = activeCandidate?.kindLabel ?: "Follow-up",
                                    amountText = activeCandidate?.amountText,
                                    contextNotes = activeCandidate?.notes,
                                    isOverdue = activeCandidate?.isOverdue ?: false,
                                    useAi = aiConsent
                                )
                            },
                            testTag = "followup_generate_button",
                            modifier = Modifier.weight(1f)
                        )
                        LifeLoopSecondaryButton(
                            text = "Copy",
                            leadingIcon = LifeLoopIcons.Copy,
                            enabled = activeDraftText.isNotBlank(),
                            onClick = {
                                clipboard.setText(AnnotatedString(activeDraftText))
                                viewModel.showToast("Copied ${selectedLanguage.label} follow-up to clipboard")
                            },
                            testTag = "followup_copy_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LifeLoopPrimaryButton(
                            text = "Share message",
                            leadingIcon = LifeLoopIcons.Share2,
                            enabled = activeDraftText.isNotBlank(),
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, activeDraftText)
                                }
                                context.startActivity(
                                    Intent.createChooser(sendIntent, "Send follow-up via")
                                )
                            },
                            testTag = "followup_share_button",
                            modifier = Modifier.weight(1f)
                        )
                        if (activeCandidate != null) {
                            LifeLoopSecondaryButton(
                                text = "Log Follow-Up",
                                leadingIcon = LifeLoopIcons.Check,
                                onClick = {
                                    val note = "Shared ${selectedLanguage.label} follow-up"
                                    if (activeCandidate.isWaiting) {
                                        viewModel.recordWaitingFollowUp(activeCandidate.rawId, activeCandidate.history, note)
                                    } else {
                                        viewModel.logPromiseFollowUp(activeCandidate.rawId, activeCandidate.history, note)
                                    }
                                },
                                testTag = "followup_log_button"
                            )
                        }
                    }
                }
            }

            // Item picker list
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Pending Items Requiring Follow-Up (${candidates.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(LifeLoopThemeTokens.radius.sm),
                        color = if (activeCandidate == null) colors.primaryBrand.copy(alpha = 0.14f) else colors.surface,
                        border = BorderStroke(1.dp, if (activeCandidate == null) colors.primaryBrand else colors.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(LifeLoopThemeTokens.radius.sm))
                            .clickable {
                                selectedCandidateKey = null
                                val offline = LifeLoopAiService.buildOfflineFollowUpDrafts(
                                    customSubject.ifBlank { "our pending discussion" },
                                    customPerson.ifBlank { "there" },
                                    null,
                                    false
                                )
                                englishDraft = offline.english
                                hindiDraft = offline.hindi
                                hinglishDraft = offline.hinglish
                            }
                    ) {
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeCandidate == null) colors.primaryBrand else colors.secondaryText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (candidates.isEmpty()) {
                item {
                    LifeLoopEmptyState(
                        icon = LifeLoopIcons.MessageSquare,
                        title = "No open commitments or waiting items",
                        description = "Use the Custom draft composer above, or add items to Promises / Waiting For."
                    )
                }
            } else {
                items(candidates, key = { it.key }) { item ->
                    val isSelected = item.key == selectedCandidateKey
                    LifeLoopCard(
                        elevated = isSelected,
                        onClick = {
                            selectedCandidateKey = item.key
                            val offline = LifeLoopAiService.buildOfflineFollowUpDrafts(
                                item.title,
                                item.personName,
                                item.amountText,
                                item.isOverdue
                            )
                            englishDraft = offline.english
                            hindiDraft = offline.hindi
                            hinglishDraft = offline.hinglish
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LifeLoopStatusBadge(
                                        text = item.kindLabel,
                                        tone = if (isSelected) BadgeTone.BRAND else BadgeTone.NEUTRAL
                                    )
                                    if (item.isOverdue) {
                                        LifeLoopStatusBadge(text = "Overdue", tone = BadgeTone.ERROR)
                                    }
                                    if (!item.amountText.isNullOrBlank()) {
                                        LifeLoopStatusBadge(text = item.amountText, tone = BadgeTone.INFO)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "${item.personName} · ${formatShortDate(item.dueMillis)}",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = colors.secondaryText
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = LifeLoopIcons.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = colors.primaryBrand,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (item.history.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = colors.divider)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Last follow-up: ${item.history.last()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}
