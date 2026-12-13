package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.DateConfidence
import com.example.ai.ExtractedCaptureDraft
import com.example.ai.ExtractedTargetType
import com.example.capture.MediaCaptureHelper
import com.example.capture.VoiceRecorderHelper
import com.example.data.InboxAttachmentType
import com.example.data.InboxCategory
import com.example.data.InboxItem
import com.example.data.PromiseDirection
import com.example.data.PromisePriority
import com.example.data.WaitingCategory
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.theme.LifeLoopThemeTokens

data class IncomingShareData(
    val text: String? = null,
    val imageUri: Uri? = null,
    val pdfUri: Uri? = null,
    val label: String? = null
)

sealed interface ExtractionUiState {
    data object Idle : ExtractionUiState
    data class Extracting(val sourceLabel: String) : ExtractionUiState
    data class Ready(
        val draft: ExtractedCaptureDraft,
        val attachmentType: InboxAttachmentType,
        val attachmentLabel: String?,
        val duplicateMatch: InboxItem?
    ) : ExtractionUiState
    data class Error(val message: String) : ExtractionUiState
}

@Composable
fun SmartCaptureModal(
    initialShareData: IncomingShareData? = null,
    aiConsentEnabled: Boolean,
    extractionState: ExtractionUiState,
    onDismiss: () -> Unit,
    onDirectSaveInbox: (String, String?, InboxCategory, InboxAttachmentType, String?) -> Unit,
    onAnalyzeWithAi: (
        rawText: String,
        imageUri: Uri?,
        pdfUri: Uri?,
        audioBytes: ByteArray?,
        attachmentType: InboxAttachmentType,
        attachmentLabel: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    var noteText by remember(initialShareData) { mutableStateOf(initialShareData?.text.orEmpty()) }
    var directCategory by remember { mutableStateOf(InboxCategory.TASK) }
    var selectedImageUri by remember(initialShareData) { mutableStateOf(initialShareData?.imageUri) }
    var selectedPdfUri by remember(initialShareData) { mutableStateOf(initialShareData?.pdfUri) }
    var recordedAudioBytes by remember { mutableStateOf<ByteArray?>(null) }
    var attachmentType by remember(initialShareData) {
        mutableStateOf(
            when {
                initialShareData?.imageUri != null -> InboxAttachmentType.IMAGE
                initialShareData?.pdfUri != null -> InboxAttachmentType.PDF
                else -> InboxAttachmentType.NONE
            }
        )
    }
    var attachmentLabel by remember(initialShareData) {
        mutableStateOf(
            initialShareData?.label
                ?: initialShareData?.imageUri?.let { MediaCaptureHelper.resolveDisplayName(context, it, "Shared image") }
                ?: initialShareData?.pdfUri?.let { MediaCaptureHelper.resolveDisplayName(context, it, "Shared PDF") }
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val voiceHelper = remember(context) { VoiceRecorderHelper(context) }
    DisposableEffect(voiceHelper) {
        onDispose { voiceHelper.release() }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceHelper.startRecording()
                .onSuccess {
                    isRecording = true
                    localError = null
                }
                .onFailure { localError = it.localizedMessage ?: "Unable to start microphone." }
        } else {
            localError = "Microphone permission is required for voice capture."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            selectedPdfUri = null
            recordedAudioBytes = null
            attachmentType = InboxAttachmentType.SCREENSHOT
            attachmentLabel = MediaCaptureHelper.resolveDisplayName(context, uri, "Selected screenshot")
            localError = null
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedPdfUri = uri
            selectedImageUri = null
            recordedAudioBytes = null
            attachmentType = InboxAttachmentType.PDF
            attachmentLabel = MediaCaptureHelper.resolveDisplayName(context, uri, "document.pdf")
            localError = null
        }
    }

    val isExtracting = extractionState is ExtractionUiState.Extracting

    LifeLoopBottomSheet(
        title = "Smart Capture",
        subtitle = "Write in English, Hindi, or Hinglish, or attach voice, screenshot, or PDF.",
        onDismiss = {
            voiceHelper.release()
            onDismiss()
        }
    ) {
        LifeLoopTextField(
            value = noteText,
            onValueChange = { noteText = it; localError = null },
            label = "Note, message, or commitment",
            placeholder = "e.g., Rahul ko kal 2500 bhejne hain, or Amazon refund pending...",
            singleLine = false,
            minLines = 3,
            maxLines = 6,
            isError = localError != null,
            supportingText = localError,
            testTag = "smart_capture_text_input"
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Multimodal attachment strip
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopSecondaryButton(
                text = if (isRecording) "Stop" else "Voice",
                onClick = {
                    if (isRecording) {
                        voiceHelper.stopAndReadBytes()
                            .onSuccess { bytes ->
                                isRecording = false
                                recordedAudioBytes = bytes
                                selectedImageUri = null
                                selectedPdfUri = null
                                attachmentType = InboxAttachmentType.VOICE
                                attachmentLabel = "Voice note (${bytes.size / 1024} KB)"
                                localError = null
                            }
                            .onFailure {
                                isRecording = false
                                localError = it.localizedMessage ?: "Recording failed."
                            }
                    } else {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            voiceHelper.startRecording()
                                .onSuccess {
                                    isRecording = true
                                    localError = null
                                }
                                .onFailure { localError = it.localizedMessage ?: "Unable to record." }
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                leadingIcon = LifeLoopIcons.Mic,
                testTag = "smart_capture_voice_button",
                modifier = Modifier.weight(1f)
            )
            LifeLoopSecondaryButton(
                text = "Photo",
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                leadingIcon = LifeLoopIcons.Image,
                testTag = "smart_capture_photo_button",
                modifier = Modifier.weight(1f)
            )
            LifeLoopSecondaryButton(
                text = "PDF",
                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                leadingIcon = LifeLoopIcons.FileText,
                testTag = "smart_capture_pdf_button",
                modifier = Modifier.weight(1f)
            )
        }

        if (isRecording) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = colors.errorContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(10.dp)
                ) {
                    Icon(
                        imageVector = LifeLoopIcons.Mic,
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Recording voice note... Tap Stop when finished.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText
                    )
                }
            }
        }

        if (attachmentType != InboxAttachmentType.NONE && attachmentLabel != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = colors.secondaryBackground,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        LifeLoopStatusBadge(text = attachmentType.label, tone = BadgeTone.INFO)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = attachmentLabel.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primaryText
                        )
                    }
                    LifeLoopIconButton(
                        icon = LifeLoopIcons.Close,
                        contentDescription = "Remove attachment",
                        onClick = {
                            selectedImageUri = null
                            selectedPdfUri = null
                            recordedAudioBytes = null
                            attachmentType = InboxAttachmentType.NONE
                            attachmentLabel = null
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LifeLoopDropdownField(
            label = "Direct Inbox category (if saving without AI)",
            selectedValue = directCategory,
            options = InboxCategory.entries,
            optionLabel = { it.label },
            onOptionSelected = { directCategory = it }
        )

        if (!aiConsentEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "AI processing is turned off in Profile & Settings. You can still save items directly to your Inbox.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )
        }

        if (extractionState is ExtractionUiState.Error) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = extractionState.message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopSecondaryButton(
                text = "Save Inbox",
                enabled = !isExtracting && !isRecording,
                onClick = {
                    val clean = noteText.trim()
                    val fallbackTitle = clean.ifBlank { attachmentLabel ?: "" }
                    if (fallbackTitle.isBlank()) {
                        localError = "Enter a note or attach a file before saving."
                    } else {
                        val title = fallbackTitle.lineSequence().firstOrNull()?.take(140) ?: fallbackTitle
                        val notes = if (clean.length > 140) clean else null
                        onDirectSaveInbox(title, notes, directCategory, attachmentType, attachmentLabel)
                    }
                },
                testTag = "smart_capture_direct_save",
                modifier = Modifier.weight(1f)
            )
            LifeLoopPrimaryButton(
                text = if (isExtracting) "Analyzing..." else "Analyze with AI",
                enabled = aiConsentEnabled && !isRecording,
                loading = isExtracting,
                leadingIcon = LifeLoopIcons.Sparkles,
                onClick = {
                    val hasAnyInput = noteText.isNotBlank() ||
                        selectedImageUri != null ||
                        selectedPdfUri != null ||
                        recordedAudioBytes != null
                    if (!hasAnyInput) {
                        localError = "Add text, voice, image, or PDF to analyze."
                    } else {
                        onAnalyzeWithAi(
                            noteText.trim(),
                            selectedImageUri,
                            selectedPdfUri,
                            recordedAudioBytes,
                            attachmentType,
                            attachmentLabel
                        )
                    }
                },
                testTag = "smart_capture_analyze_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun ExtractionConfirmationSheet(
    readyState: ExtractionUiState.Ready,
    onDismiss: () -> Unit,
    onConfirmSave: (ExtractedCaptureDraft, InboxAttachmentType, String?) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius
    val initial = readyState.draft

    var targetType by remember(initial) { mutableStateOf(initial.targetType) }
    var title by remember(initial) { mutableStateOf(initial.title) }
    var personName by remember(initial) { mutableStateOf(initial.personName) }
    var direction by remember(initial) { mutableStateOf(initial.direction) }
    var amountText by remember(initial) { mutableStateOf(initial.amountText.orEmpty()) }
    var expectedDateMillis by remember(initial) { mutableStateOf(initial.expectedDateMillis) }
    var inboxCategory by remember(initial) { mutableStateOf(initial.inboxCategory) }
    var waitingCategory by remember(initial) { mutableStateOf(initial.waitingCategory) }
    var priority by remember(initial) { mutableStateOf(initial.priority) }
    var suggestedAction by remember(initial) { mutableStateOf(initial.suggestedAction.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial.notes.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Review Extracted Details",
        subtitle = "Confirm or edit fields before saving to your workspace.",
        onDismiss = onDismiss
    ) {
        if (readyState.duplicateMatch != null) {
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = colors.warningContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(10.dp)
                ) {
                    Icon(
                        imageVector = LifeLoopIcons.AlertCircle,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Possible duplicate found in Inbox: \"${readyState.duplicateMatch.title}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (initial.dateConfidence == DateConfidence.AMBIGUOUS || !initial.ambiguityNote.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = colors.infoContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, colors.info.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    LifeLoopStatusBadge(
                        text = initial.dateConfidence.label,
                        tone = BadgeTone.WARNING
                    )
                    if (!initial.ambiguityNote.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = initial.ambiguityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        LifeLoopDropdownField(
            label = "Save destination",
            selectedValue = targetType,
            options = ExtractedTargetType.entries,
            optionLabel = { it.label },
            onOptionSelected = { targetType = it },
            testTag = "extract_target_dropdown"
        )
        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Title",
            isError = errorText != null && title.isBlank(),
            testTag = "extract_title_input"
        )

        if (targetType == ExtractedTargetType.PROMISE || targetType == ExtractedTargetType.WAITING || targetType == ExtractedTargetType.TIMELINE) {
            Spacer(modifier = Modifier.height(10.dp))
            LifeLoopTextField(
                value = personName,
                onValueChange = { personName = it; errorText = null },
                label = if (targetType == ExtractedTargetType.WAITING) "Owner / Organization" else "Person",
                placeholder = "e.g., Rahul, HDFC Support",
                testTag = "extract_person_input"
            )
        }

        if (targetType == ExtractedTargetType.PROMISE) {
            Spacer(modifier = Modifier.height(10.dp))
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
            Spacer(modifier = Modifier.height(10.dp))
            LifeLoopTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "Amount (optional)",
                placeholder = "e.g., INR 2,500"
            )
        }

        if (targetType == ExtractedTargetType.WAITING) {
            Spacer(modifier = Modifier.height(10.dp))
            LifeLoopDropdownField(
                label = "Waiting category",
                selectedValue = waitingCategory,
                options = WaitingCategory.entries,
                optionLabel = { it.label },
                onOptionSelected = { waitingCategory = it }
            )
        }

        if (targetType == ExtractedTargetType.INBOX) {
            Spacer(modifier = Modifier.height(10.dp))
            LifeLoopDropdownField(
                label = "Inbox category",
                selectedValue = inboxCategory,
                options = InboxCategory.entries,
                optionLabel = { it.label },
                onOptionSelected = { inboxCategory = it }
            )
        }

        if (targetType != ExtractedTargetType.MEMORY && targetType != ExtractedTargetType.INBOX) {
            Spacer(modifier = Modifier.height(10.dp))
            LifeLoopDatePickerField(
                label = "Target / expected date",
                selectedDateMillis = expectedDateMillis,
                onDateSelected = { expectedDateMillis = it }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes / summary",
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

        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LifeLoopSecondaryButton(
                text = "Discard",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            LifeLoopPrimaryButton(
                text = "Confirm & Save",
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorText = "Title cannot be empty."
                    } else if ((targetType == ExtractedTargetType.PROMISE || targetType == ExtractedTargetType.WAITING) && personName.trim().isEmpty()) {
                        errorText = "Please enter a person or organization name."
                    } else {
                        onConfirmSave(
                            initial.copy(
                                targetType = targetType,
                                title = cleanTitle,
                                personName = personName.trim(),
                                direction = direction,
                                amountText = amountText.trim().takeIf { it.isNotEmpty() },
                                expectedDateMillis = expectedDateMillis,
                                inboxCategory = inboxCategory,
                                waitingCategory = waitingCategory,
                                priority = priority,
                                suggestedAction = suggestedAction.trim().takeIf { it.isNotEmpty() },
                                notes = notes.trim().takeIf { it.isNotEmpty() }
                            ),
                            readyState.attachmentType,
                            readyState.attachmentLabel
                        )
                    }
                },
                testTag = "extract_confirm_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
