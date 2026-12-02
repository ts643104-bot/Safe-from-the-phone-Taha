package com.taha.himaya.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.taha.himaya.R
import com.taha.himaya.core.ScanEngine
import com.taha.himaya.core.ScanReport
import com.taha.himaya.guard.CameraMicGuardService
import com.taha.himaya.util.Prefs
import com.taha.himaya.util.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var adapter: FindingsAdapter

    private lateinit var scoreView: TextView
    private lateinit var statusView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var progress: ProgressBar
    private lateinit var progressLabel: TextView
    private lateinit var findingsHeader: TextView
    private lateinit var scanButton: MaterialButton
    private lateinit var appsButton: MaterialButton
    private lateinit var exportButton: MaterialButton
    private lateinit var guardSwitch: SwitchMaterial

    private var lastReport: ScanReport? = null
    private var scanning = false

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* the guard still works without the banner; the alert channel needs it */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        adapter = FindingsAdapter()

        scoreView = findViewById(R.id.score_value)
        statusView = findViewById(R.id.status_title)
        subtitleView = findViewById(R.id.status_subtitle)
        progress = findViewById(R.id.progress)
        progressLabel = findViewById(R.id.progress_label)
        findingsHeader = findViewById(R.id.findings_header)
        scanButton = findViewById(R.id.scan_button)
        appsButton = findViewById(R.id.apps_button)
        exportButton = findViewById(R.id.export_button)
        guardSwitch = findViewById(R.id.guard_switch)

        val list = findViewById<RecyclerView>(R.id.findings_list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        scanButton.setOnClickListener { runScan() }
        appsButton.setOnClickListener {
            startActivity(Intent(this, AppsActivity::class.java))
        }
        exportButton.setOnClickListener { exportReport() }
        findViewById<TextView>(R.id.guard_log_link).setOnClickListener {
            startActivity(Intent(this, GuardLogActivity::class.java))
        }

        guardSwitch.isChecked = prefs.guardEnabled
        guardSwitch.setOnCheckedChangeListener { _, checked -> setGuard(checked) }

        if (prefs.lastScanAt > 0L) {
            scoreView.text = if (prefs.lastScore >= 0) prefs.lastScore.toString() else "—"
            statusView.text = "آخر فحص: ${stamp(prefs.lastScanAt)}"
            subtitleView.text = "دوس فحص شامل تاني لو حاسس إن فيه حاجة جديدة"
        }
    }

    private fun runScan() {
        if (scanning) return
        scanning = true
        scanButton.isEnabled = false
        scanButton.text = "بيفحص..."
        progress.visibility = View.VISIBLE
        progressLabel.visibility = View.VISIBLE
        findingsHeader.visibility = View.VISIBLE
        adapter.submit(emptyList())

        lifecycleScope.launch {
            val report = withContext(Dispatchers.IO) {
                ScanEngine(this@MainActivity).run { done, total, label ->
                    runOnUiThread {
                        progress.max = total
                        progress.progress = done
                        progressLabel.text = label
                    }
                }
            }

            lastReport = report
            prefs.lastScanAt = report.finishedAt
            prefs.lastScore = report.score
            render(report)

            scanning = false
            scanButton.isEnabled = true
            scanButton.text = "فحص شامل"
            progress.visibility = View.GONE
            progressLabel.visibility = View.GONE
        }
    }

    private fun render(report: ScanReport) {
        scoreView.text = report.score.toString()
        statusView.text = report.verdict
        Toast.makeText(this, "تذكير: الفحص لا يثبت خلو الهاتف من التجسس، ولا يرصد استخدام التطبيقات الأخرى للحساسات.", Toast.LENGTH_LONG).show()
        val critical = report.findings.count { it.risk.name == "CRITICAL" }
        val high = report.findings.count { it.risk.name == "HIGH" }
        subtitleView.text = "${report.findings.size} ملاحظة • $critical خطر شديد • $high خطر عالي"
        findingsHeader.text = "النتائج (${report.findings.size})"
        adapter.submit(report.findings)
        Toast.makeText(this, "تذكير: الفحص لا يثبت خلو الهاتف من التجسس، ولا يرصد استخدام التطبيقات الأخرى للحساسات.", Toast.LENGTH_LONG).show()
        Toast.makeText(this, "تذكير: الفحص لا يثبت خلو الهاتف من التجسس، ولا يرصد استخدام التطبيقات الأخرى للحساسات.", Toast.LENGTH_LONG).show()
    }

    private fun exportReport() {
        val report = lastReport
        if (report == null) {
            Toast.makeText(this, "اعمل فحص شامل الأول", Toast.LENGTH_SHORT).show()
            return
        }
        val file = runCatching { ReportExporter.writeBundle(this, report) }.getOrNull()
        if (file == null) {
            Toast.makeText(this, "مش قادر أكتب التقرير", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "حُفظ ملفا TXT وJSON في ملفات التطبيق", Toast.LENGTH_SHORT).show()
        runCatching { ReportExporter.share(this, file) }
            .onFailure { Toast.makeText(this, "تعذر فتح المشاركة؛ الملفات ما زالت محفوظة داخل التطبيق", Toast.LENGTH_LONG).show() }
    }

    private fun setGuard(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                guardSwitch.setOnCheckedChangeListener(null)
                guardSwitch.isChecked = false
                guardSwitch.setOnCheckedChangeListener { _, checked -> setGuard(checked) }
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                Toast.makeText(this, "اسمح بالإشعارات أولًا لتصلك تنبيهات الحماية", Toast.LENGTH_LONG).show()
                return
            }
        }

        if (enabled) {
            runCatching { CameraMicGuardService.start(this) }
                .onSuccess { prefs.guardEnabled = true }
                .onFailure {
                    prefs.guardEnabled = false
                    guardSwitch.setOnCheckedChangeListener(null)
                    guardSwitch.isChecked = false
                    guardSwitch.setOnCheckedChangeListener { _, checked -> setGuard(checked) }
                    Toast.makeText(this, "مش قادر أشغل خدمة الحماية؛ راجع الإشعارات وإعدادات النظام", Toast.LENGTH_LONG).show()
                }
        } else {
            prefs.guardEnabled = false
            runCatching { CameraMicGuardService.stop(this) }
        }
    }

    private fun stamp(time: Long): String =
        SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(time))
}
