package neyustira.housave.domain.usecase

import kotlinx.coroutines.flow.first
import neyustira.housave.domain.model.ItemFilter
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository

data class SearchAndFilterResult(
    val items: List<ItemWithDetails>,
    val locations: List<Location>
)

/**
 * Combines SQLite FTS4 item search, location path search, and client-side
 * category/stock/expiry filtering plus sorting into one reusable pure-Kotlin interactor.
 */
class SearchItemsAndLocationsUseCase(
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository
) {
    suspend operator fun invoke(
        query: String,
        filter: ItemFilter,
        todayUtcMidnightEpochMs: Long,
        baseItems: List<ItemWithDetails>? = null
    ): SearchAndFilterResult {
        val trimmedQuery = query.trim()

        val candidateItems = if (trimmedQuery.isNotEmpty()) {
            itemRepository.searchItems(trimmedQuery)
        } else {
            baseItems ?: itemRepository.observeAllItemsWithDetails().first()
        }

        val filteredItems = candidateItems.filter { candidate ->
            ItemStatusEvaluator.matchesFilter(
                itemWithDetails = candidate,
                filter = filter,
                todayUtcMidnightEpochMs = todayUtcMidnightEpochMs
            )
        }
        val sortedItems = ItemStatusEvaluator.sortItems(filteredItems, filter.sort)

        // Skip location results when item-specific filters are active so users only see
        // records that actually satisfy the selected category, stock, or expiry constraints.
        val matchingLocations = if (trimmedQuery.isNotEmpty() && !filter.hasItemOnlyFilters) {
            locationRepository.searchLocations(trimmedQuery)
        } else {
            emptyList()
        }

        return SearchAndFilterResult(
            items = sortedItems,
            locations = matchingLocations
        )
    }
}
