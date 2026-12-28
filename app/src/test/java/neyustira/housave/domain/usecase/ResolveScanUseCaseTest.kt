package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.ScanContext
import neyustira.housave.domain.model.ScanResult
import neyustira.housave.domain.repository.LocationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolveScanUseCaseTest {

    private val locationRepository: LocationRepository = mockk()
    private val logger: AppLogger = mockk(relaxed = true)
    private val parser = QrPayloadParser()
    private val locationResolver = LocationQrScanResolver(locationRepository, logger)
    private val useCase = ResolveScanUseCase(
        parser = parser,
        strategies = listOf(locationResolver),
        logger = logger
    )

    private val sampleLocation = Location(
        id = "loc-123",
        name = "Medicine Box",
        locationType = LocationType.CONTAINER,
        depth = 2,
        pathIds = "/room-1/cab-1/loc-123",
        fullPathName = "Bathroom > Cabinet > Medicine Box",
        qrCode = "HS-LOC-A1B2C3D4",
        createdAt = 100L,
        updatedAt = 100L
    )

    @Test
    fun `returns LocationFound when normalized location QR exists`() = runTest {
        coEvery { locationRepository.getLocationByQrCode("HS-LOC-A1B2C3D4") } returns sampleLocation

        val result = useCase("  hs-loc-a1b2c3d4 ", ScanContext.OPEN_LOCATION)

        assertTrue(result is AppResult.Success)
        assertEquals(
            ScanResult.LocationFound(
                locationId = "loc-123",
                locationName = "Medicine Box",
                fullPathName = "Bathroom > Cabinet > Medicine Box"
            ),
            (result as AppResult.Success).data
        )
    }

    @Test
    fun `returns UnrecognizedCode when location QR does not exist in DB`() = runTest {
        coEvery { locationRepository.getLocationByQrCode("HS-LOC-MISSING1") } returns null

        val result = useCase("HS-LOC-MISSING1", ScanContext.PICK_LOCATION)

        assertTrue(result is AppResult.Success)
        assertEquals(
            ScanResult.UnrecognizedCode("HS-LOC-MISSING1"),
            (result as AppResult.Success).data
        )
    }

    @Test
    fun `returns UnrecognizedCode for item QR code without querying location repo`() = runTest {
        val result = useCase("HS-ITM-11223344", ScanContext.OPEN_LOCATION)

        assertTrue(result is AppResult.Success)
        assertEquals(
            ScanResult.UnrecognizedCode("HS-ITM-11223344"),
            (result as AppResult.Success).data
        )
        coVerify(exactly = 0) { locationRepository.getLocationByQrCode(any()) }
    }

    @Test
    fun `returns UnrecognizedCode for external barcode`() = runTest {
        val result = useCase("8990001112223", ScanContext.OPEN_LOCATION)

        assertTrue(result is AppResult.Success)
        assertEquals(
            ScanResult.UnrecognizedCode("8990001112223"),
            (result as AppResult.Success).data
        )
    }

    @Test
    fun `returns UnrecognizedCode for blank input`() = runTest {
        val result = useCase("   ", ScanContext.OPEN_LOCATION)

        assertTrue(result is AppResult.Success)
        assertEquals(
            ScanResult.UnrecognizedCode(""),
            (result as AppResult.Success).data
        )
    }
}
