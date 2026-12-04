package com.herlauncher.app.model

import androidx.compose.ui.geometry.Offset

sealed interface DragSource {
    data class Home(val item: HomeItem) : DragSource
    data class Dock(val index: Int, val app: AppInfo) : DragSource
    data class DockFolder(val index: Int, val folder: HomeItem.FolderItem) : DragSource
    data class Drawer(val app: AppInfo) : DragSource
    data class Folder(val folderId: String, val app: AppInfo) : DragSource
}

sealed interface DropTarget {
    data class HomeCell(val page: Int, val row: Int, val col: Int) : DropTarget
    data class MergeIntoFolder(val targetItemId: String, val page: Int, val row: Int, val col: Int) : DropTarget
    data class AddToFolder(val folderId: String, val page: Int, val row: Int, val col: Int) : DropTarget
    data class DockSlot(val index: Int) : DropTarget
    data object TopRemove : DropTarget
    data object TopAppInfo : DropTarget
    data object TopUninstall : DropTarget
}

data class DragSession(
    val source: DragSource,
    val app: AppInfo?,
    val homeItem: HomeItem?,
    val pointerRootOffset: Offset,
    val startRootOffset: Offset,
    val totalDragDistancePx: Float = 0f,
    val hasEnteredDrag: Boolean = false
)
