package com.example.util

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.GeneratedFloorPlan
import com.example.data.model.formatInrShort
import com.example.ui.canvas.FloorPlanCanvasDrawer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExportResult(
    val shareUri: Uri,
    val displayLocation: String,
    val mimeType: String
)

object FloorPlanExporter {

    private const val EXPORT_DIR = "exports"
    private const val PNG_WIDTH = 2160
    private const val PNG_HEIGHT = 2880
    // A4 points at 144 dpi for super crisp vector layout
    private const val PDF_WIDTH = 1190
    private const val PDF_HEIGHT = 1684

    suspend fun exportPngToGallery(context: Context, plan: GeneratedFloorPlan): ExportResult =
        withContext(Dispatchers.IO) {
            val bitmap = Bitmap.createBitmap(PNG_WIDTH, PNG_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            FloorPlanCanvasDrawer.drawPlan(
                canvas = canvas,
                plan = plan,
                bounds = RectF(0f, 0f, PNG_WIDTH.toFloat(), PNG_HEIGHT.toFloat()),
                selectedRoomId = null,
                showTitleBlock = true
            )

            val safeName = sanitizeFileName(plan.config.planTitle)
            val fileName = "${safeName}_${System.currentTimeMillis() / 1000}.png"

            // 1. Always write shareable cache copy for FileProvider
            val cacheDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
            val cacheFile = File(cacheDir, fileName)
            FileOutputStream(cacheFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            // 2. Also save to Gallery via MediaStore (zero broad storage permissions on API 29+)
            val savedLocation = saveBitmapToMediaStore(context, bitmap, fileName)
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            ExportResult(
                shareUri = uri,
                displayLocation = savedLocation,
                mimeType = "image/png"
            )
        }

    suspend fun exportPdf(context: Context, plan: GeneratedFloorPlan): ExportResult =
        withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PDF_WIDTH, PDF_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)

            FloorPlanCanvasDrawer.drawPlan(
                canvas = page.canvas,
                plan = plan,
                bounds = RectF(0f, 0f, PDF_WIDTH.toFloat(), PDF_HEIGHT.toFloat()),
                selectedRoomId = null,
                showTitleBlock = true
            )
            doc.finishPage(page)

            val safeName = sanitizeFileName(plan.config.planTitle)
            val fileName = "${safeName}_${System.currentTimeMillis() / 1000}.pdf"
            val cacheDir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
            val pdfFile = File(cacheDir, fileName)
            FileOutputStream(pdfFile).use { out ->
                doc.writeTo(out)
            }
            doc.close()

            val location = copyPdfToDownloadsIfPossible(context, pdfFile, fileName)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            ExportResult(
                shareUri = uri,
                displayLocation = location,
                mimeType = "application/pdf"
            )
        }

    /**
     * Shares a FileProvider URI safely using ClipData + FLAG_GRANT_READ_URI_PERMISSION.
     * Returns true if targeted directly to WhatsApp, false if opened via system share chooser.
     */
    fun shareExportedFile(
        context: Context,
        result: ExportResult,
        plan: GeneratedFloorPlan,
        preferWhatsApp: Boolean
    ): Boolean {
        val shareText = buildString {
            append(plan.config.planTitle)
            append(" (${plan.plotWidthFt.toInt()}×${plan.plotLengthFt.toInt()} ft, ")
            append("${plan.config.facing.label} Facing, ${plan.config.layoutPreset.label})\n")
            append("Built-up: ${plan.builtUpAreaSqFt.toInt()} sq ft • Est. Cost: ${formatInrShort(plan.estimatedCostInr)}\n")
            append("Concept 2D layout created with Naksha 2D.")
        }

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, result.shareUri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            clipData = ClipData.newRawUri("Floor Plan", result.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (preferWhatsApp) {
            val waPkg = findWhatsAppPackage(context)
            if (waPkg != null) {
                val waIntent = Intent(baseIntent).apply { setPackage(waPkg) }
                context.startActivity(waIntent)
                return true
            }
        }

        val chooser = Intent.createChooser(baseIntent, "Share Floor Plan").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        return false
    }

    private fun saveBitmapToMediaStore(context: Context, bitmap: Bitmap, fileName: String): String {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Naksha2D")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return "Export ready to share"
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Pictures/Naksha2D/$fileName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Naksha2D")
                .apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            "Pictures/Naksha2D/$fileName"
        }
    }

    private fun copyPdfToDownloadsIfPossible(context: Context, pdfFile: File, fileName: String): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Naksha2D")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return "Cached for sharing"
            resolver.openOutputStream(uri)?.use { out ->
                pdfFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/Naksha2D/$fileName"
        } else {
            "Ready to share ($fileName)"
        }
    }

    private fun findWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "naksha_floor_plan" }
    }
}
