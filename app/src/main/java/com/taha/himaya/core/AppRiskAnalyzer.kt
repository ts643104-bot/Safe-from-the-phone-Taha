package com.taha.himaya.core

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.view.accessibility.AccessibilityManager

/**
 * Turns the raw facts about one app into a single number, so the user gets a
 * short "start here" list instead of a wall of permissions.
 */
class AppRiskAnalyzer(private val context: Context) {

    fun analyze(): List<AppRisk> {
        val accessibility = enabledAccessibilityPackages()
        val admins = activeAdminPackages()

        return PackageUtils.installedApps(context)
            .filter { !it.isSystem }
            .mapNotNull { app -> score(app, accessibility, admins) }
            .sortedByDescending { it.score }
    }

    private fun score(
        app: PackageUtils.InstalledApp,
        accessibility: Set<String>,
        admins: Set<String>
    ): AppRisk? {
        var score = 0
        val reasons = mutableListOf<String>()

        val granted = PackageUtils.grantedPermissions(context, app.packageName)
        for (permission in granted) {
            score += PermissionCatalog.weights[permission] ?: 0
        }
        if (granted.isNotEmpty()) {
            reasons += "أذونات: " + granted.joinToString("، ") { PermissionCatalog.label(it) }
        }

        if (accessibility.contains(app.packageName)) {
            score += 40
            reasons += "خدمة وصول مفعّلة (بتقرا الشاشة)"
        }
        if (admins.contains(app.packageName)) {
            score += 25
            reasons += "مدير جهاز"
        }
        if (!PackageUtils.isFromStore(app.installer)) {
            score += 12
            reasons += "متثبت من خارج المتجر"
        }
        if (!app.hasLauncher) {
            score += 15
            reasons += "من غير أيقونة في الشاشة"
        }
        if (app.targetSdk in 1..28) {
            score += 8
            reasons += "نسخة قديمة (targetSdk ${app.targetSdk})"
        }

        if (score < 20) return null

        val risk = when {
            score >= 70 -> RiskLevel.CRITICAL
            score >= 45 -> RiskLevel.HIGH
            score >= 30 -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }

        return AppRisk(
            packageName = app.packageName,
            label = app.label,
            risk = risk,
            score = score.coerceAtMost(100),
            reasons = reasons
        )
    }

    private fun enabledAccessibilityPackages(): Set<String> {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return emptySet()
        return runCatching {
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun activeAdminPackages(): Set<String> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return emptySet()
        return runCatching { dpm.activeAdmins?.map { it.packageName }?.toSet() }
            .getOrNull()
            .orEmpty()
    }
}
