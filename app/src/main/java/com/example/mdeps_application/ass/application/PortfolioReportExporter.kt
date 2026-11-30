package com.example.mdeps_application.ass.application

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.mdeps_application.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AnalyticsExportFormat(val mimeType: String) {
    EXCEL("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF_SUMMARY("text/plain"),
}

enum class AnalyticsExportRange(val labelRes: Int) {
    LAST_15_DAYS(R.string.ass_export_range_15d),
    QUARTER(R.string.ass_export_range_quarter),
    SEMESTER(R.string.ass_export_range_semester),
}

class PortfolioReportExporter(
    private val context: Context,
) {
    fun export(
        uiState: AnalyticsUiState,
        range: AnalyticsExportRange,
        format: AnalyticsExportFormat,
        includeSquadBreakdown: Boolean,
    ): Uri {
        val now = Date()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        val generatedAt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(now)
        val subtitle = s(R.string.ass_xlsx_generated, generatedAt, s(range.labelRes))
        val metrics = summaryMetrics(uiState, includeSquadBreakdown)
        val file = when (format) {
            AnalyticsExportFormat.EXCEL -> File(context.cacheDir, "vantage_pmo_portafolio_$stamp.xlsx").also {
                SimpleXlsxWriter.write(it, workbook(uiState, subtitle, metrics))
            }
            AnalyticsExportFormat.PDF_SUMMARY -> File(context.cacheDir, "vantage_pmo_resumen_$stamp.txt").also {
                it.writeText(textSummary(uiState, subtitle, metrics))
            }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private enum class Kind { PERCENT, DECIMAL, INTEGER, TEXT }

    private data class Metric(val label: String, val value: Double, val kind: Kind, val text: String? = null)

    private fun summaryMetrics(ui: AnalyticsUiState, includeSquad: Boolean): List<Metric> = buildList {
        add(Metric(s(R.string.ass_xlsx_m_efficiency), ui.operativeEfficiency / 100.0, Kind.PERCENT))
        add(Metric(s(R.string.ass_xlsx_m_progress), ui.globalProgress.toDouble(), Kind.PERCENT))
        add(Metric(s(R.string.ass_xlsx_m_health), ui.portfolioHealthPercent / 100.0, Kind.PERCENT))
        add(Metric(s(R.string.ass_xlsx_m_spi), ui.schedulePerformanceIndex.toDouble(), Kind.DECIMAL))
        add(Metric(s(R.string.ass_xlsx_m_cpi), ui.costPerformanceIndex.toDouble(), Kind.DECIMAL))
        add(Metric(s(R.string.ass_xlsx_m_projects_total), ui.totalProjects.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_projects_in_progress), ui.projectsInProgress.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_projects_on_track), ui.projectsOnTrack.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_projects_moderate), ui.projectsModerateExposure.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_projects_at_risk), ui.projectsAtRisk.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_projects_completed), ui.projectsCompleted.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_open_tasks), ui.openTasks.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_completed_tasks), ui.completedTasks.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_critical_risks), ui.activeCriticalRisks.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_budget_total), ui.budgetTotalUsd.toDouble(), Kind.INTEGER))
        add(Metric(s(R.string.ass_xlsx_m_budget_committed), ui.budgetCommittedPercent / 100.0, Kind.PERCENT))
        if (includeSquad) {
            val total = ui.openTasks + ui.completedTasks
            add(Metric(s(R.string.ass_xlsx_m_squad_pto), 0.0, Kind.TEXT, "${ui.completedTasks} / $total"))
            add(Metric(s(R.string.ass_xlsx_m_squad_gro), ui.activeCriticalRisks.toDouble(), Kind.INTEGER))
        }
    }

    private fun workbook(ui: AnalyticsUiState, subtitle: String, metrics: List<Metric>): List<XlsxSheet> {
        val title = s(R.string.ass_xlsx_title)
        fun header(vararg labels: String) = labels.map { XlsxCell.Text(it, CellStyle.HEADER) }
        fun intro() = listOf(
            listOf(XlsxCell.Text(title, CellStyle.TITLE)),
            listOf(XlsxCell.Text(subtitle, CellStyle.MUTED)),
            emptyList(),
        )

        val summary = intro() + listOf(header(s(R.string.ass_xlsx_col_metric), s(R.string.ass_xlsx_col_value))) +
            metrics.map { m ->
                val value = when (m.kind) {
                    Kind.PERCENT -> XlsxCell.Number(m.value, CellStyle.PERCENT)
                    Kind.DECIMAL -> XlsxCell.Number(m.value, CellStyle.DECIMAL)
                    Kind.INTEGER -> XlsxCell.Number(m.value, CellStyle.INTEGER)
                    Kind.TEXT -> XlsxCell.Text(m.text.orEmpty())
                }
                listOf(XlsxCell.Text(m.label), value)
            }

        val risks = intro() + listOf(header(s(R.string.ass_xlsx_col_project), s(R.string.ass_xlsx_col_high_risks))) +
            ui.projectsWithHighRisks.ifEmpty { null }?.map {
                listOf(XlsxCell.Text(it.projectName), XlsxCell.Number(it.activeHighRiskCount.toDouble(), CellStyle.INTEGER))
            }.orEmpty().ifEmpty { listOf(listOf(XlsxCell.Text(s(R.string.ass_xlsx_no_risks), CellStyle.MUTED))) }

        val budget = intro() + listOf(
            header(s(R.string.ass_xlsx_col_item), s(R.string.ass_xlsx_col_share), s(R.string.ass_xlsx_col_amount)),
        ) + ui.budgetSlices.map {
            listOf(
                XlsxCell.Text(s(it.labelRes)),
                XlsxCell.Number(it.percent / 100.0, CellStyle.PERCENT),
                XlsxCell.Number(it.amountUsd.toDouble(), CellStyle.INTEGER),
            )
        }

        val capacity = intro() + listOf(
            header(s(R.string.ass_xlsx_col_domain), s(R.string.ass_xlsx_col_load), s(R.string.ass_xlsx_col_overload)),
        ) + ui.capacityRows.map {
            listOf(
                XlsxCell.Text(s(it.labelRes)),
                XlsxCell.Number(it.loadPercent / 100.0, CellStyle.PERCENT),
                XlsxCell.Text(s(if (it.overload) R.string.ass_xlsx_yes else R.string.ass_xlsx_no)),
            )
        }

        return listOf(
            XlsxSheet(s(R.string.ass_xlsx_sheet_summary), summary, listOf(46, 18)),
            XlsxSheet(s(R.string.ass_xlsx_sheet_risks), risks, listOf(46, 30)),
            XlsxSheet(s(R.string.ass_xlsx_sheet_budget), budget, listOf(38, 14, 18)),
            XlsxSheet(s(R.string.ass_xlsx_sheet_capacity), capacity, listOf(38, 14, 14)),
        )
    }

    private fun textSummary(ui: AnalyticsUiState, subtitle: String, metrics: List<Metric>): String = buildString {
        appendLine(s(R.string.ass_xlsx_title))
        appendLine(subtitle)
        appendLine()
        metrics.forEach { m ->
            val value = when (m.kind) {
                Kind.PERCENT -> String.format(Locale.getDefault(), "%.1f %%", m.value * 100)
                Kind.DECIMAL -> String.format(Locale.getDefault(), "%.2f", m.value)
                Kind.INTEGER -> String.format(Locale.getDefault(), "%,d", m.value.toLong())
                Kind.TEXT -> m.text.orEmpty()
            }
            appendLine("• ${m.label}: $value")
        }
        appendLine()
        appendLine(s(R.string.ass_xlsx_sheet_risks).uppercase(Locale.getDefault()))
        if (ui.projectsWithHighRisks.isEmpty()) appendLine(s(R.string.ass_xlsx_no_risks))
        ui.projectsWithHighRisks.forEach { appendLine("• ${it.projectName}: ${it.activeHighRiskCount}") }
    }

    private fun s(res: Int, vararg args: Any): String = context.getString(res, *args)
}
