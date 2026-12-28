package neyustira.housave.domain.model

/**
 * Normalized barcode/QR payload types recognized by Housave.
 * Only [LocationCode] resolves to an actionable screen in v1.0; [ItemCode]
 * and [ExternalBarcode] stay modeled so v1.1 can add strategies without
 * touching the scanner ViewModel.
 */
sealed interface QrPayload {
    data class LocationCode(val rawCode: String) : QrPayload
    data class ItemCode(val rawCode: String) : QrPayload
    data class ExternalBarcode(val rawValue: String) : QrPayload
}

sealed interface ScanResult {
    data class LocationFound(
        val locationId: String,
        val locationName: String,
        val fullPathName: String
    ) : ScanResult

    data class ItemFound(val itemId: String) : ScanResult

    data class UnrecognizedCode(val rawValue: String) : ScanResult
}

enum class ScanContext {
    OPEN_LOCATION,
    PICK_LOCATION
}
