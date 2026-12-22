package com.herlauncher.app.model

enum class ThemeMode(val title: String) {
    SYSTEM("Системная"),
    LIGHT("Светлая"),
    DARK("Тёмная"),
    SCHEDULE("По расписанию")
}

enum class PaletteSource(val title: String, val subtitle: String) {
    WALLPAPER_SYSTEM("Цвета обоев", "Из текущих обоев"),
    WALLPAPER_IMAGE("Из фото", "Палитра выбранного фото"),
    PRESET("Свой цвет", "Палитра вручную")
}

enum class PaletteStyle(val title: String) {
    TONAL_SPOT("Pixel"),
    VIBRANT("Насыщенный"),
    PASTEL("Пастельный"),
    EXPRESSIVE("Контрастный"),
    MONOCHROME("Монохром")
}

enum class IconShape(val title: String) {
    CIRCLE("Круг"),
    SQUIRCLE("Сквиркл"),
    SCALLOPED("Лепесток"),
    ROUNDED_SQUARE("Квадрат"),
    TEARDROP("Капля"),
    PEBBLE("Галька")
}

enum class IconThemeMode(val title: String, val subtitle: String) {
    ORIGINAL("Оригинальные", "Обычные цветные значки"),
    ANDROID_13_THEMED("Тематические", "Только с поддержкой Android 13"),
    FORCE_MATERIAL_YOU("Все в Material You", "Единый стиль для всех значков")
}

enum class GlassStyle(val title: String) {
    LIQUID("Жидкое стекло"),
    FROSTED("Матовое")
}

enum class HomeHeaderStyle(val title: String, val subtitle: String) {
    PIXEL_AT_A_GLANCE("Pixel", "Классическая строка «Самое главное»"),
    EXPRESSIVE_CLOCK("Expressive", "Крупные часы, дата и плеер Material You"),
    MEDIA_FOCUS("Медиа", "Дата рядом с текущим треком"),
    COMPACT("Компактный", "Узкая стеклянная капсула сверху")
}

enum class AppAnimationStyle(val title: String, val subtitle: String) {
    PIXEL_SPRING("Пружина Pixel", "Плавный отскок при открытии и возврате"),
    FLUID_ZOOM("Глубокий зум", "Выраженный зум рабочего стола"),
    SNAPPY("Быстрая", "Минимальная задержка переключения"),
    OFF("Выкл.", "Без анимаций переходов")
}

enum class PageTransitionStyle(val title: String, val subtitle: String) {
    NONE("Обычный", "Стандартная прокрутка без искажений"),
    DEPTH("Глубина", "Мягкий масштаб и прозрачность краёв"),
    CUBE("3D Куб", "Плавный объёмный поворот страниц"),
    CAROUSEL("Карусель", "Перспектива и лёгкий наклон карточек"),
    STACK("Карточки", "Новая страница наезжает поверх старой")
}

enum class SwipeDownAction(val title: String) {
    NOTIFICATIONS("Шторка уведомлений"),
    SEARCH("Поиск"),
    ASSISTANT("HerAi"),
    NONE("Отключено")
}

enum class DoubleTapAction(val title: String) {
    NONE("Отключено"),
    LOCK_SCREEN("Блокировка экрана"),
    ASSISTANT("Открыть HerAi"),
    SEARCH("Поиск и меню"),
    NOTIFICATIONS("Шторка уведомлений")
}

enum class AiProvider(
    val title: String,
    val subtitle: String,
    val defaultBaseUrl: String,
    val defaultModel: String
) {
    OPENROUTER(
        title = "OpenRouter",
        subtitle = "Qwen 3.5 и другие умные модели через единый ключ",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "qwen/qwen3.5-plus-02-15"
    ),
    DASHSCOPE(
        title = "Alibaba DashScope",
        subtitle = "Официальный API Qwen 3.5 от Alibaba Cloud",
        defaultBaseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1",
        defaultModel = "qwen3.5-plus"
    ),
    CUSTOM(
        title = "Свой OpenAI API",
        subtitle = "Любой совместимый сервер или прокси",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "qwen/qwen3.5-flash-02-23"
    )
}

enum class AiVoiceStyle(
    val voiceId: String,
    val title: String,
    val subtitle: String
) {
    KORE("Kore", "Kore", "Чистый женский голос Gemini"),
    AOEDE("Aoede", "Aoede", "Мягкий тёплый женский"),
    ZEPHYR("Zephyr", "Zephyr", "Лёгкий и живой"),
    PUCK("Puck", "Puck", "Живой мужской"),
    CHARON("Charon", "Charon", "Спокойный мужской"),
    FENRIR("Fenrir", "Fenrir", "Глубокий мужской")
}

enum class AiVoiceReplyMode(val title: String, val subtitle: String) {
    VOICE_ONLY("На голос", "Озвучивает ответ, когда спрашиваешь микрофоном"),
    ALWAYS("Всегда", "Озвучивает каждый ответ HerAi"),
    MANUAL("Вручную", "Только по кнопке «Озвучить»")
}

data class AiModelPreset(
    val id: String,
    val label: String,
    val provider: AiProvider
)

object AiQwenPresets {
    const val DEFAULT_MODEL_ID = "qwen/qwen3.5-plus-02-15"
    val list = listOf(
        AiModelPreset("qwen/qwen3.5-plus-02-15", "Qwen 3.5 Plus (Умная)", AiProvider.OPENROUTER),
        AiModelPreset("qwen/qwen3.5-35b-a3b", "Qwen 3.5 35B A3B", AiProvider.OPENROUTER),
        AiModelPreset("qwen/qwen3.5-27b", "Qwen 3.5 27B", AiProvider.OPENROUTER),
        AiModelPreset("qwen/qwen3.5-flash-02-23", "Qwen 3.5 Flash (Быстрая)", AiProvider.OPENROUTER),
        AiModelPreset("qwen/qwen3.5-9b", "Qwen 3.5 9B", AiProvider.OPENROUTER),
        AiModelPreset("qwen3.5-plus", "Qwen 3.5 Plus (DashScope)", AiProvider.DASHSCOPE),
        AiModelPreset("qwen3.5-flash", "Qwen 3.5 Flash (DashScope)", AiProvider.DASHSCOPE)
    )
}

enum class FolderPreviewStyle(val title: String) {
    GRID_2X2("Сетка 2×2"),
    COVER("Обложка")
}

enum class StylePreset(val title: String, val subtitle: String) {
    PIXEL_13("Pixel 13", "Чистый Android 13"),
    LIQUID_GLASS("Liquid Glass", "Оптическая линза и блики"),
    MINIMAL("Минимализм", "Без лишних подписей"),
    HER_VIOLET("Her Violet", "Фирменная палитра")
}

data class GlassDockSettings(
    val enabled: Boolean = true,
    val style: GlassStyle = GlassStyle.LIQUID,
    val opacity: Float = 0.24f,
    val blurRadiusDp: Float = 16f,
    val cornerRadiusDp: Float = 30f,
    val borderGlow: Boolean = true,
    val tintStrength: Float = 0.16f,
    val refractionStrength: Float = 0.85f,
    val twoGlassEnabled: Boolean = true,
    val chromaticDispersion: Float = 0.85f
)

data class MonetPreset(
    val id: String,
    val name: String,
    val seedArgb: Int
)

object MonetPresets {
    val list = listOf(
        MonetPreset("pixel_blue", "Pixel", 0xFF4C8BF5.toInt()),
        MonetPreset("her_violet", "Her Violet", 0xFF6B4EFF.toInt()),
        MonetPreset("rose_pastel", "Розовый", 0xFFD88C9A.toInt()),
        MonetPreset("lime_olive", "Оливковый", 0xFFA7C957.toInt()),
        MonetPreset("lavender", "Лаванда", 0xFF9B89D9.toInt()),
        MonetPreset("terracotta", "Терракота", 0xFFC97B63.toInt()),
        MonetPreset("sage", "Шалфей", 0xFF6B9E88.toInt()),
        MonetPreset("amber", "Песок", 0xFFD8A45C.toInt()),
        MonetPreset("ocean", "Океан", 0xFF3A7D8C.toInt())
    )
}

data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkScheduleStartHour: Int = 21,
    val darkScheduleEndHour: Int = 7,
    val paletteSource: PaletteSource = PaletteSource.WALLPAPER_SYSTEM,
    val paletteStyle: PaletteStyle = PaletteStyle.TONAL_SPOT,
    val seedColorArgb: Int = MonetPresets.list.first().seedArgb,
    val iconShape: IconShape = IconShape.CIRCLE,
    val iconThemeMode: IconThemeMode = IconThemeMode.FORCE_MATERIAL_YOU,
    val iconScale: Float = 1.0f,
    val activeIconPackPackage: String? = null,
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val drawerColumns: Int = 4,
    val homeMainPage: Int = 0,
    val lockHomeLayout: Boolean = false,
    val showHomeLabels: Boolean = true,
    val showDrawerLabels: Boolean = true,
    val showAtAGlance: Boolean = true,
    val homeHeaderStyle: HomeHeaderStyle = HomeHeaderStyle.EXPRESSIVE_CLOCK,
    val showWeatherInAtAGlance: Boolean = true,
    val showMediaInHeader: Boolean = true,
    val weatherCity: String = "",
    val enableSmartFeedPage: Boolean = true,
    val smartFeedShowMedia: Boolean = true,
    val smartFeedShowControls: Boolean = true,
    val smartFeedShowNote: Boolean = true,
    val showSearchInDock: Boolean = true,
    val showSuggestedAppsInDrawer: Boolean = true,
    val showDrawerCategories: Boolean = true,
    val hideHiddenTabCompletely: Boolean = false,
    val lockHiddenWithBiometrics: Boolean = false,
    val searchContactsEnabled: Boolean = false,
    val searchSettingsEnabled: Boolean = true,
    val enterLaunchesFirstResult: Boolean = true,
    val hideKeyboardOnScroll: Boolean = true,
    val swipeDownAction: SwipeDownAction = SwipeDownAction.NOTIFICATIONS,
    val doubleTapAction: DoubleTapAction = DoubleTapAction.NONE,
    val showNotificationDots: Boolean = true,
    val folderPreviewStyle: FolderPreviewStyle = FolderPreviewStyle.GRID_2X2,
    val appAnimationStyle: AppAnimationStyle = AppAnimationStyle.PIXEL_SPRING,
    val pageTransitionStyle: PageTransitionStyle = PageTransitionStyle.DEPTH,
    val animationSpeed: Float = 1.0f,
    val wallpaperZoomOnLaunch: Boolean = true,
    val wallpaperParallax: Float = 0.45f,
    val dimWallpaperInDark: Boolean = true,
    val hideStatusBar: Boolean = false,
    val glassWidgets: Boolean = true,
    val glassDock: GlassDockSettings = GlassDockSettings(),
    val hiddenAppKeys: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val customIconUriByKey: Map<String, String> = emptyMap(),
    val customSwipeUpByKey: Map<String, String> = emptyMap(),
    val customWallpaperPath: String? = null,
    val useCustomWallpaperBackground: Boolean = false,
    val debugCheckerboard: Boolean = false,
    val aiEnabled: Boolean = true,
    val aiProvider: AiProvider = AiProvider.OPENROUTER,
    val aiModel: String = AiQwenPresets.DEFAULT_MODEL_ID,
    val aiApiKey: String = "",
    val aiBaseUrl: String = "",
    val aiTrialUsedCount: Int = 0,
    val aiTrialMaxCount: Int = 150,
    val aiTrialResetsAtMs: Long = 0L,
    val aiCatMoodAuto: Boolean = true,
    val aiCatSoundEnabled: Boolean = true,
    val aiSpeakReplies: Boolean = false,
    val aiVoiceStyle: AiVoiceStyle = AiVoiceStyle.KORE,
    val aiVoiceReplyMode: AiVoiceReplyMode = AiVoiceReplyMode.VOICE_ONLY,
    val aiVoiceSpeed: Float = 1.0f
) {
    val swipeDownForNotifications: Boolean
        get() = swipeDownAction == SwipeDownAction.NOTIFICATIONS

    val doubleTapToLock: Boolean
        get() = doubleTapAction == DoubleTapAction.LOCK_SCREEN

    val hasCustomAiKey: Boolean
        get() = aiApiKey.isNotBlank()

    val aiTrialRemaining: Int
        get() = (aiTrialMaxCount - aiTrialUsedCount).coerceAtLeast(0)
}
