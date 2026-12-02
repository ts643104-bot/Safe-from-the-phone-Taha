package com.taha.himaya.core

/**
 * Every check in the app produces Findings. A Finding is one fact about the device
 * that the user should know about, with a risk level and a concrete next step.
 */
enum class RiskLevel(val weight: Int) {
    CRITICAL(30),
    HIGH(18),
    MEDIUM(9),
    LOW(3),
    INFO(0)
}

enum class Category(val arabic: String) {
    PERMISSIONS("الأذونات"),
    ACCESSIBILITY("خدمات الوصول"),
    DEVICE_ADMIN("مدير الجهاز"),
    SIDELOAD("تثبيت من خارج المتجر"),
    HIDDEN_APP("تطبيقات مخفية"),
    SENSORS("الكاميرا والميكروفون والموقع"),
    NETWORK("الشبكة والتتبع"),
    CERTIFICATES("شهادات الثقة"),
    DEVICE_POSTURE("إعدادات الجهاز")
}

data class Finding(
    val id: String,
    val category: Category,
    val risk: RiskLevel,
    val title: String,
    val detail: String,
    val packageName: String? = null,
    val advice: String = ""
)

data class AppRisk(
    val packageName: String,
    val label: String,
    val risk: RiskLevel,
    val score: Int,
    val reasons: List<String>
)

data class ScanReport(
    val startedAt: Long,
    val finishedAt: Long,
    val findings: List<Finding>,
    val appRisks: List<AppRisk>,
    val installedCount: Int,
    val errors: List<String> = emptyList(),
    val coverageNotes: List<String> = emptyList()
) {
    /** 0..100. Use the highest risk per finding category so duplicate apps do not dominate. */
    val score: Int
        get() {
            val penaltyByCheck = findings
                .filter { it.risk != RiskLevel.INFO }
                .groupBy { it.category }
                .values
                .sumOf { checkFindings -> checkFindings.maxOfOrNull { it.risk.weight } ?: 0 }
            return (100 - penaltyByCheck).coerceIn(0, 100)
        }

    val verdict: String
        get() = when {
            score >= 85 -> "وضعك كويس"
            score >= 65 -> "فيه حاجات محتاجة تتظبط"
            score >= 40 -> "فيه خطر حقيقي"
            else -> "خطر عالي — اتحرك دلوقتي"
        }

    val counts: Map<RiskLevel, Int>
        get() = findings.groupingBy { it.risk }.eachCount()
}
