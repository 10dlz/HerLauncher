package com.herlauncher.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.herlauncher.app.model.DropTarget
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.HomeLayoutReducer
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.computeDragEdgeDirection
import com.herlauncher.app.model.computeDropTargetForInputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDragAndLayoutTest {

    @Test
    fun `computeDropTarget resolves cell across pages merge targets and guards SmartFeed page`() {
        val itemA = HomeItem.AppShortcut("item-1", page = 0, row = 4, col = 0, componentKey = "com.example.one/Main#0")
        val itemB = HomeItem.AppShortcut("item-2", page = 1, row = 1, col = 2, componentKey = "com.example.two/Main#0")
        val layout = LauncherLayout(pageCount = 2, items = listOf(itemA, itemB))
        val gridBounds = Rect(0f, 100f, 400f, 600f)
        val settings = LauncherSettings(gridColumns = 4, gridRows = 5)

        val dropEmptyCellPage1 = computeDropTargetForInputs(
            pointerRootOffset = Offset(50f, 250f), // col = 0, row = 1
            hasApp = true,
            isSystemApp = false,
            draggedAppKey = itemA.componentKey,
            canDropInDock = true,
            isFromDock = false,
            isDraggingSingleApp = true,
            draggedHomeId = itemA.id,
            originFolderId = null,
            gridBounds = gridBounds,
            dockBounds = null,
            topRemoveBounds = null,
            topInfoBounds = null,
            topUninstallBounds = null,
            layout = layout,
            dockCount = 0,
            settings = settings,
            currentPage = 1,
            hitSlopPx = 16f
        )
        assertEquals(DropTarget.HomeCell(page = 1, row = 1, col = 0), dropEmptyCellPage1)

        val dropMergePage1 = computeDropTargetForInputs(
            pointerRootOffset = Offset(250f, 250f), // col = 2, row = 1 -> hits itemB
            hasApp = true,
            isSystemApp = false,
            draggedAppKey = itemA.componentKey,
            canDropInDock = true,
            isFromDock = false,
            isDraggingSingleApp = true,
            draggedHomeId = itemA.id,
            originFolderId = null,
            gridBounds = gridBounds,
            dockBounds = null,
            topRemoveBounds = null,
            topInfoBounds = null,
            topUninstallBounds = null,
            layout = layout,
            dockCount = 0,
            settings = settings,
            currentPage = 1,
            hitSlopPx = 16f
        )
        assertEquals(DropTarget.MergeIntoFolder("item-2", page = 1, row = 1, col = 2), dropMergePage1)

        val dropOnSmartFeed = computeDropTargetForInputs(
            pointerRootOffset = Offset(250f, 250f),
            hasApp = true,
            isSystemApp = false,
            draggedAppKey = itemA.componentKey,
            canDropInDock = true,
            isFromDock = false,
            isDraggingSingleApp = true,
            draggedHomeId = itemA.id,
            originFolderId = null,
            gridBounds = gridBounds,
            dockBounds = null,
            topRemoveBounds = null,
            topInfoBounds = null,
            topUninstallBounds = null,
            layout = layout,
            dockCount = 0,
            settings = settings,
            currentPage = -1,
            hitSlopPx = 16f
        )
        assertNull(dropOnSmartFeed)
    }

    @Test
    fun `moveHomeItem relocates to empty cell on same page and expands pageCount on new page`() {
        val initial = LauncherLayout(
            pageCount = 2,
            items = listOf(
                HomeItem.AppShortcut("a", page = 0, row = 4, col = 0, componentKey = "pkg.a/Main#0"),
                HomeItem.AppShortcut("b", page = 0, row = 4, col = 1, componentKey = "pkg.b/Main#0")
            )
        )

        val movedSamePage = HomeLayoutReducer.moveHomeItem(
            current = initial,
            itemId = "a",
            newPage = 0,
            newRow = 1,
            newCol = 3,
            gridColumns = 4,
            gridRows = 5
        )
        assertNotNull(movedSamePage)
        val itemSame = movedSamePage!!.items.first { it.id == "a" }
        assertEquals(0, itemSame.page)
        assertEquals(1, itemSame.row)
        assertEquals(3, itemSame.col)
        assertEquals(2, movedSamePage.pageCount)

        val movedNewPage = HomeLayoutReducer.moveHomeItem(
            current = movedSamePage,
            itemId = "a",
            newPage = 2,
            newRow = 2,
            newCol = 1,
            gridColumns = 4,
            gridRows = 5
        )
        assertNotNull(movedNewPage)
        assertEquals(3, movedNewPage!!.pageCount)
        val itemPage2 = movedNewPage.items.first { it.id == "a" }
        assertEquals(2, itemPage2.page)
        assertEquals(2, itemPage2.row)
        assertEquals(1, itemPage2.col)
    }

    @Test
    fun `moveHomeItem merges apps into folder and swaps two folders cleanly`() {
        val initial = LauncherLayout(
            pageCount = 2,
            items = listOf(
                HomeItem.AppShortcut("a", page = 0, row = 0, col = 0, componentKey = "pkg.a/Main#0"),
                HomeItem.AppShortcut("b", page = 0, row = 0, col = 1, componentKey = "pkg.b/Main#0"),
                HomeItem.FolderItem("f1", page = 1, row = 2, col = 2, title = "Games", appKeys = listOf("pkg.c/Main#0", "pkg.d/Main#0"))
            )
        )

        val merged = HomeLayoutReducer.moveHomeItem(
            current = initial,
            itemId = "a",
            newPage = 0,
            newRow = 0,
            newCol = 1,
            gridColumns = 4,
            gridRows = 5,
            idGenerator = { "folder-new" }
        )!!
        val createdFolder = merged.items.filterIsInstance<HomeItem.FolderItem>().first { it.id == "folder-new" }
        assertEquals(listOf("pkg.b/Main#0", "pkg.a/Main#0"), createdFolder.appKeys)
        assertEquals(0, createdFolder.page)
        assertEquals(0, createdFolder.row)
        assertEquals(1, createdFolder.col)

        val swapped = HomeLayoutReducer.moveHomeItem(
            current = merged,
            itemId = "folder-new",
            newPage = 1,
            newRow = 2,
            newCol = 2,
            gridColumns = 4,
            gridRows = 5
        )!!
        val movedNew = swapped.items.first { it.id == "folder-new" }
        val movedOld = swapped.items.first { it.id == "f1" }
        assertTrue(movedNew.page == 1 && movedNew.row == 2 && movedNew.col == 2)
        assertTrue(movedOld.page == 0 && movedOld.row == 0 && movedOld.col == 1)
    }

    @Test
    fun `computeDragEdgeDirection handles right left and SmartFeed boundary`() {
        assertEquals(
            1,
            computeDragEdgeDirection(
                pointerX = 1040f,
                screenWidthPx = 1080f,
                edgeThresholdPx = 120f,
                currentPage = 1,
                smartOffset = 1,
                totalPages = 4
            )
        )
        assertEquals(
            0,
            computeDragEdgeDirection(
                pointerX = 20f,
                screenWidthPx = 1080f,
                edgeThresholdPx = 120f,
                currentPage = 1,
                smartOffset = 1,
                totalPages = 4
            )
        )
        assertEquals(
            -1,
            computeDragEdgeDirection(
                pointerX = 20f,
                screenWidthPx = 1080f,
                edgeThresholdPx = 120f,
                currentPage = 2,
                smartOffset = 1,
                totalPages = 4
            )
        )
        assertEquals(
            0,
            computeDragEdgeDirection(
                pointerX = 540f,
                screenWidthPx = 1080f,
                edgeThresholdPx = 120f,
                currentPage = 2,
                smartOffset = 1,
                totalPages = 4
            )
        )
    }
}
