package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.TimetableEntry
import java.io.File
import java.io.FileOutputStream

object TimetablePdfExporter {

    private val daysOfWeekNames = listOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    )

    fun exportTimetableToPdf(context: Context, timetable: List<TimetableEntry>) {
        if (timetable.isEmpty()) {
            Toast.makeText(context, "No classes in timetable to export", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val pdfDocument = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0F172A") // Dark Slate
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            val subtitlePaint = Paint().apply {
                color = Color.parseColor("#475569") // Slate Gray
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }

            val dayHeaderPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            val textPaint = Paint().apply {
                color = Color.parseColor("#334155")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }

            val boldTextPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            val linePaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 1f
            }

            val bgPaint = Paint().apply {
                color = Color.parseColor("#F8FAFC")
            }

            var yPos = 40f

            // Header Banner
            canvas.drawRect(20f, 20f, 575f, 75f, bgPaint)
            canvas.drawText("CampusFlow • Class Timetable & Schedule", 35f, yPos + 10f, titlePaint)
            canvas.drawText("Official Student Schedule • Offline Access Copy", 35f, yPos + 26f, subtitlePaint)

            yPos = 90f

            // Group entries by day of week (1..7)
            val entriesByDay = timetable.groupBy { it.dayOfWeek }

            for (dayIdx in 1..7) {
                val dayEntries = entriesByDay[dayIdx]?.sortedBy { it.startTime } ?: emptyList()
                if (dayEntries.isEmpty()) continue

                val dayName = daysOfWeekNames.getOrElse(dayIdx - 1) { "Day $dayIdx" }

                // Check page height space
                if (yPos > 760f) {
                    break
                }

                // Day section header
                canvas.drawRect(20f, yPos, 575f, yPos + 22f, Paint().apply { color = Color.parseColor("#E2E8F0") })
                canvas.drawText(dayName.uppercase(), 30f, yPos + 15f, dayHeaderPaint)
                yPos += 28f

                // Table Header
                canvas.drawText("TIME", 30f, yPos, boldTextPaint)
                canvas.drawText("SUBJECT", 120f, yPos, boldTextPaint)
                canvas.drawText("TYPE", 280f, yPos, boldTextPaint)
                canvas.drawText("CLASSROOM / VENUE", 370f, yPos, boldTextPaint)
                canvas.drawText("INSTRUCTOR", 480f, yPos, boldTextPaint)
                yPos += 6f
                canvas.drawLine(20f, yPos, 575f, yPos, linePaint)
                yPos += 14f

                dayEntries.forEach { entry ->
                    canvas.drawText("${entry.startTime} - ${entry.endTime}", 30f, yPos, textPaint)
                    canvas.drawText(entry.subject.take(22), 120f, yPos, boldTextPaint)
                    canvas.drawText(entry.type.take(12), 280f, yPos, textPaint)
                    canvas.drawText(if (entry.classroom.isNotBlank()) entry.classroom.take(16) else "-", 370f, yPos, textPaint)
                    canvas.drawText(if (entry.teacher.isNotBlank()) entry.teacher.take(14) else "-", 480f, yPos, textPaint)
                    
                    yPos += 6f
                    canvas.drawLine(20f, yPos, 575f, yPos, linePaint)
                    yPos += 14f
                }

                yPos += 10f
            }

            // Footer
            canvas.drawText("CampusFlow Application • Generated Schedule Document", 20f, 820f, subtitlePaint)

            pdfDocument.finishPage(page)

            // Save PDF File
            val pdfFile = File(context.cacheDir, "CampusFlow_Timetable.pdf")
            val outputStream = FileOutputStream(pdfFile)
            pdfDocument.writeTo(outputStream)
            outputStream.close()
            pdfDocument.close()

            // Share / View Intent
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(intent, "Open or Save Timetable PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            Toast.makeText(context, "Timetable PDF downloaded & ready for offline access!", Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            Toast.makeText(context, "Failed to generate PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
