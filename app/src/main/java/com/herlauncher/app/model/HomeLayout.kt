package com.herlauncher.app.model

enum class BuiltInWidgetType(
    val title: String,
    val defaultSpanX: Int,
    val defaultSpanY: Int
) {
    CLOCK_DIGITAL("Часы Pixel", 4, 2),
    CLOCK_ANALOG("Аналоговые часы", 2, 2),
    CALENDAR_COMPACT("Календарь", 2, 2),
    BATTERY_DEVICE("Батарея", 2, 1),
    QUICK_NOTE("Заметка Material You", 4, 1)
}

sealed interface HomeItem {
    val id: String
    val page: Int
    val row: Int
    val col: Int
    val spanX: Int
    val spanY: Int

    data class AppShortcut(
        override val id: String,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        val componentKey: String
    ) : HomeItem {
        override val spanX: Int = 1
        override val spanY: Int = 1
    }

    data class FolderItem(
        override val id: String,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        val title: String,
        val appKeys: List<String>
    ) : HomeItem {
        override val spanX: Int = 1
        override val spanY: Int = 1
    }

    data class BuiltInWidget(
        override val id: String,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        override val spanX: Int,
        override val spanY: Int,
        val widgetType: BuiltInWidgetType,
        val noteText: String = "Быстрая заметка..."
    ) : HomeItem
}

data class LauncherLayout(
    val pageCount: Int = 2,
    val items: List<HomeItem> = emptyList(),
    val dockKeys: List<String> = emptyList(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val recentAppKeys: List<String> = emptyList()
)
