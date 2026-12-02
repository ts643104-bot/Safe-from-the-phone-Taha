package com.taha.himaya.scanners

import android.app.admin.DevicePolicyManager
import android.content.Context
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner

/**
 * Lists active device-admin components for the user to review. Admin capabilities
 * vary by policy and device; an active component is a review signal, not proof of abuse.
 */
class DeviceAdminScanner(private val context: Context) : Scanner {

    override val name: String = "فحص مديري الجهاز"

    override fun scan(): List<Finding> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return emptyList()

        val admins = runCatching { dpm.activeAdmins }.getOrNull().orEmpty()
        val findings = mutableListOf<Finding>()

        for (admin in admins) {
            val pkg = admin.packageName
            findings += Finding(
                id = "admin:$pkg",
                category = Category.DEVICE_ADMIN,
                risk = RiskLevel.HIGH,
                title = "مدير جهاز نشط للمراجعة: ${PackageUtils.labelOf(context, pkg)}",
                detail = "أبلغ Android عن مكوّن إدارة نشط. الصلاحيات الفعلية تعتمد على سياسة الإدارة ونوع الجهاز؛ وجوده لا يثبت إساءة الاستخدام.",
                packageName = pkg,
                advice = "راجع هوية مالك الجهاز أو المؤسسة وسبب التفعيل في إعدادات الأمان؛ لا تلغِ إدارة جهاز عمل أو مدرسة قبل التواصل مع المسؤول."
            )
        }

        return findings
    }
}
