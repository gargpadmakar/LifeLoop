package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopEmptyState
import com.example.ui.components.LifeLoopSearchBar
import com.example.ui.components.LifeLoopSecondaryButton
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.components.LifeLoopTabs
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopDestination
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.viewmodel.LifeLoopViewModel

private enum class ManualSection(val label: String) {
    ALL("All Topics"),
    ARCHITECTURE("Architecture"),
    CAPTURE("Capture & Inbox"),
    COMMITMENTS("Promises & Follow-Up"),
    MEMORY_FAMILY("Memory & Family"),
    THEMES_PRIVACY("Themes & Privacy")
}

private data class ManualGuideEntry(
    val id: String,
    val section: ManualSection,
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val actionLabel: String? = null,
    val destination: LifeLoopDestination? = null,
    val triggerCapture: Boolean = false
)

@Composable
fun UserManualScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    onNavigate: (LifeLoopDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    var selectedSection by remember { mutableStateOf(ManualSection.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val guides = remember {
        listOf(
            ManualGuideEntry(
                id = "signin_session",
                section = ManualSection.CAPTURE,
                icon = LifeLoopIcons.Shield,
                badge = "Session",
                title = "Google Sign-In & Persistent Session",
                summary = "Your account stays signed in across app restarts and phone reboots.",
                steps = listOf(
                    "Tap Sign in with Google once and choose your Google account.",
                    "Firebase Authentication persists your session securely—you do not need to log in every time you open LifeLoop.",
                    "You only need to sign in again if you tap Sign Out in Profile & Settings or clear app storage."
                ),
                actionLabel = "Open Settings",
                destination = LifeLoopDestination.SETTINGS
            ),
            ManualGuideEntry(
                id = "smart_capture",
                section = ManualSection.CAPTURE,
                icon = LifeLoopIcons.Sparkles,
                badge = "Multimodal",
                title = "Smart Capture & Mandatory Confirmation",
                summary = "Capture text, voice notes, screenshots, or PDFs in English, Hindi, or Hinglish.",
                steps = listOf(
                    "Tap Smart Capture from Home or Inbox, or share text/images/PDFs directly into LifeLoop via Android's Share Sheet.",
                    "Choose Analyze with AI to extract people, amounts, dates, and category, or Save directly to Life Inbox.",
                    "Always review the Extraction Confirmation Sheet (with Date Confidence & duplicate alerts) before confirming—nothing is guessed silently."
                ),
                actionLabel = "Try Smart Capture",
                triggerCapture = true
            ),
            ManualGuideEntry(
                id = "life_inbox",
                section = ManualSection.CAPTURE,
                icon = LifeLoopIcons.Inbox,
                badge = "Triage",
                title = "Life Inbox & Promotion",
                summary = "Keep rough captures separated until you decide where they belong.",
                steps = listOf(
                    "Filter between Unread & Open, Processed, and Archived items, or search by title and summary.",
                    "Edit any capture inline or mark it Processed/Archived.",
                    "Promote items directly into Promise Tracker, Waiting For (with category), or Life Memory."
                ),
                actionLabel = "Open Life Inbox",
                destination = LifeLoopDestination.INBOX
            ),
            ManualGuideEntry(
                id = "promises",
                section = ManualSection.COMMITMENTS,
                icon = LifeLoopIcons.CheckCircle,
                badge = "Commitments",
                title = "Promise Tracker",
                summary = "Track promises Made by me and Made to me with amounts and recurrence.",
                steps = listOf(
                    "Group and filter commitments across Active, Overdue, Deferred, Completed, and Cancelled.",
                    "Include optional monetary/quantity amounts, recurrence (Daily, Weekly, Monthly), and reminder schedules.",
                    "Tap Log Follow-Up to record check-ins or jump directly into Follow-Up Center."
                ),
                actionLabel = "Open Promise Tracker",
                destination = LifeLoopDestination.PROMISES
            ),
            ManualGuideEntry(
                id = "waiting_for",
                section = ManualSection.COMMITMENTS,
                icon = LifeLoopIcons.Clock,
                badge = "Handoffs",
                title = "Waiting For",
                summary = "Monitor deliveries, refunds, bank complaints, approvals, repairs, and repayments.",
                steps = listOf(
                    "Filter pending external dependencies by category (Delivery, Refund, Bank Complaint, Approval, Document, Repair, Response, Repayment).",
                    "Keep a clear Next Action on each item and mark Received once resolved.",
                    "Overdue items surface automatically in Home Dashboard and Daily Briefing."
                ),
                actionLabel = "Open Waiting For",
                destination = LifeLoopDestination.WAITING
            ),
            ManualGuideEntry(
                id = "followup_center",
                section = ManualSection.COMMITMENTS,
                icon = LifeLoopIcons.MessageSquare,
                badge = "3 Languages",
                title = "Follow-Up Center",
                summary = "Generate polite English, Hindi (Devanagari), and Hinglish drafts with manual send.",
                steps = listOf(
                    "Pick any open Promise, pending Waiting item, or type a custom subject.",
                    "Generate drafts in English, Hindi, and Hinglish, edit any wording, and tap Copy or Share.",
                    "LifeLoop opens Android's Share Sheet for WhatsApp, SMS, or Email—it never sends messages automatically."
                ),
                actionLabel = "Open Follow-Up Center",
                destination = LifeLoopDestination.FOLLOW_UP
            ),
            ManualGuideEntry(
                id = "life_memory",
                section = ManualSection.MEMORY_FAMILY,
                icon = LifeLoopIcons.BookOpen,
                badge = "Grounded Q&A",
                title = "Life Memory & Timeline",
                summary = "Ask questions against your own saved history with exact citations.",
                steps = listOf(
                    "Save receipts, service dates, decisions, and key facts in Life Memory with tags and pins.",
                    "Use Ask Life Memory (e.g. 'When did I do car service?') to get answers citing exact saved record IDs and dates.",
                    "Browse Timeline for a unified chronological view of events, open promises, and waiting items."
                ),
                actionLabel = "Open Life Memory",
                destination = LifeLoopDestination.MEMORY
            ),
            ManualGuideEntry(
                id = "family_space",
                section = ManualSection.MEMORY_FAMILY,
                icon = LifeLoopIcons.Users,
                badge = "Shared",
                title = "Family Space",
                summary = "Coordinate household or team commitments in a shared Cloud Firestore space.",
                steps = listOf(
                    "Create a Family Space and invite members by their Google account email.",
                    "Invited members see pending invitations at the top and can Accept or Decline.",
                    "Track shared tasks, promises, and waiting items together in real time."
                ),
                actionLabel = "Open Family Space",
                destination = LifeLoopDestination.FAMILY
            ),
            ManualGuideEntry(
                id = "briefing_widget",
                section = ManualSection.THEMES_PRIVACY,
                icon = LifeLoopIcons.Newspaper,
                badge = "Automation",
                title = "Daily Briefing, Reminders & Widget",
                summary = "Morning priorities, background reminders, and home-screen visibility.",
                steps = listOf(
                    "Open Daily Briefing for today's AI summary alongside live overdue, upcoming, and follow-up lists.",
                    "Configure reminder lead hours and daily digest times in Profile & Settings (uses WorkManager and survives reboots).",
                    "Add the LifeLoop Home Screen Widget to see open counts and launch Quick Capture in one tap."
                ),
                actionLabel = "Open Daily Briefing",
                destination = LifeLoopDestination.BRIEFING
            ),
            ManualGuideEntry(
                id = "themes_privacy",
                section = ManualSection.THEMES_PRIVACY,
                icon = LifeLoopIcons.Palette,
                badge = "6 Themes",
                title = "Themes, AI Consent & JSON Export",
                summary = "Full visual personalization and complete ownership of your data.",
                steps = listOf(
                    "Choose from 6 complete themes (Midnight, Pure Light, Warm Sand, Forest, Ocean, Rose) in Light, Dark, or System mode.",
                    "Your selected theme caches locally for instant startup and syncs to your cloud profile.",
                    "Toggle AI Processing Consent, export your entire workspace as JSON, or delete all data anytime in Profile & Settings."
                ),
                actionLabel = "Customize Appearance",
                destination = LifeLoopDestination.APPEARANCE
            )
        )
    }

    val filteredGuides = guides.filter { entry ->
        val matchesSection = selectedSection == ManualSection.ALL || entry.section == selectedSection
        val matchesQuery = searchQuery.isBlank() ||
            entry.title.contains(searchQuery, ignoreCase = true) ||
            entry.summary.contains(searchQuery, ignoreCase = true) ||
            entry.steps.any { it.contains(searchQuery, ignoreCase = true) }
        matchesSection && matchesQuery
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "User Manual & Architecture",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = "How LifeLoop works end-to-end and how to get the most out of every workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LifeLoopSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search guide topics (e.g. voice, widget, follow-up)...",
                        testTag = "manual_search_bar"
                    )
                    LifeLoopTabs(
                        tabs = ManualSection.entries,
                        selectedTab = selectedSection,
                        tabLabel = { it.label },
                        onTabSelected = { selectedSection = it },
                        testTagPrefix = "manual_section_tab"
                    )
                }
            }

            if (selectedSection == ManualSection.ALL || selectedSection == ManualSection.ARCHITECTURE) {
                item {
                    ArchitectureDiagramCard()
                }
            }

            if (filteredGuides.isEmpty() && selectedSection != ManualSection.ARCHITECTURE) {
                item {
                    LifeLoopEmptyState(
                        icon = LifeLoopIcons.Search,
                        title = "No matching manual topic",
                        description = "Try clearing your search or selecting All Topics.",
                        actionLabel = "Show all topics",
                        onAction = {
                            searchQuery = ""
                            selectedSection = ManualSection.ALL
                        }
                    )
                }
            } else if (selectedSection != ManualSection.ARCHITECTURE) {
                items(filteredGuides, key = { it.id }) { entry ->
                    ManualGuideCard(
                        entry = entry,
                        onActionClick = {
                            when {
                                entry.triggerCapture -> viewModel.triggerQuickCapture()
                                entry.destination != null -> onNavigate(entry.destination)
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchitectureDiagramCard() {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    LifeLoopCard(elevated = true, testTag = "manual_architecture_card") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "System Architecture Flow",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Text(
                    text = "MVVM + Jetpack Compose + Firebase + WorkManager",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
            LifeLoopStatusBadge(text = "Zero-Trust", tone = BadgeTone.BRAND)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArchitectureTierBox(
                stepLabel = "1. Entry & Inputs",
                title = "Google Sign-In · Smart Capture · Share Sheet · Deep Links",
                chips = listOf("Credential Manager", "Voice M4A", "Photo Picker", "PDF")
            )
            ArchitectureConnector()
            ArchitectureTierBox(
                stepLabel = "2. Intelligence & Review",
                title = "LifeLoopViewModel + Firebase AI Logic + Confirmation Sheet",
                chips = listOf("Schema JSON", "Date Confidence", "Duplicate Check", "Offline Fallback")
            )
            ArchitectureConnector()
            ArchitectureTierBox(
                stepLabel = "3. Cloud & Local Persistence",
                title = "LifeLoopRepository → Cloud Firestore + DataStore + Widget Cache",
                chips = listOf("/users/{uid}/...", "/familySpaces", "App Check", "Security Rules")
            )
            ArchitectureConnector()
            ArchitectureTierBox(
                stepLabel = "4. Proactive Surfaces",
                title = "WorkManager Reminders · Daily Briefing · Follow-Up · Home Widget",
                chips = listOf("Lead Alerts", "Reboot Recovery", "EN / HI / Hinglish", "6 Themes")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(radius.sm),
            color = colors.secondaryBackground,
            border = BorderStroke(1.dp, colors.divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Security boundary: Personal records are strictly scoped to your Google UID. Shared Family Space commitments are visible only to accepted space members.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchitectureTierBox(
    stepLabel: String,
    title: String,
    chips: List<String>
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Surface(
        shape = RoundedCornerShape(radius.sm),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stepLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryBrand
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chips.forEach { chip ->
                    LifeLoopStatusBadge(text = chip, tone = BadgeTone.NEUTRAL)
                }
            }
        }
    }
}

@Composable
private fun ArchitectureConnector() {
    val colors = LifeLoopThemeTokens.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(10.dp)
                .background(colors.primaryBrand.copy(alpha = 0.45f))
        )
    }
}

@Composable
private fun ManualGuideCard(
    entry: ManualGuideEntry,
    onActionClick: () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    LifeLoopCard(testTag = "manual_card_${entry.id}") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(radius.sm),
                    color = colors.primaryBrand.copy(alpha = 0.12f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = colors.primaryBrand,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText
                    )
                    Text(
                        text = entry.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            LifeLoopStatusBadge(text = entry.badge, tone = BadgeTone.INFO)
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = colors.divider)
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entry.steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "${index + 1}.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryBrand,
                        modifier = Modifier.width(20.dp)
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (entry.actionLabel != null) {
            Spacer(modifier = Modifier.height(12.dp))
            LifeLoopSecondaryButton(
                text = entry.actionLabel,
                onClick = onActionClick,
                leadingIcon = LifeLoopIcons.ArrowUpRight,
                testTag = "manual_action_${entry.id}"
            )
        }
    }
}
