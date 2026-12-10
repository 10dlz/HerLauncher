package com.herlauncher.app.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class DeviceHealthSnapshot(
    val batteryPct: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val storageFreeGb: Int = 0,
    val storageTotalGb: Int = 0
)

class DeviceToolsController(private val context: Context) {

    private val cameraManager = runCatching {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }.getOrNull()

    private var torchCameraId: String? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _torchAvailable = MutableStateFlow(false)
    val torchAvailable: StateFlow<Boolean> = _torchAvailable.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _torchEnabled.value = enabled
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                _torchEnabled.value = false
            }
        }
    }

    init {
        runCatching {
            val cm = cameraManager ?: return@runCatching
            torchCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            _torchAvailable.value = torchCameraId != null
            if (torchCameraId != null) {
                cm.registerTorchCallback(torchCallback, mainHandler)
            }
        }
    }

    fun toggleTorch() {
        val id = torchCameraId ?: return
        runCatching {
            val next = !_torchEnabled.value
            cameraManager?.setTorchMode(id, next)
            _torchEnabled.value = next
        }
    }

    fun readDeviceSnapshot(): DeviceHealthSnapshot {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        if (am != null) runCatching { am.getMemoryInfo(memInfo) }
        val totalRamGb = (memInfo.totalMem / (1024f * 1024f * 1024f))
        val usedRamGb = ((memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L) / (1024f * 1024f * 1024f))

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val storageTotalGb = stat?.let { ((it.totalBytes / (1024.0 * 1024.0 * 1024.0)).roundToInt()) } ?: 0
        val storageFreeGb = stat?.let { ((it.availableBytes / (1024.0 * 1024.0 * 1024.0)).roundToInt()) } ?: 0

        return DeviceHealthSnapshot(
            batteryPct = pct,
            isCharging = charging,
            batteryTempC = tempTenths / 10f,
            ramUsedGb = usedRamGb,
            ramTotalGb = totalRamGb,
            storageFreeGb = storageFreeGb,
            storageTotalGb = storageTotalGb
        )
    }

    fun openInternetPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun openBluetoothSettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openVolumePanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_VOLUME)
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun dispose() {
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
    }
}
