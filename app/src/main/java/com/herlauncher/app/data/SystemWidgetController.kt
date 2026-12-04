package com.herlauncher.app.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import kotlin.math.ceil

data class SystemWidgetProviderEntry(
    val info: AppWidgetProviderInfo,
    val appLabel: String,
    val widgetLabel: String,
    val previewDrawable: Drawable?,
    val spanX: Int,
    val spanY: Int
)

class SystemWidgetController(private val context: Context) {

    companion object {
        const val APP_WIDGET_HOST_ID = 0x484552 // "HER"
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context, APP_WIDGET_HOST_ID)
    private var listening = false

    fun startListening() {
        if (listening) return
        runCatching {
            appWidgetHost.startListening()
            listening = true
        }
    }

    fun stopListening() {
        if (!listening) return
        runCatching {
            appWidgetHost.stopListening()
            listening = false
        }
    }

    fun allocateWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteWidgetId(appWidgetId: Int) {
        if (appWidgetId <= 0) return
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }

    fun bindIfAllowed(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, info.profile, info.provider, null)
        }.getOrDefault(false)
    }

    fun buildBindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        }
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        return runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun createHostView(appWidgetId: Int): AppWidgetHostView? {
        val info = getProviderInfo(appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(context, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        }.getOrNull()
    }

    fun updateWidgetSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        runCatching {
            val w = widthDp.coerceAtLeast(60)
            val h = heightDp.coerceAtLeast(50)
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetOptions(options)
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(options, w, h, w, h)
            }
        }
    }

    fun getInstalledWidgets(gridCols: Int, gridRows: Int): List<SystemWidgetProviderEntry> {
        val pm = context.packageManager
        val providers = runCatching { appWidgetManager.installedProviders }.getOrElse { emptyList() }
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val cellDp = 76f

        return providers.mapNotNull { info ->
            runCatching {
                val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                val appLabel = pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
                    .ifEmpty { info.provider.packageName }
                val widgetLabel = info.loadLabel(pm)?.trim().orEmpty().ifEmpty { appLabel }
                val preview = runCatching {
                    info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0)
                }.getOrNull()

                val minW = (info.minWidth / density).coerceAtLeast(48f)
                val minH = (info.minHeight / density).coerceAtLeast(48f)
                val sx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
                    info.targetCellWidth.coerceIn(1, gridCols)
                } else {
                    ceil(minW / cellDp).toInt().coerceIn(1, gridCols)
                }
                val sy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
                    info.targetCellHeight.coerceIn(1, gridRows)
                } else {
                    ceil(minH / cellDp).toInt().coerceIn(1, gridRows)
                }

                SystemWidgetProviderEntry(
                    info = info,
                    appLabel = appLabel,
                    widgetLabel = widgetLabel,
                    previewDrawable = preview,
                    spanX = sx,
                    spanY = sy
                )
            }.getOrNull()
        }.sortedWith(
            compareBy<SystemWidgetProviderEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.appLabel }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.widgetLabel }
        )
    }
}
