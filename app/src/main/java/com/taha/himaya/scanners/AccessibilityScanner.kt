package com.taha.himaya.scanners

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner

/**
 * An enabled third-party accessibility service can read every screen, read every
 * keystroke and tap buttons for the user. Any enabled service not on the small,
 * explicit allowlist is flagged for review; package name alone cannot establish trust.
 */
class AccessibilityScanner(private val context: Context) : Scanner {

    override val name: String = "فحص خدمات الوصول"

    // Package names alone are not trusted; only these packages also marked as
    // system applications are shown as known accessibility services.
    private val trustedPackages = setOf(
        "com.google.android.marvin.talkback",
        "com.android.talkback",
        "com.google.android.accessibility.switchaccess",
        "com.google.android.apps.accessibility.voiceaccess",
        "com.samsung.accessibility",
        "com.samsung.android.accessibility.talkback",
        "com.sec.android.app.screenreader",
        "com.android.switchaccess"
    )

    override fun scan(): List<Finding> {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return emptyList()

        val services = runCatching {
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        }.getOrDefault(emptyList())

        val packages = services
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            .distinct()

        return packages.map { pkg ->
            val trusted = trustedPackages.contains(pkg)
            val label = PackageUtils.labelOf(context, pkg)
            @Suppress("DEPRECATION")
            val signatureTrusted = trusted && runCatching {
                val flags = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(
                        pkg,
                        android.content.pm.PackageManager.PackageInfoFlags.of(flags.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(pkg, flags)
                }
                info.applicationInfo?.let {
                    (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                } == true
            }.getOrDefault(false)
            Finding(
                id = "a11y:$pkg",
                category = Category.ACCESSIBILITY,
                risk = if (signatureTrusted) RiskLevel.INFO else RiskLevel.CRITICAL,
                title = if (signatureTrusted) "خدمة وصول للنظام: $label"
                else "خدمة وصول مفعّلة للمراجعة: $label",
                detail = if (signatureTrusted) {
                    "خدمة نظام معروفة (قارئ شاشة أو تحكم بديل). عادي إنها تكون مفعّلة."
                } else {
                    "الخدمة دي بتقدر تقرا كل اللي على الشاشة، وتشوف كل حرف بتكتبه، " +
                        "وتضغط زراير بدالك. دي أشهر طريقة بيشتغل بيها برامج التجسس."
                },
                packageName = pkg,
                advice = if (signatureTrusted) "" else
                    "راجع ناشر التطبيق وسبب حاجته لإمكانية الوصول من إعدادات النظام؛ لا تعطل خدمة تعرفها وتحتاجها دون مراجعة."
            )
        }
    }
}
