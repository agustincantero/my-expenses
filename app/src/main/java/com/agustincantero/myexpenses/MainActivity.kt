package com.agustincantero.myexpenses

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.agustincantero.myexpenses.ui.MyExpensesApp
import com.agustincantero.myexpenses.ui.theme.MyExpensesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Without this Android draws a translucent scrim behind the navigation buttons and the tab bar color does not show.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        // The New movement shortcut always starts the app from scratch; when Android recreates the activity the intent is the same, but the screen was already opened and maybe closed.
        val startOnNewMovement = savedInstanceState == null && intent.isNewMovement()
        setContent {
            MyExpensesTheme {
                MyExpensesApp(startOnNewMovement = startOnNewMovement)
            }
        }
    }

    // Reopening the app from recents repeats the shortcut intent, and that should not open a new movement again.
    private fun Intent.isNewMovement() = action == ACTION_NEW_MOVEMENT && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

    companion object {
        // Same action as the shortcut in res/xml/shortcuts.xml.
        const val ACTION_NEW_MOVEMENT = "com.agustincantero.myexpenses.action.NEW_MOVEMENT"
    }
}
