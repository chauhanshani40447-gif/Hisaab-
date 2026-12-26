package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentMethodEntity
import com.example.data.local.SubcategoryEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Handles real exports (PDF, OpenXML Excel .xlsx, RFC-4180 CSV, JSON backup),
 * Android PrintManager printing, and zero-permission receipt image storage.
 */
object ExportManager {

    fun copyReceiptToInternalStorage(context: Context, sourceUri: Uri): String? {
        return try {
            val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
            val ext = context.contentResolver.getType(sourceUri)?.substringAfterLast('/')?.take(4) ?: "jpg"
            val destFile = File(receiptsDir, "receipt_${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun generateCsvBytes(
        expenses: List<ExpenseEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        subcategoryMap: Map<Long, SubcategoryEntity>,
        paymentMap: Map<Long, PaymentMethodEntity>,
        currencyCode: String
    ): ByteArray {
        val sb = StringBuilder()
        sb.appendLine("Date,Time,Title,Category,Subcategory,Payment Method,Amount ($currencyCode),Notes")
        for (e in expenses.sortedByDescending { it.dateKey }) {
            val date = DateUtils.formatDisplayDate(e.dateKey)
            val time = DateUtils.formatTime(e.timeHour, e.timeMinute)
            val cat = categoryMap[e.categoryId]?.name.orEmpty()
            val sub = e.subcategoryId?.let { subcategoryMap[it]?.name }.orEmpty()
            val pm = paymentMap[e.paymentMethodId]?.name.orEmpty()
            sb.append(csvEscape(date)).append(',')
            sb.append(csvEscape(time)).append(',')
            sb.append(csvEscape(e.title)).append(',')
            sb.append(csvEscape(cat)).append(',')
            sb.append(csvEscape(sub)).append(',')
            sb.append(csvEscape(pm)).append(',')
            sb.append(String.format(java.util.Locale.US, "%.2f", e.amount)).append(',')
            sb.appendLine(csvEscape(e.notes))
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    /** Generates a real OpenXML .xlsx spreadsheet that opens natively in Excel and Google Sheets. */
    fun generateXlsxBytes(
        reportTitle: String,
        expenses: List<ExpenseEntity>,
        categories: List<CategoryEntity>,
        subcategoryMap: Map<Long, SubcategoryEntity>,
        paymentMap: Map<Long, PaymentMethodEntity>,
        currencyCode: String
    ): ByteArray {
        val catMap = categories.associateBy { it.id }
        val sorted = expenses.sortedByDescending { it.dateKey }
        val breakdown = ExpenseCalculator.categoryBreakdown(sorted, categories)
        val total = ExpenseCalculator.sumExpenses(sorted)

        val rowsSheet1 = mutableListOf<List<Any>>()
        rowsSheet1.add(listOf("Date", "Time", "Title", "Category", "Subcategory", "Payment Method", "Amount ($currencyCode)", "Notes"))
        for (e in sorted) {
            rowsSheet1.add(
                listOf(
                    DateUtils.formatDisplayDate(e.dateKey),
                    DateUtils.formatTime(e.timeHour, e.timeMinute),
                    e.title,
                    catMap[e.categoryId]?.name.orEmpty(),
                    e.subcategoryId?.let { subcategoryMap[it]?.name }.orEmpty(),
                    paymentMap[e.paymentMethodId]?.name.orEmpty(),
                    e.amount,
                    e.notes
                )
            )
        }
        rowsSheet1.add(listOf("", "", "TOTAL", "", "", "", total, "${sorted.size} transactions"))

        val rowsSheet2 = mutableListOf<List<Any>>()
        rowsSheet2.add(listOf(reportTitle, "", ""))
        rowsSheet2.add(listOf("Category", "Transactions", "Total ($currencyCode)", "Share (%)"))
        for (b in breakdown) {
            rowsSheet2.add(listOf(b.category.name, b.count.toDouble(), b.total, b.sharePercent))
        }
        rowsSheet2.add(listOf("GRAND TOTAL", sorted.size.toDouble(), total, 100.0))

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(CONTENT_TYPES_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(ROOT_RELS_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(WORKBOOK_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(WORKBOOK_RELS_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write(STYLES_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(buildWorksheetXml(rowsSheet1).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet2.xml"))
            zip.write(buildWorksheetXml(rowsSheet2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun buildWorksheetXml(rows: List<List<Any>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            sb.append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${columnLetter(cIdx)}$rNum"
                val styleIdx = if (rIdx == 0) 1 else 0
                if (cell is Number) {
                    sb.append("""<c r="$ref" s="$styleIdx"><v>${cell.toDouble()}</v></c>""")
                } else {
                    sb.append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t>${xmlEscape(cell.toString())}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        } while (n >= 0)
        return sb.reverse().toString()
    }

    private fun xmlEscape(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    /** Generates a branded multi-page PDF expense report using Android PdfDocument. */
    fun generatePdfBytes(
        reportTitle: String,
        subtitle: String,
        userName: String,
        expenses: List<ExpenseEntity>,
        categories: List<CategoryEntity>,
        paymentMap: Map<Long, PaymentMethodEntity>,
        currencyCode: String
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 36f
        val catMap = categories.associateBy { it.id }
        val sorted = expenses.sortedByDescending { it.dateKey }
        val breakdown = ExpenseCalculator.categoryBreakdown(sorted, categories)
        val total = ExpenseCalculator.sumExpenses(sorted)

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F2942") }
        val emeraldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E9F6E") }
        val lightBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2942")
            textSize = 13f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            isFakeBoldText = true
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.5f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2942")
            textSize = 9.5f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas

        // Header Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, navyPaint)
        canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, emeraldPaint)
        canvas.drawText("HisabBook", margin, 38f, titlePaint)
        canvas.drawText(reportTitle, margin, 58f, subPaint)
        canvas.drawText("$subtitle  ·  Account: $userName", margin, 74f, subPaint)
        val generatedPaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Generated ${DateUtils.formatTimestamp(System.currentTimeMillis())}", pageWidth - margin, 74f, generatedPaint)

        // KPI Summary Cards
        var y = 114f
        val cardGap = 12f
        val cardW = (pageWidth - margin * 2 - cardGap * 2) / 3f
        drawPdfKpi(canvas, margin, y, cardW, "TOTAL EXPENSES", CurrencyFormatter.format(total, currencyCode), lightBgPaint, mutedPaint, headingPaint)
        drawPdfKpi(canvas, margin + cardW + cardGap, y, cardW, "TRANSACTIONS", sorted.size.toString(), lightBgPaint, mutedPaint, headingPaint)
        val avg = if (sorted.isNotEmpty()) total / sorted.size else 0.0
        drawPdfKpi(canvas, margin + (cardW + cardGap) * 2, y, cardW, "AVERAGE EXPENSE", CurrencyFormatter.format(avg, currencyCode), lightBgPaint, mutedPaint, headingPaint)
        y += 66f

        // Category Summary
        if (breakdown.isNotEmpty()) {
            canvas.drawText("Category Summary", margin, y, headingPaint)
            y += 14f
            for (b in breakdown.take(8)) {
                if (y > pageHeight - 60f) break
                canvas.drawText("${b.category.name} (${b.count})", margin, y, bodyPaint)
                val rightStr = "${CurrencyFormatter.format(b.total, currencyCode)}  (${b.sharePercent.toInt()}%)"
                canvas.drawText(rightStr, pageWidth - margin, y, amountPaint)
                y += 14f
            }
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 18f
        }

        // Transactions Table
        fun drawTableHeader() {
            canvas.drawRect(margin, y - 12f, pageWidth - margin, y + 6f, navyPaint)
            val hp = Paint(bodyPaint).apply { color = Color.WHITE; isFakeBoldText = true }
            canvas.drawText("Date", margin + 6f, y, hp)
            canvas.drawText("Title", margin + 84f, y, hp)
            canvas.drawText("Category", margin + 275f, y, hp)
            canvas.drawText("Payment", margin + 375f, y, hp)
            val hpRight = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Amount", pageWidth - margin - 6f, y, hpRight)
            y += 18f
        }

        canvas.drawText("Transaction Details", margin, y, headingPaint)
        y += 18f
        drawTableHeader()

        sorted.forEachIndexed { idx, e ->
            if (y > pageHeight - 48f) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 44f
                drawTableHeader()
            }
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y - 11f, pageWidth - margin, y + 5f, lightBgPaint)
            }
            canvas.drawText(DateUtils.formatDisplayDate(e.dateKey), margin + 6f, y, mutedPaint)
            canvas.drawText(e.title.take(30), margin + 84f, y, boldBodyPaint)
            canvas.drawText((catMap[e.categoryId]?.name ?: "Other").take(15), margin + 275f, y, mutedPaint)
            canvas.drawText((paymentMap[e.paymentMethodId]?.name ?: "Other").take(12), margin + 375f, y, mutedPaint)
            canvas.drawText(CurrencyFormatter.format(e.amount, currencyCode), pageWidth - margin - 6f, y, amountPaint)
            y += 16f
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private fun drawPdfKpi(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        label: String,
        value: String,
        bg: Paint,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawRoundRect(RectF(x, y, x + w, y + 48f), 8f, 8f, bg)
        canvas.drawText(label, x + 10f, y + 18f, labelPaint)
        canvas.drawText(value.take(18), x + 10f, y + 37f, valuePaint)
    }

    fun printPdfReport(context: Context, jobName: String, pdfBytes: ByteArray) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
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
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    destination?.let { fd ->
                        FileOutputStream(fd.fileDescriptor).use { out ->
                            out.write(pdfBytes)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun shareBytes(context: Context, fileName: String, mimeType: String, bytes: ByteArray) {
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, fileName)
        FileOutputStream(outFile).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share $fileName"))
    }

    fun writeToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out: OutputStream ->
            out.write(bytes)
        } ?: error("Unable to open destination file.")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: error("Unable to read selected file.")
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Transactions" sheetId="1" r:id="rId1"/>
    <sheet name="Category Summary" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F2942"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
}
