package com.taha.himaya.scanners

import android.content.Context
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner
import java.util.concurrent.TimeUnit

/**
 * Apps installed from a browser, a chat message or a random APK file never went
 * through Play Protect review. Newly sideloaded apps are where most phone
 * spyware starts, so they get raised risk.
 */
class SideloadScanner(private val context: Context) : Scanner {

    override val name: String = "فحص مصادر التثبيت"

    override fun scan(): List<Finding> {
        val now = System.currentTimeMillis()
        val apps = PackageUtils.installedApps(context).filter { !it.isSystem }

        return apps.mapNotNull { app ->
            val installer = app.installer
            val fromStore = PackageUtils.isFromStore(installer)
            if (fromStore) return@mapNotNull null

            val ageDays = if (app.firstInstallTime > 0) {
                TimeUnit.MILLISECONDS.toDays(now - app.firstInstallTime)
            } else Long.MAX_VALUE

            val source = installer ?: "مصدر غير معروف (ملف APK أو ADB)"
            val risk = when {
                ageDays <= 7 -> RiskLevel.HIGH
                ageDays <= 30 -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            }

            Finding(
                id = "side:${app.packageName}",
                category = Category.SIDELOAD,
                risk = risk,
                title = "${app.label}: متثبت من خارج المتجر",
                detail = "المصدر: $source" +
                    if (ageDays != Long.MAX_VALUE) " • متثبت من $ageDays يوم" else "",
                packageName = app.packageName,
                advice = "تحقق من اسم الناشر ومصدر التثبيت؛ عدم وجود متجر معروف لا يثبت أن التطبيق ضار."
            )
        }.sortedByDescending { it.risk.weight }
    }
}
