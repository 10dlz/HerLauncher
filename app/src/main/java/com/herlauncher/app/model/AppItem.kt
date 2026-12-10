package com.herlauncher.app.model

import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.os.UserHandle

/**
 * Uniquely identifies an installed launchable activity across user profiles.
 */
data class AppInfo(
    val key: String,
    val label: String,
    val packageName: String,
    val className: String,
    val userHandle: UserHandle,
    val userSerial: Long,
    val isWorkProfile: Boolean,
    val isSystemApp: Boolean,
    val firstInstallTime: Long,
    val category: Int = ApplicationInfo.CATEGORY_UNDEFINED
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, className)

    companion object {
        fun buildKey(packageName: String, className: String, userSerial: Long): String =
            "$packageName/$className#$userSerial"
    }
}

/**
 * Represents a dynamic or static app shortcut exposed on long press.
 */
data class AppShortcutOption(
    val id: String,
    val shortLabel: String,
    val longLabel: String,
    val packageName: String,
    val userHandle: UserHandle
)

/**
 * Represents an installed third-party ADW/Lawnchair-compatible icon pack.
 */
data class IconPackInfo(
    val packageName: String,
    val label: String
)
