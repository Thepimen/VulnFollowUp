package com.vulnfollowup.mobile.ui.vulnerabilities

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.vulnfollowup.mobile.data.local.VulnerabilityEntity
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Generates executive PDF (`PdfDocument`) and RFC-4180 CSV reports into
 * `cacheDir/exports/` and launches the Android share sheet via `FileProvider`.
 */
object ReportExporter {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun buildCsvFromEntities(items: List<VulnerabilityEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("internal_code,cve_id,title,severity,cvss_version,cvss_score,status,provider_or_asset,discovered_at,target_date")
        for (v in items) {
            sb.appendLine(
                listOf(
                    v.internalCode,
                    v.cveId.orEmpty(),
                    v.title,
                    v.severity,
                    v.cvssVersion,
                    String.format(Locale.US, "%.1f", v.cvssScore),
                    v.status,
                    v.primaryProviderName.orEmpty(),
                    v.discoveredAt.orEmpty(),
                    v.targetRemediationDate.orEmpty()
                ).joinToString(",") { csvCell(it) }
            )
        }
        return sb.toString()
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun writeAndShareCsv(context: Context, csvContent: String): Result<File> = runCatching {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        val file = File(exportsDir(context), "vulnfollowup_informe_$stamp.csv")
        file.writeText(csvContent, Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Compartir informe CSV")
        file
    }

    fun writeAndSharePdf(
        context: Context,
        items: List<VulnerabilityEntity>,
        filterSummary: String
    ): Result<File> = runCatching {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        val displayStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        val file = File(exportsDir(context), "vulnfollowup_informe_$stamp.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#131417") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#A1A4AD")
            textSize = 10f
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1A1B1F")
            textSize = 10f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.parseColor("#1A1B1F")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E4E9")
            strokeWidth = 1f
        }

        // Top executive dark banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBg)
        canvas.drawText("VulnFollowUp · Informe Ejecutivo DORA", 36f, 46f, titlePaint)
        canvas.drawText("Generado: $displayStamp  |  Filtros: $filterSummary  |  Registros: ${items.size}", 36f, 70f, subPaint)

        var y = 128f
        canvas.drawText("CVE / Código", 36f, y, boldBodyPaint)
        canvas.drawText("Título", 136f, y, boldBodyPaint)
        canvas.drawText("Sev.", 365f, y, boldBodyPaint)
        canvas.drawText("CVSS", 418f, y, boldBodyPaint)
        canvas.drawText("Estado", 460f, y, boldBodyPaint)
        y += 8f
        canvas.drawLine(36f, y, (pageWidth - 36).toFloat(), y, linePaint)
        y += 18f

        for (item in items) {
            if (y > pageHeight - 60f) {
                pdf.finishPage(page)
                pageNumber += 1
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }

            val code = item.cveId ?: item.internalCode
            val title = if (item.title.length > 36) item.title.take(35) + "…" else item.title
            val sevEs = when (item.severity.uppercase(Locale.ROOT)) {
                "CRITICAL" -> "Crítica"
                "HIGH" -> "Alta"
                "MEDIUM" -> "Media"
                "LOW" -> "Baja"
                else -> item.severity
            }
            val shortStatus = when (item.status) {
                "PENDIENTE DE REMEDIACIÓN" -> "Pendiente"
                "ABIERTA" -> "Abierta"
                "RESUELTA" -> "Resuelta"
                "CERRADA" -> "Cerrada"
                else -> item.status
            }

            val sevColor = when (item.severity.uppercase(Locale.ROOT)) {
                "CRITICAL" -> Color.parseColor("#B91C47")
                "HIGH" -> Color.parseColor("#B45338")
                "MEDIUM" -> Color.parseColor("#85751C")
                "LOW" -> Color.parseColor("#117A65")
                else -> Color.DKGRAY
            }
            val sevPaint = Paint(boldBodyPaint).apply { color = sevColor }

            canvas.drawText(code, 36f, y, boldBodyPaint)
            canvas.drawText(title, 136f, y, bodyPaint)
            canvas.drawText(sevEs, 365f, y, sevPaint)
            canvas.drawText(String.format(Locale.US, "%.1f", item.cvssScore), 418f, y, bodyPaint)
            canvas.drawText(shortStatus, 460f, y, bodyPaint)
            y += 10f
            canvas.drawLine(36f, y, (pageWidth - 36).toFloat(), y, linePaint)
            y += 18f
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()

        shareFile(context, file, "application/pdf", "Compartir informe PDF")
        file
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
