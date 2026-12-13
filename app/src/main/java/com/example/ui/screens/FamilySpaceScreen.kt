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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FamilySpace
import com.example.data.SharedCommitment
import com.example.data.SharedItemKind
import com.example.data.SharedItemStatus
import com.example.data.UiState
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopBottomSheet
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopDangerButton
import com.example.ui.components.LifeLoopDatePickerField
import com.example.ui.components.LifeLoopDialog
import com.example.ui.components.LifeLoopDropdownField
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopGhostButton
import com.example.ui.components.LifeLoopIconButton
import com.example.ui.components.LifeLoopLoadingSkeleton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.components.LifeLoopTextField
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import com.example.viewmodel.LifeLoopViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilySpaceScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val spacesState by viewModel.familySpacesState.collectAsStateWithLifecycle()
    val invitesState by viewModel.pendingInvitesState.collectAsStateWithLifecycle()
    val selectedSpaceId by viewModel.selectedFamilySpaceId.collectAsStateWithLifecycle()
    val sharedItemsState by viewModel.sharedCommitmentsState.collectAsStateWithLifecycle()

    var showCreateSpaceSheet by remember { mutableStateOf(false) }
    var showInviteSheetFor by remember { mutableStateOf<FamilySpace?>(null) }
    var showAddSharedSheetFor by remember { mutableStateOf<FamilySpace?>(null) }
    var spaceToDelete by remember { mutableStateOf<FamilySpace?>(null) }

    val spaces = (spacesState as? UiState.Success)?.data.orEmpty()
    val invites = (invitesState as? UiState.Success)?.data.orEmpty()
    val activeSpace = spaces.firstOrNull { it.id == selectedSpaceId } ?: spaces.firstOrNull()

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
                            text = "Family & Shared Spaces",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Opt-in shared household or partner commitments. Private items never leave your personal workspace.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    LifeLoopPrimaryButton(
                        text = "New space",
                        onClick = { showCreateSpaceSheet = true },
                        leadingIcon = LifeLoopIcons.Plus,
                        testTag = "family_create_space_button"
                    )
                }
            }

            // Pending Invitations
            if (invites.isNotEmpty()) {
                item {
                    LifeLoopCard(elevated = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LifeLoopStatusBadge(
                                text = "${invites.size} Pending Invitation${if (invites.size > 1) "s" else ""}",
                                tone = BadgeTone.BRAND
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        invites.forEach { space ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column {
                                    Text(
                                        text = space.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = "Invited by ${space.ownerEmail ?: "space owner"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LifeLoopGhostButton(
                                        text = "Decline",
                                        onClick = { viewModel.declineFamilyInvite(space) },
                                        contentColor = colors.secondaryText
                                    )
                                    LifeLoopPrimaryButton(
                                        text = "Accept",
                                        onClick = { viewModel.acceptFamilyInvite(space) },
                                        testTag = "family_accept_invite_${space.id}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (spacesState) {
                is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 3) }
                is UiState.Error -> item {
                    LifeLoopErrorState(
                        title = "Unable to load shared spaces",
                        message = (spacesState as UiState.Error).message
                    )
                }
                is UiState.Success -> {
                    if (spaces.isEmpty()) {
                        item {
                            LifeLoopEmptyState(
                                icon = LifeLoopIcons.Users,
                                title = "No shared spaces yet",
                                description = "Create an optional Family or Partner space to share household commitments or errands with explicit member consent.",
                                actionLabel = "Create shared space",
                                onAction = { showCreateSpaceSheet = true },
                                testTag = "family_empty_create"
                            )
                        }
                    } else {
                        // Space switcher tabs
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                spaces.forEach { space ->
                                    val selected = space.id == activeSpace?.id
                                    Surface(
                                        shape = RoundedCornerShape(LifeLoopThemeTokens.radius.sm),
                                        color = if (selected) colors.primaryBrand.copy(alpha = 0.14f) else colors.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) colors.primaryBrand else colors.border
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(LifeLoopThemeTokens.radius.sm))
                                            .clickable { viewModel.selectFamilySpace(space.id) }
                                    ) {
                                        Text(
                                            text = space.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) colors.primaryBrand else colors.secondaryText,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (activeSpace != null) {
                            val isOwner = activeSpace.ownerUid == viewModel.currentUserId

                            // Members & Access Control Card
                            item {
                                LifeLoopCard {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = activeSpace.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.primaryText
                                            )
                                            Text(
                                                text = "${activeSpace.memberUids.size} active member(s) · ${activeSpace.pendingInviteEmails.size} pending invite(s)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText
                                            )
                                        }
                                        if (isOwner) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            LifeLoopSecondaryButton(
                                                text = "Invite",
                                                onClick = { showInviteSheetFor = activeSpace },
                                                leadingIcon = LifeLoopIcons.Plus,
                                                testTag = "family_invite_button"
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = colors.divider)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    activeSpace.memberUids.forEachIndexed { idx, uid ->
                                        val email = activeSpace.memberEmails.getOrNull(idx)
                                        val memberIsOwner = uid == activeSpace.ownerUid
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp)
                                        ) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = LifeLoopIcons.User,
                                                    contentDescription = null,
                                                    tint = if (memberIsOwner) colors.primaryBrand else colors.secondaryText,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .align(Alignment.CenterVertically)
                                                )
                                                Text(
                                                    text = email ?: if (uid == viewModel.currentUserId) "You" else uid.take(8),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.primaryText,
                                                    modifier = Modifier.align(Alignment.CenterVertically)
                                                )
                                                if (memberIsOwner) {
                                                    LifeLoopStatusBadge(text = "Owner", tone = BadgeTone.BRAND)
                                                }
                                            }
                                            if (isOwner && !memberIsOwner) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                LifeLoopGhostButton(
                                                    text = "Revoke",
                                                    onClick = { viewModel.revokeFamilyMember(activeSpace, uid, email) },
                                                    contentColor = colors.error
                                                )
                                            }
                                        }
                                    }

                                    if (activeSpace.pendingInviteEmails.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Pending invites: ${activeSpace.pendingInviteEmails.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedText
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (isOwner) {
                                            LifeLoopDangerButton(
                                                text = "Delete space",
                                                onClick = { spaceToDelete = activeSpace },
                                                leadingIcon = LifeLoopIcons.Trash
                                            )
                                        } else {
                                            LifeLoopSecondaryButton(
                                                text = "Leave space",
                                                onClick = { viewModel.leaveFamilySpace(activeSpace) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Shared Commitments Header
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Shared Commitments",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.primaryText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    LifeLoopPrimaryButton(
                                        text = "Add shared",
                                        onClick = { showAddSharedSheetFor = activeSpace },
                                        leadingIcon = LifeLoopIcons.Plus,
                                        testTag = "family_add_shared_button"
                                    )
                                }
                            }

                            when (val itemsRes = sharedItemsState) {
                                is UiState.Loading -> item { LifeLoopLoadingSkeleton(itemCount = 2) }
                                is UiState.Error -> item {
                                    LifeLoopErrorState(
                                        title = "Unable to load shared items",
                                        message = itemsRes.message
                                    )
                                }
                                is UiState.Success -> {
                                    if (itemsRes.data.isEmpty()) {
                                        item {
                                            LifeLoopEmptyState(
                                                icon = LifeLoopIcons.CheckCircle,
                                                title = "No shared items in ${activeSpace.name}",
                                                description = "Add shared errands, bills, or household commitments.",
                                                actionLabel = "Add shared item",
                                                onAction = { showAddSharedSheetFor = activeSpace }
                                            )
                                        }
                                    } else {
                                        items(itemsRes.data, key = { it.id }) { shared ->
                                            SharedCommitmentCard(
                                                item = shared,
                                                onToggleComplete = {
                                                    val nextCompleted = shared.statusEnum != SharedItemStatus.COMPLETED
                                                    viewModel.toggleSharedCommitment(activeSpace.id, shared.id, nextCompleted)
                                                },
                                                onDelete = {
                                                    viewModel.deleteSharedCommitment(activeSpace.id, shared.id)
                                                }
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

    if (showCreateSpaceSheet) {
        CreateFamilySpaceSheet(
            onDismiss = { showCreateSpaceSheet = false },
            onCreate = { name, email ->
                viewModel.createFamilySpace(name, email)
                showCreateSpaceSheet = false
            }
        )
    }

    showInviteSheetFor?.let { space ->
        InviteMemberSheet(
            space = space,
            onDismiss = { showInviteSheetFor = null },
            onInvite = { email ->
                viewModel.inviteFamilyMember(space, email)
                showInviteSheetFor = null
            }
        )
    }

    showAddSharedSheetFor?.let { space ->
        AddSharedCommitmentSheet(
            space = space,
            onDismiss = { showAddSharedSheetFor = null },
            onSave = { title, assignee, kind, dueMillis, notes ->
                viewModel.addSharedCommitment(space.id, title, assignee, kind, dueMillis, notes)
                showAddSharedSheetFor = null
            }
        )
    }

    spaceToDelete?.let { space ->
        LifeLoopDialog(
            title = "Delete ${space.name}?",
            subtitle = "This will permanently remove the shared space and its shared items for all members.",
            onDismiss = { spaceToDelete = null },
            dismissAction = {
                LifeLoopGhostButton(text = "Cancel", onClick = { spaceToDelete = null })
            },
            confirmAction = {
                LifeLoopDangerButton(
                    text = "Delete space",
                    onClick = {
                        viewModel.deleteFamilySpace(space)
                        spaceToDelete = null
                    }
                )
            }
        ) {
            Text(
                text = "Your private LifeLoop workspace remains untouched.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SharedCommitmentCard(
    item: SharedCommitment,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val completed = item.statusEnum == SharedItemStatus.COMPLETED
    val dateLabel = remember(item.dueDateMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(item.dueDateMillis))
    }

    LifeLoopCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = CircleShape,
                color = if (completed) colors.success else colors.secondaryBackground,
                border = BorderStroke(1.5.dp, if (completed) colors.success else colors.primaryBrand),
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleComplete)
            ) {
                if (completed) {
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
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LifeLoopStatusBadge(
                        text = item.itemKindEnum.label,
                        tone = if (completed) BadgeTone.SUCCESS else BadgeTone.INFO
                    )
                    Text(
                        text = "Assigned: ${item.assignedToName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (completed) colors.mutedText else colors.primaryText
                )
                if (!item.notes.isNullOrBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Text(
                    text = "Due $dateLabel",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.mutedText
                )
            }
            LifeLoopIconButton(
                icon = LifeLoopIcons.Trash,
                contentDescription = "Delete shared commitment",
                onClick = onDelete,
                tint = colors.mutedText
            )
        }
    }
}

@Composable
private fun CreateFamilySpaceSheet(
    onDismiss: () -> Unit,
    onCreate: (String, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var inviteEmail by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Create Shared Space",
        subtitle = "Start a shared household or partner commitment board.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = name,
            onValueChange = { name = it; errorText = null },
            label = "Space name",
            placeholder = "e.g., Home & Family, Partner Errands",
            isError = errorText != null,
            supportingText = errorText,
            testTag = "family_space_name_input"
        )
        Spacer(modifier = Modifier.height(12.dp))
        LifeLoopTextField(
            value = inviteEmail,
            onValueChange = { inviteEmail = it },
            label = "Invite member email (optional)",
            placeholder = "partner@example.com",
            testTag = "family_space_invite_input"
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LifeLoopSecondaryButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            LifeLoopPrimaryButton(
                text = "Create Space",
                onClick = {
                    if (name.trim().isEmpty()) errorText = "Enter a space name."
                    else onCreate(name, inviteEmail.takeIf { it.isNotBlank() })
                },
                testTag = "family_space_save_button",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InviteMemberSheet(
    space: FamilySpace,
    onDismiss: () -> Unit,
    onInvite: (String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Invite Member to ${space.name}",
        subtitle = "Only the invited Google email can accept and view shared items.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = email,
            onValueChange = { email = it; errorText = null },
            label = "Member Google email",
            placeholder = "family.member@gmail.com",
            isError = errorText != null,
            supportingText = errorText
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LifeLoopSecondaryButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            LifeLoopPrimaryButton(
                text = "Send Invite",
                onClick = {
                    val clean = email.trim()
                    if (clean.isEmpty() || "@" !in clean) errorText = "Enter a valid email address."
                    else onInvite(clean)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AddSharedCommitmentSheet(
    space: FamilySpace,
    onDismiss: () -> Unit,
    onSave: (String, String, SharedItemKind, Long, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var assignee by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(SharedItemKind.PROMISE) }
    var dueMillis by remember { mutableStateOf(System.currentTimeMillis() + 3L * 86_400_000L) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LifeLoopBottomSheet(
        title = "Add to ${space.name}",
        subtitle = "Share a commitment or reminder with space members.",
        onDismiss = onDismiss
    ) {
        LifeLoopTextField(
            value = title,
            onValueChange = { title = it; errorText = null },
            label = "Commitment",
            placeholder = "e.g., Pay electricity bill or Renew insurance"
        )
        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopTextField(
            value = assignee,
            onValueChange = { assignee = it; errorText = null },
            label = "Assigned to",
            placeholder = "e.g., Both of us, Rohan"
        )
        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopDropdownField(
            label = "Type",
            selectedValue = kind,
            options = SharedItemKind.entries,
            optionLabel = { it.label },
            onOptionSelected = { kind = it }
        )
        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopDatePickerField(
            label = "Due date",
            selectedDateMillis = dueMillis,
            onDateSelected = { dueMillis = it }
        )
        Spacer(modifier = Modifier.height(10.dp))
        LifeLoopTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes (optional)",
            singleLine = false,
            minLines = 2,
            maxLines = 4
        )
        if (!errorText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = errorText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = LifeLoopThemeTokens.colors.error)
        }
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LifeLoopSecondaryButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            LifeLoopPrimaryButton(
                text = "Save shared item",
                onClick = {
                    if (title.trim().isEmpty() || assignee.trim().isEmpty()) {
                        errorText = "Commitment and assignee are required."
                    } else {
                        onSave(title, assignee, kind, dueMillis, notes.takeIf { it.isNotBlank() })
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
