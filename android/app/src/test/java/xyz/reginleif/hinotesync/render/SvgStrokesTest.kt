package xyz.reginleif.hinotesync.render

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import xyz.reginleif.hinotesync.protocol.Limits
import xyz.reginleif.hinotesync.protocol.PageData
import xyz.reginleif.hinotesync.protocol.StylusPoint

class SvgStrokesTest {
    private val limits = Limits(28200f, 37400f, 8191f)

    @Test fun roundTripsPageSvgOutput() {
        val page = PageData(
            index = 0, limits = limits,
            strokes = listOf(
                listOf(StylusPoint(16, 16, 5, true), StylusPoint(32, 32, 6, true)),
                listOf(StylusPoint(14100, 18700, 9, true), StylusPoint(28200, 37400, 9, true),
                    StylusPoint(0, 0, 9, true)),
            ),
            complete = true,
        )
        val parsed = parsePageSvg(pageSvg(page))
        assertNotNull(parsed)
        parsed!!
        assertEquals(900f, parsed.width)
        assertEquals(1190f, parsed.height)
        assertEquals(2.5f, parsed.strokeWidth)
        assertEquals(2, parsed.strokes.size)
        assertArrayEquals(floatArrayOf(15.5f, 15.5f, 16.0f, 16.0f), parsed.strokes[0], 0f)
        assertArrayEquals(
            floatArrayOf(450.0f, 595.0f, 885.0f, 1175.0f, 15.0f, 15.0f), parsed.strokes[1], 0f)
    }

    @Test fun emptyPageParsesToNoStrokes() {
        val parsed = parsePageSvg(pageSvg(PageData(0, limits, emptyList(), true)))
        assertNotNull(parsed)
        assertEquals(0, parsed!!.strokes.size)
        assertEquals(900f, parsed.width)
    }

    @Test fun singlePointStrokeIsKept() {
        val page = PageData(0, limits, listOf(listOf(StylusPoint(0, 0, 1, true))), true)
        val parsed = parsePageSvg(pageSvg(page))!!
        assertArrayEquals(floatArrayOf(15.0f, 15.0f), parsed.strokes.single(), 0f)
    }

    @Test fun rejectsWhatPageSvgNeverWrites() {
        assertNull(parsePageSvg(""))
        assertNull(parsePageSvg("not svg"))
        assertNull(parsePageSvg("<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>"))  // no size
        val head = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"900\" height=\"1190\">"
        assertNull(parsePageSvg("$head<path d=\"M1,1 C2,2 3,3 4,4\"/></svg>"))   // curve command
        assertNull(parsePageSvg("$head<path d=\"L1,1\"/></svg>"))                // no moveto
        assertNull(parsePageSvg("$head<path d=\"M1;1\"/></svg>"))                // bad pair
        assertNull(parsePageSvg("$head<path d=\"M1,x\"/></svg>"))                // bad number
        assertNull(parsePageSvg("$head<path fill=\"none\"/></svg>"))             // no d
    }
}
