package xyz.reginleif.hinotesync.share

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * File names for shared exports. The receiving app sees these as the display name and
 * often uses them as the document title (Saber names the imported note after the PDF),
 * so they're human-readable rather than the internal `page-<ts>-<n>` stem.
 *
 * Kept free of `/ \ : * ? " < > |` and `..`: receivers commonly reject such names
 * (Saber's share plugin falls back to an anonymous `FILE_<ts>.pdf` when it sees them).
 */
fun shareBaseName(syncedAtMs: Long, zone: TimeZone = TimeZone.getDefault()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.ROOT).apply { timeZone = zone }
    return "HiNote " + fmt.format(Date(syncedAtMs))
}

/** `HiNote <date>.pdf` — one PDF carries every shared page. */
fun pdfShareName(firstSyncedAtMs: Long, zone: TimeZone = TimeZone.getDefault()): String =
    shareBaseName(firstSyncedAtMs, zone) + ".pdf"

/**
 * `HiNote <date>.png` for a single image; with several, a 1-based position in the share
 * is appended (` - 2`), which keeps names unique even when pages share a sync time.
 */
fun pngShareName(
    syncedAtMs: Long,
    position: Int,
    total: Int,
    zone: TimeZone = TimeZone.getDefault(),
): String = shareBaseName(syncedAtMs, zone) + (if (total > 1) " - $position" else "") + ".png"
