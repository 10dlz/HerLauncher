package com.herlauncher.app.model

enum class BuiltInWidgetType(
    val title: String,
    val defaultSpanX: Int,
    val defaultSpanY: Int
) {
    CLOCK_DIGITAL("Часы", 4, 2),
    CLOCK_ANALOG("Аналоговые часы", 2, 2),
    CALENDAR_COMPACT("Календарь", 2, 2),
    BATTERY_DEVICE("Батарея", 2, 1),
    QUICK_NOTE("Заметка", 4, 1)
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

    data class PinnedShortcut(
        override val id: String,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        val packageName: String,
        val shortcutId: String,
        val label: String,
        val iconPath: String? = null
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
        val noteText: String = ""
    ) : HomeItem

    data class SystemWidget(
        override val id: String,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        override val spanX: Int,
        override val spanY: Int,
        val appWidgetId: Int,
        val providerClass: String = ""
    ) : HomeItem
}

data class LauncherLayout(
    val pageCount: Int = 2,
    val items: List<HomeItem> = emptyList(),
    val dockKeys: List<String> = emptyList(),
    val dockFolders: Map<String, HomeItem.FolderItem> = emptyMap(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val recentAppKeys: List<String> = emptyList(),
    val smartFeedNote: String = ""
) {
    companion object {
        const val DOCK_FOLDER_PREFIX = "folder:"

        fun dockFolderKey(folderId: String): String = "$DOCK_FOLDER_PREFIX$folderId"
        fun isDockFolderKey(key: String): Boolean = key.startsWith(DOCK_FOLDER_PREFIX)
        fun extractDockFolderId(key: String): String = key.removePrefix(DOCK_FOLDER_PREFIX)
    }
}
