package com.taha.himaya.scanners

import android.Manifest
import android.content.Context
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.core.PermissionCatalog
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner

/**
 * Looks at which installed (non-system) apps actually hold sensitive runtime
 * permissions right now, and flags the combinations that spyware needs.
 */
class PermissionScanner(private val context: Context) : Scanner {

    override val name: String = "فحص الأذونات"

    override fun scan(): List<Finding> {
        val out = mutableListOf<Finding>()
        val apps = PackageUtils.installedApps(context).filter { !it.isSystem }

        for (app in apps) {
            val granted = PackageUtils.grantedPermissions(context, app.packageName)
            if (granted.isEmpty()) continue

            val labels = granted.map { PermissionCatalog.label(it) }
            val hasCamera = granted.contains(Manifest.permission.CAMERA)
            val hasMic = granted.contains(Manifest.permission.RECORD_AUDIO)
            val hasLocation = granted.contains(Manifest.permission.ACCESS_FINE_LOCATION) ||
                granted.contains(Manifest.permission.ACCESS_COARSE_LOCATION)
            val background = granted.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            val readsMessages = granted.contains(Manifest.permission.READ_SMS) ||
                granted.contains(Manifest.permission.RECEIVE_SMS)
            val smsCameraCombo = readsMessages && hasCamera
            val overlay = granted.contains(Manifest.permission.SYSTEM_ALERT_WINDOW)
            val installs = granted.contains(Manifest.permission.REQUEST_INSTALL_PACKAGES)
            val highCount = granted.count { PermissionCatalog.highRisk.contains(it) }

            val risk: RiskLevel
            val title: String
            when {
                hasCamera && hasMic && hasLocation -> {
                    risk = RiskLevel.CRITICAL
                    title = "${app.label}: كاميرا + ميكروفون + موقع"
                }
                smsCameraCombo -> {
                    risk = RiskLevel.CRITICAL
                    title = "${app.label}: رسائل + كاميرا"
                }
                readsMessages && hasMic -> {
                    risk = RiskLevel.HIGH
                    title = "${app.label}: رسائل + ميكروفون"
                }
                background -> {
                    risk = RiskLevel.HIGH
                    title = "${app.label}: بياخد موقعك وهو مقفول"
                }
                overlay && installs -> {
                    risk = RiskLevel.HIGH
                    title = "${app.label}: بيرسم فوق الشاشة وبيركّب تطبيقات"
                }
                highCount >= 3 -> {
                    risk = RiskLevel.HIGH
                    title = "${app.label}: $highCount أذونات خطيرة"
                }
                granted.size >= 6 -> {
                    risk = RiskLevel.MEDIUM
                    title = "${app.label}: ${granted.size} أذونات حساسة"
                }
                else -> continue
            }

            out += Finding(
                id = "perm:${app.packageName}",
                category = Category.PERMISSIONS,
                risk = risk,
                title = title,
                detail = "الأذونات الممنوحة: ${labels.joinToString("، ")}",
                packageName = app.packageName,
                advice = "راجع حاجة التطبيق للأذونات في إعدادات Android؛ وجودها لا يثبت أن التطبيق يستخدمها بسوء نية."
            )
        }

        return out.sortedByDescending { it.risk.weight }
    }
}
