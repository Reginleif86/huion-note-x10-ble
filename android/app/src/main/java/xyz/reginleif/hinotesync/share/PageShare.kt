package xyz.reginleif.hinotesync.share

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.reginleif.hinotesync.render.PagePdf
import xyz.reginleif.hinotesync.store.PageStore
import xyz.reginleif.hinotesync.store.StoredPage
import xyz.reginleif.hinotesync.sync.SyncRepository
import java.io.File

enum class ShareFormat {
    /** One multi-page PDF — what note apps import (Saber accepts only a single shared PDF). */
    PDF,
    /** One PNG per page — for messengers, galleries, image editors. */
    PNG,
}

/**
 * Hands stored pages to another app through the Android share sheet.
 *
 * Exports are written to `cacheDir/share/` and exposed read-only through the app's
 * FileProvider (see res/xml/share_paths.xml); nothing is copied to shared storage, and
 * no permission is needed. The folder is wiped at the start of every share, so it only
 * ever holds the latest export.
 */
object PageShare {
    private const val TAG = "HiNoteShare"

    suspend fun share(context: Context, store: PageStore, stems: Collection<String>, format: ShareFormat) {
        // Notebook order (oldest sync first, then tablet order), not gallery/selection order.
        val pages = stems.mapNotNull { store.get(it) }
            .sortedWith(compareBy<StoredPage>({ it.syncedAt }, { it.sourceIndex }))
        if (pages.isEmpty()) {
            SyncRepository.notify("nothing to share")
            return
        }
        val send = try {
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "share")
                dir.deleteRecursively()
                if (!dir.isDirectory && !dir.mkdirs()) error("cannot create $dir")
                when (format) {
                    ShareFormat.PDF -> pdfIntent(context, dir, pages)
                    ShareFormat.PNG -> pngIntent(context, dir, pages)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "export for sharing failed", e)
            SyncRepository.notify("share failed — ${e.message ?: e.javaClass.simpleName}")
            return
        }
        if (send == null) {
            SyncRepository.notify("share failed — selected pages could not be read")
            return
        }
        val chooser = Intent.createChooser(send, "Share ${pages.size} page(s)")
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(chooser)
        } catch (e: Exception) {
            Log.e(TAG, "cannot open share sheet", e)
            SyncRepository.notify("no app available to share with")
        }
    }

    private fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun pdfIntent(context: Context, dir: File, pages: List<StoredPage>): Intent? {
        val out = File(dir, pdfShareName(pages.first().syncedAt))
        val written = PagePdf.write(pages, out)
        Log.d(TAG, "pdf ${out.name}: $written/${pages.size} page(s), ${out.length()}B")
        if (written == 0) return null
        if (written < pages.size) {
            SyncRepository.notify("${pages.size - written} page(s) could not be read — sharing $written")
        }
        val uri = uriFor(context, out)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            // ClipData carries the read grant through the chooser to the target app.
            clipData = ClipData.newRawUri(out.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun pngIntent(context: Context, dir: File, pages: List<StoredPage>): Intent? {
        val uris = ArrayList<Uri>()
        pages.forEachIndexed { i, p ->
            val out = File(dir, pngShareName(p.syncedAt, position = i + 1, total = pages.size))
            try {
                p.pngFile.copyTo(out, overwrite = true)
                uris += uriFor(context, out)
            } catch (e: Exception) {
                Log.w(TAG, "${p.stem}: cannot copy png", e)
            }
        }
        Log.d(TAG, "png: ${uris.size}/${pages.size} page(s)")
        if (uris.isEmpty()) return null
        if (uris.size < pages.size) {
            SyncRepository.notify("${pages.size - uris.size} page(s) could not be read — sharing ${uris.size}")
        }
        val clip = ClipData.newRawUri(null, uris[0]).apply {
            for (u in uris.drop(1)) addItem(ClipData.Item(u))
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        return intent.apply {
            type = "image/png"
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
