package com.example.smusic.util

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import com.example.smusic.MainActivity
import com.example.smusic.R
import com.example.smusic.data.model.LibraryTab

const val EXTRA_INITIAL_TAB = "com.example.smusic.EXTRA_INITIAL_TAB"

/**
 * Pins a real Home screen shortcut that deep-links straight to the requested [LibraryTab]
 * (matching Samsung Music 16.2.46.0 "Add shortcut on Home screen" on Favorites & Playlists).
 */
fun pinTabShortcut(context: Context, tab: LibraryTab) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        Toast.makeText(context, "Shortcuts require Android 8.0 or newer", Toast.LENGTH_SHORT).show()
        return
    }
    val shortcutManager = context.getSystemService(ShortcutManager::class.java)
    if (shortcutManager == null || !shortcutManager.isRequestPinShortcutSupported) {
        Toast.makeText(context, "Home screen shortcuts are not supported by this launcher", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        putExtra(EXTRA_INITIAL_TAB, tab.name)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val label = when (tab) {
        LibraryTab.FAVORITES -> "Favorites"
        LibraryTab.PLAYLISTS -> "Playlists"
        else -> tab.label
    }
    val info = ShortcutInfo.Builder(context, "tab_shortcut_${tab.name.lowercase()}")
        .setShortLabel(label)
        .setLongLabel("$label - Samsung Music")
        .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
        .setIntent(intent)
        .build()

    val requested = shortcutManager.requestPinShortcut(info, null)
    if (!requested) {
        Toast.makeText(context, "Could not add shortcut", Toast.LENGTH_SHORT).show()
    }
}
