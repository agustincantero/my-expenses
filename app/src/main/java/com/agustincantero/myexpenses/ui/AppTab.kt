package com.agustincantero.myexpenses.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.agustincantero.myexpenses.R

// The selected tab uses the filled icon and the others the outlined one, like the Material 3 bar.
enum class AppTab(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    MONTH(R.string.tab_month, R.drawable.ic_calendar_month, R.drawable.ic_calendar_month_filled),
    SUMMARY(R.string.tab_summary, R.drawable.ic_bar_chart, R.drawable.ic_bar_chart),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
}
