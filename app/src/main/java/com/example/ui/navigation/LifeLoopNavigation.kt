package com.example.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.icons.LifeLoopIcons

const val ROUTE_HOME = "home"
const val ROUTE_INBOX = "inbox"
const val ROUTE_PROMISES = "promises"
const val ROUTE_WAITING = "waiting"
const val ROUTE_FOLLOWUP = "followup"
const val ROUTE_TIMELINE = "timeline"
const val ROUTE_MEMORY = "memory"
const val ROUTE_BRIEFING = "briefing"
const val ROUTE_FAMILY = "family"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_APPEARANCE = "appearance"
const val ROUTE_USER_MANUAL = "user_manual"

enum class LifeLoopWindowSize {
    COMPACT,
    MEDIUM,
    EXPANDED
}

enum class LifeLoopDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val group: NavGroup
) {
    HOME(ROUTE_HOME, "Home", "Home", LifeLoopIcons.Home, NavGroup.WORKSPACE),
    BRIEFING(ROUTE_BRIEFING, "Daily Briefing", "Briefing", LifeLoopIcons.Newspaper, NavGroup.WORKSPACE),
    INBOX(ROUTE_INBOX, "Life Inbox", "Inbox", LifeLoopIcons.Inbox, NavGroup.WORKSPACE),
    PROMISES(ROUTE_PROMISES, "Promise Tracker", "Promises", LifeLoopIcons.CheckCircle, NavGroup.COMMITMENTS),
    WAITING(ROUTE_WAITING, "Waiting For", "Waiting", LifeLoopIcons.Clock, NavGroup.COMMITMENTS),
    FOLLOW_UP(ROUTE_FOLLOWUP, "Follow-Up Center", "Follow-Up", LifeLoopIcons.MessageSquare, NavGroup.COMMITMENTS),
    TIMELINE(ROUTE_TIMELINE, "Timeline", "Timeline", LifeLoopIcons.Calendar, NavGroup.COMMITMENTS),
    MEMORY(ROUTE_MEMORY, "Life Memory", "Memory", LifeLoopIcons.BookOpen, NavGroup.KNOWLEDGE),
    FAMILY(ROUTE_FAMILY, "Family Space", "Family", LifeLoopIcons.Users, NavGroup.KNOWLEDGE),
    SETTINGS(ROUTE_SETTINGS, "Profile & Settings", "Settings", LifeLoopIcons.Settings, NavGroup.KNOWLEDGE),
    APPEARANCE(ROUTE_APPEARANCE, "Appearance", "Themes", LifeLoopIcons.Palette, NavGroup.KNOWLEDGE),
    USER_MANUAL(ROUTE_USER_MANUAL, "User Manual", "Manual", LifeLoopIcons.FileText, NavGroup.KNOWLEDGE);

    companion object {
        val mobileBottomBarDestinations = listOf(HOME, INBOX, PROMISES, WAITING, SETTINGS)
        val railDestinations = listOf(HOME, INBOX, PROMISES, WAITING, FOLLOW_UP, TIMELINE, MEMORY, BRIEFING, FAMILY, USER_MANUAL, SETTINGS)
        val drawerDestinations = listOf(HOME, BRIEFING, INBOX, PROMISES, WAITING, FOLLOW_UP, TIMELINE, MEMORY, FAMILY, USER_MANUAL, SETTINGS, APPEARANCE)

        fun fromRoute(route: String?): LifeLoopDestination =
            entries.firstOrNull { it.route == route } ?: HOME
    }
}

enum class NavGroup(val title: String) {
    WORKSPACE("Workspace"),
    COMMITMENTS("Commitments"),
    KNOWLEDGE("Knowledge & Sharing")
}
