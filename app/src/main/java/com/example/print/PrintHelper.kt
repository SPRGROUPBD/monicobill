package com.example.print

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.model.CleaningBill
import com.example.model.DeliveryBill
import com.example.model.DinnerBill
import com.example.model.HsabBill
import com.example.model.IouItem
import com.example.model.LunchBill
import com.example.model.TopSheetReport
import com.example.util.Formatters
import java.io.FileOutputStream
import java.io.IOException

/**
 * Generates crisp vector A4 printable documents / PDFs directly via Android's native
 * [PdfDocument] and [PrintManager] APIs — avoiding Chromium WebView overhead and
 * preventing renderer process crashes on emulators and low-memory devices.
 */
object PrintHelper {
  private const val ADDRESS = "0004-01, Dr Anowarul Korim Sarok, Kanabiler More, Jugiya, Kushtia-7000"

  // ISO A4 in PostScript points (72 dpi)
  private const val A4_PORTRAIT_W = 595
  private const val A4_PORTRAIT_H = 842
  private const val A4_LANDSCAPE_W = 842
  private const val A4_LANDSCAPE_H = 595
  private const val MARGIN = 28f

  private data class Col(val title: String, val weight: Float, val align: Paint.Align = Paint.Align.LEFT)

  private data class PageSpec(
    val title: String,
    val subtitle: String,
    val depotLine: String,
    val metaRows: List<List<String>>,
    val columns: List<Col>,
    val rows: List<List<String>>,
    val footerRow: List<String>?,
    val summaryLines: List<String>,
    val signatures: List<String>,
  )

  private fun printPages(
    context: Context,
    jobName: String,
    pages: List<PageSpec>,
    landscape: Boolean = false,
  ) {
    if (pages.isEmpty()) return
    val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val pageW = if (landscape) A4_LANDSCAPE_W else A4_PORTRAIT_W
    val pageH = if (landscape) A4_LANDSCAPE_H else A4_PORTRAIT_H

    val adapter = object : PrintDocumentAdapter() {
      override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
      ) {
        if (cancellationSignal?.isCanceled == true) {
          callback.onLayoutCancelled()
          return
        }
        val info = PrintDocumentInfo.Builder("$jobName.pdf")
          .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
          .setPageCount(pages.size)
          .build()
        callback.onLayoutFinished(info, true)
      }

      override fun onWrite(
        pageRanges: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
      ) {
        val pdf = PdfDocument()
        try {
          pages.forEachIndexed { index, spec ->
            if (cancellationSignal?.isCanceled == true) {
              pdf.close()
              callback.onWriteCancelled()
              return
            }
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
            val page = pdf.startPage(pageInfo)
            drawPage(page.canvas, pageW.toFloat(), pageH.toFloat(), spec)
            pdf.finishPage(page)
          }
          FileOutputStream(destination.fileDescriptor).use { out ->
            pdf.writeTo(out)
          }
          callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: IOException) {
          callback.onWriteFailed(e.message ?: "Failed to generate PDF")
        } finally {
          pdf.close()
        }
      }
    }

    val mediaSize = if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4
    val attrs = PrintAttributes.Builder()
      .setMediaSize(mediaSize)
      .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
      .build()
    pm.print(jobName, adapter, attrs)
  }

  private fun drawPage(canvas: Canvas, pageW: Float, pageH: Float, spec: PageSpec) {
    val contentW = pageW - MARGIN * 2f
    var y = MARGIN + 16f

    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      strokeWidth = 0.7f
      style = Paint.Style.STROKE
    }
    val heavyLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      strokeWidth = 1.6f
    }
    val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(240, 244, 248)
      style = Paint.Style.FILL
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 15f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 11f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val smallCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.DKGRAY
      textSize = 8f
      textAlign = Paint.Align.CENTER
    }
    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 8.2f
    }
    val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 8.2f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // Document Header
    val centerX = pageW / 2f
    canvas.drawText(spec.title, centerX, y, titlePaint)
    y += 14f
    canvas.drawText(spec.subtitle, centerX, y, subPaint)
    y += 12f
    canvas.drawText(spec.depotLine, centerX, y, subPaint.apply { textSize = 9.5f })
    y += 10f
    canvas.drawText(ADDRESS, centerX, y, smallCenterPaint)
    y += 6f
    canvas.drawLine(MARGIN, y, pageW - MARGIN, y, heavyLinePaint)
    y += 8f

    // Metadata Table
    val metaRowH = 17f
    spec.metaRows.forEach { cells ->
      val colW = contentW / cells.size.coerceAtLeast(1)
      cells.forEachIndexed { ci, text ->
        val x = MARGIN + ci * colW
        canvas.drawRect(x, y, x + colW, y + metaRowH, linePaint)
        val clipped = fitText(text, colW - 8f, cellPaint)
        canvas.drawText(clipped, x + 4f, y + 11.5f, cellPaint)
      }
      y += metaRowH
    }
    y += 10f

    // Main Table
    val totalWeight = spec.columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
    val colWidths = spec.columns.map { (it.weight / totalWeight) * contentW }
    val headerH = 20f
    val rowH = 16.5f

    // Table Header
    canvas.drawRect(MARGIN, y, pageW - MARGIN, y + headerH, headerBgPaint)
    var curX = MARGIN
    spec.columns.forEachIndexed { ci, col ->
      val w = colWidths[ci]
      canvas.drawRect(curX, y, curX + w, y + headerH, linePaint)
      drawAlignedText(canvas, fitText(col.title, w - 6f, cellBoldPaint), curX, w, y + 13f, col.align, cellBoldPaint)
      curX += w
    }
    y += headerH

    // Table Body (stop cleanly above footer/signatures area)
    val maxTableY = pageH - MARGIN - 110f
    for (row in spec.rows) {
      if (y + rowH > maxTableY) break
      curX = MARGIN
      spec.columns.forEachIndexed { ci, col ->
        val w = colWidths[ci]
        canvas.drawRect(curX, y, curX + w, y + rowH, linePaint)
        val value = row.getOrNull(ci).orEmpty()
        drawAlignedText(canvas, fitText(value, w - 6f, cellPaint), curX, w, y + 11.5f, col.align, cellPaint)
        curX += w
      }
      y += rowH
    }

    // Table Footer Row
    spec.footerRow?.let { footer ->
      canvas.drawRect(MARGIN, y, pageW - MARGIN, y + headerH, headerBgPaint)
      curX = MARGIN
      spec.columns.forEachIndexed { ci, col ->
        val w = colWidths[ci]
        canvas.drawRect(curX, y, curX + w, y + headerH, linePaint)
        val value = footer.getOrNull(ci).orEmpty()
        drawAlignedText(canvas, fitText(value, w - 6f, cellBoldPaint), curX, w, y + 13f, col.align, cellBoldPaint)
        curX += w
      }
      y += headerH
    }

    y += 10f

    // Summary Box (In Words, Cost %, Remarks)
    if (spec.summaryLines.isNotEmpty()) {
      val boxH = spec.summaryLines.size * 14f + 10f
      canvas.drawRect(MARGIN, y, pageW - MARGIN, y + boxH, linePaint)
      var sy = y + 14f
      spec.summaryLines.forEach { line ->
        canvas.drawText(fitText(line, contentW - 12f, cellBoldPaint), MARGIN + 6f, sy, cellBoldPaint)
        sy += 14f
      }
      y += boxH
    }

    // Signatures at Bottom
    if (spec.signatures.isNotEmpty()) {
      val sigY = (pageH - MARGIN - 18f).coerceAtLeast(y + 52f)
      val slotW = contentW / spec.signatures.size
      val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
      }
      spec.signatures.forEachIndexed { idx, label ->
        val x0 = MARGIN + idx * slotW + 10f
        val x1 = MARGIN + (idx + 1) * slotW - 10f
        val cx = (x0 + x1) / 2f
        canvas.drawLine(x0, sigY - 12f, x1, sigY - 12f, linePaint)
        val lines = label.split("\n")
        lines.forEachIndexed { li, txt ->
          canvas.drawText(fitText(txt, (x1 - x0), sigPaint), cx, sigY + li * 10f, sigPaint)
        }
      }
    }
  }

  private fun drawAlignedText(
    canvas: Canvas,
    text: String,
    colX: Float,
    colW: Float,
    baselineY: Float,
    align: Paint.Align,
    paint: Paint,
  ) {
    paint.textAlign = align
    val x = when (align) {
      Paint.Align.LEFT -> colX + 3f
      Paint.Align.CENTER -> colX + colW / 2f
      Paint.Align.RIGHT -> colX + colW - 3f
    }
    canvas.drawText(text, x, baselineY, paint)
  }

  private fun fitText(text: String, maxWidth: Float, paint: Paint): String {
    if (maxWidth <= 0f) return ""
    if (paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    var end = text.length
    while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
      end--
    }
    return if (end > 0) text.substring(0, end) + ellipsis else ""
  }

  private fun deliveryPageSpec(b: DeliveryBill): PageSpec {
    val tAmt = b.expenses.sumOf { it.amount }
    val tDa = b.expenses.sumOf { it.da }
    val tGross = b.expenses.sumOf { it.gross }
    val tDed = b.expenses.sumOf { it.deduction }
    val tNet = b.expenses.sumOf { it.net }
    val costPct = if (b.invoiceVal > 0) String.format("%.2f%%", (b.totalAmount / b.invoiceVal) * 100.0) else "0%"

    return PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Delivery Expense Bill",
      depotLine = "${b.depot} Depot",
      metaRows = listOf(
        listOf("DA: ${b.daName}", "Designation: Delivery Assistant", "Depot: ${b.depot}"),
        listOf("Dep: ${Formatters.fmtDateShort(b.depDate)}", "Ret: ${Formatters.fmtDateShort(b.retDate)}", "Bill Date: ${Formatters.fmtDateShort(b.submitDate)}"),
        listOf("Route: ${b.route}", "MPO: ${b.mpo}"),
        listOf("Summary: ${b.summaryNo}", "TP Sales: ${Formatters.fmtMoney(b.invoiceVal)}", "Return: ${Formatters.fmtMoney(b.returnVal)}"),
        listOf("Sold: ${Formatters.fmtMoney(b.soldVal)}", "Inv Qty: ${b.invoiceQty}", "Bundle Qty: ${b.bundleQty}"),
      ),
      columns = listOf(
        Col("Date", 1.1f),
        Col("From", 1.4f),
        Col("To", 1.4f),
        Col("Mode", 1.0f),
        Col("Amount", 1.0f, Paint.Align.RIGHT),
        Col("DA", 0.8f, Paint.Align.RIGHT),
        Col("Total", 1.0f, Paint.Align.RIGHT),
        Col("Ded.", 0.8f, Paint.Align.RIGHT),
        Col("Net", 1.0f, Paint.Align.RIGHT),
      ),
      rows = b.expenses.map { ex ->
        listOf(
          Formatters.fmtDateShort(ex.date),
          ex.from,
          ex.to,
          ex.mode,
          Formatters.fmtMoney(ex.amount),
          Formatters.fmtMoney(ex.da),
          Formatters.fmtMoney(ex.gross),
          if (ex.deduction > 0) Formatters.fmtMoney(ex.deduction) else "",
          Formatters.fmtMoney(ex.net),
        )
      },
      footerRow = listOf(
        "Total", "", "", "",
        Formatters.fmtMoney(tAmt),
        Formatters.fmtMoney(tDa),
        Formatters.fmtMoney(tGross),
        Formatters.fmtMoney(tDed),
        Formatters.fmtMoney(tNet),
      ),
      summaryLines = listOf(
        "In Words: ${Formatters.takaInWords(b.totalAmount)}   |   Cost %: $costPct",
        "Remarks: ${b.remarks.ifBlank { "-" }}",
      ),
      signatures = listOf(
        "${b.daName}\nPrepared By",
        "${b.checkedBy}\nChecked By DIC",
        "${b.recheckedBy.ifBlank { b.approvedBy }}\nRechecked RSM",
        " \nApproved By",
      ),
    )
  }

  fun printDeliveryBill(context: Context, bill: DeliveryBill) {
    printPages(context, "DeliveryBill_${bill.daName}_${bill.effectiveDate}", listOf(deliveryPageSpec(bill)))
  }

  fun printDeliveryBatch(context: Context, bills: List<DeliveryBill>) {
    if (bills.isEmpty()) return
    printPages(context, "ApprovedBills_Batch_${bills.size}", bills.map(::deliveryPageSpec))
  }

  fun printBillSummary(context: Context, daName: String, monthLabel: String, bills: List<DeliveryBill>) {
    var tSales = 0.0; var tTaka = 0.0; var tDa = 0.0; var tNet = 0.0
    val rows = bills.mapIndexed { idx, b ->
      val netSales = if (b.soldVal > 0) b.soldVal else b.invoiceVal - b.returnVal
      val sumDa = b.expenses.sumOf { it.da }
      val taka = b.totalAmount - sumDa
      val pct = if (netSales > 0) String.format("%.2f%%", (b.totalAmount / netSales) * 100.0) else "0.00%"
      tSales += netSales; tTaka += taka; tDa += sumDa; tNet += b.totalAmount
      listOf(
        (idx + 1).toString(),
        Formatters.fmtDateShort(b.effectiveDate),
        b.route,
        "Delivery",
        Formatters.fmtMoney(netSales),
        Formatters.fmtMoney(taka),
        Formatters.fmtMoney(sumDa),
        Formatters.fmtMoney(b.totalAmount),
        pct,
      )
    }
    val totalPct = if (tSales > 0) String.format("%.2f%%", (tNet / tSales) * 100.0) else "0.00%"
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Travels Allowance Bill Summary",
      depotLine = "Kushtia Depot",
      metaRows = listOf(listOf("DA: $daName", "Designation: Delivery Assistant", "Month: $monthLabel")),
      columns = listOf(
        Col("Sl", 0.5f, Paint.Align.CENTER),
        Col("Date", 1.1f),
        Col("Territory", 2.0f),
        Col("Type", 0.9f),
        Col("TP Sales", 1.2f, Paint.Align.RIGHT),
        Col("Taka", 1.0f, Paint.Align.RIGHT),
        Col("DA", 0.8f, Paint.Align.RIGHT),
        Col("Net Amt", 1.1f, Paint.Align.RIGHT),
        Col("Cost %", 0.8f, Paint.Align.RIGHT),
      ),
      rows = rows,
      footerRow = listOf("", "", "Grand Total", "", Formatters.fmtMoney(tSales), Formatters.fmtMoney(tTaka), Formatters.fmtMoney(tDa), Formatters.fmtMoney(tNet), totalPct),
      summaryLines = listOf("In Words: ${Formatters.takaInWords(tNet)}   |   Cost %: $totalPct"),
      signatures = listOf("Prepared DIC", "Delivery Assistant", "RSM / Sr.RSM", "Approved by Accounts"),
    )
    printPages(context, "BillSummary_${daName}_$monthLabel", listOf(spec))
  }

  fun printIouRegister(context: Context, periodLabel: String, filterInfo: String, items: List<IouItem>) {
    var tS = 0.0; var tR = 0.0; var tSo = 0.0; var tQ = 0; var tB = 0; var tT = 0.0
    val rows = items.mapIndexed { i, it ->
      val sold = if (it.soldVal > 0) it.soldVal else it.sales - it.returnVal
      tS += it.sales; tR += it.returnVal; tSo += sold; tQ += it.qty; tB += it.bundleQty; tT += it.effectiveAmount
      listOf(
        (i + 1).toString(),
        Formatters.fmtDateShort(it.date),
        it.daName,
        it.type,
        it.territory,
        it.summary,
        Formatters.fmtMoney(it.sales),
        Formatters.fmtMoney(it.returnVal),
        Formatters.fmtMoney(sold),
        it.qty.toString(),
        it.bundleQty.toString(),
        Formatters.fmtMoney(it.effectiveAmount),
        "${it.percent}%",
        it.remarks,
      )
    }
    val pct = if (tSo > 0) String.format("%.2f%%", (tT / tSo) * 100.0) else "0%"
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "IOU Register",
      depotLine = "Kushtia Depot",
      metaRows = listOf(listOf("Period: $periodLabel", "Filter: $filterInfo", "Entries: ${items.size}")),
      columns = listOf(
        Col("#", 0.4f, Paint.Align.CENTER),
        Col("Date", 1.0f),
        Col("DA", 1.5f),
        Col("Type", 1.0f, Paint.Align.CENTER),
        Col("Territory", 1.4f),
        Col("Sum", 0.8f, Paint.Align.CENTER),
        Col("TP Sales", 1.1f, Paint.Align.RIGHT),
        Col("Ret", 0.9f, Paint.Align.RIGHT),
        Col("Sold", 1.1f, Paint.Align.RIGHT),
        Col("Inv", 0.5f, Paint.Align.CENTER),
        Col("Bund", 0.5f, Paint.Align.CENTER),
        Col("Taka", 1.0f, Paint.Align.RIGHT),
        Col("%", 0.6f, Paint.Align.RIGHT),
        Col("Remarks", 1.2f),
      ),
      rows = rows,
      footerRow = listOf("", "", "Total", "", "", "", Formatters.fmtMoney(tS), Formatters.fmtMoney(tR), Formatters.fmtMoney(tSo), tQ.toString(), tB.toString(), Formatters.fmtMoney(tT), pct, ""),
      summaryLines = emptyList(),
      signatures = listOf("Prepared By", "Checked By DIC"),
    )
    printPages(context, "IOU_Register_$periodLabel", listOf(spec), landscape = true)
  }

  fun printTopSheet(context: Context, r: TopSheetReport) {
    val rows = r.details.entries.sortedBy { it.key }.mapIndexed { i, (da, amt) ->
      listOf((i + 1).toString(), r.monthLabel, da, Formatters.fmtMoney(amt))
    }
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Travels Allowance Bill Summary — Month Wise Top Sheet",
      depotLine = "Kushtia Depot",
      metaRows = listOf(listOf("Report ID: ${r.reportId}", "Month: ${r.monthLabel}", "Generated By: ${r.generatedBy}")),
      columns = listOf(
        Col("Sl", 0.6f, Paint.Align.CENTER),
        Col("Month", 1.5f),
        Col("DA Name", 3.2f),
        Col("Net Amount (Tk)", 1.5f, Paint.Align.RIGHT),
      ),
      rows = rows,
      footerRow = listOf("", "", "TOTAL", Formatters.fmtMoney(r.grandTotal)),
      summaryLines = listOf(
        "Total TP Sales: ${Formatters.fmtMoney(r.sales)}   |   Delivery Cost %: ${String.format("%.2f%%", r.costPercent)}",
        "In Words: ${Formatters.takaInWords(r.grandTotal)}",
      ),
      signatures = listOf("Prepared By DIC", "Rechecked RSM/Sr.RSM", "Approved By Accounts"),
    )
    printPages(context, "TopSheet_${r.reportId}", listOf(spec))
  }

  fun printLunchBill(context: Context, b: LunchBill) {
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Lunch Bill",
      depotLine = "Kushtia Depot",
      metaRows = listOf(
        listOf("Name: ${b.name}", "Bill Month: ${b.month}"),
        listOf("Department: Distribution", "Bill Date: ${Formatters.fmtDateDisplay(b.date)}"),
      ),
      columns = listOf(
        Col("Month", 1.3f, Paint.Align.CENTER),
        Col("Total", 0.7f, Paint.Align.CENTER),
        Col("Friday", 0.7f, Paint.Align.CENTER),
        Col("Govt Hol.", 0.8f, Paint.Align.CENTER),
        Col("Others", 0.7f, Paint.Align.CENTER),
        Col("Leave", 0.7f, Paint.Align.CENTER),
        Col("Working", 0.8f, Paint.Align.CENTER),
        Col("Rate", 0.8f, Paint.Align.RIGHT),
        Col("Amount (Tk)", 1.1f, Paint.Align.RIGHT),
        Col("Remarks", 1.4f),
      ),
      rows = listOf(
        listOf(
          b.month,
          b.totalDays.toString(),
          b.friday.toString(),
          b.govtHoliday.toString(),
          b.othersHoliday.toString(),
          if (b.leave == 0) "" else b.leave.toString(),
          b.working.toString(),
          Formatters.fmtWhole(b.rate),
          Formatters.fmtMoney(b.amount),
          b.remarks,
        ),
      ),
      footerRow = listOf("", "", "", "", "", "", "Total =", "", Formatters.fmtMoney(b.amount), ""),
      summaryLines = listOf("In Words: ${Formatters.takaInWords(b.amount)}"),
      signatures = listOf("Prepared By", "Checked By RSM", "Approved By"),
    )
    printPages(context, "LunchBill_${b.name}_${b.month}", listOf(spec), landscape = true)
  }

  fun printCleaningBill(context: Context, b: CleaningBill) {
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Office Cleaning Bill",
      depotLine = "Kushtia Depot",
      metaRows = listOf(
        listOf("Name: ${b.name}", "Bill No: ${b.billNo}"),
        listOf("Designation: ${b.designation}", "Bill Date: ${Formatters.fmtDateDisplay(b.date)}"),
        listOf("Department: Distribution", "Month: ${b.month}"),
      ),
      columns = listOf(
        Col("Particular", 3.0f),
        Col("Amount (Tk)", 1.2f, Paint.Align.RIGHT),
        Col("Remarks", 2.0f),
      ),
      rows = listOf(listOf("Office Cleaning Bill", Formatters.fmtMoney(b.amount), b.remarks)),
      footerRow = listOf("Total =", Formatters.fmtMoney(b.amount), ""),
      summaryLines = listOf("In Words: ${Formatters.takaInWords(b.amount)}"),
      signatures = listOf("Prepared By", "Checked By RSM", "Approved By"),
    )
    printPages(context, "CleaningBill_${b.billNo}", listOf(spec))
  }

  fun printDinnerBill(context: Context, b: DinnerBill) {
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Dinner Bill",
      depotLine = "Kushtia Depot",
      metaRows = listOf(
        listOf("Name: ${b.name}", "Bill Date: ${Formatters.fmtDateDisplay(b.date)}"),
        listOf("Location / Venue: ${b.location}"),
        listOf("Purpose: ${b.purpose.ifBlank { "-" }}"),
      ),
      columns = listOf(
        Col("#", 0.5f, Paint.Align.CENTER),
        Col("No of Persons", 1.2f, Paint.Align.CENTER),
        Col("Per Person Cost (Tk)", 1.5f, Paint.Align.RIGHT),
        Col("Total Amount (Tk)", 1.5f, Paint.Align.RIGHT),
        Col("Remarks", 1.6f),
      ),
      rows = listOf(listOf("1", Formatters.fmtWhole(b.persons), Formatters.fmtMoney(b.cost), Formatters.fmtMoney(b.total), b.remarks.ifBlank { "-" })),
      footerRow = listOf("", "", "Grand Total:", Formatters.fmtMoney(b.total), ""),
      summaryLines = listOf("In Words: ${Formatters.takaInWords(b.total)}"),
      signatures = listOf("Prepared By", "Checked By RSM", "Approved By"),
    )
    printPages(context, "DinnerBill_${b.name}_${b.date}", listOf(spec))
  }

  fun printHsabBill(context: Context, b: HsabBill) {
    val spec = PageSpec(
      title = "MONICO PHARMA LTD",
      subtitle = "Holiday Duty Allowance Bill",
      depotLine = "Kushtia Depot",
      metaRows = listOf(
        listOf("Employee: ${b.name}", "Bill No: ${b.billNo}", "Bill Date: ${Formatters.fmtDateDisplay(b.date)}"),
        listOf("Designation: ${b.designation}", "Dept: ${b.department}", "Month: ${b.month}"),
      ),
      columns = listOf(
        Col("SL", 0.5f, Paint.Align.CENTER),
        Col("Holiday Date", 1.2f, Paint.Align.CENTER),
        Col("Holiday Name", 1.8f),
        Col("Working History", 2.0f),
        Col("Daily Allow.", 1.0f, Paint.Align.RIGHT),
        Col("Day", 0.6f, Paint.Align.CENTER),
        Col("Total (Tk)", 1.1f, Paint.Align.RIGHT),
      ),
      rows = b.rows.mapIndexed { i, r ->
        listOf(
          (i + 1).toString(),
          Formatters.fmtDateDisplay(r.date),
          r.holidayName,
          r.history,
          Formatters.fmtMoney(r.rate),
          Formatters.fmtWhole(r.days),
          Formatters.fmtMoney(r.total),
        )
      },
      footerRow = listOf("", "", "", "", "", "Total", Formatters.fmtMoney(b.total)),
      summaryLines = listOf("In Words: ${Formatters.takaInWords(b.total)}"),
      signatures = listOf("Prepared By", "Checked By", "Approved By", "Payment By"),
    )
    printPages(context, "HSAB_${b.billNo}", listOf(spec))
  }
}
