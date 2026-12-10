package com.herlauncher.app.data

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.herlauncher.app.model.AppAnimationStyle
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.AppShortcutOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _appMap = MutableStateFlow<Map<String, AppInfo>>(emptyMap())
    val appMap: StateFlow<Map<String, AppInfo>> = _appMap.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refresh()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = refresh()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = refresh()
        override fun onPackagesAvailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean
        ) = refresh()

        override fun onPackagesUnavailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean
        ) = refresh()
    }

    init {
        launcherApps.registerCallback(callback)
        refresh()
    }

    fun refresh() {
        scope.launch {
            val loaded = queryAllApps()
            _apps.value = loaded
            _appMap.value = loaded.associateBy { it.key }
        }
    }

    private fun queryAllApps(): List<AppInfo> {
        val myPackage = context.packageName
        val myUser = Process.myUserHandle()
        val result = mutableListOf<AppInfo>()

        val profiles = runCatching { userManager.userProfiles }.getOrElse { listOf(myUser) }
        for (user in profiles) {
            val userSerial = userManager.getSerialNumberForUser(user)
            val isWork = user != myUser
            val activities = runCatching {
                launcherApps.getActivityList(null, user)
            }.getOrElse { emptyList() }

            for (activityInfo in activities) {
                val component = activityInfo.componentName
                if (component.packageName == myPackage) continue

                val appInfo = activityInfo.applicationInfo
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = activityInfo.label?.toString()?.trim().orEmpty()
                    .ifEmpty { component.packageName }

                result += AppInfo(
                    key = AppInfo.buildKey(component.packageName, component.className, userSerial),
                    label = label,
                    packageName = component.packageName,
                    className = component.className,
                    userHandle = user,
                    userSerial = userSerial,
                    isWorkProfile = isWork,
                    isSystemApp = isSystem,
                    firstInstallTime = activityInfo.firstInstallTime,
                    category = appInfo.category
                )
            }
        }

        return result
            .distinctBy { it.key }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    fun launchApp(
        app: AppInfo,
        hostView: android.view.View? = null,
        sourceBounds: Rect? = null,
        animationStyle: AppAnimationStyle = AppAnimationStyle.PIXEL_SPRING
    ): Boolean {
        return runCatching {
            val opts = if (hostView != null && sourceBounds != null && animationStyle != AppAnimationStyle.OFF) {
                val loc = IntArray(2)
                hostView.getLocationOnScreen(loc)
                val relX = (sourceBounds.left - loc[0]).coerceAtLeast(0)
                val relY = (sourceBounds.top - loc[1]).coerceAtLeast(0)
                val w = sourceBounds.width().coerceAtLeast(1)
                val h = sourceBounds.height().coerceAtLeast(1)
                when (animationStyle) {
                    AppAnimationStyle.FLUID_ZOOM -> ActivityOptions.makeScaleUpAnimation(hostView, relX, relY, w, h)
                    else -> ActivityOptions.makeClipRevealAnimation(hostView, relX, relY, w, h)
                }.toBundle()
            } else {
                ActivityOptions.makeBasic().toBundle()
            }
            launcherApps.startMainActivity(app.componentName, app.userHandle, sourceBounds, opts)
            true
        }.getOrElse {
            runCatching {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    fun getAppShortcuts(app: AppInfo): List<AppShortcutOption> {
        return runCatching {
            if (!launcherApps.hasShortcutHostPermission()) return emptyList()
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(app.packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            val list: List<ShortcutInfo> = launcherApps.getShortcuts(query, app.userHandle) ?: emptyList()
            list.take(4).map { info ->
                AppShortcutOption(
                    id = info.id,
                    shortLabel = (info.shortLabel ?: info.longLabel ?: info.id).toString(),
                    longLabel = (info.longLabel ?: info.shortLabel ?: info.id).toString(),
                    packageName = info.getPackage(),
                    userHandle = info.userHandle
                )
            }
        }.getOrDefault(emptyList())
    }

    fun launchShortcut(option: AppShortcutOption): Boolean {
        return runCatching {
            launcherApps.startShortcut(
                option.packageName,
                option.id,
                null,
                null,
                option.userHandle
            )
            true
        }.getOrDefault(false)
    }

    fun launchPinnedShortcut(
        packageName: String,
        shortcutId: String,
        bounds: Rect? = null
    ): Boolean {
        return runCatching {
            launcherApps.startShortcut(
                packageName,
                shortcutId,
                bounds,
                null,
                Process.myUserHandle()
            )
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(app: AppInfo) {
        runCatching {
            launcherApps.startAppDetailsActivity(app.componentName, app.userHandle, null, null)
        }.onFailure {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun requestUninstall(app: AppInfo) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun dispose() {
        runCatching { launcherApps.unregisterCallback(callback) }
    }
}
