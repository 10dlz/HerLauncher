package com.herlauncher.app.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class QuickContactResult(
    val id: String,
    val name: String,
    val phoneNumber: String
)

data class SystemSettingShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String>,
    val action: String
)

object UniversalSearchProvider {

    val systemSettingsShortcuts = listOf(
        SystemSettingShortcut(
            id = "wifi",
            title = "Wi-Fi и сети",
            subtitle = "Настройки подключения",
            keywords = listOf("wifi", "вайфай", "вай-фай", "интернет", "сеть"),
            action = Settings.ACTION_WIFI_SETTINGS
        ),
        SystemSettingShortcut(
            id = "bluetooth",
            title = "Bluetooth",
            subtitle = "Подключённые устройства",
            keywords = listOf("bluetooth", "блютуз", "наушники", "bt"),
            action = Settings.ACTION_BLUETOOTH_SETTINGS
        ),
        SystemSettingShortcut(
            id = "display",
            title = "Экран и яркость",
            subtitle = "Частота 120 Гц, тёмная тема",
            keywords = listOf("экран", "дисплей", "яркость", "120", "гц", "герц", "display"),
            action = Settings.ACTION_DISPLAY_SETTINGS
        ),
        SystemSettingShortcut(
            id = "sound",
            title = "Звук и вибрация",
            subtitle = "Громкость и рингтоны",
            keywords = listOf("звук", "громкость", "рингтон", "вибрация", "sound"),
            action = Settings.ACTION_SOUND_SETTINGS
        ),
        SystemSettingShortcut(
            id = "battery",
            title = "Батарея",
            subtitle = "Энергопотребление и заряд",
            keywords = listOf("батарея", "аккумулятор", "заряд", "battery"),
            action = Intent.ACTION_POWER_USAGE_SUMMARY
        ),
        SystemSettingShortcut(
            id = "storage",
            title = "Память",
            subtitle = "Хранилище устройства",
            keywords = listOf("память", "хранилище", "место", "storage"),
            action = Settings.ACTION_INTERNAL_STORAGE_SETTINGS
        ),
        SystemSettingShortcut(
            id = "apps",
            title = "Приложения",
            subtitle = "Управление установленными программами",
            keywords = listOf("приложения", "уведомления", "apps"),
            action = Settings.ACTION_APPLICATION_SETTINGS
        ),
        SystemSettingShortcut(
            id = "accessibility",
            title = "Специальные возможности",
            subtitle = "Блокировка двойным касанием",
            keywords = listOf("спец", "возможности", "accessibility", "блокировка"),
            action = Settings.ACTION_ACCESSIBILITY_SETTINGS
        ),
        SystemSettingShortcut(
            id = "date",
            title = "Дата и время",
            subtitle = "Часовой пояс и формат 24ч",
            keywords = listOf("дата", "время", "часы", "time", "date"),
            action = Settings.ACTION_DATE_SETTINGS
        )
    )

    fun searchSettings(query: String): List<SystemSettingShortcut> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return systemSettingsShortcuts.filter { s ->
            s.title.lowercase().contains(q) || s.keywords.any { it.contains(q) }
        }.take(3)
    }

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
    }

    suspend fun searchContacts(context: Context, query: String): List<QuickContactResult> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.length < 2 || !hasContactsPermission(context)) return@withContext emptyList()
            val results = mutableListOf<QuickContactResult>()
            val seen = mutableSetOf<String>()

            runCatching {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR " +
                    "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
                val args = arrayOf("%$q%", "%$q%")
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    selection,
                    args,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                    val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext() && results.size < 4) {
                        val id = cursor.getString(idCol).orEmpty()
                        val name = cursor.getString(nameCol)?.trim().orEmpty()
                        val num = cursor.getString(numCol)?.trim().orEmpty()
                        if (name.isNotEmpty() && num.isNotEmpty() && seen.add("$id:$name")) {
                            results += QuickContactResult(id, name, num)
                        }
                    }
                }
            }
            results
        }

    fun dialContact(context: Context, phone: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun smsContact(context: Context, phone: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun openPlayStoreSearch(context: Context, query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=${Uri.encode(clean)}&c=apps"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(marketIntent) }.onFailure {
            runCatching {
                val web = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/search?q=${Uri.encode(clean)}&c=apps")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(web)
            }
        }
    }

    /**
     * Offline unit converter (lengths, weight, data, temperature, time).
     */
    fun convertUnits(raw: String): String? {
        val text = raw.trim().lowercase().replace(",", ".")
        val match = Regex("""^(-?\d+(?:\.\d+)?)\s*([a-zа-я°/]+)\s*(?:в|->|to|=)?\s*([a-zа-я°/]*)$""")
            .matchEntire(text) ?: return null

        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = match.groupValues[2]
        val to = match.groupValues[3]

        fun fmt(v: Double, unit: String): String {
            val s = if (v % 1.0 == 0.0 && v < 1e9) v.toLong().toString()
            else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
            return "$s $unit"
        }

        return when {
            from in setOf("км", "km") && (to.isEmpty() || to in setOf("м", "m")) -> fmt(value * 1000.0, "м")
            from in setOf("м", "m") && (to in setOf("км", "km")) -> fmt(value / 1000.0, "км")
            from in setOf("кг", "kg") && (to.isEmpty() || to in setOf("г", "g")) -> fmt(value * 1000.0, "г")
            from in setOf("г", "g") && (to in setOf("кг", "kg")) -> fmt(value / 1000.0, "кг")
            from in setOf("гб", "gb") && (to.isEmpty() || to in setOf("мб", "mb")) -> fmt(value * 1024.0, "МБ")
            from in setOf("мб", "mb") && (to in setOf("гб", "gb")) -> fmt(value / 1024.0, "ГБ")
            from in setOf("мб", "mb") && to in setOf("кб", "kb") -> fmt(value * 1024.0, "КБ")
            from in setOf("кб", "kb") && to in setOf("б", "b", "байт") -> fmt(value * 1024.0, "Б")
            from in setOf("ч", "час", "h") && (to.isEmpty() || to in setOf("мин", "m", "min")) -> fmt(value * 60.0, "мин")
            from in setOf("мин", "min") && (to in setOf("ч", "h")) -> fmt(value / 60.0, "ч")
            from in setOf("см", "cm") && (to.isEmpty() || to in setOf("мм", "mm")) -> fmt(value * 10.0, "мм")
            from in setOf("см", "cm") && to in setOf("м", "m") -> fmt(value / 100.0, "м")
            from in setOf("дюйм", "дюйма", "дюймов", "in", "inch") && (to.isEmpty() || to in setOf("см", "cm")) -> fmt(value * 2.54, "см")
            from in setOf("м/с", "мс", "m/s") && (to.isEmpty() || to in setOf("км/ч", "кмч", "km/h", "kmh")) -> fmt(value * 3.6, "км/ч")
            from in setOf("км/ч", "кмч", "km/h", "kmh") && (to.isEmpty() || to in setOf("м/с", "мс", "m/s")) -> fmt(value / 3.6, "м/с")
            from in setOf("квт", "kw") && (to.isEmpty() || to in setOf("лс", "hp")) -> fmt(value * 1.35962, "л.с.")
            from in setOf("лс", "hp") && (to.isEmpty() || to in setOf("квт", "kw")) -> fmt(value / 1.35962, "кВт")
            from in setOf("c", "с", "°c") && to in setOf("f", "°f") -> fmt(value * 9.0 / 5.0 + 32.0, "°F")
            from in setOf("c", "с", "°c") && to in setOf("k", "к") -> fmt(value + 273.15, "K")
            from in setOf("f", "°f") && to in setOf("c", "с", "°c") -> fmt((value - 32.0) * 5.0 / 9.0, "°C")
            from in setOf("mi", "миль") -> fmt(value * 1.60934, "км")
            else -> null
        }
    }
}
