package com.bdcoder.sathi.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Makes a real Excel file (.xlsx) on the phone, no internet, no extra library: the mason's
 * account and the work sizes, to keep as proof or send on WhatsApp. Opens in Excel, Google
 * Sheets and WPS. Cells are text or numbers; [bold] rows are headings.
 */
object Excel {
    class Sheet(val name: String) {
        val rows = mutableListOf<List<Any?>>()
        val bold = mutableSetOf<Int>()
        fun row(vararg cells: Any?) { rows += cells.toList() }
        fun head(vararg cells: Any?) { bold += rows.size; rows += cells.toList() }
        fun blank() { rows += emptyList<Any?>() }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it >= ' ' }

    private fun col(i: Int): String { var n = i + 1; var s = ""; while (n > 0) { s = ('A' + (n - 1) % 26) + s; n = (n - 1) / 26 }; return s }

    private fun sheetXml(sheet: Sheet): String {
        val width = (sheet.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><cols>""")
        for (c in 0 until width) {
            val chars = sheet.rows.maxOfOrNull { r -> r.getOrNull(c)?.toString()?.length ?: 0 } ?: 10
            sb.append("""<col min="${c + 1}" max="${c + 1}" width="${(chars + 3).coerceIn(8, 45)}" customWidth="1"/>""")
        }
        sb.append("</cols><sheetData>")
        sheet.rows.forEachIndexed { r, cells ->
            sb.append("""<row r="${r + 1}">""")
            cells.forEachIndexed { c, v ->
                val ref = "${col(c)}${r + 1}"
                val style = if (r in sheet.bold) """ s="1"""" else ""
                when (v) {
                    null -> {}
                    is Number -> sb.append("""<c r="$ref"$style><v>$v</v></c>""")
                    else -> sb.append("""<c r="$ref" t="inlineStr"$style><is><t xml:space="preserve">${esc(v.toString())}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    /** writes the workbook to [out] */
    fun write(sheets: List<Sheet>, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) { zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
                sheets.indices.joinToString("") { """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" } + "</Types>")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""" +
                sheets.mapIndexed { i, s -> """<sheet name="${esc(s.name.take(31).replace(Regex("[\\[\\]:*?/\\\\]"), " ").ifBlank { "Sheet${i + 1}" })}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" }.joinToString("") + "</sheets></workbook>")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } +
                """<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs></styleSheet>""")
            sheets.forEachIndexed { i, s -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(s)) }
        }
    }

    /** 03/12/2026: day, month and year in every file */
    private fun day(d: java.time.LocalDate, bn: Boolean) =
        com.bdcoder.sathi.L.digits("%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year), bn)

    private fun safeName(name: String) = name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "-").trim('-').take(40).ifBlank { "hisab" }

    /** saves the file in the app's share folder and returns it */
    fun file(context: Context, name: String, sheets: List<Sheet>): File {
        val dir = File(context.cacheDir, "report").apply { mkdirs() }
        val f = File(dir, "BD-Sathi-${safeName(name)}-${java.time.LocalDate.now()}.xlsx")
        f.outputStream().use { write(sheets, it) }
        return f
    }

    /** hands the file to WhatsApp, Drive, email... (the person picks) */
    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "com.bdcoder.sathi.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "BD Sathi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** A mason's whole account: details, every day, and the totals. */
    fun mistri(m: Mistri, days: List<MistriDay>, bn: Boolean): Sheet {
        val s = Sheet(m.name)
        fun t(b: String, e: String) = if (bn) b else e
        s.head(t("মিস্ত্রির হিসাব", "Mason's account"))
        s.row(t("নাম", "Name"), m.name)
        if (m.phone.isNotBlank()) s.row(t("মোবাইল", "Mobile"), m.phone)
        s.row(t("দিনের হাজিরা (টাকা)", "Wage a day (Tk)"), m.rate)
        m.rateFrom.toSortedMap().forEach { (d, r) -> s.row(t("হাজিরা বদল ", "Wage from ") + day(d, bn), r) }
        m.closedOn?.let { s.row(t("হিসাব ক্লোজ", "Closed on"), day(it, bn)) }
        s.blank()
        s.head(t("তারিখ", "Date"), "P/A", t("হাজিরা (টাকা)", "Wage (Tk)"), t("দিল (টাকা)", "Given (Tk)"), t("পাওনা (টাকা)", "Owed (Tk)"))
        Hazira.rows(m, days).forEach { r ->
            s.row(day(r.day.date, bn), when (r.day.present) { true -> "P"; false -> "A"; null -> "" }, r.wage, r.day.given, r.owedAfter)
        }
        s.blank()
        val sum = Hazira.sum(m, days)
        s.head(t("মোট", "Totals"))
        s.row(t("কাজের দিন (P)", "Days present (P)"), sum.present)
        s.row(t("অনুপস্থিত (A)", "Days absent (A)"), sum.absent)
        s.row(t("মোট হাজিরা (টাকা)", "Wages in all (Tk)"), sum.wages)
        s.row(t("মোট দিল (টাকা)", "Given in all (Tk)"), sum.given)
        s.row(t("বাকি পাওনা (টাকা)", "Still owed (Tk)"), sum.owed)
        return s
    }

    /** The person's own expenses, oldest first, with day and overall totals. */
    fun expenses(list: List<Expense>, bn: Boolean): Sheet {
        fun t(b: String, e: String) = if (bn) b else e
        val s = Sheet(t("ব্যয় হিসাব", "Expenses"))
        s.head(t("ব্যয় হিসাব", "Expenses"))
        s.blank()
        s.head(t("তারিখ", "Date"), t("কী খরচ", "What"), t("টাকা", "Taka"))
        list.sortedBy { it.date }.forEach { e -> s.row(day(e.date, bn), e.what, e.amount) }
        s.blank()
        s.head(t("মোট খরচ (টাকা)", "Spent in all (Tk)"), null, list.sumOf { it.amount })
        return s
    }

    /** A site's costs: details, every cost, the total. */
    fun site(data: KajData, site: Site, title: String, lines: List<String>, bn: Boolean): Sheet {
        val s = Sheet(title)
        fun t(b: String, e: String) = if (bn) b else e
        s.head(t("সাইট খরচ", "Site costs"))
        s.row(title)
        lines.forEach { s.row(it) }
        s.blank()
        s.head(t("তারিখ", "Date"), t("কী খরচ", "What"), t("টাকা", "Taka"))
        val costs = data.costsOf(site.id).sortedBy { it.date }
        costs.forEach { c -> s.row(day(c.date, bn), c.what, c.amount) }
        s.blank()
        s.head(t("মোট খরচ (টাকা)", "Spent in all (Tk)"), null, costs.sumOf { it.amount })
        return s
    }

    /** A job's address, then every part with its room sizes and totals. */
    fun job(data: KajData, j: Job, bn: Boolean): Sheet {
        val s = Sheet(listOf(j.area, j.road).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Work" })
        fun t(b: String, e: String) = if (bn) b else e
        s.head(t("কাজের হিসাব", "Work sizes"))
        listOf(t("এলাকা", "Area") to j.area, t("রোড নং", "Road no") to j.road, t("বাসা / হোল্ডিং নং", "House / holding no") to j.holding,
            t("বিল্ডিংয়ের নাম", "Building name") to j.buildingName, t("বিল্ডিং নং", "Building no") to j.buildingNo,
            t("ফ্ল্যাট নং", "Flat no") to j.flat, t("মালিক", "Owner") to j.ownerName, t("মালিকের মোবাইল", "Owner's mobile") to j.ownerPhone)
            .filter { it.second.isNotBlank() }.forEach { (k, v) -> s.row(k, v) }
        for (part in j.parts) {
            val sizes = data.sizesOf(j.id, part)
            s.blank()
            s.head(part)
            if (sizes.isEmpty()) { s.row(t("কোনো মাপ নেই", "No sizes")); continue }
            s.head(t("কোথায় / কী", "Where / what"), t("লম্বা", "Length"), t("চওড়া", "Width"), t("একক", "Unit"), t("মোট", "Total"),
                t("প্রতি একক (টাকা)", "Per unit (Tk)"), t("টাকা", "Taka"))
            fun unitOf(z: Size) = when (z.kind) {
                SizeKind.AREA -> t("স্কয়ার ফিট", "sq ft")
                SizeKind.RUNNING -> t("রানিং ফিট", "running ft")
                SizeKind.OTHER -> z.unit
            }
            sizes.forEach { z ->
                s.row(z.room, if (z.kind == SizeKind.OTHER) "" else Kaj.length(z.length, bn), if (z.kind == SizeKind.AREA) Kaj.length(z.width, bn) else "",
                    unitOf(z), Math.round(z.total * 100) / 100.0,
                    if (z.rate > 0) Math.round(z.rate * 100) / 100.0 else null, if (z.rate > 0) Math.round(z.taka * 100) / 100.0 else null)
            }
            sizes.groupBy { it.kind to unitOf(it) }.forEach { (k, list) ->
                s.row(t("মোট ", "Total ") + k.second, null, null, null, Math.round(list.sumOf { it.total } * 100) / 100.0)
            }
            if (sizes.any { it.rate > 0 }) s.row(t("মোট টাকা", "Total taka"), null, null, null, null, null, Math.round(sizes.sumOf { it.taka } * 100) / 100.0)
        }
        return s
    }
}
