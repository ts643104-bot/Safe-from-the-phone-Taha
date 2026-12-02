package com.taha.himaya.scanners

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Spyware needs a way in. Weak lock screen, USB debugging left on and an
 * outdated security patch are the three easiest doors, so we check them.
 */
class DevicePostureScanner(private val context: Context) : Scanner {

    override val name: String = "فحص إعدادات الجهاز"

    override fun scan(): List<Finding> {
        val out = mutableListOf<Finding>()

        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard != null && !keyguard.isDeviceSecure) {
            out += Finding(
                id = "posture:lock",
                category = Category.DEVICE_POSTURE,
                risk = RiskLevel.HIGH,
                title = "مفيش قفل شاشة",
                detail = "من غير PIN أو نمط أو بصمة، أي حد يمسك التليفون يفتحه، " +
                    "وأي تطبيق بياخد الجهاز بياخده مفتوح.",
                advice = "الإعدادات ← الأمان ← قفل الشاشة."
            )
        }

        val resolver = context.contentResolver
        val adb = Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0)
        if (adb == 1) {
            out += Finding(
                id = "posture:adb",
                category = Category.DEVICE_POSTURE,
                risk = RiskLevel.HIGH,
                title = "USB Debugging مفتوح",
                detail = "أي حد يوصّل كابل أو يستخدم ADB over Wi-Fi يقدر يقرا بيانات " +
                    "ويركّب تطبيقات من غير ما تعرف.",
                advice = "الإعدادات ← خيارات المطور ← اقفل USB Debugging."
            )
        }

        val devOptions = Settings.Global.getInt(
            resolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0
        )
        if (devOptions == 1 && adb != 1) {
            out += Finding(
                id = "posture:dev",
                category = Category.DEVICE_POSTURE,
                risk = RiskLevel.LOW,
                title = "خيارات المطور مفتوحة",
                detail = "مش خطر لوحدها، بس خليها مقفولة لو مش بتستخدمها.",
                advice = "الإعدادات ← خيارات المطور ← اقفلها من فوق."
            )
        }

        val screenTimeout = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
        }.getOrDefault(30_000)
        if (screenTimeout > 5 * 60 * 1000) {
            out += Finding(
                id = "posture:timeout",
                category = Category.DEVICE_POSTURE,
                risk = RiskLevel.LOW,
                title = "الشاشة بتفضل مفتوحة فترة طويلة",
                detail = "مهلة القفل ${TimeUnit.MILLISECONDS.toMinutes(screenTimeout.toLong())} دقيقة.",
                advice = "الإعدادات ← الشاشة ← مهلة قفل الشاشة ← دقيقة أو أقل."
            )
        }

        securityPatchAgeDays()?.let { days ->
            if (days > 120) {
                out += Finding(
                    id = "posture:patch",
                    category = Category.DEVICE_POSTURE,
                    risk = RiskLevel.MEDIUM,
                    title = "آخر تحديث أمان من $days يوم",
                    detail = "تاريخ التصحيح الأمني قديم نسبيًا؛ لا يعني ذلك وحده أن الجهاز مخترق.",
                    advice = "راجع الإعدادات ← تحديث النظام، وتحقق من تاريخ تحديث أمان أندرويد."
                )
            }
        }

        if (isStorageEncryptionKnownInactive()) {
            out += Finding(
                id = "posture:encryption",
                category = Category.DEVICE_POSTURE,
                risk = RiskLevel.MEDIUM,
                title = "التخزين مش مشفّر",
                detail = "ظهرت حالة التشفير غير مفعّلة؛ قد لا تكون هذه المعلومة متاحة أو دقيقة على كل الأجهزة.",
                advice = "تحقق يدويًا من الإعدادات ← الأمان والخصوصية ← التشفير وبيانات الاعتماد."
            )
        }

        return out
    }

    private fun securityPatchAgeDays(): Long? {
        val patch = Build.VERSION.SECURITY_PATCH ?: return null
        return runCatching {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(patch) ?: return null
            TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - date.time)
        }.getOrNull()
    }

    private fun isStorageEncryptionKnownInactive(): Boolean = runCatching {
        val storage = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            ?: return@runCatching false
        !storage.isEncrypted(File("/data"))
    }.getOrDefault(false)
}
