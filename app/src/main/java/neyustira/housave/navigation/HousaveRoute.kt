package neyustira.housave.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes for Housave. Additional feature routes (location detail,
 * add/edit item, item detail, QR scanner, restock) land on Days 3 through 7.
 */
@Serializable
data object SplashRoute

@Serializable
data object OnboardingRoute

@Serializable
data object PersonalizeRoomRoute

@Serializable
data class HomeRoute(val focusSearch: Boolean = false)

@Serializable
data object ProfileRoute

@Serializable
data object CategoryManagerRoute

@Serializable
data class RestockAndExpiryRoute(val initialTab: Int = 0)

@Serializable
data class LocationDetailRoute(val locationId: String)

@Serializable
data class AddEditItemRoute(
    val itemId: String? = null,
    val prefilledLocationId: String? = null,
    val prefilledBarcode: String? = null
)

/**
 * Context controlling what happens once a Housave location QR code is scanned.
 */
enum class ScanMode {
    OPEN_LOCATION,
    PICK_LOCATION
}

@Serializable
data class ItemDetailRoute(val itemId: String)

@Serializable
data class QrScannerRoute(val mode: String = ScanMode.OPEN_LOCATION.name)
