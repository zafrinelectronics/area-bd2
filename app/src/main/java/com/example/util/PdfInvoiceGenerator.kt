package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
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
import android.provider.MediaStore
import android.widget.Toast
import com.example.data.model.Sale
import com.example.data.model.ShopSettings
import com.example.viewmodel.InventoryViewModel
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfInvoiceGenerator {

    private const val PAGE_WIDTH = 595 // A4 standard width in points
    private const val PAGE_HEIGHT = 842 // A4 standard height in points

    /**
     * Builds an in-memory Android PdfDocument for the given Sale invoice
     */
    fun createPdfDocument(context: Context, sale: Sale, shopSettings: ShopSettings, invoiceItems: List<Sale> = listOf(sale)): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        drawInvoiceCanvas(context, canvas, sale, shopSettings)
        document.finishPage(page)

        if (invoiceItems.size > 1) {
            invoiceItems.chunked(12).forEachIndexed { pageIndex, items ->
                val itemPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 2).create()
                val itemPage = document.startPage(itemPageInfo)
                drawItemizedPage(itemPage.canvas, sale, items, pageIndex + 1)
                document.finishPage(itemPage)
            }
        }
        return document
    }

    private fun drawItemizedPage(canvas: Canvas, sale: Sale, items: List<Sale>, continuation: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)
        paint.color = Color.parseColor("#0284C7")
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 10f, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 17f
        paint.color = Color.parseColor("#0F172A")
        canvas.drawText("Invoice Items - #${sale.invoiceNumber}", PAGE_WIDTH / 2f, 58f, paint)
        paint.textSize = 9.35f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#64748B")
        canvas.drawText("Customer: ${sale.customerName}    Phone: ${sale.customerPhone}    Page $continuation", PAGE_WIDTH / 2f, 80f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 9.35f
        paint.color = Color.parseColor("#0284C7")
        canvas.drawText("No.", 42f, 116f, paint)
        canvas.drawText("Product / IMEI", 76f, 116f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Sale Price", (PAGE_WIDTH - 42).toFloat(), 116f, paint)
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawLine(40f, 124f, (PAGE_WIDTH - 40).toFloat(), 124f, paint)
        var y = 150f
        items.forEachIndexed { index, item ->
            paint.textAlign = Paint.Align.LEFT
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 8.925f
            paint.color = Color.parseColor("#0F172A")
            canvas.drawText("${(continuation - 1) * 12 + index + 1}.", 42f, y, paint)
            val productLine = item.productDetails.take(58)
            canvas.drawText(productLine, 76f, y, paint)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = 7.65f
            paint.color = Color.parseColor("#475569")
            canvas.drawText("IMEI: ${item.imei}", 76f, y + 15f, paint)
            if (item.batteryHealth.isNotBlank() || item.boxCondition.isNotBlank()) {
                canvas.drawText(listOf(item.batteryHealth, item.boxCondition).filter { it.isNotBlank() }.joinToString("  |  "), 76f, y + 28f, paint)
            }
            paint.textAlign = Paint.Align.RIGHT
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 8.925f
            paint.color = Color.parseColor("#0F172A")
            canvas.drawText("৳ ${InventoryViewModel.formatBdt(item.salePrice)}", (PAGE_WIDTH - 42).toFloat(), y, paint)
            paint.color = Color.parseColor("#E2E8F0")
            canvas.drawLine(40f, y + 38f, (PAGE_WIDTH - 40).toFloat(), y + 38f, paint)
            y += 52f
        }
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 10.2f
        paint.color = Color.parseColor("#0F172A")
        canvas.drawText("Invoice Total: ৳ ${InventoryViewModel.formatBdt(sale.salePrice)}", (PAGE_WIDTH - 42).toFloat(), 800f, paint)
    }
    private fun drawInvoiceCanvas(context: Context, canvas: Canvas, sale: Sale, shopSettings: ShopSettings) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dateFormat = SimpleDateFormat("dd MMMM, yyyy - hh:mm a", if (shopSettings.appLanguage == "EN") Locale.US else Locale("bn", "BD"))
        val dateString = dateFormat.format(Date(sale.soldAt))

        // Background canvas fill (pure white)
        canvas.drawColor(Color.WHITE)

        // Top decorative accent header band
        paint.color = Color.parseColor("#0284C7")
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 10f, paint)

        // Draw Shop Logo prominently at the top of the invoice / warranty card
        try {
            val logoDrawable = androidx.core.content.ContextCompat.getDrawable(context, com.example.R.drawable.shop_logo)
            if (logoDrawable != null) {
                val logoW = 84
                val logoH = 46
                val left = (PAGE_WIDTH - logoW) / 2
                val top = 18
                logoDrawable.setBounds(left, top, left + logoW, top + logoH)
                logoDrawable.draw(canvas)
            }
        } catch (_: Exception) {}

        // Shop Branding Header
        paint.color = Color.parseColor("#0F172A")
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 17.85f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(shopSettings.shopName, (PAGE_WIDTH / 2).toFloat(), 82f, paint)

        // Tagline
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 8.5f
        paint.color = Color.parseColor("#475569")
        canvas.drawText(shopSettings.shopTagline, (PAGE_WIDTH / 2).toFloat(), 98f, paint)

        // Shop Contact info
        paint.textSize = 7.65f
        paint.color = Color.parseColor("#64748B")
        val contactLine = "${shopSettings.shopAddress}  |  মোবাইল: ${shopSettings.shopPhone}"
        canvas.drawText(contactLine, (PAGE_WIDTH / 2).toFloat(), 112f, paint)

        // Invoice Meta Info (Title badge "ক্যাশ মেমো ও ওয়ারেন্টি কার্ড" removed as requested)
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.parseColor("#1E293B")
        paint.textSize = 8.925f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("ইনভয়েস নং: #${sale.invoiceNumber}", 40f, 136f, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#475569")
        canvas.drawText("তারিখ: $dateString", (PAGE_WIDTH - 40).toFloat(), 136f, paint)

        // Horizontal Separator
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawLine(40f, 146f, (PAGE_WIDTH - 40).toFloat(), 146f, paint)

        // Light blue rounded box covering customer, product, pricing and payment details
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#EFF6FF")
        canvas.drawRoundRect(40f, 154f, (PAGE_WIDTH - 40).toFloat(), 460f, 10f, 10f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#BFDBFE")
        canvas.drawRoundRect(40f, 154f, (PAGE_WIDTH - 40).toFloat(), 460f, 10f, 10f, paint)

        paint.style = Paint.Style.FILL
        // Customer Details
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.parseColor("#0284C7")
        paint.textSize = 11.9f
        canvas.drawText("ক্রেতার তথ্য / Customer Info", 56f, 176f, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#1E293B")
        paint.textSize = 11.9f
        canvas.drawText("নাম: ${sale.customerName}", 56f, 202f, paint)
        canvas.drawText("মোবাইল: ${sale.customerPhone}", 56f, 226f, paint)
        if (sale.customerAddress.isNotBlank()) {
            paint.textAlign = Paint.Align.RIGHT
            val addressText = "ঠিকানা: ${sale.customerAddress}"
            val truncatedAddress = if (addressText.length > 40) addressText.take(37) + "..." else addressText
            canvas.drawText(truncatedAddress, (PAGE_WIDTH - 56).toFloat(), 226f, paint)
            paint.textAlign = Paint.Align.LEFT
        }

        // Section Divider
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawLine(56f, 242f, (PAGE_WIDTH - 56).toFloat(), 242f, paint)

        // Product Details Section (No tinted box behind - clean white background)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.parseColor("#0284C7")
        paint.textSize = 11.9f
        canvas.drawText("পণ্যের বিবরণ / Device Details", 56f, 264f, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 11.9f
        canvas.drawText(sale.productDetails, 56f, 288f, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#334155")
        paint.textSize = 11.9f
        canvas.drawText("ডিভাইস (IMEI): ${sale.imei}", 56f, 312f, paint)

        val extraSpecs = StringBuilder()
        if (sale.batteryHealth.isNotBlank()) extraSpecs.append("ব্যাটারি: ${sale.batteryHealth}   ")
        if (sale.boxCondition.isNotBlank()) extraSpecs.append("বক্স: ${sale.boxCondition}")
        if (extraSpecs.isNotEmpty()) {
            canvas.drawText(extraSpecs.toString(), 56f, 336f, paint)
        }

        // Section Divider
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawLine(56f, 352f, (PAGE_WIDTH - 56).toFloat(), 352f, paint)

        // Pricing & Payment Details (No tinted box behind - clean white background)
        paint.textSize = 11.9f

        // Row 1: Sale Price
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#1E293B")
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("মোট বিক্রয় মূল্য:", 56f, 376f, paint)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("৳  ${InventoryViewModel.formatBdt(sale.salePrice)}", (PAGE_WIDTH - 56).toFloat(), 376f, paint)

        // Row 2: Paid Amount
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("পরিশোধিত টাকা:", 56f, 400f, paint)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.parseColor("#16A34A")
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("৳  ${InventoryViewModel.formatBdt(sale.paidAmount)}", (PAGE_WIDTH - 56).toFloat(), 400f, paint)

        // Row 3: Due Amount
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = if (sale.dueAmount > 0) Color.parseColor("#DC2626") else Color.parseColor("#16A34A")
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("বকেয়া / বাকি:", 56f, 424f, paint)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("৳  ${InventoryViewModel.formatBdt(sale.dueAmount)}", (PAGE_WIDTH - 56).toFloat(), 424f, paint)

        // Row 4: Payment Method
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#64748B")
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("পেমেন্ট মেথড: ${sale.paymentMethod}", 56f, 448f, paint)

        // Large, bold and wrapped warranty policy so every condition is easy to read.
        val policyLeft = 54f
        val policyRight = (PAGE_WIDTH - 54).toFloat()
        val policyWidth = policyRight - policyLeft
        val policyLines = mutableListOf<String>()

        fun addWrappedPolicy(number: Int, value: String) {
            val words = value.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            var line = "$number."
            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > policyWidth && line.isNotEmpty()) {
                    policyLines.add(line)
                    line = "   $word"
                } else {
                    line = candidate
                }
            }
            if (line.isNotBlank()) policyLines.add(line)
        }

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 9.35f
        addWrappedPolicy(1, shopSettings.warrantyReplacement)
        addWrappedPolicy(2, shopSettings.warrantyService)
        addWrappedPolicy(3, shopSettings.warrantyExchangeDeduction)

        val policyStartY = 514f
        val policyLineHeight = 14f
        // Match the bottom inner padding to the visible top padding above the warranty heading.
        val policyBottomPadding = paint.fontMetrics.descent + 11f
        val policyBoxBottom = policyStartY + (policyLines.size - 1).coerceAtLeast(0) * policyLineHeight + policyBottomPadding

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#FEFCE8")
        canvas.drawRoundRect(40f, 470f, (PAGE_WIDTH - 40).toFloat(), policyBoxBottom, 10f, 10f, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#FEF08A")
        canvas.drawRoundRect(40f, 470f, (PAGE_WIDTH - 40).toFloat(), policyBoxBottom, 10f, 10f, paint)

        paint.style = Paint.Style.FILL
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.parseColor("#A16207")
        paint.textSize = 9.35f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("ওয়ারেন্টি ও গ্যারান্টি নীতিমালা / Warranty Policy", 54f, 491f, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.parseColor("#451A03")
        paint.textSize = 9.35f
        var policyY = policyStartY
        policyLines.forEach { line ->
            canvas.drawText(line, policyLeft, policyY, paint)
            policyY += policyLineHeight
        }

        // Keep special notes outside the yellow warranty box so the box ends at item 3.
        val noteY = policyBoxBottom + 16f
        if (sale.remarks.isNotBlank()) {
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            paint.color = Color.parseColor("#78350F")
            paint.textSize = 9.35f
            canvas.drawText("বিশেষ নোট: ${sale.remarks}", 40f, noteY, paint)
        }

        // Bottom Disclaimers & Signatures
        val disclaimerY = if (sale.remarks.isNotBlank()) noteY + 18f else policyBoxBottom + 20f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 7.225f
        canvas.drawText("* বিক্রিত মাল ফেরত নেওয়া হয় না। ওয়ারেন্টির জন্য মূল ক্যাশমেমো সংরক্ষণ বাধ্যতামূলক।", 40f, disclaimerY, paint)
        canvas.drawText("* ${shopSettings.shopName} এর সাথে থাকার জন্য ধন্যবাদ!", 40f, disclaimerY + 14f, paint)

        // Center QR Code with Equal Signatures on both sides (কিউ আর কোড বরাবর দু'পাশে সমান থাকবে)
        val qrSize = 60
        val qrLeft = (PAGE_WIDTH - qrSize) / 2
        val qrTop = (disclaimerY + 28f).toInt()
        try {
            val qrDrawable = androidx.core.content.ContextCompat.getDrawable(context, com.example.R.drawable.shop_qr_code)
            if (qrDrawable != null) {
                qrDrawable.setBounds(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
                qrDrawable.draw(canvas)
            }
        } catch (_: Exception) {}

        // Signature lines (সমান দৈর্ঘ্য ১৪০ পয়েন্ট এবং সমান উচ্চতা)
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#94A3B8")
        val sigLineY = qrTop + 68f
        val leftLineStart = 54f
        val leftLineEnd = 194f
        val rightLineStart = (PAGE_WIDTH - 194).toFloat()
        val rightLineEnd = (PAGE_WIDTH - 54).toFloat()

        canvas.drawLine(leftLineStart, sigLineY, leftLineEnd, sigLineY, paint)
        canvas.drawLine(rightLineStart, sigLineY, rightLineEnd, sigLineY, paint)

        // Equal Signature Labels below the lines
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 8.075f
        paint.color = Color.parseColor("#334155")
        val textY = sigLineY + 16f
        val leftCenter = (leftLineStart + leftLineEnd) / 2
        val rightCenter = (rightLineStart + rightLineEnd) / 2
        canvas.drawText("ক্রেতার স্বাক্ষর", leftCenter, textY, paint)
        canvas.drawText("কর্তৃপক্ষের স্বাক্ষর", rightCenter, textY, paint)

        // Footer brand tagline
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 7.225f
        paint.color = Color.parseColor("#94A3B8")
        canvas.drawText("${shopSettings.shopName} • ${shopSettings.shopTagline}", (PAGE_WIDTH / 2).toFloat(), sigLineY + 46f, paint)
    }
    /**
     * Saves the PDF to user's device Downloads directory and offers immediate viewing.
     */
    fun savePdfToDownloads(context: Context, sale: Sale, shopSettings: ShopSettings, invoiceItems: List<Sale> = listOf(sale)): Uri? {
        val pdfDocument = createPdfDocument(context, sale, shopSettings, invoiceItems)
        val fileName = "${shopSettings.shopName.replace(" ", "_")}_Invoice_${sale.invoiceNumber}.pdf"
        var savedUri: Uri? = null

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    val outputStream: OutputStream? = resolver.openOutputStream(uri)
                    outputStream?.use { stream ->
                        pdfDocument.writeTo(stream)
                    }
                    savedUri = uri
                }
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetFile = File(downloadsDir, fileName)
                FileOutputStream(targetFile).use { stream ->
                    pdfDocument.writeTo(stream)
                }
                savedUri = Uri.fromFile(targetFile)
            }

            Toast.makeText(context, "ইনভয়েস PDF সফলভাবে ডাউনলোড হয়েছে: $fileName", Toast.LENGTH_LONG).show()

            // Offer viewing intent if valid URI
            savedUri?.let { uri ->
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                try {
                    context.startActivity(Intent.createChooser(viewIntent, "PDF ওপেন করুন"))
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Toast.makeText(context, "PDF সেভ করতে সমস্যা হয়েছে: ${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            pdfDocument.close()
        }

        return savedUri
    }

    /**
     * Opens Android's standard system Print dialog to print directly to Wi-Fi/Bluetooth printer or Save as PDF.
     */
    fun printInvoice(context: Context, sale: Sale, shopSettings: ShopSettings, invoiceItems: List<Sale> = listOf(sale)) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "প্রিন্ট সার্ভিস পাওয়া যায়নি।", Toast.LENGTH_SHORT).show()
            return
        }

        val printAdapter = object : PrintDocumentAdapter() {
            private var printedPdf: PdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }

                val info = PrintDocumentInfo.Builder("Invoice_${sale.invoiceNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1 + if (invoiceItems.size > 1) invoiceItems.chunked(12).size else 0)
                    .build()

                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }

                try {
                    val pdf = createPdfDocument(context, sale, shopSettings, invoiceItems)
                    printedPdf = pdf
                    val outputStream = FileOutputStream(destination?.fileDescriptor)
                    pdf.writeTo(outputStream)
                    outputStream.close()
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }

            override fun onFinish() {
                super.onFinish()
                printedPdf?.close()
                printedPdf = null
            }
        }

        val printJobName = "${shopSettings.shopName.replace(" ", "_")}_Memo_${sale.invoiceNumber}"
        val printAttributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

        printManager.print(printJobName, printAdapter, printAttributes)
    }
}
