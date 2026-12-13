package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.LifeLoopErrorState
import com.example.ui.components.LifeLoopGhostButton
import com.example.ui.components.LifeLoopPrimaryButton
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.theme.LifeLoopThemeTokens
import kotlinx.coroutines.Job

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var signInJob by remember { mutableStateOf<Job?>(null) }

    val startInteractiveSignIn = {
        if (!isSigningIn) {
            signInJob?.cancel()
            authError = null
            isSigningIn = true
            signInJob = onGoogleSignInClicked(
                context = activityContext,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isSigningIn = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isSigningIn = false
                    authError = msg
                },
                scope = scope,
                onAuthCancelled = { isSigningIn = false }
            )
        }
    }

    val cancelInteractiveSignIn = {
        signInJob?.cancel()
        signInJob = null
        isSigningIn = false
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        val isWide = maxWidth >= 720.dp

        Surface(
            shape = RoundedCornerShape(radius.lg),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .widthIn(max = if (isWide) 840.dp else 440.dp)
                .fillMaxWidth()
        ) {
            if (isWide) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    AuthEditorialPane(
                        modifier = Modifier
                            .weight(1.05f)
                            .background(colors.secondaryBackground)
                            .padding(32.dp)
                    )
                    AuthActionPane(
                        isSigningIn = isSigningIn,
                        authError = authError,
                        onSignInClick = startInteractiveSignIn,
                        onCancelSignIn = cancelInteractiveSignIn,
                        modifier = Modifier
                            .weight(0.95f)
                            .padding(32.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                ) {
                    AuthEditorialPane(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = colors.divider)
                    Spacer(modifier = Modifier.height(24.dp))
                    AuthActionPane(
                        isSigningIn = isSigningIn,
                        authError = authError,
                        onSignInClick = startInteractiveSignIn,
                        onCancelSignIn = cancelInteractiveSignIn,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthEditorialPane(modifier: Modifier = Modifier) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_art_1797169135540),
                contentDescription = "LifeLoop logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(radius.sm))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "LifeLoop",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
                Text(
                    text = "Personal Commitment OS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Keep every promise, quiet the noise.",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.primaryText
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Capture incoming thoughts, track commitments made to and by you, monitor pending handoffs, and start each morning with an editorial briefing.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AuthFeatureRow(LifeLoopIcons.CheckCircle, "Person-grouped Promise Tracker & Waiting For")
            AuthFeatureRow(LifeLoopIcons.BookOpen, "Searchable Life Memory & Timeline")
            AuthFeatureRow(LifeLoopIcons.Newspaper, "Daily Briefing tailored to your active workload")
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    val colors = LifeLoopThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primaryBrand,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
    }
}

@Composable
private fun AuthActionPane(
    isSigningIn: Boolean,
    authError: String?,
    onSignInClick: () -> Unit,
    onCancelSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors

    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
        modifier = modifier
    ) {
        Text(
            text = "Sign in to continue",
            style = MaterialTheme.typography.titleLarge,
            color = colors.primaryText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Your commitments, inbox, memory archive, and selected theme sync securely across sessions.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
        Spacer(modifier = Modifier.height(22.dp))

        if (!authError.isNullOrBlank()) {
            LifeLoopErrorState(
                title = "Sign-in interrupted",
                message = authError,
                onRetry = onSignInClick,
                retryLabel = "Retry Google Sign-In"
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        LifeLoopPrimaryButton(
            text = if (isSigningIn) "Connecting to Google…" else "Sign in with Google",
            onClick = onSignInClick,
            loading = isSigningIn,
            leadingIcon = LifeLoopIcons.User,
            testTag = "google_sign_in_button",
            modifier = Modifier.fillMaxWidth()
        )
        if (isSigningIn) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Loading your Google accounts may take a few seconds if many accounts are signed in on this device.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                LifeLoopGhostButton(
                    text = "Cancel sign-in",
                    onClick = onCancelSignIn,
                    testTag = "cancel_sign_in_button"
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Private per-account workspace protected by Google Sign-In.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}
