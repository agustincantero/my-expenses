package com.agustincantero.myexpenses.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.ApiException
import com.agustincantero.myexpenses.data.messageRes
import com.agustincantero.myexpenses.util.Format
import java.util.Locale

data class LoadError(@StringRes val message: Int, val kind: Kind) {
    enum class Kind { OFFLINE, MISSING_CREDENTIALS, OTHER }
}

fun Throwable.toLoadError() = LoadError(
    message = messageRes(),
    kind = when (this) {
        is ApiException.Network -> LoadError.Kind.OFFLINE
        is ApiException.MissingCredentials -> LoadError.Kind.MISSING_CREDENTIALS
        else -> LoadError.Kind.OTHER
    },
)

@Composable
fun TotalCard(label: String, totalCents: Long?, locale: Locale, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = totalCents?.let { Format.money(it, locale) } ?: "…",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun StaleBanner(error: LoadError) {
    val text = stringResource(if (error.kind == LoadError.Kind.OFFLINE) R.string.stale_offline else R.string.stale_other)
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

// Wrapped in a scroll so pull to refresh works even when there is no list.
@Composable
fun ErrorNotice(error: LoadError, errorTitle: String, onRetry: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        when (error.kind) {
            LoadError.Kind.OFFLINE -> Notice(
                title = stringResource(R.string.offline_title),
                message = stringResource(R.string.offline_message),
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
            LoadError.Kind.MISSING_CREDENTIALS -> Notice(
                title = stringResource(R.string.missing_credentials_title),
                message = stringResource(error.message),
                actionLabel = stringResource(R.string.action_open_settings),
                onAction = onOpenSettings,
            )
            LoadError.Kind.OTHER -> Notice(
                title = errorTitle,
                message = stringResource(error.message),
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }
    }
}

@Composable
fun Message(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 40.dp),
    )
}
