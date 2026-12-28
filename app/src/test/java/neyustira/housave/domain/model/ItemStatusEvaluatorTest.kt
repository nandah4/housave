package neyustira.housave.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ItemStatusEvaluatorTest {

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

    private fun makeItem(
        id: String = "i1",
        name: String = "Test Item",
        categoryId: String? = null,
        isConsumable: Boolean = false,
        quantity: Int = 1,
        minQuantity: Int? = null,
        expiryDate: Long? = null,
        updatedAt: Long = 100L
    ) = Item(
        id = id,
        locationId = "l1",
        categoryId = categoryId,
        name = name,
        quantity = quantity,
        minQuantity = minQuantity,
        isConsumable = isConsumable,
        expiryDate = expiryDate,
        createdAt = 10L,
        updatedAt = updatedAt
    )

    private fun wrap(
        item: Item,
        locationPathIds: String = "/r1/c1"
    ) = ItemWithDetails(
        item = item,
        locationName = "Drawer",
        locationFullPath = "Bedroom > Drawer",
        locationPathIds = locationPathIds
    )

    @Test
    fun `evaluateStock and needsRestock cover permanent and consumable thresholds`() {
        val permanentZero = makeItem(isConsumable = false, quantity = 0, minQuantity = 5)
        assertEquals(StockState.NOT_TRACKED, ItemStatusEvaluator.evaluateStock(permanentZero))
        assertFalse(ItemStatusEvaluator.needsRestock(permanentZero))

        val consumableZero = makeItem(isConsumable = true, quantity = 0, minQuantity = null)
        assertEquals(StockState.OUT_OF_STOCK, ItemStatusEvaluator.evaluateStock(consumableZero))
        assertTrue(ItemStatusEvaluator.needsRestock(consumableZero))

        val consumableAtMin = makeItem(isConsumable = true, quantity = 2, minQuantity = 2)
        assertEquals(StockState.LOW_STOCK, ItemStatusEvaluator.evaluateStock(consumableAtMin))
        assertTrue(ItemStatusEvaluator.needsRestock(consumableAtMin))

        val consumableBelowMin = makeItem(isConsumable = true, quantity = 1, minQuantity = 3)
        assertEquals(StockState.LOW_STOCK, ItemStatusEvaluator.evaluateStock(consumableBelowMin))
        assertTrue(ItemStatusEvaluator.needsRestock(consumableBelowMin))

        val consumableAboveMin = makeItem(isConsumable = true, quantity = 3, minQuantity = 2)
        assertEquals(StockState.IN_STOCK, ItemStatusEvaluator.evaluateStock(consumableAboveMin))
        assertFalse(ItemStatusEvaluator.needsRestock(consumableAboveMin))

        val consumableNoMinPositive = makeItem(isConsumable = true, quantity = 1, minQuantity = null)
        assertEquals(StockState.IN_STOCK, ItemStatusEvaluator.evaluateStock(consumableNoMinPositive))
        assertFalse(ItemStatusEvaluator.needsRestock(consumableNoMinPositive))
    }

    @Test
    fun `evaluateExpiry respects exact UTC calendar day boundaries`() {
        val none = ItemStatusEvaluator.evaluateExpiry(null, todayUtc)
        assertEquals(ExpiryState.NONE, none.state)
        assertNull(none.daysRemaining)

        val expired = ItemStatusEvaluator.evaluateExpiry(dayOffset(-1), todayUtc)
        assertEquals(ExpiryState.EXPIRED, expired.state)
        assertEquals(-1L, expired.daysRemaining)
        assertTrue(expired.isUrgentOrSoon)

        val today = ItemStatusEvaluator.evaluateExpiry(dayOffset(0), todayUtc)
        assertEquals(ExpiryState.EXPIRES_TODAY, today.state)
        assertEquals(0L, today.daysRemaining)
        assertTrue(today.isUrgentOrSoon)

        val day7 = ItemStatusEvaluator.evaluateExpiry(dayOffset(7), todayUtc)
        assertEquals(ExpiryState.EXPIRING_SOON_7D, day7.state)
        assertEquals(7L, day7.daysRemaining)

        val day8 = ItemStatusEvaluator.evaluateExpiry(dayOffset(8), todayUtc)
        assertEquals(ExpiryState.EXPIRING_SOON_30D, day8.state)
        assertEquals(8L, day8.daysRemaining)

        val day30 = ItemStatusEvaluator.evaluateExpiry(dayOffset(30), todayUtc)
        assertEquals(ExpiryState.EXPIRING_SOON_30D, day30.state)
        assertEquals(30L, day30.daysRemaining)
        assertTrue(ItemStatusEvaluator.isExpiringWithinDays(dayOffset(30), todayUtc))

        val day31 = ItemStatusEvaluator.evaluateExpiry(dayOffset(31), todayUtc)
        assertEquals(ExpiryState.SAFE, day31.state)
        assertEquals(31L, day31.daysRemaining)
        assertFalse(day31.isUrgentOrSoon)
        assertFalse(ItemStatusEvaluator.isExpiringWithinDays(dayOffset(31), todayUtc))
    }

    @Test
    fun `evaluateExpiry normalizes non-midnight UTC timestamps accurately`() {
        val lateYesterday = dayOffset(0) - 1L
        val lateToday = dayOffset(1) - 1L
        assertEquals(
            ExpiryState.EXPIRED,
            ItemStatusEvaluator.evaluateExpiry(lateYesterday, todayUtc).state
        )
        assertEquals(
            ExpiryState.EXPIRES_TODAY,
            ItemStatusEvaluator.evaluateExpiry(lateToday, todayUtc).state
        )

        val upperBound = ItemStatusEvaluator.expiringUntilEpochMs(todayUtc, maxDays = 30L)
        val lateDay30 = dayOffset(31) - 1L
        val startDay31 = dayOffset(31)
        assertEquals(lateDay30, upperBound)
        assertTrue(lateDay30 <= upperBound)
        assertFalse(startDay31 <= upperBound)
    }

    @Test
    fun `matchesFilter evaluates category, location prefix, stock, expiry, and consumable flags`() {
        val medicine = wrap(
            makeItem(
                categoryId = "med",
                isConsumable = true,
                quantity = 1,
                minQuantity = 2,
                expiryDate = dayOffset(5)
            ),
            locationPathIds = "/bath/cabinet"
        )

        assertTrue(
            ItemStatusEvaluator.matchesFilter(
                medicine,
                ItemFilter(
                    categoryIds = setOf("med", "docs"),
                    locationPathPrefix = "/bath",
                    stockStatus = StockStatus.NEED_RESTOCK,
                    expiryStatus = ExpiryStatus.EXPIRING_7_DAYS,
                    consumablesOnly = true
                ),
                todayUtc
            )
        )

        // Subtree boundary must not falsely match "/ba" vs "/bath".
        assertFalse(
            ItemStatusEvaluator.matchesFilter(
                medicine,
                ItemFilter(locationPathPrefix = "/ba"),
                todayUtc
            )
        )

        assertFalse(
            ItemStatusEvaluator.matchesFilter(
                medicine,
                ItemFilter(expiryStatus = ExpiryStatus.EXPIRED),
                todayUtc
            )
        )
        assertFalse(
            ItemStatusEvaluator.matchesFilter(
                medicine,
                ItemFilter(expiryStatus = ExpiryStatus.NO_EXPIRY),
                todayUtc
            )
        )
        assertFalse(
            ItemStatusEvaluator.matchesFilter(
                medicine,
                ItemFilter(stockStatus = StockStatus.OUT_OF_STOCK),
                todayUtc
            )
        )
        assertFalse(
            ItemStatusEvaluator.matchesFilter(
                medicine,
                ItemFilter(categoryIds = setOf("tools")),
                todayUtc
            )
        )
    }

    @Test
    fun `sortItems orders deterministically across all sort modes`() {
        val a = wrap(makeItem(id = "a", name = "Bandages", isConsumable = true, quantity = 5, expiryDate = dayOffset(20), updatedAt = 10L))
        val b = wrap(makeItem(id = "b", name = "Aspirin", isConsumable = true, quantity = 1, expiryDate = dayOffset(3), updatedAt = 30L))
        val c = wrap(makeItem(id = "c", name = "Passport", isConsumable = false, quantity = 1, expiryDate = null, updatedAt = 20L))

        val list = listOf(a, b, c)

        assertEquals(listOf("b", "c", "a"), ItemStatusEvaluator.sortItems(list, ItemSort.RECENTLY_UPDATED).map { it.item.id })
        assertEquals(listOf("b", "a", "c"), ItemStatusEvaluator.sortItems(list, ItemSort.NAME_ASC).map { it.item.id })
        assertEquals(listOf("b", "a", "c"), ItemStatusEvaluator.sortItems(list, ItemSort.EXPIRY_SOONEST).map { it.item.id })
        assertEquals(listOf("b", "a", "c"), ItemStatusEvaluator.sortItems(list, ItemSort.QUANTITY_LOW_HIGH).map { it.item.id })
    }
}
