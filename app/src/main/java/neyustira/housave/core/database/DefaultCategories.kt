package neyustira.housave.core.database

import neyustira.housave.core.database.entity.CategoryEntity

/**
 * Built-in English categories seeded on fresh database creation.
 * Stable UUIDs prevent duplicates when restoring or re-running seed logic.
 */
object DefaultCategories {
    val SEED: List<CategoryEntity> = listOf(
        CategoryEntity(
            id = "00000000-0000-4000-8000-000000000001",
            name = "Documents",
            iconName = "description",
            colorHex = "#4E342E",
            isDefault = true,
            sortOrder = 0,
            createdAt = 0L,
            updatedAt = 0L
        ),
        CategoryEntity(
            id = "00000000-0000-4000-8000-000000000002",
            name = "Electronics",
            iconName = "devices",
            colorHex = "#1E40AF",
            isDefault = true,
            sortOrder = 1,
            createdAt = 0L,
            updatedAt = 0L
        ),
        CategoryEntity(
            id = "00000000-0000-4000-8000-000000000003",
            name = "Medicine & First Aid",
            iconName = "medical_services",
            colorHex = "#B91C1C",
            isDefault = true,
            sortOrder = 2,
            createdAt = 0L,
            updatedAt = 0L
        ),
        CategoryEntity(
            id = "00000000-0000-4000-8000-000000000004",
            name = "Kitchen",
            iconName = "kitchen",
            colorHex = "#B45309",
            isDefault = true,
            sortOrder = 3,
            createdAt = 0L,
            updatedAt = 0L
        ),
        CategoryEntity(
            id = "00000000-0000-4000-8000-000000000005",
            name = "Tools",
            iconName = "build",
            colorHex = "#334155",
            isDefault = true,
            sortOrder = 4,
            createdAt = 0L,
            updatedAt = 0L
        ),
        CategoryEntity(
            id = "00000000-0000-4000-8000-000000000006",
            name = "Clothing",
            iconName = "checkroom",
            colorHex = "#0F766E",
            isDefault = true,
            sortOrder = 5,
            createdAt = 0L,
            updatedAt = 0L
        )
    )
}
