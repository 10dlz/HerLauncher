package com.herlauncher.app

import com.herlauncher.app.data.AiActionType
import com.herlauncher.app.data.AiCandidateApp
import com.herlauncher.app.data.AiCommandParser
import com.herlauncher.app.data.AiSpeechFormatter
import com.herlauncher.app.model.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCommandParserTest {

    private val sampleApps = listOf(
        AiCandidateApp("Telegram", "org.telegram.messenger"),
        AiCandidateApp("HerMax", "ru.oneme.app"),
        AiCandidateApp("YouTube", "com.google.android.youtube"),
        AiCandidateApp("Камера", "com.android.camera"),
        AiCandidateApp("Калькулятор", "com.google.android.calculator")
    )

    @Test
    fun `parses plain and markdown-fenced Qwen JSON replies`() {
        val raw = """
            <think>Thinking about telegram package</think>
            ```json
            {"action":"open_app","packageName":"org.telegram.messenger","appLabel":"Telegram","reply":"Открываю Telegram, мур!"}
            ```
        """.trimIndent()

        val parsed = AiCommandParser.parseModelText(raw, modelUsed = "qwen/qwen3.5-flash-02-23")
        assertEquals(AiActionType.OPEN_APP, parsed.action)
        assertEquals("org.telegram.messenger", parsed.packageName)
        assertEquals("Telegram", parsed.appLabel)
        assertEquals("Открываю Telegram, мур!", parsed.reply)
        assertEquals("qwen/qwen3.5-flash-02-23", parsed.usedModel)
    }

    @Test
    fun `falls back gracefully when model responds with plain text`() {
        val raw = "Привет! Я Котик HerMax, чем помочь?"
        val parsed = AiCommandParser.parseModelText(raw)
        assertEquals(AiActionType.NONE, parsed.action)
        assertEquals("Привет! Я Котик HerMax, чем помочь?", parsed.reply)
    }

    @Test
    fun `offline matcher resolves Russian slang and system actions`() {
        val tg = AiCommandParser.tryOfflineIntentCandidates("открой телегу пожалуйста", sampleApps)
        assertNotNull(tg)
        assertEquals(AiActionType.OPEN_APP, tg?.action)
        assertEquals("org.telegram.messenger", tg?.packageName)

        val hermax = AiCommandParser.tryOfflineIntentCandidates("котик открой хермакс", sampleApps)
        assertEquals("ru.oneme.app", hermax?.packageName)

        val cam = AiCommandParser.tryOfflineIntentCandidates("открой камеру", sampleApps)
        assertEquals("com.android.camera", cam?.packageName)

        val torch = AiCommandParser.tryOfflineIntentCandidates("включи фонарик", sampleApps)
        assertEquals(AiActionType.TOGGLE_TORCH, torch?.action)

        val chat = AiCommandParser.tryOfflineIntentCandidates("расскажи анекдот про кота", sampleApps)
        assertNull(chat)
    }

    @Test
    fun `selectCandidates prioritizes prompted app and respects limit`() {
        val candidates = AiCommandParser.selectCandidates(
            prompt = "запусти ютуб",
            candidates = sampleApps,
            limit = 3
        )
        assertEquals(3, candidates.size)
        assertTrue(candidates.any { it.packageName == "com.google.android.youtube" })
        assertEquals("com.google.android.youtube", candidates.first().packageName)
    }

    @Test
    fun `resolveCandidateMatch finds app by package or display label`() {
        val byPkg = AiCommandParser.resolveCandidateMatch("ru.oneme.app", "", sampleApps)
        assertEquals("HerMax", byPkg?.label)

        val byLabel = AiCommandParser.resolveCandidateMatch("", "калькулятор", sampleApps)
        assertEquals("com.google.android.calculator", byLabel?.packageName)
    }

    @Test
    fun `owner unlimited key routes automatically without custom url`() {
        assertEquals(
            AiCommandParser.OWNER_ENDPOINT,
            AiCommandParser.resolveOwnChatEndpoint("hl_dlz10_FdHMB9SEkmKYZNlNwjABdxX9", "", AiProvider.OPENROUTER)
        )
        assertEquals(
            "https://openrouter.ai/api/v1/chat/completions",
            AiCommandParser.resolveOwnChatEndpoint("sk-or-v1-abc", "", AiProvider.OPENROUTER)
        )
    }

    @Test
    fun `parses smart copyText suggestions and web_search intent`() {
        val raw = """
            {"action":"none","packageName":"","appLabel":"","copyText":"Hello! How are you?","suggestions":["Сделай формальнее","Добавь эмодзи"],"reply":"Вот перевод:\n**Hello! How are you?**"}
        """.trimIndent()
        val parsed = AiCommandParser.parseModelText(raw, modelUsed = "@cf/openai/gpt-oss-120b")
        assertEquals("Hello! How are you?", parsed.copyText)
        assertEquals(listOf("Сделай формальнее", "Добавь эмодзи"), parsed.suggestions)

        val searchIntent = AiCommandParser.tryOfflineIntentCandidates("погугли погоду в Москве", sampleApps)
        assertNotNull(searchIntent)
        assertEquals(AiActionType.WEB_SEARCH, searchIntent?.action)
        assertEquals("погоду в Москве", searchIntent?.searchQuery)
    }

    @Test
    fun `HerAi resolves offline HerTube alias and verified settings for all 6 Her apps`() {
        val appsWithTube = sampleApps + AiCandidateApp("HerTube", "xyz.dlz10.hertube")
        val openTube = AiCommandParser.tryOfflineIntentCandidates("HerAi открой хертуб", appsWithTube)
        assertNotNull(openTube)
        assertEquals(AiActionType.OPEN_APP, openTube?.action)
        assertEquals("xyz.dlz10.hertube", openTube?.packageName)

        val herMaxKb = AiCommandParser.buildEcosystemKnowledgeHint("Как в HerMax включить гирлянду и антиудаление?")
        assertTrue(herMaxKb.contains("Новогодняя подсветка и гирлянда"))
        assertTrue(herMaxKb.contains("Анти-удаление Pro"))

        val herGramKb = AiCommandParser.buildEcosystemKnowledgeHint("Где в HerGram режим Призрака и макросы?")
        assertTrue(herGramKb.contains("Полный режим Призрака"))
        assertTrue(herGramKb.contains("HERPLUGIN:"))

        val herTokKb = AiCommandParser.buildEcosystemKnowledgeHint("Почему в HerTok не пускает в Google?")
        assertTrue(herTokKb.contains("Вход через Google в браузере"))
        assertTrue(herTokKb.contains("Безопасный вход"))

        val herTubeKb = AiCommandParser.buildEcosystemKnowledgeHint("Как в HerTube смотреть без VPN?")
        assertTrue(herTubeKb.contains("ByeDPI"))
        assertTrue(herTubeKb.contains("VLESS"))

        val herLauncherKb = AiCommandParser.buildEcosystemKnowledgeHint("Как в HerLauncher настроить жидкое стекло?")
        assertTrue(herLauncherKb.contains("Обои и стиль"))
        assertTrue(herLauncherKb.contains("Два стекла"))

        val herStoreKb = AiCommandParser.buildEcosystemKnowledgeHint("Где активировать промокод значка в HerStore?")
        assertTrue(herStoreKb.contains("HERMAX_VIP_2026"))
        assertTrue(herStoreKb.contains("Каталог"))
    }

    @Test
    fun `Gemini speech formatter cleans markdown and chunks long answers naturally`() {
        val raw = """
            **Привет!** Открой `HerTok` → **Регион и система** → Вход через Google.
            Сделал @dlz10 для HerLauncher:
            ```kotlin
            println("secret code")
            ```
            Ссылка: https://herstore.pages.dev/hertok/ 🚀
        """.trimIndent()

        val clean = AiSpeechFormatter.toSpeakableText(raw)
        assertTrue(!clean.contains("**"))
        assertTrue(!clean.contains("```"))
        assertTrue(!clean.contains("https://"))
        assertTrue(!clean.contains("→"))
        assertTrue(clean.contains("HerTok, далее Регион и система"))
        assertTrue(clean.contains("Фрагмент кода оставил в чате."))

        val chunks = AiSpeechFormatter.splitIntoChunks(clean, maxChunkChars = 80)
        assertTrue(chunks.size >= 2)
        assertTrue(chunks.all { it.isNotBlank() && it.length <= 80 })
    }

    @Test
    fun `parses timer, alarm, theme and style HerAi actions plus extra search unit conversions`() {
        val timer = AiCommandParser.tryOfflineIntentCandidates("поставь таймер на 5 минут", sampleApps)
        assertNotNull(timer)
        assertEquals(AiActionType.SET_TIMER, timer?.action)
        assertEquals(300, timer?.timerSeconds)

        val alarm = AiCommandParser.tryOfflineIntentCandidates("разбуди меня в 7:30 будильник", sampleApps)
        assertNotNull(alarm)
        assertEquals(AiActionType.SET_ALARM, alarm?.action)
        assertEquals(7, alarm?.alarmHour)
        assertEquals(30, alarm?.alarmMinute)

        val dark = AiCommandParser.tryOfflineIntentCandidates("включи тёмную тему", sampleApps)
        assertEquals(AiActionType.SET_THEME_DARK, dark?.action)

        val style = AiCommandParser.tryOfflineIntentCandidates("открой настройки жидкое стекло", sampleApps)
        assertEquals(AiActionType.OPEN_STYLE, style?.action)

        val jsonTimer = AiCommandParser.parseModelText(
            """{"action":"set_timer","timerSeconds":90,"reply":"Ставлю таймер!"}"""
        )
        assertEquals(AiActionType.SET_TIMER, jsonTimer.action)
        assertEquals(90, jsonTimer.timerSeconds)

        assertEquals("25.4 см", com.herlauncher.app.data.UniversalSearchProvider.convertUnits("10 дюймов в см"))
        assertEquals("108 км/ч", com.herlauncher.app.data.UniversalSearchProvider.convertUnits("30 m/s"))
        assertEquals("30 м/с", com.herlauncher.app.data.UniversalSearchProvider.convertUnits("108 км/ч"))
    }
}
