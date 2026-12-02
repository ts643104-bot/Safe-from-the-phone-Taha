package com.taha.himaya.core

import android.Manifest

/**
 * The permissions that matter for spyware, tracking and remote control.
 * Key = permission name, Value = Arabic label shown to the user.
 */
object PermissionCatalog {

    val sensitive: Map<String, String> = linkedMapOf(
        Manifest.permission.CAMERA to "الكاميرا",
        Manifest.permission.RECORD_AUDIO to "الميكروفون",
        Manifest.permission.ACCESS_FINE_LOCATION to "الموقع الدقيق",
        Manifest.permission.ACCESS_COARSE_LOCATION to "الموقع التقريبي",
        Manifest.permission.ACCESS_BACKGROUND_LOCATION to "الموقع في الخلفية",
        Manifest.permission.READ_SMS to "قراءة الرسائل",
        Manifest.permission.RECEIVE_SMS to "استقبال الرسائل",
        Manifest.permission.SEND_SMS to "إرسال الرسائل",
        Manifest.permission.READ_CALL_LOG to "سجل المكالمات",
        Manifest.permission.PROCESS_OUTGOING_CALLS to "متابعة المكالمات",
        Manifest.permission.READ_CONTACTS to "جهات الاتصال",
        Manifest.permission.READ_PHONE_STATE to "بيانات الشريحة والجهاز",
        Manifest.permission.READ_PHONE_NUMBERS to "رقم الهاتف",
        Manifest.permission.READ_EXTERNAL_STORAGE to "ملفات التخزين",
        Manifest.permission.BODY_SENSORS to "حساسات الجسم",
        Manifest.permission.SYSTEM_ALERT_WINDOW to "الرسم فوق التطبيقات",
        Manifest.permission.REQUEST_INSTALL_PACKAGES to "تثبيت تطبيقات",
        Manifest.permission.PACKAGE_USAGE_STATS to "إحصاءات الاستخدام",
        Manifest.permission.CALL_PHONE to "إجراء مكالمات",
        Manifest.permission.ANSWER_PHONE_CALLS to "الرد على المكالمات"
    )

    /** Permissions that alone are enough to watch or follow a person. */
    val highRisk: Set<String> = setOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        Manifest.permission.READ_SMS,
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.PROCESS_OUTGOING_CALLS,
        Manifest.permission.SYSTEM_ALERT_WINDOW,
        Manifest.permission.REQUEST_INSTALL_PACKAGES
    )

    /** Weights used by AppRiskAnalyzer to score one app. */
    val weights: Map<String, Int> = mapOf(
        Manifest.permission.CAMERA to 18,
        Manifest.permission.RECORD_AUDIO to 18,
        Manifest.permission.ACCESS_FINE_LOCATION to 14,
        Manifest.permission.ACCESS_BACKGROUND_LOCATION to 22,
        Manifest.permission.READ_SMS to 20,
        Manifest.permission.RECEIVE_SMS to 16,
        Manifest.permission.SEND_SMS to 14,
        Manifest.permission.READ_CALL_LOG to 16,
        Manifest.permission.PROCESS_OUTGOING_CALLS to 12,
        Manifest.permission.READ_CONTACTS to 10,
        Manifest.permission.READ_PHONE_STATE to 6,
        Manifest.permission.READ_PHONE_NUMBERS to 8,
        Manifest.permission.READ_EXTERNAL_STORAGE to 6,
        Manifest.permission.BODY_SENSORS to 8,
        Manifest.permission.SYSTEM_ALERT_WINDOW to 20,
        Manifest.permission.REQUEST_INSTALL_PACKAGES to 16,
        Manifest.permission.PACKAGE_USAGE_STATS to 10,
        Manifest.permission.ANSWER_PHONE_CALLS to 10
    )

    fun label(permission: String): String = sensitive[permission] ?: permission
}
