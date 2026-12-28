package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import neyustira.housave.domain.model.ExpiryStatus
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemFilter
import neyustira.housave.domain.model.ItemSort
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.StockStatus
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SearchItemsAndLocationsUseCaseTest {

    private val itemRepository: ItemRepository = mockk()
    private val locationRepository: LocationRepository = mockk()
    private val useCase = SearchItemsAndLocationsUseCase(itemRepository, locationRepository)

    private val todayUtc = LocalDate.of(2026, 4, 10)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    private fun dayOffset(days: Long): Long =
        LocalDate.of(2026, 4, 10)
            .plusDays(days)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    private fun itemRow(
        id: String,
        name: String,
        categoryId: String? = null,
        isConsumable: Boolean = false,
        quantity: Int = 1,
        minQuantity: Int? = null,
        expiryDate: Long? = null,
        updatedAt: Long = 100L
    ) = ItemWithDetails(
        item = Item(
            id = id,
            locationId = "loc-1",
            categoryId = categoryId,
            name = name,
            quantity = quantity,
            minQuantity = minQuantity,
            isConsumable = isConsumable,
            expiryDate = expiryDate,
            createdAt = 1L,
            updatedAt = updatedAt
        ),
        locationName = "Kitchen",
        locationFullPath = "Kitchen",
        locationPathIds = "/loc-1"
    )

    private val sampleLocation = Location(
        id = "loc-1",
        name = "Kitchen",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-1",
        fullPathName = "Kitchen",
        createdAt = 1L,
        updatedAt = 1L
    )

    @Test
    fun `non-blank query without item filters returns matching FTS items and locations`() = runTest {
        val soap = itemRow("i1", "Dish Soap", isConsumable = true, quantity = 0)
        coEvery { itemRepository.searchItems("kit") } returns listOf(soap)
        coEvery { locationRepository.searchLocations("kit") } returns listOf(sampleLocation)

        val result = useCase(
            query = "  kit  ",
            filter = ItemFilter(),
            todayUtcMidnightEpochMs = todayUtc
        )

        assertEquals(listOf("i1"), result.items.map { it.item.id })
        assertEquals(listOf("loc-1"), result.locations.map { it.id })
    }

    @Test
    fun `active item-only filter suppresses location matches and narrows FTS items`() = runTest {
        val lowSoap = itemRow("i1", "Dish Soap", categoryId = "kitchen", isConsumable = true, quantity = 0)
        val fullSoap = itemRow("i2", "Hand Soap", categoryId = "bath", isConsumable = true, quantity = 5, minQuantity = 1)
        coEvery { itemRepository.searchItems("soap") } returns listOf(lowSoap, fullSoap)

        val result = useCase(
            query = "soap",
            filter = ItemFilter(
                categoryIds = setOf("kitchen"),
                stockStatus = StockStatus.NEED_RESTOCK
            ),
            todayUtcMidnightEpochMs = todayUtc
        )

        assertEquals(listOf("i1"), result.items.map { it.item.id })
        assertTrue(result.locations.isEmpty())
        coVerify(exactly = 0) { locationRepository.searchLocations(any()) }
    }

    @Test
    fun `blank query uses repository stream when baseItems omitted and applies expiry sort`() = runTest {
        val later = itemRow("i1", "Tea", expiryDate = dayOffset(25))
        val sooner = itemRow("i2", "Milk", expiryDate = dayOffset(2))
        val noExpiry = itemRow("i3", "Mug", expiryDate = null)
        every { itemRepository.observeAllItemsWithDetails() } returns flowOf(listOf(later, sooner, noExpiry))

        val result = useCase(
            query = "",
            filter = ItemFilter(
                expiryStatus = ExpiryStatus.EXPIRING_30_DAYS,
                sort = ItemSort.EXPIRY_SOONEST
            ),
            todayUtcMidnightEpochMs = todayUtc
        )

        assertEquals(listOf("i2", "i1"), result.items.map { it.item.id })
        assertTrue(result.locations.isEmpty())
        coVerify(exactly = 0) { itemRepository.searchItems(any()) }
    }

    @Test
    fun `returns empty results when nothing matches query or filters`() = runTest {
        coEvery { itemRepository.searchItems("zzz") } returns emptyList()
        coEvery { locationRepository.searchLocations("zzz") } returns emptyList()

        val result = useCase(
            query = "zzz",
            filter = ItemFilter(),
            todayUtcMidnightEpochMs = todayUtc
        )

        assertTrue(result.items.isEmpty())
        assertTrue(result.locations.isEmpty())
    }
}
