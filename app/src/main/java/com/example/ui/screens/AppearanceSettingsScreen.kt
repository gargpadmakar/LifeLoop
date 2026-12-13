package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BadgeTone
import com.example.ui.components.LifeLoopCard
import com.example.ui.components.LifeLoopIconButton
import com.example.ui.components.LifeLoopSegmentedControl
import com.example.ui.components.LifeLoopStatusBadge
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.navigation.LifeLoopWindowSize
import com.example.ui.theme.LifeLoopColors
import com.example.ui.theme.LifeLoopThemeId
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveLifeLoopColors
import com.example.viewmodel.LifeLoopViewModel

@Composable
fun AppearanceSettingsScreen(
    viewModel: LifeLoopViewModel,
    windowSize: LifeLoopWindowSize,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()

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
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxSize()
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LifeLoopIconButton(
                        icon = LifeLoopIcons.ChevronLeft,
                        contentDescription = "Back to Settings",
                        onClick = onBack,
                        testTag = "appearance_back_button"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Preview and apply any of LifeLoop's six crafted themes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }

            // Brightness Mode Control
            item {
                LifeLoopCard {
                    Text(
                        text = "Brightness Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Follow your system preference or lock every theme to light or dark.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LifeLoopSegmentedControl(
                        options = ThemeMode.entries,
                        selectedOption = activeTheme.themeMode,
                        optionLabel = { it.label },
                        onOptionSelected = { mode ->
                            viewModel.updateAppearance(themeMode = mode)
                        },
                        testTagPrefix = "appearance_mode_segment"
                    )
                }
            }

            // 6 Theme Gallery with Live Previews
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Theme Collection",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val columns = when {
                            maxWidth >= 780.dp -> 3
                            maxWidth >= 500.dp -> 2
                            else -> 1
                        }
                        val rows = LifeLoopThemeId.entries.chunked(columns)
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            rows.forEach { rowThemes ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    rowThemes.forEach { theme ->
                                        val previewPalette = resolveLifeLoopColors(
                                            themeId = theme,
                                            themeMode = ThemeMode.entries.first {
                                                // Show each theme in its signature appearance unless user locked a mode
                                                when (activeTheme.themeMode) {
                                                    ThemeMode.SYSTEM -> it == if (theme.signatureDark) ThemeMode.DARK else ThemeMode.LIGHT
                                                    ThemeMode.LIGHT -> it == ThemeMode.LIGHT
                                                    ThemeMode.DARK -> it == ThemeMode.DARK
                                                }
                                            },
                                            systemDark = systemDark
                                        )
                                        ThemePreviewCard(
                                            themeId = theme,
                                            previewColors = previewPalette,
                                            isSelected = activeTheme.themeId == theme,
                                            onSelect = {
                                                val targetMode = if (theme.signatureDark) ThemeMode.DARK else ThemeMode.LIGHT
                                                viewModel.updateAppearance(
                                                    themeId = theme,
                                                    themeMode = targetMode
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(columns - rowThemes.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reduced motion toggle
            item {
                LifeLoopCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reduced motion",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Disable animated theme transitions and micro-motion",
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
        }
    }
}

@Composable
private fun ThemePreviewCard(
    themeId: LifeLoopThemeId,
    previewColors: LifeLoopColors,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Surface(
        shape = RoundedCornerShape(radius.md),
        color = activeColors.cardBackground,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) activeColors.primaryBrand else activeColors.border
        ),
        modifier = modifier
            .clip(RoundedCornerShape(radius.md))
            .clickable(onClick = onSelect)
            .testTag("theme_card_${themeId.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Live Mini-UI Preview Surface
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = previewColors.primaryBackground,
                border = BorderStroke(1.dp, previewColors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(10.dp)
                ) {
                    // Mini nav + brand dot
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.primaryBrand)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(previewColors.primaryText)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.success)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.secondaryAccent)
                            )
                        }
                    }

                    // Mini surface card inside preview
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = previewColors.surface,
                        border = BorderStroke(1.dp, previewColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(68.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(previewColors.primaryText)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(previewColors.mutedText)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(previewColors.primaryBrand)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = themeId.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = activeColors.primaryText
                    )
                    Text(
                        text = themeId.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = activeColors.mutedText
                    )
                }
                if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LifeLoopStatusBadge(text = "Active", tone = BadgeTone.BRAND)
                }
            }
        }
    }
}
