package neyustira.housave.domain.model

data class RoomPreset(
    val key: String,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val defaultSelected: Boolean = false
)

/**
 * Built-in room presets shown during onboarding so first-time setup finishes quickly
 * without requiring manual room typing.
 */
object DefaultRoomPresets {
    val ALL: List<RoomPreset> = listOf(
        RoomPreset(
            key = "bedroom",
            name = "Bedroom",
            iconName = "bed",
            colorHex = "#4E342E",
            defaultSelected = true
        ),
        RoomPreset(
            key = "living_room",
            name = "Living Room",
            iconName = "weekend",
            colorHex = "#5D4037",
            defaultSelected = true
        ),
        RoomPreset(
            key = "kitchen",
            name = "Kitchen",
            iconName = "kitchen",
            colorHex = "#B45309",
            defaultSelected = true
        ),
        RoomPreset(
            key = "bathroom",
            name = "Bathroom",
            iconName = "bathtub",
            colorHex = "#0F766E",
            defaultSelected = true
        ),
        RoomPreset(
            key = "daily_bag",
            name = "Daily Bag",
            iconName = "backpack",
            colorHex = "#1E40AF",
            defaultSelected = true
        ),
        RoomPreset(
            key = "home_office",
            name = "Home Office",
            iconName = "desk",
            colorHex = "#334155",
            defaultSelected = false
        ),
        RoomPreset(
            key = "storage",
            name = "Storage",
            iconName = "inventory_2",
            colorHex = "#6D4C41",
            defaultSelected = false
        )
    )
}
