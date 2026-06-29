package com.example.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.util.Log
import com.example.data.model.JournalWithDetails
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfExportService {

    private const val TAG = "PdfExportService"

    /**
     * Resolves the persistent local PDFs directory (Download/LifeJournalPDFs).
     */
    fun getPdfExportDirectory(context: Context): File {
        val candidates = listOf(
            File("/sdcard/Download/LifeJournalPDFs"),
            File("/storage/emulated/0/Download/LifeJournalPDFs"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "LifeJournalPDFs"),
            context.getExternalFilesDir(null)?.let { File(it.parentFile?.parentFile?.parentFile?.parentFile, "Download/LifeJournalPDFs") }
        )

        for (candidate in candidates) {
            if (candidate != null) {
                try {
                    if (!candidate.exists()) {
                        candidate.mkdirs()
                    }
                    if (candidate.exists() && candidate.canWrite()) {
                        return candidate
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Candidate directory write failed: ${candidate.absolutePath}")
                }
            }
        }
        
        // Final ultimate fallback inside sandboxed documents just to guarantee safety
        val backupFolder = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "LifeJournalPDFs")
        if (!backupFolder.exists()) {
            backupFolder.mkdirs()
        }
        return backupFolder
    }

    /**
     * Exports a list of journals to a beautifully structured PDF document.
     * Uses Android's native PdfDocument for robust offline generation.
     * Starts each day's journal entry on its own fresh page to keep days clean.
     */
    fun exportJournalsToPdf(
        context: Context,
        journals: List<JournalWithDetails>,
        exportName: String // E.g., "Full_Journal", "Single_Entry"
    ): File? {
        val pdfDocument = PdfDocument()

        // Page attributes (A4 dimensions in points: 595 x 842)
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1

        // Typefaces & paint styles
        val paintHeaderLabel = Paint().apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = 10f
            color = 0xFF4A6B53.toInt() // Mid Sage Green
            letterSpacing = 0.15f
        }

        val paintDateHeader = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 20f
            color = 0xFF1B3B2B.toInt() // Rich Dark Green
        }

        val paintMood = Paint().apply {
            textSize = 24f
        }

        val paintEntryHeader = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
            textSize = 14f
            color = 0xFF2D3E33.toInt()
        }

        val paintSubtitle = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            textSize = 11f
            color = 0xFF4A6B53.toInt()
        }

        val paintTags = Paint().apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 9.5f
            color = 0xFF5D6E62.toInt() // Subtle forest grey
        }

        val paintContent = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 11f
            color = 0xFF1C201D.toInt() // Warm Charcoal Text
        }

        val paintDivider = Paint().apply {
            color = 0xFFE0E6E2.toInt() // Very light sage tint
            strokeWidth = 1f
        }

        val paintPaperLine = Paint().apply {
            color = 0xFFD2E1ED.toInt() // notebook line color (very soft light blue-gray)
            strokeWidth = 0.7f
        }

        val paintRedMargin = Paint().apply {
            color = 0xFFF7B4B4.toInt() // light pastel pink-red margin line
            strokeWidth = 1f
        }

        val paintFooter = Paint().apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 8.5f
            color = 0xFF888888.toInt()
        }

        // Sort journals chronologically or by date desc as preferred (let's do chronological export order)
        val sortedJournals = journals.sortedWith(compareBy<JournalWithDetails> { it.entry.date }.thenBy { it.entry.id })

        sortedJournals.forEach { journal ->
            val entry = journal.entry
            val tags = journal.tags
            val images = journal.images

            // Start a brand-new page for this day's journal entry
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            // Helper to draw clean header and footer
            fun drawChrome(isContinuation: Boolean) {
                // Header Label
                canvas.drawText("LIFE JOURNAL ARCHIVE", 50f, 45f, paintHeaderLabel)
                val dateStampStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val rightHeaderStr = "Exported: $dateStampStr"
                canvas.drawText(rightHeaderStr, (pageWidth - 50 - paintFooter.measureText(rightHeaderStr)).toFloat(), 45f, paintFooter)
                canvas.drawLine(50f, 55f, (pageWidth - 50).toFloat(), 55f, paintDivider)

                // Footer Label
                canvas.drawLine(50f, (pageHeight - 45).toFloat(), (pageWidth - 50).toFloat(), (pageHeight - 45).toFloat(), paintDivider)
                val footerCenter = "Saved Memories. Crafted with EverDays."
                canvas.drawText(footerCenter, (pageWidth / 2f - paintFooter.measureText(footerCenter) / 2f), (pageHeight - 30).toFloat(), paintFooter)
                val pageIndicatorText = "Page $pageNumber"
                canvas.drawText(pageIndicatorText, (pageWidth - 50 - paintFooter.measureText(pageIndicatorText)).toFloat(), (pageHeight - 30).toFloat(), paintFooter)
            }

            drawChrome(isContinuation = false)

            var yPos = 85f

            // 1. Draw date big and elegant - indent slightly at 60f to clear margin
            val dateText = entry.date
            canvas.drawText(dateText, 60f, yPos, paintDateHeader)

            // Draw mood emoji aligned right
            val moodEmoji = entry.mood.ifBlank { "😐" }
            val moodX = (pageWidth - 60 - paintMood.measureText(moodEmoji)).toFloat()
            canvas.drawText(moodEmoji, moodX, yPos, paintMood)

            yPos += 28f

            // 2. Journal Title (if present)
            if (entry.title.isNotBlank()) {
                canvas.drawText(entry.title, 60f, yPos, paintEntryHeader)
                yPos += 22f
            }

            // 3. Tags Chips text
            if (tags.isNotEmpty()) {
                val tagsStr = tags.joinToString("   ") { "#${it.name}" }
                canvas.drawText(tagsStr, 60f, yPos, paintTags)
                yPos += 18f
            }

            // 4. Render top-aligned photos as custom vintage Polaroids below title
            if (images.isNotEmpty()) {
                yPos += 10f
                val imagesToShow = images.take(4) // Max 4 side-by-side
                val imgSize = 90f
                val spacing = 12f
                val totalImgWidth = (imagesToShow.size * imgSize) + ((imagesToShow.size - 1) * spacing)
                var xPos = 60f + (485f - totalImgWidth) / 2f

                imagesToShow.forEach { img ->
                    val bitmapFile = img.getResolvedFile(context)
                    if (bitmapFile.exists()) {
                        try {
                            // Safe downsampling to prevent OutOfMemoryError
                            val boundsOptions = BitmapFactory.Options().apply {
                                inJustDecodeBounds = true
                            }
                            BitmapFactory.decodeFile(bitmapFile.absolutePath, boundsOptions)

                            var sampleSize = 1
                            val targetSize = 250
                            if (boundsOptions.outWidth > targetSize || boundsOptions.outHeight > targetSize) {
                                val halfWidth = boundsOptions.outWidth / 2
                                val halfHeight = boundsOptions.outHeight / 2
                                while (halfWidth / sampleSize >= targetSize && halfHeight / sampleSize >= targetSize) {
                                    sampleSize *= 2
                                }
                            }

                            val decodeOptions = BitmapFactory.Options().apply {
                                inSampleSize = sampleSize
                            }
                            val rawBmp = BitmapFactory.decodeFile(bitmapFile.absolutePath, decodeOptions)
                            if (rawBmp != null) {
                                val squaredBmp = createSquareBitmap(rawBmp, 90)

                                val paintPolaroidBacking = Paint().apply {
                                    color = 0xFFFFFFFF.toInt()
                                    style = Paint.Style.FILL
                                }
                                val paintPolaroidShadow = Paint().apply {
                                    color = 0x11000000.toInt()
                                    style = Paint.Style.FILL
                                }
                                val paintPolaroidBorder = Paint().apply {
                                    color = 0xFFCCCCCC.toInt()
                                    style = Paint.Style.STROKE
                                    strokeWidth = 0.5f
                                }

                                // Draw shadow
                                canvas.drawRect(xPos - 3f + 1f, yPos - 3f + 1f, xPos + imgSize + 3f + 1f, yPos + imgSize + 15f + 1f, paintPolaroidShadow)
                                // Draw white backcard
                                canvas.drawRect(xPos - 3f, yPos - 3f, xPos + imgSize + 3f, yPos + imgSize + 15f, paintPolaroidBacking)
                                // Draw thin grey border
                                canvas.drawRect(xPos - 3f, yPos - 3f, xPos + imgSize + 3f, yPos + imgSize + 15f, paintPolaroidBorder)

                                // Draw image
                                canvas.drawBitmap(squaredBmp, xPos, yPos, null)

                                squaredBmp.recycle()
                                if (rawBmp != squaredBmp) {
                                    rawBmp.recycle()
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error rendering photo to PDF: ${e.message}", e)
                        }
                    } else {
                        Log.w(TAG, "Skipping missing file: ${img.imagePath}")
                    }
                    xPos += imgSize + spacing
                }
                yPos += imgSize + 25f
            }

            // Divider below title/photos header
            canvas.drawLine(40f, yPos, (pageWidth - 40).toFloat(), yPos, paintDivider)
            yPos += 20f

            // Helper to draw realistic lined paper background with vertical red margin
            fun drawLinedBackground(startY: Float) {
                var lineY = startY
                val endLimit = 746f
                while (lineY < endLimit) {
                    canvas.drawLine(40f, lineY, (pageWidth - 40).toFloat(), lineY, paintPaperLine)
                    lineY += 22f
                }
                canvas.drawLine(52f, startY - 10f, 52f, endLimit, paintRedMargin)
            }

            // Draw notebook lines on Page 1
            drawLinedBackground(yPos)

            // 5. Wrap & Render word wrapped body text sitting exactly on drawn paper lines
            val contentLines = wrapText(entry.content.ifBlank { "No text content written for this memory." }, (pageWidth - 110).toFloat(), paintContent)

            contentLines.forEach { line ->
                if (yPos > 740f) {
                    // Start continuation page
                    pdfDocument.finishPage(page)
                    pageNumber++

                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    drawChrome(isContinuation = true)

                    val continuationTitleY = 85f
                    canvas.drawText("${entry.date} (Continued)", 60f, continuationTitleY, paintSubtitle)
                    
                    yPos = 110f
                    drawLinedBackground(yPos)
                }

                // Draw text sitting beautifully exactly on top of notebook lines (with 4f baseline spacing)
                canvas.drawText(line, 60f, yPos - 4f, paintContent)
                yPos += 22f
            }

            // Wrap up page for current day
            pdfDocument.finishPage(page)
            pageNumber++
        }

        // Save binary PDF document to secure app-private storage, then copy to public Downloads
        return try {
            val cacheFile = File(context.cacheDir, "${exportName}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(cacheFile).use { fos ->
                pdfDocument.writeTo(fos)
            }
            Log.i(TAG, "PDF generated successfully in cache: ${cacheFile.absolutePath}")

            var savedToPublicFolder = false

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                // Modern Android 10+ Scoped Storage insertion via MediaStore.Downloads
                val resolver = context.contentResolver
                val contentValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "${exportName}_${System.currentTimeMillis()}.pdf")
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/LifeJournalPDFs")
                }
                val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    try {
                        resolver.openOutputStream(uri)?.use { output ->
                            cacheFile.inputStream().use { input ->
                                input.copyTo(output)
                            }
                        }
                        Log.i(TAG, "Copied generated PDF to MediaStore Downloads: ${uri.path}")
                        savedToPublicFolder = true
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to copy PDF to public MediaStore downloads: ${e.message}", e)
                    }
                }
            } else {
                // Android 9 and below direct File IO
                try {
                    val publicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "LifeJournalPDFs")
                    if (!publicDir.exists()) {
                        publicDir.mkdirs()
                    }
                    val publicFile = File(publicDir, "${exportName}_${System.currentTimeMillis()}.pdf")
                    cacheFile.inputStream().use { input ->
                        publicFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    Log.i(TAG, "Copied generated PDF to legacy public Downloads: ${publicFile.absolutePath}")
                    savedToPublicFolder = true
                } catch (e: Exception) {
                    Log.e(TAG, "Failed legacy copy to public Downloads folder: ${e.message}", e)
                }
            }

            // Fallback: If copy to public folders failed for some reason, we fall back to external documents folder
            if (!savedToPublicFolder) {
                val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "LifeJournalPDFs")
                if (!fallbackDir.exists()) {
                    fallbackDir.mkdirs()
                }
                val fallbackFile = File(fallbackDir, "${exportName}_${System.currentTimeMillis()}.pdf")
                cacheFile.inputStream().use { input ->
                    fallbackFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                Log.w(TAG, "Successfully copied PDF inside app-private fallback space: ${fallbackFile.absolutePath}")
                fallbackFile
            } else {
                cacheFile
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error writing PDF bytes to storage file: ${e.message}", e)
            null
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Line-wrapping algorithm to split long user strings to fit within page margins.
     */
    private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
        val lines = mutableListOf<String>()
        val paragraphSeparator = "\n"
        val paragraphs = text.split(paragraphSeparator)

        for (paragraph in paragraphs) {
            if (paragraph.isEmpty()) {
                lines.add("")
                continue
            }

            val words = paragraph.split(" ")
            var currentLine = StringBuilder()

            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "${currentLine} $word"
                val testWidth = paint.measureText(testLine)

                if (testWidth <= maxWidth) {
                    currentLine.append(if (currentLine.isEmpty()) word else " $word")
                } else {
                    lines.add(currentLine.toString())
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) {
                lines.add(currentLine.toString())
            }
        }
        return lines
    }

    /**
     * Crops visual imagery to consistent Polaroids.
     */
    private fun createSquareBitmap(srcBmp: Bitmap, size: Int): Bitmap {
        val width = srcBmp.width
        val height = srcBmp.height
        val dstBmp = if (width >= height) {
            Bitmap.createBitmap(
                srcBmp,
                width / 2 - height / 2,
                0,
                height,
                height
            )
        } else {
            Bitmap.createBitmap(
                srcBmp,
                0,
                height / 2 - width / 2,
                width,
                width
            )
        }
        val scaled = Bitmap.createScaledBitmap(dstBmp, size, size, true)
        if (dstBmp != srcBmp && dstBmp != scaled) {
            dstBmp.recycle()
        }
        return scaled
    }
}
