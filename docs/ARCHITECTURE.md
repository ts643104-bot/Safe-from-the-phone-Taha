# المعمارية

## الفكرة في سطر واحد

كل فحص بيسأل سؤال واحد عن الجهاز، بيرجّع ملاحظات، والملاحظات بتتحول لدرجة
وليستة مرتبة. مفيش أي حالة مخزّنة بين الفحوصات، ومفيش أي كتابة على النظام.

## مسار البيانات

```
MainActivity
   └── ScanEngine.run()            (خيط خلفي: Dispatchers.IO)
          ├── DevicePostureScanner   → List<Finding>
          ├── AccessibilityScanner   → List<Finding>
          ├── DeviceAdminScanner     → List<Finding>
          ├── PermissionScanner      → List<Finding>
          ├── HiddenAppScanner       → List<Finding>
          ├── SensorAccessScanner    → List<Finding>
          ├── SideloadScanner        → List<Finding>
          ├── CertificateScanner     → List<Finding>
          └── NetworkScanner         → List<Finding>
          └── AppRiskAnalyzer.analyze() → List<AppRisk>
                    ↓
              ScanReport (findings + appRisks + score)
                    ↓
      FindingsAdapter / ReportExporter / Prefs
```

## الواجهة الموحّدة

```kotlin
interface Scanner {
    val name: String
    fun scan(): List<Finding>
}
```

`ScanEngine` بيلف على الليستة، ولو فحص رمى Exception بيتسجل في
`report.errors` وباقي الفحوصات بتكمل. ده متعمد: فحص واحد بيفشل على نسخة
أندرويد معينة مش المفروض يوقف التطبيق كله.

## درجة الخطورة

كل ملاحظة ليها وزن:

| المستوى | الوزن |
|---|---|
| CRITICAL | 30 |
| HIGH | 18 |
| MEDIUM | 9 |
| LOW | 3 |
| INFO | 0 |

الدرجة من 0 إلى 100 وتُحسب بجمع أعلى وزن واحد لكل فئة من فئات الفحوصات ذات الخطورة (من دون ملاحظات INFO)، ثم طرح المجموع من 100 وقص النتيجة إلى النطاق. ده يمنع تكرار تطبيقات كثيرة في فئة واحدة من مضاعفة العقوبة بشكل غير متناسب.

درجة التطبيق الواحد في `AppRiskAnalyzer` بتتجمع من:

- أوزان أذونات (كاميرا 18، ميكروفون 18، رسائل 20، موقع في الخلفية 22 …)
- +40 خدمة وصول مفعّلة
- +25 مدير جهاز
- +15 من غير أيقونة
- +12 من خارج المتجر
- +8 نسخة قديمة (targetSdk ≤ 28)

أقل من 20 مش بيتعرض أصلًا، عشان الليستة تفضل قصيرة ومفيدة.

## خدمة الحماية

`CameraMicGuardService` خدمة أمامية (foreground) بنوع `specialUse`:

1. بتعمل إشعار ثابت عشان النظام ما يقتلهاش.
2. تحاول تسجيل `AppOpsManager.startWatchingActive` على `OPSTR_CAMERA` و
   `OPSTR_RECORD_AUDIO`، من دون أي صلاحية نظام خاصة.
3. أندرويد يقيّد التطبيق العادي إلى أحداث UID نفسه؛ لذلك لا يمكن ضمان استقبال
   أحداث التطبيقات الأخرى. عند callback متاح، يسجَّل الحدث بإشعار يوضّح أنه
   إشارة من النظام وليست دليل تجسس. مؤشر الخصوصية ولوحة الخصوصية هما المرجعان.
4. `BootReceiver` بيرجّعها بعد الريستارت لو المستخدم سايبها مفعّلة.

الحد التقني: لا تعد الخدمة حارسًا موثوقًا لاستخدام الحساسات من التطبيقات الأخرى على أي إصدار أندرويد عادي. هي خدمة أمامية اختيارية ظاهرة للمستخدم، ولا تتجاوز قيود AppOps النظامية؛ اعتمد على مؤشرات النظام.

## التخزين

| إيه | فين | بيمسح إمتى |
|---|---|---|
| إعدادات (الحماية شغالة؟ آخر فحص) | SharedPreferences `himaya_prefs` | مع إلغاء التثبيت |
| سجل الكاميرا/الميكروفون | SharedPreferences `himaya_guard_log` (آخر 200 سطر) | زرار "امسح السجل" أو إلغاء التثبيت |
| التقارير | `filesDir/reports/` | مع إلغاء التثبيت |

مفيش قاعدة بيانات، ومفيش أي رفع. النسخ الاحتياطي مقفول في المانيفست
(`allowBackup=false` + استثناء كل الملفات).

## نقاط التوسّع

- **فحص جديد**: `Scanner` جديد + سطر في `ScanEngine`.
- **قائمة تطبيقات موثوقة**: عدّل `trustedPackages` في `AccessibilityScanner`.
- **أوزان مختلفة**: `PermissionCatalog.weights`.
- **فحص دوري في الخلفية**: `WorkManager` + `ScanEngine`، بس خد بالك من
  البطارية وسمعة التطبيق عند جوجل.
