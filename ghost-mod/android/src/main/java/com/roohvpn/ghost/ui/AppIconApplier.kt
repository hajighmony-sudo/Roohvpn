package com.roohvpn.ghost.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

/**
 * اعمال آیکون لانچر با enable/disable کردن activity-aliasها.
 * در AndroidManifest برای هر آیکون یک activity-alias با همان نام [AppIcon.activityAlias] لازم است.
 */
object AppIconApplier {
    private const val TAG = "AppIconApplier"

    fun currentId(context: Context): String {
        val prefs = context.getSharedPreferences("rooh_ui", Context.MODE_PRIVATE)
        return prefs.getString(AppIconCatalog.PREF_KEY, AppIconCatalog.DEFAULT_ID)
            ?: AppIconCatalog.DEFAULT_ID
    }

    fun apply(context: Context, iconId: String): Boolean {
        val icon = AppIconCatalog.byId(iconId) ?: return false
        val pm = context.packageManager
        val pkg = context.packageName

        // Disable all aliases first, then enable the selected one
        for (item in AppIconCatalog.all) {
            val cn = ComponentName(pkg, item.activityAlias)
            try {
                val state = if (item.id == icon.id) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP)
            } catch (t: Throwable) {
                Log.w(TAG, "alias missing or failed: ${item.activityAlias} — ${t.message}")
            }
        }

        context.getSharedPreferences("rooh_ui", Context.MODE_PRIVATE)
            .edit()
            .putString(AppIconCatalog.PREF_KEY, icon.id)
            .apply()

        Log.i(TAG, "applied icon=${icon.id} (${icon.titleFa})")
        return true
    }
}
