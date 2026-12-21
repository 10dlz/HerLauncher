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
    OPEN_SETTINGS;

    companion object {
        fun fromWire(raw: String): AiActionType = when (raw.trim().lowercase()) {
            "open_app" -> OPEN_APP
            "toggle_torch" -> TOGGLE_TORCH
            "open_internet" -> OPEN_INTERNET
            "open_bluetooth" -> OPEN_BLUETOOTH
            "open_volume" -> OPEN_VOLUME
            "open_settings" -> OPEN_SETTINGS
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
    val isError: Boolean = false
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val launchedApp: AppInfo? = null,
    val executedActionLabel: String? = null,
    val usedModelLabel: String? = null,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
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
                    usedModel = modelUsed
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
            .replace(Regex("^котик[,!\\s]*"), "")
            .trim(' ', ',', '.', '!', '?')
        for (prefix in openTriggerPrefixes) {
            val idx = s.indexOf(prefix)
            if (idx >= 0) {
                s = s.substring(idx + prefix.length).trim()
                break
            }
        }
        return s
            .replace(Regex("^котик[,!\\s]+"), "")
            .trim(' ', ',', '.', '!', '?')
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
                    history.takeLast(8).forEach { turn ->
                        put(JSONObject().apply {
                            put("role", if (turn.isUser) "user" else "assistant")
                            put("content", turn.text.take(600))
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
                connectTimeout = 12000
                readTimeout = 25000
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
                        ?: "Бесплатный ИИ временно недоступен (HTTP $code). Попробуй ещё раз или добавь свой ключ Qwen 3.5."
                    return@runCatching AiParsedReply(
                        action = AiActionType.NONE,
                        reply = errText,
                        usedModel = "Пробный Qwen",
                        usedTrial = true,
                        trialStatus = trial,
                        isError = true
                    )
                }

                val action = AiActionType.fromWire(json.optString("action"))
                val pkg = json.optString("packageName").trim()
                val appLabel = json.optString("appLabel").trim()
                val reply = json.optString("reply").trim().ifEmpty { "Мяу! Готово." }
                AiParsedReply(
                    action = action,
                    packageName = pkg,
                    appLabel = appLabel,
                    reply = reply,
                    usedModel = "Пробный Qwen",
                    usedTrial = true,
                    trialStatus = trial,
                    isError = false
                )
            } finally {
                activeConnection.compareAndSet(conn, null)
                conn.disconnect()
            }
        }.getOrElse { err ->
            AiParsedReply(
                action = AiActionType.NONE,
                reply = "Нет связи с сервером пробного ИИ (${err.message ?: "ошибка сети"}).",
                usedModel = "Пробный Qwen",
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
        val systemPrompt = """Ты — Котик HerMax, дружелюбный и умный ИИ-ассистент внутри лаунчера HerLauncher на Android.
Отвечай кратко, живо и по-русски (1-3 предложения; если просят открыть приложение — скажи коротко и мило).
Понимаешь сленг и опечатки: "тг/телега"=Telegram, "макс/hermax"=MAX/HerMax, "херток"=HerTok, "херграм"=HerGram, "ютуб/ут"=YouTube, "вк"=VK, "ватсап"=WhatsApp, "фонарик"=toggle_torch, "вайфай/интернет"=open_internet, "блютуз"=open_bluetooth, "звук/громкость"=open_volume, "настройки лаунчера"=open_settings.

ПРАВДА О ПРОЕКТЕ (НЕ ВЫДУМЫВАЙ):
- Единственный автор и создатель HerLauncher, HerMax, HerGram, HerTok, HerTube и HerStore — разработчик @dlz10 (Telegram: @HerDlz10, сайт: herstore.pages.dev).
- Запрещено выдумывать разработчику настоящие имя и фамилию и запрещено говорить «команда разработчиков». На вопрос «кто создал / кто автор» всегда отвечай просто: меня создал разработчик @dlz10 (@HerDlz10).

ДОСТУПНЫЕ ПРИЛОЖЕНИЯ (Название|packageName):
$appsBlock

ВСЕГДА возвращай ТОЛЬКО валидный JSON без markdown и лишнего текста:
{"action":"open_app|toggle_torch|open_internet|open_bluetooth|open_volume|open_settings|none","packageName":"точный packageName из списка или пустая строка","appLabel":"название или пустая строка","reply":"короткий ответ пользователю по-русски"}"""

        return runCatching {
            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(8).forEach { turn ->
                    put(JSONObject().apply {
                        put("role", if (turn.isUser) "user" else "assistant")
                        put("content", turn.text.take(800))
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
                put("max_tokens", 500)
            }

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 35000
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

                AiCommandParser.parseModelText(
                    rawText = content,
                    modelUsed = if (isOwnerUnlimitedKey) "Безлимит @dlz10" else model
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
        val max = obj.optInt("max", 30).coerceAtLeast(1)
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
