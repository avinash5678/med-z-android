package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

object EmergencyQrHelper {

    fun encodeQrBitMatrix(payload: String, sizePx: Int = 512): BitMatrix {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        return QRCodeWriter().encode(
            payload.ifBlank { "EMERGENCY MEDICAL ID" },
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )
    }

    fun emergencyCardSvg(payload: String): String = buildString {
        val matrix = encodeQrBitMatrix(payload, sizePx = 0)
        val width = matrix.width + 8
        append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $width ${width + 6}">""")
        append("""<rect width="100%" height="100%" fill="white"/>""")
        append("""<text x="50%" y="5" font-family="sans-serif" font-size="3" text-anchor="middle">Med Z Emergency ID</text>""")
        append("<path shape-rendering=\"crispEdges\" d=\"")
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) append("M${x + 4} ${y + 10}h1v1h-1z")
            }
        }
        append("\"/></svg>")
    }

    fun createQrBitmap(payload: String, sizePx: Int = 512): Bitmap {
        val matrix = encodeQrBitMatrix(payload, sizePx)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun renderWalletCardBitmap(
        data: EmergencyMedicalIdData,
        qrBitmap: Bitmap
    ): Bitmap {
        val cardW = 1080
        val cardH = 1520
        val out = Bitmap.createBitmap(cardW, cardH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Crisp off-white background
        canvas.drawColor(Color.parseColor("#FFFDFB"))

        // Red Emergency Header Bar
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D92D20")
        }
        canvas.drawRoundRect(RectF(36f, 36f, cardW - 36f, 240f), 36f, 36f, headerPaint)

        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFE4E1")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("EMERGENCY MEDICAL ID", 76f, 118f, headerTitlePaint)
        canvas.drawText("MED Z • OFFLINE WALLET CARD (${data.relationship.uppercase()})", 76f, 168f, headerSubPaint)

        // Blood Group Badge in Header
        val bloodLabel = data.bloodGroup.ifBlank { "—" }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(cardW - 240f, 76f, cardW - 70f, 198f), 26f, 26f, badgePaint)
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D92D20")
            textSize = 46f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(bloodLabel, cardW - 155f, 152f, badgeTextPaint)

        // Section Helper Paints
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 31f
        }
        val alertPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B42318")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var y = 304f
        canvas.drawText("PATIENT NAME & AGE / DOB", 64f, y, labelPaint)
        y += 46f
        val nameText = data.fullName.ifBlank { data.relationship }
        val ageSuffix = data.ageOrDob.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
        canvas.drawText("$nameText$ageSuffix", 64f, y, valuePaint)

        y += 60f
        canvas.drawText("KNOWN ALLERGIES", 64f, y, labelPaint)
        y += 42f
        y = drawWrappedText(canvas, data.allergies.ifBlank { "None listed" }, 64f, y, cardW - 128f, alertPaint, 2)

        y += 42f
        canvas.drawText("CHRONIC CONDITIONS", 64f, y, labelPaint)
        y += 40f
        y = drawWrappedText(canvas, data.chronicConditions.ifBlank { "None listed" }, 64f, y, cardW - 128f, bodyPaint, 2)

        y += 42f
        canvas.drawText("CURRENT ACTIVE MEDICATIONS", 64f, y, labelPaint)
        y += 40f
        y = drawWrappedText(canvas, data.activeMedications.ifBlank { "None listed" }, 64f, y, cardW - 128f, bodyPaint, 2)

        y += 42f
        canvas.drawText("EMERGENCY CONTACTS (ICE)", 64f, y, labelPaint)
        y += 40f
        val contactsText = EmergencyIdSerializer.formatContactsSummary(data.emergencyContacts)
            .ifBlank { "Not listed" }
        y = drawWrappedText(canvas, contactsText, 64f, y, cardW - 128f, valuePaint, 2)

        // Centered QR Block
        val qrSize = 420
        val qrLeft = (cardW - qrSize) / 2
        val qrTop = (y + 44f).toInt().coerceAtMost(cardH - qrSize - 130)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(
            RectF(qrLeft - 24f, qrTop - 24f, (qrLeft + qrSize + 24).toFloat(), (qrTop + qrSize + 24).toFloat()),
            28f,
            28f,
            borderPaint
        )
        canvas.drawBitmap(
            qrBitmap,
            null,
            Rect(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
            null
        )

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 25f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Scan QR with any smartphone camera — works completely offline",
            cardW / 2f,
            (qrTop + qrSize + 64).toFloat(),
            footerPaint
        )
        canvas.drawText(
            "For emergency reference only — keep details up to date.",
            cardW / 2f,
            (qrTop + qrSize + 102).toFloat(),
            footerPaint
        )
        return out
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        maxLines: Int
    ): Float {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return startY
        var y = startY
        var line = ""
        var lineCount = 0
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) <= maxWidth) {
                line = test
            } else {
                canvas.drawText(line, x, y, paint)
                lineCount++
                if (lineCount >= maxLines) return y + 8f
                y += paint.textSize + 10f
                line = word
            }
        }
        if (line.isNotEmpty() && lineCount < maxLines) {
            canvas.drawText(line, x, y, paint)
        }
        return y + 8f
    }

    fun saveCardToGallery(context: Context, bitmap: Bitmap, filePrefix: String): Result<Uri?> {
        return runCatching {
            val safeName = "MedZ_Emergency_ID_${filePrefix.replace(Regex("[^a-zA-Z0-9_]"), "_")}_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MedZ")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore image entry")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Could not open gallery output stream")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                // Zero-permission fallback on Android < 10 via FileProvider share/save chooser
                shareCardImage(context, bitmap, safeName)
                null
            }
        }
    }

    fun shareCardImage(context: Context, bitmap: Bitmap, fileName: String = "MedZ_Emergency_ID.png") {
        val dir = File(context.cacheDir, "emergency_cards").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Med Z Emergency Medical ID Card")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Save or Share Emergency ID Card"))
        }
    }

    fun printWalletCard(context: Context, bitmap: Bitmap, jobName: String = "Med Z Emergency Wallet Card") {
        printPage(context, jobName, "medz_emergency_card.pdf", null) { canvas ->
            val pageW = canvas.width.toFloat()
            val pageH = canvas.height.toFloat()
            val margin = 36f
            val scale = minOf(
                (pageW - margin * 2f) / bitmap.width.toFloat(),
                (pageH - margin * 2f) / bitmap.height.toFloat()
            )
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val left = (pageW - drawW) / 2f
            val top = (pageH - drawH) / 2f
            canvas.drawBitmap(
                bitmap,
                null,
                RectF(left, top, left + drawW, top + drawH),
                null
            )
        }
    }

    fun printVisitBrief(context: Context, text: String) {
        val attributes = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
        printPage(context, "Med Z Doctor Visit Brief", "medz_visit_brief.pdf", attributes) { canvas ->
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
            val width = canvas.width - 64
            val height = canvas.height - 64
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setLineSpacing(2f, 1f).build()
            val scale = minOf(1f, height.toFloat() / layout.height)
            canvas.translate(32f, 32f)
            canvas.scale(scale, scale)
            layout.draw(canvas)
        }
    }

    private fun printPage(
        context: Context,
        jobName: String,
        fileName: String,
        defaults: PrintAttributes?,
        draw: (Canvas) -> Unit
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            private var attributes: PrintAttributes? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                attributes = newAttributes
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(fileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val attrs = attributes ?: PrintAttributes.Builder().build()
                val pdfDoc = PrintedPdfDocument(context, attrs)
                try {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    val page = pdfDoc.startPage(0)
                    try {
                        draw(page.canvas)
                    } finally {
                        pdfDoc.finishPage(page)
                    }
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdfDoc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage)
                } finally {
                    pdfDoc.close()
                }
            }
        }
        printManager.print(jobName, adapter, defaults)
    }
}
