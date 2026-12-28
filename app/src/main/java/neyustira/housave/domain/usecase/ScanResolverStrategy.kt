package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.QrPayload
import neyustira.housave.domain.model.ScanContext
import neyustira.housave.domain.model.ScanResult
import neyustira.housave.domain.repository.LocationRepository

/**
 * Strategy contract for resolving parsed QR/barcode payloads.
 * Keeping resolution behind strategies allows v1.1 to plug in item QR and
 * retail barcode handlers without modifying scanner UI or ViewModel logic.
 */
interface ScanResolverStrategy {
    fun supports(payload: QrPayload): Boolean
    suspend fun resolve(payload: QrPayload, context: ScanContext): ScanResult?
}

/**
 * Resolves `HS-LOC-*` container and room QR codes against local storage.
 */
class LocationQrScanResolver(
    private val locationRepository: LocationRepository,
    private val logger: AppLogger
) : ScanResolverStrategy {

    override fun supports(payload: QrPayload): Boolean = payload is QrPayload.LocationCode

    override suspend fun resolve(payload: QrPayload, context: ScanContext): ScanResult? {
        if (payload !is QrPayload.LocationCode) return null
        val location = locationRepository.getLocationByQrCode(payload.rawCode)
        if (location == null) {
            logger.w(TAG, "Scanned location code not found in database")
            return null
        }
        logger.i(TAG, "Resolved location id=${location.id} context=${context.name}")
        return ScanResult.LocationFound(
            locationId = location.id,
            locationName = location.name,
            fullPathName = location.fullPathName
        )
    }

    private companion object {
        const val TAG = "[QrScanner]"
    }
}

/**
 * Parses a raw scan string and dispatches it to the first matching [ScanResolverStrategy].
 */
class ResolveScanUseCase(
    private val parser: QrPayloadParser,
    private val strategies: List<ScanResolverStrategy>,
    private val logger: AppLogger
) {
    suspend operator fun invoke(rawValue: String, context: ScanContext): AppResult<ScanResult> {
        val payload = parser.parse(rawValue)
            ?: return AppResult.Success(ScanResult.UnrecognizedCode(rawValue.trim()))

        return runCatchingCancellable {
            val strategy = strategies.firstOrNull { it.supports(payload) }
            if (strategy == null) {
                logger.d(TAG, "No resolver strategy registered for payload type=${payload::class.simpleName}")
                return@runCatchingCancellable ScanResult.UnrecognizedCode(rawValue.trim())
            }

            strategy.resolve(payload, context)
                ?: ScanResult.UnrecognizedCode(rawValue.trim())
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed resolving scanned payload", result.throwable)
            }
        }
    }

    private companion object {
        const val TAG = "[QrScanner]"
    }
}
