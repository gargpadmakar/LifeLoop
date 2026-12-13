package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ui.icons.LifeLoopIcons
import com.example.ui.theme.LifeLoopThemeTokens
import com.example.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LifeLoopTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    testTag: String? = null
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isError) colors.error else colors.secondaryText,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotEmpty()) {
                {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText
                    )
                }
            } else null,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
            shape = RoundedCornerShape(radius.sm),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.inputBackground,
                unfocusedContainerColor = colors.inputBackground,
                errorContainerColor = colors.errorContainer.copy(alpha = 0.35f),
                focusedBorderColor = colors.primaryBrand,
                unfocusedBorderColor = colors.border,
                errorBorderColor = colors.error,
                cursorColor = colors.primaryBrand
            ),
            modifier = Modifier
                .fillMaxWidth()
                .let { if (testTag != null) it.testTag(testTag) else it }
        )
        if (!supportingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) colors.error else colors.mutedText
            )
        }
    }
}

@Composable
fun LifeLoopSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_input"
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText
            )
        },
        leadingIcon = {
            Icon(
                imageVector = LifeLoopIcons.Search,
                contentDescription = "Search",
                tint = colors.mutedText,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                LifeLoopIconButton(
                    icon = LifeLoopIcons.Close,
                    contentDescription = "Clear search",
                    onClick = { onQueryChange("") },
                    testTag = "${testTag}_clear"
                )
            }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
        shape = RoundedCornerShape(radius.sm),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.inputBackground,
            unfocusedContainerColor = colors.inputBackground,
            focusedBorderColor = colors.primaryBrand,
            unfocusedBorderColor = colors.border,
            cursorColor = colors.primaryBrand
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    )
}

@Composable
fun <T> LifeLoopDropdownField(
    label: String,
    selectedValue: T,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.secondaryText,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Box {
            Surface(
                shape = RoundedCornerShape(radius.sm),
                color = colors.inputBackground,
                border = BorderStroke(1.dp, if (expanded) colors.primaryBrand else colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(radius.sm))
                    .clickable { expanded = true }
                    .let { if (testTag != null) it.testTag(testTag) else it }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = optionLabel(selectedValue),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = LifeLoopIcons.ChevronDown,
                        contentDescription = "Select $label",
                        tint = colors.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(colors.elevatedSurface)
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = optionLabel(option),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (option == selectedValue) colors.primaryBrand else colors.primaryText
                            )
                        },
                        trailingIcon = if (option == selectedValue) {
                            {
                                Icon(
                                    imageVector = LifeLoopIcons.Check,
                                    contentDescription = null,
                                    tint = colors.primaryBrand,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            onOptionSelected(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeLoopDatePickerField(
    label: String,
    selectedDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = LifeLoopThemeTokens.colors
    val radius = LifeLoopThemeTokens.radius
    var showPicker by remember { mutableStateOf(false) }

    val formattedDate = remember(selectedDateMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(selectedDateMillis))
    }

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.secondaryText,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(radius.sm),
            color = colors.inputBackground,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(radius.sm))
                .clickable { showPicker = true }
                .let { if (testTag != null) it.testTag(testTag) else it }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = LifeLoopIcons.Calendar,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.primaryText,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onDateSelected(it) }
                        showPicker = false
                    }
                ) {
                    Text("Confirm", color = colors.primaryBrand)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancel", color = colors.secondaryText)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = colors.elevatedSurface)
        ) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    containerColor = colors.elevatedSurface,
                    titleContentColor = colors.primaryText,
                    headlineContentColor = colors.primaryText,
                    weekdayContentColor = colors.mutedText,
                    dayContentColor = colors.primaryText,
                    selectedDayContainerColor = colors.primaryBrand,
                    selectedDayContentColor = colors.onPrimaryBrand,
                    todayDateBorderColor = colors.primaryBrand,
                    todayContentColor = colors.primaryBrand
                )
            )
        }
    }
}
