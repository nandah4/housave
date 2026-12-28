package neyustira.housave.core.designsystem.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AllInbox
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Bathtub
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Desk
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DoorSliding
import androidx.compose.material.icons.outlined.Garage
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import neyustira.housave.core.designsystem.theme.HousaveColors
import neyustira.housave.domain.model.LocationType

data class LocationIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Shared icon, color swatch, and location-type mappings used across onboarding,
 * locations, categories, Home cards, and QR labels so persisted string keys resolve
 * consistently everywhere with a safe fallback.
 */
object LocationIconMapper {

    const val DEFAULT_ICON_KEY = "inventory_2"
    const val DEFAULT_COLOR_HEX = "#4E342E"

    // Cohesive muted warm/earth swatches aligned with the Deep Brown light theme.
    val COLOR_SWATCHES: List<String> = listOf(
        "#4E342E", // Deep Brown
        "#6D4C41", // Warm Cocoa
        "#8D5524", // Terracotta
        "#B45309", // Amber Ochre
        "#0F766E", // Deep Teal
        "#1E40AF", // Slate Blue
        "#334155", // Charcoal Slate
        "#991B1B"  // Brick Red
    )

    val PICKER_OPTIONS: List<LocationIconOption> = listOf(
        LocationIconOption("room", "Room", Icons.Outlined.MeetingRoom),
        LocationIconOption("bed", "Bed", Icons.Outlined.Bed),
        LocationIconOption("sofa", "Sofa", Icons.Outlined.Weekend),
        LocationIconOption("kitchen", "Kitchen", Icons.Outlined.Kitchen),
        LocationIconOption("bath", "Bath", Icons.Outlined.Bathtub),
        LocationIconOption("desk", "Desk", Icons.Outlined.Desk),
        LocationIconOption("cabinet", "Cabinet", Icons.Outlined.DoorSliding),
        LocationIconOption("shelf", "Shelf", Icons.Outlined.Storage),
        LocationIconOption("drawer", "Drawer", Icons.Outlined.TableRows),
        LocationIconOption("box", "Box", Icons.Outlined.AllInbox),
        LocationIconOption("storage", "Storage", Icons.Outlined.Inventory2),
        LocationIconOption("bag", "Bag", Icons.Outlined.Backpack),
        LocationIconOption("clothing", "Closet", Icons.Outlined.Checkroom),
        LocationIconOption("document", "Docs", Icons.Outlined.Description),
        LocationIconOption("electronics", "Tech", Icons.Outlined.Devices),
        LocationIconOption("medical", "First Aid", Icons.Outlined.MedicalServices),
        LocationIconOption("tool", "Tools", Icons.Outlined.Build),
        LocationIconOption("tag", "Spot", Icons.AutoMirrored.Outlined.Label)
    )

    fun resolveIcon(iconKey: String?): ImageVector {
        return when (iconKey?.trim()?.lowercase()) {
            "room", "meeting_room" -> Icons.Outlined.MeetingRoom
            "bed" -> Icons.Outlined.Bed
            "sofa", "weekend" -> Icons.Outlined.Weekend
            "chair" -> Icons.Outlined.Chair
            "kitchen" -> Icons.Outlined.Kitchen
            "bath", "bathtub" -> Icons.Outlined.Bathtub
            "bag", "backpack" -> Icons.Outlined.Backpack
            "briefcase", "work" -> Icons.Outlined.WorkOutline
            "desk" -> Icons.Outlined.Desk
            "cabinet", "closet" -> Icons.Outlined.DoorSliding
            "shelf", "shelves" -> Icons.Outlined.Storage
            "drawer" -> Icons.Outlined.TableRows
            "box" -> Icons.Outlined.AllInbox
            "storage", "inventory_2" -> Icons.Outlined.Inventory2
            "tag", "label" -> Icons.AutoMirrored.Outlined.Label
            "document", "description" -> Icons.Outlined.Description
            "electronics", "devices" -> Icons.Outlined.Devices
            "medical", "medical_services" -> Icons.Outlined.MedicalServices
            "tool", "build" -> Icons.Outlined.Build
            "clothing", "checkroom" -> Icons.Outlined.Checkroom
            "books" -> Icons.AutoMirrored.Outlined.MenuBook
            "laundry" -> Icons.Outlined.LocalLaundryService
            "garage" -> Icons.Outlined.Garage
            "car" -> Icons.Outlined.DirectionsCar
            "key" -> Icons.Outlined.Key
            "spot", "place" -> Icons.Outlined.Place
            else -> Icons.Outlined.Inventory2
        }
    }

    fun defaultIconKeyForType(type: LocationType): String = when (type) {
        LocationType.ROOM -> "room"
        LocationType.FURNITURE -> "cabinet"
        LocationType.CONTAINER -> "box"
        LocationType.SPOT -> "tag"
    }

    fun locationTypeIcon(type: LocationType): ImageVector = when (type) {
        LocationType.ROOM -> Icons.Outlined.MeetingRoom
        LocationType.FURNITURE -> Icons.Outlined.Chair
        LocationType.CONTAINER -> Icons.Outlined.AllInbox
        LocationType.SPOT -> Icons.Outlined.Place
    }

    fun parseColor(
        colorHex: String?,
        fallback: Color = HousaveColors.Primary
    ): Color {
        if (colorHex.isNullOrBlank()) return fallback
        return try {
            val parsed = android.graphics.Color.parseColor(colorHex.trim())
            Color(parsed)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
