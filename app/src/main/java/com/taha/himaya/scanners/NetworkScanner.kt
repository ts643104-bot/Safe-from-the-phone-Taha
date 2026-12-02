package com.taha.himaya.scanners

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import com.taha.himaya.core.Category
import com.taha.himaya.core.Finding
import com.taha.himaya.core.RiskLevel
import com.taha.himaya.core.Scanner

/**
 * Tracking on a phone often happens in the network layer: a VPN tunnel that is
 * not yours, a proxy set by someone else, or plain unencrypted DNS.
 */
class NetworkScanner(private val context: Context) : Scanner {

    override val name: String = "فحص الشبكة"

    override fun scan(): List<Finding> {
        val out = mutableListOf<Finding>()

        if (isVpnActive()) {
            out += Finding(
                id = "net:vpn",
                category = Category.NETWORK,
                risk = RiskLevel.MEDIUM,
                title = "فيه VPN شغال على الجهاز",
                detail = "اتصال VPN نشط؛ قد يكون خدمة موثوقة اخترتها بنفسك. وجود VPN وحده لا يثبت تتبعًا أو اعتراضًا.",
                advice = "الإعدادات ← الشبكة ← VPN وشوف مين شغال."
            )
        }

        val proxy = runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.HTTP_PROXY)
        }.getOrNull() ?: runCatching {
                context.getSystemService(ConnectivityManager::class.java)
                    ?.defaultProxy
                    ?.let { if (it.host.isNullOrBlank()) null else "${it.host}:${it.port}" }
            }.getOrNull()
        if (!proxy.isNullOrBlank()) {
            out += Finding(
                id = "net:proxy",
                category = Category.NETWORK,
                risk = RiskLevel.HIGH,
                title = "بروكسي متظبط على الجهاز: $proxy",
                detail = "تم العثور على عنوان بروكسي؛ قد يكون مقصودًا لشبكة العمل أو المدرسة، ولا يعني وحده اعتراض الاتصال.",
                advice = "تحقق من إعدادات الشبكة أو من مسؤولها إذا لم تتعرف على البروكسي."
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dnsMode = runCatching {
                Settings.Global.getString(context.contentResolver, "private_dns_mode")
            }.getOrNull()
            val dnsSpecifier = runCatching {
                Settings.Global.getString(context.contentResolver, "private_dns_specifier")
            }.getOrNull()
            if (dnsMode.isNullOrBlank() || dnsMode == "off") {
                out += Finding(
                    id = "net:dns",
                    category = Category.NETWORK,
                    risk = RiskLevel.LOW,
                    title = "Private DNS غير مفعّل أو غير معروف",
                    detail = if (dnsMode.isNullOrBlank()) {
                        "تعذرت قراءة إعداد Private DNS؛ قد تحجب إصدارات أندرويد هذه القيمة عن التطبيقات العادية. تحقق يدويًا من الإعداد."
                    } else {
                        "النظام أبلغ أن Private DNS غير مفعّل؛ قد يختلف السلوك بحسب إصدار أندرويد والشركة المصنّعة."
                    },
                    advice = "تحقق يدويًا من الإعدادات ← الشبكة والإنترنت ← Private DNS."
                )
            } else if (dnsMode == "hostname" && !dnsSpecifier.isNullOrBlank()) {
                out += Finding(
                    id = "net:dns-host", category = Category.NETWORK, risk = RiskLevel.INFO,
                    title = "Private DNS مضبوط على اسم مزود",
                    detail = "إعداد DNS خاص مفعّل؛ تحقق من أن اسم المزود هو الذي اخترته.",
                    advice = "راجع اسم المضيف في إعدادات Private DNS إذا لم تتعرف عليه."
                )
            }
        }

        return out
    }

    private fun isVpnActive(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return runCatching {
            cm.allNetworks.any { network ->
                cm.getNetworkCapabilities(network)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
    }
}
