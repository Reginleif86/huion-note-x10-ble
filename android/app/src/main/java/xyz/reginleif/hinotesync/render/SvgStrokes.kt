package xyz.reginleif.hinotesync.render

/**
 * A stored page's vector content, read back from the SVG that [pageSvg] wrote.
 * [strokes] holds one FloatArray per stroke: x0, y0, x1, y1, … in SVG user units.
 */
class SvgStrokes(
    val width: Float,
    val height: Float,
    val strokeWidth: Float,
    val strokes: List<FloatArray>,
)

private val SVG_TAG = Regex("""<svg\b[^>]*>""")
private val PATH_TAG = Regex("""<path\b[^>]*/>""")
private fun attr(tag: String, name: String): String? =
    Regex("""\s$name="([^"]*)"""").find(tag)?.groupValues?.get(1)

/**
 * Parses the SVG produced by [pageSvg] (`<path d="Mx,y Lx,y …">` per stroke) back into
 * coordinates, so pages can be re-drawn as vectors (e.g. into a PDF) without re-syncing.
 *
 * This is deliberately NOT a general SVG parser: it understands exactly the subset
 * [pageSvg] emits and returns null for anything else, so callers can fall back to the PNG.
 */
fun parsePageSvg(svg: String): SvgStrokes? {
    val root = SVG_TAG.find(svg)?.value ?: return null
    val width = attr(root, "width")?.toFloatOrNull() ?: return null
    val height = attr(root, "height")?.toFloatOrNull() ?: return null
    if (width <= 0f || height <= 0f) return null

    var strokeWidth: Float? = null
    val strokes = ArrayList<FloatArray>()
    for (m in PATH_TAG.findAll(svg)) {
        val tag = m.value
        val d = attr(tag, "d") ?: return null
        if (strokeWidth == null) strokeWidth = attr(tag, "stroke-width")?.toFloatOrNull()
        val tokens = d.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) continue
        val coords = FloatArray(tokens.size * 2)
        tokens.forEachIndexed { i, tok ->
            // first point is a moveto, the rest are linetos — anything else isn't ours
            val expected = if (i == 0) 'M' else 'L'
            if (tok[0] != expected) return null
            val comma = tok.indexOf(',')
            if (comma < 0) return null
            coords[2 * i] = tok.substring(1, comma).toFloatOrNull() ?: return null
            coords[2 * i + 1] = tok.substring(comma + 1).toFloatOrNull() ?: return null
        }
        strokes += coords
    }
    return SvgStrokes(width, height, strokeWidth ?: 2.5f, strokes)
}
