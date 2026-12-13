package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.theme.LifeLoopThemeTokens

@Composable
fun LifeLoopDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    confirmAction: @Composable () -> Unit,
    dismissAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(radius.lg),
            color = colors.elevatedSurface,
            border = BorderStroke(1.dp, colors.border),
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                content()
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (dismissAction != null) {
                        dismissAction()
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    confirmAction()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeLoopBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.elevatedSurface,
        contentColor = colors.primaryText,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.primaryText
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

data class LifeLoopToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val isError: Boolean = false
)

@Composable
fun LifeLoopToastHost(
    toast: LifeLoopToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius
    val reducedMotion = LifeLoopThemeTokens.reducedMotion

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = if (reducedMotion) fadeIn() else slideInVertically { it / 2 } + fadeIn(),
            exit = if (reducedMotion) fadeOut() else slideOutVertically { it / 2 } + fadeOut()
        ) {
            if (toast != null) {
                Surface(
                    shape = RoundedCornerShape(radius.sm),
                    color = if (toast.isError) colors.errorContainer else colors.elevatedSurface,
                    border = BorderStroke(1.dp, if (toast.isError) colors.error.copy(alpha = 0.5f) else colors.border),
                    shadowElevation = 4.dp,
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (toast.isError) LifeLoopIcons.AlertCircle else LifeLoopIcons.CheckCircle,
                            contentDescription = null,
                            tint = if (toast.isError) colors.error else colors.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = toast.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (toast.isError) colors.error else colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        LifeLoopIconButton(
                            icon = LifeLoopIcons.Close,
                            contentDescription = "Dismiss notification",
                            onClick = onDismiss,
                            tint = colors.mutedText
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeLoopTooltip(
    text: String,
    content: @Composable () -> Unit
) {
    val colors = LifeLoopThemeTokens.colors
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = colors.elevatedSurface,
                contentColor = colors.primaryText
            ) {
                Text(text = text, style = MaterialTheme.typography.bodySmall)
            }
        },
        state = rememberTooltipState(),
        content = content
    )
}
