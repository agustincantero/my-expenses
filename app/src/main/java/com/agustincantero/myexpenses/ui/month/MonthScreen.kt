package com.agustincantero.myexpenses.ui.month

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.MonthData
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.data.MovementType
import com.agustincantero.myexpenses.ui.components.ErrorNotice
import com.agustincantero.myexpenses.ui.components.LoadError
import com.agustincantero.myexpenses.ui.components.Message
import com.agustincantero.myexpenses.ui.components.ScrollableLoading
import com.agustincantero.myexpenses.ui.components.StaleBanner
import com.agustincantero.myexpenses.ui.components.TabTopBar
import com.agustincantero.myexpenses.ui.components.TotalCard
import com.agustincantero.myexpenses.ui.theme.MyExpensesTheme
import com.agustincantero.myexpenses.util.Format
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@Composable
fun MonthScreen(
    onOpenSettings: () -> Unit,
    onNewMovement: () -> Unit,
    onEditMovement: (Movement) -> Unit,
    viewModel: MonthViewModel = viewModel(factory = MonthViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Runs when the tab opens and every time the app comes back to the foreground.
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    MonthContent(
        state = state,
        onPrevious = viewModel::previousMonth,
        onNext = viewModel::nextMonth,
        onRefresh = viewModel::refresh,
        onOpenSettings = onOpenSettings,
        onNewMovement = onNewMovement,
        onEditMovement = onEditMovement,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthContent(
    state: MonthUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewMovement: () -> Unit,
    onEditMovement: (Movement) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize()) {
        TabTopBar(title = stringResource(R.string.app_name), brand = true)
        Column(
            modifier = Modifier.padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(icon = R.drawable.ic_chevron_left, description = stringResource(R.string.month_previous), onClick = onPrevious)
                Text(
                    text = Format.monthTitle(state.period, locale),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                RoundButton(icon = R.drawable.ic_chevron_right, description = stringResource(R.string.month_next), onClick = onNext)
            }
            TotalCard(label = stringResource(R.string.month_total), totalCents = state.data?.totalCents, locale = locale)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val data = state.data
            val error = state.error
            when {
                data != null -> MovementList(movements = data.movements, error = error, locale = locale, onEdit = onEditMovement)
                error != null -> ErrorNotice(
                    error = error,
                    errorTitle = stringResource(R.string.month_error_title),
                    onRetry = onRefresh,
                    onOpenSettings = onOpenSettings,
                )
                else -> ScrollableLoading()
            }

            FloatingActionButton(
                onClick = onNewMovement,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
            ) {
                // No visible text; TalkBack reads it as "New movement".
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.movement_new_title))
            }
        }
    }
}

@Composable
private fun RoundButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(44.dp),
    ) {
        Icon(painterResource(icon), contentDescription = description, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MovementList(movements: List<Movement>, error: LoadError?, locale: Locale, onEdit: (Movement) -> Unit) {
    val listState = rememberLazyListState()
    val newestId = movements.lastOrNull()?.id

    // The list keeps the row that was on top; without this a newer movement would stay hidden above it.
    LaunchedEffect(newestId) {
        if (listState.firstVisibleItemIndex <= 1) listState.scrollToItem(0)
    }

    // Resolved once here and not in every row, because stringResource queries the context on each call.
    val editLabel = stringResource(R.string.movement_edit_title)

    // The bottom padding keeps the New button from covering the last movement.
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 96.dp)) {
        if (error != null) {
            item(key = "stale", contentType = "stale") { StaleBanner(error) }
        }
        if (movements.isEmpty()) {
            item(key = "empty", contentType = "message") { Message(stringResource(R.string.month_empty)) }
        }
        // The spreadsheet keeps the newest rows at the bottom; the app shows them on top.
        items(movements.asReversed(), key = { it.id }, contentType = { "movement" }) { movement ->
            MovementRow(movement = movement, locale = locale, editLabel = editLabel, onClick = { onEdit(movement) })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun MovementRow(movement: Movement, locale: Locale, editLabel: String, onClick: () -> Unit) {
    val isAdjustment = movement.type == MovementType.ADJUSTMENT
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = editLabel, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = Format.dayMonth(movement.date, locale),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.width(52.dp),
        )
        Text(
            text = movement.category,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        // An adjustment is told apart only by its negative amount in blue.
        Text(
            text = Format.money(if (isAdjustment) -movement.amountCents else movement.amountCents, locale),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isAdjustment) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private val previewState = MonthUiState(
    period = YearMonth.of(2026, 11),
    data = MonthData(
        movements = listOf(
            Movement("1", LocalDate.of(2026, 11, 23), MovementType.EXPENSE, "Supermercado", 29300),
            Movement("2", LocalDate.of(2026, 11, 25), MovementType.ADJUSTMENT, "Supermercado", 15000),
            Movement("3", LocalDate.of(2026, 11, 26), MovementType.EXPENSE, "Comidas y bebidas", 18500),
        ),
        totalCents = 32800,
    ),
)

@Preview(name = "Month", showBackground = true)
@Preview(name = "Month dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MonthPreview() {
    MyExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            MonthContent(previewState, {}, {}, {}, {}, {}, {})
        }
    }
}

@Preview(name = "Offline", showBackground = true)
@Composable
private fun MonthOfflinePreview() {
    MyExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            MonthContent(
                MonthUiState(period = YearMonth.of(2026, 11), error = LoadError(R.string.error_network, LoadError.Kind.OFFLINE)),
                {}, {}, {}, {}, {}, {},
            )
        }
    }
}
