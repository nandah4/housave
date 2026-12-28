package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.model.DefaultRoomPresets
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompleteOnboardingUseCaseTest {

    private val locationRepository: LocationRepository = mockk(relaxed = true)
    private val preferencesRepository: PreferencesRepository = mockk(relaxed = true)
    private val transactionRunner = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
    }

    @Test
    fun `creates root rooms with materialized paths and marks onboarding complete`() = runTest {
        val ids = ArrayDeque(listOf("11111111-aaaa-4bbb-8ccc-000000000001", "22222222-aaaa-4bbb-8ccc-000000000002"))
        val useCase = CompleteOnboardingUseCase(
            locationRepository = locationRepository,
            preferencesRepository = preferencesRepository,
            transactionRunner = transactionRunner,
            idGenerator = { ids.removeFirst() },
            clock = { 1_700_000_000_000L }
        )
        coEvery { locationRepository.countActiveLocations() } returns 0
        val savedSlot = slot<List<Location>>()
        coEvery { locationRepository.upsertLocations(capture(savedSlot)) } returns Unit

        val selected = DefaultRoomPresets.ALL.take(2)
        val result = useCase(selected)

        assertTrue(result is AppResult.Success)
        assertEquals(2, (result as AppResult.Success).data)
        assertEquals(2, savedSlot.captured.size)

        val first = savedSlot.captured[0]
        assertNull(first.parentId)
        assertEquals(LocationType.ROOM, first.locationType)
        assertEquals(0, first.depth)
        assertEquals("/11111111-aaaa-4bbb-8ccc-000000000001", first.pathIds)
        assertEquals(first.name, first.fullPathName)
        assertEquals("HS-LOC-11111111", first.qrCode)
        assertEquals(1_700_000_000_000L, first.createdAt)
        assertEquals(1_700_000_000_000L, first.updatedAt)

        coVerify(exactly = 1) { preferencesRepository.setOnboardingCompleted(true) }
    }

    @Test
    fun `empty preset selection skips room inserts and still completes onboarding`() = runTest {
        val useCase = CompleteOnboardingUseCase(
            locationRepository = locationRepository,
            preferencesRepository = preferencesRepository,
            transactionRunner = transactionRunner
        )

        val result = useCase(emptyList())

        assertTrue(result is AppResult.Success)
        assertEquals(0, (result as AppResult.Success).data)
        coVerify(exactly = 0) { locationRepository.upsertLocations(any()) }
        coVerify(exactly = 1) { preferencesRepository.setOnboardingCompleted(true) }
    }

    @Test
    fun `does not insert duplicate rooms when active locations already exist`() = runTest {
        val useCase = CompleteOnboardingUseCase(
            locationRepository = locationRepository,
            preferencesRepository = preferencesRepository,
            transactionRunner = transactionRunner
        )
        coEvery { locationRepository.countActiveLocations() } returns 3

        val result = useCase(DefaultRoomPresets.ALL.take(2))

        assertTrue(result is AppResult.Success)
        assertEquals(0, (result as AppResult.Success).data)
        coVerify(exactly = 0) { locationRepository.upsertLocations(any()) }
        coVerify(exactly = 1) { preferencesRepository.setOnboardingCompleted(true) }
    }

    @Test
    fun `does not flip onboarding flag when database write fails`() = runTest {
        val useCase = CompleteOnboardingUseCase(
            locationRepository = locationRepository,
            preferencesRepository = preferencesRepository,
            transactionRunner = transactionRunner
        )
        coEvery { locationRepository.countActiveLocations() } returns 0
        coEvery { locationRepository.upsertLocations(any()) } throws IllegalStateException("disk full")

        val result = useCase(DefaultRoomPresets.ALL.take(1))

        assertTrue(result is AppResult.Error)
        coVerify(exactly = 0) { preferencesRepository.setOnboardingCompleted(any()) }
    }
}
