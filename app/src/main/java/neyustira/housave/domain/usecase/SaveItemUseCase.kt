package neyustira.housave.domain.usecase

import kotlinx.coroutines.CancellationException
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.model.PhotoType
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher
import java.util.UUID

data class SaveItemPhotoInput(
    val id: String? = null,
    val filePath: String,
    val photoType: PhotoType = PhotoType.ITEM,
    val isPrimary: Boolean = false
)

data class SaveItemParams(
    val itemId: String? = null,
    val name: String,
    val locationId: String?,
    val categoryId: String? = null,
    val description: String? = null,
    val quantity: Int = 1,
    val minQuantity: Int? = null,
    val unit: String? = null,
    val isConsumable: Boolean = false,
    val purchaseDate: Long? = null,
    val expiryDate: Long? = null,
    val externalBarcode: String? = null,
    val photos: List<SaveItemPhotoInput> = emptyList()
)

/**
 * Creates or updates a household item together with its photos and location history
 * inside one database transaction. Removed WebP files and reminder scheduling run
 * strictly after commit so rollbacks never corrupt media or schedule phantom alerts.
 */
class SaveItemUseCase(
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository,
    private val historyRepository: HistoryRepository,
    private val mediaStorage: MediaStorage,
    private val expiryReminderScheduler: ExpiryReminderScheduler,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(params: SaveItemParams): AppResult<Item> {
        val cleanName = params.name.trim()
        if (cleanName.isBlank()) {
            return AppResult.Error(ItemError.BlankName)
        }

        val targetLocationId = params.locationId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return AppResult.Error(ItemError.LocationRequired)

        if (params.quantity < 0) {
            return AppResult.Error(ItemError.InvalidQuantity)
        }
        if (params.minQuantity != null && params.minQuantity < 0) {
            return AppResult.Error(ItemError.InvalidQuantity)
        }

        val isEdit = !params.itemId.isNullOrBlank()
        var removedPhotoPaths: List<String> = emptyList()
        var savedPhotoCount = 0

        val result = runCatchingCancellable {
            val savedItem = transactionRunner.runInTransaction {
                val now = clock()
                val targetLocation = locationRepository.getLocationById(targetLocationId)
                    ?: throw ItemError.LocationNotFound

                val normalizedDescription = params.description?.trim()?.takeIf { it.isNotEmpty() }
                val normalizedUnit = params.unit?.trim()?.takeIf { it.isNotEmpty() }
                val normalizedCategoryId = params.categoryId?.trim()?.takeIf { it.isNotEmpty() }
                val normalizedBarcode = params.externalBarcode?.trim()?.takeIf { it.isNotEmpty() }
                val normalizedMinQty = if (params.isConsumable) params.minQuantity else null

                if (!isEdit) {
                    val newId = idGenerator()
                    val photoModels = normalizePhotos(
                        itemId = newId,
                        inputs = params.photos,
                        nowEpochMs = now
                    )
                    savedPhotoCount = photoModels.size
                    val coverPhotoPath = photoModels.firstOrNull { it.isPrimary }?.filePath
                    val qrCode = generateItemQrCode(newId)

                    val newItem = Item(
                        id = newId,
                        locationId = targetLocation.id,
                        categoryId = normalizedCategoryId,
                        name = cleanName,
                        description = normalizedDescription,
                        coverPhotoPath = coverPhotoPath,
                        quantity = params.quantity,
                        minQuantity = normalizedMinQty,
                        unit = normalizedUnit,
                        isConsumable = params.isConsumable,
                        isPinned = false,
                        pinnedAt = null,
                        purchaseDate = params.purchaseDate,
                        expiryDate = params.expiryDate,
                        qrCode = qrCode,
                        externalBarcode = normalizedBarcode,
                        lastMovedAt = now,
                        createdAt = now,
                        updatedAt = now,
                        deletedAt = null
                    )

                    itemRepository.upsertItem(newItem)
                    itemRepository.replaceItemPhotos(newId, photoModels)
                    historyRepository.insertHistory(
                        LocationHistory(
                            id = idGenerator(),
                            itemId = newId,
                            fromLocationId = null,
                            toLocationId = targetLocation.id,
                            fromLocationSnapshot = null,
                            toLocationSnapshot = targetLocation.fullPathName,
                            moveNote = null,
                            movedAt = now
                        )
                    )
                    newItem
                } else {
                    val existingId = params.itemId.orEmpty()
                    val existing = itemRepository.getItemById(existingId)
                        ?: throw ItemError.ItemNotFound
                    val existingPhotos = itemRepository.getPhotosForItem(existingId)
                    val existingCreatedById = existingPhotos.associate { it.id to it.createdAt }

                    val photoModels = normalizePhotos(
                        itemId = existingId,
                        inputs = params.photos,
                        nowEpochMs = now,
                        existingCreatedAtById = existingCreatedById
                    )
                    savedPhotoCount = photoModels.size
                    val keptPaths = photoModels.map { it.filePath }.toSet()
                    val previousPaths = buildSet {
                        existingPhotos.forEach { add(it.filePath) }
                        existing.coverPhotoPath?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                    removedPhotoPaths = previousPaths.filterNot { it in keptPaths }

                    val coverPhotoPath = photoModels.firstOrNull { it.isPrimary }?.filePath
                    val locationChanged = existing.locationId != targetLocation.id
                    val updatedItem = existing.copy(
                        locationId = targetLocation.id,
                        categoryId = normalizedCategoryId,
                        name = cleanName,
                        description = normalizedDescription,
                        coverPhotoPath = coverPhotoPath,
                        quantity = params.quantity,
                        minQuantity = normalizedMinQty,
                        unit = normalizedUnit,
                        isConsumable = params.isConsumable,
                        purchaseDate = params.purchaseDate,
                        expiryDate = params.expiryDate,
                        qrCode = existing.qrCode ?: generateItemQrCode(existingId),
                        externalBarcode = normalizedBarcode ?: existing.externalBarcode,
                        lastMovedAt = if (locationChanged) now else existing.lastMovedAt,
                        updatedAt = now
                    )

                    itemRepository.upsertItem(updatedItem)
                    itemRepository.replaceItemPhotos(existingId, photoModels)

                    if (locationChanged) {
                        val previousLocation = locationRepository.getLocationById(existing.locationId)
                        historyRepository.insertHistory(
                            LocationHistory(
                                id = idGenerator(),
                                itemId = existingId,
                                fromLocationId = existing.locationId,
                                toLocationId = targetLocation.id,
                                fromLocationSnapshot = previousLocation?.fullPathName,
                                toLocationSnapshot = targetLocation.fullPathName,
                                moveNote = null,
                                movedAt = now
                            )
                        )
                    }
                    updatedItem
                }
            }

            if (removedPhotoPaths.isNotEmpty()) {
                try {
                    mediaStorage.deleteFiles(removedPhotoPaths)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    logger.w(
                        TAG,
                        "Failed to delete ${removedPhotoPaths.size} removed photos for item=${savedItem.id}",
                        throwable
                    )
                }
            }

            // Reminder scheduling happens after commit so failed writes never emit stale alerts.
            try {
                if (savedItem.expiryDate != null) {
                    expiryReminderScheduler.scheduleForItem(savedItem.id, savedItem.expiryDate)
                } else {
                    expiryReminderScheduler.cancelForItem(savedItem.id)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logger.w(TAG, "Failed updating expiry reminder for item=${savedItem.id}", throwable)
            }

            logger.i(
                TAG,
                "Saved item=${savedItem.id} mode=${if (isEdit) "edit" else "create"} " +
                    "location=${savedItem.locationId} photoCount=$savedPhotoCount " +
                    "hasExpiry=${savedItem.expiryDate != null}"
            )
            widgetRefresher?.refreshAll()
            savedItem
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed saving item mode=${if (isEdit) "edit" else "create"}", result.throwable)
        }
        return result
    }

    private fun normalizePhotos(
        itemId: String,
        inputs: List<SaveItemPhotoInput>,
        nowEpochMs: Long,
        existingCreatedAtById: Map<String, Long> = emptyMap()
    ): List<ItemPhoto> {
        val cleaned = inputs.filter { it.filePath.isNotBlank() }
        if (cleaned.isEmpty()) return emptyList()

        // Always keep exactly one primary photo so the cover thumbnail stays deterministic.
        val firstPrimaryIndex = cleaned.indexOfFirst { it.isPrimary }.takeIf { it >= 0 } ?: 0
        return cleaned.mapIndexed { index, input ->
            val resolvedId = input.id?.takeIf { it.isNotBlank() } ?: idGenerator()
            ItemPhoto(
                id = resolvedId,
                itemId = itemId,
                filePath = input.filePath,
                photoType = input.photoType,
                isPrimary = index == firstPrimaryIndex,
                createdAt = existingCreatedAtById[resolvedId] ?: (nowEpochMs + index)
            )
        }
    }

    private fun generateItemQrCode(itemId: String): String {
        val shortId = itemId.replace("-", "").take(8).uppercase()
        return "$ITEM_QR_PREFIX$shortId"
    }

    private companion object {
        const val ITEM_QR_PREFIX = "HS-ITM-"
        const val TAG = "[SaveItem]"
    }
}
