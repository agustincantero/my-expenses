package com.agustincantero.myexpenses.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.agustincantero.myexpenses.R

// Material 3 Expressive indicator for short full-screen waits; wrapped in a scroll so pull to refresh keeps working.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScrollableLoading() {
    val description = stringResource(R.string.loading)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LoadingIndicator(
            modifier = Modifier
                .padding(top = 48.dp)
                .semantics { contentDescription = description },
        )
    }
}

// Small spinner for buttons and rows; it takes the content color, so it follows the gray of a disabled button.
@Composable
fun InlineProgress(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        modifier = modifier.size(18.dp),
        color = LocalContentColor.current,
        strokeWidth = 2.dp,
    )
}
