package com.example.mdeps_application.ass.application

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Celda de una hoja; [style] es un índice de [CellStyle]. */
sealed interface XlsxCell {
    val style: CellStyle

    data class Text(val value: String, override val style: CellStyle = CellStyle.DEFAULT) : XlsxCell
    data class Number(val value: Double, override val style: CellStyle = CellStyle.DEFAULT) : XlsxCell
}

/** Estilos disponibles; el orden debe coincidir con `cellXfs` de [SimpleXlsxWriter.STYLES]. */
enum class CellStyle { DEFAULT, HEADER, PERCENT, DECIMAL, TITLE, INTEGER, MUTED }

data class XlsxSheet(
    val name: String,
    val rows: List<List<XlsxCell>>,
    /** Ancho de cada columna en caracteres. */
    val columnWidths: List<Int>,
)

/**
 * Escritor mínimo de .xlsx (Office Open XML) sin dependencias: suficiente para un reporte con
 * varias hojas, encabezados con estilo y números con formato, que Excel, Google Sheets y las
 * apps de oficina del teléfono abren con las columnas ya ordenadas.
 */
object SimpleXlsxWriter {

    fun write(file: File, sheets: List<XlsxSheet>) {
        require(sheets.isNotEmpty()) { "At least one sheet is required." }
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            zip.put("[Content_Types].xml", contentTypes(sheets.size))
            zip.put("_rels/.rels", ROOT_RELS)
            zip.put("xl/workbook.xml", workbook(sheets))
            zip.put("xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            zip.put("xl/styles.xml", STYLES)
            sheets.forEachIndexed { index, sheet -> zip.put("xl/worksheets/sheet${index + 1}.xml", sheetXml(sheet)) }
        }
    }

    private fun ZipOutputStream.put(path: String, content: String) {
        putNextEntry(ZipEntry(path))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun sheetXml(sheet: XlsxSheet): String = buildString {
        append(XML_HEADER)
        append("""<worksheet xmlns="$NS_MAIN">""")
        if (sheet.columnWidths.isNotEmpty()) {
            append("<cols>")
            sheet.columnWidths.forEachIndexed { i, width ->
                append("""<col min="${i + 1}" max="${i + 1}" width="$width" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        sheet.rows.forEachIndexed { r, row ->
            append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, cell ->
                val ref = columnName(c) + (r + 1)
                val s = cell.style.ordinal
                when (cell) {
                    is XlsxCell.Text -> append("""<c r="$ref" s="$s" t="inlineStr"><is><t xml:space="preserve">${escape(cell.value)}</t></is></c>""")
                    is XlsxCell.Number -> append("""<c r="$ref" s="$s"><v>${cell.value}</v></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, 'A' + rem)
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    /** Excel limita el nombre de hoja a 31 caracteres y prohíbe : \ / ? * [ ] */
    private fun sheetName(raw: String) = raw.replace(Regex("""[:\\/?*\[\]]"""), " ").take(31)

    private fun escape(text: String) = text
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        // Caracteres de control no permitidos en XML 1.0.
        .filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }

    private fun contentTypes(count: Int) = XML_HEADER +
        """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
        """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
        """<Default Extension="xml" ContentType="application/xml"/>""" +
        """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
        """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
        (1..count).joinToString("") {
            """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        } +
        "</Types>"

    private fun workbook(sheets: List<XlsxSheet>) = XML_HEADER +
        """<workbook xmlns="$NS_MAIN" xmlns:r="$NS_REL"><sheets>""" +
        sheets.mapIndexed { i, s ->
            """<sheet name="${escape(sheetName(s.name))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
        }.joinToString("") +
        "</sheets></workbook>"

    private fun workbookRels(count: Int) = XML_HEADER +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        (1..count).joinToString("") {
            """<Relationship Id="rId$it" Type="$NS_REL/worksheet" Target="worksheets/sheet$it.xml"/>"""
        } +
        """<Relationship Id="rId${count + 1}" Type="$NS_REL/styles" Target="styles.xml"/>""" +
        "</Relationships>"

    private const val XML_HEADER = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    private const val ROOT_RELS = XML_HEADER +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="$NS_REL/officeDocument" Target="xl/workbook.xml"/>""" +
        "</Relationships>"

    // cellXfs en el mismo orden que CellStyle: DEFAULT, HEADER, PERCENT, DECIMAL, TITLE, INTEGER, MUTED
    private const val STYLES = XML_HEADER +
        """<styleSheet xmlns="$NS_MAIN">""" +
        """<numFmts count="2"><numFmt numFmtId="164" formatCode="0.0%"/><numFmt numFmtId="165" formatCode="0.00"/></numFmts>""" +
        """<fonts count="4">""" +
        """<font><sz val="11"/><name val="Calibri"/></font>""" +
        """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
        """<font><b/><sz val="14"/><name val="Calibri"/></font>""" +
        """<font><i/><sz val="10"/><color rgb="FF6B7280"/><name val="Calibri"/></font>""" +
        "</fonts>" +
        """<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""" +
        """<fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/></patternFill></fill></fills>""" +
        """<borders count="2"><border/><border><bottom style="thin"><color rgb="FFD1D5DB"/></bottom></border></borders>""" +
        """<cellStyleXfs count="1"><xf/></cellStyleXfs>""" +
        """<cellXfs count="7">""" +
        """<xf xfId="0" fontId="0" fillId="0" borderId="1" applyBorder="1"/>""" +
        """<xf xfId="0" fontId="1" fillId="2" borderId="0" applyFont="1" applyFill="1"/>""" +
        """<xf xfId="0" numFmtId="164" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>""" +
        """<xf xfId="0" numFmtId="165" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>""" +
        """<xf xfId="0" fontId="2" fillId="0" borderId="0" applyFont="1"/>""" +
        """<xf xfId="0" numFmtId="3" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>""" +
        """<xf xfId="0" fontId="3" fillId="0" borderId="0" applyFont="1"/>""" +
        "</cellXfs>" +
        """<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>""" +
        "</styleSheet>"
}
