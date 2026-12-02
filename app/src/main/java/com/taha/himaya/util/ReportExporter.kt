package com.taha.himaya.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.ScanReport
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes the scan result to a file the user owns, and offers the share sheet.
 * Two formats: a readable Arabic text report and a JSON version for archiving.
 */
object ReportExporter {

    fun writeText(context: Context, report: ScanReport): File {
        val file = File(reportDir(context), "himaya-report-${stamp(report)}.txt")
        file.writeText(textReport(report))
        return file
    }

    fun writeJson(context: Context, report: ScanReport): File {
        val file = File(reportDir(context), "himaya-report-${stamp(report)}.json")
        file.writeText(jsonReport(report))
        return file
    }

    fun writeBundle(context: Context, report: ScanReport): File {
        val directory = reportDir(context)
        val baseName = "himaya-report-${stamp(report)}"
        val text = textReport(report)
        val json = jsonReport(report)
        File(directory, "$baseName.txt").writeText(text)
        File(directory, "$baseName.json").writeText(json)
        return File(directory, "$baseName-bundle.txt").apply {
            writeText("=== تقرير نصي ===\n$text\n\n=== تقرير JSON ===\n$json")
        }
    }

    fun textReport(report: ScanReport): String = buildString {
        appendLine("تقرير حماية — Himaya")
        appendLine("======================")
        appendLine("التاريخ: ${readable(report.finishedAt)}")
        appendLine("الدرجة: ${report.score}/100 (${report.verdict})")
        appendLine("عدد التطبيقات المثبتة: ${report.installedCount}")
        appendLine("مدة الفحص: ${(report.finishedAt - report.startedAt) / 1000.0} ثانية")
        appendLine()
        appendLine("حدود الفحص:")
        appendLine("  التطبيق لا يضمن رصد استخدام التطبيقات الأخرى للكاميرا أو الميكروفون؛ راجع مؤشر الخصوصية ولوحة الخصوصية.")
        appendLine("  الأذونات ومصادر التثبيت مؤشرات للمراجعة وليست تشخيصًا مؤكدًا بوجود برمجية خبيثة.")
        appendLine()

        appendLine("الملخص:")
        for (level in listOf(RiskLevel.CRITICAL, RiskLevel.HIGH, RiskLevel.MEDIUM, RiskLevel.LOW, RiskLevel.INFO)) {
            val count = report.counts[level] ?: 0
            if (count > 0) appendLine("  ${level.name}: $count")
        }
        appendLine()

        appendLine("الملاحظات:")
        if (report.findings.isEmpty()) {
            appendLine("  مفيش أي ملاحظات. تمام.")
        } else {
            report.findings.forEachIndexed { index, finding ->
                appendLine("${index + 1}. [${finding.risk.name}] ${finding.title}")
                appendLine("   التصنيف: ${finding.category.arabic}")
                appendLine("   ${finding.detail}")
                if (finding.advice.isNotBlank()) appendLine("   الخطوة: ${finding.advice}")
                finding.packageName?.let { appendLine("   الحزمة: $it") }
                appendLine()
            }
        }

        appendLine("أعلى التطبيقات خطورة:")
        if (report.appRisks.isEmpty()) {
            appendLine("  مفيش.")
        } else {
            report.appRisks.take(15).forEach { app ->
                appendLine("  • ${app.label} (${app.packageName}) — ${app.score}/100 [${app.risk.name}]")
                app.reasons.forEach { appendLine("      - $it") }
            }
        }

        if (report.errors.isNotEmpty()) {
            appendLine()
            appendLine("فحوصات فشلت: ${report.errors.joinToString("، ")}")
        }

        appendLine()
        appendLine("التقرير ده اتولد على الجهاز. مفيش أي بيانات اتبعتت لأي سيرفر.")
    }

    fun jsonReport(report: ScanReport): String {
        val root = JSONObject()
        root.put("app", "Himaya")
        root.put("generatedAt", readable(report.finishedAt))
        root.put("score", report.score)
        root.put("verdict", report.verdict)
        root.put("installedCount", report.installedCount)
        root.put("coverageNotes", JSONArray(listOf(
            "خدمة Himaya لا تراقب استخدام الحساسات لدى التطبيقات الأخرى؛ راجع مؤشر الخصوصية ولوحة الخصوصية في Android.",
            "الأذونات ومصادر التثبيت مؤشرات للمراجعة وليست تشخيصًا مؤكدًا بوجود برمجية خبيثة."
        )))

        val findings = JSONArray()
        report.findings.forEach { finding ->
            findings.put(
                JSONObject()
                    .put("id", finding.id)
                    .put("category", finding.category.name)
                    .put("risk", finding.risk.name)
                    .put("title", finding.title)
                    .put("detail", finding.detail)
                    .put("package", finding.packageName ?: JSONObject.NULL)
                    .put("advice", finding.advice)
            )
        }
        root.put("findings", findings)

        val apps = JSONArray()
        report.appRisks.forEach { app ->
            apps.put(
                JSONObject()
                    .put("package", app.packageName)
                    .put("label", app.label)
                    .put("risk", app.risk.name)
                    .put("score", app.score)
                    .put("reasons", JSONArray(app.reasons))
            )
        }
        root.put("apps", apps)

        return root.toString(2)
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "تقرير حماية")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "شارك التقرير"))
    }

    private fun reportDir(context: Context): File =
        File(context.filesDir, "reports").apply { mkdirs() }

    private fun stamp(report: ScanReport): String =
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(report.finishedAt))

    private fun readable(time: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(time))
}
