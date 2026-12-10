package xyz.reginleif.hinotesync.render

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.util.Log
import xyz.reginleif.hinotesync.store.StoredPage
import java.io.File
import kotlin.math.roundToInt

/**
 * Stored pages -> one multi-page PDF, for sharing into note apps (Saber imports a shared
 * PDF as a new note, one PDF page per note page).
 *
 * Pages are drawn as vectors from the stored SVG, so they stay sharp when zoomed and
 * annotated; a page whose SVG can't be read falls back to its PNG raster.
 * One PDF point per SVG unit: the page is 900 x 1190 pt, the same space as the SVG/PNG.
 */
object PagePdf {
    private const val TAG = "HiNoteShare"

    /** Writes [pages] in the given order to [out]. Returns how many pages were written;
     *  when that is 0, [out] is not created. Throws on I/O failure while writing. */
    fun write(pages: List<StoredPage>, out: File): Int {
        val doc = PdfDocument()
        try {
            var written = 0
            for (p in pages) {
                val vec = try {
                    parsePageSvg(p.svgFile.readText())
                } catch (e: Exception) {
                    Log.w(TAG, "${p.stem}: cannot read svg, using png", e)
                    null
                }
                val bmp = if (vec == null) BitmapFactory.decodeFile(p.pngFile.absolutePath) else null
                if (vec == null && bmp == null) {
                    Log.w(TAG, "${p.stem}: neither svg nor png readable — skipped")
                    continue
                }
                val w = vec?.width?.roundToInt() ?: bmp!!.width
                val h = vec?.height?.roundToInt() ?: bmp!!.height
                val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, written + 1).create())
                if (vec != null) {
                    drawStrokes(page.canvas, vec)
                } else {
                    page.canvas.drawBitmap(bmp!!, 0f, 0f, null)
                    bmp.recycle()
                }
                doc.finishPage(page)
                written++
            }
            if (written > 0) out.outputStream().use { doc.writeTo(it) }
            return written
        } finally {
            doc.close()
        }
    }

    // No background fill: viewers show PDF pages on white anyway, and leaving it out keeps
    // the page nothing but ink (no full-page rectangle for annotating apps to trip over).
    private fun drawStrokes(canvas: Canvas, vec: SvgStrokes) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 17)  // same #111 ink as the SVG / PNG
            style = Paint.Style.STROKE
            strokeWidth = vec.strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        for (s in vec.strokes) {
            if (s.size < 4) continue  // a lone moveto draws nothing in the SVG either
            path.rewind()
            path.moveTo(s[0], s[1])
            var i = 2
            while (i + 1 < s.size) {
                path.lineTo(s[i], s[i + 1])
                i += 2
            }
            canvas.drawPath(path, paint)
        }
    }
}
