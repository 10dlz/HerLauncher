package com.herlauncher.app

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.herlauncher.app.data.LayoutStore
import com.herlauncher.app.data.WallpaperHelper
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.theme.HerLauncherTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class PinShortcutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val request = runCatching { launcherApps.getPinItemRequest(intent) }.getOrNull()
        val shortcut = request?.shortcutInfo

        if (request == null || shortcut == null || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            finish()
            return
        }

        val iconBitmap = runCatching {
            val drawable = launcherApps.getShortcutIconDrawable(shortcut, resources.displayMetrics.densityDpi)
                ?: return@runCatching null
            val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, 128, 128)
            drawable.draw(canvas)
            bmp
        }.getOrNull()

        val label = (shortcut.shortLabel ?: shortcut.longLabel ?: shortcut.id).toString()
        val layoutStore = LayoutStore(applicationContext)
        val seedDefault = WallpaperHelper(applicationContext).getSystemWallpaperSeedColors().primarySeed

        setContent {
            val settings by layoutStore.settingsFlow.collectAsState(initial = LauncherSettings())
            val previewBmp = remember(iconBitmap) { iconBitmap?.asImageBitmap() }

            HerLauncherTheme(settings = settings, effectiveSeedArgb = seedDefault) { scheme, _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text("Добавить ярлык", style = MaterialTheme.typography.titleLarge)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp,
                                            contentDescription = label,
                                            modifier = Modifier.size(48.dp).clip(CircleShape)
                                        )
                                    } else {
                                        Text(label.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        shortcut.`package`,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { finish() },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Отмена")
                                }
                                Button(
                                    onClick = {
                                        CoroutineScope(Dispatchers.IO).launch {
                                            val iconPath = iconBitmap?.let { bmp ->
                                                runCatching {
                                                    val dir = File(filesDir, "pinned_icons").apply { mkdirs() }
                                                    val file = File(dir, "sc_${System.currentTimeMillis()}.png")
                                                    FileOutputStream(file).use { out ->
                                                        bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                                                    }
                                                    file.absolutePath
                                                }.getOrNull()
                                            }
                                            if (request.accept()) {
                                                layoutStore.appendPinnedShortcut(
                                                    packageName = shortcut.`package`,
                                                    shortcutId = shortcut.id,
                                                    label = label,
                                                    iconPath = iconPath,
                                                    cols = settings.gridColumns,
                                                    rows = settings.gridRows
                                                )
                                            }
                                            finish()
                                        }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Добавить")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
