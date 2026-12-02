package com.taha.himaya.scanners

import android.Manifest
import android.content.Context
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner

/**
 * Answers one question: who on this phone can watch me or follow me?
 * It lists every non-system app that can reach the camera, the microphone or
 * the location, so the user can see the list at a glance.
 */
class SensorAccessScanner(private val context: Context) : Scanner {

    override val name: String = "فحص الكاميرا والميكروفون والموقع"

    override fun scan(): List<Finding> {
        val out = mutableListOf<Finding>()
        val apps = PackageUtils.installedApps(context).filter { !it.isSystem }

        for (app in apps) {
            val granted = PackageUtils.grantedPermissions(context, app.packageName)
            val canWatch = granted.contains(Manifest.permission.CAMERA)
            val canListen = granted.contains(Manifest.permission.RECORD_AUDIO)
            val backgroundLocation = granted.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            val canLocate = granted.contains(Manifest.permission.ACCESS_FINE_LOCATION) ||
                granted.contains(Manifest.permission.ACCESS_COARSE_LOCATION) || backgroundLocation
            if (!canWatch && !canListen && !canLocate) continue

            val powers = buildList {
                if (canWatch) add("كاميرا")
                if (canListen) add("ميكروفون")
                if (canLocate) add(if (backgroundLocation) "موقع في الخلفية" else "موقع")
            }

            out += Finding(
                id = "sensor:${app.packageName}",
                category = Category.SENSORS,
                risk = if (backgroundLocation || powers.size >= 2) RiskLevel.MEDIUM else RiskLevel.LOW,
                title = "${app.label}: ${powers.joinToString(" + ")}",
                detail = "التطبيق ده مسموح له يستخدم ${powers.joinToString(" و ")}.",
                packageName = app.packageName,
                advice = "راجع أذونات التطبيق وإعداد موقع الخلفية من الإعدادات؛ لا تغيّرها إلا بقرارك."
            )
        }

        // One summary line so the report never hides the size of the exposure.
        if (out.isNotEmpty()) {
            out += Finding(
                id = "sensor:summary",
                category = Category.SENSORS,
                risk = RiskLevel.INFO,
                title = "${out.size} تطبيق بيقدر يشوف أو يسمع أو يعرف مكانك",
                detail = "دي مش بالضرورة فيروسات. المهم إنك تعرف مين فيهم فعلًا محتاج."
            )
        }

        return out.sortedByDescending { it.risk.weight }
    }
}
