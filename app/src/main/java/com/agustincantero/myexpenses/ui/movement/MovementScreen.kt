package com.agustincantero.myexpenses.ui.movement

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.foundation.layout.fitInside
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.data.MovementType
import com.agustincantero.myexpenses.ui.components.InlineProgress
import com.agustincantero.myexpenses.ui.theme.MyExpensesTheme
import com.agustincantero.myexpenses.util.Format
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@Composable
fun MovementScreen(
    movement: Movement?,
    onClose: () -> Unit,
    viewModel: MovementViewModel = viewModel(factory = MovementViewModel.factory(movement)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var amountText by rememberSaveable { mutableStateOf(movement?.let { Format.amountInput(it.amountCents, locale) } ?: "") }

    // Closing is not suspending work, so it goes in SideEffect and not LaunchedEffect; onClose removes only this screen, so repeating it is harmless.
    if (state.isDone) {
        SideEffect { onClose() }
    }

    MovementContent(
        state = state,
        amountText = amountText,
        locale = locale,
        onAmountChange = {
            amountText = Format.nextAmountInput(amountText, it, locale)
            viewModel.clearError()
        },
        onDateChange = viewModel::onDateChange,
        onTypeChange = viewModel::onTypeChange,
        onCategoryChange = viewModel::onCategoryChange,
        onRetryCategories = viewModel::loadCategories,
        onSave = { viewModel.save(Format.parseAmountToCents(amountText, locale)) },
        onAskDelete = viewModel::askDelete,
        onClose = onClose,
    )

    if (state.showDeleteConfirm && movement != null) {
        DeleteDialog(movement = movement, locale = locale, onConfirm = viewModel::delete, onDismiss = viewModel::dismissDelete)
    }
}

@Composable
private fun MovementContent(
    state: MovementUiState,
    amountText: String,
    locale: Locale,
    onAmountChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onTypeChange: (MovementType) -> Unit,
    onCategoryChange: (String) -> Unit,
    onRetryCategories: () -> Unit,
    onSave: () -> Unit,
    onAskDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val amountCents = Format.parseAmountToCents(amountText, locale)
    val amountInvalid = amountText.isNotBlank() && amountCents == null
    val canSave = amountCents != null && state.category != null && state.isOnline && !state.isBusy
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .fitInside(WindowInsetsRulers.SafeDrawing.current)
            // Tapping empty space releases the amount field and hides the keyboard; taps on buttons and fields still go to them.
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp, end = 12.dp, bottom = 4.dp),
        ) {
            IconButton(onClick = onClose) {
                // This screen is not inside a Surface, so the icon does not inherit the theme color.
                Icon(
                    painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = stringResource(if (state.isNew) R.string.movement_new_title else R.string.movement_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DateField(date = state.date, locale = locale, onDateChange = onDateChange)
            TypeSelector(selected = state.type, onSelect = onTypeChange)
            CategoryField(state = state, onSelect = onCategoryChange, onRetry = onRetryCategories)
            OutlinedTextField(
                value = amountText,
                onValueChange = onAmountChange,
                label = { Text(stringResource(R.string.movement_amount)) },
                placeholder = { Text(stringResource(R.string.movement_amount_placeholder)) },
                singleLine = true,
                isError = amountInvalid,
                supportingText = if (amountInvalid) {
                    {
                        Text(
                            stringResource(
                                R.string.movement_amount_invalid,
                                Format.money(1, locale),
                                Format.money(Format.MAX_AMOUNT_CENTS, locale),
                            ),
                        )
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column(
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val message = when {
                !state.isOnline -> stringResource(R.string.movement_offline)
                state.error != null -> stringResource(state.error)
                else -> null
            }
            if (message != null) {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(
                onClick = onSave,
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                if (state.isSaving) {
                    InlineProgress()
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = stringResource(if (state.isSaving) R.string.movement_saving else R.string.movement_save),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (!state.isNew) {
                TextButton(
                    onClick = onAskDelete,
                    enabled = state.isOnline && !state.isBusy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    if (state.isDeleting) {
                        InlineProgress()
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = stringResource(if (state.isDeleting) R.string.movement_deleting else R.string.movement_delete),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

// The date picker works with midnight in UTC; reading it in local time would give the previous day in Uruguay.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(date: LocalDate, locale: Locale, onDateChange: (LocalDate) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    // A read-only field has no onClick; the press is observed so tapping anywhere on the field opens the calendar.
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { if (it is PressInteraction.Release) showPicker = true }
    }

    OutlinedTextField(
        value = Format.fullDate(date, locale),
        onValueChange = {},
        readOnly = true,
        singleLine = true,
        label = { Text(stringResource(R.string.movement_date)) },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(painterResource(R.drawable.ic_calendar_month), contentDescription = stringResource(R.string.movement_change_date))
            }
        },
        interactionSource = interactionSource,
        modifier = Modifier.fillMaxWidth(),
    )

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            onDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showPicker = false
                    },
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun TypeSelector(selected: MovementType, onSelect: (MovementType) -> Unit) {
    val options = listOf(
        MovementType.EXPENSE to stringResource(R.string.movement_type_expense),
        MovementType.ADJUSTMENT to stringResource(R.string.movement_type_adjustment),
    )
    // Material 3 Expressive connected buttons, which replace segmented buttons; the radio role makes TalkBack read them as one choice out of two.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, (type, label) ->
            ToggleButton(
                checked = type == selected,
                onCheckedChange = { onSelect(type) },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
            ) {
                Text(label)
            }
        }
    }
}

// ExposedDropdownMenuBox anchors the menu to the field and gives it the same width; a standalone DropdownMenu sits on the left with the width of its text.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryField(state: MovementUiState, onSelect: (String) -> Unit, onRetry: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val loading = state.categories.isEmpty() && !state.categoriesFailed
    val enabled = state.categories.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
    ) {
        OutlinedTextField(
            value = state.category.orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.movement_category)) },
            trailingIcon = {
                if (loading) {
                    val description = stringResource(R.string.loading)
                    InlineProgress(Modifier.semantics { contentDescription = description })
                } else {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
        ) {
            state.categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category) },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
    if (state.categoriesFailed) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.movement_categories_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

@Composable
private fun DeleteDialog(movement: Movement, locale: Locale, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val title = when (movement.type) {
                MovementType.EXPENSE -> R.string.movement_delete_title_expense
                MovementType.ADJUSTMENT -> R.string.movement_delete_title_adjustment
            }
            Text(stringResource(title))
        },
        text = {
            Text(
                stringResource(
                    R.string.movement_delete_message,
                    Format.money(movement.amountCents, locale),
                    movement.category,
                    Format.dayMonth(movement.date, locale),
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.movement_delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Preview(name = "Edit", showBackground = true)
@Preview(name = "Edit dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MovementEditPreview() {
    MyExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            MovementContent(
                state = MovementUiState(
                    isNew = false,
                    date = LocalDate.of(2026, 11, 26),
                    type = MovementType.EXPENSE,
                    category = "Comidas y bebidas",
                    categories = listOf("Comidas y bebidas", "Supermercado"),
                ),
                amountText = "185,00",
                locale = Locale.forLanguageTag("es-UY"),
                onAmountChange = {},
                onDateChange = {},
                onTypeChange = {},
                onCategoryChange = {},
                onRetryCategories = {},
                onSave = {},
                onAskDelete = {},
                onClose = {},
            )
        }
    }
}
