package com.bdcoder.sathi.data

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.bdcoder.sathi.L
import com.bdcoder.sathi.reminder.Schedule
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** A plain report of the last days, to show a doctor: per medicine how often it was taken or missed. */
object Report {
    data class Line(val text: String, val bold: Boolean = false)

    /** The report as lines (unit-tested; the PDF only draws these). */
    fun lines(data: SathiData, profileId: Long, days: Int, now: LocalDateTime, bangla: Boolean = L.bn): List<Line> {
        fun t(b: String, e: String) = if (bangla) b else e
        fun d(s: String) = L.digits(s, bangla)
        val person = data.profile(profileId)?.name ?: ""
        val from = now.toLocalDate().minusDays(days - 1L)
        val out = mutableListOf(
            Line("BD সাথী - " + t("ওষুধ খাওয়ার হিসাব", "Medicine report"), bold = true),
            Line(t("কার: ", "For: ") + person),
            Line(t("সময়: ", "Period: ") + d("$from") + " - " + d("${now.toLocalDate()}") + " (" + d("$days") + t(" দিন)", " days)")),
            Line(""),
        )
        val meds = data.medicines.filter { it.profileId == profileId }
        if (meds.isEmpty()) out += Line(t("কোনো ওষুধ নেই।", "No medicines."))
        for (m in meds) {
            val dose = listOf(m.dose, L.food(m.food, bangla)).filter { it.isNotBlank() }.joinToString(", ")
            out += Line(m.name + if (dose.isNotBlank()) " ($dose)" else "", bold = true)
            if (m.asNeeded) {
                val taken = data.logs.filter { it.medicineId == m.id && it.status == DoseStatus.TAKEN && !it.date.isBefore(from) }
                out += Line(t("দরকার হলে খাওয়ার ওষুধ। খেয়েছেন: ", "Taken when needed: ") + d("${taken.size}") + t(" বার", " times"))
                out += Line("")
                continue
            }
            out += Line(t("সময়: ", "Times: ") + m.times.joinToString(", ") { L.time(it, bangla) })
            var done = 0; var skipped = 0; var missed = 0; var total = 0
            val missedDays = mutableListOf<String>()
            var date: LocalDate = from
            while (!date.isAfter(now.toLocalDate())) {
                for (dose2 in Schedule.day(data, profileId, date, now).filter { it.medicine.id == m.id }) {
                    when (dose2.state) {
                        Schedule.State.DONE -> { done++; total++ }
                        Schedule.State.SKIPPED -> { skipped++; total++ }
                        Schedule.State.MISSED -> { missed++; total++; missedDays += d("${date.dayOfMonth}/${date.monthValue}") + " " + L.time(dose2.time, bangla) }
                        else -> Unit
                    }
                }
                date = date.plusDays(1)
            }
            val pct = if (total == 0) 0 else done * 100 / total
            out += Line(t("খেয়েছেন: ", "Taken: ") + d("$done/$total") + " (" + d("$pct") + "%)" +
                t(", বাদ: ", ", skipped: ") + d("$skipped") + t(", মিস: ", ", missed: ") + d("$missed"))
            if (missedDays.isNotEmpty()) out += Line(t("মিস হয়েছে: ", "Missed: ") + missedDays.take(30).joinToString(", "))
            out += Line("")
        }
        out += Line(t("এই হিসাব অ্যাপে চাপা \"খেয়েছি\" থেকে তৈরি। এটা চিকিৎসার পরামর্শ নয়।",
            "Made from the \"Taken\" taps in the app. This is not medical advice."))
        return out
    }

    /** Draws the report as a PDF file (A4) and returns it. */
    fun pdf(context: Context, lines: List<Line>): File {
        val doc = PdfDocument()
        val w = 595; val h = 842; val margin = 40f
        val normal = Paint().apply { textSize = 12f; isAntiAlias = true }
        val bold = Paint(normal).apply { typeface = Typeface.DEFAULT_BOLD; textSize = 13f }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
        var y = margin + 10
        fun wrap(text: String, paint: Paint): List<String> {
            if (text.isEmpty()) return listOf("")
            val words = text.split(" ")
            val rows = mutableListOf<String>()
            var row = ""
            for (word in words) {
                val next = if (row.isEmpty()) word else "$row $word"
                if (paint.measureText(next) > w - 2 * margin && row.isNotEmpty()) { rows += row; row = word } else row = next
            }
            rows += row
            return rows
        }
        for (line in lines) {
            val paint = if (line.bold) bold else normal
            for (row in wrap(line.text, paint)) {
                if (y > h - margin) {
                    doc.finishPage(page)
                    pageNo++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
                    y = margin + 10
                }
                page.canvas.drawText(row, margin, y, paint)
                y += paint.textSize * 1.6f
            }
        }
        doc.finishPage(page)
        val dir = File(context.cacheDir, "report").apply { mkdirs() }
        val file = File(dir, "BD-Sathi-report-${LocalDate.now()}.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "com.bdcoder.sathi.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "BD Sathi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
