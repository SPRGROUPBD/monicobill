package com.example.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.model.AttConfig
import com.example.model.AttDayRecord
import com.example.model.AttHoliday
import com.example.model.AttStaffUser
import com.example.model.CleaningBill
import com.example.model.DccForm
import com.example.model.DeliveryBill
import com.example.model.DinnerBill
import com.example.model.DmgChallan
import com.example.model.HonDoctor
import com.example.model.HonMpo
import com.example.model.HonPayOrder
import com.example.model.HonSalesAlloc
import com.example.model.HonSalesEntry
import com.example.model.HonSettings
import com.example.model.HsabBill
import com.example.model.IouItem
import com.example.model.LunchBill
import com.example.model.TopSheetReport
import com.example.util.Formatters
import com.example.util.ModuleMath
import java.io.FileOutputStream
import java.io.IOException

/**
 * Generates crisp vector A4 printable documents / PDFs directly via Android's native
 * [PdfDocument] and [PrintManager] APIs — avoiding Chromium WebView overhead and
 * preventing renderer process crashes on emulators and low-memory devices.
 */
object PrintHelper {
  private const val DEFAULT_COMPANY = "Monico Pharma Ltd"
  private const val DEFAULT_DEPOT = "Kushtia"
  private const val DEFAULT_ADDRESS = "04-01, Dr Anowarul Korim Sarok, Kanabiler More, Jugiya, Kushtia-7000"

  data class PrintBrand(
    val companyName: String = DEFAULT_COMPANY,
    val companyAddress: String = DEFAULT_ADDRESS,
    val companyPhone: String = "",
    val companyLogo: String = "",
    val depotName: String = DEFAULT_DEPOT,
    val depotAddress: String = DEFAULT_ADDRESS,
    val depotPhone: String = "",
  ) {
    val displayTitle: String get() = companyName.ifBlank { DEFAULT_COMPANY }.uppercase()
    val displayDepot: String get() = depotName.ifBlank { DEFAULT_DEPOT }
    val displayAddress: String get() = depotAddress.ifBlank { companyAddress }.ifBlank { DEFAULT_ADDRESS }
    val displayPhone: String get() = depotPhone.ifBlank { companyPhone }
  }

  @Volatile
  private var activeBrand: PrintBrand = PrintBrand()

  @Volatile
  private var cachedLogoKey: String = ""

  @Volatile
  private var cachedLogoBitmap: Bitmap? = null

  fun setActiveBrand(brand: PrintBrand) {
    activeBrand = brand
    if (brand.companyLogo != cachedLogoKey) {
      cachedLogoKey = brand.companyLogo
      cachedLogoBitmap = decodeLogoDataUrl(brand.companyLogo)
    }
  }

  private fun decodeLogoDataUrl(dataUrl: String): Bitmap? {
    val raw = dataUrl.trim()
    if (!raw.startsWith("data:image", ignoreCase = true)) return null
    val comma = raw.indexOf(',')
    if (comma < 0 || comma + 1 >= raw.length) return null
    return runCatching {
      val bytes = Base64.decode(raw.substring(comma + 1), Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
  }

  private fun addressLine(): String {
    val b = activeBrand
    return if (b.displayPhone.isNotBlank()) "${b.displayAddress}  |  Phone: ${b.displayPhone}"
    else b.displayAddress
  }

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
    val signatureBitmaps: Map<Int, Bitmap> = emptyMap(),
    val shadedCols: Set<Int> = emptySet(),
    val imageColIndex: Int = -1,
    val rowImages: Map<Int, Bitmap> = emptyMap(),
    val rowGroupSize: Int = 1,
    val rowSpanCols: Set<Int> = emptySet(),
    val compactTable: Boolean = false,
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

    // Document Header (with optional Company Logo)
    val logo = cachedLogoBitmap
    val headerTop = MARGIN + 2f
    if (logo != null && !logo.isRecycled) {
      val maxH = 42f
      val aspect = (logo.width.toFloat() / logo.height.coerceAtLeast(1).toFloat()).coerceIn(0.4f, 2.5f)
      val drawW = (maxH * aspect).coerceAtMost(56f)
      val drawH = drawW / aspect
      val dst = RectF(MARGIN, headerTop + (maxH - drawH) / 2f, MARGIN + drawW, headerTop + (maxH + drawH) / 2f)
      canvas.drawBitmap(logo, null, dst, null)
    }
    val centerX = pageW / 2f
    canvas.drawText(spec.title, centerX, y, titlePaint)
    y += 14f
    canvas.drawText(spec.subtitle, centerX, y, subPaint)
    y += 12f
    canvas.drawText(spec.depotLine, centerX, y, subPaint.apply { textSize = 9.5f })
    y += 10f
    canvas.drawText(fitText(addressLine(), contentW - if (logo != null) 120f else 12f, smallCenterPaint), centerX, y, smallCenterPaint)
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
    val headerH = if (spec.compactTable) 18f else 20f
    val rowH = if (spec.compactTable) 14.5f else 16.5f
    val cellPad = if (spec.compactTable) 2f else 6f
    val tblCellPaint = if (spec.compactTable) Paint(cellPaint).apply { textSize = 5.4f } else cellPaint
    val tblBoldPaint = if (spec.compactTable) Paint(cellBoldPaint).apply { textSize = 5.6f } else cellBoldPaint
    val shadedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(238, 238, 238)
      style = Paint.Style.FILL
    }
    val groupLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(100, 116, 139)
      strokeWidth = 1.1f
      style = Paint.Style.STROKE
    }

    // Table Header
    canvas.drawRect(MARGIN, y, pageW - MARGIN, y + headerH, headerBgPaint)
    var curX = MARGIN
    spec.columns.forEachIndexed { ci, col ->
      val w = colWidths[ci]
      if (ci in spec.shadedCols) {
        canvas.drawRect(curX, y, curX + w, y + headerH, shadedBgPaint)
      }
      canvas.drawRect(curX, y, curX + w, y + headerH, linePaint)
      drawAlignedText(
        canvas,
        fitText(col.title, w - cellPad, tblBoldPaint),
        curX,
        w,
        y + if (spec.compactTable) 11.5f else 13f,
        col.align,
        tblBoldPaint,
      )
      curX += w
    }
    y += headerH

    // Table Body (stop cleanly above footer/signatures area)
    val maxTableY = pageH - MARGIN - 102f
    val gSize = spec.rowGroupSize.coerceAtLeast(1)
    val hasSpans = gSize > 1 && spec.rowSpanCols.isNotEmpty()
    var rIdx = 0
    while (rIdx < spec.rows.size) {
      val groupCount = (spec.rows.size - rIdx).coerceAtMost(gSize)
      val neededH = if (hasSpans) rowH * groupCount else rowH
      if (y + neededH > maxTableY) break
      val groupTop = y
      for (gi in 0 until groupCount) {
        val row = spec.rows[rIdx + gi]
        curX = MARGIN
        spec.columns.forEachIndexed { ci, col ->
          val w = colWidths[ci]
          val isSpanCol = hasSpans && ci in spec.rowSpanCols
          if (isSpanCol) {
            if (gi == 0) {
              val spanH = rowH * groupCount
              if (ci in spec.shadedCols) canvas.drawRect(curX, groupTop, curX + w, groupTop + spanH, shadedBgPaint)
              canvas.drawRect(curX, groupTop, curX + w, groupTop + spanH, linePaint)
              val bmp = if (ci == spec.imageColIndex) spec.rowImages[rIdx / gSize] else null
              if (bmp != null && !bmp.isRecycled) {
                val maxDim = (spanH - 6f).coerceAtMost(w - 4f).coerceAtLeast(10f)
                val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 1.6f)
                val dw = if (aspect >= 1f) maxDim else maxDim * aspect
                val dh = if (aspect >= 1f) maxDim / aspect else maxDim
                val dst = RectF(curX + (w - dw) / 2f, groupTop + (spanH - dh) / 2f, curX + (w + dw) / 2f, groupTop + (spanH + dh) / 2f)
                canvas.drawBitmap(bmp, null, dst, null)
              } else {
                val value = row.getOrNull(ci).orEmpty()
                val midBase = groupTop + spanH / 2f + (tblCellPaint.textSize * 0.35f)
                drawAlignedText(canvas, fitText(value, w - cellPad, tblBoldPaint), curX, w, midBase, col.align, tblBoldPaint)
              }
            }
          } else {
            if (ci in spec.shadedCols) {
              canvas.drawRect(curX, y, curX + w, y + rowH, shadedBgPaint)
            }
            canvas.drawRect(curX, y, curX + w, y + rowH, linePaint)
            val bmp = if (ci == spec.imageColIndex) spec.rowImages[rIdx + gi] else null
            if (bmp != null && !bmp.isRecycled) {
              val maxDim = (rowH - 4f).coerceAtMost(w - 4f).coerceAtLeast(8f)
              val dst = RectF(curX + (w - maxDim) / 2f, y + (rowH - maxDim) / 2f, curX + (w + maxDim) / 2f, y + (rowH + maxDim) / 2f)
              canvas.drawBitmap(bmp, null, dst, null)
            } else {
              val value = row.getOrNull(ci).orEmpty()
              val usePaint = if (spec.compactTable && gi == groupCount - 1 && gSize > 1) tblBoldPaint else tblCellPaint
              drawAlignedText(
                canvas,
                fitText(value, w - cellPad, usePaint),
                curX,
                w,
                y + if (spec.compactTable) 9.8f else 11.5f,
                col.align,
                usePaint,
              )
            }
          }
          curX += w
        }
        y += rowH
      }
      if (hasSpans) {
        canvas.drawLine(MARGIN, y, pageW - MARGIN, y, groupLinePaint)
      }
      rIdx += groupCount
    }

    // Table Footer Row
    spec.footerRow?.let { footer ->
      canvas.drawRect(MARGIN, y, pageW - MARGIN, y + headerH, headerBgPaint)
      curX = MARGIN
      spec.columns.forEachIndexed { ci, col ->
        val w = colWidths[ci]
        if (ci in spec.shadedCols) {
          canvas.drawRect(curX, y, curX + w, y + headerH, shadedBgPaint)
        }
        canvas.drawRect(curX, y, curX + w, y + headerH, linePaint)
        val value = footer.getOrNull(ci).orEmpty()
        drawAlignedText(
          canvas,
          fitText(value, w - cellPad, tblBoldPaint),
          curX,
          w,
          y + if (spec.compactTable) 11.5f else 13f,
          col.align,
          tblBoldPaint,
        )
        curX += w
      }
      y += headerH
    }

    y += 8f

    // Summary Box (In Words, Cost %, Remarks, Rule Notes)
    if (spec.summaryLines.isNotEmpty()) {
      val lineStep = if (spec.compactTable) 11.5f else 14f
      val boxH = spec.summaryLines.size * lineStep + 9f
      val sumPaint = if (spec.compactTable) Paint(cellBoldPaint).apply { textSize = 6.8f } else cellBoldPaint
      canvas.drawRect(MARGIN, y, pageW - MARGIN, y + boxH, linePaint)
      var sy = y + lineStep + 1f
      spec.summaryLines.forEach { line ->
        canvas.drawText(fitText(line, contentW - 12f, sumPaint), MARGIN + 6f, sy, sumPaint)
        sy += lineStep
      }
      y += boxH
    }

    // Signatures at Bottom (with optional DIC/RSM signature bitmaps)
    if (spec.signatures.isNotEmpty()) {
      val sigY = (pageH - MARGIN - 18f).coerceAtLeast(y + 52f)
      val slotW = contentW / spec.signatures.size
      val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 8.2f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
      }
      spec.signatures.forEachIndexed { idx, label ->
        val x0 = MARGIN + idx * slotW + 10f
        val x1 = MARGIN + (idx + 1) * slotW - 10f
        val cx = (x0 + x1) / 2f
        spec.signatureBitmaps[idx]?.let { sb ->
          if (!sb.isRecycled) {
            val maxH = 28f
            val maxW = (x1 - x0) * 0.72f
            val aspect = (sb.width.toFloat() / sb.height.coerceAtLeast(1).toFloat()).coerceIn(0.5f, 4.5f)
            var dw = maxH * aspect
            var dh = maxH
            if (dw > maxW) {
              dw = maxW
              dh = dw / aspect
            }
            val dst = RectF(cx - dw / 2f, sigY - 14f - dh, cx + dw / 2f, sigY - 14f)
            canvas.drawBitmap(sb, null, dst, null)
          }
        }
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
      title = activeBrand.displayTitle,
      subtitle = "Delivery Expense Bill",
      depotLine = "${b.depot.ifBlank { activeBrand.displayDepot }} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "Travels Allowance Bill Summary",
      depotLine = "${activeBrand.displayDepot} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "IOU Register",
      depotLine = "${activeBrand.displayDepot} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "Travels Allowance Bill Summary — Month Wise Top Sheet",
      depotLine = "${activeBrand.displayDepot} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "Lunch Bill",
      depotLine = "${activeBrand.displayDepot} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "Office Cleaning Bill",
      depotLine = "${activeBrand.displayDepot} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "Dinner Bill",
      depotLine = "${activeBrand.displayDepot} Depot",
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
      title = activeBrand.displayTitle,
      subtitle = "Holiday Duty Allowance Bill",
      depotLine = "${activeBrand.displayDepot} Depot",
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

  // ---- UPGRADED MODULES PRINT HELPERS ----

  private fun buildSignatureBitmaps(signatures: Map<String, String>): Map<Int, Bitmap> {
    val out = mutableMapOf<Int, Bitmap>()
    signatures["dic"]?.let { decodeLogoDataUrl(it) }?.let { out[0] = it }
    signatures["rsm"]?.let { decodeLogoDataUrl(it) }?.let { out[1] = it }
    return out
  }

  fun printAtt3RowReport(
    context: Context,
    depotName: String,
    ym: String,
    staff: List<AttStaffUser>,
    config: AttConfig,
    holidays: List<AttHoliday>,
    attByDate: Map<String, Map<String, AttDayRecord>>,
    deptFilter: String = "All",
    signatures: Map<String, String> = emptyMap(),
    userImages: Map<String, String> = emptyMap(),
  ) {
    val visibleStaff = staff.filter { u ->
      val deptMatch = deptFilter == "All" || (if (u.department.equals("Sales", true)) "Sales" else "Distribution") == deptFilter
      val hasMonthData = attByDate.entries.any { (ds, map) -> ds.startsWith(ym) && map[u.uid]?.status?.isNotBlank() == true }
      deptMatch && (u.active || hasMonthData)
    }
    if (visibleStaff.isEmpty()) return
    val days = ModuleMath.daysInMonth(ym)
    val today = Formatters.todayIso()
    val holidayMap = holidays.associate { it.date to it.name }
    val shadedCols = mutableSetOf<Int>()
    val cols = mutableListOf(
      Col("Sl", 0.36f, Paint.Align.CENTER),
      Col("Img", 0.62f, Paint.Align.CENTER),
      Col("Name", 1.48f),
      Col("Desig", 1.0f),
      Col("Join", 0.80f, Paint.Align.CENTER),
      Col("Status", 0.62f, Paint.Align.CENTER),
      Col("Att", 0.46f, Paint.Align.CENTER),
    )
    for (d in 1..days) {
      val ds = "$ym-${d.toString().padStart(2, '0')}"
      if (ModuleMath.isFriday(ds) || holidayMap.containsKey(ds)) {
        shadedCols.add(cols.size)
      }
      cols.add(Col(d.toString(), 0.44f, Paint.Align.CENTER))
    }
    cols.add(Col("P", 0.36f, Paint.Align.CENTER))
    cols.add(Col("A", 0.36f, Paint.Align.CENTER))
    cols.add(Col("T", 0.36f, Paint.Align.CENTER))
    cols.add(Col("L", 0.36f, Paint.Align.CENTER))
    shadedCols.add(cols.size)
    cols.add(Col("LET", 0.44f, Paint.Align.CENTER))
    cols.add(Col("H", 0.36f, Paint.Align.CENTER))

    val sigBitmaps = buildSignatureBitmaps(signatures)
    val staffGroups = visibleStaff.mapIndexed { idx, u ->
      val st = ModuleMath.computeStaffMonthStats(u, ym, today, config, holidays, attByDate)
      val statusTxt = if (u.active) "Active" else "Inactive"
      val inRow = mutableListOf((idx + 1).toString(), "", u.name, u.designation, ModuleMath.formatPrintDate(u.joinDate), statusTxt, "IN")
      val outRow = mutableListOf("", "", "", "", "", "", "OUT")
      val attRow = mutableListOf("", "", "", "", "", "", "ATT")
      st.cells.forEach { c ->
        inRow.add(ModuleMath.formatTime12Compact(c.inTime))
        outRow.add(if (c.outTime.isNotBlank()) ModuleMath.formatTime12Compact(c.outTime) else if (c.status == "L") "-" else "")
        val mark = buildString {
          append(c.status)
          if (c.isLate) append("*")
          if (c.noOutPending) append("‡")
        }
        attRow.add(mark)
      }
      repeat(6) { inRow.add(""); outRow.add("") }
      attRow.add(st.present.toString())
      attRow.add(st.absent.toString())
      attRow.add(st.tour.toString())
      attRow.add(st.leave.toString())
      attRow.add(st.lateCount.toString())
      attRow.add(st.holiday.toString())
      Triple(u.uid, listOf(inRow, outRow, attRow), decodeLogoDataUrl(userImages[u.uid].orEmpty()))
    }

    val deptNote = if (deptFilter != "All") " | Dept: $deptFilter" else ""
    val chunkedGroups = staffGroups.chunked(6)
    val pages = chunkedGroups.mapIndexed { idx, chunk ->
      val pageRows = chunk.flatMap { it.second }
      val pageImages = mutableMapOf<Int, Bitmap>()
      chunk.forEachIndexed { gi, triple ->
        triple.third?.let { pageImages[gi] = it }
      }
      PageSpec(
        title = activeBrand.displayTitle,
        subtitle = "ATTENDANCE REPORT",
        depotLine = "${depotName.ifBlank { activeBrand.displayDepot }} Depot — Page ${idx + 1}/${chunkedGroups.size}",
        metaRows = listOf(listOf("Month: ${ym.uppercase()}$deptNote", "Staff: ${visibleStaff.size}", "LET After: ${ModuleMath.formatTime12(config.lateTime)}")),
        columns = cols,
        rows = pageRows,
        footerRow = null,
        summaryLines = listOf(
          "P=Present (IN+OUT Approved)  A=Absent  T=Tour  L=Leave  *=LET  ‡=OUT Pending  H=Holiday  Inactive=Prev. data retained",
          "IN+OUT Both Approved = Present | 3 LET = 1 Day Deduction | Leave = No OUT required | Checkout unlocks at ${ModuleMath.formatTime12(config.checkoutUnlockTime)}",
        ),
        signatures = listOf("Prepared by Depot In-Charge", "Rechecked by RSM/Sr.RSM", "Recommended by", "Approved by"),
        signatureBitmaps = sigBitmaps,
        shadedCols = shadedCols,
        imageColIndex = 1,
        rowImages = pageImages,
        rowGroupSize = 3,
        rowSpanCols = setOf(0, 1, 2, 3, 4, 5),
        compactTable = true,
      )
    }
    printPages(context, "Attendance_Report_${ym}_$deptFilter", pages, landscape = true)
  }

  fun printAttSalarySheet(
    context: Context,
    depotName: String,
    ym: String,
    staff: List<AttStaffUser>,
    config: AttConfig,
    holidays: List<AttHoliday>,
    attByDate: Map<String, Map<String, AttDayRecord>>,
    deptFilter: String = "All",
    signatures: Map<String, String> = emptyMap(),
  ) {
    val visibleStaff = staff.filter { u ->
      val deptMatch = deptFilter == "All" || (if (u.department.equals("Sales", true)) "Sales" else "Distribution") == deptFilter
      val hasMonthData = attByDate.entries.any { (ds, map) -> ds.startsWith(ym) && map[u.uid]?.status?.isNotBlank() == true }
      deptMatch && (u.active || hasMonthData)
    }
    if (visibleStaff.isEmpty()) return
    val today = Formatters.todayIso()
    val days = ModuleMath.daysInMonth(ym)
    var sumBasic = 0.0; var sumAbs = 0.0; var sumLet = 0.0; var sumNet = 0.0
    val rows = visibleStaff.mapIndexed { i, u ->
      val st = ModuleMath.computeStaffMonthStats(u, ym, today, config, holidays, attByDate)
      sumBasic += st.basicSalary; sumAbs += st.absentDeduction; sumLet += st.letDeductAmount; sumNet += st.netSalary
      listOf(
        (i + 1).toString(),
        u.name,
        u.designation,
        u.depot.ifBlank { depotName },
        ModuleMath.formatPrintDate(u.joinDate),
        Formatters.fmtWhole(st.basicSalary),
        Formatters.fmtWhole(st.dailyRate),
        st.present.toString(),
        st.absent.toString(),
        st.tour.toString(),
        st.leave.toString(),
        st.lateCount.toString(),
        st.holiday.toString(),
        days.toString(),
        Formatters.fmtWhole(st.absentDeduction),
        "${Formatters.fmtWhole(st.letDeductAmount)} (${st.letDeductDays}d)",
        Formatters.fmtWhole(st.netSalary),
        "",
        "",
      )
    }
    val deptNote = if (deptFilter != "All") " | Dept: $deptFilter" else ""
    val sigBitmaps = buildSignatureBitmaps(signatures)
    val spec = PageSpec(
      title = activeBrand.displayTitle,
      subtitle = "SALARY SHEET",
      depotLine = "${depotName.ifBlank { activeBrand.displayDepot }} Depot",
      metaRows = listOf(listOf("Month: ${ym.uppercase()}$deptNote", "Days: $days", "Staff: ${rows.size}")),
      columns = listOf(
        Col("Sl", 0.38f, Paint.Align.CENTER),
        Col("Name", 1.35f),
        Col("Desig", 1.05f),
        Col("Depot", 0.78f),
        Col("Join", 0.72f, Paint.Align.CENTER),
        Col("Basic", 0.78f, Paint.Align.RIGHT),
        Col("Rate", 0.62f, Paint.Align.RIGHT),
        Col("P", 0.36f, Paint.Align.CENTER),
        Col("A", 0.36f, Paint.Align.CENTER),
        Col("T", 0.36f, Paint.Align.CENTER),
        Col("L", 0.36f, Paint.Align.CENTER),
        Col("LET", 0.44f, Paint.Align.CENTER),
        Col("H", 0.36f, Paint.Align.CENTER),
        Col("Days", 0.42f, Paint.Align.CENTER),
        Col("Abs Ded", 0.72f, Paint.Align.RIGHT),
        Col("LET Ded", 0.88f, Paint.Align.RIGHT),
        Col("Net Pay", 0.88f, Paint.Align.RIGHT),
        Col("Recv", 0.62f, Paint.Align.CENTER),
        Col("Sign", 0.78f, Paint.Align.CENTER),
      ),
      rows = rows,
      footerRow = listOf("", "", "", "", "TOTAL", Formatters.fmtWhole(sumBasic), "", "", "", "", "", "", "", "", Formatters.fmtWhole(sumAbs), Formatters.fmtWhole(sumLet), Formatters.fmtWhole(sumNet), "", ""),
      summaryLines = listOf(
        "Present = IN+OUT Both Approved | Daily Rate = Basic / $days | Absent Ded. = Rate × Absent | LET Ded. = Rate × Floor(LET/3) | Net = Basic - Absent Ded. - LET Ded.",
        "Office End: ${ModuleMath.formatTime12(config.endTime)} | LET = Entry after ${ModuleMath.formatTime12(config.lateTime)} | 3 LET = 1 Day Deduction | Checkout unlocks at ${ModuleMath.formatTime12(config.checkoutUnlockTime)}",
      ),
      signatures = listOf("Prepared by Depot In-Charge", "Rechecked by RSM/Sr.RSM", "Recommended by", "Approved by"),
      signatureBitmaps = sigBitmaps,
      shadedCols = setOf(11, 15),
      compactTable = true,
    )
    printPages(context, "Salary_Sheet_${ym}_$deptFilter", listOf(spec), landscape = true)
  }

  fun printDmgChallan(context: Context, depotName: String, challan: DmgChallan) {
    val isDmg = challan.type == "damage"
    val totalQty = challan.entries.sumOf { it.qty }
    val totalVal = challan.entries.sumOf { it.qty * it.mrp }
    val rows = challan.entries.mapIndexed { i, e ->
      listOf(
        (i + 1).toString(),
        e.product,
        e.packSize,
        e.batch,
        e.mfgDate,
        e.expDate,
        e.qty.toString(),
        Formatters.fmtMoney(e.mrp),
        Formatters.fmtMoney(e.qty * e.mrp),
        e.reason,
      )
    }
    val spec = PageSpec(
      title = activeBrand.displayTitle,
      subtitle = if (isDmg) "DAMAGE STOCK RECEIPT / CHALLAN" else "REPACKING / CARTON CHANGE CHALLAN",
      depotLine = "${depotName.ifBlank { activeBrand.displayDepot }} Depot",
      metaRows = listOf(
        listOf("Challan Ref: ${challan.ref}", "Date: ${challan.date}", "Type: ${if (isDmg) "Damage" else "Repacking"}"),
      ),
      columns = listOf(
        Col("SL", 0.45f, Paint.Align.CENTER),
        Col("Product Name", 2.0f),
        Col("Pack", 0.8f),
        Col("Batch", 0.9f),
        Col("Mfg", 0.8f),
        Col("Exp", 0.8f),
        Col("Qty", 0.6f, Paint.Align.RIGHT),
        Col("MRP", 0.8f, Paint.Align.RIGHT),
        Col("Value (৳)", 1.0f, Paint.Align.RIGHT),
        Col("Reason", 1.5f),
      ),
      rows = rows,
      footerRow = listOf("", "", "", "", "", "TOTAL", totalQty.toString(), "", Formatters.fmtMoney(totalVal), ""),
      summaryLines = listOf("Total Value In Words: ${Formatters.takaInWords(totalVal)}"),
      signatures = listOf("Prepared By", "Checked By DIC", "Verified By Sr. RSM"),
    )
    printPages(context, "Challan_${challan.ref.replace("/", "_")}", listOf(spec))
  }

  fun printDccForm(context: Context, f: DccForm) {
    val sigLine = listOf(
      "MPO: ${f.mpoName}${if (f.signatures.mpo.isNotBlank()) " [Signed]" else ""}",
      "AM: ${f.amName}${if (f.signatures.am.isNotBlank()) " [Signed]" else ""}",
      "RSM: ${f.rsmName}${if (f.signatures.rsm.isNotBlank()) " [Signed]" else ""}",
      "DIC: ${f.dicName}${if (f.signatures.dic.isNotBlank()) " [Signed]" else ""}",
    )
    val rows = listOf(
      listOf("Form No / Form ID", "${f.formNumber}  /  ${f.formId}"),
      listOf("Status", f.status),
      listOf("Depot / Region / Territory", "${f.depotName}  •  ${f.region}  •  ${f.territory}"),
      listOf("Chemist Code & Pharmacy", "${f.chemistCode} — ${f.pharmacyName}"),
      listOf("Pharmacy Address", f.pharmacyAddress),
      listOf("DCC Owner & Mobile", "${f.dccName} (${f.dccMobile})"),
      listOf("Agreement Period", "${f.startDate} to ${f.endDate}"),
      listOf("Sales Commitment", "৳${Formatters.fmtMoney(f.salesAmount)}"),
      listOf("Discount % Requested", "${f.discountPercent}%"),
      listOf("Applicant ID / MPO", "${f.applicantId} — ${f.mpoName}"),
      listOf("Remarks", f.remarks.ifBlank { "-" }),
    )
    val spec = PageSpec(
      title = activeBrand.displayTitle,
      subtitle = "DIRECT CHEMIST CONTRACT (DCC) APPLICATION",
      depotLine = "${f.depotName.ifBlank { activeBrand.displayDepot }} Depot",
      metaRows = listOf(
        listOf("Form No: ${f.formNumber}", "Date: ${f.dateBangla}", "DIC Date: ${f.dicDate}"),
      ),
      columns = listOf(Col("Particular", 2.0f), Col("Details", 4.2f)),
      rows = rows,
      footerRow = null,
      summaryLines = listOf("Chemist Confirmation: ${f.chemistSignText.ifBlank { f.dccName }}"),
      signatures = sigLine,
    )
    printPages(context, "DCC_${f.formNumber}", listOf(spec))
  }

  fun printHonSheet(
    context: Context,
    depotName: String,
    ym: String,
    doctors: List<HonDoctor>,
    mpos: List<HonMpo>,
    salesMap: Map<String, HonSalesEntry>,
    allocByMpo: Map<String, Map<String, HonSalesAlloc>>,
    holdups: Set<String>,
  ) {
    if (doctors.isEmpty()) return
    val mpoById = mpos.associateBy { it.id }
    val activeDocs = doctors.filter { it.active }
    val rows = activeDocs.mapIndexed { i, doc ->
      val mId = ModuleMath.doctorMpoForMonth(doc, ym)
      val mpo = mpoById[mId]
      val s = salesMap[mId]
      val alloc = allocByMpo[mId]?.get(doc.id)
      val payAmt = alloc?.amount ?: doc.amount
      val isHold = holdups.contains(doc.id)
      listOf(
        (i + 1).toString(),
        doc.doctorId,
        doc.name,
        doc.degree,
        doc.territory,
        mpo?.name ?: "-",
        Formatters.fmtWhole(s?.tp2 ?: 0.0),
        if (isHold) "HOLD" else Formatters.fmtWhole(payAmt),
        doc.bankName,
        doc.acNo,
      )
    }
    val totalPay = activeDocs.sumOf { d ->
      val mId = ModuleMath.doctorMpoForMonth(d, ym)
      if (holdups.contains(d.id)) 0.0 else (allocByMpo[mId]?.get(d.id)?.amount ?: d.amount)
    }
    val pages = rows.chunked(12).mapIndexed { idx, chunk ->
      PageSpec(
        title = activeBrand.displayTitle,
        subtitle = "Doctor Honorarium Distribution Sheet (Page ${idx + 1})",
        depotLine = "${depotName.ifBlank { activeBrand.displayDepot }} Depot",
        metaRows = listOf(listOf("Month: $ym", "Total Doctors: ${activeDocs.size}", "Hold: ${holdups.size}")),
        columns = listOf(
          Col("SL", 0.45f, Paint.Align.CENTER),
          Col("Doc ID", 0.9f),
          Col("Doctor Name", 1.8f),
          Col("Degree", 1.0f),
          Col("Territory", 1.2f),
          Col("MPO", 1.3f),
          Col("Sales TP2", 1.0f, Paint.Align.RIGHT),
          Col("Honorarium", 1.0f, Paint.Align.RIGHT),
          Col("Bank", 1.1f),
          Col("A/C No", 1.2f),
        ),
        rows = chunk,
        footerRow = if (idx == rows.chunked(12).lastIndex) listOf("", "", "GRAND TOTAL", "", "", "", "", Formatters.fmtWhole(totalPay), "", "") else null,
        summaryLines = listOf("Payable Total: ৳${Formatters.fmtWhole(totalPay)} (${Formatters.takaInWords(totalPay)})"),
        signatures = listOf("Prepared By DIC", "Checked By RSM", "Approved By PMD / Accounts"),
      )
    }
    printPages(context, "Honorarium_Sheet_$ym", pages, landscape = true)
  }

  fun printHonPoReport(
    context: Context,
    depotName: String,
    ym: String,
    payOrders: List<HonPayOrder>,
    doctors: List<HonDoctor>,
    mpos: List<HonMpo>,
  ) {
    if (payOrders.isEmpty()) return
    val docById = doctors.associateBy { it.id }
    val mpoById = mpos.associateBy { it.id }
    var sumAmt = 0.0; var sumComm = 0.0; var sumVat = 0.0
    val rows = payOrders.mapIndexed { i, po ->
      val d = docById[po.doctorId]
      val m = mpoById[po.mpoId]
      if (!po.isCancelled) { sumAmt += po.amount; sumComm += po.commission; sumVat += po.vat }
      listOf(
        (i + 1).toString(),
        po.payOrderNo.ifBlank { "-" },
        po.poDate,
        d?.name ?: po.doctorId,
        m?.name ?: po.mpoId,
        po.poType,
        Formatters.fmtMoney(po.amount),
        Formatters.fmtMoney(po.commission),
        Formatters.fmtMoney(po.vat),
        if (po.isCancelled) "CANCELLED" else Formatters.fmtMoney(po.amount + po.commission + po.vat),
      )
    }
    val pages = rows.chunked(8).mapIndexed { idx, chunk ->
      PageSpec(
        title = activeBrand.displayTitle,
        subtitle = "Pay Order & Bank Commission Statement (Page ${idx + 1})",
        depotLine = "${depotName.ifBlank { activeBrand.displayDepot }} Depot",
        metaRows = listOf(listOf("Month: $ym", "Total POs: ${payOrders.size}", "Cancelled: ${payOrders.count { it.isCancelled }}")),
        columns = listOf(
          Col("SL", 0.45f, Paint.Align.CENTER),
          Col("PO No", 1.1f),
          Col("Date", 1.0f),
          Col("Doctor", 1.7f),
          Col("MPO", 1.3f),
          Col("Type", 1.3f),
          Col("PO Amt", 1.0f, Paint.Align.RIGHT),
          Col("Comm.", 0.8f, Paint.Align.RIGHT),
          Col("VAT 15%", 0.8f, Paint.Align.RIGHT),
          Col("Grand", 1.1f, Paint.Align.RIGHT),
        ),
        rows = chunk,
        footerRow = if (idx == rows.chunked(8).lastIndex) listOf("", "", "TOTAL (ACTIVE)", "", "", "", Formatters.fmtMoney(sumAmt), Formatters.fmtMoney(sumComm), Formatters.fmtMoney(sumVat), Formatters.fmtMoney(sumAmt + sumComm + sumVat)) else null,
        summaryLines = listOf("Grand Total Incl. Commission & VAT: ${Formatters.takaInWords(sumAmt + sumComm + sumVat)}"),
        signatures = listOf("Prepared By DIC", "Checked By RSM", "Approved By Accounts"),
      )
    }
    printPages(context, "PayOrder_Report_$ym", pages, landscape = true)
  }

  fun printHonLabels(
    context: Context,
    depotName: String,
    ym: String,
    doctors: List<HonDoctor>,
    mpos: List<HonMpo>,
    holdups: Set<String>,
  ) {
    val active = doctors.filter { it.active && !holdups.contains(it.id) }
    if (active.isEmpty()) return
    val mpoById = mpos.associateBy { it.id }
    val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val pagesData = active.chunked(10)

    val adapter = object : PrintDocumentAdapter() {
      override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes, cancellationSignal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
        if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
        val info = PrintDocumentInfo.Builder("Doctor_Labels_$ym.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(pagesData.size).build()
        callback.onLayoutFinished(info, true)
      }

      override fun onWrite(pageRanges: Array<out PageRange>, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?, callback: WriteResultCallback) {
        val pdf = PdfDocument()
        try {
          val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; style = Paint.Style.STROKE; strokeWidth = 0.8f }
          val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
          val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 8.8f }
          pagesData.forEachIndexed { idx, chunk ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, idx + 1).create())
            val c = page.canvas
            val colW = (A4_PORTRAIT_W - MARGIN * 2f - 12f) / 2f
            val rowH = (A4_PORTRAIT_H - MARGIN * 2f - 36f) / 5f
            c.drawText("${activeBrand.displayTitle} — ${depotName.ifBlank { activeBrand.displayDepot }} Depot ($ym) • Envelope Labels", MARGIN, MARGIN + 12f, boldPaint)
            chunk.forEachIndexed { i, d ->
              val col = i % 2
              val row = i / 2
              val x = MARGIN + col * (colW + 12f)
              val y = MARGIN + 22f + row * rowH
              c.drawRect(x, y, x + colW, y + rowH - 8f, boxPaint)
              val mName = mpoById[ModuleMath.doctorMpoForMonth(d, ym)]?.name ?: "-"
              var ty = y + 18f
              c.drawText(fitText("${d.doctorId} — ${d.name}", colW - 14f, boldPaint), x + 8f, ty, boldPaint); ty += 14f
              c.drawText(fitText("${d.degree} ${if (d.specialty.isNotBlank()) "(${d.specialty})" else ""}", colW - 14f, textPaint), x + 8f, ty, textPaint); ty += 13f
              c.drawText(fitText("Chamber: ${d.chamber}", colW - 14f, textPaint), x + 8f, ty, textPaint); ty += 13f
              c.drawText(fitText("Mobile: ${d.mobile} • Terr: ${d.territory}", colW - 14f, textPaint), x + 8f, ty, textPaint); ty += 13f
              c.drawText(fitText("MPO: $mName • Bank: ${d.bankName}", colW - 14f, textPaint), x + 8f, ty, textPaint)
            }
            pdf.finishPage(page)
          }
          FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
          callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: IOException) {
          callback.onWriteFailed(e.message ?: "Failed to generate labels PDF")
        } finally {
          pdf.close()
        }
      }
    }
    pm.print("Doctor_Labels_$ym", adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
  }
}
