package com.taha.himaya.scanners

import android.content.Context
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner
import java.security.KeyStore

/**
 * A user-installed root certificate lets whoever owns its private key read
 * encrypted traffic. Legit for debugging, very common in interception setups.
 */
class CertificateScanner(private val context: Context) : Scanner {

    override val name: String = "فحص شهادات الثقة"

    override fun scan(): List<Finding> {
        val userCerts = runCatching {
            val keyStore = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
            keyStore.aliases().toList().filter { it.startsWith("user:") }
        }.getOrDefault(emptyList())

        if (userCerts.isEmpty()) return emptyList()

        return listOf(
            Finding(
                id = "cert:user",
                category = Category.CERTIFICATES,
                risk = RiskLevel.HIGH,
                title = "${userCerts.size} شهادة ثقة مضافة يدويًا",
                detail = "الشهادات دي بتخلي أي حد عنده المفتاح الخاص بيها يقدر يقرا " +
                    "اتصالاتك المشفرة. طبيعية لو انت اللي ضفتها لمشروع أو لشركة.",
                advice = "الإعدادات ← الأمان ← التشفير والشهادات ← شهادات المستخدم ← شوفها."
            )
        )
    }
}
