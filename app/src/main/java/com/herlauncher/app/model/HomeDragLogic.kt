package com.herlauncher.app.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import java.util.UUID

/**
 * Pure hit-testing, edge-paging, and home-grid layout reduction helpers for drag-and-drop.
 */
object HomeLayoutReducer {

    fun relocateItem(item: HomeItem, page: Int, row: Int, col: Int): HomeItem = when (item) {
        is HomeItem.AppShortcut -> item.copy(page = page, row = row, col = col)
        is HomeItem.PinnedShortcut -> item.copy(page = page, row = row, col = col)
        is HomeItem.FolderItem -> item.copy(page = page, row = row, col = col)
        is HomeItem.BuiltInWidget -> item.copy(page = page, row = row, col = col)
        is HomeItem.SystemWidget -> item.copy(page = page, row = row, col = col)
    }

    fun findFreeRectOnPage(
        layout: LauncherLayout,
        page: Int,
        cols: Int,
        rows: Int,
        spanX: Int,
        spanY: Int
    ): Pair<Int, Int>? {
        val pageItems = layout.items.filter { it.page == page }
        for (r in 0..(rows - spanY)) {
            for (c in 0..(cols - spanX)) {
                val overlaps = pageItems.any { item ->
                    val rOverlap = r < item.row + item.spanY && r + spanY > item.row
                    val cOverlap = c < item.col + item.spanX && c + spanX > item.col
                    rOverlap && cOverlap
                }
                if (!overlaps) return r to c
            }
        }
        return null
    }

    fun moveHomeItem(
        current: LauncherLayout,
        itemId: String,
        newPage: Int,
        newRow: Int,
        newCol: Int,
        gridColumns: Int,
        gridRows: Int,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): LauncherLayout? {
        if (newPage < 0) return null
        val moving = current.items.firstOrNull { it.id == itemId } ?: return null
        val safeCols = gridColumns.coerceAtLeast(1)
        val safeRows = gridRows.coerceAtLeast(1)
        val clampedRow = newRow.coerceIn(0, (safeRows - moving.spanY).coerceAtLeast(0))
        val clampedCol = newCol.coerceIn(0, (safeCols - moving.spanX).coerceAtLeast(0))
        val nextPageCount = maxOf(current.pageCount, newPage + 1)

        if (moving is HomeItem.AppShortcut) {
            val target = current.items.firstOrNull {
                it.id != itemId && it.page == newPage &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
            }
            if (target is HomeItem.AppShortcut) {
                val folder = HomeItem.FolderItem(
                    id = idGenerator(),
                    page = newPage,
                    row = clampedRow,
                    col = clampedCol,
                    title = "Папка",
                    appKeys = listOf(target.componentKey, moving.componentKey)
                )
                val remaining = current.items.filterNot { it.id == itemId || it.id == target.id }
                return current.copy(pageCount = nextPageCount, items = remaining + folder)
            } else if (target is HomeItem.FolderItem) {
                val updatedFolder = target.copy(appKeys = (target.appKeys + moving.componentKey).distinct())
                val remaining = current.items.filterNot { it.id == itemId }.map {
                    if (it.id == target.id) updatedFolder else it
                }
                return current.copy(pageCount = nextPageCount, items = remaining)
            }
        }

        if (moving.spanX > 1 || moving.spanY > 1) {
            val overlapsOther = current.items.any { other ->
                other.id != itemId && other.page == newPage &&
                    clampedRow < other.row + other.spanY &&
                    clampedRow + moving.spanY > other.row &&
                    clampedCol < other.col + other.spanX &&
                    clampedCol + moving.spanX > other.col
            }
            val (destRow, destCol) = if (!overlapsOther) {
                clampedRow to clampedCol
            } else {
                val layoutWithoutMoving = current.copy(items = current.items.filterNot { it.id == itemId })
                findFreeRectOnPage(
                    layoutWithoutMoving,
                    newPage,
                    safeCols,
                    safeRows,
                    moving.spanX,
                    moving.spanY
                ) ?: return null
            }
            val updatedItems = current.items.map { item ->
                if (item.id == itemId) relocateItem(item, newPage, destRow, destCol) else item
            }
            return current.copy(pageCount = nextPageCount, items = updatedItems)
        }

        val occupant = current.items.firstOrNull {
            it.id != itemId && it.page == newPage &&
                clampedRow in it.row until (it.row + it.spanY) &&
                clampedCol in it.col until (it.col + it.spanX)
        }
        if (occupant != null && (occupant.spanX > 1 || occupant.spanY > 1)) {
            val withoutMoving = current.copy(items = current.items.filterNot { it.id == itemId })
            val free = findFreeRectOnPage(withoutMoving, newPage, safeCols, safeRows, 1, 1) ?: return null
            val updatedItems = current.items.map { item ->
                if (item.id == itemId) relocateItem(item, newPage, free.first, free.second) else item
            }
            return current.copy(pageCount = nextPageCount, items = updatedItems)
        }

        val updatedItems = current.items.map { item ->
            when (item.id) {
                itemId -> relocateItem(item, newPage, clampedRow, clampedCol)
                occupant?.id -> if (occupant.spanX == 1 && occupant.spanY == 1 && moving.spanX == 1 && moving.spanY == 1) {
                    relocateItem(item, moving.page, moving.row, moving.col)
                } else {
                    item
                }
                else -> item
            }
        }
        return current.copy(pageCount = nextPageCount, items = updatedItems)
    }

    fun dropDrawerAppOnHome(
        current: LauncherLayout,
        appKey: String,
        page: Int,
        row: Int,
        col: Int,
        mergeTargetId: String?,
        addToFolderId: String?,
        gridColumns: Int,
        gridRows: Int,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): LauncherLayout? {
        if (page < 0) return null
        val safeCols = gridColumns.coerceAtLeast(1)
        val safeRows = gridRows.coerceAtLeast(1)
        val clampedRow = row.coerceIn(0, safeRows - 1)
        val clampedCol = col.coerceIn(0, safeCols - 1)

        if (addToFolderId != null) {
            val updatedItems = current.items.map { item ->
                if (item is HomeItem.FolderItem && item.id == addToFolderId) {
                    item.copy(appKeys = (item.appKeys + appKey).distinct())
                } else item
            }
            return current.copy(items = updatedItems)
        }

        if (mergeTargetId != null) {
            val target = current.items.firstOrNull { it.id == mergeTargetId } as? HomeItem.AppShortcut
            if (target != null && target.componentKey != appKey) {
                val folder = HomeItem.FolderItem(
                    id = idGenerator(),
                    page = target.page,
                    row = target.row,
                    col = target.col,
                    title = "Папка",
                    appKeys = listOf(target.componentKey, appKey)
                )
                return current.copy(items = current.items.filterNot { it.id == target.id } + folder)
            }
        }

        val occupied = current.items.any {
            it.page == page &&
                clampedRow in it.row until (it.row + it.spanY) &&
                clampedCol in it.col until (it.col + it.spanX)
        }
        val (targetRow, targetCol) = if (!occupied) {
            clampedRow to clampedCol
        } else {
            findFreeRectOnPage(current, page, safeCols, safeRows, 1, 1) ?: return null
        }

        val newItem = HomeItem.AppShortcut(
            id = idGenerator(),
            page = page,
            row = targetRow,
            col = targetCol,
            componentKey = appKey
        )
        return current.copy(
            pageCount = maxOf(current.pageCount, page + 1),
            items = current.items + newItem
        )
    }

    fun dropFolderAppOnHome(
        current: LauncherLayout,
        folderId: String,
        appKey: String,
        page: Int,
        row: Int,
        col: Int,
        mergeTargetId: String?,
        addToFolderId: String?,
        gridColumns: Int,
        gridRows: Int,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): LauncherLayout? {
        if (page < 0 || addToFolderId == folderId) return null
        val safeCols = gridColumns.coerceAtLeast(1)
        val safeRows = gridRows.coerceAtLeast(1)
        val clampedRow = row.coerceIn(0, safeRows - 1)
        val clampedCol = col.coerceIn(0, safeCols - 1)

        val dockKey = LauncherLayout.dockFolderKey(folderId)
        var nextDockKeys = current.dockKeys
        var nextDockFolders = current.dockFolders
        val withoutFromFolder = if (current.dockFolders.containsKey(dockKey)) {
            val folder = current.dockFolders[dockKey]
            if (folder != null) {
                val rem = folder.appKeys.filterNot { it == appKey }
                val df = current.dockFolders.toMutableMap()
                val dk = current.dockKeys.toMutableList()
                when {
                    rem.isEmpty() -> {
                        df.remove(dockKey)
                        dk.remove(dockKey)
                    }
                    rem.size == 1 -> {
                        df.remove(dockKey)
                        val idx = dk.indexOf(dockKey)
                        if (idx >= 0) dk[idx] = rem.first()
                    }
                    else -> df[dockKey] = folder.copy(appKeys = rem)
                }
                nextDockKeys = dk
                nextDockFolders = df
            }
            current.items.toMutableList()
        } else {
            mutableListOf<HomeItem>().apply {
                for (item in current.items) {
                    if (item is HomeItem.FolderItem && item.id == folderId) {
                        val remaining = item.appKeys.filterNot { it == appKey }
                        if (remaining.size == 1) {
                            add(
                                HomeItem.AppShortcut(
                                    id = idGenerator(),
                                    page = item.page,
                                    row = item.row,
                                    col = item.col,
                                    componentKey = remaining.first()
                                )
                            )
                        } else if (remaining.isNotEmpty()) {
                            add(item.copy(appKeys = remaining))
                        }
                    } else {
                        add(item)
                    }
                }
            }
        }

        val temp = current.copy(items = withoutFromFolder, dockKeys = nextDockKeys, dockFolders = nextDockFolders)
        if (addToFolderId != null) {
            val updatedItems = withoutFromFolder.map { item ->
                if (item is HomeItem.FolderItem && item.id == addToFolderId) {
                    item.copy(appKeys = (item.appKeys + appKey).distinct())
                } else item
            }
            return temp.copy(items = updatedItems)
        }

        if (mergeTargetId != null) {
            val target = withoutFromFolder.firstOrNull { it.id == mergeTargetId } as? HomeItem.AppShortcut
            if (target != null) {
                val folder = HomeItem.FolderItem(
                    id = idGenerator(),
                    page = target.page,
                    row = target.row,
                    col = target.col,
                    title = "Папка",
                    appKeys = listOf(target.componentKey, appKey).distinct()
                )
                return temp.copy(items = withoutFromFolder.filterNot { it.id == target.id } + folder)
            }
        }

        val occupied = withoutFromFolder.any {
            it.page == page &&
                clampedRow in it.row until (it.row + it.spanY) &&
                clampedCol in it.col until (it.col + it.spanX)
        }
        val (targetRow, targetCol) = if (!occupied) {
            clampedRow to clampedCol
        } else {
            findFreeRectOnPage(temp, page, safeCols, safeRows, 1, 1) ?: return null
        }

        val newItem = HomeItem.AppShortcut(
            id = idGenerator(),
            page = page,
            row = targetRow,
            col = targetCol,
            componentKey = appKey
        )
        return temp.copy(
            pageCount = maxOf(temp.pageCount, page + 1),
            items = withoutFromFolder + newItem
        )
    }

    fun dropDockAppOnHome(
        current: LauncherLayout,
        dockIndex: Int,
        page: Int,
        row: Int,
        col: Int,
        mergeTargetId: String?,
        addToFolderId: String?,
        gridColumns: Int,
        gridRows: Int,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): LauncherLayout? {
        if (page < 0) return null
        val appKey = current.dockKeys.getOrNull(dockIndex) ?: return null
        val safeCols = gridColumns.coerceAtLeast(1)
        val safeRows = gridRows.coerceAtLeast(1)
        val clampedRow = row.coerceIn(0, safeRows - 1)
        val clampedCol = col.coerceIn(0, safeCols - 1)

        val nextDock = current.dockKeys.toMutableList().apply { removeAt(dockIndex) }
        val base = current.copy(dockKeys = nextDock)

        if (addToFolderId != null) {
            val updatedItems = base.items.map { item ->
                if (item is HomeItem.FolderItem && item.id == addToFolderId) {
                    item.copy(appKeys = (item.appKeys + appKey).distinct())
                } else item
            }
            return base.copy(items = updatedItems)
        }

        if (mergeTargetId != null) {
            val target = base.items.firstOrNull { it.id == mergeTargetId } as? HomeItem.AppShortcut
            if (target != null) {
                val folder = HomeItem.FolderItem(
                    id = idGenerator(),
                    page = target.page,
                    row = target.row,
                    col = target.col,
                    title = "Папка",
                    appKeys = listOf(target.componentKey, appKey).distinct()
                )
                return base.copy(items = base.items.filterNot { it.id == target.id } + folder)
            }
        }

        val occupied = base.items.any {
            it.page == page &&
                clampedRow in it.row until (it.row + it.spanY) &&
                clampedCol in it.col until (it.col + it.spanX)
        }
        val (targetRow, targetCol) = if (!occupied) {
            clampedRow to clampedCol
        } else {
            findFreeRectOnPage(base, page, safeCols, safeRows, 1, 1) ?: return null
        }
        val newItem = HomeItem.AppShortcut(
            id = idGenerator(),
            page = page,
            row = targetRow,
            col = targetCol,
            componentKey = appKey
        )
        return base.copy(
            pageCount = maxOf(base.pageCount, page + 1),
            items = base.items + newItem
        )
    }

    fun dropDockFolderOnHome(
        current: LauncherLayout,
        dockIndex: Int,
        page: Int,
        row: Int,
        col: Int,
        gridColumns: Int,
        gridRows: Int
    ): LauncherLayout? {
        if (page < 0) return null
        val key = current.dockKeys.getOrNull(dockIndex) ?: return null
        val folder = current.dockFolders[key] ?: return null
        val safeCols = gridColumns.coerceAtLeast(1)
        val safeRows = gridRows.coerceAtLeast(1)
        val clampedRow = row.coerceIn(0, safeRows - 1)
        val clampedCol = col.coerceIn(0, safeCols - 1)

        val nextDock = current.dockKeys.toMutableList().apply { removeAt(dockIndex) }
        val nextDockFolders = current.dockFolders.toMutableMap().apply { remove(key) }
        val base = current.copy(dockKeys = nextDock, dockFolders = nextDockFolders)

        val occupied = base.items.any {
            it.page == page &&
                clampedRow in it.row until (it.row + it.spanY) &&
                clampedCol in it.col until (it.col + it.spanX)
        }
        val (targetRow, targetCol) = if (!occupied) {
            clampedRow to clampedCol
        } else {
            findFreeRectOnPage(base, page, safeCols, safeRows, 1, 1) ?: return null
        }
        val placed = folder.copy(page = page, row = targetRow, col = targetCol)
        return base.copy(
            pageCount = maxOf(base.pageCount, page + 1),
            items = base.items + placed
        )
    }
}

fun isMoveBlockedByLayoutLock(source: DragSource, lockHomeLayout: Boolean): Boolean {
    if (!lockHomeLayout) return false
    return source is DragSource.Home ||
        source is DragSource.Dock ||
        source is DragSource.DockFolder ||
        source is DragSource.Folder
}

fun computeDragEdgeDirection(
    pointerX: Float?,
    screenWidthPx: Float,
    edgeThresholdPx: Float,
    currentPage: Int,
    smartOffset: Int,
    totalPages: Int
): Int {
    if (pointerX == null || screenWidthPx <= 0f) return 0
    return when {
        pointerX < edgeThresholdPx && currentPage > smartOffset -> -1
        pointerX > screenWidthPx - edgeThresholdPx && currentPage < totalPages - 1 -> 1
        else -> 0
    }
}

fun Rect.inflateForDragHit(slop: Float): Rect = Rect(
    left = left - slop * 0.4f,
    top = top - slop,
    right = right + slop * 0.4f,
    bottom = bottom + slop
)

fun computeDropTarget(
    session: DragSession?,
    gridBounds: Rect?,
    dockBounds: Rect?,
    topRemoveBounds: Rect?,
    topInfoBounds: Rect?,
    topUninstallBounds: Rect?,
    layout: LauncherLayout,
    dockCount: Int,
    settings: LauncherSettings,
    currentPage: Int,
    hitSlopPx: Float
): DropTarget? {
    if (session == null || !session.hasEnteredDrag) return null
    val hasApp = session.app != null
    val isSystemApp = session.app?.isSystemApp == true
    val draggedAppKey = session.app?.key
    val isFromDock = session.source is DragSource.Dock || session.source is DragSource.DockFolder
    val canDropInDock = hasApp || session.homeItem is HomeItem.FolderItem
    val draggedHomeId = (session.source as? DragSource.Home)?.item?.id
    val originFolderId = (session.source as? DragSource.Folder)?.folderId
    val isDraggingSingleApp = hasApp &&
        session.homeItem !is HomeItem.FolderItem &&
        session.homeItem !is HomeItem.BuiltInWidget &&
        session.homeItem !is HomeItem.SystemWidget

    return computeDropTargetForInputs(
        pointerRootOffset = session.pointerRootOffset,
        hasApp = hasApp,
        isSystemApp = isSystemApp,
        draggedAppKey = draggedAppKey,
        canDropInDock = canDropInDock,
        isFromDock = isFromDock,
        isDraggingSingleApp = isDraggingSingleApp,
        draggedHomeId = draggedHomeId,
        originFolderId = originFolderId,
        gridBounds = gridBounds,
        dockBounds = dockBounds,
        topRemoveBounds = topRemoveBounds,
        topInfoBounds = topInfoBounds,
        topUninstallBounds = topUninstallBounds,
        layout = layout,
        dockCount = dockCount,
        settings = settings,
        currentPage = currentPage,
        hitSlopPx = hitSlopPx
    )
}

fun computeDropTargetForInputs(
    pointerRootOffset: Offset,
    hasApp: Boolean,
    isSystemApp: Boolean,
    draggedAppKey: String?,
    canDropInDock: Boolean,
    isFromDock: Boolean,
    isDraggingSingleApp: Boolean,
    draggedHomeId: String?,
    originFolderId: String?,
    gridBounds: Rect?,
    dockBounds: Rect?,
    topRemoveBounds: Rect?,
    topInfoBounds: Rect?,
    topUninstallBounds: Rect?,
    layout: LauncherLayout,
    dockCount: Int,
    settings: LauncherSettings,
    currentPage: Int,
    hitSlopPx: Float
): DropTarget? {
    val p = pointerRootOffset

    if (hasApp && !isSystemApp &&
        topUninstallBounds?.inflateForDragHit(hitSlopPx)?.contains(p) == true
    ) {
        return DropTarget.TopUninstall
    }
    if (hasApp &&
        topInfoBounds?.inflateForDragHit(hitSlopPx)?.contains(p) == true
    ) {
        return DropTarget.TopAppInfo
    }
    if (topRemoveBounds?.inflateForDragHit(hitSlopPx)?.contains(p) == true) {
        return DropTarget.TopRemove
    }

    if (canDropInDock && dockBounds != null) {
        val dockHitRect = dockBounds.inflateForDragHit(hitSlopPx)
        if (dockHitRect.contains(p)) {
            val targetCount = if (isFromDock) {
                dockCount.coerceIn(1, 5)
            } else {
                (dockCount + 1).coerceIn(1, 5)
            }
            val fraction = ((p.x - dockBounds.left) / dockBounds.width.coerceAtLeast(1f)).coerceIn(0f, 0.9999f)
            val slot = (fraction * targetCount).toInt().coerceIn(0, targetCount - 1)
            return DropTarget.DockSlot(slot)
        }
    }

    if (currentPage >= 0 && gridBounds != null && gridBounds.width > 0f && gridBounds.height > 0f) {
        val gridHitRect = Rect(
            left = gridBounds.left - hitSlopPx,
            top = gridBounds.top - hitSlopPx * 0.5f,
            right = gridBounds.right + hitSlopPx,
            bottom = gridBounds.bottom + hitSlopPx * 0.5f
        )
        if (gridHitRect.contains(p)) {
            val cols = settings.gridColumns.coerceAtLeast(1)
            val rows = settings.gridRows.coerceAtLeast(1)
            val col = (((p.x - gridBounds.left) / gridBounds.width) * cols).toInt().coerceIn(0, cols - 1)
            val row = (((p.y - gridBounds.top) / gridBounds.height) * rows).toInt().coerceIn(0, rows - 1)

            if (isDraggingSingleApp) {
                val occupant = layout.items.firstOrNull {
                    it.id != draggedHomeId &&
                        it.page == currentPage &&
                        row in it.row until (it.row + it.spanY) &&
                        col in it.col until (it.col + it.spanX)
                }
                when (occupant) {
                    is HomeItem.FolderItem -> {
                        if (occupant.id != originFolderId) {
                            return DropTarget.AddToFolder(occupant.id, currentPage, row, col)
                        }
                    }
                    is HomeItem.AppShortcut -> {
                        if (occupant.componentKey != draggedAppKey) {
                            return DropTarget.MergeIntoFolder(occupant.id, currentPage, row, col)
                        }
                    }
                    else -> Unit
                }
            }
            return DropTarget.HomeCell(currentPage, row, col)
        }
    }

    return null
}

fun Rect.offsetBy(delta: Offset): Rect = translate(delta)
