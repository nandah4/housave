package neyustira.housave.domain.usecase

import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationTreeHelperTest {

    private fun sampleLocation(
        id: String,
        name: String,
        parentId: String? = null,
        depth: Int = 0,
        pathIds: String = "/$id",
        fullPathName: String = name,
        type: LocationType = LocationType.ROOM
    ) = Location(
        id = id,
        parentId = parentId,
        name = name,
        locationType = type,
        depth = depth,
        pathIds = pathIds,
        fullPathName = fullPathName,
        createdAt = 100L,
        updatedAt = 100L
    )

    @Test
    fun `buildPathIds computes root and nested materialized paths`() {
        val room = sampleLocation(id = "loc_1", name = "Bedroom")
        assertEquals("/loc_1", LocationTreeHelper.buildPathIds(null, "loc_1"))
        assertEquals("/loc_1/loc_2", LocationTreeHelper.buildPathIds(room, "loc_2"))
    }

    @Test
    fun `buildFullPathName computes root and nested breadcrumbs`() {
        val room = sampleLocation(id = "loc_1", name = "Bedroom")
        val desk = sampleLocation(
            id = "loc_2",
            name = "Desk",
            parentId = "loc_1",
            depth = 1,
            pathIds = "/loc_1/loc_2",
            fullPathName = "Bedroom > Desk",
            type = LocationType.FURNITURE
        )

        assertEquals("Bedroom", LocationTreeHelper.buildFullPathName(null, "Bedroom"))
        assertEquals("Bedroom > Desk > Top Drawer", LocationTreeHelper.buildFullPathName(desk, "Top Drawer"))
    }

    @Test
    fun `computeDepth increments parent depth or returns zero for root`() {
        val root = sampleLocation(id = "r", name = "Room", depth = 0)
        val child = sampleLocation(id = "c", name = "Cabinet", parentId = "r", depth = 1, pathIds = "/r/c")
        assertEquals(0, LocationTreeHelper.computeDepth(null))
        assertEquals(1, LocationTreeHelper.computeDepth(root))
        assertEquals(2, LocationTreeHelper.computeDepth(child))
    }

    @Test
    fun `isCircularMove blocks self, direct child, and deep descendant but allows sibling and root`() {
        val bedroom = sampleLocation(id = "loc_1", name = "Bedroom", pathIds = "/loc_1")
        val desk = sampleLocation(
            id = "loc_2",
            name = "Desk",
            parentId = "loc_1",
            depth = 1,
            pathIds = "/loc_1/loc_2",
            fullPathName = "Bedroom > Desk"
        )
        val drawer = sampleLocation(
            id = "loc_3",
            name = "Drawer",
            parentId = "loc_2",
            depth = 2,
            pathIds = "/loc_1/loc_2/loc_3",
            fullPathName = "Bedroom > Desk > Drawer"
        )
        // Sibling with overlapping numeric prefix checks the trailing-slash boundary.
        val room10 = sampleLocation(id = "loc_10", name = "Guest Room", pathIds = "/loc_10")

        assertTrue(LocationTreeHelper.isCircularMove(bedroom, bedroom))
        assertTrue(LocationTreeHelper.isCircularMove(bedroom, desk))
        assertTrue(LocationTreeHelper.isCircularMove(bedroom, drawer))
        assertFalse(LocationTreeHelper.isCircularMove(bedroom, room10))
        assertFalse(LocationTreeHelper.isCircularMove(bedroom, null))
        assertFalse(LocationTreeHelper.isCircularMove(drawer, room10))
    }

    @Test
    fun `isInsideSubtree respects trailing slash boundary`() {
        assertTrue(LocationTreeHelper.isInsideSubtree("/loc_1", "/loc_1"))
        assertTrue(LocationTreeHelper.isInsideSubtree("/loc_1/loc_2", "/loc_1"))
        assertFalse(LocationTreeHelper.isInsideSubtree("/loc_10", "/loc_1"))
        assertFalse(LocationTreeHelper.isInsideSubtree("/loc_10/loc_20", "/loc_1"))
    }

    @Test
    fun `generateQrCode formats uppercase HS-LOC prefix`() {
        assertEquals(
            "HS-LOC-1234ABCD",
            LocationTreeHelper.generateQrCode("1234abcd-5678-4000-8000-000000000001")
        )
    }

    @Test
    fun `parseBreadcrumbSegments returns id and name pairs and falls back safely`() {
        val drawer = sampleLocation(
            id = "loc_3",
            name = "Drawer",
            parentId = "loc_2",
            depth = 2,
            pathIds = "/loc_1/loc_2/loc_3",
            fullPathName = "Bedroom > Desk > Drawer"
        )
        assertEquals(
            listOf("loc_1" to "Bedroom", "loc_2" to "Desk", "loc_3" to "Drawer"),
            LocationTreeHelper.parseBreadcrumbSegments(drawer)
        )

        val mismatched = sampleLocation(
            id = "loc_9",
            name = "Closet",
            pathIds = "/loc_1/loc_9",
            fullPathName = "Closet"
        )
        assertEquals(
            listOf("loc_9" to "Closet"),
            LocationTreeHelper.parseBreadcrumbSegments(mismatched)
        )
    }

    @Test
    fun `computeSubtreeUpdates atomically recomputes rename and reparent for all descendants`() {
        val office = sampleLocation(id = "office", name = "Home Office", pathIds = "/office")
        val cabinet = sampleLocation(
            id = "cab",
            name = "Cabinet",
            parentId = null,
            depth = 0,
            pathIds = "/cab",
            fullPathName = "Cabinet",
            type = LocationType.FURNITURE
        )
        val shelf = sampleLocation(
            id = "shelf",
            name = "Top Shelf",
            parentId = "cab",
            depth = 1,
            pathIds = "/cab/shelf",
            fullPathName = "Cabinet > Top Shelf",
            type = LocationType.CONTAINER
        )
        val box = sampleLocation(
            id = "box",
            name = "Cable Box",
            parentId = "shelf",
            depth = 2,
            pathIds = "/cab/shelf/box",
            fullPathName = "Cabinet > Top Shelf > Cable Box",
            type = LocationType.SPOT
        )

        val updates = LocationTreeHelper.computeSubtreeUpdates(
            source = cabinet,
            updatedName = "Wooden Cabinet",
            newParent = office,
            descendants = listOf(box, shelf), // intentionally unsorted
            nowEpochMs = 999L
        )

        val byId = updates.associateBy { it.id }
        assertEquals(3, updates.size)

        val updatedCab = byId.getValue("cab")
        assertEquals("office", updatedCab.parentId)
        assertEquals(1, updatedCab.depth)
        assertEquals("/office/cab", updatedCab.pathIds)
        assertEquals("Home Office > Wooden Cabinet", updatedCab.fullPathName)
        assertEquals(999L, updatedCab.updatedAt)

        val updatedShelf = byId.getValue("shelf")
        assertEquals("cab", updatedShelf.parentId)
        assertEquals(2, updatedShelf.depth)
        assertEquals("/office/cab/shelf", updatedShelf.pathIds)
        assertEquals("Home Office > Wooden Cabinet > Top Shelf", updatedShelf.fullPathName)
        assertEquals(999L, updatedShelf.updatedAt)

        val updatedBox = byId.getValue("box")
        assertEquals("shelf", updatedBox.parentId)
        assertEquals(3, updatedBox.depth)
        assertEquals("/office/cab/shelf/box", updatedBox.pathIds)
        assertEquals("Home Office > Wooden Cabinet > Top Shelf > Cable Box", updatedBox.fullPathName)
        assertEquals(999L, updatedBox.updatedAt)
    }

    @Test
    fun `computeSubtreeUpdates falls back cleanly for orphaned descendant with missing parentId`() {
        val office = sampleLocation(id = "office", name = "Home Office", pathIds = "/office")
        val cabinet = sampleLocation(
            id = "cab",
            name = "Cabinet",
            parentId = null,
            depth = 0,
            pathIds = "/cab",
            fullPathName = "Cabinet"
        )
        val orphan = sampleLocation(
            id = "orphan",
            name = "Inner Pouch",
            parentId = "missing_parent",
            depth = 2,
            pathIds = "/cab/missing_parent/orphan",
            fullPathName = "Cabinet > Old Shelf > Inner Pouch"
        )

        val updates = LocationTreeHelper.computeSubtreeUpdates(
            source = cabinet,
            updatedName = "Storage Cabinet",
            newParent = office,
            descendants = listOf(orphan),
            nowEpochMs = 500L
        )

        val updatedOrphan = updates.first { it.id == "orphan" }
        assertEquals(3, updatedOrphan.depth)
        assertEquals("/office/cab/missing_parent/orphan", updatedOrphan.pathIds)
        assertEquals("Home Office > Storage Cabinet > Old Shelf > Inner Pouch", updatedOrphan.fullPathName)
        assertEquals(500L, updatedOrphan.updatedAt)
    }
}
