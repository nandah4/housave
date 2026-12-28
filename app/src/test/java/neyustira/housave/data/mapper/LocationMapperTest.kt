package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.LocationEntity
import neyustira.housave.domain.model.LocationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationMapperTest {

    @Test
    fun `round-trip mapping preserves hierarchy, qr code, and reserved v2 canvas fields`() {
        val entity = LocationEntity(
            id = "loc-123",
            parentId = "loc-root",
            name = "Blue Box",
            locationType = "CONTAINER",
            depth = 2,
            pathIds = "/loc-root/loc-desk/loc-123",
            fullPathName = "Bedroom > Desk > Blue Box",
            iconName = "inventory_2",
            colorHex = "#4E342E",
            photoPath = "media/locations/loc-123.webp",
            qrCode = "HS-LOC-12345678",
            notes = "Top shelf cables",
            canvasX = 12.5,
            canvasY = 24.0,
            canvasW = 100.0,
            canvasH = 60.5,
            createdAt = 100L,
            updatedAt = 200L,
            deletedAt = null
        )

        val domain = entity.toDomain()
        assertEquals(LocationType.CONTAINER, domain.locationType)
        assertEquals("media/locations/loc-123.webp", domain.photoPath)
        assertEquals(12.5, domain.canvasX)
        assertEquals(24.0, domain.canvasY)
        assertEquals(100.0, domain.canvasW)
        assertEquals(60.5, domain.canvasH)
        assertNull(domain.deletedAt)

        val mappedBack = domain.toEntity()
        assertEquals(entity, mappedBack)
    }

    @Test
    fun `unknown location type string safely falls back to SPOT`() {
        val entity = LocationEntity(
            id = "loc-unknown",
            name = "Legacy Spot",
            locationType = "UNKNOWN_FUTURE_TYPE",
            pathIds = "/loc-unknown",
            fullPathName = "Legacy Spot",
            createdAt = 1L,
            updatedAt = 1L
        )

        assertEquals(LocationType.SPOT, entity.toDomain().locationType)
    }
}
