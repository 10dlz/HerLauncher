package com.herlauncher.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Minimal AccessibilityService used exclusively to lock the screen on double-tap
 * (Android 9+ GLOBAL_ACTION_LOCK_SCREEN without disabling fingerprint unlock).
 * Does not inspect or read any screen content (canRetrieveWindowContent=false).
 */
class HerLockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef?.get() === this) instanceRef = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<HerLockAccessibilityService>? = null

        fun lockScreen(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instanceRef?.get() ?: return false
            return runCatching { service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
        }

        fun isEnabled(context: Context): Boolean {
            val flat = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull().orEmpty()
            val expected = ComponentName(context, HerLockAccessibilityService::class.java).flattenToString()
            return flat.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
