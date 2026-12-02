package com.taha.himaya.guard

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.taha.himaya.R
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.ui.MainActivity

/**
 * Shows a visible foreground notice and records the system's monitoring limits.
 * A regular app cannot guarantee AppOps callbacks for other UIDs; the Android
 * privacy indicators and privacy dashboard remain authoritative for other apps.
 *
 * Android 11 and older do not expose this reliably, so on those versions the
 * service only shows a status notification and the user relies on the system
 * privacy indicator dot.
 */
class CameraMicGuardService : Service() {

    private var listener: AppOpsManager.OnOpActiveChangedListener? = null

    companion object {
        private const val CHANNEL_BASE = "himaya_guard_base"
        private const val CHANNEL_ALERTS = "himaya_guard_alerts"
        private const val NOTIF_BASE = 1001
        private const val NOTIF_ALERT = 1002

        fun start(context: Context) {
            val intent = Intent(context, CameraMicGuardService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CameraMicGuardService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()

        val notification = buildBaseNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_BASE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_BASE, notification)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Do not present this service as cross-app sensor surveillance.
            startWatching()
        } else {
            GuardLog.add(this, "معلومة", "استخدم مؤشر الخصوصية في أندرويد لمراجعة وصول التطبيقات الأخرى إلى الحساسات")
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun startWatching() {
        val appOps = getSystemService(AppOpsManager::class.java) ?: run {
            recordCoverageLimit()
            return
        }

        val newListener = AppOpsManager.OnOpActiveChangedListener { op, uid, packageName, _, active, _, _ ->
            if (active && uid == applicationInfo.uid) onSensorOn(op, uid, packageName)
        }

        runCatching {
            appOps.startWatchingActive(
                arrayOf(AppOpsManager.OPSTR_CAMERA, AppOpsManager.OPSTR_RECORD_AUDIO),
                mainExecutor,
                newListener
            )
        }.onSuccess {
            listener = newListener
            recordCoverageLimit()
        }.onFailure {
            recordCoverageLimit()
        }
    }

    private fun recordCoverageLimit() {
        GuardLog.add(
            this,
            "معلومة",
            "رصد أندرويد يقتصر على هذا التطبيق؛ لا يمكن ضمان مراقبة التطبيقات الأخرى. راجع مؤشر الخصوصية ولوحة الخصوصية."
        )
        val notice = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("حدود حماية الحساسات")
            .setContentText("الحماية لا ترصد التطبيقات الأخرى؛ راجع مؤشر الخصوصية في Android")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "تطبيق أندرويد عادي لا يستطيع ضمان مراقبة استخدام التطبيقات الأخرى للكاميرا أو الميكروفون. هذه الخدمة ليست كاشف تجسس. راجع مؤشر الخصوصية ولوحة الخصوصية في إعدادات Android."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIF_ALERT, notice) }
    }

    private fun onSensorOn(op: String, uid: Int, packageName: String?) {
        // Only UID-scoped callbacks can ever be processed below.
        if (uid != applicationInfo.uid) return
        val pkg = packageName ?: this.packageName

        val what = if (op == AppOpsManager.OPSTR_CAMERA) "الكاميرا" else "الميكروفون"
        val label = PackageUtils.labelOf(this, pkg)

        GuardLog.add(this, what, label)
        notifyAlert(what, label)
    }

    private fun notifyAlert(what: String, label: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("نشاط $what مسجّل من النظام")
            .setContentText("التطبيق: $label — تحقق من مؤشر الخصوصية")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "أبلغ أندرويد عن استخدام $what بواسطة \"$label\" ضمن الأحداث التي يتيحها النظام. تحقق من مؤشر الخصوصية وأذونات التطبيق؛ التنبيه ليس دليلًا على وجود تجسس."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()

        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIF_ALERT, notification)
        }
    }

    private fun buildBaseNotification(): Notification {
        val text = "الخدمة مفعّلة، لكنها لا ترصد استخدام التطبيقات الأخرى؛ راجع مؤشر الخصوصية في Android"

        return NotificationCompat.Builder(this, CHANNEL_BASE)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("خدمة Himaya مفعّلة — ليست مراقبة للتطبيقات الأخرى")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "$text. أندرويد لا يتيح للتطبيق العادي ضمان رصد استخدام التطبيقات الأخرى؛ راقب مؤشر الخصوصية الأخضر في النظام."
                } else text
            ))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .build()
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BASE,
                "حالة الحماية",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار ظاهر يوضح أن خدمة Himaya مفعّلة مع حدود الرصد"
                setShowBadge(false)
            }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                "إشارات الكاميرا والميكروفون",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تسجيل إشارة نظام متاحة محليًا مع توضيح حدود الرصد"
                enableVibration(true)
            }
        )
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val appOps = getSystemService(AppOpsManager::class.java)
            listener?.let { runCatching { appOps?.stopWatchingActive(it) } }
        }
        listener = null
        super.onDestroy()
    }
}
