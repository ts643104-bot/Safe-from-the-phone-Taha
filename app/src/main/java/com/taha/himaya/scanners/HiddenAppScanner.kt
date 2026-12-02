package com.taha.himaya.scanners

import android.content.Context
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.core.PermissionCatalog
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner

/**
 * A normal app has an icon in the launcher. An app with sensitive permissions and
 * no launcher entry is either a system component or something hiding on purpose.
 */
class HiddenAppScanner(private val context: Context) : Scanner {

    override val name: String = "فحص التطبيقات المخفية"

    override fun scan(): List<Finding> {
        val apps = PackageUtils.installedApps(context).filter { !it.isSystem && !it.hasLauncher }

        return apps.map { app ->
            val granted = PackageUtils.grantedPermissions(context, app.packageName)

            val highCount = granted.count { PermissionCatalog.highRisk.contains(it) }
            Finding(
                id = "hidden:${app.packageName}",
                category = Category.HIDDEN_APP,
                risk = when {
                    highCount >= 2 -> RiskLevel.HIGH
                    granted.isNotEmpty() -> RiskLevel.MEDIUM
                    else -> RiskLevel.LOW
                },
                title = "${app.label}: من غير أيقونة تشغيل",
                detail = "مش ظاهر في قائمة التطبيقات الرئيسية، وده مش دليل لوحده على وجود ضرر. " +
                    if (granted.isEmpty()) "ما اتسجلتش عليه أذونات حساسة معروفة."
                    else "الأذونات الحساسة: ${granted.joinToString("، ") { PermissionCatalog.label(it) }}.",
                packageName = app.packageName,
                advice = "راجع اسم التطبيق في إعدادات Android؛ بعض التطبيقات المساعدة أو المكوّنات لا تملك أيقونة تشغيل، لذلك ظهورها هنا ليس دليلًا على الضرر."
            )
        }.sortedByDescending { it.risk.weight }
    }
}
