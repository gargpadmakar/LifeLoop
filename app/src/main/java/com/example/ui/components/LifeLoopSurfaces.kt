package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular

enum class BadgeTone {
    NEUTRAL, BRAND, SUCCESS, WARNING, ERROR, INFO
}

@Composable
fun LifeLoopCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius
    val shape = RoundedCornerShape(radius.md)

    Surface(
        shape = shape,
        color = if (elevated) colors.elevatedSurface else colors.cardBackground,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = if (elevated && !colors.isDark) 2.dp else 0.dp,
        modifier = modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .let {
                if (onClick != null) {
                    it.clip(shape).clickable(onClick = onClick)
                } else it
            }
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LifeLoopListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
    testTag: String? = null
) {
    val colors = LifeLoopThemeTokens.colors
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .let { if (testTag != null) it.testTag(testTag) else it }
                .let { if (onClick != null) it.clickable(onClick = onClick) else it }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (leading != null) {
                leading()
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                trailing()
            }
        }
        if (showDivider) {
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }
    }
}

@Composable
fun LifeLoopSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = LifeLoopThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
        }
        if (action != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, content = action)
        }
    }
}

@Composable
fun LifeLoopStatusBadge(
    text: String,
    tone: BadgeTone = BadgeTone.NEUTRAL,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    val colors = LifeLoopThemeTokens.colors
    val (bg, fg) = when (tone) {
        BadgeTone.NEUTRAL -> colors.secondaryBackground to colors.secondaryText
        BadgeTone.BRAND -> colors.primaryBrand.copy(alpha = 0.14f) to colors.primaryBrand
        BadgeTone.SUCCESS -> colors.successContainer to colors.success
        BadgeTone.WARNING -> colors.warningContainer to colors.warning
        BadgeTone.ERROR -> colors.errorContainer to colors.error
        BadgeTone.INFO -> colors.infoContainer to colors.info
    }

    Surface(
        shape = RoundedCornerShape(LifeLoopThemeTokens.radius.xs),
        color = bg,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(fg)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun <T> LifeLoopSegmentedControl(
    options: List<T>,
    selectedOption: T,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "segment"
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius
    val reducedMotion = LifeLoopThemeTokens.reducedMotion

    Surface(
        shape = RoundedCornerShape(radius.sm),
        color = colors.secondaryBackground,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selectedOption
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) colors.surface else Color.Transparent,
                    animationSpec = tween(if (reducedMotion) 0 else 150),
                    label = "segmentBg"
                )
                val textColor = if (isSelected) colors.primaryText else colors.secondaryText
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(radius.xs))
                        .background(bgColor)
                        .then(
                            if (isSelected) Modifier.border(1.dp, colors.border, RoundedCornerShape(radius.xs))
                            else Modifier
                        )
                        .semantics {
                            selected = isSelected
                        }
                        .clickable(role = Role.Tab) { onOptionSelected(option) }
                        .testTag("${testTagPrefix}_$index")
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = optionLabel(option),
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun <T> LifeLoopTabs(
    tabs: List<T>,
    selectedTab: T,
    tabLabel: (T) -> String,
    onTabSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    countProvider: ((T) -> Int?)? = null,
    testTagPrefix: String = "tab"
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = tab == selectedTab
            val count = countProvider?.invoke(tab)
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = if (isSelected) colors.primaryBrand else colors.surface,
                border = BorderStroke(1.dp, if (isSelected) colors.primaryBrand else colors.border),
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(radius.sm))
                    .clickable(role = Role.Tab) { onTabSelected(tab) }
                    .testTag("${testTagPrefix}_$index")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = tabLabel(tab),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) colors.onPrimaryBrand else colors.secondaryText,
                        maxLines = 1
                    )
                    if (count != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (isSelected) colors.onPrimaryBrand.copy(alpha = 0.85f) else colors.mutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LifeLoopProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueText: String? = null
) {
    val colors = LifeLoopThemeTokens.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank() || !valueText.isNullOrBlank()) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText,
                    modifier = Modifier.weight(1f)
                )
                if (!valueText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = colors.primaryText
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = colors.primaryBrand,
            trackColor = colors.secondaryBackground,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )
    }
}
