package com.example.core.pdf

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
import com.example.core.designsystem.Formatters
import com.example.core.domain.AnalyticsSummary
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Generates print-ready A4 PDF reports (595 x 842 pt) locally via Android PdfDocument,
 * ready to share or print via PrintManager / FileProvider.
 */
object AnalyticsPdfGenerator {
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842

    fun generate(context: Context, summary: AnalyticsSummary, isPreviewMode: Boolean): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val fileName = "laporan_operasional_${Formatters.wibIsoDate(summary.fromMillis)}_${Formatters.wibIsoDate(summary.toMillis-1)}_${System.currentTimeMillis()}.pdf"
        val outFile = File(reportsDir, fileName)

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#399873") }
        val softGreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E7F4ED") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E4E7")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18181B")
            textSize = 18f
            isFakeBoldText = true
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18181B")
            textSize = 12f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3F3F46")
            textSize = 10f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#71717A")
            textSize = 9f
        }
        val accentTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F6347")
            textSize = 14f
            isFakeBoldText = true
        }

        val left = 40f
        val right = A4_WIDTH - 40f
        var y = 48f

        // Header bar
        canvas.drawRect(left, y, left + 6f, y + 40f, greenPaint)
        canvas.drawText("GOR Badminton Graha Asoka Sokosari", left + 16f, y + 16f, titlePaint)
        canvas.drawText(
            "Laporan Operasional (WIB) • ${Formatters.wibIsoDate(summary.fromMillis)} — ${Formatters.wibIsoDate(summary.toMillis-1)}",
            left + 16f,
            y + 33f,
            mutedPaint
        )
        y += 58f

        if (isPreviewMode) {
            canvas.drawRoundRect(RectF(left, y, right, y + 24f), 6f, 6f, softGreenPaint)
            canvas.drawText(
                "Catatan: Diekspor dari Mode Simulasi Lokal (data dummy, bukan produksi)",
                left + 10f,
                y + 15f,
                mutedPaint
            )
            y += 38f
        }

        // Financial summary box
        canvas.drawText("Ringkasan Keuangan Tercatat (Bukan Laba Akuntansi)", left, y, headingPaint)
        y += 10f
        val finRows = listOf(
            "Penerimaan Aktual Bruto (Nota Otomatis + Manual)" to Formatters.idr(summary.grossReceipts),
            "Total Koreksi Penerimaan (Audit)" to Formatters.idrSigned(summary.correctionsTotal),
            "Penerimaan Aktual Bersih" to Formatters.idr(summary.netReceipts),
            "Total Pengeluaran" to Formatters.idr(summary.expensesTotal),
            "Surplus / Defisit Tercatat (tanpa Unpaid)" to Formatters.idr(summary.recordedSurplus)
        )
        val boxTop = y
        val rowHeight = 22f
        finRows.forEachIndexed { idx, (label, value) ->
            val rowY = y + idx * rowHeight
            if (idx == finRows.lastIndex) {
                canvas.drawRect(left, rowY, right, rowY + rowHeight, softGreenPaint)
                canvas.drawText(label, left + 10f, rowY + 15f, headingPaint)
                val valW = accentTextPaint.measureText(value)
                canvas.drawText(value, right - valW - 10f, rowY + 15f, accentTextPaint)
            } else {
                canvas.drawText(label, left + 10f, rowY + 15f, bodyPaint)
                val valW = bodyPaint.measureText(value)
                canvas.drawText(value, right - valW - 10f, rowY + 15f, bodyPaint)
            }
            canvas.drawLine(left, rowY + rowHeight, right, rowY + rowHeight, borderPaint)
        }
        canvas.drawRect(left, boxTop, right, boxTop + finRows.size * rowHeight, borderPaint)
        y += finRows.size * rowHeight + 24f

        // Operational KPIs
        canvas.drawText("Statistik Operasional & Utilisasi 6 Lapangan", left, y, headingPaint)
        y += 16f
        val opsRows = listOf(
            "Total Booking: ${summary.totalBookings} (Disetujui: ${summary.approvedBookings}, Selesai: ${summary.completedBookings})",
            "Pembatalan: ${summary.cancelledBookings} • No-Show: ${summary.noShowBookings}",
            "Tagihan Belum Dibayar (Unpaid — tidak dihitung surplus): ${summary.unpaidCount} transaksi • ${Formatters.idr(summary.unpaidAmount)}",
            "Utilisasi Bermain Aktual: ${"%.1f".format(summary.actualUtilizationPercent)}% (${summary.actualPlayingMinutes} / ${summary.availableCourtMinutes} menit)",
            "Utilisasi Dipesan (Booked): ${"%.1f".format(summary.bookedUtilizationPercent)}% (${summary.bookedMinutes} / ${summary.availableCourtMinutes} menit)"
        )
        opsRows.forEach { line ->
            canvas.drawText("• $line", left + 8f, y, bodyPaint)
            y += 16f
        }
        y += 16f

        // Busy Hours simple bar chart
        canvas.drawText("Jam Ramai (Jumlah Booking per Jam WIB)", left, y, headingPaint)
        y += 12f
        val maxBucket = (summary.busyHours.maxOfOrNull { it.bookedCount } ?: 1).coerceAtLeast(1)
        val chartHeight = 76f
        val barWidth = (right - left) / summary.busyHours.size.coerceAtLeast(1).toFloat()
        canvas.drawLine(left, y + chartHeight, right, y + chartHeight, borderPaint)
        summary.busyHours.forEachIndexed { idx, bucket ->
            val bh = (bucket.bookedCount.toFloat() / maxBucket.toFloat()) * (chartHeight - 16f)
            val bx = left + idx * barWidth + 4f
            val bw = (barWidth - 8f).coerceAtLeast(6f)
            if (bh > 0f) {
                canvas.drawRoundRect(
                    RectF(bx, y + chartHeight - bh, bx + bw, y + chartHeight),
                    3f, 3f, greenPaint
                )
            }
            canvas.drawText(String.format("%02d", bucket.hour), bx, y + chartHeight + 12f, mutedPaint)
        }
        y += chartHeight + 36f

        // Best sellers
        canvas.drawText("Produk Terlaris", left, y, headingPaint)
        y += 16f
        if (summary.bestSellers.isEmpty()) {
            canvas.drawText("Belum ada transaksi produk pada periode ini.", left + 8f, y, mutedPaint)
            y += 18f
        } else {
            summary.bestSellers.take(8).forEachIndexed { idx, prod ->
                canvas.drawText("${idx + 1}. ${prod.productName} (${prod.qtySold} pcs)", left + 8f, y, bodyPaint)
                val revText = Formatters.idr(prod.totalRevenue)
                canvas.drawText(revText, right - bodyPaint.measureText(revText) - 8f, y, bodyPaint)
                y += 16f
            }
        }

        // Footer
        canvas.drawLine(left, A4_HEIGHT - 46f, right, A4_HEIGHT - 46f, borderPaint)
        canvas.drawText(
            "Dicetak dari Graha Admin v3.2 • ${Formatters.wibDateTime(System.currentTimeMillis())} • Pembayaran di tempat (On-Site Payment)",
            left,
            A4_HEIGHT - 30f,
            mutedPaint
        )

        document.finishPage(page)
        FileOutputStream(outFile).use { fos -> document.writeTo(fos) }
        document.close()
        return outFile
    }

    fun getShareUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun sharePdf(context: Context, file: File) {
        val uri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Graha Asoka")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Laporan PDF A4"))
    }

    fun printPdf(context: Context, file: File) {
        val printManager = context.getSystemService(PrintManager::class.java) ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                runCatching {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure {
                    callback.onWriteFailed(it.message)
                }
            }
        }
        printManager.print("Laporan Graha Asoka", adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }
}
