package com.herlauncher.app.ui.components

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.R
import com.herlauncher.app.data.AiChatMessage
import com.herlauncher.app.data.HerVoicePlaybackState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

private sealed interface MdBlock {
    data class Prose(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
}

private data class CopySnippet(
    val title: String,
    val content: String,
    val isCode: Boolean = false
)

private val codeBlockSplitRegex = Regex("```([A-Za-z0-9_+.#-]*)\\n?([\\s\\S]*?)```")
private val urlDetectRegex = Regex("https?://[^\\s)<>\"'«»]+")
private val quotedExtractRegex = Regex("[«\"]([^«»\"\\n]{8,320})[»\"]")

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<MdBlock>()
    var cursor = 0
    for (match in codeBlockSplitRegex.findAll(raw)) {
        if (match.range.first > cursor) {
            val before = raw.substring(cursor, match.range.first).trim()
            if (before.isNotEmpty()) result += MdBlock.Prose(before)
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd()
        if (code.isNotEmpty()) {
            result += MdBlock.Code(lang, code)
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) result += MdBlock.Prose(tail)
    }
    return result.ifEmpty { listOf(MdBlock.Prose(raw)) }
}

private fun formatInlineMarkdown(text: String, accentColor: Color): AnnotatedString {
    return buildAnnotatedString {
        val lines = text.lines()
        lines.forEachIndexed { lineIdx, rawLine ->
            var line = rawLine
            var isHeading = false
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("### ") -> {
                    line = trimmed.removePrefix("### ")
                    isHeading = true
                }
                trimmed.startsWith("## ") -> {
                    line = trimmed.removePrefix("## ")
                    isHeading = true
                }
                trimmed.startsWith("# ") -> {
                    line = trimmed.removePrefix("# ")
                    isHeading = true
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    line = "• " + trimmed.drop(2)
                }
            }

            if (isHeading) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = Color.White))
            }

            var i = 0
            val n = line.length
            while (i < n) {
                if (i + 1 < n && line[i] == '*' && line[i + 1] == '*') {
                    val end = line.indexOf("**", i + 2)
                    if (end > i + 2) {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White))
                        append(line.substring(i + 2, end))
                        pop()
                        i = end + 2
                        continue
                    }
                }
                if (line[i] == '`') {
                    val end = line.indexOf('`', i + 1)
                    if (end > i + 1) {
                        pushStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = Color.White.copy(alpha = 0.12f),
                                color = accentColor
                            )
                        )
                        append(" ${line.substring(i + 1, end)} ")
                        pop()
                        i = end + 1
                        continue
                    }
                }
                if (line[i] == '*' && (i == 0 || line[i - 1].isWhitespace())) {
                    val end = line.indexOf('*', i + 1)
                    if (end > i + 1 && !line[i + 1].isWhitespace()) {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        append(line.substring(i + 1, end))
                        pop()
                        i = end + 1
                        continue
                    }
                }
                append(line[i])
                i++
            }

            if (isHeading) pop()
            if (lineIdx < lines.lastIndex) append('\n')
        }
    }
}

private fun extractSmartSnippets(message: AiChatMessage, blocks: List<MdBlock>): List<CopySnippet> {
    val out = mutableListOf<CopySnippet>()
    val seen = hashSetOf<String>()

    fun addUnique(title: String, value: String, isCode: Boolean = false) {
        val clean = value.trim()
        if (clean.isNotEmpty() && seen.add(clean)) {
            out += CopySnippet(title, clean, isCode)
        }
    }

    if (message.copyText.isNotBlank()) {
        addUnique("Готовый текст от HerAi", message.copyText)
    }

    blocks.filterIsInstance<MdBlock.Code>().forEachIndexed { idx, code ->
        val label = if (code.language.isNotBlank()) "Код (${code.language})" else "Фрагмент кода #${idx + 1}"
        addUnique(label, code.code, isCode = true)
    }

    urlDetectRegex.findAll(message.text).forEach { m ->
        addUnique("Ссылка", m.value)
    }

    if (message.copyText.isBlank()) {
        quotedExtractRegex.find(message.text)?.groupValues?.getOrNull(1)?.let { q ->
            addUnique("Цитата / фраза", q)
        }
    }

    val paragraphs = message.text
        .replace(codeBlockSplitRegex, "")
        .split(Regex("\n\\s*\n"))
        .map { it.trim() }
        .filter { it.length >= 4 }
    if (paragraphs.size > 1) {
        paragraphs.forEachIndexed { idx, p ->
            addUnique("Абзац ${idx + 1}", p)
        }
    }

    addUnique("Весь ответ целиком", message.text)
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantOverlay(
    visible: Boolean,
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    isListening: Boolean,
    voicePartialText: String,
    voiceRmsLevel: Float,
    voiceStatusHint: String? = null,
    exitConfirmArmed: Boolean = false,
    voicePlayback: HerVoicePlaybackState = HerVoicePlaybackState(),
    settings: LauncherSettings,
    isDark: Boolean,
    iconEngine: IconEngine,
    getDisplayLabel: (AppInfo) -> String,
    onDismiss: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onRegenerateLast: () -> Unit = {},
    onStopGenerating: () -> Unit,
    onToggleListening: () -> Unit,
    onCancelListening: () -> Unit = {},
    onSpeakMessage: (AiChatMessage) -> Unit,
    onLaunchAppFromMessage: (AppInfo) -> Unit,
    onClearChat: () -> Unit,
    onOpenAiSettings: () -> Unit,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var selectSheetMessage by remember { mutableStateOf<AiChatMessage?>(null) }
    var copiedBannerText by remember { mutableStateOf<String?>(null) }
    var meowToastVisible by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val catJumpY = remember { Animatable(0f) }
    val catSquash = remember { Animatable(1f) }

    // Clear input cleanly when overlay hides or voice sends a new user message
    LaunchedEffect(visible) {
        if (!visible) {
            inputText = ""
            selectSheetMessage = null
        }
    }
    LaunchedEffect(messages.size) {
        val last = messages.lastOrNull()
        if (last != null && last.isUser && inputText.trim().equals(last.text.trim(), ignoreCase = true)) {
            inputText = ""
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            val lastIdx = messages.size - 1 + if (isThinking) 1 else 0
            runCatching { listState.animateScrollToItem(lastIdx.coerceAtLeast(0)) }
        }
    }

    fun copyWithFeedback(text: String, label: String = "Скопировано") {
        val clean = text.trim()
        if (clean.isEmpty()) return
        clipboard.setText(AnnotatedString(clean))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copiedBannerText = label
        scope.launch {
            delay(1600)
            if (copiedBannerText == label) copiedBannerText = null
        }
    }

    fun shareText(text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Поделиться ответом").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    val isSpeakingNow = voicePlayback.isPlaying
    val lastMsg = messages.lastOrNull()
    val catDrawableRes = remember(settings.aiCatMoodAuto, isListening, isThinking, isSpeakingNow, lastMsg?.id) {
        when {
            !settings.aiCatMoodAuto -> R.drawable.cat_hermax_main
            isListening -> R.drawable.cat_hermax_rose
            isSpeakingNow -> R.drawable.cat_hermax_classic
            isThinking -> R.drawable.cat_hermax_purple
            lastMsg != null && !lastMsg.isUser && lastMsg.launchedApp != null -> R.drawable.cat_hermax_classic
            else -> R.drawable.cat_hermax_main
        }
    }

    fun playCatTapReaction() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (settings.aiCatSoundEnabled) {
            runCatching {
                MediaPlayer.create(context, R.raw.cat_meow)?.apply {
                    setVolume(0.75f, 0.75f)
                    setOnCompletionListener { runCatching { release() } }
                    start()
                }
            }
        }
        scope.launch {
            meowToastVisible = true
            catSquash.animateTo(1.12f, spring(stiffness = Spring.StiffnessHigh))
            catJumpY.animateTo(-18f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            catSquash.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
            catJumpY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
            delay(1100)
            meowToastVisible = false
        }
    }

    fun submitText() {
        val text = inputText.trim()
        if (text.isEmpty() || isThinking) return
        inputText = ""
        keyboardController?.hide()
        onSendPrompt(text)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(210)),
        exit = fadeOut(tween(180))
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "hermax_cat_aura")
        val floatPhase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isListening || isThinking || isSpeakingNow) 1900 else 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "float_phase"
        )
        val auraAlpha by animateFloatAsState(
            targetValue = when {
                isListening -> 0.78f
                isSpeakingNow -> 0.56f
                isThinking -> 0.62f
                else -> 0.24f
            },
            animationSpec = tween(300),
            label = "aura_alpha"
        )

        val borderColors = when {
            isListening -> listOf(Color(0xFFFF8E72), Color(0xFFFFC168), Color(0xFFDF6EFF), Color(0xFFFF8E72))
            isSpeakingNow -> listOf(Color(0xFF66C7FF), Color(0xFF8C7BFF), Color(0xFFC59BFF), Color(0xFF66C7FF))
            isThinking -> listOf(Color(0xFF7AD4FF), Color(0xFF8C6EFF), Color(0xFFC58CFF), Color(0xFF7AD4FF))
            else -> listOf(Color(0xFF88D4FF), Color(0xFFC4A8FF), Color(0xFFFFC28C), Color(0xFF88D4FF))
        }

        val effectiveBackdrop = blurredBackdrop ?: wallpaperBackdrop
        val crystalMedium = wallpaperBackdrop ?: blurredBackdrop

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070910).copy(alpha = if (effectiveBackdrop != null) 0.72f else 0.86f))
        ) {
            if (effectiveBackdrop != null) {
                Image(
                    bitmap = effectiveBackdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF090A12).copy(alpha = 0.58f),
                                    Color(0xFF0A0B14).copy(alpha = 0.66f),
                                    Color(0xFF06070D).copy(alpha = 0.80f)
                                )
                            )
                        )
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val shift = (floatPhase / 360f) * size.width
                val brush = Brush.linearGradient(
                    colors = borderColors,
                    start = Offset(shift - size.width * 0.4f, 0f),
                    end = Offset(shift + size.width * 0.6f, size.height)
                )
                val corner = CornerRadius(38.dp.toPx(), 38.dp.toPx())
                drawRoundRect(
                    brush = brush,
                    cornerRadius = corner,
                    alpha = auraAlpha * 0.20f,
                    style = Stroke(width = 11.dp.toPx())
                )
                drawRoundRect(
                    brush = brush,
                    cornerRadius = corner,
                    alpha = auraAlpha * 0.55f,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Accidental background tap only dismisses keyboard — never closes AI!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { keyboardController?.hide() }
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                // Top Controls Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lastUsedModel = messages.lastOrNull { !it.isUser && !it.usedModelLabel.isNullOrBlank() }?.usedModelLabel
                    val engineText = if (settings.aiApiKey.trim().startsWith("hl_dlz10_")) {
                        "HerAi · ${shortModelName(lastUsedModel ?: "gpt-oss-120b")} · @dlz10"
                    } else if (settings.hasCustomAiKey) {
                        "HerAi · ${shortModelName(settings.aiModel)}"
                    } else if (settings.aiTrialRemaining > 0) {
                        "HerAi · ${settings.aiTrialRemaining}/${settings.aiTrialMaxCount}"
                    } else {
                        "HerAi · Лимит исчерпан"
                    }

                    CrystalGlassSurface(
                        shape = CircleShape,
                        cornerRadiusDp = 18f,
                        glass = settings.glassDock.copy(opacity = 0.24f),
                        isDark = true,
                        backdrop = crystalMedium,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = Color(0xFF141824),
                        elevationDp = 4.dp,
                        forceEnableGlass = true,
                        modifier = Modifier.clickable(onClick = onOpenAiSettings)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = if (settings.hasCustomAiKey) Icons.Outlined.AutoAwesome else Icons.Outlined.Key,
                                contentDescription = null,
                                tint = Color(0xFFB5E3FF),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = engineText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (messages.isNotEmpty()) {
                            TopGlassCircleButton(
                                icon = Icons.Outlined.DeleteSweep,
                                contentDescription = "Очистить диалог",
                                glass = settings.glassDock,
                                backdrop = crystalMedium,
                                blurredBackdrop = blurredBackdrop,
                                onClick = onClearChat
                            )
                        }
                        TopGlassCircleButton(
                            icon = Icons.Outlined.Tune,
                            contentDescription = "Настройки HerAi",
                            glass = settings.glassDock,
                            backdrop = crystalMedium,
                            blurredBackdrop = blurredBackdrop,
                            onClick = onOpenAiSettings
                        )
                        if (exitConfirmArmed) {
                            Row(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE06D53).copy(alpha = 0.92f))
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Подтвердить выход",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Скрыть?",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        } else {
                            TopGlassCircleButton(
                                icon = Icons.Outlined.Close,
                                contentDescription = "Скрыть HerAi (2 нажатия)",
                                glass = settings.glassDock,
                                backdrop = crystalMedium,
                                blurredBackdrop = blurredBackdrop,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                // Double-tap exit confirmation & copy confirmation floating banner
                AnimatedVisibility(
                    visible = exitConfirmArmed || copiedBannerText != null,
                    enter = fadeIn(tween(160)) + slideInVertically { -it / 2 },
                    exit = fadeOut(tween(160)) + slideOutVertically { -it / 2 }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val isExit = exitConfirmArmed
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isExit) Color(0xFF3A1D1B).copy(alpha = 0.92f)
                                    else Color(0xFF132E23).copy(alpha = 0.92f)
                                )
                                .border(
                                    1.dp,
                                    if (isExit) Color(0xFFFFA58A).copy(alpha = 0.55f)
                                    else Color(0xFF6EF0B2).copy(alpha = 0.55f),
                                    CircleShape
                                )
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isExit) Icons.Outlined.Close else Icons.Outlined.Check,
                                contentDescription = null,
                                tint = if (isExit) Color(0xFFFFB49D) else Color(0xFF7AF2BA),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isExit) "Нажмите ещё раз «Скрыть» или «Назад», чтобы выйти" else copiedBannerText.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Chat History
                Box(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth()
                ) {
                    if (messages.isEmpty() && !isThinking) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = if (!settings.hasCustomAiKey && settings.aiTrialRemaining == 0) {
                                    "Нажмите на значок ключа сверху, чтобы вставить API-ключ для HerAi"
                                } else {
                                    "Я HerAi — спроси про настройки HerMax, HerGram, HerTok, HerTube или что открыть"
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                                color = Color.White.copy(alpha = 0.74f)
                            )
                        }
                    } else {
                        val lastAssistantIdx = messages.indexOfLast { !it.isUser }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 6.dp)
                        ) {
                            itemsIndexed(messages, key = { _, it -> it.id }) { idx, msg ->
                                val isLatestAssistant = !msg.isUser && idx == lastAssistantIdx && !isThinking
                                AiBubbleItem(
                                    message = msg,
                                    isSpeaking = voicePlayback.isPlaying && voicePlayback.messageId == msg.id,
                                    isLoadingSpeech = voicePlayback.isLoading && voicePlayback.messageId == msg.id,
                                    isLatestAssistant = isLatestAssistant,
                                    hasCustomKey = settings.hasCustomAiKey,
                                    trialRemaining = settings.aiTrialRemaining,
                                    iconEngine = iconEngine,
                                    settings = settings,
                                    isDark = isDark,
                                    wallpaperBackdrop = crystalMedium,
                                    blurredBackdrop = blurredBackdrop,
                                    getDisplayLabel = getDisplayLabel,
                                    onCopyText = { value, label -> copyWithFeedback(value, label) },
                                    onSpeak = { onSpeakMessage(msg) },
                                    onOpenSelectSheet = { selectSheetMessage = msg },
                                    onRegenerate = onRegenerateLast,
                                    onShare = { shareText(msg.copyText.ifBlank { msg.text }) },
                                    onLaunchApp = onLaunchAppFromMessage,
                                    onOpenUrl = ::openUrl,
                                    onSuggestionTap = { suggestion -> onSendPrompt(suggestion) },
                                    onOpenAiSettings = onOpenAiSettings
                                )
                            }
                            if (isThinking) {
                                item(key = "thinking_pill") {
                                    ThinkingLiquidGlassBubble()
                                }
                            }
                        }
                    }
                }

                // Floating HerMax Cat Mascot
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val hoverRad = Math.toRadians(floatPhase.toDouble())
                    val bobDp = (sin(hoverRad) * if (isListening || isThinking || isSpeakingNow) 4.5 else 3.0).toFloat()
                    val tiltDeg = (sin(hoverRad * 0.5) * if (isListening) 3.5 else 2.0).toFloat()
                    val reactivePulse = if (isListening) (1f + (voiceRmsLevel.coerceIn(0f, 1f) * 0.16f)) else 1f

                    Box(
                        modifier = Modifier
                            .size(width = 92.dp, height = 30.dp)
                            .offset(y = (-2).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        when {
                                            isListening -> Color(0xFFFF8E72).copy(alpha = 0.48f)
                                            isSpeakingNow -> Color(0xFF66C7FF).copy(alpha = 0.45f)
                                            else -> Color(0xFF9E7BFF).copy(alpha = 0.44f)
                                        },
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Image(
                        painter = painterResource(id = catDrawableRes),
                        contentDescription = "HerAi · Котик HerMax",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(88.dp)
                            .graphicsLayer {
                                translationY = (bobDp.dp.toPx() + catJumpY.value.dp.toPx())
                                rotationZ = tiltDeg
                                scaleX = catSquash.value * reactivePulse
                                scaleY = (2f - catSquash.value) * reactivePulse
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = ::playCatTapReaction
                            )
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = meowToastVisible,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = 56.dp, y = 0.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp))
                                .background(Color(0xFF282042).copy(alpha = 0.90f))
                                .border(1.dp, Color(0xFFD8BEFF).copy(alpha = 0.55f), RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Мяу!",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Live Voice Input Card (clear visual feedback & live transcript, zero leftover text in input field!)
                AnimatedVisibility(
                    visible = isListening || !voiceStatusHint.isNullOrBlank(),
                    enter = fadeIn(tween(160)) + slideInVertically { it / 2 },
                    exit = fadeOut(tween(160)) + slideOutVertically { it / 2 }
                ) {
                    if (isListening) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF1F1622).copy(alpha = 0.92f))
                                .border(1.dp, Color(0xFFFF9B78).copy(alpha = 0.52f), RoundedCornerShape(22.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VoiceWaveformDots(rmsLevel = voiceRmsLevel, phaseDeg = floatPhase)
                                    Text(
                                        text = if (voicePartialText.isBlank()) "Слушаю — говорите..." else "Слышу вас:",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFFFC2A3)
                                    )
                                }
                                Text(
                                    text = "RU",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }

                            if (voicePartialText.isNotBlank()) {
                                Text(
                                    text = "«$voicePartialText»",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White,
                                    lineHeight = 22.sp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCancelListening()
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Отмена", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.90f))
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE07D54))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleListening()
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.ArrowUpward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (voicePartialText.isNotBlank()) "Отправить" else "Готово",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    } else if (!voiceStatusHint.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = voiceStatusHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFD6C2),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF231926).copy(alpha = 0.92f))
                                    .border(1.dp, Color(0xFFFFA58A).copy(alpha = 0.42f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Bottom Crystal Liquid Glass Input Pill
                CrystalGlassSurface(
                    shape = CircleShape,
                    cornerRadiusDp = 27f,
                    glass = settings.glassDock.copy(opacity = 0.28f),
                    isDark = true,
                    backdrop = crystalMedium,
                    blurredBackdrop = blurredBackdrop,
                    tintColor = Color(0xFF141624),
                    elevationDp = 12.dp,
                    forceEnableGlass = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = if (isListening) "Говорите в микрофон..." else "Спроси HerAi...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isListening) Color(0xFFFFCFA8) else Color.White.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                singleLine = true,
                                enabled = !isThinking && !isListening,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                                cursorBrush = SolidColor(Color(0xFFCBB6FF)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { submitText() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (inputText.isNotEmpty() && !isThinking && !isListening) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { inputText = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Очистить поле",
                                    tint = Color.White.copy(alpha = 0.60f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        val pillWidth by animateDpAsState(
                            targetValue = if (isListening) 60.dp else 46.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "action_btn_w"
                        )
                        val actionBg by animateColorAsState(
                            targetValue = when {
                                isThinking -> Color(0xFF8C6EFF)
                                isListening -> Color(0xFFE07D54)
                                inputText.isNotBlank() -> scheme.primary
                                else -> Color.White.copy(alpha = 0.16f)
                            },
                            animationSpec = tween(220),
                            label = "action_btn_bg"
                        )

                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .width(pillWidth)
                                .clip(CircleShape)
                                .background(actionBg)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .clickable {
                                    when {
                                        isThinking -> onStopGenerating()
                                        isListening -> onToggleListening()
                                        inputText.isNotBlank() -> submitText()
                                        else -> {
                                            inputText = ""
                                            keyboardController?.hide()
                                            onToggleListening()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isThinking -> {
                                    Icon(
                                        imageVector = Icons.Outlined.Stop,
                                        contentDescription = "Стоп",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                isListening -> {
                                    VoiceWaveformDots(rmsLevel = voiceRmsLevel, phaseDeg = floatPhase)
                                }
                                inputText.isNotBlank() -> {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = "Отправить",
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Outlined.Mic,
                                        contentDescription = "Голосовой запрос",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Popular-AI Smart Copy & Select Sheet (1-tap copy for every extracted snippet + free SelectionContainer!)
    val sheetMsg = selectSheetMessage
    if (sheetMsg != null) {
        val blocks = remember(sheetMsg.id, sheetMsg.text) { parseMarkdownBlocks(sheetMsg.text) }
        val snippets = remember(sheetMsg.id, sheetMsg.text, sheetMsg.copyText) { extractSmartSnippets(sheetMsg, blocks) }

        ModalBottomSheet(
            onDismissRequest = { selectSheetMessage = null },
            containerColor = scheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Выбрать и скопировать",
                        style = MaterialTheme.typography.titleLarge
                    )
                    sheetMsg.usedModelLabel?.let { lbl ->
                        Text(
                            text = shortModelName(lbl),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    snippets.forEach { snippet ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = scheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    copyWithFeedback(snippet.content, "Скопировано: ${snippet.title}")
                                    selectSheetMessage = null
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = snippet.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = scheme.primary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Копировать",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = snippet.content,
                                    style = if (snippet.isCode) {
                                        MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    color = scheme.onSurface,
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = "Или выделите нужные слова вручную:",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = sheetMsg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                lineHeight = 22.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            copyWithFeedback(sheetMsg.copyText.ifBlank { sheetMsg.text }, "Скопировано")
                            selectSheetMessage = null
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (sheetMsg.copyText.isNotBlank()) "Готовый текст" else "Копировать всё")
                    }
                    OutlinedButton(
                        onClick = {
                            shareText(sheetMsg.copyText.ifBlank { sheetMsg.text })
                            selectSheetMessage = null
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Поделиться")
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    glass: com.herlauncher.app.model.GlassDockSettings,
    backdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    onClick: () -> Unit
) {
    CrystalGlassSurface(
        shape = CircleShape,
        cornerRadiusDp = 18f,
        glass = glass.copy(opacity = 0.24f),
        isDark = true,
        backdrop = backdrop,
        blurredBackdrop = blurredBackdrop,
        tintColor = Color(0xFF141824),
        elevationDp = 4.dp,
        forceEnableGlass = true,
        modifier = Modifier
            .size(36.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AiBubbleItem(
    message: AiChatMessage,
    isSpeaking: Boolean,
    isLoadingSpeech: Boolean = false,
    isLatestAssistant: Boolean,
    hasCustomKey: Boolean,
    trialRemaining: Int,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    getDisplayLabel: (AppInfo) -> String,
    onCopyText: (String, String) -> Unit,
    onSpeak: () -> Unit,
    onOpenSelectSheet: () -> Unit,
    onRegenerate: () -> Unit,
    onShare: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onOpenUrl: (String) -> Unit,
    onSuggestionTap: (String) -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    if (message.isUser) {
        val userShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            CrystalGlassSurface(
                shape = userShape,
                cornerRadiusDp = 22f,
                glass = settings.glassDock.copy(opacity = 0.34f, tintStrength = 0.44f),
                isDark = true,
                backdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                tintColor = scheme.primary,
                elevationDp = 6.dp,
                forceEnableGlass = true,
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clickable { onCopyText(message.text, "Запрос скопирован") }
            ) {
                Box(modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    } else {
        val blocks = remember(message.id, message.text) { parseMarkdownBlocks(message.text) }
        val detectedUrls = remember(message.id, message.text) {
            urlDetectRegex.findAll(message.text).map { it.value }.distinct().take(2).toList()
        }
        var copiedWhole by remember(message.id) { mutableStateOf(false) }
        var copiedSmart by remember(message.id) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val aiShape = RoundedCornerShape(topStart = 20.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp)
            CrystalGlassSurface(
                shape = aiShape,
                cornerRadiusDp = 22f,
                glass = settings.glassDock.copy(opacity = 0.28f),
                isDark = true,
                backdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                tintColor = if (message.isError) Color(0xFF331418) else Color(0xFF141824),
                elevationDp = 8.dp,
                forceEnableGlass = true,
                modifier = Modifier.widthIn(max = 330.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    // Rich Markdown blocks + Code cards with 1-tap copy
                    blocks.forEach { block ->
                        when (block) {
                            is MdBlock.Prose -> {
                                val styled = remember(block.text) {
                                    formatInlineMarkdown(block.text, Color(0xFFB5E3FF))
                                }
                                SelectionContainer {
                                    Text(
                                        text = styled,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.96f),
                                        lineHeight = 21.sp
                                    )
                                }
                            }
                            is MdBlock.Code -> {
                                CodeBlockCard(
                                    language = block.language,
                                    code = block.code,
                                    onCopy = { onCopyText(block.code, "Код скопирован") }
                                )
                            }
                        }
                    }

                    // Auto-extracted Ready-to-Copy Card (AI picks the exact snippet so user doesn't manually select!)
                    if (message.copyText.isNotBlank() && !message.isError) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1E263D).copy(alpha = 0.75f))
                                .border(
                                    1.dp,
                                    if (copiedSmart) Color(0xFF6EF0B2).copy(alpha = 0.65f)
                                    else Color(0xFFB5E3FF).copy(alpha = 0.35f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onCopyText(message.copyText, "Готовый текст скопирован")
                                    copiedSmart = true
                                    scope.launch {
                                        delay(1700)
                                        copiedSmart = false
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Готово к вставке",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (copiedSmart) Color(0xFF7AF2BA) else Color(0xFFB5E3FF)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedSmart) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = "Скопировать готовый текст",
                                        tint = if (copiedSmart) Color(0xFF7AF2BA) else Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (copiedSmart) "Скопировано" else "Копировать",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (copiedSmart) Color(0xFF7AF2BA) else Color.White
                                    )
                                }
                            }
                            Text(
                                text = message.copyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 18.sp
                            )
                        }
                    }

                    // Launched App Chip
                    val app = message.launchedApp
                    if (app != null) {
                        var appIconBmp by remember(app.key, settings.iconShape, settings.iconThemeMode) {
                            val key = iconEngine.buildCacheKey(
                                appKey = app.key,
                                iconShape = settings.iconShape,
                                iconThemeMode = settings.iconThemeMode,
                                activeIconPack = settings.activeIconPackPackage,
                                customIconUri = settings.customIconUriByKey[app.key],
                                colorScheme = scheme,
                                isDark = isDark,
                                sizePx = 96
                            )
                            mutableStateOf<ImageBitmap?>(iconEngine.getCachedIcon(key))
                        }
                        LaunchedEffect(app.key, settings.iconShape, settings.iconThemeMode) {
                            if (appIconBmp == null) {
                                appIconBmp = iconEngine.loadIconBitmap(
                                    app = app,
                                    iconShape = settings.iconShape,
                                    iconThemeMode = settings.iconThemeMode,
                                    activeIconPack = settings.activeIconPackPackage,
                                    customIconUri = settings.customIconUriByKey[app.key],
                                    colorScheme = scheme,
                                    isDark = isDark,
                                    sizePx = 96
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable { onLaunchApp(app) }
                                .padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            appIconBmp?.let { bmp ->
                                Image(
                                    bitmap = bmp,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = getDisplayLabel(app),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.80f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else if (!message.webSearchQuery.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF4B7BFF).copy(alpha = 0.30f))
                                .border(1.dp, Color(0xFFB5D2FF).copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    onOpenUrl("https://www.google.com/search?q=${Uri.encode(message.webSearchQuery)}")
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Открыть поиск: ${message.webSearchQuery.take(26)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    } else if (message.executedActionLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF7B5CFF).copy(alpha = 0.28f))
                                .border(1.dp, Color(0xFFCBB6FF).copy(alpha = 0.45f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = message.executedActionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    // Auto-detected URLs
                    if (detectedUrls.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            detectedUrls.forEach { url ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                        .clickable { onOpenUrl(url) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = Color(0xFFB5E3FF), modifier = Modifier.size(13.dp))
                                    Text(
                                        text = url.removePrefix("https://").removePrefix("http://").take(28),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    if (message.isError && !hasCustomKey && trialRemaining <= 0) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF8C6EFF).copy(alpha = 0.42f))
                                .border(1.dp, Color(0xFFE0CEFF).copy(alpha = 0.55f), CircleShape)
                                .clickable(onClick = onOpenAiSettings)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Вставить ключ Qwen 3.5",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // ChatGPT / Gemini style Action Bar right below the AI reply
            if (!message.isError) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MessageActionPill(
                        icon = if (copiedWhole) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        label = if (copiedWhole) "Скопировано" else "Копировать",
                        highlighted = copiedWhole,
                        onClick = {
                            onCopyText(message.copyText.ifBlank { message.text }, "Ответ скопирован")
                            copiedWhole = true
                            scope.launch {
                                delay(1700)
                                copiedWhole = false
                            }
                        }
                    )
                    MessageActionPill(
                        icon = Icons.Outlined.SelectAll,
                        label = "Фрагменты",
                        onClick = onOpenSelectSheet
                    )
                    MessageActionPill(
                        icon = if (isSpeaking) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
                        label = when {
                            isLoadingSpeech -> "Загрузка..."
                            isSpeaking -> "Стоп"
                            else -> "Озвучить"
                        },
                        highlighted = isSpeaking || isLoadingSpeech,
                        onClick = onSpeak
                    )
                    if (isLatestAssistant) {
                        MessageActionPill(
                            icon = Icons.Outlined.Refresh,
                            label = "Ещё раз",
                            onClick = onRegenerate
                        )
                    }
                    MessageActionPill(
                        icon = Icons.Outlined.Share,
                        label = "Поделиться",
                        onClick = onShare
                    )
                }
            }

            // Smart AI-generated Follow-up Suggestion Chips under latest reply
            if (isLatestAssistant && message.suggestions.isNotEmpty() && !message.isError) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 2.dp, start = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    message.suggestions.forEach { chip ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF1F2235).copy(alpha = 0.80f))
                                .border(1.dp, Color(0xFFCBB6FF).copy(alpha = 0.34f), CircleShape)
                                .clickable { onSuggestionTap(chip) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFD2BEFF),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    onCopy: () -> Unit
) {
    var copied by remember(code) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0D16).copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = language.ifBlank { "code" }.lowercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = Color.White.copy(alpha = 0.65f)
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        onCopy()
                        copied = true
                        scope.launch {
                            delay(1600)
                            copied = false
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = "Копировать код",
                    tint = if (copied) Color(0xFF7AF2BA) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (copied) "Скопировано" else "Копировать",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (copied) Color(0xFF7AF2BA) else Color.White.copy(alpha = 0.88f)
                )
            }
        }
        SelectionContainer {
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                ),
                color = Color(0xFFE5EEFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun MessageActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (highlighted) Color(0xFF1A3A2B).copy(alpha = 0.85f)
                else Color(0xFF141824).copy(alpha = 0.76f)
            )
            .border(
                1.dp,
                if (highlighted) Color(0xFF7AF2BA).copy(alpha = 0.55f)
                else Color.White.copy(alpha = 0.16f),
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) Color(0xFF7AF2BA) else Color.White.copy(alpha = 0.86f),
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) Color(0xFF7AF2BA) else Color.White.copy(alpha = 0.88f)
        )
    }
}

@Composable
private fun ThinkingLiquidGlassBubble() {
    val infiniteTransition = rememberInfiniteTransition(label = "thinking_dots")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "dots_phase"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1A1728).copy(alpha = 0.78f))
            .border(1.dp, Color(0xFFCBB6FF).copy(alpha = 0.34f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(3) { idx ->
            val active = ((pulse - idx).let { d -> if (d < 0f) 1f + d else d }).coerceIn(0f, 1f)
            val alpha = 0.35f + (1f - active) * 0.65f
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD6B8FF).copy(alpha = alpha))
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Думаю...",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.90f)
        )
    }
}

@Composable
private fun VoiceWaveformDots(rmsLevel: Float, phaseDeg: Float) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val base = 6f + rmsLevel.coerceIn(0f, 1f) * 14f
        repeat(4) { idx ->
            val wave = sin(Math.toRadians((phaseDeg * 2f + idx * 75f).toDouble())).toFloat()
            val h = (base + wave * 5f).coerceIn(5f, 22.dp.value).dp
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(h)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

private fun shortModelName(modelId: String): String {
    val clean = modelId.substringAfter('/').trim()
    return when {
        clean.contains("gpt-oss-120b", ignoreCase = true) -> "GPT-OSS 120B"
        clean.contains("gpt-oss-20b", ignoreCase = true) -> "GPT-OSS 20B"
        clean.contains("llama-3.3-70b", ignoreCase = true) -> "Llama 3.3 70B"
        clean.contains("qwen3-30b", ignoreCase = true) -> "Qwen 3 30B"
        clean.contains("qwen2.5-coder-32b", ignoreCase = true) -> "Qwen 2.5 32B"
        clean.contains("qwen3.5-plus", ignoreCase = true) -> "Qwen 3.5 Plus"
        clean.contains("qwen3.5-flash", ignoreCase = true) -> "Qwen 3.5 Flash"
        clean.contains("qwen3.5-35b", ignoreCase = true) -> "Qwen 3.5 35B"
        clean.contains("qwen3.5-27b", ignoreCase = true) -> "Qwen 3.5 27B"
        clean.contains("qwen3.5-9b", ignoreCase = true) -> "Qwen 3.5 9B"
        clean.contains("qwen3.5", ignoreCase = true) -> "Qwen 3.5"
        clean.isBlank() -> "GPT-OSS 120B"
        else -> clean.take(18)
    }
}
