package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.ItemEntity
import neyustira.housave.core.database.entity.ItemPhotoEntity
import neyustira.housave.core.database.model.ItemWithDetailsTuple
import neyustira.housave.domain.model.PhotoType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemMapperTest {

    @Test
    fun `round-trip item mapping preserves relative media path and reserved barcode fields`() {
        val entity = ItemEntity(
            id = "item-1",
            locationId = "loc-1",
            categoryId = "cat-1",
            name = "AA Batteries",
            description = "Rechargeable pack",
            coverPhotoPath = "media/items/item-1.webp",
            quantity = 2,
            minQuantity = 4,
            unit = "pack",
            isConsumable = true,
            isPinned = true,
            pinnedAt = 500L,
            purchaseDate = 300L,
            expiryDate = 900L,
            qrCode = "HS-ITM-11223344",
            externalBarcode = "8991234567890",
            lastMovedAt = 450L,
            createdAt = 100L,
            updatedAt = 600L,
            deletedAt = null
        )

        val domain = entity.toDomain()
        assertEquals("media/items/item-1.webp", domain.coverPhotoPath)
        assertEquals("8991234567890", domain.externalBarcode)
        assertEquals("HS-ITM-11223344", domain.qrCode)
        assertTrue(domain.isConsumable)
        assertTrue(domain.isPinned)
        assertEquals(entity, domain.toEntity())
    }

    @Test
    fun `photo mapper safely handles unknown photo type and preserves relative path`() {
        val photoEntity = ItemPhotoEntity(
            id = "photo-1",
            itemId = "item-1",
            filePath = "media/items/context-1.webp",
            photoType = "CONTEXT",
            isPrimary = false,
            createdAt = 100L
        )
        assertEquals(PhotoType.CONTEXT, photoEntity.toDomain().photoType)
        assertEquals("media/items/context-1.webp", photoEntity.toDomain().filePath)

        val unknownPhoto = photoEntity.copy(photoType = "FUTURE_TYPE")
        assertEquals(PhotoType.ITEM, unknownPhoto.toDomain().photoType)
    }

    @Test
    fun `item with details tuple maps location and category metadata cleanly`() {
        val tuple = ItemWithDetailsTuple(
            item = ItemEntity(
                id = "item-2",
                locationId = "loc-2",
                name = "Passport",
                createdAt = 1L,
                updatedAt = 2L
            ),
            locationName = "Safe Drawer",
            locationFullPath = "Bedroom > Wardrobe > Safe Drawer",
            locationPathIds = "/r/w/loc-2",
            locationColorHex = "#4E342E",
            locationIconName = "lock",
            categoryName = "Documents",
            categoryIconName = "description",
            categoryColorHex = "#4E342E"
        )

        val mapped = tuple.toDomain()
        assertEquals("Safe Drawer", mapped.locationName)
        assertEquals("Bedroom > Wardrobe > Safe Drawer", mapped.locationFullPath)
        assertEquals("/r/w/loc-2", mapped.locationPathIds)
        assertEquals("Documents", mapped.categoryName)
    }
}
