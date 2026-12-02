package com.herlauncher.app.model

enum class ThemeMode(val title: String) {
    SYSTEM("Как в системе"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

enum class PaletteSource(val title: String, val subtitle: String) {
    WALLPAPER_SYSTEM("Цвета обоев", "Автоматически из текущих обоев системы"),
    WALLPAPER_IMAGE("Из фото", "Извлечь палитру из выбранной картинки"),
    PRESET("Готовые и свой цвет", "Выбрать оттенок Material You вручную")
}

enum class PaletteStyle(val title: String) {
    TONAL_SPOT("Pixel Стандарт"),
    VIBRANT("Насыщенный"),
    PASTEL("Пастельный"),
    EXPRESSIVE("Выразительный"),
    MONOCHROME("Монохром")
}

enum class IconShape(val title: String) {
    CIRCLE("Круг (Pixel)"),
    SQUIRCLE("Сквиркл"),
    ROUNDED_SQUARE("Закруглённый"),
    TEARDROP("Капля"),
    PEBBLE("Галька")
}

enum class IconThemeMode(val title: String, val subtitle: String) {
    ORIGINAL("Оригинальные", "Стандартные цветные значки приложений"),
    ANDROID_13_THEMED("Тематические (Android 13)", "Только для приложений с поддержкой монохрома"),
    FORCE_MATERIAL_YOU("Все в Material You", "Автоматически перекрашивать абсолютно все значки")
}

data class GlassDockSettings(
    val enabled: Boolean = true,
    val opacity: Float = 0.42f,
    val blurRadiusDp: Float = 22f,
    val cornerRadiusDp: Float = 28f,
    val borderGlow: Boolean = true,
    val tintStrength: Float = 0.35f
)

data class MonetPreset(
    val id: String,
    val name: String,
    val seedArgb: Int
)

object MonetPresets {
    val list = listOf(
        MonetPreset("pixel_blue", "Pixel Небо", 0xFF4C8BF5.toInt()),
        MonetPreset("rose_pastel", "Нежный розовый", 0xFFD88C9A.toInt()),
        MonetPreset("lime_olive", "Оливковый лайм", 0xFFA7C957.toInt()),
        MonetPreset("lavender", "Лаванда", 0xFF9B89D9.toInt()),
        MonetPreset("terracotta", "Терракота", 0xFFC97B63.toInt()),
        MonetPreset("sage", "Шалфей", 0xFF6B9E88.toInt()),
        MonetPreset("amber", "Тёплый песок", 0xFFD8A45C.toInt()),
        MonetPreset("ocean", "Глубокий океан", 0xFF3A7D8C.toInt())
    )
}

data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val paletteSource: PaletteSource = PaletteSource.WALLPAPER_SYSTEM,
    val paletteStyle: PaletteStyle = PaletteStyle.TONAL_SPOT,
    val seedColorArgb: Int = MonetPresets.list.first().seedArgb,
    val iconShape: IconShape = IconShape.CIRCLE,
    val iconThemeMode: IconThemeMode = IconThemeMode.FORCE_MATERIAL_YOU,
    val iconScale: Float = 1.0f,
    val activeIconPackPackage: String? = null,
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val showHomeLabels: Boolean = true,
    val showDrawerLabels: Boolean = true,
    val showAtAGlance: Boolean = true,
    val showWeatherInAtAGlance: Boolean = true,
    val weatherCity: String = "",
    val showSearchInDock: Boolean = true,
    val showSuggestedAppsInDrawer: Boolean = true,
    val swipeDownForNotifications: Boolean = true,
    val glassDock: GlassDockSettings = GlassDockSettings(),
    val hiddenAppKeys: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val customIconUriByKey: Map<String, String> = emptyMap(),
    val customWallpaperPath: String? = null,
    val useCustomWallpaperBackground: Boolean = false
)
