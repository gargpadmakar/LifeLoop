package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.data.UiState
import com.example.data.WidgetStateStore
import com.example.notifications.ReminderScheduler
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopDangerButton
import com.example.ui.components.LifeLoopDialog
import com.example.ui.components.LifeLoopDropdownField
import com.example.ui.components.LifeLoopGhostButton
import com.example.ui.components.LifeLoopListItem
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.viewmodel.LifeLoopViewModel
import com.example.widget.LifeLoopSummaryWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    onOpenAppearance: () -> Unit,
    onOpenUserManual: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val aiConsent by viewModel.aiConsentEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showClearArchiveDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val notificationsEnabled = profile?.notificationsEnabled ?: true
    val briefingTime = profile?.dailyBriefingTime ?: "08:00"
    val reminderLeadHours = profile?.reminderLeadHours ?: 24
    val recurringDigestEnabled = profile?.recurringDigestEnabled ?: true
    val customReminderTime = profile?.customReminderTime ?: "09:00"

    val timeOptions = listOf("07:00", "07:30", "08:00", "08:30", "09:00", "09:30", "18:00", "20:00")
    val leadHourOptions = listOf(0, 6, 12, 24, 48)

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateNotificationSettings(
                enabled = true,
                briefingTime = briefingTime,
                reminderLeadHours = reminderLeadHours,
                recurringDigestEnabled = recurringDigestEnabled,
                customReminderTime = customReminderTime
            )
        } else {
            viewModel.showToast("Notification permission denied; alerts cannot be shown.", isError = true)
        }
    }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file.")
            }.onSuccess {
                viewModel.showToast("Workspace exported as JSON")
            }.onFailure { err ->
                viewModel.showToast(err.localizedMessage ?: "Export failed", isError = true)
            }
        }
    }

    val initials = (viewModel.userDisplayName ?: viewModel.userEmail ?: "L")
        .trim()
        .split(" ")
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "L" }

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
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            item {
                Column {
                    Text(
                        text = "Profile & Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Account, appearance, notifications, AI privacy, JSON export, and data deletion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            // Account Card
            item {
                LifeLoopCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(colors.primaryBrand.copy(alpha = 0.16f))
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primaryBrand
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = viewModel.userDisplayName ?: "LifeLoop Member",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = viewModel.userEmail ?: "Signed in with Google",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LifeLoopStatusBadge(text = "Synced", tone = BadgeTone.SUCCESS, showDot = true)
                    }
                }
            }

            // Appearance Section
            item {
                LifeLoopCard(contentPadding = 0.dp) {
                    LifeLoopListItem(
                        title = "Appearance & Theme",
                        subtitle = "${activeTheme.themeId.displayName} · ${activeTheme.themeMode.label} mode",
                        leading = {
                            Icon(
                                imageVector = LifeLoopIcons.Palette,
                                contentDescription = null,
                                tint = colors.primaryBrand,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = LifeLoopIcons.ChevronRight,
                                contentDescription = "Open Appearance Settings",
                                tint = colors.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = onOpenAppearance,
                        showDivider = true,
                        testTag = "settings_appearance_row"
                    )
                    LifeLoopListItem(
                        title = "User Manual & Architecture",
                        subtitle = "How to use Smart Capture, Promises, Follow-Ups, Family Space & Themes",
                        leading = {
                            Icon(
                                imageVector = LifeLoopIcons.FileText,
                                contentDescription = null,
                                tint = colors.primaryBrand,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = LifeLoopIcons.ChevronRight,
                                contentDescription = "Open User Manual",
                                tint = colors.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = onOpenUserManual,
                        showDivider = true,
                        testTag = "settings_user_manual_row"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reduced motion",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Minimize animations across transitions and states",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = activeTheme.reducedMotion,
                            onCheckedChange = { checked ->
                                viewModel.updateAppearance(reducedMotion = checked)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimaryBrand,
                                checkedTrackColor = colors.primaryBrand
                            )
                        )
                    }
                }
            }

            // Notification & Reminder Preferences
            item {
                LifeLoopCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = LifeLoopIcons.Bell,
                            contentDescription = null,
                            tint = colors.primaryBrand,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Notifications & Reminders",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Commitment & follow-up reminders",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Schedule local notifications before deadlines and overdue tasks",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Switch
                                    }
                                }
                                viewModel.updateNotificationSettings(
                                    enabled = enabled,
                                    briefingTime = briefingTime,
                                    reminderLeadHours = reminderLeadHours,
                                    recurringDigestEnabled = recurringDigestEnabled,
                                    customReminderTime = customReminderTime
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimaryBrand,
                                checkedTrackColor = colors.primaryBrand
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Recurring daily digest",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Morning check-in notification with open promise counts",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = recurringDigestEnabled,
                            enabled = notificationsEnabled,
                            onCheckedChange = { digest ->
                                viewModel.updateNotificationSettings(
                                    enabled = notificationsEnabled,
                                    briefingTime = briefingTime,
                                    reminderLeadHours = reminderLeadHours,
                                    recurringDigestEnabled = digest,
                                    customReminderTime = customReminderTime
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimaryBrand,
                                checkedTrackColor = colors.primaryBrand
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LifeLoopDropdownField(
                            label = "Daily briefing time",
                            selectedValue = if (briefingTime in timeOptions) briefingTime else "08:00",
                            options = timeOptions,
                            optionLabel = { it },
                            onOptionSelected = { newTime ->
                                viewModel.updateNotificationSettings(
                                    enabled = notificationsEnabled,
                                    briefingTime = newTime,
                                    reminderLeadHours = reminderLeadHours,
                                    recurringDigestEnabled = recurringDigestEnabled,
                                    customReminderTime = customReminderTime
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LifeLoopDropdownField(
                            label = "Reminder lead time",
                            selectedValue = if (reminderLeadHours in leadHourOptions) reminderLeadHours else 24,
                            options = leadHourOptions,
                            optionLabel = { if (it == 0) "At deadline" else "${it}h before" },
                            onOptionSelected = { newLead ->
                                viewModel.updateNotificationSettings(
                                    enabled = notificationsEnabled,
                                    briefingTime = briefingTime,
                                    reminderLeadHours = newLead,
                                    recurringDigestEnabled = recurringDigestEnabled,
                                    customReminderTime = customReminderTime
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Privacy & AI Consent Controls
            item {
                LifeLoopCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = LifeLoopIcons.Shield,
                            contentDescription = null,
                            tint = colors.primaryBrand,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Privacy & AI Controls",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow AI extraction & synthesis",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "When off, no notes or media are sent to AI; keyword search & offline templates remain active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = aiConsent,
                            onCheckedChange = { consent ->
                                viewModel.toggleAiConsent(consent)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimaryBrand,
                                checkedTrackColor = colors.primaryBrand
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Your inbox, promises, waiting-for records, and memories are stored in an account-isolated Firestore workspace accessible only to your authenticated Google identity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            // Data Management, JSON Export & Account Deletion
            item {
                LifeLoopCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = LifeLoopIcons.Database,
                            contentDescription = null,
                            tint = colors.primaryBrand,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Data Management",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Export workspace data",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Download all inbox, promises, waiting, memories, and briefings as JSON",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        LifeLoopSecondaryButton(
                            text = "Export",
                            leadingIcon = LifeLoopIcons.Download,
                            onClick = {
                                viewModel.exportUserDataJson { json ->
                                    pendingExportJson = json
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                    exportDocumentLauncher.launch("lifeloop_backup_$stamp.json")
                                }
                            },
                            testTag = "settings_export_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = colors.divider)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clear archived inbox items",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Permanently remove items already marked Archived",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        LifeLoopSecondaryButton(
                            text = "Clean up",
                            onClick = { showClearArchiveDialog = true }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = colors.divider)
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LifeLoopSecondaryButton(
                            text = "Delete all data",
                            onClick = { showDeleteAccountDialog = true },
                            leadingIcon = LifeLoopIcons.Trash,
                            testTag = "settings_delete_account_button",
                            modifier = Modifier.weight(1f)
                        )
                        LifeLoopDangerButton(
                            text = "Sign out",
                            onClick = {
                                WidgetStateStore(context).clearOnSignOut()
                                LifeLoopSummaryWidgetProvider.refreshAllWidgets(context)
                                ReminderScheduler.cancelAllOnSignOut(context)
                                signOut(credentialManager, scope)
                            },
                            leadingIcon = LifeLoopIcons.LogOut,
                            testTag = "settings_sign_out_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showClearArchiveDialog) {
        LifeLoopDialog(
            title = "Clear archived inbox?",
            subtitle = "This will permanently delete all archived items from Life Inbox.",
            onDismiss = { showClearArchiveDialog = false },
            dismissAction = {
                LifeLoopGhostButton(
                    text = "Cancel",
                    onClick = { showClearArchiveDialog = false }
                )
            },
            confirmAction = {
                LifeLoopPrimaryButton(
                    text = "Delete archive",
                    onClick = {
                        viewModel.clearArchivedInbox()
                        showClearArchiveDialog = false
                    }
                )
            }
        ) {
            Text(
                text = "Active, unread, and processed items will remain untouched.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
        }
    }

    if (showDeleteAccountDialog) {
        LifeLoopDialog(
            title = "Delete all workspace data?",
            subtitle = "This permanently deletes your profile, inbox, promises, waiting items, timeline, memories, briefings, and owned family spaces, then signs you out.",
            onDismiss = { showDeleteAccountDialog = false },
            dismissAction = {
                LifeLoopGhostButton(
                    text = "Cancel",
                    onClick = { showDeleteAccountDialog = false }
                )
            },
            confirmAction = {
                LifeLoopDangerButton(
                    text = "Delete & Sign Out",
                    onClick = {
                        showDeleteAccountDialog = false
                        viewModel.deleteAccountData {
                            signOut(credentialManager, scope)
                        }
                    }
                )
            }
        ) {
            Text(
                text = "Consider exporting a JSON backup first. This action cannot be undone.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
        }
    }
}
