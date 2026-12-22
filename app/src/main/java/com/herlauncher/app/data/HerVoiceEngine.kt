package com.herlauncher.app.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.herlauncher.app.model.AiVoiceStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

data class HerVoicePlaybackState(
    val messageId: String? = null,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val errorText: String? = null
) {
    val isActive: Boolean
        get() = isLoading || isPlaying
}

/**
 * Cleans Markdown / code blocks / URLs / menu arrows before sending to Gemini 2.5 Flash TTS.
 * Gemini speaks Russian + English terms natively, so we only strip markup clutter — no robotic phonetics.
 */
object AiSpeechFormatter {

    private val fencedCodeRegex = Regex("```[\\s\\S]*?```")
    private val markdownLinkRegex = Regex("\\[([^\\]]+)\\]\\((https?://[^)]+)\\)")
    private val bareUrlRegex = Regex("https?://[^\\s)<>\"'«»]+")
    private val headingPrefixRegex = Regex("(?m)^\\s{0,3}#{1,6}\\s+")
    private val bulletPrefixRegex = Regex("(?m)^\\s*[-*•▪▸]+\\s+")
    private val inlineCodeRegex = Regex("`([^`]+)`")
    private val boldItalicRegex = Regex("\\*{1,3}([^*\\n]+)\\*{1,3}|_{1,3}([^_\\n]+)_{1,3}")
    private val strikethroughRegex = Regex("~~([^~\\n]+)~~")
    private val arrowRegex = Regex("\\s*(?:→|->|=>|➜|➔)\\s*")
    private val emojiAndSymbolsRegex = Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF\\uFE0F\\u200D]+")
    private val multiSpaceRegex = Regex("[ \\t]{2,}")
    private val multiNewlineRegex = Regex("\\n{2,}")

    fun toSpeakableText(rawMarkdown: String): String {
        if (rawMarkdown.isBlank()) return ""
        var text = rawMarkdown.replace("\r\n", "\n")

        val hadCodeBlock = fencedCodeRegex.containsMatchIn(text)
        text = fencedCodeRegex.replace(text, "\nФрагмент кода оставил в чате.\n")
        text = markdownLinkRegex.replace(text, "$1")
        val hadBareUrl = bareUrlRegex.containsMatchIn(text)
        text = bareUrlRegex.replace(text, "")

        text = headingPrefixRegex.replace(text, "")
        text = bulletPrefixRegex.replace(text, "")
        text = inlineCodeRegex.replace(text, "$1")
        text = boldItalicRegex.replace(text) { m ->
            m.groupValues[1].ifEmpty { m.groupValues[2] }
        }
        text = strikethroughRegex.replace(text, "$1")
        text = text.replace("*", "").replace("#", "")
        text = arrowRegex.replace(text, ", далее ")
        text = emojiAndSymbolsRegex.replace(text, " ")

        text = multiSpaceRegex.replace(text, " ")
        text = text.lines().joinToString("\n") { it.trim() }
        text = multiNewlineRegex.replace(text, "\n").trim()

        if (text.isBlank()) {
            return when {
                hadCodeBlock -> "Фрагмент кода оставил в чате."
                hadBareUrl -> "Ссылка оставлена в чате."
                else -> ""
            }
        }
        return text
    }

    /**
     * Splits long text into natural sentence chunks (<= maxChunkChars) so normal replies stay a single
     * seamless Gemini audio call without tripping per-minute TTS quotas.
     */
    fun splitIntoChunks(cleanText: String, maxChunkChars: Int = 1150): List<String> {
        val normalized = cleanText.trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= maxChunkChars) return listOf(normalized)

        val sentences = mutableListOf<String>()
        for (paragraph in normalized.split('\n')) {
            val p = paragraph.trim()
            if (p.isEmpty()) continue
            var start = 0
            var i = 0
            while (i < p.length) {
                val ch = p[i]
                val isEnd = ch == '.' || ch == '!' || ch == '?'
                val nextBoundary = (i == p.lastIndex) || p[i + 1].isWhitespace()
                val isNumberPrefix = ch == '.' && i > start && p.substring(start, i).all { it.isDigit() }
                if (isEnd && nextBoundary && !isNumberPrefix) {
                    val piece = p.substring(start, i + 1).trim()
                    if (piece.isNotEmpty()) sentences += piece
                    start = i + 1
                }
                i++
            }
            if (start < p.length) {
                val tail = p.substring(start).trim()
                if (tail.isNotEmpty()) sentences += tail
            }
        }

        val chunks = mutableListOf<String>()
        val buf = StringBuilder()
        for (s in sentences) {
            if (s.length > maxChunkChars) {
                if (buf.isNotEmpty()) {
                    chunks += buf.toString().trim()
                    buf.setLength(0)
                }
                var rem = s
                while (rem.length > maxChunkChars) {
                    val slice = rem.substring(0, maxChunkChars)
                    val cut = slice.lastIndexOf(' ').takeIf { it >= maxChunkChars / 2 } ?: maxChunkChars
                    chunks += rem.substring(0, cut).trim()
                    rem = rem.substring(cut).trim()
                }
                if (rem.isNotEmpty()) chunks += rem
            } else if (buf.isEmpty()) {
                buf.append(s)
            } else if (buf.length + 1 + s.length <= maxChunkChars) {
                buf.append(' ').append(s)
            } else {
                chunks += buf.toString().trim()
                buf.setLength(0)
                buf.append(s)
            }
        }
        if (buf.isNotEmpty()) chunks += buf.toString().trim()
        return chunks
    }
}

/**
 * Real Google Gemini 2.5 Flash TTS player via HerStore (/api/tts).
 * Streams 24kHz WAV directly into Android MediaPlayer with AudioFocus ducking and chunk prefetch.
 */
class HerVoiceEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val activePlayer = AtomicReference<MediaPlayer?>(null)
    private val activeConn = AtomicReference<HttpURLConnection?>(null)
    private val memoryAudioCache = object : LinkedHashMap<String, ByteArray>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 10
    }
    private var audioFocusRequest: AudioFocusRequest? = null
    private var playbackJob: Job? = null
    private var currentSpeed: Float = 1.0f

    private val _state = MutableStateFlow(HerVoicePlaybackState())
    val state: StateFlow<HerVoicePlaybackState> = _state.asStateFlow()

    fun speak(
        messageId: String,
        rawText: String,
        style: AiVoiceStyle,
        speed: Float
    ) {
        val cur = _state.value
        // Tapping the same active message stops playback immediately
        if (cur.messageId == messageId && cur.isActive) {
            stop()
            return
        }

        val clean = AiSpeechFormatter.toSpeakableText(rawText)
        val chunks = AiSpeechFormatter.splitIntoChunks(clean)
        if (chunks.isEmpty()) return

        stop()
        currentSpeed = speed.coerceIn(0.85f, 1.4f)
        _state.value = HerVoicePlaybackState(
            messageId = messageId,
            isLoading = true,
            isPlaying = false,
            errorText = null
        )

        playbackJob = scope.launch {
            val tempFiles = mutableListOf<File>()
            try {
                for (chunk in chunks) {
                    val wavBytes = getOrFetchGeminiWav(chunk, style.voiceId)
                    if (!isActive) break

                    val file = withContext(Dispatchers.IO) {
                        File.createTempFile("her_gemini_", ".wav", context.cacheDir).apply {
                            writeBytes(wavBytes)
                        }
                    }
                    tempFiles += file

                    requestAudioFocus()
                    _state.value = HerVoicePlaybackState(
                        messageId = messageId,
                        isLoading = false,
                        isPlaying = true,
                        errorText = null
                    )
                    playWavFile(file, currentSpeed)
                    runCatching { file.delete() }
                }

                abandonAudioFocus()
                _state.value = HerVoicePlaybackState()
            } catch (_: CancellationException) {
                // Normal stop/cancel
            } catch (err: Exception) {
                abandonAudioFocus()
                val msg = err.message?.takeIf { it.isNotBlank() } ?: "Не удалось озвучить ответ"
                _state.value = HerVoicePlaybackState(errorText = msg)
            } finally {
                releasePlayer()
                tempFiles.forEach { runCatching { it.delete() } }
            }
        }
    }

    fun previewVoice(style: AiVoiceStyle, speed: Float) {
        val id = "preview_${style.voiceId}"
        if (_state.value.messageId == id && _state.value.isActive) {
            stop()
            return
        }
        speak(
            messageId = id,
            rawText = "Привет! Я HerAi. Так звучит голос ${style.title}.",
            style = style,
            speed = speed
        )
    }

    fun setSpeedLive(newSpeed: Float) {
        val clamped = newSpeed.coerceIn(0.85f, 1.4f)
        currentSpeed = clamped
        val player = activePlayer.get() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && player.isPlaying) {
                val params = player.playbackParams ?: PlaybackParams()
                params.speed = clamped
                player.playbackParams = params
            }
        }
    }

    fun clearError() {
        if (_state.value.errorText != null) {
            _state.value = _state.value.copy(errorText = null)
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
        activeConn.getAndSet(null)?.let { runCatching { it.disconnect() } }
        releasePlayer()
        abandonAudioFocus()
        _state.value = HerVoicePlaybackState()
    }

    fun shutdown() {
        stop()
        scope.cancel()
        runCatching {
            context.cacheDir.listFiles { f -> f.name.startsWith("her_gemini_") && f.name.endsWith(".wav") }
                ?.forEach { it.delete() }
        }
    }

    private suspend fun getOrFetchGeminiWav(text: String, voiceName: String): ByteArray {
        val cacheKey = "$voiceName:$text"
        synchronized(memoryAudioCache) {
            memoryAudioCache[cacheKey]?.let { return it }
        }
        val fetched = withContext(Dispatchers.IO) { fetchGeminiWav(text, voiceName) }
        synchronized(memoryAudioCache) {
            memoryAudioCache[cacheKey] = fetched
        }
        return fetched
    }

    private fun fetchGeminiWav(text: String, voiceName: String): ByteArray {
        val payload = JSONObject().apply {
            put("text", text)
            put("voice", voiceName)
        }
        val conn = (URL(TTS_ENDPOINT).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 50000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "audio/wav")
        }
        activeConn.set(conn)
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errRaw = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val errMsg = runCatching { JSONObject(errRaw).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: if (code == 429) "Лимит озвучки на сегодня исчерпан" else "Ошибка озвучки ($code)"
                throw IllegalStateException(errMsg)
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size < 44) throw IllegalStateException("Пустой аудиопоток")
            bytes
        } finally {
            activeConn.compareAndSet(conn, null)
            conn.disconnect()
        }
    }

    private suspend fun playWavFile(file: File, speed: Float) = suspendCancellableCoroutine<Unit> { cont ->
        val player = MediaPlayer()
        activePlayer.set(player)
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener {
                activePlayer.compareAndSet(player, null)
                runCatching { player.release() }
                if (cont.isActive) cont.resume(Unit)
            }
            player.setOnErrorListener { _, _, _ ->
                activePlayer.compareAndSet(player, null)
                runCatching { player.release() }
                if (cont.isActive) cont.resume(Unit)
                true
            }
            player.prepare()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && kotlin.math.abs(speed - 1.0f) > 0.02f) {
                runCatching {
                    val params = player.playbackParams ?: PlaybackParams()
                    params.speed = speed
                    player.playbackParams = params
                }
            }
            player.start()
        } catch (e: Exception) {
            activePlayer.compareAndSet(player, null)
            runCatching { player.release() }
            if (cont.isActive) cont.resume(Unit)
        }

        cont.invokeOnCancellation {
            activePlayer.compareAndSet(player, null)
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    private fun releasePlayer() {
        activePlayer.getAndSet(null)?.let { p ->
            runCatching {
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        stop()
                    }
                }
                .build()
                .also { audioFocusRequest = it }
            runCatching { am.requestAudioFocus(req) }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
        }
    }

    companion object {
        const val TTS_ENDPOINT = "https://herstore.pages.dev/api/tts"
    }
}
