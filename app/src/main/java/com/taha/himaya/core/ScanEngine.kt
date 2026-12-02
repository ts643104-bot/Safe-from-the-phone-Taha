package com.taha.himaya.core

import android.content.Context
import com.taha.himaya.scanners.AccessibilityScanner
import com.taha.himaya.scanners.CertificateScanner
import com.taha.himaya.scanners.DeviceAdminScanner
import com.taha.himaya.scanners.DevicePostureScanner
import com.taha.himaya.scanners.HiddenAppScanner
import com.taha.himaya.scanners.NetworkScanner
import com.taha.himaya.scanners.PermissionScanner
import com.taha.himaya.scanners.SensorAccessScanner
import com.taha.himaya.scanners.SideloadScanner

/**
 * Runs every scanner, collects findings, and never lets one broken check kill
 * the whole scan: a failing scanner is recorded and the rest continue.
 */
class ScanEngine(private val context: Context) {

    private val scanners: List<Scanner> = listOf(
        DevicePostureScanner(context),
        AccessibilityScanner(context),
        DeviceAdminScanner(context),
        PermissionScanner(context),
        HiddenAppScanner(context),
        SensorAccessScanner(context),
        SideloadScanner(context),
        CertificateScanner(context),
        NetworkScanner(context)
    )

    fun run(onProgress: (done: Int, total: Int, label: String) -> Unit = { _, _, _ -> }): ScanReport {
        val startedAt = System.currentTimeMillis()
        val findings = mutableListOf<Finding>()
        val errors = mutableListOf<String>()

        scanners.forEachIndexed { index, scanner ->
            onProgress(index, scanners.size, scanner.name)
            runCatching { scanner.scan() }
                .onSuccess { findings += it }
                .onFailure { errors += "${scanner.name}: ${it.javaClass.simpleName}" }
        }

        onProgress(scanners.size, scanners.size, "تقييم التطبيقات")
        val appRisks = runCatching { AppRiskAnalyzer(context).analyze() }
            .onFailure { errors += "تقييم التطبيقات: ${it.javaClass.simpleName}" }
            .getOrDefault(emptyList())

        val installedCount = runCatching { PackageUtils.installedApps(context).size }
            .getOrDefault(0)

        val coverageNotes = listOf(
            "تطبيق Android عادي لا يستطيع ضمان رصد استخدام الكاميرا أو الميكروفون من التطبيقات الأخرى؛ راجع مؤشر الخصوصية ولوحة الخصوصية.",
            "أذونات التطبيقات ومصادر التثبيت مؤشرات للمراجعة وليست تشخيصًا مؤكدًا بوجود برمجية خبيثة."
        )

        return ScanReport(
            startedAt = startedAt,
            finishedAt = System.currentTimeMillis(),
            findings = findings.sortedByDescending { it.risk.weight },
            appRisks = appRisks,
            installedCount = installedCount,
            errors = errors,
            coverageNotes = coverageNotes
        )
    }
}
