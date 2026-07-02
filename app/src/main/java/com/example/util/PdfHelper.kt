package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.widget.Toast
import com.example.data.AttendanceReportItem
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object PdfHelper {

    fun generateReportPdf(
        context: Context,
        reportItems: List<AttendanceReportItem>,
        startDate: String,
        endDate: String
    ): File? {
        val pdfDocument = PdfDocument()

        // Paint definitions
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val metaPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val cellPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val borderPaint = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#E0E0E0")
            style = Paint.Style.FILL
        }

        // A4 Dimensions: 595 x 842
        val pageWidth = 595
        val pageHeight = 842

        val marginX = 30f
        val startY = 40f
        val rowHeight = 25f

        // Column widths
        val colDateWidth = 75f
        val colNameWidth = 110f
        val colRouteWidth = 110f
        val colProfessionWidth = 110f
        val colStatusWidth = 130f

        var currentItemIndex = 0
        var pageNumber = 1

        while (currentItemIndex < reportItems.size || reportItems.isEmpty()) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var y = startY

            if (pageNumber == 1) {
                // Header of the entire document
                canvas.drawText("İŞÇİ SERVİS YOKLAMA RAPORU", marginX, y, titlePaint)
                y += 25f
                canvas.drawText("Tarih Aralığı: $startDate - $endDate", marginX, y, metaPaint)
                y += 15f
                canvas.drawText("Toplam Kayıt Sayısı: ${reportItems.size}", marginX, y, metaPaint)
                y += 30f
            } else {
                // Continuation page header
                canvas.drawText("İŞÇİ SERVİS YOKLAMA RAPORU (Devam - Sayfa $pageNumber)", marginX, y, metaPaint)
                y += 25f
            }

            // Draw Table Header
            val tableHeaderY = y
            canvas.drawRect(marginX, tableHeaderY - 15f, pageWidth - marginX, tableHeaderY + 10f, headerBgPaint)
            
            var x = marginX
            canvas.drawText("Tarih", x + 5f, tableHeaderY, headerPaint)
            x += colDateWidth
            canvas.drawText("Ad Soyad", x + 5f, tableHeaderY, headerPaint)
            x += colNameWidth
            canvas.drawText("Güzergah", x + 5f, tableHeaderY, headerPaint)
            x += colRouteWidth
            canvas.drawText("Meslek", x + 5f, tableHeaderY, headerPaint)
            x += colProfessionWidth
            canvas.drawText("Yoklama Durumu", x + 5f, tableHeaderY, headerPaint)

            // Draw header border lines
            canvas.drawRect(marginX, tableHeaderY - 15f, pageWidth - marginX, tableHeaderY + 10f, borderPaint)

            y += rowHeight

            // Fill rows
            val maxRowsOnPage = if (pageNumber == 1) 22 else 26
            var rowsOnThisPage = 0

            if (reportItems.isEmpty()) {
                // Empty report message
                canvas.drawText("Belirtilen tarihler ve filtrelere uygun yoklama kaydı bulunamadı.", marginX + 10f, y + 10f, cellPaint)
                y += rowHeight
                canvas.drawRect(marginX, tableHeaderY - 15f, pageWidth - marginX, y - 15f, borderPaint)
            } else {
                while (currentItemIndex < reportItems.size && rowsOnThisPage < maxRowsOnPage) {
                    val item = reportItems[currentItemIndex]
                    val rowY = y

                    // Alternate row background coloring (subtle)
                    if (rowsOnThisPage % 2 == 1) {
                        val rowBgPaint = Paint().apply {
                            color = Color.parseColor("#F9F9F9")
                            style = Paint.Style.FILL
                        }
                        canvas.drawRect(marginX, rowY - 15f, pageWidth - marginX, rowY + 10f, rowBgPaint)
                    }

                    var rowX = marginX
                    // Date
                    canvas.drawText(item.date, rowX + 5f, rowY, cellPaint)
                    rowX += colDateWidth
                    // Name
                    val truncatedName = if (item.employeeName.length > 20) item.employeeName.substring(0, 18) + ".." else item.employeeName
                    canvas.drawText(truncatedName, rowX + 5f, rowY, cellPaint)
                    rowX += colNameWidth
                    // Route
                    val routeStr = item.routeName ?: "-"
                    val truncatedRoute = if (routeStr.length > 20) routeStr.substring(0, 18) + ".." else routeStr
                    canvas.drawText(truncatedRoute, rowX + 5f, rowY, cellPaint)
                    rowX += colRouteWidth
                    // Profession
                    val truncatedProf = if (item.employeeProfession.length > 20) item.employeeProfession.substring(0, 18) + ".." else item.employeeProfession
                    canvas.drawText(truncatedProf, rowX + 5f, rowY, cellPaint)
                    rowX += colProfessionWidth
                    // Status
                    canvas.drawText(item.status, rowX + 5f, rowY, cellPaint)

                    // Draw horizontal and vertical borders for cell
                    canvas.drawRect(marginX, rowY - 15f, pageWidth - marginX, rowY + 10f, borderPaint)

                    y += rowHeight
                    rowsOnThisPage++
                    currentItemIndex++
                }
            }

            // Draw Page Number at bottom
            canvas.drawText("Sayfa $pageNumber", (pageWidth / 2f) - 15f, pageHeight - 20f, metaPaint)

            pdfDocument.finishPage(page)
            pageNumber++

            if (reportItems.isEmpty()) {
                break
            }
        }

        // Save file to application external directory
        val fileName = "YOKLAMA_RAPORU_${startDate}_${endDate}.pdf"
        val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
        if (storageDir != null && !storageDir.exists()) {
            storageDir.mkdirs()
        }
        val file = File(storageDir, fileName)

        return try {
            val fos = FileOutputStream(file)
            pdfDocument.writeTo(fos)
            pdfDocument.close()
            fos.close()
            file
        } catch (e: IOException) {
            e.printStackTrace()
            pdfDocument.close()
            null
        }
    }
}
