package com.herlauncher.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class HerStoreUpdateInfo(
    val latestVersion: String,
    val isUpdateAvailable: Boolean,
    val sizeMb: String,
    val notes: String,
    val apkUrl: String,
    val storeUrl: String = "https://herstore.pages.dev/#app=herlauncher"
)

class UpdateChecker {

    suspend fun checkForUpdate(currentVersion: String): Result<HerStoreUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(VERSION_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) error("HTTP $code")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val latest = json.optString("version").trim()
                val sizeMb = json.optString("sizeMb").trim()
                val notes = json.optString("notes").trim()
                val apkUrl = json.optString("apkUrl", json.optString("url")).trim()
                    .ifEmpty { "https://herstore.pages.dev/download/HerLauncher.apk" }
                HerStoreUpdateInfo(
                    latestVersion = latest.ifEmpty { currentVersion },
                    isUpdateAvailable = compareSemver(latest, currentVersion) > 0,
                    sizeMb = sizeMb,
                    notes = notes,
                    apkUrl = apkUrl
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun compareSemver(a: String, b: String): Int {
        val pa = a.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    companion object {
        const val VERSION_URL = "https://herstore.pages.dev/herlauncher/version.json"
    }
}
