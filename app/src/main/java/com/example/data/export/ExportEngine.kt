package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.db.CustomerEntity
import com.example.data.db.InvoiceEntity
import com.example.data.db.InvoiceItemEntity
import com.example.data.repository.ReportTable
import com.example.domain.model.DecimalMath
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportEngine {
  private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

  private fun exportDir(context: Context): File {
    val dir = File(context.cacheDir, "exports")
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  fun exportReportToCsv(context: Context, table: ReportTable): File {
    val fileName = "${table.reportType.name.lowercase()}_${System.currentTimeMillis()}.csv"
    val file = File(exportDir(context), fileName)
    val sb = StringBuilder()
    sb.append(table.headers.joinToString(",") { escapeCsv(it) }).append("\n")
    for (row in table.rows) {
      sb.append(row.joinToString(",") { escapeCsv(it) }).append("\n")
    }
    sb.append("\n").append(escapeCsv(table.summaryFooter)).append("\n")
    file.writeText(sb.toString())
    return file
  }

  fun exportReportToPdf(context: Context, table: ReportTable, dateRangeLabel: String): File {
    val fileName = "${table.reportType.name.lowercase()}_${System.currentTimeMillis()}.pdf"
    val file = File(exportDir(context), fileName)

    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create() // A4 Landscape
    val page = pdf.startPage(pageInfo)
    val canvas = page.canvas

    val titlePaint =
      Paint().apply {
        color = Color.parseColor("#0F172A")
        textSize = 16f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subPaint =
      Paint().apply {
        color = Color.parseColor("#475569")
        textSize = 10f
      }
    val headerPaint =
      Paint().apply {
        color = Color.WHITE
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val headerBgPaint =
      Paint().apply {
        color = Color.parseColor("#0F172A")
      }
    val cellPaint =
      Paint().apply {
        color = Color.parseColor("#1E293B")
        textSize = 9f
      }
    val linePaint =
      Paint().apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 1f
      }

    canvas.drawText("FactoryFlow ERP — ${table.reportType.title}", 32f, 38f, titlePaint)
    canvas.drawText("Period: $dateRangeLabel | Generated: ${dateFormat.format(Date())}", 32f, 54f, subPaint)

    val startX = 32f
    val tableWidth = 778f
    val colWidth = tableWidth / table.headers.size.coerceAtLeast(1)
    var y = 74f

    // Header row
    canvas.drawRect(startX, y, startX + tableWidth, y + 22f, headerBgPaint)
    table.headers.forEachIndexed { idx, h ->
      canvas.drawText(h.take(18), startX + idx * colWidth + 4f, y + 15f, headerPaint)
    }
    y += 24f

    // Data rows (first page cap for concise printable export)
    for (row in table.rows.take(22)) {
      row.forEachIndexed { idx, cell ->
        canvas.drawText(cell.take(22), startX + idx * colWidth + 4f, y + 13f, cellPaint)
      }
      y += 18f
      canvas.drawLine(startX, y, startX + tableWidth, y, linePaint)
      y += 2f
    }

    y += 16f
    canvas.drawText(table.summaryFooter, startX, y, titlePaint.apply { textSize = 11f })
    pdf.finishPage(page)

    FileOutputStream(file).use { out -> pdf.writeTo(out) }
    pdf.close()
    return file
  }

  fun exportGstInvoicePdf(
    context: Context,
    factoryName: String,
    invoice: InvoiceEntity,
    customer: CustomerEntity,
    items: List<InvoiceItemEntity>,
    paidAmountPaise: Long,
  ): File {
    val safeInv = invoice.invoiceNumber.replace("/", "_")
    val file = File(exportDir(context), "TaxInvoice_$safeInv.pdf")

    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Portrait
    val page = pdf.startPage(pageInfo)
    val canvas = page.canvas

    val boldPaint =
      Paint().apply {
        color = Color.parseColor("#0F172A")
        textSize = 15f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val labelPaint =
      Paint().apply {
        color = Color.parseColor("#475569")
        textSize = 10f
      }
    val bodyPaint =
      Paint().apply {
        color = Color.parseColor("#0F172A")
        textSize = 10.5f
      }
    val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
    val headerTxt =
      Paint().apply {
        color = Color.WHITE
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val borderPaint =
      Paint().apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 1f
      }

    var y = 42f
    canvas.drawText("TAX INVOICE (GST)", 36f, y, boldPaint)
    canvas.drawText("Invoice #: ${invoice.invoiceNumber}", 360f, y, boldPaint.apply { textSize = 12f })
    y += 18f
    canvas.drawText(factoryName, 36f, y, boldPaint.apply { textSize = 12f })
    canvas.drawText("Date: ${dateFormat.format(Date(invoice.invoiceDate))}", 360f, y, bodyPaint)
    y += 15f
    canvas.drawText("Supplier GSTIN: ${invoice.supplierGstin} (${invoice.supplierState})", 36f, y, labelPaint)
    canvas.drawText("FY: ${invoice.financialYear} | Status: ${invoice.status.label}", 360f, y, labelPaint)

    y += 22f
    canvas.drawLine(36f, y, 559f, y, borderPaint)
    y += 16f
    canvas.drawText("BILL TO / PLACE OF SUPPLY", 36f, y, labelPaint)
    y += 14f
    canvas.drawText(customer.name, 36f, y, boldPaint.apply { textSize = 11f })
    y += 14f
    canvas.drawText("Customer GSTIN: ${customer.gstin} | Place of Supply: ${invoice.placeOfSupplyState}", 36f, y, bodyPaint)
    y += 14f
    canvas.drawText("Address: ${customer.address}", 36f, y, labelPaint)

    y += 22f
    canvas.drawRect(36f, y, 559f, y + 22f, headerBg)
    canvas.drawText("Item", 42f, y + 15f, headerTxt)
    canvas.drawText("HSN", 200f, y + 15f, headerTxt)
    canvas.drawText("Qty", 265f, y + 15f, headerTxt)
    canvas.drawText("Rate", 315f, y + 15f, headerTxt)
    canvas.drawText("Taxable", 385f, y + 15f, headerTxt)
    canvas.drawText("GST", 455f, y + 15f, headerTxt)
    canvas.drawText("Total", 505f, y + 15f, headerTxt)
    y += 24f

    for (item in items) {
      val taxTotal = item.cgstPaise + item.sgstPaise + item.igstPaise
      canvas.drawText(item.productName.take(24), 42f, y + 14f, bodyPaint)
      canvas.drawText(item.hsnCode, 200f, y + 14f, bodyPaint)
      canvas.drawText(DecimalMath.formatQty(item.quantity), 265f, y + 14f, bodyPaint)
      canvas.drawText(DecimalMath.formatPaise(item.unitPricePaise), 315f, y + 14f, bodyPaint)
      canvas.drawText(DecimalMath.formatPaise(item.taxableAmountPaise), 385f, y + 14f, bodyPaint)
      canvas.drawText(DecimalMath.formatPaise(taxTotal), 455f, y + 14f, bodyPaint)
      canvas.drawText(DecimalMath.formatPaise(item.lineTotalPaise), 505f, y + 14f, bodyPaint)
      y += 22f
      canvas.drawLine(36f, y, 559f, y, borderPaint)
    }

    y += 24f
    canvas.drawText("Taxable Value: ${DecimalMath.formatPaise(invoice.taxableAmountPaise)}", 340f, y, bodyPaint)
    y += 16f
    if (invoice.igstPaise > 0) {
      canvas.drawText("IGST (5.0%): ${DecimalMath.formatPaise(invoice.igstPaise)}", 340f, y, bodyPaint)
      y += 16f
    } else {
      canvas.drawText("CGST (2.5%): ${DecimalMath.formatPaise(invoice.cgstPaise)}", 340f, y, bodyPaint)
      y += 16f
      canvas.drawText("SGST (2.5%): ${DecimalMath.formatPaise(invoice.sgstPaise)}", 340f, y, bodyPaint)
      y += 16f
    }
    canvas.drawText("Invoice Total: ${DecimalMath.formatPaise(invoice.totalAmountPaise)}", 340f, y, boldPaint.apply { textSize = 12f })
    y += 18f
    canvas.drawText("Paid: ${DecimalMath.formatPaise(paidAmountPaise)} | Balance Due: ${DecimalMath.formatPaise(invoice.totalAmountPaise - paidAmountPaise)}", 340f, y, labelPaint)

    y += 38f
    canvas.drawText("Note: Generated by FactoryFlow Prototype ERP for educational benchmark evaluation.", 36f, y, labelPaint)

    pdf.finishPage(page)
    FileOutputStream(file).use { out -> pdf.writeTo(out) }
    pdf.close()
    return file
  }

  fun shareFile(context: Context, file: File, mimeType: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, title))
  }
}

private fun escapeCsv(value: String): String {
  val escaped = value.replace("\"", "\"\"")
  return "\"$escaped\""
}
