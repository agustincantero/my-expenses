package com.agustincantero.myexpenses.ui.summary

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.MonthTotal
import com.agustincantero.myexpenses.data.Summary
import com.agustincantero.myexpenses.data.YearTotal
import com.agustincantero.myexpenses.ui.components.ErrorNotice
import com.agustincantero.myexpenses.ui.components.Message
import com.agustincantero.myexpenses.ui.components.ScrollableLoading
import com.agustincantero.myexpenses.ui.components.StaleBanner
import com.agustincantero.myexpenses.ui.components.TabTopBar
import com.agustincantero.myexpenses.ui.components.TotalCard
import com.agustincantero.myexpenses.ui.theme.MyExpensesTheme
import com.agustincantero.myexpenses.util.Format
import java.util.Locale

@Composable
fun SummaryScreen(
    onOpenSettings: () -> Unit,
    viewModel: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    SummaryContent(
        state = state,
        onSelectYear = viewModel::selectYear,
        onRefresh = viewModel::refresh,
        onOpenSettings = onOpenSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryContent(
    state: SummaryUiState,
    onSelectYear: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize()) {
        TabTopBar(
            title = stringResource(R.string.tab_summary),
            actions = {
                if (state.years.isNotEmpty()) {
                    YearSelector(year = state.year, years = state.years, onSelect = onSelectYear)
                }
            },
        )
        TotalCard(
            label = stringResource(R.string.summary_total),
            totalCents = state.yearTotalCents,
            locale = locale,
            modifier = Modifier.padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 14.dp),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val error = state.error
            when {
                // There are 12 rows at most; a plain Column is lighter than a lazy list for so few items.
                state.summary != null -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (error != null) StaleBanner(error)
                    if (state.months.isEmpty()) Message(stringResource(R.string.summary_empty))
                    state.months.forEach { entry ->
                        MonthRow(entry = entry, locale = locale)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                error != null -> ErrorNotice(
                    error = error,
                    errorTitle = stringResource(R.string.summary_error_title),
                    onRetry = onRefresh,
                    onOpenSettings = onOpenSettings,
                )
                else -> ScrollableLoading()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearSelector(year: Int, years: List<Int>, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val description = stringResource(R.string.summary_year_description, year)
    // The bar uses a compact button instead of the floating label field, which at 64dp tall does not fit centered.
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(end = 12.dp),
    ) {
        // The anchor opens and closes the menu, so the button's own click does nothing.
        OutlinedButton(
            onClick = {},
            contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .semantics { contentDescription = description },
        ) {
            Text(year.toString(), style = MaterialTheme.typography.titleMedium)
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
        }
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            years.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.toString()) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                    // Same start padding as the button, so the years line up with the selected one.
                    contentPadding = PaddingValues(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun MonthRow(entry: MonthTotal, locale: Locale) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = Format.monthName(entry.month, locale),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = Format.money(entry.totalCents, locale),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private val previewState = SummaryUiState(
    summary = Summary(
        years = listOf(YearTotal(2025, 11668559), YearTotal(2026, 16983506)),
        months = listOf(
            MonthTotal(2026, 9, 594994),
            MonthTotal(2026, 10, 748530),
            MonthTotal(2026, 11, 888159),
        ),
    ),
    selectedYear = 2026,
)

@Preview(name = "Summary", showBackground = true)
@Preview(name = "Summary dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SummaryPreview() {
    MyExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SummaryContent(previewState, {}, {}, {})
        }
    }
}
