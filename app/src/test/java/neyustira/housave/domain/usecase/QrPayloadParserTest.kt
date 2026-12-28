package neyustira.housave.domain.usecase

import neyustira.housave.domain.model.QrPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrPayloadParserTest {

    private val parser = QrPayloadParser()

    @Test
    fun `parses uppercase location code`() {
        val result = parser.parse("HS-LOC-A1B2C3D4")
        assertEquals(QrPayload.LocationCode("HS-LOC-A1B2C3D4"), result)
    }

    @Test
    fun `normalizes lowercase location code with surrounding whitespace`() {
        val result = parser.parse("  hs-loc-9f8e7d6c  ")
        assertEquals(QrPayload.LocationCode("HS-LOC-9F8E7D6C"), result)
    }

    @Test
    fun `parses and normalizes item code`() {
        val result = parser.parse("hs-itm-1234abcd")
        assertEquals(QrPayload.ItemCode("HS-ITM-1234ABCD"), result)
    }

    @Test
    fun `falls back to external barcode for unknown strings`() {
        val result = parser.parse("  8991234567890  ")
        assertEquals(QrPayload.ExternalBarcode("8991234567890"), result)
    }

    @Test
    fun `treats bare prefix without suffix as external barcode`() {
        assertEquals(QrPayload.ExternalBarcode("HS-LOC-"), parser.parse("HS-LOC-"))
        assertEquals(QrPayload.ExternalBarcode("HS-ITM-"), parser.parse("HS-ITM-"))
    }

    @Test
    fun `returns null for blank input`() {
        assertNull(parser.parse(""))
        assertNull(parser.parse("   \n\t  "))
    }
}
