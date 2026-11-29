package com.agustincantero.myexpenses.ui

import android.content.res.Configuration
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.ui.month.MonthScreen
import com.agustincantero.myexpenses.ui.movement.MovementScreen
import com.agustincantero.myexpenses.ui.settings.SettingsScreen
import com.agustincantero.myexpenses.ui.summary.SummaryScreen
import com.agustincantero.myexpenses.ui.theme.MyExpensesTheme
import kotlinx.serialization.Serializable

@Serializable
data object HomeKey : NavKey

// When editing, the whole movement is passed along so the screen does not have to request it from the script again.
@Serializable
data class MovementKey(val movement: Movement? = null) : NavKey

@Composable
fun MyExpensesApp(startOnNewMovement: Boolean = false) {
    // Opened from the shortcut, New movement is already on top at the start, so Month does not flash first.
    val backStack = rememberNavBackStack(*if (startOnNewMovement) arrayOf(HomeKey, MovementKey()) else arrayOf(HomeKey))
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        predictivePopTransitionSpec = { swipeEdge ->
            // Material: the screen shrinks a little and moves away from the edge the gesture comes from.
            val direction = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1
            ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = scaleOut(targetScale = 0.9f) + slideOutHorizontally { width -> direction * width / 20 },
            )
        },
        entryProvider = entryProvider {
            entry<HomeKey> {
                val lifecycle = LocalLifecycleOwner.current.lifecycle

                // Like dropUnlessResumed from the official recipes: ignores the tap if the screen is no longer active, so a double tap does not open Movement twice.
                fun open(key: NavKey) {
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) backStack.add(key)
                }

                HomeTabs(
                    onNewMovement = { open(MovementKey()) },
                    onEditMovement = { open(MovementKey(it)) },
                )
            }
            entry<MovementKey> { key ->
                Box(Modifier.predictiveBackCorners()) {
                    // Removes this screen and not "the last one", so Save and Back together do not also close the tabs.
                    MovementScreen(movement = key.movement, onClose = { backStack.remove(key) })
                }
            }
        },
    )
}

// Rounds the corners of the screen being left while the back gesture is in progress, as in Material.
@Composable
private fun Modifier.predictiveBackCorners(): Modifier {
    val transition = LocalNavAnimatedContentScope.current.transition
    val radius = transition.animateDp(label = "corner") { state -> if (state == EnterExitState.PostExit) 28.dp else 0.dp }
    // Read in the draw phase, so the gesture does not recompose the screen on every frame.
    return graphicsLayer {
        shape = RoundedCornerShape(radius.value)
        clip = true
    }
}

@Composable
private fun HomeTabs(onNewMovement: () -> Unit, onEditMovement: (Movement) -> Unit) {
    var currentTab by rememberSaveable { mutableStateOf(AppTab.MONTH) }
    val openSettings = { currentTab = AppTab.SETTINGS }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { TabBar(selected = currentTab, onSelect = { currentTab = it }) },
    ) { innerPadding ->
        // consumeWindowInsets keeps imePadding in Settings from adding the tab bar height again when the keyboard opens.
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
        ) {
            when (currentTab) {
                AppTab.MONTH -> MonthScreen(
                    onOpenSettings = openSettings,
                    onNewMovement = onNewMovement,
                    onEditMovement = onEditMovement,
                )
                AppTab.SUMMARY -> SummaryScreen(onOpenSettings = openSettings)
                AppTab.SETTINGS -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun TabBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // ShortNavigationBar is the Material 3 Expressive tab bar for phones; its colors come from the dynamic theme.
        ShortNavigationBar {
            AppTab.entries.forEach { tab ->
                val isSelected = tab == selected
                ShortNavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelect(tab) },
                    icon = {
                        Icon(painterResource(if (isSelected) tab.selectedIcon else tab.icon), contentDescription = null)
                    },
                    label = { Text(stringResource(tab.label)) },
                )
            }
        }
    }
}

@Preview(name = "Light", showSystemUi = true)
@Preview(name = "Dark", showSystemUi = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TabBarPreview() {
    MyExpensesTheme {
        TabBar(selected = AppTab.MONTH, onSelect = {})
    }
}
