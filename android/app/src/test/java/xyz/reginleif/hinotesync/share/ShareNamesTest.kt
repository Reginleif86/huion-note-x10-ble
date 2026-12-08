package xyz.reginleif.hinotesync.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.TimeZone

class ShareNamesTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val t = 1_765_202_400_000L  // 2025-12-08 14:00:00 UTC

    @Test fun pdfNameIsReadableDate() {
        assertEquals("HiNote 2025-12-08 14.00.pdf", pdfShareName(t, utc))
    }

    @Test fun usesGivenTimeZone() {
        assertEquals("HiNote 2025-12-08 15.00.pdf", pdfShareName(t, TimeZone.getTimeZone("GMT+01:00")))
    }

    @Test fun singlePngHasNoPosition() {
        assertEquals("HiNote 2025-12-08 14.00.png", pngShareName(t, position = 1, total = 1, zone = utc))
    }

    @Test fun multiplePngsAreNumbered() {
        assertEquals("HiNote 2025-12-08 14.00 - 1.png", pngShareName(t, 1, 3, utc))
        assertEquals("HiNote 2025-12-08 14.00 - 3.png", pngShareName(t, 3, 3, utc))
    }

    @Test fun namesAvoidCharactersReceiversReject() {
        // same check Saber's share plugin applies before trusting a display name
        val forbidden = Regex("""[/\\:*?"<>|]""")
        for (name in listOf(pdfShareName(t, utc), pngShareName(t, 2, 2, utc))) {
            assertFalse(name, forbidden.containsMatchIn(name))
            assertFalse(name, name.contains(".."))
        }
    }
}
