package com.attendx.nova.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.ExportFormat
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Student
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object ReportExporter {

    private val displayDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

    /** Neutralize spreadsheet formula injection (=, +, -, @, tab, CR). */
    private fun escapeCsv(value: String): String {
        val neutralized = if (value.isNotEmpty() && value[0] in listOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildTextContent(
        format: ExportFormat,
        scope: ExportScope,
        profile: ClassProfile,
        students: List<Student>,
        sessions: List<AttendanceSession>,
        note: String = "",
        today: LocalDate = LocalDate.now()
    ): String {
        val filtered = AttendanceAnalytics.filterSessionsByScope(sessions, scope, today)
        val daySeries = AttendanceAnalytics.computeDaySeries(filtered)
        val studentStats = AttendanceAnalytics.computeStudentStats(students, filtered)
            .sortedBy { it.student.rollNumber }
        val avg = AttendanceAnalytics.computeOverallPercentage(daySeries)
        val totalPresent = daySeries.sumOf { it.attended }
        val totalAbsent = daySeries.sumOf { it.absent }
        val avgLabel = avg?.let { "%.1f%%".format(it) } ?: "No Data"
        val generatedOn = today.format(displayDateFormatter)

        return when (format) {
            ExportFormat.CSV -> buildString {
                appendLine(listOf("Roll Number", "Name", "Present", "On Duty", "Absent", "Leave", "Other", "Total Marked", "Attendance %").joinToString(",") { escapeCsv(it) })
                studentStats.forEach { stat ->
                    val pct = stat.percentage?.let { "%.1f%%".format(it) } ?: "N/A"
                    appendLine(
                        listOf(
                            stat.student.rollNumber,
                            stat.student.name,
                            stat.presentSessions.toString(),
                            stat.onDutySessions.toString(),
                            stat.absentSessions.toString(),
                            stat.leaveSessions.toString(),
                            stat.otherSessions.toString(),
                            stat.totalMarked.toString(),
                            pct
                        ).joinToString(",") { escapeCsv(it) }
                    )
                }
            }

            ExportFormat.MARKDOWN -> buildString {
                appendLine("# AttendX Nova Attendance Report")
                appendLine()
                appendLine("- **Class:** ${profile.classLabel}")
                appendLine("- **Period:** ${scope.label}")
                appendLine("- **Generated:** $generatedOn")
                appendLine("- **Working Days Logged:** ${daySeries.size}")
                appendLine("- **Average Attendance:** $avgLabel")
                appendLine("- **Present/OD Sessions:** $totalPresent | **Absent Sessions:** $totalAbsent")
                if (note.isNotBlank()) appendLine("- **Note:** $note")
                appendLine()
                appendLine("| Roll No | Student Name | P | OD | A | L | Total | % |")
                appendLine("| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |")
                studentStats.forEach { s ->
                    val pct = s.percentage?.let { "%.1f%%".format(it) } ?: "N/A"
                    appendLine("| `${s.student.rollNumber}` | ${s.student.name} | ${s.presentSessions} | ${s.onDutySessions} | ${s.absentSessions} | ${s.leaveSessions} | ${s.totalMarked} | **$pct** |")
                }
            }

            ExportFormat.JSON -> {
                val root = JSONObject()
                    .put("app", "AttendX Nova")
                    .put("generatedOn", today.toString())
                    .put("scope", scope.label)
                    .put("classLabel", profile.classLabel)
                    .put("daysLogged", daySeries.size)
                    .put("averageAttendance", avg?.toDouble() ?: JSONObject.NULL)
                    .put("note", note)
                val rows = JSONArray()
                studentStats.forEach { s ->
                    rows.put(
                        JSONObject()
                            .put("rollNumber", s.student.rollNumber)
                            .put("name", s.student.name)
                            .put("present", s.presentSessions)
                            .put("onDuty", s.onDutySessions)
                            .put("absent", s.absentSessions)
                            .put("leave", s.leaveSessions)
                            .put("other", s.otherSessions)
                            .put("totalMarked", s.totalMarked)
                            .put("percentage", s.percentage?.toDouble() ?: JSONObject.NULL)
                    )
                }
                root.put("students", rows)
                root.toString(2)
            }

            ExportFormat.TXT, ExportFormat.PDF -> buildString {
                appendLine("ATTENDX NOVA — ATTENDANCE REPORT")
                appendLine("Class: ${profile.classLabel}")
                appendLine("Scope: ${scope.label} | Generated: $generatedOn")
                appendLine("Days Logged: ${daySeries.size} | Avg: $avgLabel")
                appendLine("Present/OD: $totalPresent | Absent: $totalAbsent")
                if (note.isNotBlank()) appendLine("Note: $note")
                appendLine("------------------------------------------------------------")
                studentStats.forEach { s ->
                    val pct = s.percentage?.let { "%.1f%%".format(it) } ?: "N/A"
                    appendLine("%-10s %-24s P:%2d OD:%2d A:%2d  %s".format(
                        s.student.rollNumber.take(10),
                        s.student.name.take(24),
                        s.presentSessions,
                        s.onDutySessions,
                        s.absentSessions,
                        pct
                    ))
                }
                if (studentStats.isEmpty()) {
                    appendLine("No student records found for this report.")
                }
            }
        }
    }

    fun exportToFile(
        context: Context,
        format: ExportFormat,
        scope: ExportScope,
        profile: ClassProfile,
        students: List<Student>,
        sessions: List<AttendanceSession>,
        note: String = ""
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = LocalDate.now().toString()
        val fileName = "attendx_report_${scope.name.lowercase()}_$stamp.${format.ext}"
        val file = File(exportDir, fileName)

        if (format == ExportFormat.PDF) {
            writePdf(file, scope, profile, students, sessions, note)
        } else {
            val content = buildTextContent(format, scope, profile, students, sessions, note)
            file.writeText(content, Charsets.UTF_8)
        }
        return file
    }

    private fun writePdf(
        file: File,
        scope: ExportScope,
        profile: ClassProfile,
        students: List<Student>,
        sessions: List<AttendanceSession>,
        note: String
    ) {
        val filtered = AttendanceAnalytics.filterSessionsByScope(sessions, scope)
        val daySeries = AttendanceAnalytics.computeDaySeries(filtered)
        val stats = AttendanceAnalytics.computeStudentStats(students, filtered).sortedBy { it.student.rollNumber }
        val avg = AttendanceAnalytics.computeOverallPercentage(daySeries)
        val avgText = avg?.let { "%.1f%%".format(it) } ?: "No Data"

        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#4C1D95")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#4B5563")
            textSize = 11f
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = Paint().apply {
            color = Color.parseColor("#111827")
            textSize = 10f
            isAntiAlias = true
        }
        val barPaint = Paint().apply { color = Color.parseColor("#6D28D9") }
        val stripePaint = Paint().apply { color = Color.parseColor("#F5F3FF") }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas
        var y = 48f

        canvas.drawText("AttendX Nova — Attendance Report", margin, y, titlePaint)
        y += 18f
        canvas.drawText("Class: ${profile.classLabel}  •  Scope: ${scope.label}  •  Generated: ${LocalDate.now()}", margin, y, subtitlePaint)
        y += 15f
        canvas.drawText("Working Days: ${daySeries.size}  •  Average Attendance: $avgText  •  Students: ${stats.size}", margin, y, subtitlePaint)
        if (note.isNotBlank()) {
            y += 15f
            canvas.drawText("Note: ${note.take(80)}", margin, y, subtitlePaint)
        }
        y += 22f

        fun drawTableHeader() {
            canvas.drawRect(margin, y - 12f, pageWidth - margin, y + 8f, barPaint)
            canvas.drawText("ROLL NO", margin + 6f, y + 1f, headerPaint)
            canvas.drawText("STUDENT NAME", margin + 88f, y + 1f, headerPaint)
            canvas.drawText("P", margin + 320f, y + 1f, headerPaint)
            canvas.drawText("OD", margin + 356f, y + 1f, headerPaint)
            canvas.drawText("A", margin + 398f, y + 1f, headerPaint)
            canvas.drawText("L", margin + 432f, y + 1f, headerPaint)
            canvas.drawText("RATE", margin + 474f, y + 1f, headerPaint)
            y += 22f
        }

        drawTableHeader()
        stats.forEachIndexed { idx, s ->
            if (y > pageHeight - 48f) {
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
                drawTableHeader()
            }
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y - 12f, pageWidth - margin, y + 6f, stripePaint)
            }
            val pct = s.percentage?.let { "%.1f%%".format(it) } ?: "N/A"
            canvas.drawText(s.student.rollNumber.take(12), margin + 6f, y, cellPaint)
            canvas.drawText(s.student.name.take(30), margin + 88f, y, cellPaint)
            canvas.drawText(s.presentSessions.toString(), margin + 320f, y, cellPaint)
            canvas.drawText(s.onDutySessions.toString(), margin + 356f, y, cellPaint)
            canvas.drawText(s.absentSessions.toString(), margin + 398f, y, cellPaint)
            canvas.drawText(s.leaveSessions.toString(), margin + 432f, y, cellPaint)
            canvas.drawText(pct, margin + 474f, y, cellPaint)
            y += 18f
        }

        document.finishPage(page)
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
    }

    fun shareFile(context: Context, file: File, mimeType: String, subject: String): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }
}
