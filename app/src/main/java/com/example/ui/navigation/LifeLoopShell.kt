package com.example.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.InboxSource
import com.example.ui.components.ExtractionConfirmationSheet
import com.example.ui.components.ExtractionUiState
import com.example.ui.components.LifeLoopIconButton
import com.example.ui.components.LifeLoopToastHost
import com.example.ui.components.LifeLoopTooltip
import com.example.ui.components.SmartCaptureModal
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.DailyBriefingScreen
import com.example.ui.screens.FamilySpaceScreen
import com.example.ui.screens.FollowUpCenterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LifeInboxScreen
import com.example.ui.screens.LifeMemoryScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.PromiseTrackerScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.UserManualScreen
import com.example.ui.screens.WaitingForScreen
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.viewmodel.LifeLoopViewModel

@Composable
fun LifeLoopShell(
    viewModel: LifeLoopViewModel,
    navController: NavHostController = rememberNavController()
) {
    val colors = LifeLoopThemeTokens.colors
    val reducedMotion = LifeLoopThemeTokens.reducedMotion
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val pendingRoute by viewModel.pendingNavigationRoute.collectAsStateWithLifecycle()
    val showSmartCapture by viewModel.showSmartCaptureModal.collectAsStateWithLifecycle()
    val incomingShare by viewModel.incomingShareData.collectAsStateWithLifecycle()
    val extractionState by viewModel.extractionUiState.collectAsStateWithLifecycle()
    val aiConsent by viewModel.aiConsentEnabled.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val currentDest = LifeLoopDestination.fromRoute(currentRoute)

    fun navigateToRoute(route: String) {
        val activeRoute = navController.currentBackStackEntry?.destination?.route
        if (activeRoute == route) return
        if (route == ROUTE_HOME) {
            val popped = navController.popBackStack(ROUTE_HOME, inclusive = false)
            if (!popped) {
                navController.navigate(ROUTE_HOME) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateTo(dest: LifeLoopDestination) {
        navigateToRoute(dest.route)
    }

    LaunchedEffect(pendingRoute) {
        val target = pendingRoute
        if (!target.isNullOrBlank()) {
            navigateToRoute(target)
            viewModel.consumePendingRoute()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
    ) {
        val windowSize = when {
            maxWidth >= 840.dp -> LifeLoopWindowSize.EXPANDED
            maxWidth >= 600.dp -> LifeLoopWindowSize.MEDIUM
            else -> LifeLoopWindowSize.COMPACT
        }

        Scaffold(
            containerColor = colors.primaryBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (windowSize == LifeLoopWindowSize.COMPACT) {
                    CompactTopBar(
                        currentDest = currentDest,
                        onNavigate = ::navigateTo
                    )
                }
            },
            bottomBar = {
                if (windowSize == LifeLoopWindowSize.COMPACT && currentDest != LifeLoopDestination.APPEARANCE) {
                    CompactBottomBar(
                        currentDest = currentDest,
                        onNavigate = ::navigateTo
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (windowSize == LifeLoopWindowSize.MEDIUM) {
                        MediumNavRail(
                            currentDest = currentDest,
                            onNavigate = ::navigateTo
                        )
                    } else if (windowSize == LifeLoopWindowSize.EXPANDED) {
                        ExpandedSidebar(
                            currentDest = currentDest,
                            displayName = viewModel.userDisplayName,
                            email = viewModel.userEmail,
                            onNavigate = ::navigateTo
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .let {
                                if (windowSize != LifeLoopWindowSize.COMPACT) it.statusBarsPadding()
                                else it
                            }
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            enterTransition = {
                                if (reducedMotion) EnterTransition.None
                                else fadeIn(tween(180))
                            },
                            exitTransition = {
                                if (reducedMotion) ExitTransition.None
                                else fadeOut(tween(140))
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_HOME) {
                                HomeDashboardScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize,
                                    onNavigate = ::navigateTo
                                )
                            }
                            composable(ROUTE_INBOX) {
                                LifeInboxScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_PROMISES) {
                                PromiseTrackerScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_WAITING) {
                                WaitingForScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_FOLLOWUP) {
                                FollowUpCenterScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_TIMELINE) {
                                TimelineScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_MEMORY) {
                                LifeMemoryScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_BRIEFING) {
                                DailyBriefingScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_FAMILY) {
                                FamilySpaceScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                ProfileSettingsScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize,
                                    onOpenAppearance = { navigateTo(LifeLoopDestination.APPEARANCE) },
                                    onOpenUserManual = { navigateTo(LifeLoopDestination.USER_MANUAL) }
                                )
                            }
                            composable(ROUTE_APPEARANCE) {
                                AppearanceSettingsScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize,
                                    onBack = { navController.navigateUp() }
                                )
                            }
                            composable(ROUTE_USER_MANUAL) {
                                UserManualScreen(
                                    viewModel = viewModel,
                                    windowSize = windowSize,
                                    onNavigate = ::navigateTo
                                )
                            }
                        }
                    }
                }

                LifeLoopToastHost(
                    toast = toast,
                    onDismiss = { viewModel.dismissToast() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                )
            }
        }
    }

    if (showSmartCapture) {
        SmartCaptureModal(
            initialShareData = incomingShare,
            aiConsentEnabled = aiConsent,
            extractionState = extractionState,
            onDismiss = { viewModel.dismissSmartCapture() },
            onDirectSaveInbox = { title, notes, category, attachmentType, attachmentLabel ->
                viewModel.addInboxItem(
                    title = title,
                    notes = notes,
                    category = category,
                    source = InboxSource.QUICK_CAPTURE,
                    attachmentType = attachmentType,
                    attachmentLabel = attachmentLabel
                )
            },
            onAnalyzeWithAi = { rawText, imageUri, pdfUri, audioBytes, attachmentType, attachmentLabel ->
                viewModel.analyzeCaptureWithAi(
                    rawText = rawText,
                    imageUri = imageUri,
                    pdfUri = pdfUri,
                    audioBytes = audioBytes,
                    attachmentType = attachmentType,
                    attachmentLabel = attachmentLabel
                )
            }
        )
    }

    val readyExtraction = extractionState as? ExtractionUiState.Ready
    if (readyExtraction != null) {
        ExtractionConfirmationSheet(
            readyState = readyExtraction,
            onDismiss = { viewModel.dismissExtraction() },
            onConfirmSave = { editedDraft, attachmentType, attachmentLabel ->
                viewModel.confirmAndSaveExtractedDraft(editedDraft, attachmentType, attachmentLabel)
            }
        )
    }
}

@Composable
private fun CompactTopBar(
    currentDest: LifeLoopDestination,
    onNavigate: (LifeLoopDestination) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    var moreExpanded by remember { mutableStateOf(false) }

    Surface(
        color = colors.navigationBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigate(LifeLoopDestination.HOME) }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art_1797169135540),
                        contentDescription = "LifeLoop Home",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (currentDest == LifeLoopDestination.HOME) "LifeLoop" else currentDest.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LifeLoopTooltip("Daily Briefing") {
                        LifeLoopIconButton(
                            icon = LifeLoopIcons.Newspaper,
                            contentDescription = "Daily Briefing",
                            onClick = { onNavigate(LifeLoopDestination.BRIEFING) },
                            tint = if (currentDest == LifeLoopDestination.BRIEFING) colors.primaryBrand else colors.secondaryText,
                            testTag = "topbar_briefing_button"
                        )
                    }
                    LifeLoopTooltip("Follow-Up Center") {
                        LifeLoopIconButton(
                            icon = LifeLoopIcons.MessageSquare,
                            contentDescription = "Follow-Up Center",
                            onClick = { onNavigate(LifeLoopDestination.FOLLOW_UP) },
                            tint = if (currentDest == LifeLoopDestination.FOLLOW_UP) colors.primaryBrand else colors.secondaryText,
                            testTag = "topbar_followup_button"
                        )
                    }
                    LifeLoopTooltip("Life Memory") {
                        LifeLoopIconButton(
                            icon = LifeLoopIcons.BookOpen,
                            contentDescription = "Life Memory",
                            onClick = { onNavigate(LifeLoopDestination.MEMORY) },
                            tint = if (currentDest == LifeLoopDestination.MEMORY) colors.primaryBrand else colors.secondaryText,
                            testTag = "topbar_memory_button"
                        )
                    }
                    Box {
                        LifeLoopIconButton(
                            icon = LifeLoopIcons.MoreVertical,
                            contentDescription = "More destinations",
                            onClick = { moreExpanded = true },
                            tint = colors.secondaryText,
                            testTag = "topbar_more_button"
                        )
                        DropdownMenu(
                            expanded = moreExpanded,
                            onDismissRequest = { moreExpanded = false },
                            modifier = Modifier.background(colors.elevatedSurface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Timeline", color = colors.primaryText) },
                                leadingIcon = {
                                    Icon(LifeLoopIcons.Calendar, contentDescription = null, tint = colors.primaryBrand, modifier = Modifier.size(18.dp))
                                },
                                onClick = { moreExpanded = false; onNavigate(LifeLoopDestination.TIMELINE) }
                            )
                            DropdownMenuItem(
                                text = { Text("Family Space", color = colors.primaryText) },
                                leadingIcon = {
                                    Icon(LifeLoopIcons.Users, contentDescription = null, tint = colors.primaryBrand, modifier = Modifier.size(18.dp))
                                },
                                onClick = { moreExpanded = false; onNavigate(LifeLoopDestination.FAMILY) }
                            )
                            DropdownMenuItem(
                                text = { Text("Appearance & Themes", color = colors.primaryText) },
                                leadingIcon = {
                                    Icon(LifeLoopIcons.Palette, contentDescription = null, tint = colors.primaryBrand, modifier = Modifier.size(18.dp))
                                },
                                onClick = { moreExpanded = false; onNavigate(LifeLoopDestination.APPEARANCE) }
                            )
                            DropdownMenuItem(
                                text = { Text("User Manual", color = colors.primaryText) },
                                leadingIcon = {
                                    Icon(LifeLoopIcons.FileText, contentDescription = null, tint = colors.primaryBrand, modifier = Modifier.size(18.dp))
                                },
                                onClick = { moreExpanded = false; onNavigate(LifeLoopDestination.USER_MANUAL) }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.divider)
        }
    }
}

@Composable
private fun CompactBottomBar(
    currentDest: LifeLoopDestination,
    onNavigate: (LifeLoopDestination) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    Column(modifier = Modifier.background(colors.navigationBackground)) {
        HorizontalDivider(color = colors.divider)
        NavigationBar(
            containerColor = colors.navigationBackground,
            contentColor = colors.primaryText,
            windowInsets = WindowInsets.navigationBars,
            tonalElevation = 0.dp
        ) {
            LifeLoopDestination.mobileBottomBarDestinations.forEach { dest ->
                val selected = currentDest == dest
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(dest) },
                    icon = {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = {
                        Text(
                            text = dest.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primaryBrand,
                        selectedTextColor = colors.primaryBrand,
                        indicatorColor = colors.primaryBrand.copy(alpha = 0.12f),
                        unselectedIconColor = colors.mutedText,
                        unselectedTextColor = colors.mutedText
                    ),
                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
                )
            }
        }
    }
}

@Composable
private fun MediumNavRail(
    currentDest: LifeLoopDestination,
    onNavigate: (LifeLoopDestination) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = colors.navigationBackground,
            contentColor = colors.primaryText,
            windowInsets = WindowInsets.safeDrawing,
            header = {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_art_1797169135540),
                    contentDescription = "LifeLoop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LifeLoopDestination.railDestinations.forEach { dest ->
                    val selected = currentDest == dest ||
                        (dest == LifeLoopDestination.SETTINGS && currentDest == LifeLoopDestination.APPEARANCE)
                    NavigationRailItem(
                        selected = selected,
                        onClick = { onNavigate(dest) },
                        icon = {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = dest.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = colors.primaryBrand,
                            selectedTextColor = colors.primaryBrand,
                            indicatorColor = colors.primaryBrand.copy(alpha = 0.14f),
                            unselectedIconColor = colors.mutedText,
                            unselectedTextColor = colors.mutedText
                        ),
                        modifier = Modifier.testTag("rail_nav_${dest.route}")
                    )
                }
            }
        }
        VerticalDivider(color = colors.divider)
    }
}

@Composable
private fun ExpandedSidebar(
    currentDest: LifeLoopDestination,
    displayName: String?,
    email: String?,
    onNavigate: (LifeLoopDestination) -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Row(modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(248.dp)
                .fillMaxHeight()
                .background(colors.navigationBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_art_1797169135540),
                    contentDescription = "LifeLoop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "LifeLoop",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Personal OS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                NavGroup.entries.forEach { group ->
                    val items = LifeLoopDestination.drawerDestinations.filter { it.group == group }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = group.title.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                        items.forEach { dest ->
                            val selected = currentDest == dest
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(radius.sm))
                                    .background(
                                        if (selected) colors.primaryBrand.copy(alpha = 0.12f)
                                        else Color.Transparent
                                    )
                                    .clickable { onNavigate(dest) }
                                    .testTag("sidebar_nav_${dest.route}")
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = null,
                                    tint = if (selected) colors.primaryBrand else colors.secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.primaryBrand else colors.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.divider)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(radius.sm))
                    .clickable { onNavigate(LifeLoopDestination.SETTINGS) }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = LifeLoopIcons.User,
                    contentDescription = null,
                    tint = colors.primaryBrand,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName ?: "LifeLoop Member",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primaryText
                    )
                    if (!email.isNullOrBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                }
            }
        }
        VerticalDivider(color = colors.divider)
    }
}
