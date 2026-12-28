package neyustira.housave.domain.usecase

import neyustira.housave.domain.model.QrPayload
import java.util.Locale

/**
 * Parses raw scanner strings into typed [QrPayload] variants.
 * Housave prefixes are normalized to uppercase so labels reprinted or typed
 * in lowercase still match the database index.
 */
class QrPayloadParser {

    fun parse(rawInput: String): QrPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val upper = trimmed.uppercase(Locale.ROOT)
        return when {
            upper.startsWith(LOCATION_PREFIX) && upper.length > LOCATION_PREFIX.length -> {
                QrPayload.LocationCode(rawCode = upper)
            }
            upper.startsWith(ITEM_PREFIX) && upper.length > ITEM_PREFIX.length -> {
                QrPayload.ItemCode(rawCode = upper)
            }
            else -> QrPayload.ExternalBarcode(rawValue = trimmed)
        }
    }

    companion object {
        const val LOCATION_PREFIX = "HS-LOC-"
        const val ITEM_PREFIX = "HS-ITM-"
    }
}
