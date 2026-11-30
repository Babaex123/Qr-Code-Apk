package com.example

import com.example.core.PayloadBuildResult
import com.example.core.PayloadCodec
import com.example.core.QrCodeEngine
import com.example.core.ReadabilityLevel
import com.example.data.model.CodeFormat
import com.example.data.model.QrContentType
import com.example.data.model.QrStyleConfig
import com.example.data.model.WifiSecurity
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrVaultCoreTest {

    @Test
    fun wifiPayloadEscapesAndParsesBack() {
        val invalid = PayloadCodec.buildWifiPayload("MyNet", "short", WifiSecurity.WPA, false)
        assertTrue(invalid is PayloadBuildResult.Error)

        val valid = PayloadCodec.buildWifiPayload("Home;WiFi", "Pass:123456", WifiSecurity.WPA, true)
        assertTrue(valid is PayloadBuildResult.Success)
        val payload = (valid as PayloadBuildResult.Success).rawPayload
        assertEquals("WIFI:T:WPA;S:Home\\;WiFi;P:Pass\\:123456;H:true;;", payload)

        val parsed = PayloadCodec.parseScannedContent(payload, CodeFormat.QR_CODE)
        assertEquals(QrContentType.WIFI, parsed.contentType)
        assertEquals("Home;WiFi", parsed.displayTitle)
    }

    @Test
    fun contactWhatsAppEmailLocationCalendarPayloadsBuildProperly() {
        val contact = PayloadCodec.buildContactPayload(
            fullName = "Ada Lovelace",
            phone = "+15550192834",
            email = "ada@analytical.org",
            company = "Babbage Labs",
            website = "analytical.org"
        )
        assertTrue(contact is PayloadBuildResult.Success)
        val vcard = (contact as PayloadBuildResult.Success).rawPayload
        assertTrue(vcard.contains("BEGIN:VCARD"))
        assertTrue(vcard.contains("FN:Ada Lovelace"))
        assertTrue(vcard.contains("URL:https://analytical.org"))

        val wa = PayloadCodec.buildWhatsAppPayload("+1 (555) 234-5678", "Hello QRVault")
        assertTrue(wa is PayloadBuildResult.Success)
        assertEquals("https://wa.me/15552345678?text=Hello%20QRVault", (wa as PayloadBuildResult.Success).rawPayload)

        val loc = PayloadCodec.buildLocationPayload("37.4220", "-122.0841", "HQ")
        assertTrue(loc is PayloadBuildResult.Success)
        assertTrue((loc as PayloadBuildResult.Success).rawPayload.startsWith("geo:37.422,-122.0841"))

        val cal = PayloadCodec.buildCalendarPayload(
            title = "Design Review",
            startDate = "2026-12-01",
            startTime = "10:00",
            endDate = "2026-12-01",
            endTime = "11:00",
            location = "Room A",
            description = "Offline sync"
        )
        assertTrue(cal is PayloadBuildResult.Success)
        assertTrue((cal as PayloadBuildResult.Success).rawPayload.contains("DTSTART:20261201T100000"))
    }

    @Test
    fun barcodeValidationComputesGs1CheckDigit() {
        val ean13 = PayloadCodec.buildBarcodePayload(CodeFormat.EAN_13, "590123412345")
        assertTrue(ean13 is PayloadBuildResult.Success)
        assertEquals("5901234123457", (ean13 as PayloadBuildResult.Success).rawPayload)

        val badCheck = PayloadCodec.buildBarcodePayload(CodeFormat.EAN_13, "5901234123450")
        assertTrue(badCheck is PayloadBuildResult.Error)

        val itfOdd = PayloadCodec.buildBarcodePayload(CodeFormat.ITF, "123")
        assertTrue(itfOdd is PayloadBuildResult.Error)
    }

    @Test
    fun urlSafetyInspectionFlagsHttpAndBlocksJavascript() {
        val blocked = PayloadCodec.buildUrlPayload("javascript:alert(1)")
        assertTrue(blocked is PayloadBuildResult.Error)

        val httpParsed = PayloadCodec.parseScannedContent("http://example.com/login", CodeFormat.QR_CODE)
        assertNotNull(httpParsed.securityWarning)

        val httpsParsed = PayloadCodec.parseScannedContent("https://example.com", CodeFormat.QR_CODE)
        assertNull(httpsParsed.securityWarning)
    }

    @Test
    fun readabilityAssessmentDetectsLowContrastAndInvertedColors() {
        val highContrast = QrCodeEngine.assessReadability(
            QrStyleConfig(
                foregroundColorArgb = 0xFF0F172A.toInt(),
                backgroundColorArgb = 0xFFFFFFFF.toInt()
            )
        )
        assertEquals(ReadabilityLevel.EXCELLENT, highContrast.level)

        val lowContrast = QrCodeEngine.assessReadability(
            QrStyleConfig(
                foregroundColorArgb = 0xFFCCCCCC.toInt(),
                backgroundColorArgb = 0xFFFFFFFF.toInt()
            )
        )
        assertEquals(ReadabilityLevel.POOR, lowContrast.level)

        val inverted = QrCodeEngine.assessReadability(
            QrStyleConfig(
                foregroundColorArgb = 0xFFFFFFFF.toInt(),
                backgroundColorArgb = 0xFF0B1020.toInt()
            )
        )
        assertEquals(ReadabilityLevel.WARNING, inverted.level)
        assertTrue(inverted.isInverted)
    }

    @Test
    fun zxingOfflineEncodesQrAndAllSupportedBarcodeFormats() {
        val qr = Encoder.encode(
            "https://qrvault.offline/test",
            ErrorCorrectionLevel.H,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        )
        assertTrue(qr.matrix.width >= 21)

        val writer = MultiFormatWriter()
        val samples = listOf(
            CodeFormat.EAN_13 to "5901234123457",
            CodeFormat.EAN_8 to "96385074",
            CodeFormat.UPC_A to "036000291452",
            CodeFormat.UPC_E to "01234565",
            CodeFormat.CODE_128 to "QRV-2026-01",
            CodeFormat.CODE_39 to "INV-84920",
            CodeFormat.ITF to "12345678",
            CodeFormat.PDF_417 to "BOARDING-PASS-42A",
            CodeFormat.DATA_MATRIX to "SN-99284-A1",
            CodeFormat.AZTEC to "TICKET-88412"
        )
        samples.forEach { (format, payload) ->
            val matrix = writer.encode(payload, format.zxingFormat, 300, 150)
            assertTrue("Expected $format matrix width > 0", matrix.width > 0)
            assertTrue("Expected $format matrix height > 0", matrix.height > 0)
        }
    }
}
