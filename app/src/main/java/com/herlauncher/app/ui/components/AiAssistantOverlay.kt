package com.herlauncher.app.ui.components

import android.media.MediaPlayer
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.R
import com.herlauncher.app.data.AiChatMessage
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantOverlay(
    visible: Boolean,
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    isListening: Boolean,
    voicePartialText: String,
    voiceRmsLevel: Float,
    speakingMessageId: String?,
    settings: LauncherSettings,
    isDark: Boolean,
    iconEngine: IconEngine,
    getDisplayLabel: (AppInfo) -> String,
    onDismiss: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onStopGenerating: () -> Unit,
    onToggleListening: () -> Unit,
    onSpeakMessage: (AiChatMessage) -> Unit,
    onLaunchAppFromMessage: (AppInfo) -> Unit,
    onClearChat: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var expandedMessage by remember { mutableStateOf<AiChatMessage?>(null) }
    var meowToastVisible by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val catJumpY = remember { Animatable(0f) }
    val catSquash = remember { Animatable(1f) }

    LaunchedEffect(voicePartialText, isListening) {
        if (isListening && voicePartialText.isNotBlank()) {
            inputText = voicePartialText
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            val lastIdx = messages.size - 1 + if (isThinking) 1 else 0
            runCatching { listState.animateScrollToItem(lastIdx.coerceAtLeast(0)) }
        }
    }

    val lastMsg = messages.lastOrNull()
    val catDrawableRes = remember(settings.aiCatMoodAuto, isListening, isThinking, lastMsg?.id) {
        when {
            !settings.aiCatMoodAuto -> R.drawable.cat_hermax_main
            isListening -> R.drawable.cat_hermax_rose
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
                animation = tween(durationMillis = if (isListening || isThinking) 1900 else 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "float_phase"
        )
        val auraAlpha by animateFloatAsState(
            targetValue = when {
                isListening -> 0.85f
                isThinking -> 0.75f
                else -> 0.48f
            },
            animationSpec = tween(320),
            label = "aura_alpha"
        )

        val borderColors = when {
            isListening -> listOf(Color(0xFFFF8E72), Color(0xFFFFC168), Color(0xFFDF6EFF), Color(0xFFFF8E72))
            isThinking -> listOf(Color(0xFF8C6EFF), Color(0xFF42D4FF), Color(0xFFC58CFF), Color(0xFF8C6EFF))
            else -> listOf(Color(0xFF8F6BFF), Color(0xFFD5A6FF), Color(0xFF6B8BFF), Color(0xFF8F6BFF))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0A0812).copy(alpha = 0.56f),
                            Color(0xFF0F0C1C).copy(alpha = 0.68f),
                            Color(0xFF0A0714).copy(alpha = 0.82f)
                        )
                    )
                )
        ) {
            // Luminous Liquid Glass Screen Edge Glow Aura (matching reference video)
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
                    alpha = auraAlpha * 0.28f,
                    style = Stroke(width = 18.dp.toPx())
                )
                drawRoundRect(
                    brush = brush,
                    cornerRadius = corner,
                    alpha = auraAlpha * 0.55f,
                    style = Stroke(width = 6.dp.toPx())
                )
                drawRoundRect(
                    brush = brush,
                    cornerRadius = corner,
                    alpha = auraAlpha * 0.90f,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Dismiss tap catcher on empty background area behind chat
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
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
                // Top Liquid Glass Status & Quick Controls Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val engineText = if (settings.aiApiKey.trim().startsWith("hl_dlz10_")) {
                        "Котик HerMax · Безлимит @dlz10"
                    } else if (settings.hasCustomAiKey) {
                        "${shortModelName(settings.aiModel)} · Свой ключ"
                    } else if (settings.aiTrialRemaining > 0) {
                        "Котик HerMax · Пробный (${settings.aiTrialRemaining}/${settings.aiTrialMaxCount})"
                    } else {
                        "Пробный лимит всё · Вставьте ключ"
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1A1727).copy(alpha = 0.72f))
                            .border(
                                width = 1.dp,
                                color = if (!settings.hasCustomAiKey && settings.aiTrialRemaining == 0) {
                                    Color(0xFFFFB77D).copy(alpha = 0.75f)
                                } else {
                                    Color.White.copy(alpha = 0.22f)
                                },
                                shape = CircleShape
                            )
                            .clickable(onClick = onOpenAiSettings)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (settings.hasCustomAiKey) Icons.Outlined.AutoAwesome else Icons.Outlined.Key,
                            contentDescription = null,
                            tint = Color(0xFFD6B8FF),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = engineText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (messages.isNotEmpty()) {
                            TopGlassCircleButton(
                                icon = Icons.Outlined.DeleteSweep,
                                contentDescription = "Очистить диалог",
                                onClick = onClearChat
                            )
                        }
                        TopGlassCircleButton(
                            icon = Icons.Outlined.Tune,
                            contentDescription = "Настройки ИИ",
                            onClick = onOpenAiSettings
                        )
                        TopGlassCircleButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Закрыть",
                            onClick = onDismiss
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Chat History List
                Box(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth()
                ) {
                    if (messages.isEmpty() && !isThinking) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color(0xFF1A1728).copy(alpha = 0.72f),
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(24.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Привет! Я Котик HerMax",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (settings.hasCustomAiKey) {
                                            "Подключён ${shortModelName(settings.aiModel)}. Могу открыть любое приложение или ответить на вопрос."
                                        } else {
                                            "Работает пробный ИИ Qwen (${settings.aiTrialRemaining} запросов бесплатно). Попроси меня открыть приложение или спроси что-нибудь!"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.80f),
                                        lineHeight = 17.sp
                                    )
                                }
                            }

                            val starterPrompts = listOf(
                                "Открой Telegram",
                                "Включи фонарик",
                                "Открой настройки",
                                "Расскажи факт про космос"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                starterPrompts.forEach { suggestion ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF211C33).copy(alpha = 0.74f))
                                            .border(1.dp, Color(0xFFCBB6FF).copy(alpha = 0.34f), CircleShape)
                                            .clickable { onSendPrompt(suggestion) }
                                            .padding(horizontal = 13.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.94f)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 6.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                AiBubbleItem(
                                    message = msg,
                                    isSpeaking = speakingMessageId == msg.id,
                                    hasCustomKey = settings.hasCustomAiKey,
                                    trialRemaining = settings.aiTrialRemaining,
                                    iconEngine = iconEngine,
                                    settings = settings,
                                    isDark = isDark,
                                    getDisplayLabel = getDisplayLabel,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(msg.text))
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    onSpeak = { onSpeakMessage(msg) },
                                    onExpand = { expandedMessage = msg },
                                    onLaunchApp = onLaunchAppFromMessage,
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

                // Authentic Floating HerMax Cat Mascot right above the input pill (matches video!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val hoverRad = Math.toRadians(floatPhase.toDouble())
                    val bobDp = (sin(hoverRad) * if (isListening || isThinking) 5.5 else 3.2).toFloat()
                    val tiltDeg = (sin(hoverRad * 0.5) * if (isListening) 4.0 else 2.2).toFloat()
                    val listeningPulse = if (isListening) (1f + (voiceRmsLevel.coerceIn(0f, 1f) * 0.14f)) else 1f

                    // Ambient HerMax cat shadow glow
                    Box(
                        modifier = Modifier
                            .size(width = 96.dp, height = 34.dp)
                            .offset(y = (-2).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        if (isListening) Color(0xFFFF8E72).copy(alpha = 0.42f)
                                        else Color(0xFF9E7BFF).copy(alpha = 0.44f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Image(
                        painter = painterResource(id = catDrawableRes),
                        contentDescription = "Котик HerMax",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(100.dp)
                            .graphicsLayer {
                                translationY = (bobDp.dp.toPx() + catJumpY.value.dp.toPx())
                                rotationZ = tiltDeg
                                scaleX = catSquash.value * listeningPulse
                                scaleY = (2f - catSquash.value) * listeningPulse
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
                            .offset(x = 58.dp, y = 2.dp)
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

                // Bottom Liquid Glass Capsule Input Bar ("Спроси ИИ..." / "Слушаю..." + Mic/Send/Stop pill)
                val capsuleBorderColor by animateColorAsState(
                    targetValue = when {
                        isListening -> Color(0xFFFFA570).copy(alpha = 0.85f)
                        isThinking -> Color(0xFFB394FF).copy(alpha = 0.80f)
                        else -> Color.White.copy(alpha = 0.30f)
                    },
                    animationSpec = tween(250),
                    label = "pill_border"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF231F34).copy(alpha = 0.82f),
                                    Color(0xFF141220).copy(alpha = 0.88f)
                                )
                            )
                        )
                        .border(width = 1.2.dp, color = capsuleBorderColor, shape = CircleShape)
                        .padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = if (isListening) "Слушаю..." else "Спроси ИИ...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isListening) Color(0xFFFFCFA8) else Color.White.copy(alpha = 0.65f)
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            enabled = !isThinking,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(Color(0xFFCBB6FF)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitText() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val pillWidth by animateDpAsState(
                        targetValue = if (isListening) 62.dp else 46.dp,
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
                                    else -> onToggleListening()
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

    val expanded = expandedMessage
    if (expanded != null) {
        ModalBottomSheet(
            onDismissRequest = { expandedMessage = null },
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
                        text = "Ответ Котика HerMax",
                        style = MaterialTheme.typography.titleLarge
                    )
                    expanded.usedModelLabel?.let { lbl ->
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
                        .height(260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = expanded.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        lineHeight = 24.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(expanded.text))
                            expandedMessage = null
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Копировать")
                    }
                    Button(
                        onClick = { onSpeakMessage(expanded) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Озвучить")
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGlassCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFF1A1727).copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AiBubbleItem(
    message: AiChatMessage,
    isSpeaking: Boolean,
    hasCustomKey: Boolean,
    trialRemaining: Int,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    getDisplayLabel: (AppInfo) -> String,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onExpand: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF6B4EFF).copy(alpha = 0.62f),
                                Color(0xFF4932B5).copy(alpha = 0.68f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFFCBB6FF).copy(alpha = 0.42f),
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp)
                    )
                    .padding(horizontal = 15.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    lineHeight = 20.sp
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            // Video-style 3-action top-left mini glass capsule (Copy, Speak, Expand)
            Row(
                modifier = Modifier
                    .padding(start = 4.dp, bottom = 5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF151220).copy(alpha = 0.76f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Копировать",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onCopy)
                )
                Icon(
                    imageVector = if (isSpeaking) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = "Озвучить",
                    tint = if (isSpeaking) Color(0xFFFFB77D) else Color.White.copy(alpha = 0.88f),
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onSpeak)
                )
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = "Развернуть",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier
                        .size(15.dp)
                        .clickable(onClick = onExpand)
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 315.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp))
                    .background(
                        Color(0xFF181524).copy(alpha = 0.76f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (message.isError) Color(0xFFFF9B8C).copy(alpha = 0.55f)
                        else Color.White.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp)
                    )
                    .padding(horizontal = 15.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.96f),
                    lineHeight = 20.sp
                )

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
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                            .clickable { onLaunchApp(app) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        appIconBmp?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = getDisplayLabel(app),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Нажмите, чтобы открыть",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD6B8FF)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f)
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
        val base = 6f + rmsLevel.coerceIn(0f, 1f) * 12f
        repeat(4) { idx ->
            val wave = sin(Math.toRadians((phaseDeg * 2f + idx * 75f).toDouble())).toFloat()
            val h = (base + wave * 5f).coerceIn(5f, 22f).dp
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
        clean.contains("qwen3.5-flash", ignoreCase = true) -> "Qwen 3.5 Flash"
        clean.contains("qwen3.5-plus", ignoreCase = true) -> "Qwen 3.5 Plus"
        clean.contains("qwen3.5-35b", ignoreCase = true) -> "Qwen 3.5 35B"
        clean.contains("qwen3.5-27b", ignoreCase = true) -> "Qwen 3.5 27B"
        clean.contains("qwen3.5-9b", ignoreCase = true) -> "Qwen 3.5 9B"
        clean.contains("qwen3.5", ignoreCase = true) -> "Qwen 3.5"
        clean.isBlank() -> "Qwen 3.5 Flash"
        else -> clean.take(18)
    }
}
