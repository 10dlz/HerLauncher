package com.herlauncher.app.data

import android.content.Context
import android.provider.Settings
import com.herlauncher.app.model.AiProvider
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

enum class AiActionType {
    NONE,
    OPEN_APP,
    TOGGLE_TORCH,
    OPEN_INTERNET,
    OPEN_BLUETOOTH,
    OPEN_VOLUME,
    OPEN_SETTINGS,
    OPEN_STYLE,
    SET_THEME_DARK,
    SET_THEME_LIGHT,
    SET_TIMER,
    SET_ALARM,
    WEB_SEARCH;

    companion object {
        fun fromWire(raw: String): AiActionType = when (raw.trim().lowercase()) {
            "open_app" -> OPEN_APP
            "toggle_torch" -> TOGGLE_TORCH
            "open_internet" -> OPEN_INTERNET
            "open_bluetooth" -> OPEN_BLUETOOTH
            "open_volume" -> OPEN_VOLUME
            "open_settings" -> OPEN_SETTINGS
            "open_style" -> OPEN_STYLE
            "set_theme_dark" -> SET_THEME_DARK
            "set_theme_light" -> SET_THEME_LIGHT
            "set_timer" -> SET_TIMER
            "set_alarm" -> SET_ALARM
            "web_search" -> WEB_SEARCH
            else -> NONE
        }
    }
}

data class AiTrialStatus(
    val used: Int,
    val max: Int,
    val remaining: Int,
    val resetsAtMs: Long = 0L
)

data class AiCandidateApp(
    val label: String,
    val packageName: String,
    val key: String = packageName
)

data class AiHistoryTurn(
    val isUser: Boolean,
    val text: String
)

data class AiParsedReply(
    val action: AiActionType,
    val packageName: String = "",
    val appLabel: String = "",
    val reply: String,
    val usedModel: String = "",
    val usedTrial: Boolean = false,
    val trialStatus: AiTrialStatus? = null,
    val isError: Boolean = false,
    val searchQuery: String = "",
    val copyText: String = "",
    val suggestions: List<String> = emptyList(),
    val timerSeconds: Int = 0,
    val alarmHour: Int = -1,
    val alarmMinute: Int = -1
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val launchedApp: AppInfo? = null,
    val executedActionLabel: String? = null,
    val usedModelLabel: String? = null,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val copyText: String = "",
    val suggestions: List<String> = emptyList(),
    val promptText: String = "",
    val webSearchQuery: String? = null
)

object AiCommandParser {

    private val thinkBlockRegex = Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE)
    private val codeFenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

    private val ruAliasHints: Map<String, List<String>> = mapOf(
        "тг" to listOf("telegram", "телеграм", "org.telegram", "nekogram", "hergram"),
        "телега" to listOf("telegram", "телеграм", "org.telegram"),
        "телеграм" to listOf("telegram", "телеграм", "org.telegram"),
        "херграм" to listOf("hergram", "telegram"),
        "хермакс" to listOf("hermax", "oneme", "макс"),
        "макс" to listOf("hermax", "oneme", "max", "макс"),
        "херток" to listOf("hertok", "tiktok", "musically"),
        "хертуб" to listOf("hertube", "youtube"),
        "херстор" to listOf("herstore"),
        "херлаунчер" to listOf("herlauncher"),
        "тикток" to listOf("tiktok", "hertok", "musically"),
        "ютуб" to listOf("youtube", "ютуб", "vanced", "revanced"),
        "ют" to listOf("youtube"),
        "вк" to listOf("vkontakte", "vk", "вк"),
        "ватсап" to listOf("whatsapp"),
        "вацап" to listOf("whatsapp"),
        "инст" to listOf("instagram"),
        "хром" to listOf("chrome"),
        "браузер" to listOf("chrome", "browser", "firefox", "opera", "yandex"),
        "яндекс" to listOf("yandex"),
        "сбер" to listOf("sber", "sberbank"),
        "тиньк" to listOf("tinkoff", "tbank"),
        "тбанк" to listOf("tinkoff", "tbank"),
        "озон" to listOf("ozon"),
        "вб" to listOf("wildberries"),
        "дискорд" to listOf("discord"),
        "стим" to listOf("steam"),
        "спотифай" to listOf("spotify"),
        "музыка" to listOf("music", "spotify", "yandex.music", "музыка"),
        "камера" to listOf("camera", "камера"),
        "галерея" to listOf("gallery", "photos", "галерея", "фото"),
        "фото" to listOf("photos", "gallery", "фото"),
        "телефон" to listOf("dialer", "telecom", "phone", "телефон", "контакты"),
        "звонилка" to listOf("dialer", "phone", "телефон"),
        "часы" to listOf("clock", "deskclock", "часы"),
        "будильник" to listOf("clock", "deskclock", "часы"),
        "калькулятор" to listOf("calculator", "калькулятор"),
        "заметки" to listOf("notes", "keep", "заметки"),
        "карты" to listOf("maps", "2gis", "яндекс.карты", "карты"),
        "почта" to listOf("gmail", "mail", "почта"),
        "плеймаркет" to listOf("vending", "play", "store"),
        "настройки" to listOf("settings", "настройки")
    )

    private val openTriggerPrefixes = listOf(
        "открой ", "запусти ", "включи ", "вруби ", "зайди в ", "открывай ", "open ", "launch ", "start "
    )

    fun stripReasoning(raw: String): String {
        return thinkBlockRegex.replace(raw, "").trim()
    }

    /** Extracts strict or fenced JSON payload using pure Kotlin (no Android JSONObject dependency). */
    fun parseModelText(rawText: String, modelUsed: String = ""): AiParsedReply {
        val cleaned = stripReasoning(rawText)
        if (cleaned.isBlank()) {
            return AiParsedReply(
                action = AiActionType.NONE,
                reply = "Мяу! Не получил ответ от модели, попробуй ещё раз.",
                usedModel = modelUsed
            )
        }

        val candidates = mutableListOf<String>()
        codeFenceRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()?.let { candidates += it }
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            candidates += cleaned.substring(firstBrace, lastBrace + 1)
        }
        candidates += cleaned

        for (candidate in candidates) {
            val fields = extractFlatJsonStringFields(candidate)
            if (fields.isNotEmpty() && (fields.containsKey("action") || fields.containsKey("reply") || fields.containsKey("packageName"))) {
                val action = AiActionType.fromWire(fields["action"].orEmpty())
                val pkg = fields["packageName"].orEmpty().trim()
                val label = fields["appLabel"].orEmpty().trim()
                val searchQuery = fields["searchQuery"].orEmpty().trim()
                val copyText = fields["copyText"].orEmpty().trim()
                val suggestions = extractJsonStringArray(candidate, "suggestions")
                val timerSeconds = fields["timerSeconds"]?.toIntOrNull()?.coerceIn(0, 86400) ?: 0
                val alarmHour = fields["alarmHour"]?.toIntOrNull()?.takeIf { it in 0..23 } ?: -1
                val alarmMinute = fields["alarmMinute"]?.toIntOrNull()?.takeIf { it in 0..59 } ?: -1
                val reply = fields["reply"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: fields["answer"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: fields["text"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: if (action == AiActionType.OPEN_APP) {
                        val name = label.ifBlank { pkg }.ifBlank { "приложение" }
                        "Открываю $name!"
                    } else {
                        "Мяу! Готово."
                    }
                return AiParsedReply(
                    action = action,
                    packageName = pkg,
                    appLabel = label,
                    reply = reply,
                    usedModel = modelUsed,
                    searchQuery = searchQuery,
                    copyText = copyText,
                    suggestions = suggestions,
                    timerSeconds = timerSeconds,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute
                )
            }
        }

        return AiParsedReply(
            action = AiActionType.NONE,
            reply = cleaned,
            usedModel = modelUsed
        )
    }

    /** Lightweight pure-Kotlin JSON string property reader for `{"k":"v",...}` objects. */
    internal fun extractFlatJsonStringFields(json: String): Map<String, String> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return emptyMap()
        val result = linkedMapOf<String, String>()
        var i = 1
        val n = trimmed.length - 1

        fun skipWs() {
            while (i < n && trimmed[i].isWhitespace()) i++
        }

        fun readJsonString(): String? {
            if (i >= n || trimmed[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < n) {
                val ch = trimmed[i++]
                when {
                    ch == '\\' && i < n -> {
                        when (val esc = trimmed[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'u' -> {
                                if (i + 4 <= n) {
                                    val code = trimmed.substring(i, i + 4).toIntOrNull(16)
                                    if (code != null) {
                                        sb.append(code.toChar())
                                        i += 4
                                    }
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    ch == '"' -> return sb.toString()
                    else -> sb.append(ch)
                }
            }
            return null
        }

        while (i < n) {
            skipWs()
            if (i >= n) break
            if (trimmed[i] == ',') {
                i++
                continue
            }
            if (trimmed[i] != '"') {
                i++
                continue
            }
            val key = readJsonString() ?: break
            skipWs()
            if (i >= n || trimmed[i] != ':') continue
            i++
            skipWs()
            if (i >= n) break
            when (trimmed[i]) {
                '"' -> {
                    val value = readJsonString() ?: break
                    result[key] = value
                }
                '{' -> {
                    var depth = 0
                    while (i < n) {
                        val c = trimmed[i++]
                        if (c == '"') {
                            i--
                            readJsonString()
                        } else if (c == '{') depth++
                        else if (c == '}') {
                            depth--
                            if (depth <= 0) break
                        }
                    }
                }
                '[' -> {
                    var depth = 0
                    while (i < n) {
                        val c = trimmed[i++]
                        if (c == '"') {
                            i--
                            readJsonString()
                        } else if (c == '[') depth++
                        else if (c == ']') {
                            depth--
                            if (depth <= 0) break
                        }
                    }
                }
                else -> {
                    val start = i
                    while (i < n && trimmed[i] != ',' && trimmed[i] != '}') i++
                    val rawVal = trimmed.substring(start, i).trim()
                    if (rawVal != "null") result[key] = rawVal
                }
            }
        }
        return result
    }

    /** Pure-Kotlin extractor for a flat string array field like `"suggestions":["a","b"]`. */
    internal fun extractJsonStringArray(json: String, fieldName: String): List<String> {
        val keyPattern = Regex("\"${Regex.escape(fieldName)}\"\\s*:\\s*\\[")
        val match = keyPattern.find(json) ?: return emptyList()
        val out = mutableListOf<String>()
        var i = match.range.last + 1
        val n = json.length
        while (i < n && out.size < 3) {
            while (i < n && (json[i].isWhitespace() || json[i] == ',')) i++
            if (i >= n || json[i] == ']') break
            if (json[i] != '"') {
                i++
                continue
            }
            i++
            val sb = StringBuilder()
            while (i < n) {
                val ch = json[i++]
                when {
                    ch == '\\' && i < n -> {
                        when (val esc = json[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            else -> sb.append(esc)
                        }
                    }
                    ch == '"' -> break
                    else -> sb.append(ch)
                }
            }
            val item = sb.toString().trim().take(42)
            if (item.isNotEmpty()) out += item
        }
        return out
    }

    fun selectCandidateApps(
        prompt: String,
        apps: List<AppInfo>,
        getDisplayLabel: (AppInfo) -> String,
        recentKeys: List<String> = emptyList(),
        launchCounts: Map<String, Int> = emptyMap(),
        limit: Int = 65
    ): List<AiCandidateApp> {
        val candidates = apps.map { app ->
            AiCandidateApp(
                label = getDisplayLabel(app).trim().ifEmpty { app.label },
                packageName = app.packageName,
                key = app.key
            )
        }
        return selectCandidates(prompt, candidates, recentKeys, launchCounts, limit)
    }

    fun selectCandidates(
        prompt: String,
        candidates: List<AiCandidateApp>,
        recentKeys: List<String> = emptyList(),
        launchCounts: Map<String, Int> = emptyMap(),
        limit: Int = 65
    ): List<AiCandidateApp> {
        if (candidates.isEmpty()) return emptyList()
        val tokens = tokenizePrompt(prompt)
        val expandedHints = expandHints(tokens)

        val recentSet = recentKeys.withIndex().associate { it.value to it.index }
        val scored = candidates.map { item ->
            val label = item.label.trim()
            val lowerLabel = label.lowercase()
            val lowerPkg = item.packageName.lowercase()
            var score = 0
            for (hint in expandedHints) {
                if (lowerLabel == hint) score += 120
                else if (lowerLabel.startsWith(hint)) score += 75
                else if (lowerLabel.contains(hint)) score += 45
                if (lowerPkg.contains(hint)) score += 35
            }
            recentSet[item.key]?.let { rank -> score += (20 - rank).coerceAtLeast(1) }
            score += ((launchCounts[item.key] ?: 0).coerceAtMost(40)) / 2
            score to item
        }

        return scored
            .sortedWith(compareByDescending<Pair<Int, AiCandidateApp>> { it.first }.thenBy { it.second.label })
            .distinctBy { it.second.packageName }
            .take(limit)
            .map { it.second }
    }

    fun resolveAppMatch(
        packageName: String,
        appLabel: String,
        apps: List<AppInfo>,
        getDisplayLabel: (AppInfo) -> String
    ): AppInfo? {
        if (apps.isEmpty()) return null
        val matched = resolveCandidateMatch(
            packageName = packageName,
            appLabel = appLabel,
            candidates = apps.map { AiCandidateApp(getDisplayLabel(it).ifEmpty { it.label }, it.packageName, it.key) }
        ) ?: return null
        return apps.firstOrNull { it.key == matched.key }
            ?: apps.firstOrNull { it.packageName.equals(matched.packageName, ignoreCase = true) }
    }

    fun resolveCandidateMatch(
        packageName: String,
        appLabel: String,
        candidates: List<AiCandidateApp>
    ): AiCandidateApp? {
        if (candidates.isEmpty()) return null
        val pkgClean = packageName.trim()
        if (pkgClean.isNotEmpty()) {
            candidates.firstOrNull { it.packageName.equals(pkgClean, ignoreCase = true) }?.let { return it }
            candidates.firstOrNull { it.packageName.contains(pkgClean, ignoreCase = true) }?.let { return it }
        }
        val labelClean = appLabel.trim()
        if (labelClean.isNotEmpty()) {
            candidates.firstOrNull { it.label.equals(labelClean, ignoreCase = true) }?.let { return it }
            candidates.firstOrNull { it.label.contains(labelClean, ignoreCase = true) }?.let { return it }
        }
        return null
    }

    fun tryOfflineIntent(
        prompt: String,
        apps: List<AppInfo>,
        getDisplayLabel: (AppInfo) -> String
    ): AiParsedReply? {
        val candidates = apps.map { AiCandidateApp(getDisplayLabel(it).ifEmpty { it.label }, it.packageName, it.key) }
        return tryOfflineIntentCandidates(prompt, candidates)
    }

    fun tryOfflineIntentCandidates(
        prompt: String,
        candidates: List<AiCandidateApp>
    ): AiParsedReply? {
        val lower = prompt.trim().lowercase()
        if (lower.isBlank()) return null

        if (lower.contains("фонарик") || lower.contains("flashlight") || lower.contains("вспышк")) {
            return AiParsedReply(
                action = AiActionType.TOGGLE_TORCH,
                reply = "Переключаю фонарик!"
            )
        }
        if ((lower.contains("вайфай") || lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("интернет")) &&
            (lower.contains("откр") || lower.contains("настр") || lower.contains("включ") || lower.contains("покаж"))
        ) {
            return AiParsedReply(
                action = AiActionType.OPEN_INTERNET,
                reply = "Открываю панель интернета и Wi-Fi!"
            )
        }
        if ((lower.contains("блютуз") || lower.contains("bluetooth")) &&
            (lower.contains("откр") || lower.contains("настр") || lower.contains("включ"))
        ) {
            return AiParsedReply(
                action = AiActionType.OPEN_BLUETOOTH,
                reply = "Открываю настройки Bluetooth!"
            )
        }
        if (lower.contains("громкост") || (lower.contains("звук") && (lower.contains("панел") || lower.contains("настр") || lower.contains("гром")))) {
            return AiParsedReply(
                action = AiActionType.OPEN_VOLUME,
                reply = "Открываю панель громкости!"
            )
        }
        if (lower.contains("настройки лаунчера") || lower.contains("настройки херлаунчера") || lower.contains("настройки herlauncher")) {
            return AiParsedReply(
                action = AiActionType.OPEN_SETTINGS,
                reply = "Открываю настройки HerLauncher!"
            )
        }
        if ((lower.contains("обои") || lower.contains("стиль") || lower.contains("жидкое стекло")) &&
            (lower.contains("откр") || lower.contains("настр") || lower.contains("покаж"))
        ) {
            return AiParsedReply(
                action = AiActionType.OPEN_STYLE,
                reply = "Открываю «Обои и стиль»!"
            )
        }
        val hasThemeTrigger = lower.contains("включ") || lower.contains("постав") || lower.contains("сдела") || lower.contains("переключ")
        if (hasThemeTrigger && (lower.contains("тёмную тему") || lower.contains("темную тему") || lower.contains("тёмная тема") || lower.contains("темная тема"))) {
            return AiParsedReply(
                action = AiActionType.SET_THEME_DARK,
                reply = "Включаю тёмную тему в HerLauncher!"
            )
        }
        if (hasThemeTrigger && (lower.contains("светлую тему") || lower.contains("светлая тема") || lower.contains("дневную тему"))) {
            return AiParsedReply(
                action = AiActionType.SET_THEME_LIGHT,
                reply = "Включаю светлую тему в HerLauncher!"
            )
        }
        if (lower.contains("таймер") || lower.startsWith("засеки")) {
            val match = Regex("""(\d{1,4})\s*(ч|час\w*|мин\w*|м\b|сек\w*|с\b)?""").find(lower)
            val rawNum = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val unit = match?.groupValues?.getOrNull(2).orEmpty()
            val seconds = when {
                rawNum <= 0 -> 0
                unit.startsWith("ч") -> rawNum * 3600
                unit.startsWith("с") -> rawNum
                else -> rawNum * 60
            }.coerceIn(0, 86400)
            val replyText = if (seconds > 0) "Ставлю таймер!" else "Открываю таймер!"
            return AiParsedReply(
                action = AiActionType.SET_TIMER,
                timerSeconds = seconds,
                reply = replyText
            )
        }
        if (lower.contains("будильник") || lower.contains("разбуди")) {
            val hm = Regex("""(\d{1,2})\s*[:.]\s*(\d{2})""").find(lower)
            val hourOnly = if (hm == null) Regex("""(?:в|на)\s*(\d{1,2})(?:\s*час|\b)""").find(lower) else null
            val h = hm?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: hourOnly?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: -1
            val m = hm?.groupValues?.getOrNull(2)?.toIntOrNull() ?: if (h in 0..23) 0 else -1
            if (h in 0..23 && m in 0..59) {
                return AiParsedReply(
                    action = AiActionType.SET_ALARM,
                    alarmHour = h,
                    alarmMinute = m,
                    reply = String.format(java.util.Locale.US, "Ставлю будильник на %02d:%02d!", h, m)
                )
            }
            return AiParsedReply(
                action = AiActionType.SET_ALARM,
                reply = "Открываю будильники!"
            )
        }
        val webPrefixes = listOf("погугли ", "загугли ", "найди в интернете ", "найди в гугле ", "поиск в интернете ")
        for (wp in webPrefixes) {
            val idx = lower.indexOf(wp)
            if (idx >= 0) {
                val q = prompt.substring(idx + wp.length).trim()
                if (q.isNotEmpty()) {
                    return AiParsedReply(
                        action = AiActionType.WEB_SEARCH,
                        searchQuery = q,
                        reply = "Ищу в интернете: $q"
                    )
                }
            }
        }

        val hasOpenTrigger = openTriggerPrefixes.any { lower.startsWith(it) || lower.contains(" $it") }
        val targetPhrase = extractTargetAppPhrase(lower)
        val queryCandidates = buildList {
            if (targetPhrase.isNotEmpty()) add(targetPhrase)
            addAll(tokenizePrompt(targetPhrase.ifEmpty { lower }))
        }
        val hints = expandHints(queryCandidates)

        val matched = candidates
            .map { item ->
                val disp = item.label.lowercase()
                val pkg = item.packageName.lowercase()
                var score = 0
                for (h in hints) {
                    if (h.length < 2) continue
                    when {
                        disp == h -> score += 150
                        disp.startsWith(h) -> score += 100
                        disp.contains(h) -> score += 70
                        pkg.contains(".$h") || pkg.endsWith(h) -> score += 60
                        pkg.contains(h) && h.length >= 3 -> score += 45
                    }
                }
                score to item
            }
            .filter { it.first >= 65 }
            .maxByOrNull { it.first }
            ?.second

        if (matched != null && (hasOpenTrigger || hints.any { matched.label.equals(it, ignoreCase = true) })) {
            return AiParsedReply(
                action = AiActionType.OPEN_APP,
                packageName = matched.packageName,
                appLabel = matched.label,
                reply = "Открываю ${matched.label}!"
            )
        }

        return null
    }

    internal fun extractTargetAppPhrase(lowerPrompt: String): String {
        var s = lowerPrompt
            .replace("пожалуйста", "")
            .replace("пж", "")
            .replace("брат", "")
            .replace(Regex("^(?:котик|herai|херай|хер\\s*ай)[,!\\s]*"), "")
            .trim(' ', ',', '.', '!', '?')
        for (prefix in openTriggerPrefixes) {
            val idx = s.indexOf(prefix)
            if (idx >= 0) {
                s = s.substring(idx + prefix.length).trim()
                break
            }
        }
        return s
            .replace(Regex("^(?:котик|herai|херай|хер\\s*ай)[,!\\s]+"), "")
            .trim(' ', ',', '.', '!', '?')
    }

    private const val HER_ECOSYSTEM_OVERVIEW =
        "ОБЗОР ЭКОСИСТЕМЫ HER (herstore.pages.dev · автор @dlz10):\n" +
            "1. HerLauncher (com.herlauncher.app, @HerDlz10) — лаунчер Material You 3 + Apple Liquid Glass (AGSL) с HerAi (котик HerMax). Настройки: удержание пустого места → Настройки или шестерёнка в меню.\n" +
            "2. HerMax (ru.oneme.app, v2.7.0, MAX 26.34.1, @HerMaxs) — мод MAX (удалить оригинал перед установкой). Настройки: Настройки MAX → HerMax Studio (вкладки: Обзор, Каталог, Профиль, Дизайн, Шрифты, Огоньки, Приватность, Система).\n" +
            "3. HerGram (xyz.dlz10.hergram, v2.4.1, Telegram 13.1.1, @HerGramMod) — мод Telegram (ставится рядом с оригиналом). Настройки: Настройки Telegram → HerGram Studio.\n" +
            "4. HerTok (com.zhiliaoapp.musically, v3.0.0, TikTok 48.0.3, @HerT0k) — мод TikTok (удалить оригинал). Настройки: Настройки TikTok → верхняя вкладка «HerTok» или плавающая кнопка в ленте → HerTok Studio.\n" +
            "5. HerTube (xyz.dlz10.hertube, v2.1.0, @HerDlz10) — нативный YouTube на Compose + Media3 со встроенным обходом без VPN (ставится рядом с оригиналом). Настройки: кнопка «Studio» в шапке.\n" +
            "6. HerStore (herstore.pages.dev / HerStoreApp, @HerDlz10) — каталог APK с SHA-256, зеркалом GitHub, активацией кодов значков и чатами."

    private val herAppGuides: LinkedHashMap<String, Pair<Regex, String>> = linkedMapOf(
        "herlauncher" to (
            Regex("(herlauncher|херлаунчер|лаунчер|док|жидк\\w*\\s+стекл|liquid\\s*glass|два\\s+стекл|обои\\s+и\\s+стил|смарт[\\s-]*хаб|лепесток|глава\\s+рабоч|виджет|сетк\\w*\\s+рабоч|свайп\\s+вниз|двойн\\w*\\s+касан|скрыт\\w*\\s+прилож|herai|херай|хер\\s*ай)", RegexOption.IGNORE_CASE) to
                "=== HERLAUNCHER (com.herlauncher.app) ===\n" +
                "• Обои и стиль (вкладки: Пресеты, Цвета, Стекло, Значки + «Обои из галереи» → Системные / Только в HerLauncher): Пресеты (Pixel 13, Liquid Glass, Минимализм, Her Violet), Тема (Системная/Светлая/Тёмная/По расписанию); Цвета (Цвета обоев/Из фото/Свой цвет, стили Pixel/Насыщенный/Пастельный/Контрастный/Монохром); Стекло (Жидкое стекло AGSL Android 13+ / Матовое, режим «Два стекла», Преломление линзы, Хроматическая дисперсия, Плотность, Размытие, Оттенок, Скругление, Блик по контуру, Сетка проверки линзы, Стеклянные виджеты, Параллакс); Значки (6 форм в т.ч. Лепесток, Оригинальные/Тематические/Все в Material You, Размер, Вид папок Сетка 2×2/Обложка, Крупные папки 2×2 на рабочем столе через удержание папки, Сетка, Колонки 4/5).\n" +
                "• Наборы значков (Icon Packs); Анимации (Пружина Pixel / Глубокий зум / Быстрая / Выкл., скорость 0.5×–1.6×, Эффект перелистывания страниц: Обычный/Глубина/3D Куб/Карусель/Карточки, Зум обоев при запуске).\n" +
                "• Главный экран и жесты: Верхняя панель (Глава: Pixel/Expressive/Медиа/Компактный, Мини-плеер, Погода и город), встроенные стеклянные виджеты (Часы, Погода, Медиаплеер, Быстрые тумблеры, Календарь, Батарея, Заметка), Левая смарт-страница («Смарт-хаб слева»: плеер, фонарик/Wi-Fi/громкость/ОЗУ, заметка), Заблокировать сетку, Поиск в доке, Подписи, Затемнять обои, Скрыть строку состояния, Свайп вниз (Шторка/Поиск/HerAi/Откл.), Двойное касание (Откл./Блокировка экрана/HerAi/Поиск/Шторка).\n" +
                "• Меню приложений: Рекомендуемые, Категории сверху, Колонки (4/5), Поиск контактов, Настройки и конвертер, Скрытые приложения (биометрия/PIN, «Скрыть вкладку «Скрытые»» → открывается по слову «скрытые»/«hidden»).\n" +
                "• Уведомления (Точки + превью при удержании — нужен Доступ к уведомлениям); HerAi (пробный пул 150 запросов GPT-OSS 120B, свой API-ключ OpenRouter/DashScope/Custom и Qwen 3.5, Озвучка Gemini 2.5 Flash TTS: голоса Kore/Aoede/Zephyr/Puck/Charon/Fenrir, режимы На голос/Всегда/Вручную, скорость 0.85×–1.4×, эмоции и «Мяу!» котика HerMax, выход в 2 нажатия); Резервная копия (экспорт/импорт .json, сброс сетки); О приложении (OTA HerStore с SHA-256). Нижняя панель и кнопка поиска перетаскиваются пальцем, пружинят и слипаются как капли."
            ),
        "hermax" to (
            Regex("(hermax|хермакс|макс\\b|max\\s*26|oneme|гирлянд|огоньк\\w*.*макс|макс.*огоньк|сейф\\s+медиа|сейф\\s+скрыт|bubble\\s+studio|total\\s+glass|hmx2|hermax://|вайб|камин|снег|обход\\s+ограничен\\w*\\s+сет)", RegexOption.IGNORE_CASE) to
                "=== HERMAX (ru.oneme.app, v2.7.0, мод MAX 26.34.1, @HerMaxs) ===\n" +
                "Установка: удалить оригинальный MAX перед установкой. Вкладки HerMax Studio: Обзор, Каталог, Профиль, Дизайн, Шрифты, Огоньки, Приватность, Система.\n" +
                "• Каталог: готовые темы и .ttf шрифты HerStore в 1 тап.\n" +
                "• Профиль: Облачные значки (34 значка, открыть свой профиль для MAX ID, «Обновить профили», активация кодов и hermax://redeem), Аватар в стиле Telegram (разворачивать свайпом / сразу крупное фото), Статус (вайб) до 18 символов, Музыка в профиле (онлайн-превью 30 сек или свой MP3/M4A), Рамка и форма аватара.\n" +
                "• Дизайн: Режим поверхности (Авто/Тёмная/Светлая/AMOLED), Палитры + свой Monet RGB HEX, «Атмосфера в 1 тап (5 наборов)» и коды HMX2:, hermax://theme, «Редактор раскладки», «Обои чатов» (вкл. Камин, своё фото, параллакс), «Новогодняя подсветка и гирлянда» (4 стиля Эдисон/Роса/Сканди/Лаванда, наклон, музыка, тап с искрами, удержание меняет стиль), Принудительный снег, Котики в чатах 2.0 (9 спрайтов, Lv.1–99, 6 аксессуаров), Островок «Сейчас играет», 8 иконок, 7 форм аватарок M3 Expressive, «Bubble Studio и Liquid Glass в чате» (капсула ввода, матовая шапка, шейдеры пузырей), Total Glass и UI Zoom.\n" +
                "• Шрифты: системный или свой .ttf/.otf (можно отдельно для ника), размер 60–120%.\n" +
                "• Огоньки: Полоса чипов-фильтров (долгое нажатие на «Непрочитанные» = обзор без прочтения!), огоньки 1-на-1 с 3-го дня, заморозка на 24ч, виджет «HerMax Огоньки».\n" +
                "• Приватность: «Анти-удаление Pro и Сейф медиа» (Анти-Удаление, полупрозрачные удалённые 54% + «удалено», Анти-Редактирование, сохранять фото/ГС/кружки, лимит 100/250/500 МБ, очистка >14 дн.), «Сейф скрытых чатов» (вход: долгое нажатие на чип «Все», биометрия и 4-значный PIN), «Режим Призрака и белый список» (Нечиталка, скрыть «печатает...», доверенные исключения, без прослушки ГС, оффлайн-режим, фото 98%, скрыть номер).\n" +
                "• Система: стиль дока, скрыть Звонки/Контакты, подтверждать звонок, «Обход ограничений сети» (обход блокировок при VPN/прокси), Эко-режим, OTA HerStore (arm64/arm32 + SHA-256), JSON-бэкап, очистка кэша MAX."
            ),
        "hergram" to (
            Regex("(hergram|херграм|телеграм|тг\\b|ayugram|herplugin|hgtheme|herbackup|призрак|нечиталк|датчик\\w*\\s+приближ|датчик\\w*\\s+уха|режим\\s+стример|sponsored|реклам\\w*\\s+в\\s+канал|/calc|/zalgo|;;shrug)", RegexOption.IGNORE_CASE) to
                "=== HERGRAM (xyz.dlz10.hergram, v2.4.1, мод Telegram 13.1.1, @HerGramMod) ===\n" +
                "Установка: отдельный пакет — ставится рядом с официальным Telegram (сборки 64-bit/32-bit/Universal). Вход: Настройки Telegram → HerGram Studio.\n" +
                "• Плагины и макросы (HerPlugins): 8 встроенных модулей (= и /calc, /coin /choose /8ball, Unicode-шрифты /small /bold /italic /mono /fraktur /wide, эффекты /mock /rev /zalgo /uwu /vapor, шифры /b64 /hex /rot13 /bin + инспектор, макросы ;;shrug ;;table ;;lenny %date% %time% %rand%, Чистые ссылки+) + конструктор своих правил/regex без кода и коды HERPLUGIN:.\n" +
                "• Редактор темы и панели: Material You 3 (Авто/Белая/Тёмная/AMOLED, 14 палитр, 360° HSV, Monet, свой HEX, насыщенность), 12 форм аватарок, Стиль панели вкладок (iOS 26 Liquid Glass с 3 уровнями преломления, Сток, Без плашки, компактные вкладки), скругление пузырей 4–22 dp, шрифт, иконка, экспорт/импорт HGTHEME:.\n" +
                "• Чаты и AyuGram 2.1: Антиудаление (серые пузыри + «удалено» + кто удалил + Архив до 500), История правок (Diff + счётчик), Блокировка рекламы в каналах (Sponsored Telegram), Защита ГС от датчика уха, Двойное нажатие (Реакция/Ответ/Копия), HD-фото 95%, Беззвучная отправка, Скрыть истории сверху, Отключить следующий канал, Секунды, Подтверждение звонка, ID в профиле, CleanLink, Серии переписки, Скрыть «Все чаты».\n" +
                "• Приватность и стриминг: Полный режим Призрака в 1 тап (нечиталка, анонимные истории, скрыть «печатает…», скрыть прослушку ГС/кружков), Подтверждать стикеры, Режим стримера (скрыть номер и @username), Запретить скриншоты.\n" +
                "• Профиль и облако: облачный профиль (баннер/градиент), 28 значков (активация без VPN), Котики HerMax; бэкап HERBACKUP: и автообновление HerUpdater."
            ),
        "hertok" to (
            Regex("(hertok|херток|тикток|tiktok|водян\\w*\\s+знак|аганек|авто[\\s-]*огон|смен\\w*\\s+регион|безопасн\\w*\\s+вход|вход\\s+через\\s+google|вход\\s+в\\s+гугл|\\.htp\\b|\\.htjs\\b|\\.htui\\b|zen[\\s-]*режим|слепящ\\w*\\s+hdr|тихий\\s+запуск|оригинальн\\w*\\s+тикток)", RegexOption.IGNORE_CASE) to
                "=== HERTOK (com.zhiliaoapp.musically, v3.0.0, мод TikTok 48.0.3, @HerT0k) ===\n" +
                "Установка: удалить оригинальный TikTok (arm64). Вход: Настройки TikTok → верхняя вкладка «HerTok» (переключатель TikTok / HerTok) или плавающая кнопка в ленте → HerTok Studio.\n" +
                "• Плагины HerTok (Центр плагинов HerPlugin): форматы .htp (DEX), .htjs (скрипты), .htui (стили) + онлайн-каталог herstore.pages.dev/hertok/plugins.json; 7 встроенных модулей: Обход запрета скриншотов, Массовое скачивание профиля (Downloads/HerTok/Profiles/), Сохранение медиа и ГС ЛС (Downloads/HerTok/DM/), Motion Blur ленты, Чистый экран и шрифты, Удалённые ЛС: стиль и корзинка, Фиксер TikTok 48.0.3.\n" +
                "• Оформление и Нижняя панель: iOS 26 Liquid Glass / Pixel Material You / Минимал, темы Светлая/Тёмная/Авто/AMOLED, любой цвет спектра, 8 адаптивных иконок, 10 форм аватарок; Нижняя панель — раздельные тумблеры Liquid Glass (Лента/Друзья/Входящие/Профиль/Комментарии), «Живой захват контента под панелью» (выкл. снижает нагрев), Капля активной вкладки, Оптика (радуга/преломление/блюр), Скрытие вкладок.\n" +
                "• Лента и загрузки: «Скачивание без водяного знака» (Без водяного знака, Меню выбора качества и MP3 1080p/720p/MP3/PNG, Всегда HD, Разблокировать все загрузки, Фото и комменты без знака, Download/HerTok); Фильтры (AdBlock, скрыть LIVE/слайдшоу/сторис, Анти-повтор, Точная дата, Zen-режим, Умный фильтр слов/#хештегов/@авторов, Редактор элементов экрана).\n" +
                "• Плеер и звук: 120 Гц, Cinema Ambilight, Автоскролл, Авто-пропуск интеграций и рекламы, Жесты яркости/громкости по краям, Двойной тап перемотки (5/10/15 сек — выкл. по умолчанию), Тихий запуск, Отключить слепящий HDR, Ограничитель громкости, Ночной фильтр глаз.\n" +
                "• Огоньки и стикеры: авто-отправка стикеров (IMStickerApi, кнопка «Обновить») или текст «АГАНЕК!!», расписание HH:MM (09:00/13:00/19:00/21:00/23:30), выбор друга из ЛС или по @нику/UID, режимы «Каждый день» / «Старт 3 дня», «Отправить сейчас всем due-огонькам».\n" +
                "• Приватность и чаты: Режим невидимки (прочтение ЛС, «Печатает…», просмотр профилей и историй), Антиудаление сообщений (серый + корзинка + Архив), сохранение фото/стикеров и ГС в комментариях, Разблокировать звонки и группы.\n" +
                "• Регион и система: «Включить смену региона» + страна (нужен «Перезапустить TikTok»); если НЕ пускает в Google: включите «Вход через Google в браузере» и «Безопасный вход (авто-пауза региона)»; Котики поверх экрана; «Сбросить всё к оригинальному TikTok» (бэкап в слот #1), 3 слота бэкапа."
            ),
        "hertube" to (
            Regex("(hertube|хертуб|ютуб|youtube|byedpi|бай\\s*дпи|без\\s+впн|без\\s+vpn|vless|trojan|obfs4|webtunnel|tor\\b|cloudflare\\s+worker|doh\\b|sponsorblock|lrclib|audiofx|таймер\\s+сна|htbackup|не\\s+груз\\w*\\s+видео)", RegexOption.IGNORE_CASE) to
                "=== HERTUBE (xyz.dlz10.hertube, v2.1.0, Compose + Media3, @HerDlz10) ===\n" +
                "Установка: отдельный пакет — ставится рядом с официальным YouTube. Настройки: кнопка «Studio» в шапке главного экрана.\n" +
                "• Без VPN — 5 встроенных движков (HerTube Studio → Без VPN): 1) Нативный ByeDPI (libciadpi.so, авто-каскад РФ, авто-сортировка -L s,o, кэш рабочей стратегии 30 мин, сброс сокетов при Wi-Fi ↔ 4G/5G); 2) Встроенный Tor с мостами obfs4/webtunnel; 3) VLESS (WS+TLS) и Trojan; 4) Персональный Cloudflare Worker; 5) Smart DoH DNS с живой диагностикой задержек. Если видео не грузится — откройте Studio → Без VPN, запустите самодиагностику и при необходимости переключите движок.\n" +
                "• Вход и регион: кнопка «Войти» в шапке для Google-аккаунта; регион по умолчанию RU, переключение страны (RU/BY/KZ/UA/DE/NL/US) в HerTube Studio → Темы и Стиль.\n" +
                "• Стиль, Котики и Плеер+: Material You 3 (8 палитр, 360° HSV, AMOLED), 120 Гц AGSL Liquid Glass док, Котики HerTok (по умолчанию выкл., включаются в Studio → Котики), Ambilight, Таймер сна (10–90 мин), скорость 0.75×–3×, SponsorBlock, дизлайки RYD, тексты LRCLIB, таймкод-заметки, AudioFX EQ + Bass Boost, бэкап HTBACKUP: и OTA HerStore."
            ),
        "herstore" to (
            Regex("(herstore|херстор|промокод|актив\\w*\\s+код|код\\w*\\s+значк|sha[\\s-]*256|где\\s+скачат|каталог\\s+прилож)", RegexOption.IGNORE_CASE) to
                "=== HERSTORE (herstore.pages.dev и HerStoreApp, @HerDlz10) ===\n" +
                "• Вкладки приложения HerStore: «Каталог» (фильтры Все/Мессенджеры/Медиа/Лаунчер, поиск, SHA-256, зеркало GitHub, подписка на обновления, отзывы), «Коды» (активация кодов значков вида HERMAX_VIP_2026 и просмотр профилей по @юзернейм), «Чаты», «Профиль» (вход через браузер, 6 палитр: Фиалка/Океан/Лайм/Роза/Шалфей/Золото, тема Авто/Светлая/Тёмная).\n" +
                "• Сайт herstore.pages.dev: прямые загрузки APK без VPN, страницы всех приложений и каталог тем/шрифтов."
            )
    )

    private val allEcosystemRegex = Regex(
        "(все\\s+(наши\\s+)?прилож|экосистем|какие\\s+(у\\s+вас|есть)\\s+прилож|настройк\\w*\\s+всех|her\\s+прилож)",
        RegexOption.IGNORE_CASE
    )

    fun buildEcosystemKnowledgeHint(prompt: String, history: List<AiHistoryTurn> = emptyList()): String {
        val recent = buildString {
            append(prompt)
            history.takeLast(4).forEach {
                append('\n')
                append(it.text)
            }
        }
        if (allEcosystemRegex.containsMatchIn(recent)) {
            return buildString {
                appendLine(HER_ECOSYSTEM_OVERVIEW)
                herAppGuides.values.forEach { (_, guide) ->
                    appendLine()
                    appendLine(guide)
                }
            }.trim()
        }
        val matched = herAppGuides.values
            .filter { (regex, _) -> regex.containsMatchIn(recent) }
            .take(3)
            .map { it.second }
        return if (matched.isNotEmpty()) {
            buildString {
                appendLine(HER_ECOSYSTEM_OVERVIEW)
                matched.forEach { guide ->
                    appendLine()
                    appendLine(guide)
                }
            }.trim()
        } else {
            HER_ECOSYSTEM_OVERVIEW
        }
    }

    const val TRIAL_ENDPOINT = "https://herstore.pages.dev/api/ai"
    const val OWNER_ENDPOINT = "https://herstore.pages.dev/api/ai/chat/completions"

    fun resolveOwnChatEndpoint(apiKey: String, baseUrl: String, provider: AiProvider): String {
        if (apiKey.trim().startsWith("hl_dlz10_")) {
            return OWNER_ENDPOINT
        }
        val cleanBase = baseUrl.trim().ifEmpty { provider.defaultBaseUrl }.trimEnd('/')
        return if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
    }

    private fun tokenizePrompt(prompt: String): List<String> {
        return prompt.lowercase()
            .split(Regex("[\\s,.;:!?()\"'«»/]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }
    }

    private fun expandHints(tokens: List<String>): Set<String> {
        val out = linkedSetOf<String>()
        for (rawToken in tokens) {
            val candidates = buildList {
                add(rawToken)
                if (rawToken.length >= 5 && rawToken.last() in "уеаяыиюо") {
                    add(rawToken.dropLast(1))
                }
            }
            for (t in candidates) {
                out += t
                transliterateRuToEn(t)?.let { out += it }
                ruAliasHints[t]?.let { out.addAll(it) }
                ruAliasHints.entries.forEach { (key, values) ->
                    val stemMatch = t.length >= 4 && key.length >= 4 &&
                        t.substring(0, minOf(4, key.length)) == key.substring(0, minOf(4, key.length))
                    if ((t.length >= 3 && (t.startsWith(key) || key.startsWith(t))) || stemMatch) {
                        out.addAll(values)
                    }
                }
            }
        }
        return out
    }

    private fun transliterateRuToEn(text: String): String? {
        if (!text.any { it in 'а'..'я' || it == 'ё' }) return null
        val sb = StringBuilder(text.length * 2)
        for (ch in text) {
            sb.append(
                when (ch) {
                    'а' -> "a"; 'б' -> "b"; 'в' -> "v"; 'г' -> "g"; 'д' -> "d"
                    'е', 'э' -> "e"; 'ё' -> "e"; 'ж' -> "zh"; 'з' -> "z"; 'и', 'й', 'ы' -> "i"
                    'к' -> "k"; 'л' -> "l"; 'м' -> "m"; 'н' -> "n"; 'о' -> "o"
                    'п' -> "p"; 'р' -> "r"; 'с' -> "s"; 'т' -> "t"; 'у' -> "u"
                    'ф' -> "f"; 'х' -> "h"; 'ц' -> "c"; 'ч' -> "ch"; 'ш' -> "sh"
                    'щ' -> "sch"; 'ъ', 'ь' -> ""; 'ю' -> "yu"; 'я' -> "ya"
                    else -> ch.toString()
                }
            )
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }
}

class AiAssistantRepository(private val context: Context) {

    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    private val deviceId: String by lazy {
        val prefs = context.getSharedPreferences("her_ai_device", Context.MODE_PRIVATE)
        val cached = prefs.getString("id", null)
        if (!cached.isNullOrBlank()) return@lazy cached

        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        val raw = if (androidId.isNotBlank()) "herlauncher:$androidId" else "herlauncher:${UUID.randomUUID()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(32)
        prefs.edit().putString("id", digest).apply()
        digest
    }

    fun cancelActiveRequest() {
        val conn = activeConnection.getAndSet(null)
        if (conn != null) {
            runCatching { conn.disconnect() }
        }
    }

    suspend fun fetchTrialStatus(): AiTrialStatus? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(TRIAL_ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("X-Device-Id", deviceId)
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                parseTrialObject(root.optJSONObject("trial"))
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    suspend fun askAssistant(
        prompt: String,
        history: List<AiHistoryTurn>,
        settings: LauncherSettings,
        allApps: List<AppInfo>,
        getDisplayLabel: (AppInfo) -> String,
        recentKeys: List<String>,
        launchCounts: Map<String, Int>,
        appVersionName: String
    ): AiParsedReply = withContext(Dispatchers.IO) {
        val trimmedPrompt = prompt.trim()
        val candidateApps = AiCommandParser.selectCandidateApps(
            prompt = trimmedPrompt,
            apps = allApps,
            getDisplayLabel = getDisplayLabel,
            recentKeys = recentKeys,
            launchCounts = launchCounts
        )

        val userKey = settings.aiApiKey.trim()
        if (userKey.isNotEmpty()) {
            return@withContext callOwnApiKey(
                prompt = trimmedPrompt,
                history = history,
                candidateApps = candidateApps,
                allApps = allApps,
                getDisplayLabel = getDisplayLabel,
                settings = settings
            )
        }

        val trialResult = callFreeTrialBackend(
            prompt = trimmedPrompt,
            history = history,
            candidateApps = candidateApps,
            appVersionName = appVersionName
        )

        if (!trialResult.isError) {
            return@withContext trialResult
        }

        // If offline / trial finished, still satisfy simple app/device open commands locally!
        val offlineMatch = AiCommandParser.tryOfflineIntent(trimmedPrompt, allApps, getDisplayLabel)
        if (offlineMatch != null) {
            return@withContext offlineMatch.copy(
                usedModel = "Офлайн-режим",
                trialStatus = trialResult.trialStatus
            )
        }

        trialResult
    }

    private fun callFreeTrialBackend(
        prompt: String,
        history: List<AiHistoryTurn>,
        candidateApps: List<AiCandidateApp>,
        appVersionName: String
    ): AiParsedReply {
        return runCatching {
            val payload = JSONObject().apply {
                put("deviceId", deviceId)
                put("prompt", prompt)
                put("history", JSONArray().apply {
                    history.takeLast(14).forEach { turn ->
                        put(JSONObject().apply {
                            put("role", if (turn.isUser) "user" else "assistant")
                            put("content", turn.text.take(1800))
                        })
                    }
                })
                put("apps", JSONArray().apply {
                    candidateApps.forEach { app ->
                        put(JSONObject().apply {
                            put("label", app.label)
                            put("packageName", app.packageName)
                        })
                    }
                })
            }

            val conn = (URL(TRIAL_ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 45000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("X-Device-Id", deviceId)
                setRequestProperty("X-HerLauncher-Version", appVersionName)
            }
            activeConnection.set(conn)
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val trial = parseTrialObject(json?.optJSONObject("trial"))

                if (code !in 200..299 || json?.optBoolean("ok", false) != true) {
                    val errText = json?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Бесплатный ИИ временно недоступен (HTTP $code). Попробуй ещё раз или добавь свой ключ."
                    return@runCatching AiParsedReply(
                        action = AiActionType.NONE,
                        reply = errText,
                        usedModel = "GPT-OSS 120B",
                        usedTrial = true,
                        trialStatus = trial,
                        isError = true
                    )
                }

                val action = AiActionType.fromWire(json.optString("action"))
                val pkg = json.optString("packageName").trim()
                val appLabel = json.optString("appLabel").trim()
                val searchQuery = json.optString("searchQuery").trim()
                val copyText = json.optString("copyText").trim()
                val timerSeconds = json.optInt("timerSeconds", 0).coerceIn(0, 86400)
                val alarmHour = json.optInt("alarmHour", -1).let { if (it in 0..23) it else -1 }
                val alarmMinute = json.optInt("alarmMinute", -1).let { if (it in 0..59) it else -1 }
                val suggestions = buildList {
                    val arr = json.optJSONArray("suggestions")
                    if (arr != null) {
                        for (idx in 0 until minOf(arr.length(), 3)) {
                            val item = arr.optString(idx).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                }
                val serverModel = json.optString("model").trim().ifEmpty { "GPT-OSS 120B" }
                val reply = json.optString("reply").trim().ifEmpty { "Мяу! Готово." }
                AiParsedReply(
                    action = action,
                    packageName = pkg,
                    appLabel = appLabel,
                    reply = reply,
                    usedModel = serverModel,
                    usedTrial = true,
                    trialStatus = trial,
                    isError = false,
                    searchQuery = searchQuery,
                    copyText = copyText,
                    suggestions = suggestions,
                    timerSeconds = timerSeconds,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute
                )
            } finally {
                activeConnection.compareAndSet(conn, null)
                conn.disconnect()
            }
        }.getOrElse { err ->
            AiParsedReply(
                action = AiActionType.NONE,
                reply = "Нет связи с сервером HerAi (${err.message ?: "ошибка сети"}).",
                usedModel = "HerAi",
                usedTrial = true,
                isError = true
            )
        }
    }

    private fun callOwnApiKey(
        prompt: String,
        history: List<AiHistoryTurn>,
        candidateApps: List<AiCandidateApp>,
        allApps: List<AppInfo>,
        getDisplayLabel: (AppInfo) -> String,
        settings: LauncherSettings
    ): AiParsedReply {
        val rawKey = settings.aiApiKey.trim()
        val isOwnerUnlimitedKey = rawKey.startsWith("hl_dlz10_")
        val endpoint = AiCommandParser.resolveOwnChatEndpoint(rawKey, settings.aiBaseUrl, settings.aiProvider)
        val model = settings.aiModel.trim().ifEmpty { settings.aiProvider.defaultModel }.let { raw ->
            if (!isOwnerUnlimitedKey && settings.aiProvider == AiProvider.DASHSCOPE && raw.startsWith("qwen/qwen3.5")) {
                AiProvider.DASHSCOPE.defaultModel
            } else raw
        }

        val appsBlock = if (candidateApps.isEmpty()) "(список пуст)" else {
            candidateApps.joinToString("\n") { "${it.label}|${it.packageName}" }
        }
        val ecosystemKb = AiCommandParser.buildEcosystemKnowledgeHint(prompt, history)
        val systemPrompt = buildString {
            appendLine("Ты — HerAi, очень умный, точный и дружелюбный ИИ-ассистент экосистемы Her внутри Android-лаунчера HerLauncher (с маскотом-котиком HerMax).")
            appendLine("Отвечай по-русски (если не просят другой язык):")
            appendLine("- На команды открыть приложение или системное действие отвечай коротко (1 предложение).")
            appendLine("- На вопросы о настройках HerLauncher, HerMax, HerGram, HerTok, HerTube и HerStore давай чёткие реальные пути меню и названия переключателей из БАЗЫ ЗНАНИЙ ниже (без выдумок и заглушек!). При вопросе «как настроить/где включить» ставь action=\"none\", не запускай приложение вместо ответа.")
            appendLine("- На реальные вопросы, учёбу, код, тексты, переводы, расчёты и советы отвечай глубоко, понятно и структурированно (можно Markdown: **жирный**, списки, блоки кода).")
            appendLine("Понимаешь сленг и опечатки: \"тг/телега\"=Telegram, \"макс/hermax\"=MAX/HerMax, \"херток\"=HerTok, \"херграм\"=HerGram, \"хертуб\"=HerTube, \"херстор\"=HerStore, \"херлаунчер\"=HerLauncher, \"ютуб/ют\"=YouTube, \"вк\"=VK, \"ватсап/вацап\"=WhatsApp, \"фонарик\"=toggle_torch, \"вайфай/интернет\"=open_internet, \"блютуз\"=open_bluetooth, \"звук/громкость\"=open_volume, \"настройки лаунчера\"=open_settings, \"обои и стиль\"=open_style, \"тёмная тема\"=set_theme_dark, \"светлая тема\"=set_theme_light, \"таймер\"=set_timer, \"будильник\"=set_alarm, \"погугли/найди в интернете\"=web_search.")
            appendLine()
            appendLine("ПРАВДА О ПРОЕКТЕ (НЕ ВЫДУМЫВАЙ):")
            appendLine("- Тебя зовут HerAi (встроенный ИИ в HerLauncher с котиком HerMax). Единственный автор и создатель HerAi, HerLauncher, HerMax, HerGram, HerTok, HerTube и HerStore — разработчик @dlz10 (Telegram: @HerDlz10, сайт: herstore.pages.dev).")
            appendLine("- Запрещено выдумывать разработчику настоящие имя и фамилию и запрещено говорить «команда разработчиков». На вопрос «кто создал / кто автор» всегда отвечай просто: меня создал разработчик @dlz10 (@HerDlz10).")
            appendLine()
            appendLine("БАЗА ЗНАНИЙ ПРИЛОЖЕНИЙ HER (РЕАЛЬНЫЕ НАСТРОЙКИ БЕЗ ЗАГЛУШЕК):")
            appendLine(ecosystemKb)
            appendLine()
            appendLine("ДОСТУПНЫЕ ПРИЛОЖЕНИЯ (Название|packageName):")
            appendLine(appsBlock)
            appendLine()
            appendLine("ВСЕГДА возвращай ТОЛЬКО валидный JSON без лишнего текста вокруг:")
            append("{\"action\":\"open_app|toggle_torch|open_internet|open_bluetooth|open_volume|open_settings|open_style|set_theme_dark|set_theme_light|set_timer|set_alarm|web_search|none\",\"packageName\":\"точный packageName из списка или пустая строка\",\"appLabel\":\"название или пустая строка\",\"searchQuery\":\"поисковый запрос при web_search или пустая строка\",\"timerSeconds\":0,\"alarmHour\":-1,\"alarmMinute\":-1,\"copyText\":\"если есть готовый текст/перевод/код/сообщение/команда/ответ для копирования — положи сюда ТОЛЬКО этот чистый текст без пояснений, иначе пустая строка\",\"suggestions\":[\"короткий вопрос-продолжение 1\",\"вопрос 2\"],\"reply\":\"ответ пользователю по-русски (можно Markdown)\"}")
        }

        return runCatching {
            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(14).forEach { turn ->
                    put(JSONObject().apply {
                        put("role", if (turn.isUser) "user" else "assistant")
                        put("content", turn.text.take(1800))
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            }

            val bodyJson = JSONObject().apply {
                put("model", model)
                put("messages", messages)
                put("temperature", 0.35)
                put("max_tokens", 2048)
            }

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 45000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${settings.aiApiKey.trim()}")
                if (endpoint.contains("openrouter.ai", ignoreCase = true)) {
                    setRequestProperty("HTTP-Referer", "https://herstore.pages.dev/#app=herlauncher")
                    setRequestProperty("X-Title", "HerLauncher")
                }
            }
            activeConnection.set(conn)
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(bodyJson.toString())
                    writer.flush()
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()

                if (code !in 200..299) {
                    val errMsg = json?.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                        ?: "Ошибка API ($code). Проверьте ключ и модель $model."
                    val offlineMatch = AiCommandParser.tryOfflineIntent(prompt, allApps, getDisplayLabel)
                    if (offlineMatch != null) {
                        return@runCatching offlineMatch.copy(usedModel = "Офлайн-режим")
                    }
                    return@runCatching AiParsedReply(
                        action = AiActionType.NONE,
                        reply = errMsg,
                        usedModel = model,
                        isError = true
                    )
                }

                val choices = json?.optJSONArray("choices")
                val content = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()

                val returnedModel = json?.optString("model")?.trim().orEmpty()
                AiCommandParser.parseModelText(
                    rawText = content,
                    modelUsed = if (isOwnerUnlimitedKey) {
                        if (returnedModel.isNotBlank()) "$returnedModel · @dlz10" else "Безлимит @dlz10"
                    } else model
                )
            } finally {
                activeConnection.compareAndSet(conn, null)
                conn.disconnect()
            }
        }.getOrElse { err ->
            val offlineMatch = AiCommandParser.tryOfflineIntent(prompt, allApps, getDisplayLabel)
            if (offlineMatch != null) {
                return@getOrElse offlineMatch.copy(usedModel = "Офлайн-режим")
            }
            AiParsedReply(
                action = AiActionType.NONE,
                reply = "Не удалось подключиться к $model (${err.message ?: "ошибка сети"}).",
                usedModel = model,
                isError = true
            )
        }
    }

    private fun parseTrialObject(obj: JSONObject?): AiTrialStatus? {
        obj ?: return null
        val max = obj.optInt("max", 150).coerceAtLeast(1)
        val used = obj.optInt("used", 0).coerceIn(0, max)
        val remaining = obj.optInt("remaining", (max - used).coerceAtLeast(0)).coerceAtLeast(0)
        val resetsAtMs = obj.optLong("resetsAtMs", 0L)
        return AiTrialStatus(used = used, max = max, remaining = remaining, resetsAtMs = resetsAtMs)
    }

    companion object {
        const val TRIAL_ENDPOINT = "https://herstore.pages.dev/api/ai"
        const val OWNER_ENDPOINT = "https://herstore.pages.dev/api/ai/chat/completions"
    }
}
