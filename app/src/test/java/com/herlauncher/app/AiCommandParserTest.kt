package com.herlauncher.app

import com.herlauncher.app.data.AiActionType
import com.herlauncher.app.data.AiCandidateApp
import com.herlauncher.app.data.AiCommandParser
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
}
