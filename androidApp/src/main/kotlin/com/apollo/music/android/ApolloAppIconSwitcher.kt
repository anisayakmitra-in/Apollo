package com.apollo.music.android

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.apollo.music.core.model.ApolloAppIcon

/**
 * Switches Apollo's Android home-screen launcher icon between the 4 original
 * color-shifted Apollo icons using manifest activity-aliases without killing the app.
 * Note: manifest namespace is `com.apollo.music.android` while applicationId is `com.apollo.music`.
 */
object ApolloAppIconSwitcher {
    private const val ALIAS_PACKAGE = "com.apollo.music.android"

    fun applyIcon(context: Context, icon: ApolloAppIcon) {
        val pm = context.packageManager
        val pkg = context.packageName

        // Enable target alias FIRST so launcher never loses the app icon
        val targetComponent = ComponentName(pkg, "$ALIAS_PACKAGE.${icon.aliasSuffix}")
        runCatching {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        // Then disable the other 3 aliases
        ApolloAppIcon.entries.filter { it != icon }.forEach { other ->
            val comp = ComponentName(pkg, "$ALIAS_PACKAGE.${other.aliasSuffix}")
            runCatching {
                pm.setComponentEnabledSetting(
                    comp,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
