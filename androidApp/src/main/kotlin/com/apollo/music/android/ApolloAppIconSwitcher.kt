package com.apollo.music.android

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.apollo.music.core.model.ApolloAppIcon

/**
 * Switches Apollo's Android home-screen launcher icon between the 4 original
 * color-shifted Apollo icons using manifest activity-aliases without killing the app.
 */
object ApolloAppIconSwitcher {
    fun applyIcon(context: Context, icon: ApolloAppIcon) {
        val pm = context.packageManager
        val pkg = context.packageName
        ApolloAppIcon.entries.forEach { candidate ->
            val component = ComponentName(pkg, "$pkg.${candidate.aliasSuffix}")
            val desired = if (candidate == icon) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                pm.setComponentEnabledSetting(component, desired, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
