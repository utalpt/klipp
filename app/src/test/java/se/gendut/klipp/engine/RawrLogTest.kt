package se.gendut.klipp.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Klipp Lab: the log a Rawr video names in its com.rawr.* QuickTime keys (Rawr's own labels). */
class RawrLogTest {
    private fun of(transfer: String, gamut: String) =
        CameraLog.detect(emptyList(), mapOf("com.rawr.transfer" to transfer, "com.rawr.color-gamut" to gamut))

    @Test fun logProfiles() {
        assertEquals(OpenDrt.Input.SLOG3, of("Sony S-Log3", "Sony S-Gamut3.Cine"))
        assertEquals(OpenDrt.Input.LOGC3, of("ARRI LogC3 · EI 800", "ARRI Wide Gamut 3"))
        assertEquals(OpenDrt.Input.VLOG, of("Panasonic V-Log", "Panasonic V-Gamut"))
        assertEquals(OpenDrt.Input.DI, of("DaVinci Intermediate", "DaVinci Wide Gamut"))
    }

    @Test fun notLog() {
        assertNull(of("HLG", "Rec.2020"))
        assertNull(of("PQ", "Rec.2020"))
        assertNull(of("BT.709", "Rec.709 / sRGB"))
        assertNull(of("FUJIFILM F-Log2 C", "FUJIFILM F-Gamut C"))
    }
}
