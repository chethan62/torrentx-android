package org.chethan.torrentx

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Enable exactly one launcher alias (Glass or Mono); the other is disabled. */
fun applyLauncherIcon(context: Context, mono: Boolean) {
    val pm = context.packageManager
    val glass = ComponentName(context, "org.chethan.torrentx.GlassLauncher")
    val monoAlias = ComponentName(context, "org.chethan.torrentx.MonoLauncher")
    val flags = PackageManager.DONT_KILL_APP
    val on = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    val off = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    // Set the desired one first so there is never a frame with zero entries.
    pm.setComponentEnabledSetting(if (mono) monoAlias else glass, on, flags)
    pm.setComponentEnabledSetting(if (mono) glass else monoAlias, off, flags)
}

/** "glass" | "mono" for the current prefs value. */
fun launcherIconMode(mono: Boolean): String = if (mono) "mono" else "glass"
