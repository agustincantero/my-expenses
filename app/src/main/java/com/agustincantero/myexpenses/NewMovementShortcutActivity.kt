package com.agustincantero.myexpenses

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

// Listed by the launcher among the widgets, like WhatsApp Camera; dropping it on the home screen pins a New movement icon with the launcher's own icon shape.
class NewMovementShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shortcut = ShortcutInfoCompat.Builder(this, PINNED_SHORTCUT_ID)
            .setShortLabel(getString(R.string.shortcut_new_movement))
            .setLongLabel(getString(R.string.movement_new_title))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_new_movement))
            .setIntent(Intent(MainActivity.ACTION_NEW_MOVEMENT).setClass(this, MainActivity::class.java))
            .build()
        setResult(RESULT_OK, ShortcutManagerCompat.createShortcutResultIntent(this, shortcut))
        finish()
    }

    private companion object {
        // Different from the manifest shortcut id, which Android does not let the app redefine.
        const val PINNED_SHORTCUT_ID = "new_movement_pinned"
    }
}
